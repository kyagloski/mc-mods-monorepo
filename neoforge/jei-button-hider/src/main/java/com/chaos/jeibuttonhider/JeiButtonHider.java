package com.chaos.jeibuttonhider;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;

@Mod(value = JeiButtonHider.ID, dist = Dist.CLIENT)
public final class JeiButtonHider {
    public static final String ID = "jeibuttonhider";

    public enum Mode { WHEN_OVERLAY_HIDDEN, ALWAYS, NEVER }

    static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<Mode> MODE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MODE = b.comment("When to hide JEI's config / bookmark / history buttons",
                        "WHEN_OVERLAY_HIDDEN: hidden while the JEI overlay is toggled off",
                        "ALWAYS: never shown, and the search bar widens to fill the config button's space (toggle key still works)",
                        "NEVER: normal JEI behaviour")
                .defineEnum("hideButtons", Mode.WHEN_OVERLAY_HIDDEN);
        SPEC = b.build();
    }

    public JeiButtonHider(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
