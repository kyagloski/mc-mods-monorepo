package com.chaos.jeibuttonhider.mixin;

import com.chaos.jeibuttonhider.Hider;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.gui.elements.IconButton;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = IconButton.class, remap = false)
public abstract class IconButtonMixin {
    @Shadow @Final private IIconButtonController controller;

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true, remap = false)
    private void jeibuttonhider$draw(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (Hider.hide(controller)) ci.cancel();
    }

    @Inject(method = "drawTooltips", at = @At("HEAD"), cancellable = true, remap = false)
    private void jeibuttonhider$tooltips(GuiGraphics g, int mx, int my, CallbackInfo ci) {
        if (Hider.hide(controller)) ci.cancel();
    }

    @Inject(method = "isMouseOver", at = @At("HEAD"), cancellable = true, remap = false)
    private void jeibuttonhider$mouseOver(double x, double y, CallbackInfoReturnable<Boolean> cir) {
        if (Hider.hide(controller)) cir.setReturnValue(false);
    }
}
