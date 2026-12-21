package com.chaos.stocklinkcrafting.ponder;

import com.chaos.stocklinkcrafting.StockLinkCrafting;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Schematic (7x3x7): smooth stone floor, crafting table at 3,1,3, Stock Link on top, Item Vault at 0,1,0. */
final class StockLinkScenes {
    private StockLinkScenes() {
    }

    static void crafting(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("stock_link_crafting", "Crafting from nearby Vaults");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos table = util.grid().at(3, 1, 3);
        BlockPos link = util.grid().at(3, 2, 3);
        BlockPos vault = util.grid().at(0, 1, 0);
        Selection tableSel = util.select().position(table);
        Selection vaultSel = util.select().position(vault);

        scene.world().showSection(tableSel, Direction.DOWN);
        scene.idle(20);
        scene.world().showSection(util.select().position(link), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Attach a Stock Link to any side of a Crafting Table")
                .pointAt(util.vector().centerOf(link))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(vaultSel, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showOutline(PonderPalette.GREEN, "vault", vaultSel, 100);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().topOf(table), util.vector().topOf(vault), 100);
        scene.overlay().showText(100)
                .text("Item Vaults within " + StockLinkCrafting.RADIUS.getDefault() + " blocks of the table (configurable) now count as part of your inventory")
                .pointAt(util.vector().topOf(vault))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(table), Pointing.DOWN, 60).rightClick();
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Open the table and press JEI's + button on any recipe")
                .pointAt(util.vector().topOf(table))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(vault), Pointing.DOWN, 80)
                .withItem(new ItemStack(Items.OAK_PLANKS));
        scene.overlay().showText(100)
                .text("Ingredients are taken from your inventory and backpacks first, then from the vaults")
                .pointAt(util.vector().topOf(vault))
                .placeNearTarget();
        scene.idle(110);

        scene.overlay().showText(80)
                .text("Shift-click + to fill the grid with as many crafts as the stock allows")
                .pointAt(util.vector().topOf(table))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }
}
