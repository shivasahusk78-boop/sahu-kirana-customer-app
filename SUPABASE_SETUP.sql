-- SAHU KIRANA Employee Picking workflow (run in Supabase SQL Editor)
-- Assumes public.orders has: id, created_at, status, items (JSON array).
-- Item objects should include product_name/name, quantity and image_url/image/photo.

alter table public.orders add column if not exists accepted_by_employee_id uuid;
alter table public.orders add column if not exists accepted_by_employee_name text;
alter table public.orders add column if not exists ready_at timestamptz;

create table if not exists public.employee_profiles (
 user_id uuid primary key references auth.users(id) on delete cascade,
 display_name text not null,
 is_active boolean not null default true,
 can_adjust_items boolean not null default false
);
create table if not exists public.employee_order_picks (
 order_id text not null,
 item_index integer not null,
 picked_quantity integer not null default 0 check (picked_quantity >= 0),
 updated_by uuid references auth.users(id),
 updated_at timestamptz not null default now(),
 primary key(order_id,item_index)
);
alter table public.employee_profiles enable row level security;
alter table public.employee_order_picks enable row level security;
revoke all on public.employee_profiles from anon, authenticated;
revoke all on public.employee_order_picks from anon, authenticated;
-- Remove the overly broad policies from the earlier prototype.
drop policy if exists "Employees can view orders" on public.orders;
drop policy if exists "Employees can update orders" on public.orders;
revoke select, update on public.orders from authenticated;

create or replace function public.employee_my_profile() returns jsonb language plpgsql security definer set search_path=public,auth as $$
declare p employee_profiles%rowtype; begin
 select * into p from employee_profiles where user_id=auth.uid() and is_active=true;
 if not found then raise exception 'Employee profile inactive or missing'; end if;
 return jsonb_build_object('display_name',p.display_name,'can_adjust_items',p.can_adjust_items);
end $$;

create or replace function public.employee_get_orders() returns jsonb language plpgsql security definer set search_path=public,auth as $$
declare p employee_profiles%rowtype; result jsonb;
begin
 select * into p from employee_profiles where user_id=auth.uid() and is_active=true;
 if not found then raise exception 'Employee profile inactive or missing'; end if;
 select coalesce(jsonb_agg(x.order_data order by x.created_at desc),'[]'::jsonb) into result from (
  select o.created_at, jsonb_build_object(
   'id',o.id::text,'created_at',o.created_at,'status',coalesce(o.status,'New'),
   'items',coalesce((select jsonb_agg(jsonb_build_object(
      'product_name',coalesce(i.value->>'product_name',i.value->>'name','Product'),
      'quantity',coalesce(nullif(i.value->>'quantity','')::numeric,1),
      'image_url',coalesce(i.value->>'image_url',i.value->>'image',i.value->>'photo',''),
      'picked_quantity',coalesce(pk.picked_quantity,0)
    ) order by i.ordinality) from jsonb_array_elements(case when jsonb_typeof(o.items)='array' then o.items else '[]'::jsonb end) with ordinality i(value,ordinality)
    left join employee_order_picks pk on pk.order_id=o.id::text and pk.item_index=(i.ordinality-1)), '[]'::jsonb)
  ) as order_data
  from public.orders o
  where coalesce(o.status,'New') in ('New','Accepted','Picking','Ready')
    and (coalesce(o.status,'New')='New' or o.accepted_by_employee_id=auth.uid())
 ) x;
 return result;
end $$;

create or replace function public.employee_accept_order(p_order_id text) returns void language plpgsql security definer set search_path=public,auth as $$
declare p employee_profiles%rowtype;
begin
 select * into p from employee_profiles where user_id=auth.uid() and is_active=true;
 if not found then raise exception 'Employee profile inactive or missing'; end if;
 update public.orders set status='Accepted',accepted_by_employee_id=auth.uid(),accepted_by_employee_name=p.display_name
 where id::text=p_order_id and coalesce(status,'New')='New';
 if not found then raise exception 'Order is no longer new or already accepted'; end if;
end $$;

