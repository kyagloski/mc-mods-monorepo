# Stack to Nearby Chests: Sophisticated Backpacks patch

**NeoForge 1.21.1 · patched build of [Stack to Nearby Chests](https://github.com/xiaocihua/stack-to-nearby-chests) 0.5.10 by xiaocihua (LGPL-3.0)**

This is **not** an original mod. It is the upstream Stack to Nearby Chests 0.5.10 NeoForge jar with two classes added or replaced to support Sophisticated Backpacks. All credit for the mod itself goes to its authors. This patched build is distributed under the upstream license (LGPL-3.0, see [`LICENSE`](LICENSE)).

## What the patch changes

| File | Change |
|---|---|
| `compat/SophisticatedStorageCompat.java` | *Replaced.* Placed Sophisticated **Backpacks** now count as nearby containers (in addition to Sophisticated Storage blocks). Classes are looked up by reflection, so neither mod is required. |
| `compat/BackpackScreenButtons.java` | *New.* Adds the "stack to nearby containers" button to **Sophisticated Backpacks screens**. In singleplayer, matching items from the player inventory **and the open backpack** are moved straight into nearby containers that already hold that item, without opening other windows, so the backpack stays open. Chest lids animate and play their sounds. In multiplayer it closes the backpack and falls back to the normal quick stack. Respects the mod's hotbar / favourite-item rules. |

Everything else in the jar is byte-for-byte upstream.

## Build

The upstream jar is downloaded from Modrinth during the build, the two classes are compiled against it, and the result is merged into a new jar:

```sh
./gradlew :neoforge:stack-to-nearby-chests-backpacks:build
```

Output: `stack-to-nearby-chests-neoforge-mc1.21.1-0.5.10-backpacks-v5.jar`. Use it **instead of** the original Stack to Nearby Chests jar.

## License

LGPL-3.0 (upstream). Modifications are released under the same license.
