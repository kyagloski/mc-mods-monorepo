package io.github.xiaocihua.stacktonearbychests.compat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;

/** Patch: all Sophisticated Backpacks class references live here, so nothing loads them when the mod is absent. */
final class BackpackAccess {
    static final boolean LOADED = ModList.get().isLoaded("sophisticatedbackpacks");

    private BackpackAccess() {}

    /** Inventory of the backpack the player has open, or null. */
    static IItemHandler openInventory(ServerPlayer player) {
        if (!LOADED) return null;
        return player.containerMenu instanceof BackpackContainer menu ? menu.getStorageWrapper().getInventoryHandler() : null;
    }

    /** True if this block entity is the placed backpack the player currently has open. */
    static boolean isOpenBackpack(ServerPlayer player, BlockEntity be) {
        return LOADED && be instanceof BackpackBlockEntity bbe && player.containerMenu instanceof BackpackContainer menu
                && bbe.getBackpackWrapper() == menu.getStorageWrapper();
    }

    static boolean isBackpack(ItemStack stack) {
        return LOADED && stack.getItem() instanceof BackpackItem;
    }
}
