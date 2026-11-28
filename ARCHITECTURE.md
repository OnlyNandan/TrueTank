# TrueTank — System Architecture & Implementation Plan

**Package:** `com.truetank.app`  
**Platform:** Android Native (`minSdk = 26`, `targetSdk = 35`) + Python 3.11+ OMC Scraper + Supabase/PostGIS Backend  
**Mode:** Offline-First (100% functional offline on first launch; seamless cloud sync when `SUPABASE_URL` and `SUPABASE_ANON_KEY` are supplied in `local.properties`)

---

## 1. Monorepo Layout & Complete Directory Tree

```text
True Tank/
├── ARCHITECTURE.md
├── android-app/
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradle.properties
│   ├── local.properties.example
│   ├── gradle/
│   │   ├── libs.versions.toml
│   │   └── wrapper/
│   │       └── gradle-wrapper.properties
│   └── app/
│       ├── build.gradle.kts
│       ├── proguard-rules.pro
│       └── src/
│           ├── main/
│           │   ├── AndroidManifest.xml
│           │   ├── assets/
│           │   │   ├── coco_stations_seed.json
│           │   │   ├── sample_seed_data.json
│           │   │   ├── map_style_dark.json
│           │   │   └── map_style_light.json
│           │   ├── res/
│           │   │   ├── drawable/
│           │   │   ├── font/
│           │   │   ├── mipmap-*/
│           │   │   ├── values/
│           │   │   │   ├── colors.xml
│           │   │   │   ├── strings.xml
│           │   │   │   └── themes.xml
│           │   │   └── xml/
│           │   │       └── file_paths.xml
│           │   └── java/com/truetank/app/
│           │       ├── TrueTankApp.kt
│           │       ├── MainActivity.kt
│           │       ├── di/
│           │       │   ├── AppModule.kt
│           │       │   ├── DatabaseModule.kt
│           │       │   ├── NetworkModule.kt
│           │       │   └── OcrModule.kt
│           │       ├── domain/
│           │       │   ├── model/
│           │       │   │   ├── UserProfile.kt
│           │       │   │   ├── Vehicle.kt
│           │       │   │   ├── Station.kt
│           │       │   │   ├── StationPrice.kt
│           │       │   │   ├── RefuelLog.kt
│           │       │   │   ├── StationVerification.kt
│           │       │   │   ├── MaintenanceExpense.kt
│           │       │   │   ├── SyncStatus.kt
│           │       │   │   └── Enums.kt
│           │       │   ├── engine/
│           │       │   │   ├── MileageEngine.kt
│           │       │   │   ├── FqiEngine.kt
│           │       │   │   └── AnomalyEngine.kt
│           │       │   ├── ocr/
│           │       │   │   ├── ReceiptParser.kt
│           │       │   │   ├── SevenSegmentRecognizer.kt
│           │       │   │   └── MlKitSevenSegmentRecognizer.kt
│           │       │   ├── csv/
│           │       │   │   └── FuelioCsvCodec.kt
│           │       │   └── repository/
│           │       │       ├── StationRepository.kt
│           │       │       ├── RefuelRepository.kt
│           │       │       ├── VehicleRepository.kt
│           │       │       ├── MaintenanceRepository.kt
│           │       │       └── CommunityRepository.kt
│           │       ├── data/
│           │       │   ├── local/
│           │       │   │   ├── TrueTankDatabase.kt
│           │       │   │   ├── DatabaseSeeder.kt
│           │       │   │   ├── Converters.kt
│           │       │   │   ├── entity/
│           │       │   │   │   ├── UserEntity.kt
│           │       │   │   │   ├── VehicleEntity.kt
│           │       │   │   │   ├── StationEntity.kt
│           │       │   │   │   ├── StationPriceEntity.kt
│           │       │   │   │   ├── RefuelLogEntity.kt
│           │       │   │   │   ├── StationVerificationEntity.kt
│           │       │   │   │   └── MaintenanceExpenseEntity.kt
│           │       │   │   └── dao/
│           │       │       ├── UserDao.kt
│           │       │       ├── VehicleDao.kt
│           │       │       ├── StationDao.kt
│           │       │       ├── StationPriceDao.kt
│           │       │       ├── RefuelLogDao.kt
│           │       │       ├── StationVerificationDao.kt
│           │       │       └── MaintenanceExpenseDao.kt
│           │       │   ├── remote/
│           │       │   │   ├── SupabaseConfig.kt
│           │       │   │   ├── SupabaseRestClient.kt
│           │       │   │   ├── SupabaseStorageClient.kt
│           │       │   │   └── dto/
│           │       │       └── SupabaseDtos.kt
│           │       │   ├── mapper/
│           │       │   │   └── EntityMappers.kt
│           │       │   ├── repository/
│           │       │   │   ├── StationRepositoryImpl.kt
│           │       │   │   ├── RefuelRepositoryImpl.kt
│           │       │   │   ├── VehicleRepositoryImpl.kt
│           │       │   │   ├── MaintenanceRepositoryImpl.kt
│           │       │   │   └── CommunityRepositoryImpl.kt
│           │       │   └── location/
│           │       │       └── LocationService.kt
│           │       ├── worker/
│           │       │   ├── SyncWorker.kt
│           │       │   ├── MaintenanceReminderWorker.kt
│           │       │   └── TrashPurgeWorker.kt
│           │       └── ui/
│           │           ├── theme/
│           │           │   ├── Color.kt
│           │           │   ├── Theme.kt
│           │           │   └── Type.kt
│           │           ├── navigation/
│           │           │   ├── TrueTankNavHost.kt
│           │           │   └── BottomNavItem.kt
│           │           ├── components/
│           │           │   ├── FqiBadge.kt
│           │           │   ├── CocoBadge.kt
│           │           │   ├── TelemetryCard.kt
│           │           │   ├── AnomalyBanner.kt
│           │           │   └── Charts.kt
│           │           ├── map/
│           │           │   ├── MapScreen.kt
│           │           │   ├── MapViewModel.kt
│           │           │   ├── StationBottomSheet.kt
│           │           │   └── SignboardVerificationDialog.kt
│           │           ├── dashboard/
│           │           │   ├── DashboardScreen.kt
│           │           │   └── DashboardViewModel.kt
│           │           ├── scan/
│           │           │   ├── QuickScanScreen.kt
│           │           │   ├── QuickScanViewModel.kt
│           │           │   ├── CameraPreviewPane.kt
│           │           │   └── RoiOverlay.kt
│           │           ├── garage/
│           │           │   ├── GarageScreen.kt
│           │           │   ├── GarageViewModel.kt
│           │           │   ├── FuelioImportDialog.kt
│           │           │   └── TrashBinSheet.kt
│           │           └── community/
│           │               ├── CommunityScreen.kt
│           │               └── CommunityViewModel.kt
│           └── test/
│               └── java/com/truetank/app/
│                   ├── domain/engine/
│                   │   ├── MileageEngineTest.kt
│                   │   ├── FqiEngineTest.kt
│           │       │   └── AnomalyEngineTest.kt
│                   ├── domain/ocr/
│                   │   └── ReceiptParserTest.kt
│                   └── domain/csv/
│                       └── FuelioCsvCodecTest.kt
├── scraper/
│   ├── pyproject.toml
│   ├── README.md
│   ├── truetank_scraper/
│   │   ├── __init__.py
│   │   ├── models.py
│   │   ├── adapters/
│   │   │   ├── __init__.py
│   │   │   ├── base.py
│   │   │   ├── iocl_coco.py
│           │   ├── bpcl_coco.py
│   │   │   └── hpcl_coco.py
│   │   ├── osm_dedup.py
│   │   ├── exporter.py
│   │   └── cli.py
│   ├── fixtures/
│   │   ├── iocl_coco_sample.html
│   │   ├── bpcl_coco_sample.html
│   │   ├── hpcl_coco_sample.pdf
│   │   └── osm_overpass_sample.json
│   ├── output/
│   │   ├── coco_stations_seed.json
│   │   └── seed_coco_stations.sql
│   └── tests/
│       ├── test_iocl_adapter.py
│       ├── test_bpcl_adapter.py
│       ├── test_hpcl_adapter.py
│       ├── test_osm_dedup.py
│       └── test_exporter.py
└── supabase/
    ├── config.toml
    ├── migrations/
    │   ├── 001_initial_schema.sql
    │   ├── 002_rls_policies.sql
    │   └── 003_rpc_functions.sql
    └── seed/
        └── seed_coco_stations.sql
```

