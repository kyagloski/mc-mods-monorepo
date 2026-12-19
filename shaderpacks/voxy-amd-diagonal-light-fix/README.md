# Voxy AMD + Diagonal Light Fix (shader patch)

**Iris shader patch · for Complementary Reimagined r5.10 + Euphoria Patches 1.11.2 · Minecraft 1.21.1**

This is a **patch**, not a shader pack. It contains no copy of the shader; you apply it to your own copy, generated the official way.

> **Credits:** [Complementary Shaders](https://www.complementary.dev/) by Complementary Development, and [Euphoria Patches](https://www.euphoriapatches.com/) by SpacEagle17. Their licenses are included unmodified in [`licenses/`](licenses/). This patch is distributed as a patching mechanism, as their licenses require for modified versions.

## What it fixes

### 1. Voxy LOD terrain on AMD GPUs (black or flickering LODs)
On AMD (radeonsi / Mesa) the Voxy LOD programs could write NaN/Inf, which shows as black patches and spreads through TAA.

- `lib/lighting/mainLighting.glsl`: two derivative-based effects (directional lightmap normals and the AO-gradient fake penumbra) are skipped for Voxy LODs (`!defined VOXY_PATCH`). They use derivatives inside per-pixel branches, which are undefined on AMD, and LODs don't have the per-vertex data they need anyway.
- `program/voxy_opaque.glsl`, `program/voxy_translucent.glsl`: a safety net replaces any NaN/Inf output with plainly lit albedo instead of black.

### 2. Colored blocklight cut off diagonally across blocks
With the screen-space multi-colored blocklight, colored light (and the held-torch light that borrows its color) could cover exactly half a block face along the diagonal, most visibly when holding a torch near something emissive.

- `lib/lighting/coloredBlocklight.glsl`: the color was gated with a hard on/off test, `max(sign(lmCoord), 0.0)`. A block face is two triangles, and one can interpolate to exactly 0 block light while the other doesn't, so the tint ended at the diagonal. It's now a smooth fade, `smoothstep(0.0, 0.07, lmCoord)`. Everything at light level 1 or more looks exactly as before. No performance cost.

## How to apply

1. Install **[EuphoriaPatcher](https://modrinth.com/mod/euphoria-patches) 1.11.2** and **Complementary Reimagined r5.10**, and launch the game once so it generates the folder
   `shaderpacks/ComplementaryReimagined_r5.10 + EuphoriaPatches_1.11.2`.
2. Copy that folder and give the copy a new name, e.g. `Voxy AMD + Diagonal Light Fix`.
3. From inside the copied folder, apply the patch:
   ```sh
   git apply /path/to/voxy-amd-diagonal-light-fix.patch
   # or
   patch -p1 < /path/to/voxy-amd-diagonal-light-fix.patch
   ```
4. Select the copy in *Video Settings → Shader Packs*.

The patch only touches the four files listed above. It applies with no offset against the official generated pack (r5.10 + 1.11.2); other versions will probably need updating.

## License

The patch content is subject to the [Complementary License](licenses/ComplementaryLicense.txt) and the [Euphoria Patches License](licenses/EuphoriaPatchesLicense.txt).
