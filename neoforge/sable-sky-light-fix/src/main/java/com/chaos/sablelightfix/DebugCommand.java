package com.chaos.sablelightfix;

import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import org.slf4j.Logger;

/** /sablelight: what Sable uses to light the physics object you're looking at (also written to latest.log). */
final class DebugCommand {
    private static final Logger LOG = LogUtils.getLogger();

    private DebugCommand() {
    }

    static void register(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("sablelight").executes(ctx -> {
            run();
            return 1;
        }));
    }

    private static void say(String s) {
        LOG.info("[sablelight] {}", s);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(s), false);
    }

    private static void run() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        try {
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) {
                say("no Sable container in this level");
                return;
            }
            HitResult hit = mc.hitResult;
            SubLevel sub = null;
            BlockPos hitPos = null;
            BlockHitResult bhr = null;
            if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) {
                bhr = b;
                hitPos = b.getBlockPos();
                sub = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, (net.minecraft.core.Vec3i) hitPos);
            }
            say("looking at " + (hitPos == null ? "nothing" : hitPos.toShortString())
                    + (sub == null ? " (not a physics object)" : " (physics object)"));
            if (sub == null) {
                // fall back to the nearest physics object
                double best = Double.MAX_VALUE;
                for (SubLevel s : container.getAllSubLevels()) {
                    BoundingBox3dc bb = s.boundingBox();
                    double d = mc.player.position().distanceToSqr(
                            (bb.minX() + bb.maxX()) / 2, (bb.minY() + bb.maxY()) / 2, (bb.minZ() + bb.maxZ()) / 2);
                    if (d < best) {
                        best = d;
                        sub = s;
                    }
                }
                if (sub == null) {
                    say("no physics objects loaded");
                    return;
                }
                say("using nearest physics object, " + (int) Math.sqrt(best) + " blocks away");
            }
            if (sub instanceof ClientSubLevel c) {
                BoundingBox3dc bb = c.boundingBox();
                say(String.format("bounds y %.1f..%.1f, volume %.1f", bb.minY(), bb.maxY(), bb.volume()));
                SableSkyLightFix.bypass = true;
                int raw;
                try {
                    raw = c.computeSubLevelSkyLight(c.logicalPose());
                } finally {
                    SableSkyLightFix.bypass = false;
                }
                int fixed = c.computeSubLevelSkyLight(c.logicalPose());
                say("sky light scale: Sable " + raw + "/15, with fix " + fixed + "/15, in use " + c.getLatestSkyLightScale() + "/15");
            }
            if (bhr != null && dev.ryanhcode.sable.Sable.HELPER.getContaining(level, (net.minecraft.core.Vec3i) hitPos) != null) {
                BlockPos face = hitPos.relative(bhr.getDirection());
                int sky = level.getBrightness(LightLayer.SKY, face);
                int block = level.getBrightness(LightLayer.BLOCK, face);
                DataLayer data = level.getLightEngine().getLayerListener(LightLayer.SKY).getDataLayerData(SectionPos.of(face));
                say("object's own light on the face you look at: sky " + sky + ", block " + block
                        + ", sky light data " + (data == null ? "MISSING" : data.isEmpty() ? "all zero" : "present"));
            }
            say("world sky light at you: " + level.getBrightness(LightLayer.SKY, mc.player.blockPosition()));
        } catch (Throwable t) {
            say("failed: " + t);
            LOG.warn("[sablelight] failed", t);
        }
    }
}