---

## 2. Clean Architecture Layers (`/android-app`)

TrueTank strictly enforces unidirectional dependencies: **`ui` → `domain` ← `data`**.

1. **Domain Layer (`domain/`)**
   - Pure Kotlin with zero Android/Room/Retrofit dependencies (enabling fast, deterministic JUnit 5 JVM unit testing).
   - **Models**: Immutable data classes (`Station`, `RefuelLog`, `Vehicle`, `MaintenanceExpense`, `StationVerification`, `StationPrice`, `UserProfile`).
   - **Engines**:
     - `MileageEngine`: Computes tank-to-tank mileage ($M_t$), handles partial fill-up volume accumulation, enforces the strict previous-station FQI attribution rule, and handles `missedPrevious` baseline resets.
     - `FqiEngine`: Computes per-vehicle driving-mode trimmed baseline ($B_{v,c}$), relative mileage deviation ($\Delta_i \in [-35\%, +25\%]$), sample confidence weights ($w_i = w_{\text{proof}} \times w_{\text{trust}} \times w_{\text{recency}}$), and Bayesian-shrunk FQI scores (`0–100`).
     - `AnomalyEngine`: Enforces BIS BS-VI density compliance (`720.0–775.0 kg/m³` Petrol; `810.0–845.0 kg/m³` Diesel) and performs Fuel-vs-Vehicle root-cause attribution when $\Delta_i \le -10\%$.
   - **OCR & Codecs**: `ReceiptParser`, `SevenSegmentRecognizer` (extensible interface), and `FuelioCsvCodec`.
   - **Repository Interfaces**: Reactive `Flow`-returning contracts consumed by ViewModels.

