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
        RADIUS = b.comment("How far from the crafting table a Packager on the table's logistics network may be for its inventory to be used, in blocks. 0 = anywhere on the network (like a Stock Keeper).")
                .defineInRange("packagerRange", 10, 0, 100000);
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
        if (FMLEnvironment.dist.isClient()) {
            com.chaos.stocklinkcrafting.client.LinkIndicator.init();
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("2").optional();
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
