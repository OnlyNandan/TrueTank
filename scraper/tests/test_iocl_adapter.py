from pathlib import Path

from truetank_scraper.adapters.iocl_coco import IoclCocoAdapter
from truetank_scraper.models import CocoCategory, CocoStatus, FuelBrand

FIXTURES = Path(__file__).resolve().parent.parent / "fixtures"


def test_iocl_html_parser_extracts_coco_outlets() -> None:
    adapter = IoclCocoAdapter()
    stations = adapter.parse_file(FIXTURES / "iocl_coco_sample.html")

    assert len(stations) == 4
    assert all(s.brand == FuelBrand.IOCL for s in stations)
    assert all(s.coco_status == CocoStatus.COCO_SCRAPED for s in stations)

    hebbal = stations[0]
    assert "Hebbal" in hebbal.name
    assert hebbal.city == "Bengaluru"
    assert hebbal.highway_code == "NH-44"
    assert hebbal.coco_category == CocoCategory.PERMANENT
    assert "XP95" in hebbal.fuel_grades

    bidadi = stations[2]
    assert bidadi.highway_code == "NH-275"

    devanahalli = stations[3]
    assert devanahalli.coco_category == CocoCategory.TEMPORARY

