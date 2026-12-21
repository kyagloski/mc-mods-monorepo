# Stock Link Crafting

**NeoForge 1.21.1 · server and client · for [Create](https://modrinth.com/mod/create) 6 and [JEI](https://modrinth.com/mod/jei)**

Connect a crafting table to a Create logistics network the same way Create connects a Stock Ticker, and JEI's **+** button fills the crafting grid from:

1. your inventory,
2. the inventories behind **Packagers** on that network (the stock a Stock Keeper would see), within 10 blocks of the table (configurable).

## Linking

1. Put a Packager on an inventory (an Item Vault, say), with a Stock Link on the Packager.
2. Holding a Stock Link, right-click that Stock Link, or a Stock Ticker or anything else on the same network. The item is now tuned (it glows, and the network's links are highlighted while you hold it).
3. Sneak-right-click to place the tuned Stock Link on any side of a crafting table.

This is Create's own tuning: the mod only reads the network the placed link belongs to. An untuned Stock Link starts its own empty network, so the table isn't linked.

A Stock Link icon in the top-right corner of the crafting screen shows the state. Hover it to see how many Packager inventories and items it reaches, or a red **Not Stock Linked** if the link's network has no Packager in range. Protected networks are only used by players allowed to use them.

Shift-click **+** to fill as many crafts as the stock allows (up to a stack). JEI marks missing ingredients as usual, counting the network too (the server sends its contents every second while the table is open). Tables that aren't linked behave exactly as before. A Ponder scene explains it on the Crafting Table and the Stock Link.

## Config

`config/stocklinkcrafting-common.toml` (the server's copy applies):

| Option | Default | |
|---|---|---|
| `packagerRange` | 10 | How far from the table a Packager on the network may be, in blocks. 0 = anywhere on the network, like a Stock Keeper |

## Notes

- Needed on both server and client: the server moves the items. On a server without it, tables just behave normally.
- It replaces JEI's crafting-table transfer handler, falling back to JEI's own one for tables that aren't linked.
