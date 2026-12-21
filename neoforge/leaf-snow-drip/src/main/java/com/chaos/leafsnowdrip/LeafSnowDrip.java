package com.chaos.leafsnowdrip;

import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.RandomSource;

import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Snowy foliage. Leaves with snow on top get a snowy band down each open side plus snow caps on their own
 * texture's shape; grass, ferns and bushes out under the open sky in snowy biomes get snow caps. The caps are
 * built at load time from the active resource packs' textures (see {@link SnowSprites}), and only ever added
 * on top of the pack's own model, so any foliage pack keeps its look.
 */
@Mod(value = LeafSnowDrip.ID, dist = Dist.CLIENT)
public final class LeafSnowDrip {
    public static final String ID = "leafsnowdrip";
    /** Set on every in-world leaf: -1 when no snow on top, else the open sides that get a band (bit per side). */
    static final ModelProperty<Integer> SIDES = new ModelProperty<>();
    /** Set on every in-world plant: whether it stands out in snow. */
    static final ModelProperty<Boolean> SNOWY = new ModelProperty<>();
    /** biome temperature packed into the red channel ((t + 1) * 100), blended over the biome-blend radius */
    static final ColorResolver COLD = (biome, x, z) ->
            Math.max(0, Math.min(255, Math.round((biome.getBaseTemperature() + 1f) * 100f))) << 16;
    /** foliage sprite name -> {cap sprite for upright planes, dusting sprite for flat planes} */
    static final Map<ResourceLocation, TextureAtlasSprite[]> OVERLAYS = new HashMap<>();
    /** baked overlay per source quad; an empty array when the quad gets no overlay */
    static final Map<BakedQuad, BakedQuad[]> CACHE = new ConcurrentHashMap<>();
    static final BakedQuad[] NONE = new BakedQuad[0];
    static volatile List<BakedQuad> VOXY_SIDES = List.of();

    static Material mat(String path) {
        return new Material(InventoryMenu.BLOCK_ATLAS, ResourceLocation.fromNamespaceAndPath(ID, path));
    }

    public LeafSnowDrip(IEventBus modBus) {
        modBus.addListener(LeafSnowDrip::onModifyBaking);
        modBus.addListener((RegisterSpriteSourceTypesEvent e) -> SnowSprites.TYPE =
                e.register(ResourceLocation.fromNamespaceAndPath(ID, "snow_overlays"), SnowSprites.CODEC));
        modBus.addListener((RegisterColorHandlersEvent.ColorResolvers e) -> e.register(COLD));
    }

