package com.chaos.stocklinkcrafting.client;

import com.chaos.stocklinkcrafting.net.ClientStock;
import com.chaos.stocklinkcrafting.net.StockPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

/** Draws the Stock Link item in the top-right corner of a Stock-Linked crafting table, with an info tooltip. */
public final class LinkIndicator {
    private static final ResourceLocation STOCK_LINK = ResourceLocation.fromNamespaceAndPath("create", "stock_link");
    private static final int X = 152, Y = 4, SIZE = 16;
    private static ItemStack icon;

    private LinkIndicator() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LinkIndicator::render);
    }

    /** A line that names the range, or the "anywhere on the network" variant when the range is 0. */
    private static net.minecraft.network.chat.MutableComponent range(String key, int radius, Object... first) {
        Object[] args = java.util.Arrays.copyOf(first, first.length + 1);
        args[first.length] = radius;
        return radius > 0 ? Component.translatable(key, args) : Component.translatable(key + ".any", first);
    }

    private static void render(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof CraftingScreen screen)) return;
        StockPayload stock = ClientStock.forMenu(screen.getMenu().containerId);
        if (stock == null) return;
        if (icon == null) icon = new ItemStack(BuiltInRegistries.ITEM.get(STOCK_LINK));

        GuiGraphics g = event.getGuiGraphics();
        int x = screen.getGuiLeft() + X, y = screen.getGuiTop() + Y;
        boolean hover = event.getMouseX() >= x && event.getMouseX() < x + SIZE
                && event.getMouseY() >= y && event.getMouseY() < y + SIZE;
        g.renderItem(icon, x, y);
        if (!hover) return;
        g.fillGradient(net.minecraft.client.renderer.RenderType.guiOverlay(), x, y, x + SIZE, y + SIZE, 0x80FFFFFF, 0x80FFFFFF, 0);

        List<Component> lines;
        if (stock.vaults() == 0) {
            lines = List.of(
                    Component.translatable("stocklinkcrafting.gui.unlinked").withStyle(ChatFormatting.RED),
                    range("stocklinkcrafting.gui.no_packagers", stock.radius()).withStyle(ChatFormatting.GRAY),
                    Component.translatable("stocklinkcrafting.gui.how").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        } else {
            long total = 0;
            for (int c : stock.counts()) total += c;
            lines = List.of(
                    Component.translatable("stocklinkcrafting.gui.title").withStyle(ChatFormatting.GOLD),
                    range("stocklinkcrafting.gui.inventories", stock.radius(), stock.vaults()).withStyle(ChatFormatting.GRAY),
                    Component.translatable("stocklinkcrafting.gui.items", total, stock.items().size()).withStyle(ChatFormatting.GRAY),
                    Component.translatable("stocklinkcrafting.gui.hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        g.renderComponentTooltip(Minecraft.getInstance().font, lines, event.getMouseX(), event.getMouseY());
    }
}
