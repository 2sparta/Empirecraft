// Empirecraft age policy, part two: the industrial half of Create's addons.
//
// Create: Atmospherics and Create: Aeronautics ship under all-rights-reserved licences, so
// their jars are never opened. Everything here is cut at the data level instead: no recipe
// may produce the listed items, and the items are hidden from creative and recipe viewers.
// Existing items in a saved world stay; nothing new can be obtained.
//
// The industrial pieces of Create itself and of Create Big Cannons are cut inside their own
// MIT jars (see the pack notes), so they are not repeated here.

// Sails, masts, anchors and weather are the medieval half of Atmospherics and stay.
// Greenhouses with powered grow lights, the radiator loop and the electronic instruments go.
const ATMOSPHERICS_CUT = [
  'aeronauticswinds:greenhouse_radiator',
  'aeronauticswinds:creative_greenhouse_radiator',
  'aeronauticswinds:grow_light',
  'aeronauticswinds:infrared_grow_light',
  'aeronauticswinds:climate_sensor',
  'aeronauticswinds:steam_flap_valve',
  'aeronauticswinds:wind_rider',
  'aeronauticswinds:wind_rider_handles',
  'aeronauticswinds:hot_water_bucket',
  'aeronauticswinds:cold_water_bucket'
];

// Aeronautics: airship envelopes, ropes and bearings stay; propellers, jet engines, motor
// wheels and electronic sensors go.
const AERONAUTICS_CUT = [
  'aeronautics:propeller_bearing',
  'aeronautics:gyroscopic_propeller_bearing',
  'aeronautics:smart_propeller',
  'aeronautics:wooden_propeller',
  'aeronautics:andesite_propeller',
  'aeronautics:mounted_potato_cannon',
  'aeronautics:aviators_goggles',
  'aeronautics:steam_vent',
  'aeronautics:adjustable_burner',
  'offroad:wheel_mount',
  'offroad:large_tire',
  'offroad:monstrous_tire',
  'offroad:small_tire',
  'offroad:tire',
  'offroad:rockcutting_wheel',
  'offroad:borehead_bearing',
  'simulated:engine_assembly',
  'simulated:incomplete_engine_assembly',
  'simulated:black_portable_engine',
  'simulated:blue_portable_engine',
  'simulated:brown_portable_engine',
  'simulated:cyan_portable_engine',
  'simulated:gray_portable_engine',
  'simulated:green_portable_engine',
  'simulated:light_blue_portable_engine',
  'simulated:light_gray_portable_engine',
  'simulated:lime_portable_engine',
  'simulated:magenta_portable_engine',
  'simulated:orange_portable_engine',
  'simulated:pink_portable_engine',
  'simulated:purple_portable_engine',
  'simulated:red_portable_engine',
  'simulated:white_portable_engine',
  'simulated:yellow_portable_engine',
  'simulated:laser_pointer',
  'simulated:laser_sensor',
  'simulated:optical_sensor',
  'simulated:altitude_sensor',
  'simulated:velocity_sensor',
  'simulated:gimbal_sensor',
  'simulated:analog_transmission',
  'simulated:directional_gearshift',
  'simulated:directional_linked_receiver',
  'simulated:modulating_linked_receiver',
  'simulated:linked_typewriter',
  'simulated:redstone_accumulator',
  'simulated:redstone_inductor',
  'simulated:redstone_magnet'
];

const AGE_CUT_OUTPUTS = ATMOSPHERICS_CUT.concat(AERONAUTICS_CUT);

ServerEvents.recipes(event => {
  AGE_CUT_OUTPUTS.forEach(output => event.remove({ output }));
  // Parts that only feed the cut machines, so their assembly recipes go too.
  event.remove({ id: /^aeronauticswinds:(greenhouse|grow_light|radiator|climate_sensor|steam_flap)/ });
  event.remove({ id: /^aeronautics:(propeller|steam_vent|potato_cannon)/ });
  event.remove({ id: /^offroad:(wheel|tire|large_tire|monstrous_tire|small_tire|borehead)/ });
  event.remove({ id: /^simulated:(engine|portable_engine|laser|optical_sensor|altitude_sensor|velocity_sensor|gimbal_sensor)/ });
});

ServerEvents.tags('item', event => {
  event.add('empirecraft:hidden', AGE_CUT_OUTPUTS);
  event.add('c:hidden_from_recipe_viewers', AGE_CUT_OUTPUTS);
});
