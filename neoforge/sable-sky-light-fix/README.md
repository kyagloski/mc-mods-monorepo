# Sable Sky Light Fix

**NeoForge 1.21.1 · client-only · for [Sable](https://modrinth.com/mod/sable) 2.0.x**

Stops Sable physics objects turning black at night.

Sable dims a whole physics object by the world's sky light at its position, sampled at the object's centre height (the centre and four corners). When those points sit inside the ground, a wall or under an overhang, the object gets almost no sky light even out in the open. In daylight that is hard to notice; at night it is close to black.

This mod also samples the sky light just above the object's top (centre and four corners) and keeps the brightest value. An object with open sky above it is lit normally; one really under a roof or in a cave still comes out dark. It can only make objects brighter than Sable would, never darker. No settings. If Sable is missing or changes in a way the mod doesn't recognise, it does nothing.
