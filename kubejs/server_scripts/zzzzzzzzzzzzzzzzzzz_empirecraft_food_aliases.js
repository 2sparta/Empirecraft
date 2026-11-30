// priority: -23000
// Runs after the food and kitchen compatibility passes, including their added recipes.
const EC_FOOD_OUTPUTS = ['result', 'result_item', 'item_output', 'results', 'output', 'outputs', 'extra_products']
const EC_FOOD_DISABLED_RECIPES = [
  'rusticdelight:brewing/coffee',
  'rusticdelight:cutting/wild_cotton',
  'rusticdelight:wild_coffee',
  'supplementaries:rope',
  'supplementaries:rope_2',
  'floraexpansion:apple_juice',
  'fruitsdelight:botanypots/apple'
]

function ecFoodRewrite(value, aliases) {
  if (typeof value === 'string') return aliases[value] || value
  if (Array.isArray(value)) return value.map(entry => ecFoodRewrite(entry, aliases))
  if (!value || typeof value !== 'object') return value

  // Vanilla and Delight foods have no TFC food capability. Retain the check for
  // every ingredient that still uses a TFC food.
  if (value.type === 'tfc:not_rotten' && value.ingredient && aliases[value.ingredient.item]) {
    return ecFoodRewrite(value.ingredient, aliases)
  }

  const rewritten = {}
  Object.keys(value).forEach(key => { rewritten[key] = ecFoodRewrite(value[key], aliases) })
  return rewritten
}

function ecFoodHasRetiredOutput(value, aliases) {
  if (!value || typeof value !== 'object') return false
  if (Array.isArray(value)) return value.some(entry => ecFoodHasRetiredOutput(entry, aliases))
  return Object.keys(value).some(key => {
    const entry = value[key]
    if (EC_FOOD_OUTPUTS.includes(key)) {
      const result = JSON.stringify(entry)
      return Object.keys(aliases).some(id => !id.startsWith('tfc:') && result.includes(JSON.stringify(id)))
    }
    return ecFoodHasRetiredOutput(entry, aliases)
  })
}

ServerEvents.recipes(event => {
  const aliases = global.empirecraftFoodAliases
  const retired = global.empirecraftRetiredFoods
  const ingredients = Object.keys(aliases).concat(retired).map(id => JSON.stringify(id))
  const edits = {}

  function inspect(recipe) {
    if (recipe.removed) return
    const id = String(recipe.getId())
    if (EC_FOOD_DISABLED_RECIPES.includes(id)) {
      edits[id] = null
      return
    }
    recipe.serialize()
    const text = recipe.json.toString()
    if (!ingredients.some(ingredient => text.includes(ingredient))) return
    const data = JSON.parse(text)
    edits[id] = retired.some(item => text.includes(JSON.stringify(item))) || ecFoodHasRetiredOutput(data, aliases)
      ? null : ecFoodRewrite(data, aliases)
  }

  event.forEachRecipe({}, inspect)
  event.addedRecipes.forEach(inspect)
  Object.keys(edits).forEach(id => {
    event.remove({id: id})
    event.addedRecipes.removeIf(recipe => String(recipe.getId()) === id)
    if (edits[id] !== null) event.custom(edits[id]).id(id)
  })
  console.info('Empirecraft food aliases: ' + Object.keys(edits).length + ' recipe changes')
})

ServerEvents.tags('item', event => {
  const aliases = global.empirecraftFoodAliases
  Object.keys(aliases).concat(global.empirecraftRetiredFoods).forEach(id => {
    event.removeAllTagsFrom(id)
  })
  event.add('c:ropes', 'farmersdelight:rope')
  event.add('forge:ropes', 'farmersdelight:rope')
  event.add('tfc:foods/apples', 'minecraft:apple')
  event.add('tfc:foods/fruits', ['minecraft:apple', 'minecraft:melon_slice'])
  event.add('tfc:foods/vegetables', [
    'farmersdelight:cabbage', 'farmersdelight:tomato', 'farmersdelight:onion',
    'minecraft:carrot', 'minecraft:potato', 'minecraft:beetroot'
  ])
  event.add('tfc:foods/grains', ['farmersdelight:rice', 'farmersdelight:cooked_rice'])
  event.add('tfc:foods/raw_meats', [
    'minecraft:beef', 'minecraft:chicken', 'minecraft:porkchop', 'minecraft:mutton',
    'minecraft:rabbit', 'minecraft:cod', 'minecraft:salmon', 'minecraft:tropical_fish'
  ])
  event.add('tfc:foods/cooked_meats', [
    'minecraft:cooked_beef', 'minecraft:cooked_chicken', 'minecraft:cooked_porkchop',
    'minecraft:cooked_mutton', 'minecraft:cooked_rabbit', 'minecraft:cooked_cod', 'minecraft:cooked_salmon'
  ])
})

// Covers hard-coded harvest drops and previously saved item entities.
EntityEvents.spawned('minecraft:item', event => {
  const stack = event.entity.getItem()
  const id = String(stack.id)
  const canonical = global.empirecraftFoodAliases[id]
  if (canonical) {
    const replacement = Item.of(canonical, stack.count)
    if (!replacement.isEmpty()) event.entity.setItem(replacement)
  }
})
