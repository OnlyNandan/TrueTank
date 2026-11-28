"""CLI & seed dataset builder for TrueTank COCO stations."""

from __future__ import annotations

import argparse
import json
from datetime import datetime, timezone
from pathlib import Path

from truetank_scraper.adapters.bpcl_coco import BpclCocoAdapter
from truetank_scraper.adapters.hpcl_coco import HpclCocoAdapter
from truetank_scraper.adapters.iocl_coco import IoclCocoAdapter
from truetank_scraper.exporter import export_json, export_sql
from truetank_scraper.models import (
    CocoCategory,
    CocoStatus,
    FuelBrand,
    NormalizedStation,
    StationAmenities,
)
from truetank_scraper.osm_dedup import deduplicate_and_snap, parse_overpass_json


def _curated_corridor_and_dealer_stations() -> list[NormalizedStation]:
    """Supplementary Bengaluru + South India highway corridor stations.

    Covers COCO_VERIFIED, Shell, Jio-BP, Nayara, and low-FQI dealer stations so
    the Android app demonstrates all filter chips, FQI bands, Highway Pitstop
    corridors (NH-275, NH-44, NH-48), and Fuel-vs-Vehicle anomaly detection offline.
    """
    now = datetime.now(timezone.utc)
    return [
        NormalizedStation(
            id="iocl-coco-yeshwanthpur-nh48-01",
            name="IOCL Swagat COCO Yeshwanthpur",
            brand=FuelBrand.IOCL,
            coco_status=CocoStatus.COCO_VERIFIED,
            coco_category=CocoCategory.PERMANENT,
            coco_source_url="https://iocl.com/coco-retail-outlets",
            coco_scraped_at=now,
            coco_confirmations=7,
            address="Tumkur Road NH-48, Yeshwanthpur Industrial Suburb, Bengaluru 560022",
            city="Bengaluru",
            highway_code="NH-48",
            lat=13.0285,
            lng=77.5409,
            fuel_grades_csv="PETROL,XP95,XP100,DIESEL,CNG",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, nitrogen=True, open_24x7=True,
                drinking_water=True, cafe=True, cng=True, ev_fast=True,
            ),
            fqi_score=93,
            fqi_delta_pct=6.8,
            fqi_sample_count=58,
            fqi_confidence="HIGH",
            petrol_price=102.86,
            diesel_price=88.94,
            xp95_price=110.12,
            cng_price=89.50,
        ),
        NormalizedStation(
            id="bpcl-coco-malleswaram-02",
            name="BPCL Pure for Sure COCO Malleswaram",
            brand=FuelBrand.BPCL,
            coco_status=CocoStatus.COCO_VERIFIED,
            coco_category=CocoCategory.PERMANENT,
            coco_source_url="https://www.bharatpetroleum.in/coco-outlets.aspx",
            coco_scraped_at=now,
            coco_confirmations=5,
            address="Sampige Road, Malleswaram 18th Cross, Bengaluru 560012",
            city="Bengaluru",
            lat=13.0068,
            lng=77.5713,
            fuel_grades_csv="PETROL,SPEED,SPEED97,DIESEL",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, nitrogen=True, open_24x7=True, drinking_water=True,
            ),
            fqi_score=90,
            fqi_delta_pct=5.2,
            fqi_sample_count=41,
            fqi_confidence="HIGH",
            petrol_price=102.84,
            diesel_price=88.92,
            xp95_price=109.90,
        ),
        NormalizedStation(
            id="hpcl-coco-mysuru-nh275-03",
            name="HPCL COCO Columbia Asia Ring Rd",
            brand=FuelBrand.HPCL,
            coco_status=CocoStatus.COCO_VERIFIED,
            coco_category=CocoCategory.PERMANENT,
            coco_source_url="https://www.hindustanpetroleum.com/coco-outlets",
            coco_scraped_at=now,
            coco_confirmations=4,
            address="NH-275 Outer Ring Road Junction, Bannimantap, Mysuru 570015",
            city="Mysuru",
            highway_code="NH-275",
            lat=12.3372,
            lng=76.6524,
            fuel_grades_csv="PETROL,POWER,DIESEL",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, nitrogen=True, open_24x7=True,
                drinking_water=True, cafe=True,
            ),
            fqi_score=89,
            fqi_delta_pct=4.9,
            fqi_sample_count=34,
            fqi_confidence="HIGH",
            petrol_price=102.42,
            diesel_price=88.50,
            xp95_price=109.40,
        ),
        NormalizedStation(
            id="shell-hsr-layout-04",
            name="Shell Fuel Station HSR Sector 2",
            brand=FuelBrand.SHELL,
            coco_status=CocoStatus.PRIVATE,
            coco_category=CocoCategory.NONE,
            address="27th Main Road, Sector 2, HSR Layout, Bengaluru 560102",
            city="Bengaluru",
            lat=12.9082,
            lng=77.6512,
            fuel_grades_csv="PETROL,V-POWER,DIESEL",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, nitrogen=True, open_24x7=True,
                drinking_water=True, cafe=True, ev_fast=True,
            ),
            fqi_score=91,
            fqi_delta_pct=5.6,
            fqi_sample_count=64,
            fqi_confidence="HIGH",
            petrol_price=104.20,
            diesel_price=90.10,
            xp95_price=114.90,
        ),
        NormalizedStation(
            id="shell-nh275-channapatna-05",
            name="Shell Express NH-275 Channapatna",
            brand=FuelBrand.SHELL,
            coco_status=CocoStatus.PRIVATE,
            coco_category=CocoCategory.NONE,
            address="NH-275 Bengaluru-Mysuru Highway, Channapatna 562160",
            city="Ramanagara",
            highway_code="NH-275",
            lat=12.6518,
            lng=77.2067,
            fuel_grades_csv="PETROL,V-POWER,DIESEL",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, nitrogen=True, open_24x7=True,
                drinking_water=True, cafe=True,
            ),
            fqi_score=88,
            fqi_delta_pct=4.2,
            fqi_sample_count=29,
            fqi_confidence="HIGH",
            petrol_price=103.85,
            diesel_price=89.75,
            xp95_price=114.50,
        ),
        NormalizedStation(
            id="jiobp-bellandur-orr-06",
            name="Jio-bp Mobility Station Bellandur ORR",
            brand=FuelBrand.JIO_BP,
            coco_status=CocoStatus.PRIVATE,
            coco_category=CocoCategory.NONE,
            address="Outer Ring Road, Bellandur Gate, Bengaluru 560103",
            city="Bengaluru",
            lat=12.9279,
            lng=77.6762,
            fuel_grades_csv="PETROL,DIESEL,CNG",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, open_24x7=True,
                drinking_water=True, cng=True, ev_fast=True,
            ),
            fqi_score=85,
            fqi_delta_pct=3.1,
            fqi_sample_count=37,
            fqi_confidence="HIGH",
            petrol_price=101.95,
            diesel_price=88.10,
            cng_price=88.90,
        ),
        NormalizedStation(
            id="jiobp-nh44-chikkaballapur-07",
            name="Jio-bp Highway Hub NH-44",
            brand=FuelBrand.JIO_BP,
            coco_status=CocoStatus.PRIVATE,
            coco_category=CocoCategory.NONE,
            address="NH-44 Hyderabad Highway, Chikkaballapur Bypass 562101",
            city="Chikkaballapur",
            highway_code="NH-44",
            lat=13.4421,
            lng=77.7294,
            fuel_grades_csv="PETROL,DIESEL,CNG",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, nitrogen=True, open_24x7=True,
                drinking_water=True, cafe=True, cng=True,
            ),
            fqi_score=84,
            fqi_delta_pct=2.7,
            fqi_sample_count=22,
            fqi_confidence="MEDIUM",
            petrol_price=101.88,
            diesel_price=88.05,
            cng_price=88.50,
        ),
        NormalizedStation(
            id="nayara-nh44-anantapur-08",
            name="Nayara Energy Highway Plaza NH-44",
            brand=FuelBrand.NAYARA,
            coco_status=CocoStatus.PRIVATE,
            coco_category=CocoCategory.NONE,
            address="NH-44 Bengaluru-Hyderabad Highway, Tapovanam, Anantapur 515004",
            city="Anantapur",
            highway_code="NH-44",
            lat=14.6612,
            lng=77.5914,
            fuel_grades_csv="PETROL,DIESEL",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, open_24x7=True, drinking_water=True,
            ),
            fqi_score=77,
            fqi_delta_pct=0.8,
            fqi_sample_count=15,
            fqi_confidence="MEDIUM",
            petrol_price=108.92,
            diesel_price=96.45,
        ),
        NormalizedStation(
            id="nayara-nelamangala-nh48-09",
            name="Nayara Fuel Point Nelamangala",
            brand=FuelBrand.NAYARA,
            coco_status=CocoStatus.PRIVATE,
            coco_category=CocoCategory.NONE,
            address="NH-48 Tumkur Highway, Nelamangala Toll, Bengaluru Rural 562123",
            city="Bengaluru",
            highway_code="NH-48",
            lat=13.0997,
            lng=77.3936,
            fuel_grades_csv="PETROL,DIESEL",
            amenities_json=StationAmenities(free_air=True, open_24x7=True),
            fqi_score=72,
            fqi_delta_pct=-1.1,
            fqi_sample_count=14,
            fqi_confidence="MEDIUM",
            petrol_price=102.60,
            diesel_price=88.70,
        ),
        NormalizedStation(
            id="iocl-coco-vellore-nh48-10",
            name="IOCL COCO Vellore Bypass",
            brand=FuelBrand.IOCL,
            coco_status=CocoStatus.COCO_VERIFIED,
            coco_category=CocoCategory.PERMANENT,
            coco_source_url="https://iocl.com/coco-retail-outlets",
            coco_scraped_at=now,
            coco_confirmations=4,
            address="NH-48 Chennai-Bengaluru Highway, Katpadi Bypass, Vellore 632006",
            city="Vellore",
            highway_code="NH-48",
            lat=12.9362,
            lng=79.1390,
            fuel_grades_csv="PETROL,XP95,DIESEL",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, nitrogen=True, open_24x7=True, drinking_water=True,
            ),
            fqi_score=87,
            fqi_delta_pct=3.9,
            fqi_sample_count=31,
            fqi_confidence="HIGH",
            petrol_price=101.40,
            diesel_price=93.02,
            xp95_price=108.60,
        ),
        NormalizedStation(
            id="hpcl-coco-hosur-nh48-11",
            name="HPCL COCO Hosur SIPCOT",
            brand=FuelBrand.HPCL,
            coco_status=CocoStatus.COCO_SCRAPED,
            coco_category=CocoCategory.PERMANENT,
            coco_source_url="https://www.hindustanpetroleum.com/coco-outlets",
            coco_scraped_at=now,
            address="NH-48 Hosur Main Road, SIPCOT Phase 1, Hosur 635126",
            city="Hosur",
            highway_code="NH-48",
            lat=12.7495,
            lng=77.8104,
            fuel_grades_csv="PETROL,POWER,DIESEL,CNG",
            amenities_json=StationAmenities(
                clean_washroom=True, free_air=True, open_24x7=True, drinking_water=True, cng=True,
            ),
            fqi_score=82,
            fqi_delta_pct=2.2,
            fqi_sample_count=19,
            fqi_confidence="MEDIUM",
            petrol_price=101.18,
            diesel_price=92.80,
            cng_price=87.40,
        ),
        NormalizedStation(
            id="dealer-sri-lakshmi-marathahalli-12",
            name="Sri Lakshmi Venkateshwara Fuels (IOCL Dealer)",
            brand=FuelBrand.IOCL,
            coco_status=CocoStatus.DEALER,
            coco_category=CocoCategory.NONE,
            address="Old Airport Road, Marathahalli Bridge, Bengaluru 560037",
            city="Bengaluru",
            lat=12.9562,
            lng=77.7019,
            fuel_grades_csv="PETROL,DIESEL",
            amenities_json=StationAmenities(free_air=False, open_24x7=True),
            fqi_score=44,
            fqi_delta_pct=-12.4,
            fqi_sample_count=28,
            fqi_confidence="HIGH",
            scam_alert_count=5,
            petrol_price=102.86,
            diesel_price=88.94,
        ),
        NormalizedStation(
            id="dealer-highway-star-kengeri-nh275-13",
            name="Highway Star Petroleum (BPCL Dealer)",
            brand=FuelBrand.BPCL,
            coco_status=CocoStatus.DEALER,
            coco_category=CocoCategory.NONE,
            address="Mysuru Road NH-275, Kengeri Satellite Town, Bengaluru 560060",
            city="Bengaluru",
            highway_code="NH-275",
            lat=12.9079,
            lng=77.4847,
            fuel_grades_csv="PETROL,DIESEL",
            amenities_json=StationAmenities(free_air=True, open_24x7=True),
            fqi_score=51,
            fqi_delta_pct=-9.6,
            fqi_sample_count=24,
            fqi_confidence="HIGH",
            scam_alert_count=3,
            petrol_price=102.86,
            diesel_price=88.94,
        ),
        NormalizedStation(
            id="hpcl-disputed-peenya-14",
            name="HPCL Temp COCO Peenya 2nd Stage",
            brand=FuelBrand.HPCL,
            coco_status=CocoStatus.COCO_DISPUTED,
            coco_category=CocoCategory.TEMPORARY,
            coco_source_url="https://www.hindustanpetroleum.com/coco-outlets",
            coco_scraped_at=now,
            coco_confirmations=1,
            coco_disputes=3,
            address="Peenya Industrial Area 2nd Stage, Bengaluru 560058",
            city="Bengaluru",
            lat=13.0214,
            lng=77.5150,
            fuel_grades_csv="PETROL,DIESEL",
            amenities_json=StationAmenities(free_air=True, open_24x7=False),
            fqi_score=64,
            fqi_delta_pct=-4.3,
            fqi_sample_count=17,
            fqi_confidence="MEDIUM",
            scam_alert_count=1,
            petrol_price=102.86,
            diesel_price=88.94,
        ),
    ]


