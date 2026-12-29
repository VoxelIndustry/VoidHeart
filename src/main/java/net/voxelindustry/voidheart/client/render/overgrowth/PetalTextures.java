package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.invasion.overgrowth.KindTally;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The textures of a Monstrance's petals, each painted the first time it is drawn out of whatever the creature it stands for is drawn with, any mod's. Kept
 * until resources are loaded again, or until too many others were drawn since. Only touched by the render thread.
 */
final class PetalTextures
{
    /** How many are kept, a slot each: a render type is kept for good for every texture named. */
    private static final int SLOTS = 176;
    /** An id nothing in a world has, for one made only to ask what it is drawn with. */
    private static final int NOWHERE = -20_427;
    /** Whose own skin isn't what it is known by. */
    private static final Map<String, Identifier> OTHERWISE = Map.of("minecraft:sheep", Identifier.withDefaultNamespace("textures/entity/sheep/sheep_wool.png"));
    private static final int[][] NOTHING = { { 0xFF7A1830 } };

    /** @param petal null for a pale wing */
    private record Key(KindTally.@Nullable Petal petal, PetalPaint.Cut cut, int half, int length, int seed, int dull)
    {
    }

    private static final LinkedHashMap<Key, Integer> PAINTED = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<KindTally.Petal, int[][]> HIDES = new HashMap<>();

    private PetalTextures()
    {
    }

    static void register()
    {
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.fromNamespaceAndPath(MODID, "monstrance_petals"),
                (ResourceManagerReloadListener) resources ->
                {
                    PAINTED.clear();
                    HIDES.clear();
                });
    }

    /** @param dull how much of its colour is gone, in {@link PetalPaint#DULLED} steps */
    static RenderType of(Level level, KindTally.Petal petal, int half, int length, int seed, int dull)
    {
        return of(level, petal, PetalPaint.Cut.PETAL, half, length, seed, dull);
    }

    /** A Suitor's wing, pale with nothing to take the looks of. */
    static RenderType wing(Level level, KindTally.@Nullable Petal petal, int half, int length, int seed)
    {
        return of(level, petal, PetalPaint.Cut.WING, half, length, seed, 0);
    }

    /** A piece of a Nuncio's robe. */
    static RenderType robe(Level level, String kind, int half, int length, int seed)
    {
        return of(level, new KindTally.Petal(List.of(kind), false), PetalPaint.Cut.ROBE, half, length, seed, 0);
    }

    /** A petal of a daughter garden, pale until it has a kind to take the looks of. */
    static RenderType scale(Level level, KindTally.@Nullable Petal petal, int half, int length, int seed)
    {
        return of(level, petal, PetalPaint.Cut.SCALE, half, length, seed, 0);
    }

    /** What the shell of an egg off its halo is tiled with, {@link PetalPaint#SHELL} pixels a side. */
    static RenderType shell(Level level, String kind)
    {
        return of(level, new KindTally.Petal(List.of(kind), false), PetalPaint.Cut.SHELL, PetalPaint.SHELL / 2, PetalPaint.SHELL, 0, 0);
    }

    private static RenderType of(Level level, KindTally.@Nullable Petal petal, PetalPaint.Cut cut, int half, int length, int seed, int dull)
    {
        var key = new Key(petal, cut, half, length, seed, dull);
        var slot = PAINTED.get(key);
        if (slot == null)
        {
            slot = PAINTED.size() < SLOTS ? Integer.valueOf(PAINTED.size()) : PAINTED.pollFirstEntry().getValue();
            var painted = PetalPaint.paint(petal == null ? PetalPaint.pale() : HIDES.computeIfAbsent(petal, missing -> hide(level, missing)), cut, half, length, seed, dull);
            var image = new NativeImage(half * 2, length, false);
            for (int y = 0; y < length; y++)
                for (int x = 0; x < half * 2; x++)
                    image.setPixel(x, y, painted[y][x]);
            Minecraft.getInstance().getTextureManager().register(id(slot), new DynamicTexture(() -> "Monstrance petal", image));
            PAINTED.put(key, slot);
        }
        // A wing is lit alike on both sides, which only a type that leaves its normals be can do
        return cut == PetalPaint.Cut.WING ? RenderTypes.itemCutout(id(slot)) : RenderTypes.entityCutout(id(slot));
    }

    private static Identifier id(int slot)
    {
        return Identifier.fromNamespaceAndPath(MODID, "dynamic/monstrance_petal_" + slot);
    }

    /** Any mod's creature or plant can land here, and one that can't be made out costs a petal's hide, not the game. */
    private static int[][] hide(Level level, KindTally.Petal petal)
    {
        try
        {
            if (petal.plant())
                return PetalPaint.plants(petal.kinds().stream().map(PetalTextures::plant).toList());
            var skin = skin(level, petal.kinds().getFirst());
            return skin == null ? NOTHING : PetalPaint.hide(read(skin));
        }
        catch (RuntimeException | IOException exception)
        {
            VoidHeart.LOGGER.log(java.util.logging.Level.WARNING, "No hide for a petal of " + petal.kinds(), exception);
            return NOTHING;
        }
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static Identifier skin(Level level, String kind)
    {
        var otherwise = OTHERWISE.get(kind);
        if (otherwise != null)
            return otherwise;
        var type = (EntityType<?>) BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(kind)).orElse(null);
        if (type == null || !(type.create(level, EntitySpawnReason.LOAD) instanceof LivingEntity creature))
            return null;
        creature.setId(NOWHERE);
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(creature) instanceof LivingEntityRenderer renderer))
            return null;
        return renderer.getTextureLocation((LivingEntityRenderState) renderer.createRenderState(creature, 0));
    }

    private static int[][] read(Identifier texture) throws IOException
    {
        try (var stream = Minecraft.getInstance().getResourceManager().open(texture); var image = NativeImage.read(stream))
        {
            return pixels(image, image.getHeight());
        }
    }

    private static int[][] plant(String kind)
    {
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(kind));
        var sprite = Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(block.defaultBlockState()).sprite().contents();
        return pixels(sprite.originalImage, sprite.height());
    }

    private static int[][] pixels(NativeImage image, int tall)
    {
        var pixels = new int[tall][image.getWidth()];
        for (int y = 0; y < tall; y++)
            for (int x = 0; x < image.getWidth(); x++)
                pixels[y][x] = image.getPixel(x, y);
        return pixels;
    }
}
