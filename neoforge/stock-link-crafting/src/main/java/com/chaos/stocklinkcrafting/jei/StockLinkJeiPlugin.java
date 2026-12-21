package com.chaos.stocklinkcrafting.jei;

import com.chaos.stocklinkcrafting.StockLinkCrafting;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

@JeiPlugin
public final class StockLinkJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(StockLinkCrafting.ID, "jei");
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        IRecipeTransferHandlerHelper helper = registration.getTransferHelper();
        // JEI's own crafting table handler, used whenever the table isn't Stock-Linked.
        // Registering for the same menu and recipe type replaces JEI's (its vanilla plugin loads first).
        IRecipeTransferHandler<CraftingMenu, RecipeHolder<CraftingRecipe>> vanilla =
                helper.createUnregisteredRecipeTransferHandler(helper.createBasicRecipeTransferInfo(
                        CraftingMenu.class, MenuType.CRAFTING, RecipeTypes.CRAFTING, 1, 9, 10, 36));
        registration.addRecipeTransferHandler(new LinkedCraftingTransferHandler(vanilla, helper), RecipeTypes.CRAFTING);
    }
}
