# Что вырезано из Create и его аддонов под средневековье

Политика: пар, двигатели, электрика и огнестрел выше чугунного уходят; остаются ветряки, вода,
ручная механика и осадные орудия из дерева, кованого железа, чугуна и бронзы.

| Мод | Лицензия | Как вырезано |
| --- | --- | --- |
| Create: Atmospherics (`aeronauticswinds`) | ARR | KubeJS: рецепты удалены, предметы в тегах `empirecraft:hidden` и `c:hidden_from_recipe_viewers` |
| Create: Aeronautics + Simulated + Offroad | ARR | KubeJS: то же |
| Create | MIT | правка jar: удалены файлы рецептов |
| Create Big Cannons | MIT | правка jar: удалены файлы рецептов |

Предметы остаются в реестре (иначе сломались бы сохранения и ссылки других модов), но получить их
нельзя: рецепта нет, в просмотрщике рецептов они скрыты. Рецепты, которые после этого стали
мёртвыми (нужен вырезанный предмет), удалены каскадом.

Скрипты: `kubejs/server_scripts/zzzzzzzzzzzzzzzzzz_empirecraft_age_cuts.js` (новый) и
`zzzzzzzzzzzzzzz_empirecraft_content_cuts.js` (правка: чугун больше не вырезается из CBC).

## Create: Atmospherics — 10
- `aeronauticswinds:climate_sensor` — Climate Sensor
- `aeronauticswinds:cold_water_bucket` — Cold Water Bucket
- `aeronauticswinds:creative_greenhouse_radiator` — Creative Greenhouse Radiator
- `aeronauticswinds:greenhouse_radiator` — Greenhouse Radiator
- `aeronauticswinds:grow_light` — Horticultural Grow Light
- `aeronauticswinds:hot_water_bucket` — Boiling Water Bucket
- `aeronauticswinds:infrared_grow_light` — Infrared Grow Light
- `aeronauticswinds:steam_flap_valve` — Steam Vent
- `aeronauticswinds:wind_rider` — Wind Rider
- `aeronauticswinds:wind_rider_handles`

## Create: Aeronautics (+ Simulated, Offroad) — 48
- `aeronautics:adjustable_burner` — Hot Air Burner
- `aeronautics:andesite_propeller` — Andesite Propeller
- `aeronautics:aviators_goggles` — Aviator's Goggles
- `aeronautics:gyroscopic_propeller_bearing` — Gyroscopic Propeller Bearing
- `aeronautics:mounted_potato_cannon` — Mounted Potato Cannon
- `aeronautics:propeller_bearing` — Propeller Bearing
- `aeronautics:smart_propeller` — Smart Propeller
- `aeronautics:steam_vent` — Steam Vent
- `aeronautics:wooden_propeller` — Wooden Propeller
- `offroad:borehead_bearing` — Borehead Bearing
- `offroad:large_tire` — Large Tire
- `offroad:monstrous_tire` — Monstrous Tire
- `offroad:rockcutting_wheel` — Rock Cutting Wheel
- `offroad:small_tire` — Small Tire
- `offroad:tire` — Tire
- `offroad:wheel_mount` — Wheel Mount
- `simulated:altitude_sensor` — Altitude Sensor
- `simulated:analog_transmission` — Analog Transmission
- `simulated:black_portable_engine` — Black Portable Engine
- `simulated:blue_portable_engine` — Blue Portable Engine
- `simulated:brown_portable_engine` — Brown Portable Engine
- `simulated:cyan_portable_engine` — Cyan Portable Engine
- `simulated:directional_gearshift` — Directional Gearshift
- `simulated:directional_linked_receiver` — Directional Linked Receiver
- `simulated:engine_assembly` — Engine Assembly
- `simulated:gimbal_sensor` — Gimbal Sensor
- `simulated:gray_portable_engine` — Gray Portable Engine
- `simulated:green_portable_engine` — Green Portable Engine
- `simulated:incomplete_engine_assembly` — Incomplete Engine Assembly
- `simulated:laser_pointer` — Laser Pointer
- `simulated:laser_sensor` — Laser Sensor
- `simulated:light_blue_portable_engine` — Light Blue Portable Engine
- `simulated:light_gray_portable_engine` — Light Gray Portable Engine
- `simulated:lime_portable_engine` — Lime Portable Engine
- `simulated:linked_typewriter` — Linked Typewriter
- `simulated:magenta_portable_engine` — Magenta Portable Engine
- `simulated:modulating_linked_receiver` — Modulating Linked Receiver
- `simulated:optical_sensor` — Optical Sensor
- `simulated:orange_portable_engine` — Orange Portable Engine
- `simulated:pink_portable_engine` — Pink Portable Engine
- `simulated:purple_portable_engine` — Purple Portable Engine
- `simulated:red_portable_engine` — Red Portable Engine
- `simulated:redstone_accumulator` — Redstone Accumulator
- `simulated:redstone_inductor` — Redstone Inductor
- `simulated:redstone_magnet` — Redstone Magnet
- `simulated:velocity_sensor` — Velocity Sensor
- `simulated:white_portable_engine` — White Portable Engine
- `simulated:yellow_portable_engine` — Yellow Portable Engine

