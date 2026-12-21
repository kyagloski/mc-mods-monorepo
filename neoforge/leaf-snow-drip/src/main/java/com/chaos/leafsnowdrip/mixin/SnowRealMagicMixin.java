package com.chaos.leafsnowdrip.mixin;

import com.chaos.leafsnowdrip.LeafSnowDrip;
import net.minecraft.client.resources.model.BakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Snow! Real Magic draws a plant sitting in snow itself (the "camo"): give that plant its snow cap. */
@Pseudo
@Mixin(targets = "snownee.snow.client.ClientHooks", remap = false)
public class SnowRealMagicMixin {
    @ModifyArg(method = "renderHook", require = 0,
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lsnownee/snow/client/RenderAPI;render(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/resources/model/BakedModel;DLsnownee/snow/client/RenderAPI$ModelPart;)Z"),
            index = 1)
    private static BakedModel leafsnowdrip$cap(BakedModel model) {
        return LeafSnowDrip.buriedModel(model);
    }
}
