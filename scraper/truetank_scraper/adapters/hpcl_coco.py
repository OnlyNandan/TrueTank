"""Hindustan Petroleum Corporation Limited (HPCL) COCO outlet adapter (PDF + HTML)."""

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


class HpclCocoAdapter(BaseCocoAdapter):
    brand = FuelBrand.HPCL
    default_source_url = "https://www.hindustanpetroleum.com/coco-outlets"

    def parse_html(self, html: str, source_url: Optional[str] = None) -> list[RawCocoStation]:
        src = source_url or self.default_source_url
        soup = BeautifulSoup(html, "html.parser")
        stations: list[RawCocoStation] = []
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
                name = row.get("outlet name") or row.get("ro name") or tds[1]
                state = row.get("state") or "Karnataka"
                region = row.get("regional office") or row.get("divisional office") or ""
                city = row.get("city") or row.get("district") or ""
                address = row.get("address") or ""
                cat = row.get("category") or row.get("coco type") or "PERMANENT"
                if name and address:
                    stations.append(
                        RawCocoStation(
                            name=name,
                            brand=FuelBrand.HPCL,
                            state=state,
                            divisional_office=region,
                            address=address,
                            city=city or state,
                            highway_code=infer_highway_code(f"{name} {address}"),
                            coco_category=parse_coco_category(cat),
                            source_url=src,
                            fuel_grades=["PETROL", "POWER", "DIESEL"],
                        )
                    )
        return stations

    def _lines_to_stations(self, lines: list[str], source_url: str) -> list[RawCocoStation]:
        """Fallback line parser for HPCL state-wise PDF circulars lacking grid borders.

        Expected pipe or multi-space delimited rows:
        SL | STATE | REGIONAL OFFICE | OUTLET NAME | CITY | ADDRESS | CATEGORY
        """
        stations: list[RawCocoStation] = []
        for line in lines:
            stripped = line.strip()
            if not stripped or stripped.upper().startswith(("SL", "SR", "HPCL", "STATE")):
                continue
            if "|" in stripped:
                parts = [clean_text(p) for p in stripped.split("|")]
            else:
                parts = [clean_text(p) for p in re.split(r"\s{2,}", stripped)]

            if len(parts) < 6:
                continue
            if not re.match(r"^\d+$", parts[0]):
                continue
            state = parts[1]
            div_office = parts[2]
            name = parts[3]
            city = parts[4]
            address = parts[5]
            cat = parts[6] if len(parts) > 6 else "PERMANENT"
            stations.append(
                RawCocoStation(
                    name=name,
                    brand=FuelBrand.HPCL,
                    state=state,
                    divisional_office=div_office,
                    address=address,
                    city=city,
                    highway_code=infer_highway_code(f"{name} {address}"),
                    coco_category=parse_coco_category(cat),
                    source_url=source_url,
                    scraped_at=datetime.now(timezone.utc),
                    fuel_grades=["PETROL", "POWER", "DIESEL"],
                )
            )
        return stations

