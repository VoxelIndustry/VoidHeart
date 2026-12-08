package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.voxelindustry.voidheart.common.content.foundry.DropPressBlock;
import net.voxelindustry.voidheart.common.content.foundry.FoundryContent;

import java.util.Map;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Foundry's machines, drawn by {@code .claude/tools/foundry_textures.lua}: the drop press's housing, and its hammer and ram as models of their own that
 * the press's renderer moves; the die; and the belt, a pixel short of a block, its running top facing north before it is turned.
 */
final class FoundryModels
{
    private static final String BLOCKS = MODID + ":block/";
    private static final String BASALT = "minecraft:block/smooth_basalt";
    private static final String[] SIDES = { "north", "south", "east", "west", "up", "down" };

    /** The hammer stops this far short of its cell's top, the ram bridging the gap to the housing. */
    private static final int HAMMER_TOP = 14;
    private static final int HAMMER_INSET = 1;
    private static final int RAM_INSET = 5;
    private static final int BELT_HEIGHT = 15;

    private FoundryModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        dropPress(generator);
        pressDie(generator);
        conveyor(generator);
    }

    private static void dropPress(BlockModelGenerators generator)
    {
        var block = FoundryContent.DROP_PRESS;
        var housing = ModelLocationUtils.getModelLocation(block);
        var hammer = ModelLocationUtils.getModelLocation(block, "_hammer");
        var ram = ModelLocationUtils.getModelLocation(block, "_ram");
        generator.modelOutput.accept(housing, () -> model(BLOCKS + "drop_press", element(0, 0, 0, 16, 16, 16, Map.of(
                "north", "drop_press", "south", "drop_press", "east", "drop_press", "west", "drop_press", "up", "drop_press_top", "down", "drop_press_bottom"))));
        generator.modelOutput.accept(hammer, () -> model(BLOCKS + "drop_press_hammer", element(HAMMER_INSET, 0, HAMMER_INSET, 16 - HAMMER_INSET, HAMMER_TOP,
                16 - HAMMER_INSET, Map.of("north", "drop_press_hammer", "south", "drop_press_hammer", "east", "drop_press_hammer", "west", "drop_press_hammer",
                        "up", "drop_press_top", "down", "drop_press_hammer_face"))));
        generator.modelOutput.accept(ram, () -> model(BLOCKS + "drop_press_ram", element(RAM_INSET, 0, RAM_INSET, 16 - RAM_INSET, 16, 16 - RAM_INSET, Map.of(
                "north", "drop_press_ram", "south", "drop_press_ram", "east", "drop_press_ram", "west", "drop_press_ram", "up", "drop_press_ram", "down",
                "drop_press_ram"))));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(DropPressBlock.PART).generate(part -> plainVariant(switch (part)
                {
                    case HOUSING -> housing;
                    case HAMMER -> hammer;
                    case RAM -> ram;
                }))));
        generator.registerSimpleItemModel(block, housing);
    }

    private static void pressDie(BlockModelGenerators generator)
    {
        var block = FoundryContent.PRESS_DIE;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var model = model(BLOCKS + "press_die_side", element(0, 0, 0, 16, 16, 16, Map.of("north", "press_die_side", "south", "press_die_side", "east",
                    "press_die_side", "west", "press_die_side", "up", "press_die", "down", "basalt")));
            model.getAsJsonObject("textures").addProperty("basalt", BASALT);
            return model;
        });
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(id)));
        generator.registerSimpleItemModel(block, id);
    }

    private static void conveyor(BlockModelGenerators generator)
    {
        var block = FoundryContent.CONVEYOR;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var model = model(BLOCKS + "conveyor_side", element(0, 0, 0, 16, BELT_HEIGHT, 16, Map.of("north", "conveyor_side", "south", "conveyor_side", "east",
                    "conveyor_side", "west", "conveyor_side", "up", "conveyor_top", "down", "basalt")));
            model.getAsJsonObject("textures").addProperty("basalt", BASALT);
            return model;
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    /**
     * One box, its top and bottom showing the named texture where the box stands in the block and its sides hanging from the texture's top row. A face on
     * the block's outside culls against its neighbour.
     */
    private static JsonObject element(int x0, int y0, int z0, int x1, int y1, int z1, Map<String, String> textures)
    {
        var faces = new JsonObject();
        for (var side : SIDES)
        {
            var face = new JsonObject();
            face.addProperty("texture", "#" + textures.get(side));
            boolean outside = switch (side)
            {
                case "north" -> z0 == 0;
                case "south" -> z1 == 16;
                case "west" -> x0 == 0;
                case "east" -> x1 == 16;
                case "up" -> y1 == 16;
                default -> y0 == 0;
            };
            if (outside)
                face.addProperty("cullface", side);
            // A short box's sides show the texture from its top row down, so the rail or rim drawn there isn't cut off
            if (!side.equals("up") && !side.equals("down"))
            {
                boolean alongX = side.equals("north") || side.equals("south");
                face.add("uv", array(alongX ? x0 : z0, 0, alongX ? x1 : z1, y1 - y0));
            }
            faces.add(side, face);
        }
        var element = new JsonObject();
        element.add("from", array(x0, y0, z0));
        element.add("to", array(x1, y1, z1));
        element.add("faces", faces);
        element.add("__textures", names(textures));
        return element;
    }

    private static JsonArray names(Map<String, String> textures)
    {
        var names = new JsonArray();
        textures.values().stream().distinct().sorted().forEach(names::add);
        return names;
    }

    private static JsonObject model(String particle, JsonObject element)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", particle);
        for (var name : element.remove("__textures").getAsJsonArray())
        {
            if (!name.getAsString().equals("basalt"))
                textures.addProperty(name.getAsString(), BLOCKS + name.getAsString());
        }
        var elements = new JsonArray();
        elements.add(element);
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonArray array(int... values)
    {
        var array = new JsonArray();
        for (int value : values)
            array.add(value);
        return array;
    }
}
