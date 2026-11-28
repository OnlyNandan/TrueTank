"""Bharat Petroleum Corporation Limited (BPCL) COCO outlet adapter."""

from __future__ import annotations

import json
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


class BpclCocoAdapter(BaseCocoAdapter):
    brand = FuelBrand.BPCL
    default_source_url = "https://www.bharatpetroleum.in/our-businesses/fuels-and-services/coco-outlets.aspx"

    def parse_html(self, html: str, source_url: Optional[str] = None) -> list[RawCocoStation]:
        src = source_url or self.default_source_url
        soup = BeautifulSoup(html, "html.parser")
        stations: list[RawCocoStation] = []

        # Support embedded JSON script tag if present on BPCL locator pages
        script = soup.select_one("script#bpcl-coco-data[type='application/json']")
        if script and script.string:
            payload = json.loads(script.string)
            for item in payload.get("outlets", []):
                stations.append(
                    RawCocoStation(
                        name=clean_text(item["name"]),
                        brand=FuelBrand.BPCL,
                        state=clean_text(item.get("state", "Karnataka")),
                        divisional_office=clean_text(item.get("territory", "")),
                        address=clean_text(item["address"]),
                        city=clean_text(item.get("city", "")),
                        highway_code=infer_highway_code(
                            f"{item.get('name', '')} {item.get('address', '')}"
                        ),
                        coco_category=parse_coco_category(item.get("category", "PERMANENT")),
                        source_url=src,
                        scraped_at=datetime.now(timezone.utc),
                        lat=item.get("lat"),
                        lng=item.get("lng"),
                        fuel_grades=item.get("grades", ["PETROL", "SPEED", "DIESEL"]),
                    )
                )
            return stations

        for table in soup.select("table"):
            headers = [clean_text(th.get_text()).lower() for th in table.select("tr th")]
            for tr in table.select("tbody tr, tr"):
                tds = [clean_text(td.get_text()) for td in tr.select("td")]
                if not tds or len(tds) < 4:
                    continue
                row = (
                    {headers[i]: tds[i] for i in range(min(len(headers), len(tds)))}
                    if headers
                    else {}
                )
                name = row.get("outlet name") or row.get("coco name") or row.get("name") or tds[1]
                state = row.get("state") or "Karnataka"
                territory = row.get("territory") or row.get("divisional office") or ""
                city = row.get("city") or row.get("district") or ""
                address = row.get("address") or tds[-2]
                cat = row.get("category") or row.get("status") or "PERMANENT"
                grades_raw = row.get("products") or row.get("fuel grades") or ""
                grades = (
                    [g.strip().upper() for g in re.split(r"[,/|]", grades_raw) if g.strip()]
                    if grades_raw
                    else ["PETROL", "SPEED", "DIESEL"]
                )
                stations.append(
                    RawCocoStation(
                        name=name,
                        brand=FuelBrand.BPCL,
                        state=state,
                        divisional_office=territory,
                        address=address,
                        city=city,
                        highway_code=infer_highway_code(f"{name} {address}"),
                        coco_category=parse_coco_category(cat),
                        source_url=src,
                        fuel_grades=grades,
                    )
                )
        return stations

