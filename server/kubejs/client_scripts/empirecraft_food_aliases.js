JEIEvents.hideItems(event => {
  Object.keys(global.empirecraftFoodAliases).concat(global.empirecraftRetiredFoods).forEach(id => event.hide(id))
})