## Create — 2
- `create:empty_blaze_burner` — Empty Blaze Burner
- `create:steam_engine` — Steam Engine

## Create Big Cannons — 144
- `createbigcannons:ap_autocannon_round` — Armor Piercing (AP) Autocannon Round
- `createbigcannons:ap_shell` — Armor Piercing (AP) Shell
- `createbigcannons:ap_shell_base_fuze`
- `createbigcannons:ap_shell_head_fuze`
- `createbigcannons:ap_shot` — Armor Piercing (AP) Shot
- `createbigcannons:autocannon_ammo_container` — Autocannon Ammo Container
- `createbigcannons:autocannon_barrel_cast_mould` — Autocannon Barrel Cast Mould
- `createbigcannons:autocannon_breech_cast_mould` — Autocannon Breech Cast Mould
- `createbigcannons:autocannon_cartridge` — Autocannon Cartridge
- `createbigcannons:autocannon_cartridge_sheet` — Autocannon Cartridge Sheet
- `createbigcannons:autocannon_recoil_spring_cast_mould` — Autocannon Recoil Spring Cast Mould
- `createbigcannons:big_cartridge` — Big Cartridge
- `createbigcannons:big_cartridge_sheet` — Big Cartridge Sheet
- `createbigcannons:bronze_autocannon_barrel` — Bronze Autocannon Barrel
- `createbigcannons:bronze_autocannon_breech` — Bronze Autocannon Breech
- `createbigcannons:bronze_autocannon_breech_extractor` — Bronze Autocannon Breech Extractor
- `createbigcannons:bronze_autocannon_recoil_spring` — Bronze Autocannon Recoil Spring
- `createbigcannons:bronze_quickfiring_breech` — Bronze Quick-Firing Breech
- `createbigcannons:built_up_nethersteel_cannon_barrel` — Built-Up Nethersteel Cannon Barrel
- `createbigcannons:built_up_nethersteel_cannon_chamber` — Built-Up Nethersteel Cannon Chamber
- `createbigcannons:built_up_steel_cannon_barrel` — Built-Up Steel Cannon Barrel
- `createbigcannons:built_up_steel_cannon_chamber` — Built-Up Steel Cannon Chamber
- `createbigcannons:cast_iron_autocannon_barrel` — Cast Iron Autocannon Barrel
- `createbigcannons:cast_iron_autocannon_breech` — Cast Iron Autocannon Breech
- `createbigcannons:cast_iron_autocannon_breech_extractor` — Cast Iron Autocannon Breech Extractor
- `createbigcannons:cast_iron_autocannon_recoil_spring` — Cast Iron Autocannon Recoil Spring
- `createbigcannons:cast_iron_quickfiring_breech` — Cast Iron Quick-Firing Breech
- `createbigcannons:congealed_nitro` — Congealed Nitro
- `createbigcannons:creative_autocannon_ammo_container` — Creative Autocannon Ammo Container
- `createbigcannons:delayed_impact_fuze` — Delayed Impact Fuze
- `createbigcannons:delayed_inertia_fuze` — Delayed Inertia Fuze
- `createbigcannons:empty_autocannon_cartridge` — Empty Autocannon Cartridge
- `createbigcannons:empty_machine_gun_round` — Empty Machine Gun Round
- `createbigcannons:filled_autocannon_cartridge` — Filled Autocannon Cartridge
- `createbigcannons:flak_autocannon_round` — Flak Autocannon Round
- `createbigcannons:fluid_shell` — Fluid Shell
- `createbigcannons:fluid_shell_base_fuze`
- `createbigcannons:fluid_shell_head_fuze`
- `createbigcannons:gas_mask` — Gas Mask
- `createbigcannons:guncotton` — Guncotton
- `createbigcannons:hardened_nitro` — Hardened Nitro
- `createbigcannons:he_shell` — High Explosive (HE) Shell
- `createbigcannons:he_shell_base_fuze`
- `createbigcannons:he_shell_head_fuze`
- `createbigcannons:impact_fuze` — Impact Fuze
- `createbigcannons:incomplete_bronze_autocannon_breech` — Incomplete Bronze Autocannon Breech
- `createbigcannons:incomplete_bronze_autocannon_recoil_spring` — Incomplete Bronze Autocannon Recoil Spring
- `createbigcannons:incomplete_cast_iron_autocannon_breech` — Incomplete Cast Iron Autocannon Breech
- `createbigcannons:incomplete_cast_iron_autocannon_recoil_spring` — Incomplete Cast Iron Autocannon Recoil Spring
- `createbigcannons:incomplete_nethersteel_screw_breech` — Incomplete Nethersteel Screw Breech
- `createbigcannons:incomplete_steel_autocannon_breech` — Incomplete Steel Autocannon Breech
- `createbigcannons:incomplete_steel_autocannon_recoil_spring` — Incomplete Steel Autocannon Recoil Spring
- `createbigcannons:incomplete_steel_screw_breech` — Incomplete Steel Screw Breech
- `createbigcannons:incomplete_steel_sliding_breech` — Incomplete Steel Sliding Breech
- `createbigcannons:inertia_fuze` — Inertia Fuze
- `createbigcannons:large_nethersteel_cannon_layer` — Large Nethersteel Cannon Layer
- `createbigcannons:large_steel_cannon_layer` — Large Steel Cannon Layer
- `createbigcannons:machine_gun_round` — Machine Gun Round
- `createbigcannons:medium_nethersteel_cannon_layer` — Medium Nethersteel Cannon Layer
- `createbigcannons:medium_steel_cannon_layer` — Medium Steel Cannon Layer
- `createbigcannons:molten_nethersteel_bucket` — Molten Nethersteel Bucket
- `createbigcannons:molten_steel_bucket` — Molten Steel Bucket
- `createbigcannons:nethersteel_block` — Block of Nethersteel
- `createbigcannons:nethersteel_cannon_barrel` — Nethersteel Cannon Barrel
- `createbigcannons:nethersteel_cannon_chamber` — Nethersteel Cannon Chamber
- `createbigcannons:nethersteel_ingot` — Nethersteel Ingot
- `createbigcannons:nethersteel_nugget` — Nethersteel Nugget
- `createbigcannons:nethersteel_screw_breech` — Nethersteel Screw Breech
- `createbigcannons:nethersteel_screw_lock` — Nethersteel Screw Lock
- `createbigcannons:nitropowder` — Nitropowder
- `createbigcannons:packed_guncotton` — Packed Guncotton
- `createbigcannons:partial_bronze_autocannon_breech_extractor` — Partial Bronze Autocannon Breech Extractor
- `createbigcannons:partial_cast_iron_autocannon_breech_extractor` — Partial Cast Iron Autocannon Breech Extractor
- `createbigcannons:partial_recoil_spring` — Partial Recoil Spring
- `createbigcannons:partial_steel_autocannon_breech_extractor` — Partial Steel Autocannon Breech Extractor
- `createbigcannons:partially_assembled_machine_gun_round` — Partially Assembled Machine Gun Round
- `createbigcannons:partially_filled_autocannon_cartridge` — Partially Filled Autocannon Cartridge
- `createbigcannons:partially_formed_autocannon_cartridge` — Partially Formed Autocannon Cartridge
- `createbigcannons:partially_formed_autocannon_cartridge1`
- `createbigcannons:partially_formed_autocannon_cartridge2`
- `createbigcannons:partially_formed_autocannon_cartridge3`
- `createbigcannons:partially_formed_autocannon_cartridge4`
- `createbigcannons:partially_formed_big_cartridge` — Partially Formed Big Cartridge
- `createbigcannons:partially_formed_big_cartridge1`
- `createbigcannons:partially_formed_big_cartridge2`
- `createbigcannons:partially_formed_big_cartridge3`
- `createbigcannons:proximity_fuze` — Proximity Fuze
- `createbigcannons:quickfiring_mechanism` — Quick-Firing Mechanism
- `createbigcannons:screw_breech_cast_mould` — Screw Breech Cast Mould
- `createbigcannons:screw_lock`
- `createbigcannons:shrapnel_shell` — Shrapnel Shell
- `createbigcannons:shrapnel_shell_base_fuze`
- `createbigcannons:shrapnel_shell_head_fuze`
- `createbigcannons:small_nethersteel_cannon_layer` — Small Nethersteel Cannon Layer
- `createbigcannons:small_steel_cannon_layer` — Small Steel Cannon Layer
- `createbigcannons:smoke_shell` — Smoke Shell
- `createbigcannons:smoke_shell_base_fuze`
- `createbigcannons:smoke_shell_head_fuze`
- `createbigcannons:steel_autocannon_barrel` — Steel Autocannon Barrel
- `createbigcannons:steel_autocannon_breech` — Steel Autocannon Breech
- `createbigcannons:steel_autocannon_breech_extractor` — Steel Autocannon Breech Extractor
- `createbigcannons:steel_autocannon_recoil_spring` — Steel Autocannon Recoil Spring
- `createbigcannons:steel_block` — Block of Steel
- `createbigcannons:steel_cannon_barrel` — Steel Cannon Barrel
- `createbigcannons:steel_cannon_chamber` — Steel Cannon Chamber
- `createbigcannons:steel_ingot` — Steel Ingot
- `createbigcannons:steel_quickfiring_breech` — Steel Quick-Firing Breech
- `createbigcannons:steel_scrap` — Steel Scrap
- `createbigcannons:steel_screw_breech` — Steel Screw Breech
- `createbigcannons:steel_screw_lock` — Steel Screw Lock
- `createbigcannons:steel_sliding_breech` — Steel Sliding Breech
- `createbigcannons:steel_sliding_breechblock` — Steel Sliding Breechblock
- `createbigcannons:thick_nethersteel_cannon_chamber` — Thick Nethersteel Cannon Chamber
- `createbigcannons:thick_steel_cannon_chamber` — Thick Steel Cannon Chamber
- `createbigcannons:timed_fuze` — Timed Fuze
- `createbigcannons:tracer_tip` — Tracer Tip
- `createbigcannons:traffic_cone` — Traffic Cone
- `createbigcannons:unbored_bronze_autocannon_barrel` — Unbored Bronze Autocannon Barrel
- `createbigcannons:unbored_bronze_autocannon_breech` — Unbored Bronze Autocannon Breech
- `createbigcannons:unbored_bronze_autocannon_recoil_spring` — Unbored Bronze Autocannon Recoil Spring
- `createbigcannons:unbored_cast_iron_autocannon_barrel` — Unbored Cast Iron Autocannon Barrel
- `createbigcannons:unbored_cast_iron_autocannon_breech` — Unbored Cast Iron Autocannon Breech
- `createbigcannons:unbored_cast_iron_autocannon_recoil_spring` — Unbored Cast Iron Autocannon Recoil Spring
- `createbigcannons:unbored_large_nethersteel_cannon_layer` — Unbored Large Nethersteel Cannon Layer
- `createbigcannons:unbored_large_steel_cannon_layer` — Unbored Large Steel Cannon Layer
- `createbigcannons:unbored_medium_nethersteel_cannon_layer` — Unbored Medium Nethersteel Cannon Layer
- `createbigcannons:unbored_medium_steel_cannon_layer` — Unbored Medium Steel Cannon Layer
- `createbigcannons:unbored_nethersteel_screw_breech` — Unbored Nethersteel Screw Breech
- `createbigcannons:unbored_small_nethersteel_cannon_layer` — Unbored Small Nethersteel Cannon Layer
- `createbigcannons:unbored_small_steel_cannon_layer` — Unbored Small Steel Cannon Layer
- `createbigcannons:unbored_steel_autocannon_barrel` — Unbored Steel Autocannon Barrel
- `createbigcannons:unbored_steel_autocannon_breech` — Unbored Steel Autocannon Breech
- `createbigcannons:unbored_steel_autocannon_recoil_spring` — Unbored Steel Autocannon Recoil Spring
- `createbigcannons:unbored_steel_screw_breech` — Unbored Steel Screw Breech
- `createbigcannons:unbored_steel_sliding_breech` — Unbored Steel Sliding Breech
- `createbigcannons:unbored_very_large_nethersteel_cannon_layer` — Unbored Very Large Nethersteel Cannon Layer
- `createbigcannons:unbored_very_large_steel_cannon_layer` — Unbored Very Large Steel Cannon Layer
- `createbigcannons:unbored_very_small_nethersteel_cannon_layer` — Unbored Very Small Nethersteel Cannon Layer
- `createbigcannons:unbored_very_small_steel_cannon_layer` — Unbored Very Small Steel Cannon Layer
- `createbigcannons:very_large_nethersteel_cannon_layer` — Very Large Nethersteel Cannon Layer
- `createbigcannons:very_large_steel_cannon_layer` — Very Large Steel Cannon Layer
- `createbigcannons:very_small_nethersteel_cannon_layer` — Very Small Nethersteel Cannon Layer
- `createbigcannons:very_small_steel_cannon_layer` — Very Small Steel Cannon Layer
- `createbigcannons:wired_fuze` — Wired Fuze