2. **Data Layer (`data/`)**
   - **Local Storage (Single Source of Truth)**: Room SQLite (`TrueTankDatabase`) with 7 entities (`users`, `vehicles`, `stations`, `station_prices`, `refuel_logs`, `station_verifications`, `maintenance_expenses`).
   - **Deadlock-Free Asset Pre-Seeding**: `DatabaseSeeder` (suspend helper invoked on app startup without circular Hilt DAO injection inside `RoomDatabase.Callback.onCreate()`) populates Room transactionally from `assets/coco_stations_seed.json` and `assets/sample_seed_data.json` (20+ stations across Bengaluru & South India corridors, 2 vehicles, 20+ historical logs) and exposes `isSeeded: StateFlow<Boolean>` so screens never flash empty on first launch.
   - **Remote Sync**: `SupabaseRestClient` + `SupabaseStorageClient` gated by `SupabaseConfig.isConfigured` (reads `BuildConfig.SUPABASE_URL` and `BuildConfig.SUPABASE_ANON_KEY` injected from `local.properties`).
   - **Verified MapLibre Style Assets**: Bundles `assets/map_style_dark.json` and `assets/map_style_light.json` wired to OpenFreeMap's verified vector tile endpoint (`https://tiles.openfreemap.org/planet`), with graceful offline fallback background/layer styling so the map never renders blank.
   - **Build Hygiene**: `settings.gradle.kts` sets `rootProject.name = "truetank"` (avoiding spaces in Gradle project/script references), and `app/build.gradle.kts` configures `testOptions { unitTests.all { it.useJUnitPlatform() } }` for JUnit 5 execution.
   - **Location**: `LocationService` wrapping `FusedLocationProviderClient` for nearest-station auto-selection (<200m OCR proof, <150m COCO signboard verification).

3. **Presentation Layer (`ui/`)**
   - Jetpack Compose Material 3 with Automotive Cockpit Obsidian theme (`#0B0F14` background, `#131A22` surface, `#1E293B` hairline borders, `JetBrains Mono` tabular numerals) + Light Mode toggle.
   - MVVM + Unidirectional Data Flow (`StateFlow<UiState>` + sealed `UiEvent` / `UiAction`).
   - 5-Tab Bottom Bar (`Map`, `Dashboard`, raised `+ Scan` FAB, `Garage`, `Community`).

