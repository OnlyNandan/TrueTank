"""Shared adapter utilities for OMC COCO HTML and PDF parsing."""

from __future__ import annotations

import io
import re
from abc import ABC, abstractmethod
from datetime import datetime, timezone
from pathlib import Path
from typing import Optional

import httpx
import pdfplumber

from truetank_scraper.models import CocoCategory, FuelBrand, RawCocoStation


def clean_text(value: Optional[str]) -> str:
    if not value:
        return ""
    return re.sub(r"\s+", " ", value).strip()


def infer_highway_code(text: str) -> Optional[str]:
    match = re.search(r"\b(NH|SH)[-\s]?(\d{1,3}[A-Z]?)\b", text.upper())
    if not match:
        return None
    return f"{match.group(1)}-{match.group(2)}"


def parse_coco_category(text: str) -> CocoCategory:
    upper = text.upper()
    if "TEMP" in upper or "ADHOC" in upper or "T-COCO" in upper:
        return CocoCategory.TEMPORARY
    return CocoCategory.PERMANENT


class BaseCocoAdapter(ABC):
    brand: FuelBrand
    default_source_url: str

    def __init__(self, timeout: float = 20.0) -> None:
        self.timeout = timeout

    def fetch_bytes(self, url: str) -> bytes:
        with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
            resp = client.get(url)
            resp.raise_for_status()
            return resp.content

    def parse_file(self, path: Path, source_url: Optional[str] = None) -> list[RawCocoStation]:
        src = source_url or self.default_source_url
        if path.suffix.lower() == ".pdf":
            return self.parse_pdf_bytes(path.read_bytes(), source_url=src)
        return self.parse_html(path.read_text(encoding="utf-8"), source_url=src)

    @abstractmethod
    def parse_html(self, html: str, source_url: Optional[str] = None) -> list[RawCocoStation]:
        """Parse an OMC HTML directory page into RawCocoStation records."""

    def parse_pdf_bytes(
        self, pdf_bytes: bytes, source_url: Optional[str] = None
    ) -> list[RawCocoStation]:
        """Default PDF table extractor for state-wise OMC COCO PDF circulars."""
        src = source_url or self.default_source_url
        records: list[RawCocoStation] = []
        with pdfplumber.open(io.BytesIO(pdf_bytes)) as pdf:
            for page in pdf.pages:
                tables = page.extract_tables() or []
                for table in tables:
                    records.extend(self._rows_to_stations(table, src))
                if not tables:
                    text = page.extract_text() or ""
                    records.extend(self._lines_to_stations(text.splitlines(), src))
        return records

    def _rows_to_stations(
        self, rows: list[list[Optional[str]]], source_url: str
    ) -> list[RawCocoStation]:
        stations: list[RawCocoStation] = []
        if not rows:
            return stations
        headers = [clean_text(c).lower() for c in rows[0]]
        for row in rows[1:]:
            cells = [clean_text(c) for c in row]
            if not any(cells):
                continue
            station = self._map_table_row(headers, cells, source_url)
            if station is not None:
                stations.append(station)
        return stations

    def _map_table_row(
        self, headers: list[str], cells: list[str], source_url: str
    ) -> Optional[RawCocoStation]:
        row_dict = {
            headers[i]: cells[i]
            for i in range(min(len(headers), len(cells)))
        }
        name = (
            row_dict.get("outlet name")
            or row_dict.get("ro name")
            or row_dict.get("station name")
            or row_dict.get("name")
            or ""
        )
        address = row_dict.get("address") or row_dict.get("location") or ""
        city = row_dict.get("city") or row_dict.get("district") or ""
        state = row_dict.get("state") or "Karnataka"
        div_office = row_dict.get("divisional office") or row_dict.get("division") or ""
        cat_raw = row_dict.get("category") or row_dict.get("coco type") or "PERMANENT"

        if not name or not address:
            return None

        return RawCocoStation(
            name=name,
            brand=self.brand,
            state=state,
            divisional_office=div_office,
            address=address,
            city=city or state,
            highway_code=infer_highway_code(f"{name} {address}"),
            coco_category=parse_coco_category(cat_raw),
            source_url=source_url,
            scraped_at=datetime.now(timezone.utc),
        )

    def _lines_to_stations(self, lines: list[str], source_url: str) -> list[RawCocoStation]:
        return []

