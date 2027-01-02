package net.voxelindustry.voidheart.common.content.conquest.haul;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.voxelindustry.voidheart.VoidHeart;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.stream.DoubleStream;

/** Cuts Firstlight's model out of its texture, a pixel deep as vanilla's own flat items are, but for {@code SelfLitItemModel} to light. */
public final class HaulDatagen
{
    private static final String TEXTURE = "/assets/voidheart/textures/item/firstlight.png";
    private static final double BACK = 7.5, FRONT = 8.5;
    private static final int    SIDE = 16, GLOWS = 15;

    private HaulDatagen()
    {
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        var model = ModelLocationUtils.getModelLocation(HaulContent.FIRSTLIGHT);
        generators.modelOutput.accept(model, HaulDatagen::pane);
        generators.itemModelOutput.accept(HaulContent.FIRSTLIGHT, ItemModelUtils.plainModel(model));
    }

    private static JsonObject pane()
    {
        var picture = picture();
        var elements = new JsonArray();
        for (int row = 0; row < SIDE; row++)
            for (int from = 0; from < SIDE; from++)
            {
                int to = from;
                while (to < SIDE && picture.getRGB(to, row) >>> 24 != 0)
                    to++;
                if (to > from)
                    elements.add(run(from, to, row));
                from = to;
            }
        var textures = new JsonObject();
        textures.addProperty("layer0", VoidHeart.MODID + ":item/firstlight");
        textures.addProperty("particle", VoidHeart.MODID + ":item/firstlight");
        var display = new JsonObject();
        display.add("ground", placed(null, new double[] { 0, 2, 0 }, 0.5));
        display.add("head", placed(new double[] { 0, 180, 0 }, new double[] { 0, 13, 7 }, 1));
        display.add("thirdperson_righthand", placed(null, new double[] { 0, 3, 1 }, 0.55));
        display.add("firstperson_righthand", placed(new double[] { 0, -90, 25 }, new double[] { 1.13, 3.6, 1.13 }, 0.5));
        display.add("fixed", placed(new double[] { 0, 180, 0 }, null, 1));
        var model = new JsonObject();
        model.addProperty("gui_light", "front");
        model.add("textures", textures);
        model.add("elements", elements);
        model.add("display", display);
        return model;
    }

    private static BufferedImage picture()
    {
        try (var file = HaulDatagen.class.getResourceAsStream(TEXTURE))
        {
            return ImageIO.read(file);
        }
        catch (IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /** Pixels side by side in one row, each of its faces showing them. */
    private static JsonObject run(int from, int to, int row)
    {
        var faces = new JsonObject();
        faces.add("south", face(from, row, to, row + 1));
        faces.add("north", face(to, row, from, row + 1));
        faces.add("up", face(from, row, to, row + 1));
        faces.add("down", face(from, row, to, row + 1));
        faces.add("west", face(from, row, from + 1, row + 1));
        faces.add("east", face(to - 1, row, to, row + 1));
        var element = new JsonObject();
        element.add("from", list(from, SIDE - row - 1, BACK));
        element.add("to", list(to, SIDE - row, FRONT));
        element.addProperty("light_emission", GLOWS);
        element.add("faces", faces);
        return element;
    }

    private static JsonObject face(double left, double top, double right, double bottom)
    {
        var face = new JsonObject();
        face.addProperty("texture", "#layer0");
        face.add("uv", list(left, top, right, bottom));
        return face;
    }

    private static JsonObject placed(double[] rotation, double[] translation, double scale)
    {
        var placed = new JsonObject();
        if (rotation != null)
            placed.add("rotation", list(rotation));
        if (translation != null)
            placed.add("translation", list(translation));
        placed.add("scale", list(scale, scale, scale));
        return placed;
    }

    private static JsonArray list(double... values)
    {
        var list = new JsonArray();
        DoubleStream.of(values).forEach(list::add);
        return list;
    }
}
