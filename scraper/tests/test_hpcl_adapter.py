from pathlib import Path

from truetank_scraper.adapters.hpcl_coco import HpclCocoAdapter
from truetank_scraper.models import CocoCategory, CocoStatus, FuelBrand

FIXTURES = Path(__file__).resolve().parent.parent / "fixtures"


def test_hpcl_pdf_parser_extracts_stations_from_fixture() -> None:
    adapter = HpclCocoAdapter()
    stations = adapter.parse_file(FIXTURES / "hpcl_coco_sample.pdf")

    assert len(stations) >= 3
    assert all(s.brand == FuelBrand.HPCL for s in stations)
    assert all(s.coco_status == CocoStatus.COCO_SCRAPED for s in stations)
    assert any("Jayanagar" in s.name for s in stations)
    assert any(s.coco_category == CocoCategory.TEMPORARY for s in stations)

