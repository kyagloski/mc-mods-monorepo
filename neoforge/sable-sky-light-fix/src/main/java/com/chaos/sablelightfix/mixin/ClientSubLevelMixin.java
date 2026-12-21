package com.chaos.sablelightfix.mixin;

import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sable tints a whole physics object by the world's sky light sampled at its centre height. When those
 * samples sit inside the ground or a wall the object gets ~0 sky light and turns black at night.
 * Also sample just above the object's top and keep the brightest: open sky over it means it is lit,
 * while an object really under a roof or in a cave still comes out dark.
 */
@Mixin(targets = "dev.ryanhcode.sable.sublevel.ClientSubLevel", remap = false)
public abstract class ClientSubLevelMixin {
    @Shadow
    public abstract BoundingBox3dc boundingBox();

    @Shadow
    public abstract ClientLevel getLevel();

    @Inject(method = "computeSubLevelSkyLight", at = @At("RETURN"), cancellable = true)
    private void sableskylightfix$sampleAbove(Pose3dc pose, CallbackInfoReturnable<Integer> cir) {
        int best = cir.getReturnValueI();
        if (best >= 15 || com.chaos.sablelightfix.SableSkyLightFix.bypass) return;
        try {
            ClientLevel level = getLevel();
            BoundingBox3dc b = boundingBox();
            if (level == null || b == null) return;
            double y = b.maxY() + 0.5;
            double x0 = b.minX() + 0.25, x1 = b.maxX() - 0.25, xc = (b.minX() + b.maxX()) * 0.5;
            double z0 = b.minZ() + 0.25, z1 = b.maxZ() - 0.25, zc = (b.minZ() + b.maxZ()) * 0.5;
            double[][] pts = {{xc, zc}, {x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}};
            for (double[] p : pts) {
                best = Math.max(best, level.getBrightness(LightLayer.SKY, BlockPos.containing(p[0], y, p[1])));
                if (best >= 15) break;
            }
            cir.setReturnValue(best);
        } catch (RuntimeException ignored) {
            // keep Sable's own value
        }
    }
}
