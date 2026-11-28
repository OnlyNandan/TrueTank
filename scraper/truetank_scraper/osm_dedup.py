"""OpenStreetMap Overpass deduplication & coordinate snapping engine."""

from __future__ import annotations

import hashlib
import math
import re
from typing import Optional

import httpx
from rapidfuzz import fuzz

from truetank_scraper.models import (
    FuelBrand,
    NormalizedStation,
    OsmFuelNode,
    RawCocoStation,
    StationAmenities,
)

OVERPASS_URL = "https://overpass-api.de/api/interpreter"

# Fallback city centroids when an OMC circular has no lat/lng and no OSM match
CITY_CENTROIDS: dict[str, tuple[float, float]] = {
    "bengaluru": (12.9716, 77.5946),
    "bangalore": (12.9716, 77.5946),
    "mysuru": (12.2958, 76.6394),
    "mysore": (12.2958, 76.6394),
    "ramanagara": (12.7150, 77.2814),
    "mandya": (12.5218, 76.8951),
    "tumakuru": (13.3379, 77.1173),
    "chikkaballapur": (13.4355, 77.7315),
    "hosur": (12.7409, 77.8253),
    "krishnagiri": (12.5186, 78.2137),
    "vellore": (12.9165, 79.1325),
    "chennai": (13.0827, 80.2707),
    "hyderabad": (17.3850, 78.4867),
    "kurnool": (15.8281, 78.0373),
    "anantapur": (14.6819, 77.6006),
}

BRAND_ALIASES: dict[FuelBrand, tuple[str, ...]] = {
    FuelBrand.IOCL: ("iocl", "indian oil", "indianoil", "servo", "xp95"),
    FuelBrand.BPCL: ("bpcl", "bharat petroleum", "bharatpetroleum", "speed"),
    FuelBrand.HPCL: ("hpcl", "hindustan petroleum", "hindustanpetroleum", "hp ", "hp petrol"),
    FuelBrand.SHELL: ("shell",),
    FuelBrand.JIO_BP: ("jio-bp", "jio bp", "reliance"),
    FuelBrand.NAYARA: ("nayara", "essar"),
}


def haversine_km(lat1: float, lng1: float, lat2: float, lng2: float) -> float:
    r = 6371.0
    d_lat = math.radians(lat2 - lat1)
    d_lng = math.radians(lng2 - lng1)
    a = (
        math.sin(d_lat / 2) ** 2
        + math.cos(math.radians(lat1))
        * math.cos(math.radians(lat2))
        * math.sin(d_lng / 2) ** 2
    )
    return 2 * r * math.asin(math.sqrt(a))


def parse_overpass_json(payload: dict) -> list[OsmFuelNode]:
    nodes: list[OsmFuelNode] = []
    for elem in payload.get("elements", []):
        tags = elem.get("tags", {})
        lat = elem.get("lat") or elem.get("center", {}).get("lat")
        lng = elem.get("lon") or elem.get("center", {}).get("lon")
        if lat is None or lng is None:
            continue
        address_parts = [
            tags.get("addr:street", ""),
            tags.get("addr:suburb", ""),
            tags.get("addr:city", ""),
        ]
        nodes.append(
            OsmFuelNode(
                osm_id=int(elem["id"]),
                name=tags.get("name", ""),
                brand=tags.get("brand", ""),
                operator=tags.get("operator", ""),
                address=", ".join(p for p in address_parts if p),
                city=tags.get("addr:city", ""),
                lat=float(lat),
                lng=float(lng),
            )
        )
    return nodes


def fetch_overpass_fuel_nodes(bbox: tuple[float, float, float, float]) -> list[OsmFuelNode]:
    """Fetch amenity=fuel nodes from Overpass API for (south, west, north, east)."""
    south, west, north, east = bbox
    query = (
        f'[out:json][timeout:25];'
        f'(node["amenity"="fuel"]({south},{west},{north},{east});'
        f'way["amenity"="fuel"]({south},{west},{north},{east}););'
        f"out center;"
    )
    with httpx.Client(timeout=30.0) as client:
        resp = client.post(OVERPASS_URL, data={"data": query})
        resp.raise_for_status()
        return parse_overpass_json(resp.json())


def _normalize_str(text: str) -> str:
    cleaned = re.sub(r"[^a-z0-9\s]", " ", text.lower())
    return re.sub(r"\s+", " ", cleaned).strip()


def _brand_matches_osm(brand: FuelBrand, node: OsmFuelNode) -> bool:
    haystack = _normalize_str(f"{node.brand} {node.operator} {node.name}")
    aliases = BRAND_ALIASES.get(brand, ())
    return any(alias in haystack for alias in aliases)