4. **Background Workers (`worker/`)**
   - `SyncWorker`: Periodic + on-demand `CoroutineWorker` with `NetworkType.CONNECTED` constraint and exponential backoff.
   - `MaintenanceReminderWorker`: Daily check for due/overdue Insurance, PUC, Service, Tyres, or FASTag reminders via local notifications.
   - `TrashPurgeWorker`: Permanently purges soft-deleted `vehicles` and `refuel_logs` older than 30 days.

---

## 3. Room-to-Supabase Sync State Machine

Every mutable Room entity carries `syncStatus: SyncStatus` (`PENDING`, `SYNCED`, `FAILED`), `updatedAt: Long`, and soft-delete flags (`isDeleted`, `deletedAt`) where applicable.

```text
  [Local Write / Edit / Soft-Delete]
                 │
                 ▼
            ┌─────────┐
            │ PENDING │ ◄─── Immediate UI update via Room Flow
            └────┬────┘
                 │ Enqueue SyncWorker (WorkManager, Connected Network)
                 ▼
       Supabase Configured?
         ├── NO  ──► Remain PENDING (app runs 100% offline; visible in Sync Queue)
         └── YES ──► Push delta rows in dependency order:
                     1. users -> 2. vehicles -> 3. stations/verifications ->
                     4. refuel_logs -> 5. station_prices -> 6. maintenance_expenses
                        │
          ┌─────────────┴─────────────┐
          │ HTTP 2xx / Upsert OK      │ Network / 5xx / 4xx Error
          ▼                           ▼
     ┌────────┐                  ┌────────┐
     │ SYNCED │                  │ FAILED │ ──► Exponential Backoff Retry (30s..1h)
     └────┬───┘                  └────────┘     (User can also trigger Manual Retry)
          │
          ▼
   Pull remote updates (`updated_at > lastSyncTimestamp`)
   & invoke `recalculate_station_fqi` RPC for affected stations
```

**Conflict Resolution, Auth Migration & Privacy Safeguards:**
- **Offline-to-Auth User Migration**: On first Supabase sign-in, an atomic Room `@Transaction` `rebindLocalUserId(authUserId: String)` rewrites `user_id` (and `id` on `users` / `reported_by` on `station_prices`) across `users`, `vehicles`, `refuel_logs`, `maintenance_expenses`, `station_prices`, and `station_verifications`, marking all rebound records `PENDING` so strict `auth.uid() = user_id` RLS policies accept pre-auth offline history cleanly.
- **Last-Write-Wins (LWW)** per row using UTC epoch `updated_at`, with **local `is_deleted` tombstones** preserved for 30 days before `TrashPurgeWorker` hard-deletes locally.
- **Signboard Photos**: Compressed JPEG (`<= 1024px`, EXIF stripped except orientation) uploaded to Supabase Storage `coco-signboards` bucket **only** for `COCO_SIGNBOARD` and `COCO_DIVESTED_REPORT` verifications. Local refuel receipt photos (`local_image_uri`) stay strictly on-device and are **never** uploaded.
- **Hard Privacy Gate**: Zero UPI screenshots, payment receipts, bank statements, or merchant VPA fields exist anywhere in schemas, UI, or network DTOs.

---

## 4. Local ML Kit Spatial Receipt Parser Rules (`ReceiptParser.kt`)

Runs 100% on-device via `com.google.mlkit:text-recognition` (bundled Latin model) on CameraX frames/captures in `< 300ms`:

1. **Spatial Row Reconstruction**:
   - Extract all `Text.Line` elements with bounding boxes `(left, top, right, bottom)`.
   - Compute `lineHeight = bottom - top` and `centerY = (top + bottom) / 2f`.
   - Sort lines by `centerY` ascending. Merge consecutive lines into the same horizontal row if:
     $$|y_1 - y_2| < 0.6 \times \text{avgLineHeight}$$
   - Sort elements within each row by `left` ascending and join with spacing to reconstruct key-value pairs split across receipt columns (e.g., `VOLUME(L)` on the left, `32.45` on the right).

