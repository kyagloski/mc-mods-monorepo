package io.github.xiaocihua.stacktonearbychests.compat;

import io.github.xiaocihua.stacktonearbychests.InventoryActions;
import io.github.xiaocihua.stacktonearbychests.ModOptions;
import io.github.xiaocihua.stacktonearbychests.StackToNearbyChestsClient;
import io.github.xiaocihua.stacktonearbychests.gui.PosUpdatableButtonWidget;
import io.github.xiaocihua.stacktonearbychests.mixin.HandledScreenAccessor;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.extensions.ILevelExtension;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

/**
 * Patch: "Stack to nearby containers" button on Sophisticated Backpacks screens.
 * In singleplayer the whole action runs on the integrated server: matching items from the
 * player inventory and from the open backpack go straight into nearby containers that already
 * hold that item. No other container windows are opened, so the backpack window stays open
 * and keeps working (sorting etc.).
 */
@EventBusSubscriber(modid = "stacktonearbychests", value = Dist.CLIENT)
public final class BackpackScreenButtons {
    private static boolean broken;
    private static Method buttonBuilder;
    private static Method tooltipWithHint;
    private static Method isSlotLocked;
    private static PosUpdatableButtonWidget ourButton;
    /** Close sounds waiting to play (server thread only). */
    private static final List<PendingClose> PENDING = new ArrayList<>();

    private record PendingClose(ServerLevel level, BlockPos pos, Block block, SoundEvent sound, boolean lid, int[] ticks) {}

    private BackpackScreenButtons() {}

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (broken || !(event.getScreen() instanceof BackpackScreen screen)) return;
        try {
            ModOptions.Appearance appearance = ModOptions.get().appearance;
            if (!appearance.showStackToNearbyContainersButton.booleanValue()) return;
            if (buttonBuilder == null) {
                buttonBuilder = StackToNearbyChestsClient.class.getDeclaredMethod("buttonBuilder",
                        AbstractContainerScreen.class, String.class, Component.class);
                buttonBuilder.setAccessible(true);
                tooltipWithHint = StackToNearbyChestsClient.class.getDeclaredMethod("getTooltipWithHint", String.class);
                tooltipWithHint.setAccessible(true);
            }
            Component tooltip = appearance.showButtonTooltip.booleanValue()
                    ? (Component) tooltipWithHint.invoke(null, "stack-to-nearby-chests.tooltip.stackToNearbyContainersButton")
                    : null;
            PosUpdatableButtonWidget.Builder builder = (PosUpdatableButtonWidget.Builder)
                    buttonBuilder.invoke(null, screen, "quick_stack_to_nearby_containers_button", tooltip);
            PosUpdatableButtonWidget button = builder
                    .setPosUpdater(BackpackScreenButtons::position)
                    .setPressAction(b -> onPress(screen))
                    .build();
            ourButton = button;
            StackToNearbyChestsClient.currentStackToNearbyContainersButton = Optional.of(button);
            event.addListener(button);
        } catch (Throwable t) {
            broken = true;
            System.err.println("[stacktonearbychests backpack patch] could not add button: " + t);
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (ourButton != null && StackToNearbyChestsClient.currentStackToNearbyContainersButton
                .map(b -> b == ourButton).orElse(false)) {
            StackToNearbyChestsClient.currentStackToNearbyContainersButton = Optional.empty();
        }
        if (event.getScreen() instanceof BackpackScreen) ourButton = null;
    }

    // Offsets are relative to the vanilla 176x166 inventory; anchor them to the player-inventory
    // part at the bottom (centred) of the larger backpack window.
    private static PosUpdatableButtonWidget.Position position(HandledScreenAccessor s) {
        ModOptions.Appearance a = ModOptions.get().appearance;
        return new PosUpdatableButtonWidget.Position(
                s.getX() + (s.getBackgroundWidth() - 176) / 2 + a.stackToNearbyContainersButtonPosX.intValue(),
                s.getY() + s.getBackgroundHeight() - 166 + a.stackToNearbyContainersButtonPosY.intValue());
    }

    private static boolean locked(Slot slot) {
        try {
            if (isSlotLocked == null) {
                isSlotLocked = InventoryActions.class.getDeclaredMethod("isSlotLocked", Slot.class);
                isSlotLocked.setAccessible(true);
            }
            return (Boolean) isSlotLocked.invoke(null, slot);
        } catch (Throwable t) {
            return true; // be safe: treat as favourite, don't move it
        }
    }

