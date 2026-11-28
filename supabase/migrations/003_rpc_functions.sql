-- TrueTank PostGIS Spatial RPCs, SECURITY DEFINER FQI Recalculation & COCO Verification

-- 1. Geospatial Station Lookup
CREATE OR REPLACE FUNCTION public.get_nearby_stations(
    user_lat DOUBLE PRECISION,
    user_lng DOUBLE PRECISION,
    radius_meters DOUBLE PRECISION DEFAULT 10000.0,
    filter_coco_only BOOLEAN DEFAULT FALSE
)
RETURNS TABLE (
    id TEXT,
    name TEXT,
    brand TEXT,
    coco_status TEXT,
    coco_category TEXT,
    address TEXT,
    city TEXT,
    highway_code TEXT,
    lat DOUBLE PRECISION,
    lng DOUBLE PRECISION,
    fqi_score INTEGER,
    fqi_delta_pct DOUBLE PRECISION,
    fqi_sample_count INTEGER,
    fqi_confidence TEXT,
    scam_alert_count INTEGER,
    distance_meters DOUBLE PRECISION
)
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = public
AS $$
    SELECT
        s.id,
        s.name,
        s.brand,
        s.coco_status,
        s.coco_category,
        s.address,
        s.city,
        s.highway_code,
        s.lat,
        s.lng,
        s.fqi_score,
        s.fqi_delta_pct,
        s.fqi_sample_count,
        s.fqi_confidence,
        s.scam_alert_count,
        ST_Distance(
            s.location,
            ST_SetSRID(ST_MakePoint(user_lng, user_lat), 4326)::geography
        ) AS distance_meters
    FROM public.stations s
    WHERE ST_DWithin(
        s.location,
        ST_SetSRID(ST_MakePoint(user_lng, user_lat), 4326)::geography,
        radius_meters
    )
    AND (
        NOT filter_coco_only
        OR s.coco_status IN ('COCO_VERIFIED', 'COCO_SCRAPED')
    )
    ORDER BY distance_meters ASC;
$$;

-- 2. SECURITY DEFINER FQI Aggregation RPC (mirrors Android FqiEngine)
CREATE OR REPLACE FUNCTION public.recalculate_station_fqi(target_station_id TEXT)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_n_eff DOUBLE PRECISION := 0.0;
    v_weighted_sum DOUBLE PRECISION := 0.0;
    v_sample_count INTEGER := 0;
    v_weighted_delta DOUBLE PRECISION := 0.0;
    v_shrunk_delta DOUBLE PRECISION := 0.0;
    v_score INTEGER := 75;
    v_confidence TEXT := 'LOW';
    v_lambda CONSTANT DOUBLE PRECISION := LN(2.0) / 60.0;
BEGIN
    IF target_station_id IS NULL THEN
        RETURN;
    END IF;

    WITH weighted_samples AS (
        SELECT
            GREATEST(-35.0, LEAST(25.0, r.baseline_delta_pct)) AS clamped_delta,
            (
                CASE
                    WHEN r.ocr_verified AND r.gps_verified THEN 1.0
                    WHEN r.gps_verified THEN 0.6
                    ELSE 0.25
                END
                * COALESCE(u.trust_score, 1.0)
                * EXP(-v_lambda * GREATEST(0.0, EXTRACT(EPOCH FROM (NOW() - r.logged_at)) / 86400.0))
            ) AS weight
        FROM public.refuel_logs r
        LEFT JOIN public.users u ON u.id = r.user_id
        WHERE r.previous_station_id = target_station_id
          AND r.eligible_for_fqi = TRUE
          AND r.is_deleted = FALSE
          AND r.baseline_delta_pct IS NOT NULL
    )
    SELECT
        COUNT(*)::INTEGER,
        COALESCE(SUM(weight), 0.0),
        COALESCE(SUM(weight * clamped_delta), 0.0)
    INTO v_sample_count, v_n_eff, v_weighted_sum
    FROM weighted_samples;

    IF v_n_eff > 0.0 THEN
        v_weighted_delta := v_weighted_sum / v_n_eff;
        v_shrunk_delta := (v_n_eff * v_weighted_delta) / (v_n_eff + 5.0);
    ELSE
        v_shrunk_delta := 0.0;
    END IF;

    -- Piecewise linear mapping: 0% -> 75, +10% -> 95, -10% -> 50, -20% -> 25 (clamped 0..100)
    IF v_shrunk_delta >= 0.0 THEN
        v_score := ROUND(75.0 + (v_shrunk_delta / 10.0) * 20.0)::INTEGER;
    ELSIF v_shrunk_delta >= -10.0 THEN
        v_score := ROUND(75.0 + (v_shrunk_delta / 10.0) * 25.0)::INTEGER;
    ELSE
        v_score := ROUND(50.0 + ((v_shrunk_delta + 10.0) / 10.0) * 25.0)::INTEGER;
    END IF;
    v_score := GREATEST(0, LEAST(100, v_score));

    IF v_n_eff >= 12.0 THEN
        v_confidence := 'HIGH';
    ELSIF v_n_eff >= 4.0 THEN
        v_confidence := 'MEDIUM';
    ELSE
        v_confidence := 'LOW';
    END IF;

    UPDATE public.stations
    SET
        fqi_score = v_score,
        fqi_delta_pct = ROUND(v_shrunk_delta::numeric, 2)::double precision,
        fqi_sample_count = v_sample_count,
        fqi_confidence = v_confidence,
        updated_at = NOW()
    WHERE id = target_station_id;
