-- TrueTank Initial Schema (PostgreSQL + PostGIS)
-- Strictly zero UPI screenshots, payment receipts, or VPA fields.

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Users
CREATE TABLE IF NOT EXISTS public.users (
    id UUID PRIMARY KEY,
    display_name TEXT NOT NULL DEFAULT 'Driver',
    xp_points INTEGER NOT NULL DEFAULT 0,
    trust_score DOUBLE PRECISION NOT NULL DEFAULT 1.0 CHECK (trust_score >= 0.5 AND trust_score <= 1.5),
    tier TEXT NOT NULL DEFAULT 'ROOKIE' CHECK (tier IN ('ROOKIE', 'ROAD_REGULAR', 'COCO_SCOUT', 'OCTANE_GUARDIAN')),
    badges_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    currency TEXT NOT NULL DEFAULT 'INR',
    distance_unit TEXT NOT NULL DEFAULT 'KM',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Vehicles
CREATE TABLE IF NOT EXISTS public.vehicles (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    make TEXT NOT NULL,
    model TEXT NOT NULL,
    year INTEGER NOT NULL,
    vehicle_type TEXT NOT NULL CHECK (vehicle_type IN ('CAR', 'BIKE', 'SCOOTER', 'SUV', 'CNG', 'HYBRID')),
    fuel_types_csv TEXT NOT NULL DEFAULT 'PETROL',
    tank_capacity_liters DOUBLE PRECISION NOT NULL CHECK (tank_capacity_liters > 0),
    baseline_city_kmpl DOUBLE PRECISION,
    baseline_highway_kmpl DOUBLE PRECISION,
    baseline_mixed_kmpl DOUBLE PRECISION,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_vehicles_user_id ON public.vehicles(user_id);
CREATE INDEX IF NOT EXISTS idx_vehicles_updated_at ON public.vehicles(updated_at);

-- 3. Stations
CREATE TABLE IF NOT EXISTS public.stations (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    brand TEXT NOT NULL CHECK (brand IN ('IOCL', 'BPCL', 'HPCL', 'SHELL', 'JIO_BP', 'NAYARA', 'OTHER')),
    coco_status TEXT NOT NULL CHECK (coco_status IN ('COCO_VERIFIED', 'COCO_SCRAPED', 'COCO_DISPUTED', 'DEALER', 'PRIVATE')),
    coco_category TEXT NOT NULL DEFAULT 'NONE' CHECK (coco_category IN ('PERMANENT', 'TEMPORARY', 'NONE')),
    coco_source_url TEXT,
    coco_scraped_at TIMESTAMPTZ,
    coco_confirmations INTEGER NOT NULL DEFAULT 0,
    coco_disputes INTEGER NOT NULL DEFAULT 0,
    address TEXT NOT NULL DEFAULT '',
    city TEXT NOT NULL DEFAULT '',
    highway_code TEXT,
    lat DOUBLE PRECISION NOT NULL,
    lng DOUBLE PRECISION NOT NULL,
    location GEOGRAPHY(Point, 4326) GENERATED ALWAYS AS (
        ST_SetSRID(ST_MakePoint(lng, lat), 4326)::geography
    ) STORED,
    fuel_grades_csv TEXT NOT NULL DEFAULT 'PETROL,DIESEL',
    amenities_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    fqi_score INTEGER NOT NULL DEFAULT 75 CHECK (fqi_score >= 0 AND fqi_score <= 100),
    fqi_delta_pct DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    fqi_sample_count INTEGER NOT NULL DEFAULT 0,
    fqi_confidence TEXT NOT NULL DEFAULT 'LOW' CHECK (fqi_confidence IN ('LOW', 'MEDIUM', 'HIGH')),
    scam_alert_count INTEGER NOT NULL DEFAULT 0,
    last_verified_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_stations_location ON public.stations USING GIST(location);
CREATE INDEX IF NOT EXISTS idx_stations_coco_status ON public.stations(coco_status);
CREATE INDEX IF NOT EXISTS idx_stations_updated_at ON public.stations(updated_at);

-- 4. Station Prices
CREATE TABLE IF NOT EXISTS public.station_prices (
    id UUID PRIMARY KEY,
    station_id TEXT NOT NULL REFERENCES public.stations(id) ON DELETE CASCADE,
    fuel_grade TEXT NOT NULL,
    price_per_unit DOUBLE PRECISION NOT NULL CHECK (price_per_unit > 0),
    reported_by UUID REFERENCES public.users(id) ON DELETE SET NULL,
    upvotes INTEGER NOT NULL DEFAULT 0,
    downvotes INTEGER NOT NULL DEFAULT 0,
    reported_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_station_prices_station ON public.station_prices(station_id, reported_at DESC);

-- 5. Refuel Logs (receipt images remain strictly on-device, never synced here)
CREATE TABLE IF NOT EXISTS public.refuel_logs (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    vehicle_id UUID NOT NULL REFERENCES public.vehicles(id) ON DELETE CASCADE,
    station_id TEXT REFERENCES public.stations(id) ON DELETE SET NULL,
    previous_station_id TEXT REFERENCES public.stations(id) ON DELETE SET NULL,
    odometer DOUBLE PRECISION NOT NULL CHECK (odometer >= 0),
    distance_driven DOUBLE PRECISION,
    volume_liters DOUBLE PRECISION NOT NULL CHECK (volume_liters > 0),
    price_per_liter DOUBLE PRECISION NOT NULL CHECK (price_per_liter > 0),
    total_cost DOUBLE PRECISION NOT NULL CHECK (total_cost > 0),
    fuel_grade TEXT NOT NULL,
    fill_type TEXT NOT NULL CHECK (fill_type IN ('FULL', 'PARTIAL')),
    missed_previous BOOLEAN NOT NULL DEFAULT FALSE,
    driving_mode TEXT NOT NULL DEFAULT 'MIXED' CHECK (driving_mode IN ('CITY', 'HIGHWAY', 'MIXED')),
    dispenser_density DOUBLE PRECISION,
    calculated_mileage DOUBLE PRECISION,
    baseline_delta_pct DOUBLE PRECISION,
    eligible_for_fqi BOOLEAN NOT NULL DEFAULT FALSE,
    ocr_verified BOOLEAN NOT NULL DEFAULT FALSE,
    gps_verified BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT,
    logged_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_refuel_logs_user_id ON public.refuel_logs(user_id, logged_at DESC);
CREATE INDEX IF NOT EXISTS idx_refuel_logs_prev_station ON public.refuel_logs(previous_station_id) WHERE eligible_for_fqi = TRUE AND is_deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_refuel_logs_updated_at ON public.refuel_logs(updated_at);

-- 6. Station Verifications (strictly physical signboard / density / amenity / short-fuel; NO UPI receipts)
CREATE TABLE IF NOT EXISTS public.station_verifications (
    id UUID PRIMARY KEY,
    station_id TEXT NOT NULL REFERENCES public.stations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    verification_type TEXT NOT NULL CHECK (
        verification_type IN ('COCO_SIGNBOARD', 'COCO_DIVESTED_REPORT', 'DENSITY_CHECK', 'AMENITY_UPDATE', 'SHORT_FUEL_REPORT')
    ),
    payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    photo_url TEXT,
    gps_lat DOUBLE PRECISION NOT NULL,
    gps_lng DOUBLE PRECISION NOT NULL,
    status TEXT NOT NULL DEFAULT 'ACCEPTED' CHECK (status IN ('ACCEPTED', 'REJECTED', 'PENDING_REVIEW')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_station_verifications_station ON public.station_verifications(station_id, verification_type);

-- 7. Maintenance Expenses
CREATE TABLE IF NOT EXISTS public.maintenance_expenses (
    id UUID PRIMARY KEY,
    vehicle_id UUID NOT NULL REFERENCES public.vehicles(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    category TEXT NOT NULL CHECK (category IN ('SERVICE', 'TYRES', 'INSURANCE', 'PUC', 'FASTAG_TOLL', 'REPAIRS')),
    cost DOUBLE PRECISION NOT NULL CHECK (cost >= 0),
    odometer DOUBLE PRECISION,
    next_due_date TIMESTAMPTZ,
    next_due_odometer DOUBLE PRECISION,
    notes TEXT,
    expense_date TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_maintenance_user_id ON public.maintenance_expenses(user_id, expense_date DESC);

-- Storage bucket for GPS-verified COCO signboard photos ONLY
INSERT INTO storage.buckets (id, name, public)
VALUES ('coco-signboards', 'coco-signboards', TRUE)
ON CONFLICT (id) DO NOTHING;