create or replace function public.employee_pick_item(p_order_id text,p_item_index integer,p_picked_quantity integer) returns void language plpgsql security definer set search_path=public,auth as $$
declare o public.orders%rowtype; item_count integer; requested numeric; p employee_profiles%rowtype; all_done boolean;
begin
 select * into p from employee_profiles where user_id=auth.uid() and is_active=true;
 if not found then raise exception 'Employee profile inactive or missing'; end if;
 select * into o from public.orders where id::text=p_order_id and accepted_by_employee_id=auth.uid() and status in ('Accepted','Picking');
 if not found then raise exception 'Order not assigned to this employee'; end if;
 item_count:=jsonb_array_length(case when jsonb_typeof(o.items)='array' then o.items else '[]'::jsonb end);
 if p_item_index<0 or p_item_index>=item_count then raise exception 'Invalid item'; end if;
 requested:=coalesce(nullif(o.items->p_item_index->>'quantity','')::numeric,1);
 if p_picked_quantity<0 or p_picked_quantity>requested then raise exception 'Picked quantity invalid'; end if;
 insert into employee_order_picks(order_id,item_index,picked_quantity,updated_by,updated_at) values(p_order_id,p_item_index,p_picked_quantity,auth.uid(),now())
 on conflict(order_id,item_index) do update set picked_quantity=excluded.picked_quantity,updated_by=auth.uid(),updated_at=now();
 update public.orders set status='Picking' where id::text=p_order_id and status='Accepted';
 select not exists(
  select 1 from jsonb_array_elements(case when jsonb_typeof(o.items)='array' then o.items else '[]'::jsonb end) with ordinality i(value,ordinality)
  left join employee_order_picks pk on pk.order_id=p_order_id and pk.item_index=(i.ordinality-1)
  where coalesce(pk.picked_quantity,0)<coalesce(nullif(i.value->>'quantity','')::numeric,1)
 ) into all_done;
 if all_done then update public.orders set status='Ready',ready_at=now() where id::text=p_order_id and accepted_by_employee_id=auth.uid(); end if;
end $$;

create or replace function public.employee_adjust_item_quantity(p_order_id text,p_item_index integer,p_new_quantity integer) returns void language plpgsql security definer set search_path=public,auth as $$
declare o public.orders%rowtype; p employee_profiles%rowtype; arr jsonb;
begin
 select * into p from employee_profiles where user_id=auth.uid() and is_active=true and can_adjust_items=true;
 if not found then raise exception 'Owner ne quantity change permission nahi di hai'; end if;
 if p_new_quantity<1 then raise exception 'Quantity kam se kam 1 honi chahiye'; end if;
 select * into o from public.orders where id::text=p_order_id and accepted_by_employee_id=auth.uid() and status in ('Accepted','Picking');
 if not found then raise exception 'Order not assigned to this employee'; end if;
 if p_item_index<0 or p_item_index>=jsonb_array_length(o.items) then raise exception 'Invalid item'; end if;
 arr:=jsonb_set(o.items,array[p_item_index::text,'quantity'],to_jsonb(p_new_quantity),true);
 update public.orders set items=arr,status='Picking' where id::text=p_order_id;
 delete from employee_order_picks where order_id=p_order_id and item_index=p_item_index;
end $$;

-- Owner/admin: after creating each employee in Authentication, add their profile:
-- insert into public.employee_profiles(user_id,display_name,is_active,can_adjust_items)
-- values ('AUTH-USER-UUID','Employee Name',true,false);
-- Owner grants item quantity permission by setting can_adjust_items=true.
-- Rider/owner apps can read accepted_by_employee_name and status='Ready'; keep customer fields
-- restricted to owner/rider roles. Do NOT create a broad employee SELECT policy on orders.

-- Grant RPC access only after the functions have been created.
grant execute on function public.employee_my_profile() to authenticated;
grant execute on function public.employee_get_orders() to authenticated;
grant execute on function public.employee_accept_order(text) to authenticated;
grant execute on function public.employee_pick_item(text,integer,integer) to authenticated;
grant execute on function public.employee_adjust_item_quantity(text,integer,integer) to authenticated;
