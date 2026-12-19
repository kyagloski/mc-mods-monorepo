package com.chaos.jeibuttonhider.mixin;

import com.chaos.jeibuttonhider.Hider;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import mezz.jei.common.util.ImmutableRect2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** When the buttons are always hidden, give the config button's slot back to the search bar. */
@Mixin(targets = "mezz.jei.gui.overlay.IngredientListOverlayLayout$Layout", remap = false)
public abstract class OverlayLayoutMixin {
    private static final int CONFIG_BUTTON_WIDTH = 20;
    private static Constructor<?> jeibuttonhider$ctor;
    private static Method jeibuttonhider$searchArea;
    private static boolean jeibuttonhider$broken;

    @Inject(method = "getSearchAndConfigAreas", at = @At("RETURN"), cancellable = true, remap = false)
    private void jeibuttonhider$widenSearch(boolean hasRoom, ImmutableRect2i gridArea, CallbackInfoReturnable<Object> cir) {
        if (jeibuttonhider$broken || !Hider.alwaysHidden()) return;
        Object areas = cir.getReturnValue();
        if (areas == null) return;
        try {
            if (jeibuttonhider$ctor == null) {
                Class<?> c = areas.getClass();
                jeibuttonhider$ctor = c.getDeclaredConstructor(ImmutableRect2i.class, ImmutableRect2i.class);
                jeibuttonhider$ctor.setAccessible(true);
                jeibuttonhider$searchArea = c.getMethod("searchArea");
                jeibuttonhider$searchArea.setAccessible(true);
            }
            ImmutableRect2i search = (ImmutableRect2i) jeibuttonhider$searchArea.invoke(areas);
            if (search.isEmpty()) return;
            ImmutableRect2i wide = new ImmutableRect2i(search.getX(), search.getY(),
                    search.getWidth() + CONFIG_BUTTON_WIDTH, search.getHeight());
            cir.setReturnValue(jeibuttonhider$ctor.newInstance(wide, ImmutableRect2i.EMPTY));
        } catch (ReflectiveOperationException | RuntimeException e) {
            jeibuttonhider$broken = true;
        }
    }
}
