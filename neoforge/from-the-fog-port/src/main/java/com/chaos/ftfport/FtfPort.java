package com.chaos.ftfport;

import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.CommandEvent;

import java.util.regex.Pattern;

/**
 * NeoForge glue for From The Fog (a data/resource pack mod by Lunar Eclipse Studios).
 * The pack's own settings menu is a clickable chat UI driven by /function commands, which
 * normally needs cheats. This lets the singleplayer (or LAN host) owner use just those config
 * functions without cheats, and wires the Mods-list "Config" button to open the menu.
 */
@Mod("watching")
public final class FtfPort {
    public static final String OPEN_CONFIG = "function fromthefog:admin/config";

    /** Only the pack's own config menu and option functions. */
    private static final Pattern CONFIG_FUNCTION = Pattern.compile(
            "^/?function (fromthefog:admin/(config|default_config)|watching:config/[a-z0-9_./-]+)\\s*$");

    public FtfPort(ModContainer container) {
        NeoForge.EVENT_BUS.register(FtfPort.class);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            FtfPortClient.init(container);
        }
    }

    @SubscribeEvent
    public static void onCommand(CommandEvent event) {
        ParseResults<CommandSourceStack> parse = event.getParseResults();
        CommandSourceStack source = parse.getContext().getSource();
        if (source.hasPermission(2)) return;
        String command = parse.getReader().getString();
        if (!CONFIG_FUNCTION.matcher(command).matches()) return;
        if (!(source.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = source.getServer();
        if (!server.isSingleplayerOwner(player.getGameProfile())) return;
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        event.setParseResults(server.getCommands().getDispatcher().parse(cmd, source.withPermission(2)));
    }
}
