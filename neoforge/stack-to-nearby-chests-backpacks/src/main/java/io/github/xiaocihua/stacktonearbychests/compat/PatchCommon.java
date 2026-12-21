package io.github.xiaocihua.stacktonearbychests.compat;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Patch: second entry point that also runs on dedicated servers (upstream's own is client-only).
 * Registers the optional "nearby transfer" message so a server with this jar can move items into
 * Create item vaults (which have no screen to open) and run the Sophisticated Backpacks button.
 * Optional: clients and servers without the patch still connect and simply don't use it.
 */
@Mod("stacktonearbychests")
public final class PatchCommon {
    public PatchCommon(IEventBus modBus) {
        modBus.addListener(PatchCommon::registerPayloads);
        NeoForge.EVENT_BUS.addListener(NearbyTransfer::onServerTick);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TransferPayload.TYPE, TransferPayload.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                try {
                    NearbyTransfer.handle(player, payload);
                } catch (Throwable t) {
                    System.err.println("[stacktonearbychests patch] transfer failed: " + t);
                }
            }
        });
    }
}
