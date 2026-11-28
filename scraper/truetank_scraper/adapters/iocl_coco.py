"""Indian Oil Corporation Limited (IOCL) COCO outlet adapter."""

from __future__ import annotations

import re
from datetime import datetime, timezone
from typing import Optional

from bs4 import BeautifulSoup

from truetank_scraper.adapters.base import (
    BaseCocoAdapter,
    clean_text,
    infer_highway_code,
    parse_coco_category,
)
from truetank_scraper.models import FuelBrand, RawCocoStation


class IoclCocoAdapter(BaseCocoAdapter):
    brand = FuelBrand.IOCL
    default_source_url = "https://iocl.com/coco-retail-outlets"

    def parse_html(self, html: str, source_url: Optional[str] = None) -> list[RawCocoStation]:
        src = source_url or self.default_source_url
        soup = BeautifulSoup(html, "html.parser")
        stations: list[RawCocoStation] = []

        # Pattern 1: Structured directory table
        for table in soup.select("table"):
            headers = [clean_text(th.get_text()).lower() for th in table.select("tr th")]
            for tr in table.select("tbody tr, tr"):
                tds = [clean_text(td.get_text()) for td in tr.select("td")]
                if not tds:
                    continue
                if headers and len(tds) >= 4:
                    row = {headers[i]: tds[i] for i in range(min(len(headers), len(tds)))}
                    name = row.get("outlet name") or row.get("ro name") or row.get("name") or tds[1]
                    state = row.get("state") or "Karnataka"
                    div_office = row.get("divisional office") or row.get("do") or ""
                    city = row.get("city") or row.get("district") or ""
                    address = row.get("address") or ""
                    category = row.get("category") or row.get("type") or "PERMANENT"
                    lat_val = _try_float(row.get("lat"))
                    lng_val = _try_float(row.get("lng"))
                    grades_raw = row.get("fuel grades") or row.get("products") or ""
                else:
                    # Fallback positional columns: [Sl, State, DO, Outlet Name, City, Address, Category]
                    if len(tds) < 6:
                        continue
                    state, div_office, name, city, address = tds[1], tds[2], tds[3], tds[4], tds[5]
                    category = tds[6] if len(tds) > 6 else "PERMANENT"
                    lat_val, lng_val, grades_raw = None, None, ""

                if not name:
                    continue

                grades = _parse_grades(grades_raw, default=["PETROL", "XP95", "DIESEL"])
                stations.append(
                    RawCocoStation(
                        name=name,
                        brand=FuelBrand.IOCL,
                        state=state,
                        divisional_office=div_office,
                        address=address,
                        city=city,
                        highway_code=infer_highway_code(f"{name} {address}"),
                        coco_category=parse_coco_category(category),
                        source_url=src,
                        scraped_at=datetime.now(timezone.utc),
                        lat=lat_val,
                        lng=lng_val,
                        fuel_grades=grades,
                    )
                )

        # Pattern 2: Card-based IOCL locator blocks
        if not stations:
            for card in soup.select(".coco-outlet-card, [data-brand='IOCL']"):
                name = clean_text(card.select_one(".outlet-name").get_text()) if card.select_one(".outlet-name") else ""
                address = clean_text(card.select_one(".outlet-address").get_text()) if card.select_one(".outlet-address") else ""
                city = clean_text(card.select_one(".outlet-city").get_text()) if card.select_one(".outlet-city") else ""
                state = clean_text(card.select_one(".outlet-state").get_text()) if card.select_one(".outlet-state") else "Karnataka"
                div_office = clean_text(card.select_one(".outlet-do").get_text()) if card.select_one(".outlet-do") else ""
                cat_text = clean_text(card.select_one(".outlet-category").get_text()) if card.select_one(".outlet-category") else "PERMANENT"
                if name and address:
                    stations.append(
                        RawCocoStation(
                            name=name,
                            brand=FuelBrand.IOCL,
                            state=state,
                            divisional_office=div_office,
                            address=address,
                            city=city or state,
                            highway_code=infer_highway_code(f"{name} {address}"),
                            coco_category=parse_coco_category(cat_text),
                            source_url=src,
                            fuel_grades=["PETROL", "XP95", "DIESEL"],
                        )
                    )
        return stations


def _try_float(raw: Optional[str]) -> Optional[float]:
    if not raw:
        return None
    try:
        return float(raw)
    except ValueError:
        return None


def _parse_grades(raw: str, default: list[str]) -> list[str]:
    if not raw:
        return default
    parts = [p.strip().upper() for p in re.split(r"[,/|]", raw) if p.strip()]
    return parts or default

