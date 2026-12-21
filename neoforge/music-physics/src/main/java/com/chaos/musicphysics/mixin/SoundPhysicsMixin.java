package com.chaos.musicphysics.mixin;

import com.chaos.musicphysics.MusicUpdater;
import com.sonicether.soundphysics.SoundPhysics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SoundPhysics.class, remap = false)
public abstract class SoundPhysicsMixin {
    @Inject(method = "processSound(IDDDLnet/minecraft/sounds/SoundSource;Lnet/minecraft/resources/ResourceLocation;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), cancellable = true)
    private static void musicphysics$redirectMusic(int source, double x, double y, double z, SoundSource category,
                                                   ResourceLocation name, float f, CallbackInfoReturnable<Vec3> cir) {
        if (MusicUpdater.redirect(source, x, y, z, category, name, f)) cir.setReturnValue(null);
    }

    @Inject(method = "setEnvironment(IFFFFFFFFFF)V", at = @At("HEAD"), cancellable = true)
    private static void musicphysics$shapeEnvironment(int source, float g0, float g1, float g2, float g3,
                                                      float c0, float c1, float c2, float c3,
                                                      float directHF, float directGain, CallbackInfo ci) {
        if (MusicUpdater.shapeEnvironment(source, g0, g1, g2, g3, c0, c1, c2, c3, directHF, directGain)) ci.cancel();
    }

    /**
     * With Sound Physics' "update_moving_sounds" off, evaluateEnvironment gives every RECORDS sound the default
     * (dry) environment. While Music Physics evaluates a jukebox song itself, hide that category check.
     */
    @Redirect(method = "evaluateEnvironment",
            at = @At(value = "FIELD", target = "Lnet/minecraft/sounds/SoundSource;RECORDS:Lnet/minecraft/sounds/SoundSource;",
                    opcode = Opcodes.GETSTATIC))
    private static SoundSource musicphysics$allowRecords() {
        return MusicUpdater.evaluatingRecord() ? null : SoundSource.RECORDS;
    }
}