2. **Indian OMC Thermal Receipt Extraction Patterns**:
   - **Brand & Station**: Match header lines against `INDIAN OIL` / `IOCL`, `BHARAT PETROLEUM` / `BPCL`, `HINDUSTAN PETROLEUM` / `HPCL`, `SHELL`, `JIO-BP` / `RELIANCE`, `NAYARA` / `ESSAR`, and `COCO` keywords.
   - **Fuel Grade**: Regex priority match for `XP100`, `XP95`, `POWER\s*95?`, `SPEED\s*97?`, `V-?POWER`, `PETROL|MS|MOTOR SPIRIT`, `DIESEL|HSD`, `CNG`.
   - **Volume (Litres)**: Match labels `VOL(?:UME)?|QTY|LITRE?S?|LTR|DELIVERED` followed by decimal `(\d{1,3}(?:,\d{3})*\.\d{1,3}|\d{1,4}\.\d{1,3})` (unit `L` / `LTR`).
   - **Rate (₹/L)**: Match labels `RATE|PRICE|RS/?L|UNIT\s*PRICE` followed by `(\d{2,3}\.\d{1,2})`.
   - **Total Cost (₹)**: Match labels `AMOUNT|AMT|SALE|TOTAL|NET\s*AMT` followed by Indian comma-formatted or plain decimals `(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d{2,6}(?:\.\d{1,2})?)` (e.g., `1,450.00`, `12,340.50`), stripping commas before numeric parsing.
   - **Dispenser Density**: Match labels `DENS(?:ITY)?|KG/?M3` followed by `(\d{3}(?:\.\d{1,2})?)`, validating plausible range (`650.0–900.0`).
   - **Multi-Snap Draft Merging**: Because Indian thermal receipts rarely include dispenser density, `QuickScanScreen` maintains a single active `RefuelDraft` state across mode switches (`Receipt` → `Pump Meter` → `Odometer`). Each subsequent scan **merges** only newly detected/higher-confidence fields into the draft without wiping previously captured fields.
   - **Date/Time**: Match `DD/MM/YYYY`, `DD-MM-YY`, and `HH:MM[:SS]`.
   - **Pump Meter / Odometer Modes**:
     - `PUMP_METER` delegates to `SevenSegmentRecognizer` (default `MlKitSevenSegmentRecognizer`, swappable with a TFLite quantized 7-segment LCD recognizer) extracting the largest Sale (`₹`), Volume (`L`), and Rate (`₹/L`) numeric triad.
     - `ODOMETER` extracts integer/single-decimal mileage readings (`4–7` digits) filtered against plausible vehicle ranges while rejecting trip-meter (`TRIP A/B`) and clock strings (`HH:MM`).

3. **2-of-3 Mathematical Cross-Validation Solver**:
   - Let $V = \text{volumeLiters}$, $R = \text{pricePerLiter}$, $T = \text{totalCost}$.
   - **Case A (All 3 present)**: Check $|V \times R - T| \le 1.50$. If satisfied → `HIGH` confidence.
   - **Case B (Mismatch $> 1.50$ or 1 missing)**:
     - Evaluate the 3 pairwise reconstructions: $T' = V \times R$, $V' = T / R$, $R' = T / V$.
     - If one field is missing, fill it using the remaining two (`MEDIUM` confidence, flagged `derivedField` for 1-tap confirmation).
     - If all 3 are present but mismatch (typical thermal print OCR glitch like `8` vs `0` or dropped decimal `9650` vs `96.50`), check if normalizing a single field's decimal or single-character edit distance brings $|V \times R - T| \le 1.50$; otherwise flag the outlier field as `NEEDS_CONFIRMATION` with the mathematically solved candidate value alongside the raw OCR value.

---

## 5. Python COCO Scraper Pipeline (`/scraper`)

