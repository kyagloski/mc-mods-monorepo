# Stock Link Crafting

**NeoForge 1.21.1 · server and client · for [Create](https://modrinth.com/mod/create) 6 and [JEI](https://modrinth.com/mod/jei)**

Attach a Create **Stock Link** to any side of a crafting table, and JEI's **+** button fills the crafting grid from:

1. your inventory,
2. item inventories you carry (Sophisticated Backpacks, or any item exposing an item handler),
3. Create **Item Vaults** within 10 blocks of the table (configurable).

Shift-click **+** to fill as many crafts as the stock allows (up to a stack). JEI marks missing ingredients as usual, counting backpacks and nearby vaults too (the server sends their contents to the client every second while the table is open). Tables without a Stock Link behave exactly as before. A Ponder scene explains it on the Crafting Table and the Stock Link.

## Config

`config/stocklinkcrafting-common.toml` (the server's copy applies):

| Option | Default | |
|---|---|---|
| `vaultRadius` | 10 (1 – 64) | How far from the table Item Vaults are used, in blocks |

## Notes

- Needed on both server and client: the server moves the items. On a server without it, tables just behave normally.
- It replaces JEI's crafting-table transfer handler, falling back to JEI's own one for tables without a Stock Link.