    private static void onPress(BackpackScreen screen) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isShiftKeyDown()) return;
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            // Multiplayer: can't touch the backpack directly; close it first so the window doesn't
            // end up detached, then do the normal inventory quick stack.
            player.closeContainer();
            InventoryActions.stackToNearbyContainers();
            return;
        }

        // Player inventory slots allowed to move, using the mod's own rules (hotbar option, favourites).
        boolean skipHotbar = ModOptions.get().behavior.doNotQuickStackItemsFromTheHotbar.booleanValue();
        List<Integer> playerSlots = new ArrayList<>();
        for (Slot slot : screen.getMenu().slots) {
            if (!(slot.container instanceof Inventory)) continue;
            int idx = slot.getContainerSlot();
            if (idx < 0 || idx >= 36) continue;
            if (skipHotbar && Inventory.isHotbarSlot(idx)) continue;
            if (!slot.hasItem() || !slot.mayPickup(player) || locked(slot)) continue;
            playerSlots.add(idx);
        }

        UUID id = player.getUUID();
        server.execute(() -> {
            try {
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp != null) stackToNearby(sp, playerSlots);
            } catch (Throwable t) {
                System.err.println("[stacktonearbychests backpack patch] transfer failed: " + t);
            }
        });
    }

    private static void stackToNearby(ServerPlayer player, List<Integer> playerSlots) {
        if (!(player.containerMenu instanceof BackpackContainer menu)) return;
        IStorageWrapper wrapper = menu.getStorageWrapper();
        InventoryHandler backpack = wrapper.getInventoryHandler();
        Inventory inv = player.getInventory();
        ServerLevel level = player.serverLevel();
        ModOptions.Behavior behavior = ModOptions.get().behavior;
        Set<String> targets = behavior.stackingTargets;
        Set<String> skipItems = behavior.itemsThatWillNotBeStacked;

        Set<BlockPos> visited = new HashSet<>();
        Vec3 eye = player.getEyePosition();
        double range = player.blockInteractionRange();
        int r = Mth.ceil(range);
        BlockPos center = BlockPos.containing(eye);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            double cx = Mth.clamp(eye.x, pos.getX(), pos.getX() + 1);
            double cy = Mth.clamp(eye.y, pos.getY(), pos.getY() + 1);
            double cz = Mth.clamp(eye.z, pos.getZ(), pos.getZ() + 1);
            if (eye.distanceToSqr(cx, cy, cz) > range * range) continue;
            if (!targets.contains(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString())) continue;

            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) continue;
            if (be instanceof RandomizableContainerBlockEntity rc && rc.getLootTable() != null) continue; // unopened loot
            if (be instanceof BackpackBlockEntity bbe && bbe.getBackpackWrapper() == wrapper) continue; // the open backpack

            IItemHandler target = ((ILevelExtension) level).getCapability(Capabilities.ItemHandler.BLOCK, pos.immutable(), null);
            if (target == null || target == backpack) continue;

            // double chest: both halves share one inventory; handle/sound it once
            BlockState state = level.getBlockState(pos);
            BlockPos here = pos.immutable();
            if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                    && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                    && visited.contains(here.relative(ChestBlock.getConnectedDirection(state)))) continue;
            visited.add(here);
            playOpen(level, here, state);

            Set<Item> present = new HashSet<>();
            for (int i = 0; i < target.getSlots(); i++) {
                ItemStack s = target.getStackInSlot(i);
                if (!s.isEmpty()) present.add(s.getItem());
            }
            if (present.isEmpty()) continue;

            // 1) player inventory (same rules as the mod's normal quick stack)
            for (int idx : playerSlots) {
                ItemStack stack = inv.getItem(idx);
                if (!movable(stack, present, skipItems)) continue;
                ItemStack rest = ItemHandlerHelper.insertItemStacked(target, stack.copy(), false);
                if (rest.getCount() != stack.getCount()) inv.setItem(idx, rest);
            }

            // 2) the open backpack
            for (int slot = 0; slot < backpack.getSlots(); slot++) {
                ItemStack inSlot = backpack.getStackInSlot(slot);
                if (!movable(inSlot, present, skipItems)) continue;
                for (int guard = 0; guard < 4096; guard++) {
                    ItemStack sim = backpack.extractItem(slot, inSlot.getMaxStackSize(), true);
                    if (sim.isEmpty()) break;
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(target, sim.copy(), false);
                    int moved = sim.getCount() - rest.getCount();
                    if (moved <= 0) break;
                    backpack.extractItem(slot, moved, false);
                    if (!rest.isEmpty()) break; // target full
                }
            }
        }
        inv.setChanged();
        player.containerMenu.broadcastChanges();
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

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        PENDING.removeIf(p -> {
            if (--p.ticks()[0] > 0) return false;
            try {
                BlockState state = p.level().getBlockState(p.pos());
                if (state.getBlock() == p.block()) {
                    p.level().playSound(null, p.pos(), p.sound(), SoundSource.BLOCKS, 0.5F,
                            p.level().random.nextFloat() * 0.1F + 0.9F);
                    // only close the lid if nobody actually has the chest open
                    if (p.lid() && !(p.level().getBlockEntity(p.pos()) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c
                            && net.minecraft.world.level.block.entity.ChestBlockEntity.getOpenCount(p.level(), p.pos()) > 0)) {
                        animateLid(p.level(), p.pos(), state, 0);
                    }
                }
            } catch (Throwable ignored) {
            }
            return true;
        });
    }

    private static boolean movable(ItemStack stack, Set<Item> present, Set<String> skipItems) {
        return !stack.isEmpty()
                && present.contains(stack.getItem())
                && !(stack.getItem() instanceof BackpackItem)
                && !skipItems.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
}