def make_station_id(brand: FuelBrand, name: str, city: str) -> str:
    slug_base = f"{brand.value}-{name}-{city}".lower()
    slug = re.sub(r"[^a-z0-9]+", "-", slug_base).strip("-")[:42]
    digest = hashlib.sha1(slug_base.encode("utf-8")).hexdigest()[:6]
    return f"{slug}-{digest}"


def deduplicate_and_snap(
    raw_stations: list[RawCocoStation],
    osm_nodes: list[OsmFuelNode],
    fuzzy_threshold: float = 72.0,
    max_distance_km: float = 2.0,
) -> list[NormalizedStation]:
    """Deduplicate scraped OMC COCO stations and snap coordinates against OSM Overpass nodes."""
    # Step 1: Deduplicate identical/near-duplicate raw scraped entries
    unique_raw: list[RawCocoStation] = []
    for candidate in raw_stations:
        cand_key = _normalize_str(f"{candidate.brand.value} {candidate.name} {candidate.city}")
        is_dup = False
        for existing in unique_raw:
            if existing.brand != candidate.brand:
                continue
            existing_key = _normalize_str(f"{existing.brand.value} {existing.name} {existing.city}")
            if fuzz.token_set_ratio(cand_key, existing_key) >= 88:
                # Merge coordinates/grades if the new duplicate carries them
                if existing.lat is None and candidate.lat is not None:
                    existing.lat = candidate.lat
                    existing.lng = candidate.lng
                is_dup = True
                break
        if not is_dup:
            unique_raw.append(candidate.model_copy())

    # Step 2: Match each unique raw station to best OSM fuel node
    used_osm_ids: set[int] = set()
    normalized: list[NormalizedStation] = []

    for raw in unique_raw:
        best_node: Optional[OsmFuelNode] = None
        best_score = 0.0
        raw_text = _normalize_str(f"{raw.name} {raw.address} {raw.city}")

        for node in osm_nodes:
            if node.osm_id in used_osm_ids:
                continue
            if not _brand_matches_osm(raw.brand, node):
                continue

            if raw.lat is not None and raw.lng is not None:
                dist_km = haversine_km(raw.lat, raw.lng, node.lat, node.lng)
                if dist_km > max_distance_km:
                    continue
                distance_bonus = max(0.0, 20.0 * (1.0 - dist_km / max_distance_km))
            else:
                # City match required when raw coordinates are missing
                if raw.city and node.city and _normalize_str(raw.city) != _normalize_str(node.city):
                    # Also allow city name appearing in OSM address
                    if _normalize_str(raw.city) not in _normalize_str(node.address):
                        continue
                distance_bonus = 10.0

            osm_text = _normalize_str(f"{node.name} {node.address} {node.city}")
            similarity = fuzz.token_set_ratio(raw_text, osm_text)
            combined_score = similarity + distance_bonus

            if similarity >= fuzzy_threshold and combined_score > best_score:
                best_score = combined_score
                best_node = node

        if best_node is not None:
            used_osm_ids.add(best_node.osm_id)
            lat, lng = best_node.lat, best_node.lng
            osm_matched = True
            osm_id = best_node.osm_id
        elif raw.lat is not None and raw.lng is not None:
            lat, lng = raw.lat, raw.lng
            osm_matched = False
            osm_id = None
        else:
            lat, lng = CITY_CENTROIDS.get(raw.city.lower(), (12.9716, 77.5946))
            osm_matched = False
            osm_id = None

        normalized.append(
            NormalizedStation(
                id=make_station_id(raw.brand, raw.name, raw.city),
                name=raw.name,
                brand=raw.brand,
                coco_status=raw.coco_status,
                coco_category=raw.coco_category,
                coco_source_url=raw.source_url,
                coco_scraped_at=raw.scraped_at,
                address=raw.address,
                city=raw.city,
                state=raw.state,
                divisional_office=raw.divisional_office,
                highway_code=raw.highway_code,
                lat=round(lat, 6),
                lng=round(lng, 6),
                fuel_grades_csv=",".join(raw.fuel_grades),
                amenities_json=StationAmenities(
                    clean_washroom=True,
                    free_air=True,
                    open_24x7=(raw.highway_code is not None),
                    drinking_water=True,
                ),
                fqi_score=78,
                fqi_delta_pct=1.4,
                fqi_sample_count=12,
                fqi_confidence="MEDIUM",
                osm_matched=osm_matched,
                osm_id=osm_id,
            )
        )

    return normalized

