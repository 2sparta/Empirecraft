# Perelom (Empirecraft port)

Source of the `perelom` mod shipped with the pack (jar `empirecraft-perelom-1.21.1-1.3.0.jar`).

Upstream: https://modrinth.com/mod/perelom by GEM, MIT. This tree was recovered from the
shipped 1.2.0 jar with Vineflower, then patched by Empirecraft. Keep the upstream licence
whenever the tree is redistributed.

Build: `python3 ../build.py perelom` after `python3 ../sdk.py` (writes `../dist/`).

## Empirecraft changes on top of 1.2.0

- Pain overlay: smooth radial vignette instead of a solid red full-screen blit, softer
  edge gradient, weaker consciousness darkening and infection tint (`client/InjuryOverlay`,
  `assets/perelom/textures/overlay/vignette.png`).
- Pain numbers: injury weights cut roughly in half (`PainManager`), collapse threshold
  92, slower shock rise, lower consciousness loss (`BodyDamageConfig`).
- Knockout: a player who just got up cannot be knocked out again until new injuries land;
  while the guard is active consciousness is held at the wake threshold
  (`BodyDamageCapability`, `VitalsManager`).
- No nausea from damage: fractures add movement slowdown, infection no longer adds
  confusion and clears it (`FracturePainManager`, `InfectionManager`).
- Nirvana herbal salve works as a treatment item for scratches, bites, open wounds and
  fractures, neutralises infection and heals three times faster (`TreatmentManager`).
- Medical screen: vitals panel moved above the inventory grid, with a background and
  four non-overlapping rows (`GuiplayerhpOverlayRenderer`, `GuiplayerhpScreen`).
