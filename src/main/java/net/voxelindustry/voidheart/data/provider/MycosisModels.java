package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.voxelindustry.voidheart.common.content.mycosis.EmberMyceliumBlock;
import net.voxelindustry.voidheart.common.content.mycosis.MycosisContent;
import net.voxelindustry.voidheart.common.content.mycosis.PuffballCycle;
import net.voxelindustry.voidheart.common.content.mycosis.SporePuffballBlock;

import java.util.ArrayList;
import java.util.List;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Mycosis Hell's hazards, drawn by {@code .claude/tools/mycosis_hazards.lua}: ember mycelium in each of its phases, its top turned four ways at random
 * so a patch's veins never line up, and the spore puffball at each stage of its growth, swollen, and burst. The puffball's boxes match the shapes
 * {@link SporePuffballBlock} gives it.
 */
final class MycosisModels
{
    private static final String BLOCKS = MODID + ":block/";
    private static final String[] SIDES = { "north", "south", "east", "west", "up", "down" };

    private MycosisModels()
    {
    }

    /** One box, its sides showing one texture and its top and bottom another. */
    private record Box(float x0, float y0, float z0, float x1, float y1, float z1, String side, String top)
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        emberMycelium(generator);
        sporePuffball(generator);
    }

    private static Material texture(String name)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + name));
    }

    private static void emberMycelium(BlockModelGenerators generator)
    {
        var block = MycosisContent.EMBER_MYCELIUM;
        var models = new java.util.EnumMap<EmberMyceliumBlock.Phase, Identifier>(EmberMyceliumBlock.Phase.class);
        for (var phase : EmberMyceliumBlock.Phase.values())
        {
            String suffix = phase == EmberMyceliumBlock.Phase.DORMANT ? "" : "_" + phase.getSerializedName();
            var textures = new TextureMapping()
                    .put(TextureSlot.TOP, texture("ember_mycelium_top" + suffix))
                    .put(TextureSlot.SIDE, texture(phase == EmberMyceliumBlock.Phase.ASH ? "ember_mycelium_side_ash" : "ember_mycelium_side"))
                    .put(TextureSlot.BOTTOM, new Material(Identifier.withDefaultNamespace("block/netherrack")));
            models.put(phase, suffix.isEmpty()
                    ? ModelTemplates.CUBE_BOTTOM_TOP.create(block, textures, generator.modelOutput)
                    : ModelTemplates.CUBE_BOTTOM_TOP.createWithSuffix(block, suffix, textures, generator.modelOutput));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(EmberMyceliumBlock.PHASE).generate(phase -> turned(models.get(phase)))));
        generator.registerSimpleItemModel(block, models.get(EmberMyceliumBlock.Phase.DORMANT));
    }

    private static void sporePuffball(BlockModelGenerators generator)
    {
        var block = MycosisContent.SPORE_PUFFBALL;
        String skin = "spore_puffball", crown = "spore_puffball_top";
        var spent = puffball(generator, "_spent", List.of(new Box(5, 0, 5, 11, 2, 11, "spore_puffball_spent", "spore_puffball_spent_top")));
        var small = puffball(generator, "_small", List.of(new Box(6, 0, 6, 10, 4, 10, skin, crown)));
        var half = puffball(generator, "_half", List.of(new Box(5, 0, 5, 11, 6, 11, skin, crown), new Box(6, 6, 6, 10, 7, 10, skin, crown)));
        var ripe = puffball(generator, "", List.of(new Box(5, 0, 5, 11, 1, 11, skin, skin), new Box(4, 1, 4, 12, 8, 12, skin, crown),
                new Box(5, 8, 5, 11, 9, 11, skin, crown)));
        var swollen = puffball(generator, "_swollen", List.of(new Box(4, 0, 4, 12, 1, 12, skin, skin), new Box(3, 1, 3, 13, 9, 13, skin, crown),
                new Box(4, 9, 4, 12, 10, 12, skin, crown)));
        Identifier[] byGrowth = { spent, small, half, ripe };

        var dispatch = PropertyDispatch.initial(SporePuffballBlock.GROWTH, SporePuffballBlock.SWELLING, SporePuffballBlock.CLOUD);
        for (int growth = PuffballCycle.SPENT; growth <= PuffballCycle.RIPE; growth++)
        {
            for (boolean swelling : new boolean[] { false, true })
            {
                for (boolean cloud : new boolean[] { false, true })
                    dispatch.select(growth, swelling, cloud, plainVariant(swelling ? swollen : byGrowth[growth]));
            }
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, ripe);
    }

    private static Identifier puffball(BlockModelGenerators generator, String suffix, List<Box> boxes)
    {
        var id = ModelLocationUtils.getModelLocation(MycosisContent.SPORE_PUFFBALL, suffix);
        generator.modelOutput.accept(id, () -> model(boxes));
        return id;
    }

    /** A model of boxes, each side showing the part of its texture where the box stands in the block. */
    private static JsonObject model(List<Box> boxes)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", BLOCKS + boxes.getFirst().side());
        var elements = new JsonArray();
        for (var box : boxes)
        {
            var faces = new JsonObject();
            for (int side = 0; side < SIDES.length; side++)
            {
                var name = side >= 4 ? box.top() : box.side();
                textures.addProperty(name, BLOCKS + name);
                var face = new JsonObject();
                face.addProperty("texture", "#" + name);
                faces.add(SIDES[side], face);
            }
            var element = new JsonObject();
            element.add("from", array(box.x0(), box.y0(), box.z0()));
            element.add("to", array(box.x1(), box.y1(), box.z1()));
            element.add("faces", faces);
            elements.add(element);
        }
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonArray array(float... values)
    {
        var array = new JsonArray();
        for (float value : values)
            array.add(value);
        return array;
    }

    /** Each model turned each of four ways, all as likely, the same choices in every phase so a cell keeps its turn as it burns. */
    private static MultiVariant turned(Identifier model)
    {
        var turns = new VariantMutator[] { variant -> variant, BlockModelGenerators.Y_ROT_90, BlockModelGenerators.Y_ROT_180, BlockModelGenerators.Y_ROT_270 };
        var variants = new ArrayList<Weighted<Variant>>();
        for (var turn : turns)
            variants.add(new Weighted<>(turn.apply(new Variant(model)), 1));
        return new MultiVariant(WeightedList.of(variants));
    }
}
