package io.github.xiaocihua.stacktonearbychests.compat.mixin;

import io.github.xiaocihua.stacktonearbychests.InventoryActions;
import io.github.xiaocihua.stacktonearbychests.compat.TransferClient;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Patch: item vaults have no screen, so the mod's normal "open each container" approach can't use them.
 * Before the normal run starts, ask the server to handle nearby vaults directly. The request is sent first,
 * so the server finishes it before any of the mod's container clicks arrive.
 */
@Mixin(value = InventoryActions.class, remap = false)
public abstract class InventoryActionsMixin {
    @Inject(method = "stackToNearbyContainers()V", at = @At("HEAD"))
    private static void stncpatch$stackVaults(CallbackInfo ci) {
        TransferClient.stackToVaults(null);
    }

    @Inject(method = "stackToNearbyContainers(Lnet/minecraft/world/item/Item;)V", at = @At("HEAD"))
    private static void stncpatch$stackVaultsItem(Item item, CallbackInfo ci) {
        TransferClient.stackToVaults(item);
    }

    @Inject(method = "restockFromNearbyContainers()V", at = @At("HEAD"))
    private static void stncpatch$restockVaults(CallbackInfo ci) {
        TransferClient.restockFromVaults();
    }
}