1. **Modular OMC Adapters (`truetank_scraper/adapters/`)**:
   - `iocl_coco.py`: Parses IOCL retail/COCO HTML directories & state-wise PDF tables into `RawCocoStation` records.
   - `bpcl_coco.py`: Parses BPCL COCO outlet listing HTML/JSON endpoints & PDF circulars.
   - `hpcl_coco.py`: Parses HPCL state-wise Permanent & Temporary COCO PDF tables (`pdfplumber`) and web directory pages.
   - Every adapter populates: `name`, `brand` (`IOCL`, `BPCL`, `HPCL`), `state`, `divisional_office`, `address`, `city`, `highway_code`, `coco_category` (`PERMANENT` | `TEMPORARY`), `coco_status = "COCO_SCRAPED"`, `source_url`, `scraped_at`.

2. **OpenStreetMap Overpass Deduplication & Coordinate Snapping (`osm_dedup.py`)**:
   - Queries OSM Overpass API (`node["amenity"="fuel"]` / `way["amenity"="fuel"]`) within target bounding boxes/states (or consumes cached Overpass JSON in offline tests).
   - Matches each scraped OMC record against nearby OSM fuel nodes using weighted `rapidfuzz.fuzz.token_set_ratio` on normalized name + address + brand match + haversine proximity (`<= 1.5 km` when approximate city/pincode coords exist, or city-scoped fuzzy threshold `>= 78`).
   - Merges matched entries to snap accurate `(lat, lng)` coordinates and deduplicate overlapping pins; retains unmatched official COCO records with city/highway-corridor geocoding fallback and marks `osm_matched = false` for community GPS refinement.

3. **Exporters (`exporter.py`)**:
   - Outputs `coco_stations_seed.json` (synced directly into `/android-app/app/src/main/assets/coco_stations_seed.json`) and `seed_coco_stations.sql` (idempotent `ON CONFLICT (id) DO UPDATE` PostgreSQL/PostGIS upsert script for `/supabase/seed/`).

---

## 6. Supabase / PostGIS Backend (`/supabase`)

1. **`001_initial_schema.sql`**:
   - Enables `postgis` and `pgcrypto` extensions.
   - Creates all 7 relational tables (`users`, `vehicles`, `stations` with `location geography(Point, 4326)` generated/maintained from `lat`/`lng`, `station_prices`, `refuel_logs`, `station_verifications`, `maintenance_expenses`) plus GIST spatial index on `stations.location` and B-tree indexes on `updated_at` and foreign keys.
   - Provisions `coco-signboards` Storage bucket for GPS-verified signboard photos.

2. **`002_rls_policies.sql`**:
   - Strict Row Level Security on all tables:
     - `users`, `vehicles`, `refuel_logs`, `maintenance_expenses`: private to `auth.uid() = user_id` (read/write own rows).
     - `stations`, `station_prices`, `station_verifications`: public `SELECT`; authenticated `INSERT` tied to `auth.uid()` for community reports, prices, and COCO signboard verifications.

3. **`003_rpc_functions.sql`**:
   - `get_nearby_stations(user_lat, user_lng, radius_meters, filter_coco_only)`: PostGIS `ST_DWithin` + `ST_Distance` query returning sorted stations with live FQI & COCO badges.
   - `recalculate_station_fqi(target_station_id)`: Declared `SECURITY DEFINER SET search_path = public` so it can aggregate cross-user `refuel_logs` (`eligible_for_fqi = true`, `is_deleted = false`) with proof/trust/60-day recency decay and Bayesian shrinkage (`N_eff / (N_eff + 5)`) without weakening private RLS on `refuel_logs` or granting direct `UPDATE` privileges on `stations`. Triggered automatically via an `AFTER INSERT OR UPDATE` trigger on `refuel_logs` whenever `previous_station_id` or `eligible_for_fqi` / `baseline_delta_pct` / `is_deleted` changes.
   - `submit_coco_verification(...)`: Declared `SECURITY DEFINER SET search_path = public`; records GPS-gated (`ST_Distance <= 150m`) `COCO_SIGNBOARD` or `COCO_DIVESTED_REPORT` verification and atomically promotes `COCO_SCRAPED -> COCO_VERIFIED` at 3 unique user confirmations or flags `COCO_DISPUTED` at 3 unique divestment reports without exposing direct `UPDATE` on `stations` to clients.