def build_seed_dataset(fixtures_dir: Path) -> list[NormalizedStation]:
    iocl = IoclCocoAdapter().parse_file(fixtures_dir / "iocl_coco_sample.html")
    bpcl = BpclCocoAdapter().parse_file(fixtures_dir / "bpcl_coco_sample.html")
    hpcl = HpclCocoAdapter().parse_file(fixtures_dir / "hpcl_coco_sample.pdf")

    overpass_payload = json.loads((fixtures_dir / "osm_overpass_sample.json").read_text(encoding="utf-8"))
    osm_nodes = parse_overpass_json(overpass_payload)

    scraped = deduplicate_and_snap(iocl + bpcl + hpcl, osm_nodes)

    # Enrich scraped COCO stations with realistic regional prices & elevated FQI baselines
    for idx, st in enumerate(scraped):
        st.petrol_price = round(102.86 - (idx % 3) * 0.12, 2)
        st.diesel_price = round(88.94 - (idx % 3) * 0.10, 2)
        if "XP95" in st.fuel_grades_csv or "SPEED" in st.fuel_grades_csv or "POWER" in st.fuel_grades_csv:
            st.xp95_price = round(109.80 + (idx % 3) * 0.25, 2)
        if "CNG" in st.fuel_grades_csv:
            st.cng_price = 89.20
            st.amenities_json.cng = True
        if idx % 2 == 0:
            st.amenities_json.nitrogen = True
        st.fqi_score = 81 + (idx % 7)
        st.fqi_delta_pct = round(1.8 + (idx % 5) * 0.6, 1)
        st.fqi_sample_count = 16 + idx * 3
        st.fqi_confidence = "HIGH" if st.fqi_sample_count >= 20 else "MEDIUM"

    combined = scraped + _curated_corridor_and_dealer_stations()
    return combined


def main() -> None:
    parser = argparse.ArgumentParser(description="TrueTank OMC COCO scraper & seed builder")
    parser.add_argument("--fixtures-dir", type=Path, default=Path(__file__).resolve().parent.parent / "fixtures")
    parser.add_argument("--output-dir", type=Path, default=Path(__file__).resolve().parent.parent / "output")
    parser.add_argument("--android-assets", type=Path, default=None)
    parser.add_argument("--supabase-seed", type=Path, default=None)
    args = parser.parse_args()

    stations = build_seed_dataset(args.fixtures_dir)
    json_path = export_json(stations, args.output_dir / "coco_stations_seed.json")
    sql_path = export_sql(stations, args.output_dir / "seed_coco_stations.sql")

    if args.android_assets:
        export_json(stations, args.android_assets / "coco_stations_seed.json")
    if args.supabase_seed:
        export_sql(stations, args.supabase_seed / "seed_coco_stations.sql")

    print(f"Exported {len(stations)} stations -> {json_path} and {sql_path}")


if __name__ == "__main__":
    main()

