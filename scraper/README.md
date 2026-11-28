# TrueTank OMC COCO Scraper

Python 3.11+ pipeline to ingest official Company Owned & Company Operated (COCO) retail outlet directories and PDFs from **IOCL**, **BPCL**, and **HPCL**, deduplicate & snap coordinates against OpenStreetMap Overpass (`amenity=fuel`), and export:

- `output/coco_stations_seed.json` (bundled in `/android-app/app/src/main/assets/`)
- `output/seed_coco_stations.sql` (Supabase/PostGIS idempotent upsert script)

## Usage

```bash
python -m venv .venv && source .venv/bin/activate
pip install -e ".[dev]"
pytest
```

