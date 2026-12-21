package com.chaos.stocklinkcrafting.ponder;

import com.chaos.stocklinkcrafting.StockLinkCrafting;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Schematic (7x4x7): smooth stone floor; Item Vault at 1,1,1 with a Packager on top (1,2,1) and a Stock Link on the
 * Packager's east side (2,2,1); Crafting Table at 4,1,4 with a Stock Link on top (4,2,4).
 */
final class StockLinkScenes {
    private StockLinkScenes() {
    }

    static void crafting(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("stock_link_crafting", "Crafting from a logistics network");
        // Text boxes hang down from the point they target; a smaller scene and raised targets keep them clear of
        // the bottom buttons at any GUI scale
        scene.scaleSceneView(0.8f);
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos vault = util.grid().at(1, 1, 1);
        BlockPos packager = util.grid().at(1, 2, 1);
        BlockPos packagerLink = util.grid().at(2, 2, 1);
        BlockPos table = util.grid().at(4, 1, 4);
        BlockPos tableLink = util.grid().at(4, 2, 4);
        Vec3 aboveLink = util.vector().topOf(packagerLink).add(0, 0.5, 0);
        Vec3 aboveTable = util.vector().topOf(tableLink).add(0, 0.5, 0);

        ItemStack tuned = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", "stock_link")));
        tuned.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);

        // 1. the Packager side, as for any Stock Keeper setup
        scene.world().showSection(util.select().position(vault), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(packager), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(packagerLink), Direction.WEST);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Start with a Packager on an inventory, with a Stock Link on the Packager")
                .pointAt(aboveLink)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        // 2. tune a Stock Link item to that network
        scene.overlay().showControls(util.vector().blockSurface(packagerLink, Direction.UP), Pointing.DOWN, 60)
                .rightClick()
                .withItem(tuned);
        scene.idle(10);
        scene.effects().indicateSuccess(packagerLink);
        scene.overlay().showText(90)
                .text("Right-click that Stock Link, or a Stock Ticker on its network, with a Stock Link to tune it")
                .pointAt(aboveLink)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        // 3. place the tuned link on the table
        scene.world().showSection(util.select().position(table), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(table), Pointing.DOWN, 50)
                .rightClick()
                .whileSneaking()
                .withItem(tuned);
        scene.idle(10);
        scene.world().showSection(util.select().position(tableLink), Direction.DOWN);
        scene.idle(5);
        scene.effects().indicateSuccess(tableLink);
        scene.overlay().showText(80)
                .text("Sneak-place the tuned Stock Link onto a Crafting Table")
                .pointAt(aboveTable)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        // 4. what that connects
        Selection links = util.select().position(packagerLink).add(util.select().position(tableLink));
        scene.overlay().showOutline(PonderPalette.GREEN, "links", links, 100);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(tableLink), util.vector().centerOf(packagerLink), 100);
        scene.overlay().showText(100)
                .text("Inventories behind Packagers on that network, within " + StockLinkCrafting.RADIUS.getDefault()
                        + " blocks (configurable), now count as part of your inventory")
                .pointAt(util.vector().topOf(packager).add(0, 1, 0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        // 5. using it
        scene.overlay().showControls(util.vector().blockSurface(table, Direction.WEST), Pointing.LEFT, 60).rightClick();
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Open the table and press JEI's + button on any recipe")
                .pointAt(aboveTable)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(packager), Pointing.DOWN, 80)
                .withItem(new ItemStack(Items.OAK_PLANKS));
        scene.overlay().showText(90)
                .text("Ingredients come from your inventory first, then the network")
                .pointAt(util.vector().topOf(packager).add(0, 1, 0))
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showText(80)
                .text("Shift-click + to fill the grid with as many crafts as possible")
                .pointAt(aboveTable)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.overlay().showText(100)
                .text("A Stock Link icon in the table's corner shows whether it is connected. An untuned link starts its own empty network")
                .pointAt(aboveTable)
                .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }
}
