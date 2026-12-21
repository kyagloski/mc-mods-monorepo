package com.chaos.stocklinkcrafting;

import com.chaos.stocklinkcrafting.mixin.CraftingMenuAccessor;
import com.chaos.stocklinkcrafting.net.StockPayload;
import com.chaos.stocklinkcrafting.net.TransferPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import net.neoforged.neoforge.network.PacketDistributor;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Server side: is a crafting menu's table Stock-Linked, what can it reach, and filling its grid from that. */
public final class LinkedTable {
    private static final ResourceLocation STOCK_LINK = ResourceLocation.fromNamespaceAndPath("create", "stock_link");
    private static final ResourceLocation VAULT = ResourceLocation.fromNamespaceAndPath("create", "item_vault");
    private static final int GRID_FIRST = 1, GRID_SIZE = 9; // CraftingMenu: slot 0 is the result

    /** Per player: hash of the last stock sent, or null if the last menu wasn't linked. */
    private static final Map<ServerPlayer, Integer> LAST_SENT = Collections.synchronizedMap(new WeakHashMap<>());

    private LinkedTable() {
    }

    // ---------------- link detection ----------------

    /** The table block a crafting menu was opened on, if the menu knows it (server side only). */
    static BlockPos tablePos(CraftingMenu menu) {
        return ((CraftingMenuAccessor) menu).stocklinkcrafting$access().evaluate((level, pos) -> pos).orElse(null);
    }

    /** A Create Stock Link is attached to one of the block's faces. */
    static boolean isLinked(ServerLevel level, BlockPos table) {
        for (Direction d : Direction.values()) {
            BlockPos at = table.relative(d);
            BlockState s = level.getBlockState(at);
            if (!BuiltInRegistries.BLOCK.getKey(s.getBlock()).equals(STOCK_LINK)) continue;
            if (attachedTo(s) == d.getOpposite()) return true;
        }
        return false;
    }

