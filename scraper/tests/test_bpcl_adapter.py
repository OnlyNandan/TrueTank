from pathlib import Path

from truetank_scraper.adapters.bpcl_coco import BpclCocoAdapter
from truetank_scraper.models import CocoCategory, CocoStatus, FuelBrand

FIXTURES = Path(__file__).resolve().parent.parent / "fixtures"


def test_bpcl_html_parser_extracts_permanent_and_temp_coco() -> None:
    adapter = BpclCocoAdapter()
    stations = adapter.parse_file(FIXTURES / "bpcl_coco_sample.html")

    assert len(stations) == 4
    assert all(s.brand == FuelBrand.BPCL for s in stations)
    assert all(s.coco_status == CocoStatus.COCO_SCRAPED for s in stations)

    ecity = stations[1]
    assert ecity.highway_code == "NH-48"
    assert "CNG" in ecity.fuel_grades

    mandya = stations[2]
    assert mandya.highway_code == "NH-275"
    assert mandya.coco_category == CocoCategory.PERMANENT

    krishnagiri = stations[3]
    assert krishnagiri.coco_category == CocoCategory.TEMPORARY


def test_bpcl_embedded_json_script_supported() -> None:
    html = """
    <html><body>
      <script id="bpcl-coco-data" type="application/json">
        {"outlets": [{"name": "BPCL COCO Koramangala", "state": "Karnataka", "city": "Bengaluru", "address": "NH-44 Silk Board", "category": "Temporary"}]}
      </script>
    </body></html>
    """
    stations = BpclCocoAdapter().parse_html(html)
    assert len(stations) == 1
    assert stations[0].coco_category == CocoCategory.TEMPORARY
    assert stations[0].highway_code == "NH-44"

