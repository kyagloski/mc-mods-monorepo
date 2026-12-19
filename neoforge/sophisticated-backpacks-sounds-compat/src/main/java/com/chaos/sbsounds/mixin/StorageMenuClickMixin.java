package com.chaos.sbsounds.mixin;

import com.chaos.sbsounds.SbSoundsCompat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = StorageContainerMenuBase.class, remap = false)
public abstract class StorageMenuClickMixin {
    @Inject(method = "doClick(IILnet/minecraft/world/inventory/ClickType;Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"))
    private void sbsounds$clickSound(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        SbSoundsCompat.onClick((AbstractContainerMenu) (Object) this, slotId, button, type, player);
    }
}
