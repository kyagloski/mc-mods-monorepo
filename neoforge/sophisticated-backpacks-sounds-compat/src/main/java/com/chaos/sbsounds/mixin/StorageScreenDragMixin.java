package com.chaos.sbsounds.mixin;

import com.chaos.sbsounds.SbSoundsCompat;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = StorageScreenBase.class, remap = false)
public abstract class StorageScreenDragMixin extends AbstractContainerScreen<AbstractContainerMenu> {
    private StorageScreenDragMixin(AbstractContainerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @ModifyArg(method = "mouseDragged(DDIDD)Z",
            at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z"))
    private Object sbsounds$dragSound(Object slot) {
        SbSoundsCompat.onDrag(this.quickCraftSlots, slot, this.menu);
        return slot;
    }
}
