package com.chaos.ftfport;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

final class FtfPortClient {
    private FtfPortClient() {}

    static void init(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.getConnection() == null) {
                return new AlertScreen(() -> mc.setScreen(parent),
                        Component.literal("From The Fog"),
                        Component.literal("From The Fog is configured per world.\nOpen a world, then press Config again "
                                + "(or type /function fromthefog:admin/config)."));
            }
            return new OpenMenuScreen();
        });
    }

    /** Closes the menus, asks the server for the pack's chat config menu and opens chat so it can be clicked. */
    private static final class OpenMenuScreen extends Screen {
        private boolean done;

        OpenMenuScreen() {
            super(Component.literal("From The Fog"));
        }

        @Override
        public void tick() {
            if (done) return;
            done = true;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.connection.sendUnsignedCommand(FtfPort.OPEN_CONFIG);
                mc.setScreen(new ChatScreen(""));
            } else {
                mc.setScreen(null);
            }
        }
    }
}
