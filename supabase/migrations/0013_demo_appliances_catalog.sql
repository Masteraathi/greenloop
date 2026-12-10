-- GreenLoop: Additional Electric Appliances for Live QR & AI Repair/Disposal Demo

insert into public.products (
  id, brand_id, sku, qr_code, name, category, description, primary_materials, embodied_co2e_kg, repair_guide
)
values
  (
    'bbbb5555-5555-4555-8555-555555555555',
    'aaaa1111-1111-4111-8111-111111111111',
    'GL-AC-S15',
    'GL-AC-S15',
    'Inverter Split AC 1.5T',
    'Appliances',
    'High-efficiency R32 inverter split air conditioner with washable mesh filters and modular PCB.',
    'Copper Coils & Recycled Steel',
    410.000,
    '[{"step":1,"title":"Clean indoor evaporator mesh filter","minutes":10},{"step":2,"title":"Flush condensate drain pipe","minutes":15},{"step":3,"title":"Inspect outdoor condenser fins","minutes":20}]'::jsonb
  ),
  (
    'bbbb6666-6666-4666-8666-666666666666',
    'aaaa1111-1111-4111-8111-111111111111',
    'GL-MW-M28',
    'GL-MW-M28',
    'Convection Microwave M28',
    'Appliances',
    '28L stainless-steel convection microwave with replaceable turntable coupler and door switch assembly.',
    'Stainless Steel & Borosilicate Glass',
    82.000,
    '[{"step":1,"title":"Inspect waveguide mica cover","minutes":10},{"step":2,"title":"Clean door seal & vents","minutes":10},{"step":3,"title":"Check ceramic fuse rating","minutes":15}]'::jsonb
  )
on conflict (qr_code) do nothing;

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
      'GL-AC-S15', 'EC-01', 'Filter Clog & Condensate Drain Overflow', 'Appliances', 'low', 'repair',
      'Water dripping from indoor AC louver, weak airflow, or musty coil odor.',
      'Switch off AC isolator MCB at wall before lifting front grille.',
      '[{"step":1,"title":"Wash indoor dust filters","detail":"Slide out both mesh filters, rinse gently under lukewarm water, and dry completely in shade."},{"step":2,"title":"Clear condensate drain line","detail":"Flush the outdoor condensate hose with low-pressure warm water or wet/dry vac to clear algae biofilm."}]',
      '[{"step":1,"title":"Keep refrigerant circuit sealed","detail":"Schedule certified HVAC technician to pump down R32 refrigerant before unmounting units."},{"step":2,"title":"Authorized WEEE copper/compressor recovery","detail":"Hand over indoor and outdoor units to a certified cooling appliance recycler."}]',
      array['ec-01','dripping','water leak','airflow','filter','smell','ac','drain']
    ),
    (
      'GL-AC-S15', 'REF-R32', 'Refrigerant Leak or Outdoor Compressor Fault', 'Appliances', 'critical_dispose', 'proper_dispose',
      'Ice forming on thin copper pipe, warm air blowing, outdoor compressor breaker tripping, or hissing gas sound.',
      'R32 is mildly flammable: shut off outdoor isolator switch immediately, extinguish open flames, and ventilate room.',
      '[{"step":1,"title":"Power isolate & inspect flare nuts","detail":"Turn off breaker and book certified HVAC leak pressure testing; do not run compressor with low gas."}]',
      '[{"step":1,"title":"Never cut pressurized copper lines","detail":"Only EPA/authorized HVAC technicians may recover remaining R32 refrigerant into recovery cylinders."},{"step":2,"title":"Deliver to Certified WEEE AC Recycler","detail":"Recycle aluminum fins, copper tubing, and inverter PCB through authorized brand take-back."}]',
      array['ref-r32','refrigerant','r32','ice pipe','warm air','compressor','hissing','ac broken','leak']
    ),
    (
      'GL-MW-M28', 'MAG-DOOR', 'Door Interlock Switch or Mica Waveguide Char', 'Appliances', 'moderate', 'service_center',
      'Microwave turns on light/fan but does not heat food, or sparks near inner right mica plate.',
      'CRITICAL: Microwave ovens retain lethal high-voltage (2000V+) capacitor charge even when unplugged. NEVER open outer metal casing yourself.',
      '[{"step":1,"title":"Inspect removable mica plate & turntable","detail":"Unplug oven, wipe inner cavity grease cleanly, and replace scorched snap-in mica waveguide sheet if accessible without opening casing."},{"step":2,"title":"Service Center interlock switch check","detail":"Book authorized service for door micro-switch or magnetron diagnostics rather than opening the rear cover."}]',
      '[{"step":1,"title":"Remove glass turntable & rack","detail":"Pack loose glass plate separately or reuse/recycle glass separately."},{"step":2,"title":"Tape plug & drop off at E-Waste / WEEE","detail":"Leave outer steel shell intact so high-voltage capacitor remains shielded; deliver to certified small-appliance WEEE drop-off."}]',
      array['mag-door','not heating','sparks','microwave','mica','door switch','turntable']
    ),
    (
      'GL-MW-M28', 'HV-CAP', 'High-Voltage Transformer Smoke or Magnetron Failure', 'Appliances', 'critical_dispose', 'proper_dispose',
      'Loud buzzing hum, electrical burning odor, blown home fuse, or continuous arcing inside cavity.',
      'LETHAL VOLTAGE HAZARD: Unplug immediately, do NOT open outer cabinet, and do not throw into household bins.',
      '[{"step":1,"title":"Disconnect mains plug immediately","detail":"Let appliance sit unplugged for 24 hours away from combustibles; do not test again."}]',
      '[{"step":1,"title":"Leave chassis sealed for HV capacitor safety","detail":"Never unscrew microwave housing at home; internal high-voltage capacitors hold charge."},{"step":2,"title":"Cut plug only after 24h & hand to Certified WEEE","detail":"Deliver to certified e-waste center so steel chassis, copper transformer windings, and magnetron beryllium-oxide ceramic are safely processed."}]',
      array['hv-cap','smoke','burning','buzzing','arcing','fuse','magnetron','transformer','microwave broken']
    )
) as g(product_sku, error_code, issue_title, appliance_category, severity, recommended_action, symptoms, safety_warning, repair_steps, disposal_steps, ai_keywords)
  on p.sku = g.product_sku
where not exists (
  select 1 from public.product_care_guides existing
  where existing.product_id = p.id and existing.error_code = g.error_code
);
