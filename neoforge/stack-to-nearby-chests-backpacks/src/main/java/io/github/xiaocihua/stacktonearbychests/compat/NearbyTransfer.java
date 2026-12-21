package io.github.xiaocihua.stacktonearbychests.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Patch, server side: moves items between the player and nearby containers directly through item handlers,
 * without opening any container window. Used for Create item vaults (no screen to open) and for the
 * Sophisticated Backpacks button (keeps the backpack window open).
 */
public final class NearbyTransfer {
    private NearbyTransfer() {}

    // ---------------- Create item vaults (looked up by reflection, Create is optional) ----------------
    private static final Class<?> VAULT_BE = find("com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity");
    private static Method vaultController;

    private static Class<?> find(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable t) {
            return null;
        }
    }

    static boolean isVault(BlockEntity be) {
        return VAULT_BE != null && VAULT_BE.isInstance(be);
    }

    /** A multiblock vault is one inventory: identify it by its controller block. */
    private static BlockPos vaultKey(BlockEntity be) {
        try {
            if (vaultController == null) vaultController = VAULT_BE.getMethod("getController");
            Object pos = vaultController.invoke(be);
            if (pos instanceof BlockPos p) return p.immutable();
        } catch (Throwable ignored) {
        }
        return be.getBlockPos().immutable();
    }

    // ---------------- request handling ----------------

    static void handle(ServerPlayer player, TransferPayload p) {
        if (!player.isAlive() || player.isSpectator()) return;
        Set<Integer> slots = new LinkedHashSet<>();
        for (int s : p.slots()) if (s >= 0 && s < 36) slots.add(s);
        Set<String> skip = new HashSet<>(p.skip());
        switch (p.mode()) {
            case TransferPayload.STACK -> stack(player, slots, skip, Set.of(), null);
            case TransferPayload.RESTOCK -> restock(player, slots, skip);
            case TransferPayload.BACKPACK -> {
                IItemHandler backpack = BackpackAccess.openInventory(player);
                if (backpack != null) stack(player, slots, skip, new HashSet<>(p.targets()), backpack);
            }
            default -> {}
        }
    }

    /** One nearby inventory to work on. */
    private record Target(BlockPos pos, BlockState state, IItemHandler handler, boolean vault) {}

    /**
     * Every inventory within the player's block reach: Create vaults always, other block containers only if their
     * id is in {@code blockIds}. Double chests and multiblock vaults are returned once.
     */
    private static List<Target> nearby(ServerPlayer player, Set<String> blockIds, IItemHandler exclude) {
        ServerLevel level = player.serverLevel();
        List<Target> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Set<IItemHandler> seenHandlers = new HashSet<>();
        Vec3 eye = player.getEyePosition();
        double range = player.blockInteractionRange();
        int r = Mth.ceil(range);
        BlockPos center = BlockPos.containing(eye);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            double cx = Mth.clamp(eye.x, pos.getX(), pos.getX() + 1);
            double cy = Mth.clamp(eye.y, pos.getY(), pos.getY() + 1);
            double cz = Mth.clamp(eye.z, pos.getZ(), pos.getZ() + 1);
            if (eye.distanceToSqr(cx, cy, cz) > range * range) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) continue;
            BlockPos here = pos.immutable();
            boolean vault = isVault(be);
            BlockState state = level.getBlockState(here);
            if (!vault && !blockIds.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) continue;
            if (!level.mayInteract(player, here)) continue; // spawn protection etc.
            if (be instanceof RandomizableContainerBlockEntity rc && rc.getLootTable() != null) continue; // unopened loot
            if (BackpackAccess.isOpenBackpack(player, be)) continue;

            BlockPos key = vault ? vaultKey(be) : here;
            if (!seen.add(key)) continue;
            // double chest: both halves share one inventory
            if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                    && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                    && seen.contains(here.relative(ChestBlock.getConnectedDirection(state)))) continue;

            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, here, null);
            if (handler == null || handler == exclude || !seenHandlers.add(handler)) continue;
            out.add(new Target(here, state, handler, vault));
        }
        return out;
    }

    /** Matching items from the allowed player slots (and the open backpack, if given) into containers that already hold them. */
    private static void stack(ServerPlayer player, Set<Integer> playerSlots, Set<String> skip, Set<String> blockIds,
                              IItemHandler backpack) {
        Inventory inv = player.getInventory();
        ServerLevel level = player.serverLevel();
        for (Target t : nearby(player, blockIds, backpack)) {
            IItemHandler target = t.handler();
            Set<Item> present = itemsIn(target);
            if (present.isEmpty()) continue;
            boolean movedAny = false;

            for (int idx : playerSlots) {
                ItemStack stack = inv.getItem(idx);
                if (!movable(stack, present, skip)) continue;
                ItemStack rest = ItemHandlerHelper.insertItemStacked(target, stack.copy(), false);
                if (rest.getCount() != stack.getCount()) {
                    inv.setItem(idx, rest);
                    movedAny = true;
                }
            }

            if (backpack != null) {
                for (int slot = 0; slot < backpack.getSlots(); slot++) {
                    ItemStack inSlot = backpack.getStackInSlot(slot);
                    if (!movable(inSlot, present, skip)) continue;
                    for (int guard = 0; guard < 4096; guard++) {
                        ItemStack sim = backpack.extractItem(slot, inSlot.getMaxStackSize(), true);
                        if (sim.isEmpty()) break;
                        ItemStack rest = ItemHandlerHelper.insertItemStacked(target, sim.copy(), false);
                        int moved = sim.getCount() - rest.getCount();
                        if (moved <= 0) break;
                        backpack.extractItem(slot, moved, false);
                        movedAny = true;
                        if (!rest.isEmpty()) break; // target full
                    }
                }
            }

            if (t.vault()) {
                if (movedAny) vaultSound(level, t.pos());
            } else {
                playOpen(level, t.pos(), t.state());
            }
        }
        sync(player);
    }

    /** Top up stackable items the player already carries from nearby vaults (same rules as upstream restock). */
    private static void restock(ServerPlayer player, Set<Integer> playerSlots, Set<String> skip) {
        Inventory inv = player.getInventory();
        ServerLevel level = player.serverLevel();
        for (Target t : nearby(player, Set.of(), null)) {
            if (!t.vault()) continue;
            IItemHandler vault = t.handler();
            boolean movedAny = false;
            for (int idx : playerSlots) {
                ItemStack stack = inv.getItem(idx);
                if (stack.isEmpty() || !stack.isStackable()) continue;
                if (skip.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) continue;
                int need = Math.min(stack.getMaxStackSize(), inv.getMaxStackSize(stack)) - stack.getCount();
                for (int slot = 0; slot < vault.getSlots() && need > 0; slot++) {
                    ItemStack in = vault.getStackInSlot(slot);
                    if (!ItemStack.isSameItemSameComponents(in, stack)) continue;
                    ItemStack got = vault.extractItem(slot, need, false);
                    if (got.isEmpty()) continue;
                    stack.grow(got.getCount());
                    need -= got.getCount();
                    movedAny = true;
                }
                if (movedAny) inv.setItem(idx, stack);
            }
            if (movedAny) vaultSound(level, t.pos());
        }
        sync(player);
    }

    private static Set<Item> itemsIn(IItemHandler handler) {
        Set<Item> present = new HashSet<>();
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack s = handler.getStackInSlot(i);
            if (!s.isEmpty()) present.add(s.getItem());
        }
        return present;
    }

    private static boolean movable(ItemStack stack, Set<Item> present, Set<String> skip) {
        return !stack.isEmpty()
                && present.contains(stack.getItem())
                && !BackpackAccess.isBackpack(stack)
                && !skip.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    private static void sync(ServerPlayer player) {
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) player.inventoryMenu.broadcastChanges();
    }

    // ---------------- sounds / lid animation ----------------

    /** Close sounds waiting to play (server thread only). */
    private static final List<PendingClose> PENDING = new ArrayList<>();

    private record PendingClose(ServerLevel level, BlockPos pos, Block block, SoundEvent sound, boolean lid, int[] ticks) {}

    private static void vaultSound(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3F, level.random.nextFloat() * 0.2F + 0.9F);
    }

    private static void playOpen(ServerLevel level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        SoundEvent open, close;
        boolean lid = false;
        if (block instanceof BarrelBlock) {
            open = SoundEvents.BARREL_OPEN; close = SoundEvents.BARREL_CLOSE;
        } else if (block instanceof ShulkerBoxBlock) {
            open = SoundEvents.SHULKER_BOX_OPEN; close = SoundEvents.SHULKER_BOX_CLOSE;
        } else {
            open = SoundEvents.CHEST_OPEN; close = SoundEvents.CHEST_CLOSE;
            lid = block instanceof ChestBlock;
        }
        level.playSound(null, pos, open, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        if (lid) animateLid(level, pos, state, 1);
        PENDING.add(new PendingClose(level, pos, block, close, lid, new int[]{10}));
    }

    // purely visual lid movement (does not touch the chest's real opener count)
    private static void animateLid(ServerLevel level, BlockPos pos, BlockState state, int open) {
        level.blockEvent(pos, state.getBlock(), 1, open);
        if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            BlockState os = level.getBlockState(other);
            if (os.getBlock() instanceof ChestBlock) level.blockEvent(other, os.getBlock(), 1, open);
        }
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        PENDING.removeIf(p -> {
            if (--p.ticks()[0] > 0) return false;
            try {
                BlockState state = p.level().getBlockState(p.pos());
                if (state.getBlock() == p.block()) {
                    p.level().playSound(null, p.pos(), p.sound(), SoundSource.BLOCKS, 0.5F,
                            p.level().random.nextFloat() * 0.1F + 0.9F);
                    // only close the lid if nobody actually has the chest open
                    if (p.lid() && !(p.level().getBlockEntity(p.pos()) instanceof ChestBlockEntity
                            && ChestBlockEntity.getOpenCount(p.level(), p.pos()) > 0)) {
                        animateLid(p.level(), p.pos(), state, 0);
                    }
                }
            } catch (Throwable ignored) {
            }
            return true;
        });
    }
}
