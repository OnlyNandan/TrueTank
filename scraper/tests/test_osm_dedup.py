import json
from pathlib import Path

from truetank_scraper.adapters.bpcl_coco import BpclCocoAdapter
from truetank_scraper.adapters.iocl_coco import IoclCocoAdapter
from truetank_scraper.models import CocoStatus, FuelBrand, RawCocoStation
from truetank_scraper.osm_dedup import deduplicate_and_snap, parse_overpass_json

FIXTURES = Path(__file__).resolve().parent.parent / "fixtures"


def test_osm_dedup_snaps_coordinates_and_drops_duplicates() -> None:
    iocl = IoclCocoAdapter().parse_file(FIXTURES / "iocl_coco_sample.html")
    bpcl = BpclCocoAdapter().parse_file(FIXTURES / "bpcl_coco_sample.html")

    # Inject a near-duplicate IOCL Hebbal record
    dup = RawCocoStation(
        name="IOCL COCO Hebbal Ring Road",
        brand=FuelBrand.IOCL,
        state="Karnataka",
        address="Outer Ring Road Hebbal Bengaluru",
        city="Bengaluru",
        source_url="https://iocl.com/duplicate",
    )

    overpass = json.loads((FIXTURES / "osm_overpass_sample.json").read_text(encoding="utf-8"))
    osm_nodes = parse_overpass_json(overpass)

    result = deduplicate_and_snap(iocl + [dup] + bpcl, osm_nodes)

    # 4 IOCL (duplicate dropped) + 4 BPCL = 8
    assert len(result) == 8
    assert all(s.coco_status == CocoStatus.COCO_SCRAPED for s in result)

    hebbal = next(s for s in result if "Hebbal" in s.name)
    assert hebbal.osm_matched is True
    assert hebbal.osm_id == 910001001
    assert abs(hebbal.lat - 13.035821) < 1e-5
    assert abs(hebbal.lng - 77.597042) < 1e-5

    mandya = next(s for s in result if "Mandya" in s.name)
    assert mandya.osm_matched is True
    assert mandya.osm_id == 910001006

