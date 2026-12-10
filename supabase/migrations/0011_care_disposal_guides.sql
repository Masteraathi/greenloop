-- GreenLoop: Product & Appliance Repair and Proper Disposal Guides
-- Supports Brand Admin CRUD on error types, recovery steps, and e-waste disposal steps,
-- plus live Supabase Realtime and Consumer AI-assisted diagnosis.

create table if not exists public.product_care_guides (
  id uuid primary key default gen_random_uuid(),
  brand_id uuid not null references public.brands(id) on delete cascade,
  product_id uuid references public.products(id) on delete cascade,
  error_code text not null check (char_length(trim(error_code)) between 1 and 40),
  issue_title text not null check (char_length(trim(issue_title)) between 2 and 160),
  appliance_category text not null default 'Appliances',
  severity text not null default 'moderate' check (severity in ('low', 'moderate', 'critical_dispose')),
  recommended_action text not null default 'repair' check (recommended_action in ('repair', 'service_center', 'proper_dispose')),
  symptoms text not null default '' check (char_length(symptoms) <= 800),
  safety_warning text not null default '' check (char_length(safety_warning) <= 600),
  repair_steps jsonb not null default '[]'::jsonb,
  disposal_steps jsonb not null default '[]'::jsonb,
  ai_keywords text[] not null default '{}',
  is_active boolean not null default true,
  updated_by uuid references auth.users(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_care_guides_brand on public.product_care_guides (brand_id);
create index if not exists idx_care_guides_product on public.product_care_guides (product_id);
create index if not exists idx_care_guides_updated_by on public.product_care_guides (updated_by);

alter table public.product_care_guides enable row level security;

drop policy if exists "Active care guides readable by authenticated users" on public.product_care_guides;
create policy "Active care guides readable by authenticated users"
  on public.product_care_guides for select to authenticated
  using (is_active = true or public.is_brand_member(brand_id) or public.is_platform_admin());

drop policy if exists "Brand editors insert care guides" on public.product_care_guides;
create policy "Brand editors insert care guides"
  on public.product_care_guides for insert to authenticated
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

drop policy if exists "Brand editors update care guides" on public.product_care_guides;
create policy "Brand editors update care guides"
  on public.product_care_guides for update to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

drop policy if exists "Brand editors delete care guides" on public.product_care_guides;
create policy "Brand editors delete care guides"
  on public.product_care_guides for delete to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime'
      and schemaname = 'public'
      and tablename = 'product_care_guides'
  ) then
    execute 'alter publication supabase_realtime add table public.product_care_guides';
  end if;
end $$;

-- Seed common appliance & product repair and proper disposal guides
insert into public.product_care_guides (
  brand_id, product_id, error_code, issue_title, appliance_category, severity, recommended_action,
  symptoms, safety_warning, repair_steps, disposal_steps, ai_keywords
)
select
  p.brand_id, p.id, g.error_code, g.issue_title, g.appliance_category, g.severity, g.recommended_action,
  g.symptoms, g.safety_warning, g.repair_steps::jsonb, g.disposal_steps::jsonb, g.ai_keywords
from public.products p
join (
  values
    (
      'GL-WM-X200', 'E14', 'Drain Pump & Lint Filter Blockage', 'Appliances', 'moderate', 'repair',
      'Water stays inside the drum, machine stops before spin cycle, or humming noise from lower right pump housing.',
      'Unplug the washer from mains power and turn off the cold water tap before opening the lower service flap.',
      '[{"step":1,"title":"Power down & drain hoses","detail":"Switch off the breaker, place a shallow tray under the lower front panel, and pull the emergency drain tube slowly."},{"step":2,"title":"Clear pump filter & impeller","detail":"Unscrew the coin trap counter-clockwise, remove lint or coins, and spin the pump impeller manually to ensure it moves freely."},{"step":3,"title":"Inspect drain hose & reset","detail":"Check the rear drain hose for kinks, flush warm water through it, reinstall the filter tightly, and run a 5-minute Rinse/Spin test."}]',
      '[{"step":1,"title":"Only dispose if pump motor coils are shorted","detail":"If cleaning the trap leaves E14 active and the pump draws zero current or smells burnt, prepare for WEEE recycling."},{"step":2,"title":"Dry drum & secure cable","detail":"Drain all water, wipe rubber door seal dry, and tape the power cord to the back panel."},{"step":3,"title":"Hand over to certified e-waste collector","detail":"Book a large-appliance WEEE drop-off or manufacturer take-back so steel, copper motor windings, and PCB plastics are recovered."}]',
      array['e14','drain','water not draining','pump','filter','spin','clog','blocked']
    ),
    (
      'GL-WM-X200', 'E24', 'Water Inlet Valve & AquaStop Sensor Fault', 'Appliances', 'low', 'repair',
      'Slow water fill, no water entering detergent drawer, or rapid blinking water-tap icon.',
      'Shut off the mains water supply tap before disconnecting the AquaStop braided inlet hose.',
      '[{"step":1,"title":"Clean inlet mesh screen","detail":"Unscrew the rear cold-water hose and gently brush sediment off the fine plastic inlet filter mesh."},{"step":2,"title":"Check water pressure & hose kinks","detail":"Confirm wall tap valve opens fully and hose bends exceed 15 cm radius."},{"step":3,"title":"Reset control board","detail":"Hold Start/Pause for 5 seconds, unplug for 60 seconds, then restart a Cold Wash 20C cycle."}]',
      '[{"step":1,"title":"Remove detachable inlet hose","detail":"Detach reusable braided hose and brass connectors before appliance recycling."},{"step":2,"title":"Schedule WEEE white-goods drop-off","detail":"Drop off unusable washer at an authorized municipal or brand e-waste collection point."}]',
      array['e24','inlet','water fill','valve','tap','no water','pressure']
    ),
    (
      'GL-WM-X200', 'MOT-BURN', 'Inverter Motor Short or Drum Bearing Seizure', 'Appliances', 'critical_dispose', 'proper_dispose',
      'Burning electrical smell, sparks, tripped home RCD/breaker, or loud metallic grinding when spinning drum by hand.',
      'DO NOT plug back in or attempt to bypass a tripped circuit breaker. Fire and shock hazard.',
      '[{"step":1,"title":"Isolate power immediately","detail":"Switch off the wall outlet or home MCB immediately and let the motor housing cool for at least 30 minutes."},{"step":2,"title":"Authorized service inspection only","detail":"Contact an authorized technician to measure stator winding resistance and bearing housing play before deciding repair vs replacement."}]',
      '[{"step":1,"title":"Discharge & secure appliance","detail":"Wait 20 minutes after unplugging so DC bus capacitors discharge safely, drain remaining drum water, and coil the power plug."},{"step":2,"title":"Keep hazardous components intact","detail":"Do not smash the PCB, motor controller, or concrete counterweight blocks at home."},{"step":3,"title":"Certified E-Waste / WEEE collection","detail":"Use authorized large-appliance take-back or municipal e-waste pickup so copper windings, rare-earth magnets, and flame-retardant plastics are safely recycled."}]',
      array['smoke','spark','burning','burnt','breaker','trip','grinding','bearing','motor','short circuit','shock']
    ),
    (
      'GL-LT-L14', 'THM-02', 'Fan Dust Buildup & Thermal Shutdown', 'Electronics', 'low', 'repair',
      'Loud fan whine, hot palm rest, sudden CPU throttling, or thermal shutdown under light load.',
      'Power off completely, unplug USB-C charger, and ground yourself on unpainted metal before opening bottom chassis.',
      '[{"step":1,"title":"Disconnect battery header","detail":"Remove bottom Torx screws and gently lift the battery connector tab with a plastic spudger."},{"step":2,"title":"Clear heatsink & fan blades","detail":"Hold fan blades stationary so they do not over-spin and pulse compressed air outward through the exhaust vents."},{"step":3,"title":"Refresh thermal paste (if >24 months old)","detail":"Clean dried compound with 90%+ isopropyl alcohol, apply a pea-sized drop of non-conductive paste, reattach heatsink evenly, and test temperatures."}]',
      '[{"step":1,"title":"Wipe storage before end-of-life","detail":"Back up personal files and remove or factory-reset the NVMe SSD before handing off hardware."},{"step":2,"title":"Recycle via Electronics Take-Back","detail":"Drop off at a certified IT e-waste recycler—never put circuit boards or fans in municipal landfill bins."}]',
      array['thm-02','overheat','hot','fan','thermal','shutdown','loud fan','throttling','dust']
    ),
    (
      'GL-LT-L14', 'BAT-SWL', 'Swollen Lithium-Ion Battery Pack', 'Electronics', 'critical_dispose', 'proper_dispose',
      'Trackpad lifting up, bottom case bulging, battery draining instantly from 40% to 0%, or sweet chemical odor.',
      'FIRE HAZARD: Do NOT charge, press down, bend, or puncture the swollen battery. Keep away from heat and combustibles.',
      '[{"step":1,"title":"Stop charging & power down","detail":"Unplug AC power immediately, shut down the OS completely (not Sleep mode), and place laptop on a non-flammable stone/tile surface."},{"step":2,"title":"Replacement only by trained handler","detail":"Only remove a swollen Li-Ion pack outdoors or in a ventilated area if screws loosen without prying; do not use metal tools near the cell pouch."}]',
      '[{"step":1,"title":"Isolate battery pack safely","detail":"Place swollen pack inside a fire-safe container or sand-lined metal tin; tape connector pins with electrical/Kapton tape to prevent shorting."},{"step":2,"title":"Never place in household trash or curbside bins","detail":"Lithium batteries crushed in garbage trucks cause severe thermal runaway fires."},{"step":3,"title":"Certified Battery / E-Waste Drop-Off","detail":"Deliver personally to an authorized R2/e-Stewards battery recycler or NordicHome partner service counter and log Return in GreenLoop."}]',
      array['bat-swl','battery','swollen','bulging','trackpad lift','spicy pillow','lithium','charging fault','not charging']
    ),
    (
      'GL-FR-F300', 'F07', 'Evaporator Frost Buildup & Door Seal Leak', 'Appliances', 'moderate', 'repair',
      'Freezer ice crust blocking vents, fridge section above 7C, or condensation pooling inside crisper drawer.',
      'Unplug refrigerator and transfer perishables to an insulated cooler before manual defrosting.',
      '[{"step":1,"title":"Clean rear condenser coils","detail":"Vacuum dust buildup off bottom/rear condenser grid to restore heat exchange efficiency."},{"step":2,"title":"Unclog defrost drain & test gasket","detail":"Allow ice to melt naturally (never chip with knives), flush the rear defrost drain hole with warm water, and perform a paper-strip tightness check around the rubber door gasket."},{"step":3,"title":"Inspect door hinges & restart","detail":"Wipe magnetic seal with mild soap, re-level front feet slightly backward so doors close flush, and wait 4 hours to stabilize temperature."}]',
      '[{"step":1,"title":"Empty & defrost completely","detail":"Remove all glass shelves and food containers 24 hours before pickup."},{"step":2,"title":"Refrigerant-safe WEEE disposal","detail":"Schedule certified appliance haul-away; never puncture cooling tubes containing pressurized refrigerant or compressor oil."}]',
      array['f07','frost','ice','warm','not cooling','seal','gasket','condensation','fridge']
    ),
    (
      'GL-FR-F300', 'CMP-REF', 'Compressor Lockup or Refrigerant Leak', 'Appliances', 'critical_dispose', 'proper_dispose',
      'Clicking overload relay every 2 minutes, warm cabinet despite continuous hum, oily residue on copper rear pipes, or chemical smell.',
      'Unplug unit, open windows to ventilate (isobutane R600a is flammable), and keep open flames/sparks away.',
      '[{"step":1,"title":"Unplug & ventilate area","detail":"Disconnect mains plug safely at the wall, ventilate the room for 15 minutes, and inspect for compressor relay click."}]',
      '[{"step":1,"title":"Do NOT cut sealed refrigerant circuit","detail":"Never saw or puncture rear copper tubing or foam insulation panels; both refrigerant and blowing agents require closed-loop recovery."},{"step":2,"title":"Child-safety door prep","detail":"Remove or securely tape shut refrigerator doors before moving unit to holding area."},{"step":3,"title":"Authorized HVAC/WEEE Recycling Pickup","detail":"Hand over to a certified cold-appliance recycler that recovers compressor oil, refrigerant gases, copper coils, and steel cabinet."}]',
      array['cmp-ref','compressor','leak','refrigerant','clicking','not cold','oily','chemical smell','broken fridge']
    ),
    (
      'GL-ET-J10', 'SEAM-DWR', 'Seam Tape Peeling & Water Soaking Through', 'Apparel', 'low', 'repair',
      'Water wetting out outer fabric instead of beading, or inner waterproof seam tape lifting near shoulders/cuffs.',
      'Use low synthetic iron heat with a protective pressing cloth so shell membrane does not melt.',
      '[{"step":1,"title":"Wash with residue-free technical cleaner","detail":"Run a 30C gentle wash using pure liquid tech wash—avoid fabric softeners that clog breathable pores."},{"step":2,"title":"Re-bond lifted seam tape","detail":"Place parchment paper over peeled seam tape and press firmly with a low-heat dry iron for 8 seconds."},{"step":3,"title":"Reactivate or spray DWR finish","detail":"Apply water-based PFC-free DWR spray onto damp outer shell and tumble warm (or air dry per label)."}]',
      '[{"step":1,"title":"Clean before textile recovery","detail":"Wash and dry damaged garment and close all zippers/velcro tabs."},{"step":2,"title":"Textile take-back bin","detail":"Return worn shell to brand take-back bin for mechanical/chemical nylon fiber recycling instead of landfill disposal."}]',
      array['seam','tape','waterproof','leak','wet','dwr','rip','tear','jacket']
    )
) as g(product_sku, error_code, issue_title, appliance_category, severity, recommended_action, symptoms, safety_warning, repair_steps, disposal_steps, ai_keywords)
  on p.sku = g.product_sku
where not exists (
  select 1 from public.product_care_guides existing
  where existing.product_id = p.id and existing.error_code = g.error_code
);
