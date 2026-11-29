// Shows the reel length stored on a Garden Trails cocoon and how many threads it boils down to.
ItemEvents.tooltip(event => {
  event.addAdvanced('gardentrails:silk_cocoons', (item, advanced, text) => {
    let tag = item.getTag()
    if (tag == null || !tag.contains('silk_length')) {
      return
    }
    let length = tag.getInt('silk_length')
    text.add(1, Text.gray(Text.translate('empirecraft.gardentrails.cocoon_length', String(length))))
    text.add(
      2,
      Text.darkGray(
        Text.translate('empirecraft.gardentrails.cocoon_threads', String(Math.max(1, Math.round(length / 650))))
      )
    )
  })
})
