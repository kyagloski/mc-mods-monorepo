# Photon: particles in front of held items fix (shader patch)

**Iris shader patch · for Photon v1.4 · Minecraft 1.21.1**

This is a **patch**, not a shader pack: it contains no copy of the shader, you apply it to your own copy.

> **Credits:** [Photon Shaders](https://github.com/sixthsurge/photon) by SixthSurge. Its license is included unmodified in [`licenses/`](licenses/).

## What it fixes

Particles (vanilla and modded) drawn over your held items and hand.

On Minecraft 1.21.1 Photon draws particles through its translucent pipeline into a separate layer, which `program/c1_blend_layers.fsh` later blends over the scene. Where the hand is on screen, that blend always laid the whole translucent layer on top. The hand is drawn after the particles, so it never hid particles that were really behind it: they stayed in the layer and were painted over it.

The fix: where the hand is on screen and nothing translucent is actually in front of it (`!is_translucent`, the front and back depth are the same), the translucent layer is skipped. Held glass and other translucent held items still draw.

## How to apply

1. Unzip `photon_v1.4.zip` into a folder in `shaderpacks/`, e.g. `photon_v1.4_handfix`.
2. From inside that folder:
   ```sh
   git apply /path/to/photon-hand-particles-fix.patch
   # or
   patch -p1 < /path/to/photon-hand-particles-fix.patch
   ```
3. Select the folder in Iris. To keep your settings, copy `photon_v1.4.zip.txt` to `photon_v1.4_handfix.txt`.
