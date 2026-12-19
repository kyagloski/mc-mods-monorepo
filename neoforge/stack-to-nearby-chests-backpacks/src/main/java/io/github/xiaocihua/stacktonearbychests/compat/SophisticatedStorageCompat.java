package io.github.xiaocihua.stacktonearbychests.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;

/** Patched: also treats placed Sophisticated Backpacks as openable containers. */
public class SophisticatedStorageCompat {
    private static final String MOD_ID = "sophisticatedstorage";
    private static final boolean IS_SOPHISTICATED_STORAGE_MOD_LOADED = ModList.get().isLoaded(MOD_ID);
    private static final boolean IS_SOPHISTICATED_BACKPACKS_MOD_LOADED = ModList.get().isLoaded("sophisticatedbackpacks");
    private static final Class<?> STORAGE_BLOCK = IS_SOPHISTICATED_STORAGE_MOD_LOADED
            ? find("net.p3pp3rf1y.sophisticatedstorage.block.StorageBlockBase") : null;
    private static final Class<?> BACKPACK_BLOCK = IS_SOPHISTICATED_BACKPACKS_MOD_LOADED
            ? find("net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlock") : null;

    private static Class<?> find(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean isModContainer(Block block) {
        return (STORAGE_BLOCK != null && STORAGE_BLOCK.isInstance(block))
                || (BACKPACK_BLOCK != null && BACKPACK_BLOCK.isInstance(block));
    }

    public static boolean isModBlock(Block block) {
        return IS_SOPHISTICATED_STORAGE_MOD_LOADED
                && BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(MOD_ID);
    }
}
