// Keep the one-way exchange for linen grown before the pack switched flax crops.
ServerEvents.recipes(event => {
  if (Platform.isLoaded('floraexpansion')) event.remove({id: 'supplementaries:strings'})
})
