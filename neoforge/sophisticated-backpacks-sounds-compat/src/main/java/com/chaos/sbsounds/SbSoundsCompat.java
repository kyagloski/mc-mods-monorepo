package com.chaos.sbsounds;

import dev.imb11.sounds.config.SoundsConfig;
import dev.imb11.sounds.config.UISoundsConfig;
import dev.imb11.sounds.dynamic.DynamicSoundHelper;
import dev.imb11.sounds.sound.InventoryDynamicConfiguredSound;
import dev.imb11.sounds.sound.context.ItemStackSoundContext;
import dev.imb11.sounds.util.MixinStatics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

import java.util.Set;

/** Re-creates the Sounds mod's inventory click / drag sounds for Sophisticated Core screens, which bypass Sounds' hooks. */
@Mod(value = SbSoundsCompat.ID, dist = Dist.CLIENT)
public final class SbSoundsCompat {
    public static final String ID = "sbsoundscompat";
    private static boolean broken;

    private static void play(InventoryDynamicConfiguredSound sound, ItemStack stack) {
        sound.playDynamicSound(stack, ItemStackSoundContext.of(DynamicSoundHelper.BlockSoundType.PLACE));
    }

    /** Same logic as Sounds' ItemTransferSoundEffects (AbstractContainerMenu.doClick HEAD). */
    public static void onClick(AbstractContainerMenu menu, int slotId, int button, ClickType type, Player player) {
        if (broken || !(player instanceof LocalPlayer) || slotId < 0 || slotId >= menu.slots.size()) return;
        try {
            UISoundsConfig cfg = SoundsConfig.get(UISoundsConfig.class);
            ItemStack inSlot = menu.getSlot(slotId).getItem();
            switch (type) {
                case PICKUP, QUICK_MOVE -> play(cfg.itemClickSoundEffect, inSlot.isEmpty() ? menu.getCarried() : inSlot);
                case PICKUP_ALL -> play(cfg.itemClickSoundEffect, menu.getCarried());
                case SWAP -> play(cfg.itemClickSoundEffect, inSlot.isEmpty() ? player.getInventory().getItem(button) : inSlot);
                case CLONE -> play(cfg.itemCopySoundEffect, inSlot);
                default -> {}
            }
            MixinStatics.previousAction = type;
        } catch (Throwable t) {
            fail(t);
        }
    }

    /** Same logic as Sounds' ItemDragSoundEffect (AbstractContainerScreen.mouseDragged, before quickCraftSlots.add). */
    public static void onDrag(Set<?> quickCraftSlots, Object slot, AbstractContainerMenu menu) {
        if (broken) return;
        try {
            if (!quickCraftSlots.contains(slot) && quickCraftSlots.size() > 0) {
                play(SoundsConfig.get(UISoundsConfig.class).itemDragSoundEffect, menu.getCarried());
            }
        } catch (Throwable t) {
            fail(t);
        }
    }

    private static void fail(Throwable t) {
        broken = true;
        org.slf4j.LoggerFactory.getLogger(ID).error("Sophisticated Backpacks Sounds compat disabled after error", t);
    }
}
