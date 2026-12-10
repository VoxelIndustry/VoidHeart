package net.voxelindustry.voidheart.common.content.hoard;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.util.Map;
import java.util.function.Function;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The four looks of a hoard block, by {@link CovenantLook}: kept for its placer and unlit or lit, widened and unlit or lit. Each is a full cube; the
 * widened, lit one lays its sigil over it again at full light, so it glows in the dark without lighting what is around it.
 */
public final class CovenantLookModels
{
    /** The looks' texture suffixes. */
    private static final String DIM          = "_dim";
    private static final String COVENANT     = "_covenant";
    private static final String COVENANT_LIT = "_covenant_lit";
    private static final String GLOW         = "_covenant_glow";

    private static final int GLOW_LIGHT = 15;

    private CovenantLookModels()
    {
    }

    /**
     * @param template  the cube the block is
     * @param textures  its textures for a suffix, "" for kept and lit
     * @param faces     each face's texture path for a suffix, with the faces carrying the sigil
     * @param sigiled   the faces whose texture carries the sigil, which glow
     */
    public static void generate(BlockModelGenerators generators, Block block, ModelTemplate template, Function<String, TextureMapping> textures,
                                Function<String, Map<Direction, String>> faces, java.util.Set<Direction> sigiled)
    {
        var lit = template.create(block, textures.apply(""), generators.modelOutput);
        var dim = template.createWithSuffix(block, DIM, textures.apply(DIM), generators.modelOutput);
        var covenant = template.createWithSuffix(block, COVENANT, textures.apply(COVENANT), generators.modelOutput);
        var covenantLit = lit.withSuffix(COVENANT_LIT);
        var litFaces = faces.apply(COVENANT_LIT);
        var glowFaces = faces.apply(GLOW);
        generators.modelOutput.accept(covenantLit, () -> glowing(litFaces, glowFaces, sigiled));

        var dispatch = PropertyDispatch.initial(CovenantLook.COVENANT, CovenantLook.LIT)
                .select(false, false, plainVariant(dim))
                .select(false, true, plainVariant(lit))
                .select(true, false, plainVariant(covenant))
                .select(true, true, plainVariant(covenantLit));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
    }

    private static JsonObject glowing(Map<Direction, String> faces, Map<Direction, String> glows, java.util.Set<Direction> sigiled)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", texture(faces.get(Direction.NORTH)));
        var cube = new JsonObject();
        var cubeFaces = new JsonObject();
        var glow = new JsonObject();
        var glowFaces = new JsonObject();
        for (var side : Direction.values())
        {
            var name = side.getSerializedName();
            textures.addProperty(name, texture(faces.get(side)));
            cubeFaces.add(name, face("#" + name, side));
            if (sigiled.contains(side))
            {
                textures.addProperty("glow_" + name, texture(glows.get(side)));
                glowFaces.add(name, face("#glow_" + name, side));
            }
        }
        cube.add("from", vector(0, 0, 0));
        cube.add("to", vector(16, 16, 16));
        cube.add("faces", cubeFaces);
        glow.add("from", vector(0, 0, 0));
        glow.add("to", vector(16, 16, 16));
        glow.addProperty("shade", false);
        glow.addProperty("light_emission", GLOW_LIGHT);
        glow.add("faces", glowFaces);

        var elements = new JsonArray();
        elements.add(cube);
        elements.add(glow);
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static String texture(String path)
    {
        return path.contains(":") ? path : MODID + ":block/" + path;
    }

    private static JsonObject face(String texture, Direction side)
    {
        var face = new JsonObject();
        face.addProperty("texture", texture);
        face.addProperty("cullface", side.getSerializedName());
        return face;
    }

    private static JsonArray vector(float x, float y, float z)
    {
        var vector = new JsonArray();
        vector.add(x);
        vector.add(y);
        vector.add(z);
        return vector;
    }

    /**
     * @return the faces of a block whose top, sides and bottom take the named textures, the sides and top with the suffix
     */
    public static Map<Direction, String> bottomTop(String side, String top, String bottom, String suffix, boolean suffixTop)
    {
        return Map.of(Direction.NORTH, side + suffix, Direction.SOUTH, side + suffix, Direction.EAST, side + suffix, Direction.WEST, side + suffix,
                Direction.UP, suffixTop ? top + suffix : top, Direction.DOWN, bottom);
    }

    /**
     * @return the faces of a block with one texture all round
     */
    public static Map<Direction, String> all(String texture, String suffix)
    {
        var map = new java.util.EnumMap<Direction, String>(Direction.class);
        for (var side : Direction.values())
            map.put(side, texture + suffix);
        return map;
    }

    public static Identifier block(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, "block/" + path);
    }
}
