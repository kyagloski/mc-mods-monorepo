package com.chaos.sablelightfix;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "sableskylightfix", dist = Dist.CLIENT)
public final class SableSkyLightFix {
    /** Set by the debug command to read Sable's own, unfixed value. */
    public static boolean bypass;

    public SableSkyLightFix(IEventBus modBus) {
        if (ModList.get().isLoaded("sable")) NeoForge.EVENT_BUS.addListener(DebugCommand::register);
    }
}
