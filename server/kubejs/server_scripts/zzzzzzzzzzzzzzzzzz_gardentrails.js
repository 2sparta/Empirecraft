// Garden Trails silk chain for Empirecraft.
// Shipped in both kubejs/ and server/kubejs/; those copies must stay identical.
//
// cocoon (random 500-3500 m reel) -> boiled in a heated cauldron -> silk threads (650 m each)
// cocoon on a mulberry bush -> adult silkmoth (the butterfly stage) -> eggs
//
// Temperature and rainfall come from TFC climate. Biome is never checked: it only
// decides where mulberry bushes generate.

const EC_GT = {
  cocoon: 'gardentrails:silk_cocoons',
  silk: 'gardentrails:silk',
  eggs: 'gardentrails:silk_worm_eggs',
  moth: 'gardentrails:silkmoth',
  mulberry: 'gardentrails:mulberry',
  metresPerThread: 650,
  minReel: 500,
  maxReel: 3500,
  minTemperature: 16.0,
  maxTemperature: 32.0,
  minRainfall: 180.0,
  maxRainfall: 500.0,
  heatSources: [
    'minecraft:fire',
    'minecraft:soul_fire',
    'minecraft:campfire',
    'minecraft:soul_campfire',
    'minecraft:lava',
    'minecraft:magma_block',
    'minecraft:lit_furnace',
    'minecraft:lit_smoker',
    'minecraft:lit_blast_furnace',
    'tfc:firepit',
    'tfc:charcoal_forge',
    'tfc:pot',
    'tfc:grill',
  ],
}

let ecGtClimateClass = null

function ecGtClimate() {
  if (ecGtClimateClass === null) {
    try {
      ecGtClimateClass = Java.loadClass('net.dries007.tfc.util.climate.Climate')
    } catch (error) {
      ecGtClimateClass = false
      console.warn('[empirecraft] TFC climate is not loaded, Garden Trails climate gate is disabled')
    }
  }
  return ecGtClimateClass
}

function ecGtClimateOk(level, pos) {
  let climate = ecGtClimate()
  if (!climate) {
    return true
  }
  let temperature = climate.getTemperature(level, pos)
  let rainfall = climate.getRainfall(level, pos)
  return (
    temperature >= EC_GT.minTemperature &&
    temperature <= EC_GT.maxTemperature &&
    rainfall >= EC_GT.minRainfall &&
    rainfall <= EC_GT.maxRainfall
  )
}

function ecGtReelLength(stack) {
  let tag = stack.getTag()
  if (tag == null || !tag.contains('silk_length')) {
    return 0
  }
  return tag.getInt('silk_length')
}

function ecGtRollReel(stack) {
  let length = EC_GT.minReel + Math.floor(Math.random() * (EC_GT.maxReel - EC_GT.minReel + 1))
  stack.getOrCreateTag().putInt('silk_length', length)
  return length
}

function ecGtThreads(length) {
  return Math.max(1, Math.round(length / EC_GT.metresPerThread))
}

EntityEvents.spawned('minecraft:item', event => {
  let entity = event.entity
  let stack = entity.getItem()

  if (stack.id == EC_GT.cocoon) {
    if (ecGtReelLength(stack) <= 0) {
      ecGtRollReel(stack)
      entity.setItem(stack)
    }
  } else if (stack.id == EC_GT.eggs) {
    if (!ecGtClimateOk(entity.level, entity.blockPosition())) {
      entity.discard()
    }
  }
})

BlockEvents.rightClicked('minecraft:water_cauldron', event => {
  let stack = event.item
  if (stack.id != EC_GT.cocoon) {
    return
  }

  let below = String(event.block.offset(0, -1, 0).id)
  if (!EC_GT.heatSources.includes(below)) {
    event.player.tell(Text.translate('empirecraft.gardentrails.need_heat'))
    event.cancel()
    return
  }

  let waterLevel = Number(event.block.properties.level || '3')
  let length = ecGtReelLength(stack)
  if (length <= 0) {
    length = ecGtRollReel(stack)
  }
  let threads = ecGtThreads(length)

  event.cancel()
  stack.shrink(1)
  event.player.give(Item.of(EC_GT.silk, threads))

  try {
    if (waterLevel <= 1) {
      event.block.set('minecraft:cauldron')
    } else {
      event.block.set('minecraft:water_cauldron', { level: String(waterLevel - 1) })
    }
  } catch (error) {
    console.warn('[empirecraft] could not lower the cauldron water level: ' + error)
  }

  event.player.tell(Text.translate('empirecraft.gardentrails.boiled', threads, length))
})

BlockEvents.rightClicked(EC_GT.mulberry, event => {
  let stack = event.item
  if (stack.id != EC_GT.cocoon) {
    return
  }

  event.cancel()
  if (!ecGtClimateOk(event.level, event.block.pos)) {
    event.player.tell(Text.translate('empirecraft.gardentrails.butterfly_refused'))
    return
  }

  stack.shrink(1)
  let moth = event.level.createEntity(EC_GT.moth)
  let pos = event.block.pos
  moth.setPosition(pos.x + 0.5, pos.y + 1.1, pos.z + 0.5)
  moth.spawn()
  event.player.tell(Text.translate('empirecraft.gardentrails.butterfly'))
})

ServerEvents.recipes(event => {
  // Three cocoons used to be a fixed silk thread; cocoons now go through boiling.
  event.remove({ id: 'gardentrails:silk' })
  // Eggs used to come straight out of a cocoon; the butterfly stage now lays them.
  event.remove({ id: 'gardentrails:silk_worm_eggs' })
})
