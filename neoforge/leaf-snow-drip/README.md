# Leaf Snow Drip

**NeoForge 1.21.1 · client-only**

Leaves with snow on top get a snowy edge that runs down their sides, like a snowy grass block, and grass, ferns and bushes get snow caps. Works with any leaf block and with resource packs that change foliage models or textures (e.g. Rainbow's Foliage, Os' Colorful Grasses): the overlays are generated at load time from whatever textures are active.

## Features

- **Snowy leaves:** a snow band on every open side of a leaf block with snow above it, plus snow on the top faces of the leaf model itself (works with custom multi-plane leaf models).
- **Snowy plants:** grass, ferns and bushes (anything extending `BushBlock`, plus modded blocks named `*grass*`, `*fern*` or `*bush*` that you can walk through) get a snow cap when under open sky and either next to snow on the ground, or in a spot where snow falls (biome temperature, adjusted for height like vanilla).
- **Snow! Real Magic:** plants buried in its snow layers are capped too, and its snow blocks count as snow on the ground.
- **Voxy:** snowy leaves keep their snow in Voxy LODs (existing LOD data updates only once Voxy re-ingests those chunks).

## Textures

The two snow textures (`assets/leafsnowdrip/textures/block/side_band.png` and `side_dust.png`) are taken from the [Immersive Snowy Leaves](https://www.curseforge.com/minecraft/texture-packs/immersive-snowy-leaves) resource pack by Typpy San (`leaves_snow_side.png` and `leaves_snowy.png`). They are **not included** in this repository; copy them from your own download of the pack into that folder before building.
