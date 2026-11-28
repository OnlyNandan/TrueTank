import json
from pathlib import Path

from truetank_scraper.cli import build_seed_dataset
from truetank_scraper.exporter import export_json, export_sql

FIXTURES = Path(__file__).resolve().parent.parent / "fixtures"


def test_build_and_export_seed_dataset(tmp_path: Path) -> None:
    stations = build_seed_dataset(FIXTURES)

    assert len(stations) >= 20
    statuses = {s.coco_status.value for s in stations}
    assert {"COCO_SCRAPED", "COCO_VERIFIED", "COCO_DISPUTED", "DEALER", "PRIVATE"}.issubset(statuses)

    brands = {s.brand.value for s in stations}
    assert {"IOCL", "BPCL", "HPCL", "SHELL", "JIO_BP", "NAYARA"}.issubset(brands)

    json_file = export_json(stations, tmp_path / "coco_stations_seed.json")
    sql_file = export_sql(stations, tmp_path / "seed_coco_stations.sql")

    parsed = json.loads(json_file.read_text(encoding="utf-8"))
    assert parsed["station_count"] == len(stations)
    assert len(parsed["stations"]) == len(stations)

    sql_text = sql_file.read_text(encoding="utf-8")
    assert "INSERT INTO public.stations" in sql_text
    assert "ON CONFLICT (id) DO UPDATE" in sql_text
    assert "COCO_VERIFIED" in sql_text

