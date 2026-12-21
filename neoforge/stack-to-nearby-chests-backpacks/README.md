# Stack to Nearby Chests: Sophisticated Backpacks + Create item vault patch

**NeoForge 1.21.1 · patched build of [Stack to Nearby Chests](https://github.com/xiaocihua/stack-to-nearby-chests) 0.5.10 by xiaocihua (LGPL-3.0)**

This is **not** an original mod. It is the upstream Stack to Nearby Chests 0.5.10 NeoForge jar with a few classes added or replaced to support Sophisticated Backpacks and Create item vaults. All credit for the mod itself goes to its authors. This patched build is distributed under the upstream license (LGPL-3.0, see [`LICENSE`](LICENSE)).

## Install

Use this jar **instead of** the original Stack to Nearby Chests jar, on the **client and on the server**. Upstream is client-only. Item vaults have no screen to open, so the patch moves items for them on the server. The extra network message is optional:
- If only the client has the patch, everything upstream still works, and vaults and the direct backpack transfer are simply unavailable (the backpack button falls back to a normal quick stack).
- If only the server has it, unpatched clients connect normally.

## What the patch adds

### Create item vaults
- **Quick stack to nearby containers** (button or key) also puts matching items into every Create item vault within reach, using the same rules as chests: only items the vault already holds, the "don't quick stack from the hotbar" option, favourite items and the "items that will not be stacked" list. A multiblock vault counts as one container and is in reach if any of its blocks is. Vaults are always included and don't need adding to the stacking-targets list.
- **Restock from nearby containers** also tops up stackable items you're carrying from nearby vaults, respecting "items that will not be restocked".
- A quiet pickup sound plays at each vault that received or gave items.

### Sophisticated Backpacks
- Placed Sophisticated **Backpacks** count as nearby containers (in addition to Sophisticated Storage blocks).
- A "stack to nearby containers" button on **backpack screens**. Matching items from your inventory **and the open backpack** go straight into nearby containers (your stacking targets plus item vaults) that already hold that item, so the backpack stays open. Chest lids animate and play their sounds. This now also works on servers that have the patch, not only in singleplayer.

### Files
| File | Change |
|---|---|
| `compat/SophisticatedStorageCompat.java` | *Replaced.* Placed backpacks count as containers (reflection, neither mod required). |
| `compat/BackpackScreenButtons.java` | *New.* The backpack screen button. |
| `compat/PatchCommon.java` | *New.* Second `@Mod` entry point that also runs on servers. Registers the optional `stacktonearbychests:nearby_transfer` message. |
| `compat/TransferPayload.java`, `compat/NearbyTransfer.java` | *New.* The message and the server-side transfer (vault stack / restock, backpack button). The server only touches containers within your block reach that you may interact with. |
| `compat/TransferClient.java`, `compat/mixin/InventoryActionsMixin.java` | *New.* Sends the vault request at the start of the mod's own quick stack / restock. |
| `compat/BackpackAccess.java` | *New.* Sophisticated Backpacks lookups, isolated so nothing breaks without it. |
| `META-INF/neoforge.mods.toml`, `stacktonearbychests_patch.mixins.json` | Upstream metadata plus the extra mixin config. |

Everything else in the jar is byte-for-byte upstream. Create is looked up by reflection and is not required.

## Build

The upstream jar is downloaded from Modrinth during the build, the classes in `src/` are compiled against it, and the result is merged into a new jar:

```sh
./gradlew :neoforge:stack-to-nearby-chests-backpacks:build
```

Output: `stack-to-nearby-chests-neoforge-mc1.21.1-0.5.10-backpacks-v6.jar`.

## License

LGPL-3.0 (upstream). Modifications are released under the same license.
