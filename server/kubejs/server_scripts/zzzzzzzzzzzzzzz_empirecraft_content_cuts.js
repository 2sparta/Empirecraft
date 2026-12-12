// Empirecraft content policy: metals, preserves and artillery that do not fit the pack's age.
//
// Everything below is cut at the recipe level: no recipe in the pack may produce these
// items, and the loot pass strips them from generated chests. Items that already exist in
// a saved world stay, but nothing new can be made.

const REMOVED_OUTPUTS = [
  // TFC keeps only the metals that can actually be smelted from its ores.
  /(red_steel|blue_steel|bismuth_bronze|black_bronze)/,
  // TFC preserves: the pack has no sugar industry, so jars never appear.
  /^tfc:jar\//,
  // Create Big Cannons: bronze is the ceiling, and only solid shot, mortar and grapeshot remain.
  /^createbigcannons:(cast_iron|steel|nethersteel|built_up_steel|built_up_nethersteel)/,
  /^createbigcannons:(ap_|he_|shrapnel|fluid_|smoke|autocannon)/
];

ServerEvents.recipes(event => {
  REMOVED_OUTPUTS.forEach(pattern => event.remove({ output: pattern }));
});

// Flora Expansion: cactus (spiked leather) armour and the hand mill are outside the pack's
// technology, so their recipes go; every hand-mill grinding job is re-registered on the
// TFC quern instead (kubejs/data/tfc/recipe/quern/flora_*.json).
const FLORA_CUT_IDS = [
  'floraexpansion:hand_mill',
  'floraexpansion:spiked_leather_helmet',
  'floraexpansion:spiked_leather_chestplate',
  'floraexpansion:spiked_leather_leggings',
  'floraexpansion:spiked_leather_boots'
];

ServerEvents.recipes(event => {
  FLORA_CUT_IDS.forEach(id => event.remove({ id }));
  event.remove({ id: /^floraexpansion:grinding\// });
});

// Weavers Paradise: the spinning jenny and the four magic flowers are outside the pack's
// setting; the flowers are also removed from world generation in
// kubejs/data/weaversparadise/neoforge/biome_modifier/. Their items are listed in the
// empirecraft:hidden and c:hidden_from_recipe_viewers tags.
const WEAVERS_CUT_OUTPUTS = [
  'weaversparadise:spinning_jenny',
  'weaversparadise:chroma_flower',
  'weaversparadise:chromatic_bloom',
  'weaversparadise:starbloom',
  'weaversparadise:witchroot',
  'weaversparadise:chromatic_bloom_fruit',
  'weaversparadise:starbloom_fruit',
  'weaversparadise:witchroot_fruit',
  'weaversparadise:witchroot_fruit_cooked'
];

ServerEvents.recipes(event => {
  event.remove({ id: 'weaversparadise:misc/spinning_jenny_recipe' });
  WEAVERS_CUT_OUTPUTS.forEach(output => event.remove({ output }));
});
