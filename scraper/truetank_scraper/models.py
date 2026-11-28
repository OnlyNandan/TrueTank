"""Pydantic models for TrueTank OMC COCO scraper and seed generation."""

from __future__ import annotations

from datetime import datetime, timezone
from enum import Enum
from typing import Optional

from pydantic import BaseModel, Field


class FuelBrand(str, Enum):
    IOCL = "IOCL"
    BPCL = "BPCL"
    HPCL = "HPCL"
    SHELL = "SHELL"
    JIO_BP = "JIO_BP"
    NAYARA = "NAYARA"
    OTHER = "OTHER"


class CocoStatus(str, Enum):
    COCO_VERIFIED = "COCO_VERIFIED"
    COCO_SCRAPED = "COCO_SCRAPED"
    COCO_DISPUTED = "COCO_DISPUTED"
    DEALER = "DEALER"
    PRIVATE = "PRIVATE"


class CocoCategory(str, Enum):
    PERMANENT = "PERMANENT"
    TEMPORARY = "TEMPORARY"
    NONE = "NONE"


class RawCocoStation(BaseModel):
    name: str
    brand: FuelBrand
    state: str
    divisional_office: str = ""
    address: str
    city: str
    highway_code: Optional[str] = None
    coco_category: CocoCategory = CocoCategory.PERMANENT
    coco_status: CocoStatus = CocoStatus.COCO_SCRAPED
    source_url: str
    scraped_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
    lat: Optional[float] = None
    lng: Optional[float] = None
    fuel_grades: list[str] = Field(default_factory=lambda: ["PETROL", "DIESEL"])


class OsmFuelNode(BaseModel):
    osm_id: int
    name: str = ""
    brand: str = ""
    operator: str = ""
    address: str = ""
    city: str = ""
    lat: float
    lng: float


class StationAmenities(BaseModel):
    clean_washroom: bool = False
    free_air: bool = True
    nitrogen: bool = False
    open_24x7: bool = False
    drinking_water: bool = False
    cafe: bool = False
    cng: bool = False
    ev_fast: bool = False


class NormalizedStation(BaseModel):
    id: str
    name: str
    brand: FuelBrand
    coco_status: CocoStatus
    coco_category: CocoCategory = CocoCategory.NONE
    coco_source_url: Optional[str] = None
    coco_scraped_at: Optional[datetime] = None
    coco_confirmations: int = 0
    coco_disputes: int = 0
    address: str
    city: str
    state: str = "Karnataka"
    divisional_office: str = ""
    highway_code: Optional[str] = None
    lat: float
    lng: float
    fuel_grades_csv: str = "PETROL,DIESEL"
    amenities_json: StationAmenities = Field(default_factory=StationAmenities)
    fqi_score: int = 75
    fqi_delta_pct: float = 0.0
    fqi_sample_count: int = 0
    fqi_confidence: str = "LOW"
    scam_alert_count: int = 0
    osm_matched: bool = False
    osm_id: Optional[int] = None
    petrol_price: Optional[float] = None
    diesel_price: Optional[float] = None
    xp95_price: Optional[float] = None
    cng_price: Optional[float] = None

