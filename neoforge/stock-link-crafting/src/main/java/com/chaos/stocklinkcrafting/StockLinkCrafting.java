package com.chaos.stocklinkcrafting;

import com.chaos.stocklinkcrafting.net.StockPayload;
import com.chaos.stocklinkcrafting.net.TransferPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingMenu;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@Mod(StockLinkCrafting.ID)
public final class StockLinkCrafting {
    public static final String ID = "stocklinkcrafting";

    static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue RADIUS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        RADIUS = b.comment("How far from a Stock-Linked crafting table Item Vaults are used, in blocks.")
                .defineInRange("vaultRadius", 10, 1, 64);
        SPEC = b.build();
    }

    public StockLinkCrafting(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
        modBus.addListener(StockLinkCrafting::registerPayloads);
        NeoForge.EVENT_BUS.addListener(StockLinkCrafting::onOpen);
        NeoForge.EVENT_BUS.addListener(StockLinkCrafting::onTick);
        if (FMLEnvironment.dist.isClient() && ModList.get().isLoaded("ponder")) {
            com.chaos.stocklinkcrafting.ponder.PonderSetup.init();
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1").optional();
        r.playToServer(TransferPayload.TYPE, TransferPayload.CODEC, TransferPayload::handle);
        r.playToClient(StockPayload.TYPE, StockPayload.CODEC, StockPayload::handle);
    }

    private static void onOpen(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getContainer() instanceof CraftingMenu m) {
            LinkedTable.sendStock(p, m, true);
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0
                && p.containerMenu instanceof CraftingMenu m) {
            LinkedTable.sendStock(p, m, false);
        }
    }
}
