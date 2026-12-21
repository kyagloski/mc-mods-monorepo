package com.chaos.leafsnowdrip;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;

import java.lang.reflect.Field;

/**
 * Voxy bakes one look per block state and never sees neighbours, so snow-topped leaves are handed to it as a
 * marker state: the same leaf with persistent=false, distance=7. Natural leaves only hold that state for the
 * moment before they decay, so it is free to borrow. The leaf model draws snow on the marker when asked
 * without world data, which is how Voxy asks.
 */
public final class VoxySnow {
    private static Field yField;
    private static boolean warned;

    public static boolean canMark(BlockState s) {
        return s.getBlock() instanceof LeavesBlock && s.hasProperty(BlockStateProperties.DISTANCE)
                && s.hasProperty(BlockStateProperties.PERSISTENT);
    }

    public static boolean isMarker(BlockState s) {
        return canMark(s) && s.getValue(BlockStateProperties.DISTANCE) == 7 && !s.getValue(BlockStateProperties.PERSISTENT);
    }

    static BlockState marker(BlockState s) {
        return s.setValue(BlockStateProperties.DISTANCE, 7).setValue(BlockStateProperties.PERSISTENT, false);
    }

    /** Section Y (in sections) from Voxy's VoxelizedSection, or Integer.MIN_VALUE if unreadable. */
    public static int sectionY(Object voxelized) {
        try {
            if (yField == null) yField = voxelized.getClass().getField("y");
            return yField.getInt(voxelized);
        } catch (Throwable t) {
            return Integer.MIN_VALUE;
        }
    }

    public static PalettedContainer<BlockState> mark(PalettedContainer<BlockState> blocks,
                                                     PalettedContainerRO<Holder<Biome>> biomes, int sectionY) {
        if (!blocks.maybeHas(VoxySnow::canMark)) return blocks;
        PalettedContainer<BlockState> copy = null;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState s = blocks.get(x, y, z);
                    if (!canMark(s) || isMarker(s)) continue;
                    boolean snowy;
                    if (y < 15) {
                        snowy = LeafSnowDrip.isSnow(blocks.get(x, y + 1, z));
                    } else {
                        // the block above lives in the next section, which Voxy hasn't shown us: guess from the biome
                        if (biomes == null || sectionY == Integer.MIN_VALUE) continue;
                        Biome b = biomes.get(x >> 2, 3, z >> 2).value();
                        snowy = b.coldEnoughToSnow(new BlockPos(x, (sectionY << 4) + 16, z));
                    }
                    if (!snowy) continue;
                    if (copy == null) copy = blocks.copy();
                    copy.getAndSetUnchecked(x, y, z, marker(s));
                }
            }
        }
        return copy == null ? blocks : copy;
    }

    public static void fail(Throwable t) {
        if (warned) return;
        warned = true;
        LogUtils.getLogger().warn("Leaf Snow Drip: Voxy snow hook failed, distant leaves stay plain", t);
    }
}
