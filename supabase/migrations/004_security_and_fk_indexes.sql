-- Harden SECURITY DEFINER RPC execution grants & add covering FK indexes

-- Revoke public/anon execution on trigger & internal FQI recalculation functions
REVOKE ALL ON FUNCTION public.recalculate_station_fqi(TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.trg_refuel_logs_recalc_fqi_fn() FROM PUBLIC, anon, authenticated;

-- Restrict submit_coco_verification RPC to authenticated users only
REVOKE ALL ON FUNCTION public.submit_coco_verification(UUID, TEXT, TEXT, TEXT, DOUBLE PRECISION, DOUBLE PRECISION, JSONB) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.submit_coco_verification(UUID, TEXT, TEXT, TEXT, DOUBLE PRECISION, DOUBLE PRECISION, JSONB) TO authenticated;

-- Add covering indexes for foreign keys flagged by performance advisor
CREATE INDEX IF NOT EXISTS idx_maintenance_vehicle_id ON public.maintenance_expenses(vehicle_id);
CREATE INDEX IF NOT EXISTS idx_refuel_logs_station_id ON public.refuel_logs(station_id);
CREATE INDEX IF NOT EXISTS idx_refuel_logs_vehicle_id ON public.refuel_logs(vehicle_id);
CREATE INDEX IF NOT EXISTS idx_station_prices_reported_by ON public.station_prices(reported_by);
CREATE INDEX IF NOT EXISTS idx_station_verifications_user_id ON public.station_verifications(user_id);