    /** Which way from a face-attached block (lever, button, stock link) its supporting block is. */
    private static Direction attachedTo(BlockState s) {
        if (!s.hasProperty(BlockStateProperties.ATTACH_FACE) || !s.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            return null;
        AttachFace face = s.getValue(BlockStateProperties.ATTACH_FACE);
        return switch (face) {
            case FLOOR -> Direction.DOWN;
            case CEILING -> Direction.UP;
            default -> s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
        };
    }

    private static BlockPos linkedTable(ServerPlayer p, CraftingMenu menu) {
        BlockPos pos = tablePos(menu);
        return pos != null && isLinked(p.serverLevel(), pos) ? pos : null;
    }

    // ---------------- sources ----------------

    /** Item inventories carried as items, e.g. Sophisticated Backpacks. */
    private static List<IItemHandler> carried(ServerPlayer p) {
        List<IItemHandler> out = new ArrayList<>();
        for (ItemStack s : p.getInventory().items) {
            if (s.isEmpty()) continue;
            IItemHandler h = s.getCapability(Capabilities.ItemHandler.ITEM);
            if (h != null) out.add(h);
        }
        return out;
    }

    private static Class<?> vaultClass;
    private static Method vaultController;

    /** Create Item Vaults with any block within the radius of the table; a multiblock vault counts once. */
    private static List<IItemHandler> vaults(ServerLevel level, BlockPos table) {
        int r = StockLinkCrafting.RADIUS.get();
        double r2 = (double) r * r;
        List<IItemHandler> out = new ArrayList<>();
        Set<BlockPos> controllers = new HashSet<>();
        Set<IItemHandler> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        int cx0 = (table.getX() - r) >> 4, cx1 = (table.getX() + r) >> 4;
        int cz0 = (table.getZ() - r) >> 4, cz1 = (table.getZ() + r) >> 4;
        for (int cx = cx0; cx <= cx1; cx++)
            for (int cz = cz0; cz <= cz1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    if (pos.distSqr(table) > r2) continue;
                    if (!BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).equals(VAULT)) continue;
                    if (!controllers.add(controller(be))) continue;
                    IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
                    if (h != null && seen.add(h)) out.add(h);
                }
            }
        return out;
    }

    private static BlockPos controller(BlockEntity be) {
        try {
            if (vaultClass != be.getClass()) {
                vaultController = be.getClass().getMethod("getController");
                vaultClass = be.getClass();
            }
            if (vaultController.invoke(be) instanceof BlockPos p) return p.immutable();
        } catch (Throwable ignored) {
            // not the Create class we expected: treat each block on its own
        }
        return be.getBlockPos().immutable();
    }

    // ---------------- stock sync ----------------

    /** Tell the client what this menu's extra sources hold, if it is linked and the stock changed. */
    public static void sendStock(ServerPlayer p, CraftingMenu menu, boolean force) {
        BlockPos table = linkedTable(p, menu);
        if (table == null) {
            if (LAST_SENT.remove(p) != null || force)
                PacketDistributor.sendToPlayer(p, new StockPayload(-1, List.of(), List.of()));
            return;
        }
        List<IItemHandler> sources = new ArrayList<>(carried(p));
        sources.addAll(vaults(p.serverLevel(), table));
        // merge equal stacks (same item and components)
        Map<Integer, List<int[]>> buckets = new HashMap<>();
        List<ItemStack> items = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (IItemHandler h : sources) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (s.isEmpty()) continue;
                List<int[]> bucket = buckets.computeIfAbsent(ItemStack.hashItemAndComponents(s), k -> new ArrayList<>());
                boolean merged = false;
                for (int[] idx : bucket) {
                    if (ItemStack.isSameItemSameComponents(items.get(idx[0]), s)) {
                        counts.set(idx[0], counts.get(idx[0]) + s.getCount());
                        merged = true;
                        break;
                    }
                }
                if (!merged) {
                    bucket.add(new int[]{items.size()});
                    items.add(s.copyWithCount(1));
                    counts.add(s.getCount());
                }
            }
        }
        int hash = 31 * menu.containerId + counts.hashCode();
        for (ItemStack s : items) hash = 31 * hash + ItemStack.hashItemAndComponents(s);
        Integer last = LAST_SENT.put(p, hash);
        if (force || last == null || last != hash)
            PacketDistributor.sendToPlayer(p, new StockPayload(menu.containerId, items, counts));
    }

    // ---------------- transfer ----------------

    public static void transfer(ServerPlayer p, TransferPayload msg) {
        if (!(p.containerMenu instanceof CraftingMenu menu) || menu.containerId != msg.containerId()) return;
        if (!menu.stillValid(p)) return;
        BlockPos table = linkedTable(p, menu);
        if (table == null) return;

        List<List<ItemStack>> want = new ArrayList<>(msg.grid());
        while (want.size() < GRID_SIZE) want.add(List.of());

        // empty the grid back into the player's inventory, like JEI does
        for (int i = 0; i < GRID_SIZE; i++) {
            Slot slot = menu.getSlot(GRID_FIRST + i);
            ItemStack had = slot.getItem();
            if (!had.isEmpty()) {
                slot.set(ItemStack.EMPTY);
                p.getInventory().placeItemBackInInventory(had);
            }
        }

        List<IItemHandler> sources = new ArrayList<>();
        sources.add(new PlayerMainInvWrapper(p.getInventory()));
        sources.addAll(carried(p));
        sources.addAll(vaults(p.serverLevel(), table));

        int sets = 0, maxSets = msg.max() ? 64 : 1;
        ItemStack[] grid = new ItemStack[GRID_SIZE];
        for (int i = 0; i < GRID_SIZE; i++) grid[i] = ItemStack.EMPTY;
        outer:
        while (sets < maxSets) {
            List<Taken> taken = new ArrayList<>();
            for (int i = 0; i < GRID_SIZE; i++) {
                List<ItemStack> alts = want.get(i);
                if (alts.isEmpty()) continue;
                if (!grid[i].isEmpty() && grid[i].getCount() >= grid[i].getMaxStackSize()) {
                    rollback(p, grid, taken);
                    break outer;
                }
                Taken t = takeOne(sources, alts, grid[i]);
                if (t == null) {
                    rollback(p, grid, taken);
                    break outer;
                }
                t.gridSlot = i;
                taken.add(t);
                if (grid[i].isEmpty()) grid[i] = t.stack.copy();
                else grid[i].grow(1);
            }
            if (taken.isEmpty()) break; // empty recipe
            sets++;
        }

        for (int i = 0; i < GRID_SIZE; i++) {
            if (!grid[i].isEmpty()) menu.getSlot(GRID_FIRST + i).set(grid[i]);
        }
        menu.slotsChanged(menu.getSlot(GRID_FIRST).container);
        menu.broadcastChanges();
        if (sets == 0)
            p.displayClientMessage(Component.translatable("stocklinkcrafting.message.missing"), true);
        sendStock(p, menu, true);
    }

    private static final class Taken {
        final IItemHandler from;
        final int slot;
        final ItemStack stack;
        int gridSlot;

        Taken(IItemHandler from, int slot, ItemStack stack) {
            this.from = from;
            this.slot = slot;
            this.stack = stack;
        }
    }

    /** Take one matching item that can stack onto what's already in the grid slot. */
    private static Taken takeOne(List<IItemHandler> sources, List<ItemStack> alts, ItemStack already) {
        for (IItemHandler h : sources) {
            for (int s = 0; s < h.getSlots(); s++) {
                ItemStack in = h.getStackInSlot(s);
                if (in.isEmpty() || !matches(alts, in)) continue;
                if (!already.isEmpty() && !ItemStack.isSameItemSameComponents(already, in)) continue;
                ItemStack got = h.extractItem(s, 1, false);
                if (!got.isEmpty()) return new Taken(h, s, got);
            }
        }
        return null;
    }

    private static boolean matches(List<ItemStack> alts, ItemStack in) {
        for (ItemStack a : alts) {
            if (a.isEmpty() || !a.is(in.getItem())) continue;
            if (a.isComponentsPatchEmpty() || ItemStack.isSameItemSameComponents(a, in)) return true;
        }
        return false;
    }

    /** Undo an incomplete set: items go back where they came from (or to the player if that's full). */
    private static void rollback(ServerPlayer p, ItemStack[] grid, List<Taken> taken) {
        for (Taken t : taken) {
            grid[t.gridSlot].shrink(1);
            if (grid[t.gridSlot].isEmpty()) grid[t.gridSlot] = ItemStack.EMPTY;
            ItemStack rest = t.from.insertItem(t.slot, t.stack, false);
            if (!rest.isEmpty()) rest = ItemHandlerHelper.insertItemStacked(t.from, rest, false);
            if (!rest.isEmpty()) p.getInventory().placeItemBackInInventory(rest);
        }
    }
}