---

## 7. Phased Implementation & Verification Checklist

1. **Phase 1 — Architecture & Monorepo Scaffolding**
   - Generate `ARCHITECTURE.md` (current step — awaiting approval).
   - Scaffold `/android-app` Gradle Kotlin DSL project (`libs.versions.toml`, Hilt, Room, WorkManager, CameraX, Bundled ML Kit, MapLibre, JUnit 5), `/scraper` (`pyproject.toml`), and `/supabase/migrations/` (`001_initial_schema.sql`, `002_rls_policies.sql`, `003_rpc_functions.sql`).
   - *Verification Gate*: Gradle sync / compile check (`./gradlew help` or `compileDebugKotlin`) and Python package editable install check.

2. **Phase 2 — Python COCO Scraper & Seed Dataset**
   - Implement `iocl_coco.py`, `bpcl_coco.py`, `hpcl_coco.py`, `osm_dedup.py`, `exporter.py`, and realistic HTML/PDF/Overpass fixtures.
   - Generate `coco_stations_seed.json` (20+ realistic stations covering Bengaluru + NH-275, NH-44, NH-48 corridors including COCO_SCRAPED, COCO_VERIFIED, Shell, Jio-BP, Nayara, and low-FQI dealer stations) and copy into `/android-app/app/src/main/assets/`.
   - *Verification Gate*: `pytest` passes 100% across all adapter, deduplication, and exporter tests.

3. **Phase 3 — Core Math Engines & Local OCR Spatial Parser**
   - Implement `MileageEngine.kt`, `FqiEngine.kt`, `AnomalyEngine.kt`, `ReceiptParser.kt`, `SevenSegmentRecognizer.kt`, and `MlKitSevenSegmentRecognizer.kt`.
   - *Verification Gate*: JUnit 5 suite (`./gradlew testDebugUnitTest`) covering full/partial/mixed/missed fills, previous-station FQI attribution, trimmed baselines, Bayesian shrinkage, BIS density alerts, Fuel-vs-Vehicle root-cause detection, and messy Indian thermal receipt samples passes 100%.

4. **Phase 4 — Room Database, Sync Layer & 3-Second CameraX Scanner**
   - Implement Room entities/DAOs, deadlock-free `DatabaseSeeder` + `isSeeded: StateFlow<Boolean>` (stations + 2 sample vehicles + 20+ realistic historical refuel & maintenance logs), atomic `rebindLocalUserId(authUserId)` migration, `SyncWorker` + Supabase REST/Storage clients, and `QuickScanScreen` (CameraX + Bundled ML Kit + mode pills + ROI viewfinder + multi-snap draft merging + 2-of-3 live solver + 1-tap confirm & save).
   - *Verification Gate*: `./gradlew testDebugUnitTest compileDebugKotlin` passes cleanly.

5. **Phase 5 — Interactive COCO & FQI Map + Signboard Verification**
   - Implement `MapScreen` with MapLibre vector map, clustered color-coded COCO/FQI pins, horizontal filter chips, Highway Pitstop corridor mode, `StationBottomSheet`, crowdsourced price updater, BIS density logger, and GPS-gated (`<= 150m`) COCO signboard photo verification (zero UPI/payment logic).
   - *Verification Gate*: `./gradlew testDebugUnitTest compileDebugKotlin` passes cleanly.

6. **Phase 6 — Dashboard, Garage, Fuelio CSV Importer & Final Build Gate**
   - Implement `DashboardScreen` (KPI cards, Compose Canvas/Vico charts, My Best vs. Worst Bunks leaderboard, Anomaly Banners), `GarageScreen` (multi-vehicle CRUD, maintenance reminders + `MaintenanceReminderWorker`, SAF `FuelioCsvCodec` preview/import/export, 30-day Trash Bin), and `CommunityScreen` (XP, trust tier, badges, offline sync monitor, Dark/Light theme & unit settings).
   - *Verification Gate*: Full `./gradlew testDebugUnitTest assembleDebug` and `pytest` pass with zero errors; deliver final summary and `local.properties` Supabase setup instructions.

