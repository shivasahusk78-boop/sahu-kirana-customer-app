-- SAHU KIRANA customer app feature update
-- Run this in Supabase Dashboard -> SQL Editor before deploying the updated app.
-- Adds optional coupon details to orders. Existing orders are not changed.
alter table public.orders
  add column if not exists coupon_code text,
  add column if not exists coupon_discount numeric(10,2) not null default 0;