END;
$$;

-- Trigger on refuel_logs to automatically recalculate previous station FQI server-side
CREATE OR REPLACE FUNCTION public.trg_refuel_logs_recalc_fqi_fn()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.previous_station_id IS NOT NULL AND NEW.eligible_for_fqi AND NOT NEW.is_deleted THEN
            PERFORM public.recalculate_station_fqi(NEW.previous_station_id);
        END IF;
    ELSIF TG_OP = 'UPDATE' THEN
        IF OLD.previous_station_id IS NOT NULL AND OLD.previous_station_id IS DISTINCT FROM NEW.previous_station_id THEN
            PERFORM public.recalculate_station_fqi(OLD.previous_station_id);
        END IF;
        IF NEW.previous_station_id IS NOT NULL THEN
            PERFORM public.recalculate_station_fqi(NEW.previous_station_id);
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_refuel_logs_recalc_fqi ON public.refuel_logs;
CREATE TRIGGER trg_refuel_logs_recalc_fqi
    AFTER INSERT OR UPDATE ON public.refuel_logs
    FOR EACH ROW
    EXECUTE FUNCTION public.trg_refuel_logs_recalc_fqi_fn();

-- 3. SECURITY DEFINER GPS-Gated COCO Signboard & Divestment Verification RPC (strictly NO UPI receipts)
CREATE OR REPLACE FUNCTION public.submit_coco_verification(
    p_verification_id UUID,
    p_station_id TEXT,
    p_verification_type TEXT,
    p_photo_url TEXT,
    p_gps_lat DOUBLE PRECISION,
    p_gps_lng DOUBLE PRECISION,
    p_payload_json JSONB DEFAULT '{}'::jsonb
)
RETURNS TABLE (
    new_coco_status TEXT,
    confirmations INTEGER,
    disputes INTEGER
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_user_id UUID := auth.uid();
    v_distance_m DOUBLE PRECISION;
    v_confirm_count INTEGER;
    v_dispute_count INTEGER;
    v_current_status TEXT;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;

    IF p_verification_type NOT IN ('COCO_SIGNBOARD', 'COCO_DIVESTED_REPORT', 'DENSITY_CHECK', 'AMENITY_UPDATE', 'SHORT_FUEL_REPORT') THEN
        RAISE EXCEPTION 'Invalid verification type: %', p_verification_type;
    END IF;

    SELECT
        ST_Distance(
            s.location,
            ST_SetSRID(ST_MakePoint(p_gps_lng, p_gps_lat), 4326)::geography
        ),
        s.coco_status
    INTO v_distance_m, v_current_status
    FROM public.stations s
    WHERE s.id = p_station_id;

    IF v_distance_m IS NULL THEN
        RAISE EXCEPTION 'Station % not found', p_station_id;
    END IF;

    IF p_verification_type IN ('COCO_SIGNBOARD', 'COCO_DIVESTED_REPORT') AND v_distance_m > 150.0 THEN
        RAISE EXCEPTION 'GPS verification failed: user is %.1fm away (max 150m allowed)', v_distance_m;
    END IF;

    INSERT INTO public.station_verifications (
        id, station_id, user_id, verification_type, payload_json, photo_url, gps_lat, gps_lng, status
    ) VALUES (
        p_verification_id, p_station_id, v_user_id, p_verification_type, p_payload_json, p_photo_url, p_gps_lat, p_gps_lng, 'ACCEPTED'
    )
    ON CONFLICT (id) DO NOTHING;

    SELECT COUNT(DISTINCT user_id)::INTEGER INTO v_confirm_count
    FROM public.station_verifications
    WHERE station_id = p_station_id
      AND verification_type = 'COCO_SIGNBOARD'
      AND status = 'ACCEPTED';

    SELECT COUNT(DISTINCT user_id)::INTEGER INTO v_dispute_count
    FROM public.station_verifications
    WHERE station_id = p_station_id
      AND verification_type = 'COCO_DIVESTED_REPORT'
      AND status = 'ACCEPTED';

    IF v_dispute_count >= 3 THEN
        v_current_status := 'COCO_DISPUTED';
    ELSIF v_confirm_count >= 3 AND v_current_status IN ('COCO_SCRAPED', 'DEALER', 'COCO_DISPUTED') THEN
        v_current_status := 'COCO_VERIFIED';
    END IF;

    UPDATE public.stations
    SET
        coco_status = v_current_status,
        coco_confirmations = v_confirm_count,
        coco_disputes = v_dispute_count,
        scam_alert_count = (
            SELECT COUNT(*)::INTEGER
            FROM public.station_verifications
            WHERE station_id = p_station_id
              AND verification_type = 'SHORT_FUEL_REPORT'
              AND created_at >= NOW() - INTERVAL '30 days'
        ),
        last_verified_at = NOW(),
        updated_at = NOW()
    WHERE id = p_station_id;

    RETURN QUERY SELECT v_current_status, v_confirm_count, v_dispute_count;
END;
$$;

