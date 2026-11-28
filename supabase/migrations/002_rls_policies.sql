-- TrueTank Row Level Security (RLS) Policies
-- Clients cannot directly UPDATE stations; mutations happen only through SECURITY DEFINER RPCs.

ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.vehicles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.stations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.station_prices ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.refuel_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.station_verifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.maintenance_expenses ENABLE ROW LEVEL SECURITY;

-- 1. Users: strictly owner-only
CREATE POLICY users_select_own ON public.users
    FOR SELECT USING (auth.uid() = id);
CREATE POLICY users_insert_own ON public.users
    FOR INSERT WITH CHECK (auth.uid() = id);
CREATE POLICY users_update_own ON public.users
    FOR UPDATE USING (auth.uid() = id) WITH CHECK (auth.uid() = id);

-- 2. Vehicles: strictly owner-only
CREATE POLICY vehicles_owner_all ON public.vehicles
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 3. Stations: public read, authenticated insert only (no direct client UPDATE)
CREATE POLICY stations_public_select ON public.stations
    FOR SELECT USING (TRUE);
CREATE POLICY stations_auth_insert ON public.stations
    FOR INSERT WITH CHECK (auth.role() = 'authenticated');

-- 4. Station Prices: public read, authenticated insert/update own reports
CREATE POLICY station_prices_public_select ON public.station_prices
    FOR SELECT USING (TRUE);
CREATE POLICY station_prices_auth_insert ON public.station_prices
    FOR INSERT WITH CHECK (auth.uid() = reported_by);
CREATE POLICY station_prices_auth_update ON public.station_prices
    FOR UPDATE USING (auth.uid() = reported_by) WITH CHECK (auth.uid() = reported_by);

-- 5. Refuel Logs: strictly private to owner (aggregated cross-user via SECURITY DEFINER FQI trigger/RPC)
CREATE POLICY refuel_logs_owner_all ON public.refuel_logs
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 6. Station Verifications: public read, authenticated insert own
CREATE POLICY verifications_public_select ON public.station_verifications
    FOR SELECT USING (TRUE);
CREATE POLICY verifications_auth_insert ON public.station_verifications
    FOR INSERT WITH CHECK (auth.uid() = user_id);

-- 7. Maintenance Expenses: strictly owner-only
CREATE POLICY maintenance_owner_all ON public.maintenance_expenses
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 8. Storage RLS for coco-signboards bucket
CREATE POLICY coco_signboards_public_read ON storage.objects
    FOR SELECT USING (bucket_id = 'coco-signboards');
CREATE POLICY coco_signboards_auth_upload ON storage.objects
    FOR INSERT WITH CHECK (bucket_id = 'coco-signboards' AND auth.role() = 'authenticated');

