package com.chaos.stocklinkcrafting.ponder;

import com.chaos.stocklinkcrafting.StockLinkCrafting;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;

/** Only loaded on the client when Ponder (bundled with Create) is present. */
public final class PonderSetup implements PonderPlugin {
    private PonderSetup() {
    }

    public static void init() {
        PonderIndex.addPlugin(new PonderSetup());
    }

    @Override
    public String getModId() {
        return StockLinkCrafting.ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(
                        ResourceLocation.withDefaultNamespace("crafting_table"),
                        ResourceLocation.fromNamespaceAndPath("create", "stock_link"))
                .addStoryBoard("stock_link_crafting", StockLinkScenes::crafting);
    }
}