    private static void onModifyBaking(ModelEvent.ModifyBakingResult event) {
        var tex = event.getTextureGetter();
        TextureAtlasSprite band = tex.apply(mat("block/side_band"));
        TextureAtlasSprite dust = tex.apply(mat("block/side_dust"));
        Map<Direction, List<BakedQuad>> quads = new EnumMap<>(Direction.class);
        for (Direction d : Direction.Plane.HORIZONTAL) quads.put(d, List.of(bake(d, dust, 0.0015f), bake(d, band, 0.0025f)));
        // Voxy snapshots each face of the unit cube, so its copy sits just inside the block instead
        List<BakedQuad> voxy = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) { voxy.add(bake(d, dust, -0.002f)); voxy.add(bake(d, band, -0.001f)); }
        VOXY_SIDES = List.copyOf(voxy);
        OVERLAYS.clear();
        CACHE.clear();
        for (ResourceLocation src : SnowSprites.SOURCES) {
            TextureAtlasSprite cap = tex.apply(new Material(InventoryMenu.BLOCK_ATLAS, SnowSprites.capId(src)));
            TextureAtlasSprite top = tex.apply(new Material(InventoryMenu.BLOCK_ATLAS, SnowSprites.topId(src)));
            if (!cap.contents().name().equals(SnowSprites.capId(src))) continue; // generation failed: missing texture
            OVERLAYS.put(src, new TextureAtlasSprite[]{cap, top});
        }
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        for (Block block : BuiltInRegistries.BLOCK) {
            boolean leaves = block instanceof LeavesBlock;
            if (!leaves && !isPlant(block)) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                // only the top half of a tall plant: a cap on the lower half would sit mid-stem
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                        && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) continue;
                ModelResourceLocation loc = BlockModelShaper.stateToModelLocation(state);
                BakedModel m = models.get(loc);
                if (m == null || m instanceof Wrapped || m instanceof Plant) continue;
                models.put(loc, leaves ? new Wrapped(m, quads) : new Plant(m));
            }
        }
    }

    /** Snow lying on the ground right next to the plant: the surest sign, whatever the biome says. */
    static boolean snowNearby(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        // measure from the plant's foot: the top half of a tall fern sits a block above the snow
        BlockPos base = state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = -1; dy <= 1; dy++) // uneven ground: snow a step up or down still counts
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    if (isSnow(level.getBlockState(m.setWithOffset(base, dx, dy, dz)))) return true;
                }
        return false;
    }

    /** Vanilla's snow rule: temperature under 0.15, dropping 0.05 per 40 blocks above y=80. */
    static boolean cold(BlockAndTintGetter level, BlockPos pos) {
        float t = ((level.getBlockTint(pos, COLD) >> 16) & 0xFF) / 100f - 1f;
        if (pos.getY() > 80) t -= (pos.getY() - 80) * 0.05f / 40f;
        return t < 0.15f;
    }

    static boolean isPlant(Block b) {
        if (b instanceof CropBlock || b instanceof StemBlock || b instanceof MushroomBlock) return false;
        if (b instanceof BushBlock) return true;
        // modded grasses, ferns and bushes that don't extend BushBlock: go by name, walk-through only
        String n = BuiltInRegistries.BLOCK.getKey(b).getPath();
        if (n.contains("potted") || n.contains("grass_block") || n.contains("seagrass") || n.contains("path")) return false;
        if (!(n.contains("grass") || n.contains("fern") || n.contains("bush"))) return false;
        return !b.defaultBlockState().blocksMotion();
    }

    static boolean isSnow(BlockState s) {
        if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) return true;
        // Snow! Real Magic's snow-with-a-plant-inside blocks
        if (BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("snowrealmagic")) return true;
        return s.is(Blocks.SNOW) && s.getValue(BlockStateProperties.LAYERS) >= 1;
    }

    /** One full-face quad on the given side, pushed out a hair so it never z-fights the leaf faces. */
    private static BakedQuad bake(Direction d, TextureAtlasSprite sprite, float e) {
        // corner order and UVs match vanilla FaceBakery for that face (top-left first, counter-clockwise)
        float[][] p = switch (d) {
            case NORTH -> new float[][]{{1, 1, -e}, {1, 0, -e}, {0, 0, -e}, {0, 1, -e}};
            case SOUTH -> new float[][]{{0, 1, 1 + e}, {0, 0, 1 + e}, {1, 0, 1 + e}, {1, 1, 1 + e}};
            case WEST -> new float[][]{{-e, 1, 0}, {-e, 0, 0}, {-e, 0, 1}, {-e, 1, 1}};
            default -> new float[][]{{1 + e, 1, 1}, {1 + e, 0, 1}, {1 + e, 0, 0}, {1 + e, 1, 0}};
        };
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        QuadBakingVertexConsumer b = new QuadBakingVertexConsumer();
        b.setSprite(sprite);
        b.setDirection(d);
        b.setTintIndex(-1);
        b.setShade(true);
        b.setHasAmbientOcclusion(true);
        for (int i = 0; i < 4; i++) {
            b.addVertex(p[i][0], p[i][1], p[i][2])
                    .setColor(255, 255, 255, 255)
                    .setUv(sprite.getU(uv[i][0]), sprite.getV(uv[i][1]))
                    .setUv2(0, 0)
                    .setNormal(d.getStepX(), d.getStepY(), d.getStepZ());
        }
        return b.bakeQuad();
    }

    static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final Map<Direction, List<BakedQuad>> quads;

        Wrapped(BakedModel inner, Map<Direction, List<BakedQuad>> quads) {
            super(inner);
            this.quads = quads;
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            data = super.getModelData(level, pos, state, data);
            if (!isSnow(level.getBlockState(pos.above()))) return data.derive().with(SIDES, -1).build();
            int sides = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = pos.relative(d);
                BlockState ns = level.getBlockState(n);
                // skip faces buried in another solid block or another snowy-topped leaf block's band
                if (ns.isSolidRender(level, n)) continue;
                if (ns.getBlock() instanceof LeavesBlock && isSnow(level.getBlockState(n.above()))) continue;
                sides |= 1 << d.get2DDataValue();
            }
            return data.derive().with(SIDES, sides).build();
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
            List<BakedQuad> base = super.getQuads(state, side, rand);
            return side == null && state != null && VoxySnow.isMarker(state) ? withVoxySnow(base) : base;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType type) {
            List<BakedQuad> base = super.getQuads(state, side, rand, data, type);
            Integer sides = data.get(SIDES);
            if (side != null) return base;
            // no world data: a Voxy-style bake, where the snowy marker state stands for "snow on top"
            if (sides == null) return state != null && VoxySnow.isMarker(state) ? withVoxySnow(base) : base;
            if (sides < 0) return base;
            List<BakedQuad> out = new ArrayList<>(base.size() * 2 + 8);
            out.addAll(base);
            for (BakedQuad q : base) {
                for (BakedQuad o : CACHE.computeIfAbsent(q, LeafSnowDrip::overlay)) out.add(o);
            }
            for (Direction d : Direction.Plane.HORIZONTAL)
                if ((sides & (1 << d.get2DDataValue())) != 0) out.addAll(quads.get(d));
            return out;
        }
    }

    /** Grass, ferns and bushes: snow caps when out under the sky in a snowy biome. */
    static final class Plant extends BakedModelWrapper<BakedModel> {
        Plant(BakedModel inner) {
            super(inner);
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            data = super.getModelData(level, pos, state, data);
            boolean snowy = false;
            try {
                snowy = level.getBrightness(LightLayer.SKY, pos) >= 15 && (snowNearby(level, pos, state) || cold(level, pos));
            } catch (RuntimeException ignored) {
                // a level view without biome or light data: leave the plant plain
            }
            return snowy ? data.derive().with(SNOWY, true).build() : data;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType type) {
            List<BakedQuad> base = super.getQuads(state, side, rand, data, type);
            return Boolean.TRUE.equals(data.get(SNOWY)) ? withCaps(base) : base;
        }

        private BakedModel buried;

        /** This plant as Snow! Real Magic draws it inside a snow layer: always capped. */
        BakedModel buried() {
            if (buried == null) buried = new Buried(originalModel);
            return buried;
        }
    }

    static final class Buried extends BakedModelWrapper<BakedModel> {
        Buried(BakedModel inner) {
            super(inner);
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
            return withCaps(super.getQuads(state, side, rand));
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType type) {
            return withCaps(super.getQuads(state, side, rand, data, type));
        }
    }

    /** Called from the Snow! Real Magic mixin with the model it is about to draw for a buried block. */
    public static BakedModel buriedModel(BakedModel m) {
        return m instanceof Plant p ? p.buried() : m;
    }

    static List<BakedQuad> withCaps(List<BakedQuad> base) {
        if (base.isEmpty()) return base;
        List<BakedQuad> out = null;
        for (BakedQuad q : base) {
            BakedQuad[] o = CACHE.computeIfAbsent(q, LeafSnowDrip::overlay);
            if (o.length == 0) continue;
            if (out == null) { out = new ArrayList<>(base.size() * 2); out.addAll(base); }
            for (BakedQuad x : o) out.add(x);
        }
        return out == null ? base : out;
    }

    static List<BakedQuad> withVoxySnow(List<BakedQuad> base) {
        List<BakedQuad> out = new ArrayList<>(base.size() * 2 + 8);
        out.addAll(base);
        for (BakedQuad q : base) for (BakedQuad o : CACHE.computeIfAbsent(q, LeafSnowDrip::overlay)) out.add(o);
        out.addAll(VOXY_SIDES);
        return out;
    }

    /** Copy of a foliage quad with its snow texture, lifted a hair off the face. */
    static BakedQuad[] overlay(BakedQuad q) {
        TextureAtlasSprite src = q.getSprite();
        TextureAtlasSprite[] o = src == null ? null : OVERLAYS.get(src.contents().name());
        Direction dir = q.getDirection();
        if (o == null || dir == Direction.DOWN) return NONE;
        TextureAtlasSprite dst = dir == Direction.UP ? o[1] : o[0];
        int[] v = q.getVertices().clone();
        int st = IQuadTransformer.STRIDE, p = IQuadTransformer.POSITION, uv = IQuadTransformer.UV0;
        float[][] pos = new float[4][3];
        for (int i = 0; i < 4; i++)
            for (int k = 0; k < 3; k++) pos[i][k] = Float.intBitsToFloat(v[i * st + p + k]);
        // plane normal, pointed the same way as the face
        float ax = pos[1][0] - pos[0][0], ay = pos[1][1] - pos[0][1], az = pos[1][2] - pos[0][2];
        float bx = pos[2][0] - pos[0][0], by = pos[2][1] - pos[0][1], bz = pos[2][2] - pos[0][2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6f) return NONE;
        if (nx * dir.getStepX() + ny * dir.getStepY() + nz * dir.getStepZ() < 0) len = -len;
        float e = 0.002f / len;
        for (int i = 0; i < 4; i++) {
            int b = i * st;
            v[b + p] = Float.floatToRawIntBits(pos[i][0] + nx * e);
            v[b + p + 1] = Float.floatToRawIntBits(pos[i][1] + ny * e);
            v[b + p + 2] = Float.floatToRawIntBits(pos[i][2] + nz * e);
            v[b + IQuadTransformer.COLOR] = -1;
            float u = src.getUOffset(Float.intBitsToFloat(v[b + uv]));
            float w = src.getVOffset(Float.intBitsToFloat(v[b + uv + 1]));
            v[b + uv] = Float.floatToRawIntBits(dst.getU(u));
            v[b + uv + 1] = Float.floatToRawIntBits(dst.getV(w));
        }
        return new BakedQuad[]{new BakedQuad(v, -1, dir, dst, q.isShade(), q.hasAmbientOcclusion())};
    }
}
