package com.chaos.stocklinkcrafting.jei;

import com.chaos.stocklinkcrafting.net.ClientStock;
import com.chaos.stocklinkcrafting.net.StockPayload;
import com.chaos.stocklinkcrafting.net.TransferPayload;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** JEI's + on a Stock-Linked crafting table: count and pull from inventory, backpacks and nearby vaults. */
final class LinkedCraftingTransferHandler implements IRecipeTransferHandler<CraftingMenu, RecipeHolder<CraftingRecipe>> {
    private static final int MAX_ALTERNATIVES = 128;

    private final IRecipeTransferHandler<CraftingMenu, RecipeHolder<CraftingRecipe>> vanilla;
    private final IRecipeTransferHandlerHelper helper;

    LinkedCraftingTransferHandler(IRecipeTransferHandler<CraftingMenu, RecipeHolder<CraftingRecipe>> vanilla,
                                  IRecipeTransferHandlerHelper helper) {
        this.vanilla = vanilla;
        this.helper = helper;
    }

    @Override
    public Class<? extends CraftingMenu> getContainerClass() {
        return CraftingMenu.class;
    }

    @Override
    public Optional<MenuType<CraftingMenu>> getMenuType() {
        return Optional.of(MenuType.CRAFTING);
    }

    @Override
    public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public IRecipeTransferError transferRecipe(CraftingMenu menu, RecipeHolder<CraftingRecipe> recipe,
                                               IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
        StockPayload stock = ClientStock.forMenu(menu.containerId);
        if (stock == null) return vanilla.transferRecipe(menu, recipe, slots, player, maxTransfer, doTransfer);

        // everything the server will be able to use: the player's inventory, the grid (it gets emptied first),
        // and the backpacks and vaults the server told us about
        List<ItemStack> pool = new ArrayList<>();
        for (ItemStack s : player.getInventory().items) if (!s.isEmpty()) pool.add(s.copy());
        for (int i = 1; i <= 9; i++) {
            ItemStack s = menu.getSlot(i).getItem();
            if (!s.isEmpty()) pool.add(s.copy());
        }
        for (int i = 0; i < stock.items().size(); i++) pool.add(stock.items().get(i).copyWithCount(stock.counts().get(i)));

        List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
        List<IRecipeSlotView> missing = new ArrayList<>();
        List<List<ItemStack>> grid = new ArrayList<>();
        for (int i = 0; i < inputs.size() && i < 9; i++) {
            IRecipeSlotView view = inputs.get(i);
            List<ItemStack> alts = view.getItemStacks().filter(s -> !s.isEmpty()).limit(MAX_ALTERNATIVES)
                    .map(s -> s.copyWithCount(1)).toList();
            grid.add(alts);
            if (alts.isEmpty()) continue;
            if (!takeFromPool(pool, alts)) missing.add(view);
        }
        if (!missing.isEmpty())
            return helper.createUserErrorForMissingSlots(
                    Component.translatable("stocklinkcrafting.jei.missing"), missing);
        if (doTransfer) PacketDistributor.sendToServer(new TransferPayload(menu.containerId, maxTransfer, grid));
        return null;
    }

    private static boolean takeFromPool(List<ItemStack> pool, List<ItemStack> alts) {
        for (ItemStack have : pool) {
            if (have.isEmpty()) continue;
            for (ItemStack a : alts) {
                if (!a.is(have.getItem())) continue;
                if (!a.isComponentsPatchEmpty() && !ItemStack.isSameItemSameComponents(a, have)) continue;
                have.shrink(1);
                return true;
            }
        }
        return false;
    }
}
