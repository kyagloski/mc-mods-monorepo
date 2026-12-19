package com.chaos.jeibuttonhider.mixin;

import com.chaos.jeibuttonhider.Hider;
import java.util.Optional;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.common.input.IInternalKeyMappings;
import mezz.jei.common.input.UserInput;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks mouse clicks on hidden buttons; keyboard shortcuts (toggle overlay etc.) still work. */
@Mixin(targets = "mezz.jei.gui.elements.IconButton$ButtonInputHandler", remap = false)
public abstract class ButtonInputHandlerMixin {
    @Shadow @Final private IIconButtonController controller;

    @Inject(method = "beginInput", at = @At("HEAD"), cancellable = true, remap = false)
    private void jeibuttonhider$click(Screen screen, UserInput input, IInternalKeyMappings keys,
                                      CallbackInfoReturnable<Optional<?>> cir) {
        if (input.isMouseInput() && Hider.hide(controller)) cir.setReturnValue(Optional.empty());
    }
}
