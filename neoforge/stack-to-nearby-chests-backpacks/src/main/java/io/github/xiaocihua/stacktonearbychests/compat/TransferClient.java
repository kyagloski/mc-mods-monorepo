package io.github.xiaocihua.stacktonearbychests.compat;

import io.github.xiaocihua.stacktonearbychests.InventoryActions;
import io.github.xiaocihua.stacktonearbychests.ModOptions;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;

/** Patch, client side: asks a server that has this patch to do the vault / backpack transfers. */
public final class TransferClient {
    private static Method isSlotLocked;

    private TransferClient() {}

    /** True if the server (or the integrated server) has this patch. */
    public static boolean serverSupports() {
        ClientPacketListener c = Minecraft.getInstance().getConnection();
        return c != null && c.hasChannel(TransferPayload.TYPE);
    }

    static boolean locked(Slot slot) {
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

    /**
     * Player inventory indices allowed to be quick stacked, using the mod's own rules
     * (hotbar option, favourite items). {@code only} limits it to one item.
     */
    static List<Integer> stackableSlots(LocalPlayer player, AbstractContainerMenu menu, Item only) {
        boolean skipHotbar = ModOptions.get().behavior.doNotQuickStackItemsFromTheHotbar.booleanValue();
        List<Integer> out = new ArrayList<>();
        for (Slot slot : menu.slots) {
            if (!(slot.container instanceof Inventory)) continue;
            int idx = slot.getContainerSlot();
            if (idx < 0 || idx >= 36 || out.contains(idx)) continue;
            if (skipHotbar && Inventory.isHotbarSlot(idx)) continue;
            if (!slot.hasItem() || !slot.mayPickup(player) || locked(slot)) continue;
            if (only != null && !slot.getItem().is(only)) continue;
            out.add(idx);
        }
        return out;
    }

    /** Hooked at the start of the mod's "stack to nearby containers": also stack into nearby item vaults. */
    public static void stackToVaults(Item only) {
        try {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null || !serverSupports()) return;
            List<Integer> slots = stackableSlots(player, player.inventoryMenu, only);
            if (slots.isEmpty()) return;
            PacketDistributor.sendToServer(new TransferPayload(TransferPayload.STACK, slots, List.of(),
                    List.copyOf(ModOptions.get().behavior.itemsThatWillNotBeStacked)));
        } catch (Throwable t) {
            System.err.println("[stacktonearbychests patch] vault stacking failed: " + t);
        }
    }

    /** Hooked at the start of the mod's "restock from nearby containers": also restock from nearby item vaults. */
    public static void restockFromVaults() {
        try {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null || !serverSupports()) return;
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < 36; i++) if (!player.getInventory().getItem(i).isEmpty()) slots.add(i);
            if (slots.isEmpty()) return;
            PacketDistributor.sendToServer(new TransferPayload(TransferPayload.RESTOCK, slots, List.of(),
                    List.copyOf(ModOptions.get().behavior.itemsThatWillNotBeRestocked)));
        } catch (Throwable t) {
            System.err.println("[stacktonearbychests patch] vault restocking failed: " + t);
        }
    }
}
