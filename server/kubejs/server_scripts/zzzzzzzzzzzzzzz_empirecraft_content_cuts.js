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
  // Create Big Cannons: cast iron is the ceiling, and only solid shot, mortar and grapeshot remain.
  // Cast iron itself (ingots, blocks, barrels, breeches) stays, so it is not in this pattern.
  /^createbigcannons:(steel|nethersteel|built_up_steel|built_up_nethersteel)/,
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

// Preserves that Fruits Delight already makes. The TFC and Flora Expansion versions of the
// same fruit are hidden in the empirecraft:hidden and c:hidden_from_recipe_viewers tags; their
// production goes, and the fruit itself is routed into the Fruits Delight recipe instead.
const DUPLICATE_JAM_FRUITS = ['blueberry', 'cranberry', 'lemon', 'melon_slice', 'orange', 'peach'];

ServerEvents.recipes(event => {
  DUPLICATE_JAM_FRUITS.forEach(fruit => event.remove({ id: `tfc:crafting/${fruit}_jam` }));
  event.remove({ id: /^tfc:pot\/jam_(blueberry|cranberry|lemon|melon_slice|orange|peach)(_|$)/ });
  event.remove({ id: 'floraexpansion:apple_jam' });
  event.remove({ id: 'floraexpansion:blueberry_jam' });
});

ServerEvents.tags('item', event => {
  // TFC fruit feeds the Fruits Delight cooking recipes.
  event.add('c:foods/fruits/blueberry', 'tfc:food/blueberry');
  event.add('c:foods/fruits/cranberry', 'tfc:food/cranberry');
  event.add('c:foods/fruits/lemon', 'tfc:food/lemon');
  event.add('c:foods/fruits/orange', 'tfc:food/orange');
  event.add('c:foods/fruits/peach', 'tfc:food/peach');
  event.add('c:foods/fruits/melon', 'minecraft:melon_slice');
  event.add('c:foods/fruits/melon', 'tfc:food/melon_slice');
  event.add('c:foods/fruits/blueberry', 'floraexpansion:blueberries');

  // Jam sandwiches and preserves accept the Fruits Delight jars after the TFC ones are gone.
  event.remove('tfc:foods/jam', DUPLICATE_JAM_FRUITS.map(fruit => `tfc:${fruit}_jam`));
  event.add('tfc:foods/jam', 'fruitsdelight:blueberry_jam');
  event.add('tfc:foods/jam', 'fruitsdelight:cranberry_jam');
  event.add('tfc:foods/jam', 'fruitsdelight:lemon_jam');
  event.add('tfc:foods/jam', 'fruitsdelight:melon_jam');
  event.add('tfc:foods/jam', 'fruitsdelight:orange_jam');
  event.add('tfc:foods/jam', 'fruitsdelight:peach_jam');
});

// The vanilla-wood carts from AstikorCarts Redux are superseded by the TFC-wooded
// TFCAstikorCarts set; only the library stays, for its API.
const DUPLICATE_SPAWN_ITEMS = [
  'spawn:ant_spawn_egg',
  'spawn:clam',
  'spawn:clam_spawn_egg',
  'spawn:fallen_leaves',
  'spawn:red_algae',
  'spawn:sea_urchin',
  'spawn:snail_eggs',
  'spawn:snail_shell',
  'spawn:snail_spawn_egg',
  'spawn:sunflower'
];

ServerEvents.recipes(event => {
  event.remove({ output: /^astikorcartsredux:/ });
  DUPLICATE_SPAWN_ITEMS.forEach(id => event.remove({ output: id }));
});
