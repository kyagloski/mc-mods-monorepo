# Rainbow's Foliage: vanilla shading fix (resource pack patch)

**For Rainbow's Foliage (vanilla edition) v2.2 · Minecraft 1.21.1 · without shaders**

A script that patches your own copy of the pack; no part of the pack is included here.

## What it fixes

Without shaders, Rainbow's Foliage leaves look flat: the tops and undersides of trees are equally bright. Each leaf block is built from 96 tilted planes, and the pack's template models (`template_leaves/*`, `template_leaves_no_tint/*`) set `"shade": false` on all of them, so Minecraft's directional shading (darker sides and undersides) is skipped. The script sets `"shade": true` in those 256 templates. With Sodium, each tilted plane is shaded by its real angle, so brightness changes smoothly across the canopy. Shader packs do their own lighting and aren't affected.

## How to use

```sh
python3 patch_rainbows_foliage.py rainbows-foliage-vanilla-edition-v2.2.zip
```

This writes `rainbows-foliage-vanilla-edition-v2.2-shaded.zip`. Put it in `resourcepacks/`, enable it in place of the original, and keep the original's position in the pack order.
