package com.chaos.leafsnowdrip.mixin;

import com.chaos.leafsnowdrip.VoxySnow;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Before Voxy turns a chunk section into LOD data, swap snow-topped leaves for the snowy marker state. */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.service.VoxelIngestService", remap = false)
public abstract class VoxyIngestMixin {
    @ModifyArgs(method = "processJob", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lme/cortex/voxy/common/voxelization/WorldConversionFactory;convert(Lme/cortex/voxy/common/voxelization/VoxelizedSection;Lme/cortex/voxy/common/world/other/Mapper;Lnet/minecraft/world/level/chunk/PalettedContainer;Lnet/minecraft/world/level/chunk/PalettedContainerRO;Lme/cortex/voxy/common/voxelization/ILightingSupplier;)Lme/cortex/voxy/common/voxelization/VoxelizedSection;"))
    private void leafsnowdrip$snowyLeaves(Args args) {
        try {
            PalettedContainer<BlockState> blocks = args.get(2);
            PalettedContainerRO<Holder<Biome>> biomes = args.get(3);
            PalettedContainer<BlockState> out = VoxySnow.mark(blocks, biomes, VoxySnow.sectionY(args.get(0)));
            if (out != blocks) args.set(2, out);
        } catch (Throwable t) {
            VoxySnow.fail(t);
        }
    }
}
