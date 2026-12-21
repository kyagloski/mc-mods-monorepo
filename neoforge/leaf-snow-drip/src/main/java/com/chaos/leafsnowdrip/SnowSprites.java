package com.chaos.leafsnowdrip;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;

import java.io.InputStream;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Block-atlas sprite source that builds snow overlays from whatever foliage textures the active resource packs
 * provide, so the snow always follows the pack's own leaf and grass shapes. For each source texture it adds
 * a "cap" (snow along the top edge of the shape) and a "top" (a dusting over the whole shape).
 */
public final class SnowSprites implements SpriteSource {
    public static final SnowSprites INSTANCE = new SnowSprites();
    public static final MapCodec<SnowSprites> CODEC = MapCodec.unit(INSTANCE);
    public static SpriteSourceType TYPE;
    /** source sprite names that got overlays in the last atlas build */
    public static final Set<ResourceLocation> SOURCES = ConcurrentHashMap.newKeySet();

    // ABGR (NativeImage pixel order) snow palette, after Immersive Snowy Leaves
    private static final int PURE = abgr(255, 255, 255), WHITE = abgr(247, 254, 254), MID = abgr(240, 253, 253),
            LOW = abgr(215, 239, 239), TIP = abgr(178, 213, 213);

    private static int abgr(int r, int g, int b) {
        return 0xFF000000 | b << 16 | g << 8 | r;
    }

    public static ResourceLocation capId(ResourceLocation src) {
        return ResourceLocation.fromNamespaceAndPath(LeafSnowDrip.ID, "snowcap/" + src.getNamespace() + "/" + src.getPath());
    }

    public static ResourceLocation topId(ResourceLocation src) {
        return ResourceLocation.fromNamespaceAndPath(LeafSnowDrip.ID, "snowtop/" + src.getNamespace() + "/" + src.getPath());
    }

    static boolean wanted(String path) {
        String n = path.substring(path.lastIndexOf('/') + 1);
        if (n.endsWith("_n") || n.endsWith("_s") || n.endsWith("_e") || n.contains("snow")) return false;
        if (n.contains("leaves") || n.contains("fern") || n.contains("bush")) return true;
        return n.contains("grass") && !n.contains("grass_block") && !n.contains("seagrass") && !n.contains("path");
    }

    @Override
    public void run(ResourceManager rm, Output out) {
        SOURCES.clear();
        Map<ResourceLocation, Resource> found = rm.listResources("textures/block", rl -> rl.getPath().endsWith(".png"));
        for (Map.Entry<ResourceLocation, Resource> e : found.entrySet()) {
            ResourceLocation id = TEXTURE_ID_CONVERTER.fileToId(e.getKey());
            if (!wanted(id.getPath())) continue;
            Resource res = e.getValue();
            SOURCES.add(id);
            out.add(capId(id), loader -> make(res, capId(id), true));
            out.add(topId(id), loader -> make(res, topId(id), false));
        }
    }

    private static SpriteContents make(Resource res, ResourceLocation name, boolean cap) {
        try (InputStream in = res.open(); NativeImage src = NativeImage.read(in)) {
            int w = src.getWidth(), h = Math.min(src.getHeight(), w); // first frame of an animation strip
            if (w < 4 || w > 128) return null;
            NativeImage img = new NativeImage(w, h, true);
            Random rnd = new Random(name.hashCode());
            if (cap) paintCap(src, img, w, h, rnd); else paintTop(src, img, w, h, rnd);
            return new SpriteContents(name, new FrameSize(w, h), img, ResourceMetadata.EMPTY);
        } catch (Exception ex) {
            LogUtils.getLogger().debug("Leaf Snow Drip: no snow overlay for {}", name, ex);
            return null;
        }
    }

    private static boolean solid(NativeImage img, int x, int y) {
        return (img.getPixelRGBA(x, y) >>> 24) > 16;
    }

    /** Snow piled along the top edge of the shape, a few pixels deep, with the odd icicle. */
    private static void paintCap(NativeImage src, NativeImage img, int w, int h, Random rnd) {
        float s = w / 32f;
        int d = 4;
        for (int x = 0; x < w; x++) {
            int r = rnd.nextInt(4);
            d = Math.max(3, Math.min(7, d + (r == 0 ? -1 : r == 3 ? 1 : 0)));
            int top = -1;
            for (int y = 0; y < h; y++) if (solid(src, x, y)) { top = y; break; }
            if (top < 0) continue;
            int depth = Math.max(2, Math.round(d * s));
            int bottom = Math.min(h, top + depth);
            for (int y = top; y < bottom; y++) {
                float f = (y - top) / (float) depth;
                img.setPixelRGBA(x, y, y == top ? PURE : f < 0.35f ? WHITE : f < 0.75f ? MID : LOW);
            }
            if (rnd.nextFloat() < 0.25f) {
                int len = 1 + rnd.nextInt(Math.max(1, Math.round(3 * s)));
                for (int k = 0; k < len; k++) {
                    int y = bottom + k;
                    if (y < h && solid(src, x, y)) img.setPixelRGBA(x, y, k == 0 ? LOW : TIP);
                }
            }
        }
    }

    /** Most of the shape's pixels turned to snow, for flat planes seen from above. */
    private static void paintTop(NativeImage src, NativeImage img, int w, int h, Random rnd) {
        int[] pal = {PURE, WHITE, WHITE, MID, MID, LOW};
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (solid(src, x, y) && rnd.nextFloat() < 0.8f) img.setPixelRGBA(x, y, pal[rnd.nextInt(pal.length)]);
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
