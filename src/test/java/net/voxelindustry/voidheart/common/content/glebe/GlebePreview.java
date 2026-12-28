package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.glebe.herbal.GeneSketch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;

/**
 * Draws glebes growing and contesting their ground over many steps, from above, to tune the rules without starting a game. Run with
 * {@code DUNGEON_PREVIEW=true}; each scenario is one strip of frames in build/glebe-preview, with the fill times in summary.txt. A lineage keeps one hue and
 * its sports shift it; sprouts are dim, grown cells brighter and ripe ones full.
 */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class GlebePreview
{
    private static final int SCALE  = 6;
    private static final int MARGIN = 18;

    private static final float[] HUES = { 0.33F, 0.08F, 0.58F, 0.95F, 0.75F, 0.15F };

    private static final File FOLDER = new File("build/glebe-preview");

    private record Scene(GlebeField field, Glebe glebe, List<Integer> lineages, Map<Integer, Genome> founders)
    {
        void found(Glebe.Planting planting)
        {
            lineages.add(planting.lineage());
            founders.put(planting.lineage(), planting.genome());
        }
    }

    @Test
    void drawPaces() throws IOException
    {
        var light = scene(48, 48, glebe -> glebe.plant(GlebeTest.STEADY, at(24, 24)));
        draw("paces-light", light, new int[] { 0, 90, 225, 450, 900 }, 1);
        var heavy = scene(48, 48, glebe -> glebe.plant(GlebeTest.HEAVY_STRAIN, at(24, 24)));
        draw("paces-heavy", heavy, new int[] { 0, 225, 450, 900, 1800 }, 1);
    }

    @Test
    void drawBorders() throws IOException
    {
        var scene = scene(48, 48, glebe ->
        {
            glebe.plant(GlebeTest.YIELDING, at(8, 8));
            glebe.plant(GlebeTest.OVERGROWER, at(40, 8));
            glebe.plant(GlebeTest.HOLDING, at(8, 40));
        });
        draw("borders", scene, new int[] { 60, 150, 400, 1000, 2000 }, 2, step ->
        {
            if (step == 100)
                scene.found(scene.glebe.plant(Genome.BREACH_FLESH, at(40, 40), 2000));
        });
    }

    @Test
    void drawSports() throws IOException
    {
        var wild = GenomeTest.PLAIN.with(Locus.STEADINESS, WILD, true).with(Locus.STEADINESS, WILD, false);
        var scene = scene(64, 64, glebe -> glebe.plant(wild, at(32, 32)));
        draw("sports", scene, new int[] { 150, 400, 800, 1500, 3000 }, 3);
    }

    /** Every gene as the Herbal's pages show it, a row a locus, each over its veiled shape. */
    @Test
    void drawGenes() throws IOException
    {
        int unit = 5;
        int cell = (StrainSketch.SIZE + 2) * unit;
        var image = new BufferedImage(9 * cell, Locus.values().length * 2 * cell, BufferedImage.TYPE_INT_RGB);
        for (var locus : Locus.values())
        {
            var genes = Allele.bred(locus);
            for (int gene = 0; gene < genes.size(); gene++)
            {
                var sketch = GeneSketch.draw(genes.get(gene));
                sketch(image, sketch, gene * cell, locus.ordinal() * 2 * cell, unit);
                sketch(image, GeneSketch.veil(sketch), gene * cell, (locus.ordinal() * 2 + 1) * cell, unit);
            }
        }
        Files.createDirectories(FOLDER.toPath());
        ImageIO.write(image, "png", new File(FOLDER, "genes.png"));
    }

    private static void sketch(BufferedImage image, int[][] pixels, int left, int top, int unit)
    {
        for (int y = 0; y < pixels.length * unit; y++)
            for (int x = 0; x < pixels.length * unit; x++)
                image.setRGB(left + x, top + y, pixels[y / unit][x / unit] == 0 ? 0x0B0810 : pixels[y / unit][x / unit]);
    }

    @Test
    void drawSpreads() throws IOException
    {
        var scene = scene(80, 40, glebe ->
        {
            glebe.plant(Genome.pure(RUNNER, FIXED), at(10, 20));
            glebe.plant(Genome.pure(SPORE, FIXED), at(30, 20));
            glebe.plant(Genome.pure(RHIZOME, FIXED), at(50, 20));
            glebe.plant(Genome.pure(BUD, FIXED), at(70, 20));
        });
        for (int z = 0; z < 40; z++)
        {
            if (z != 20)
                scene.field.salt(20, z);
        }
        scene.field.feed = (position, allele) -> BlockPos.getZ(position) < 32;
        draw("spreads", scene, new int[] { 50, 150, 300, 600 }, 4);
    }

    /** Heads show bright among the grown cells they keep from ripening. Every head strikes once at step 700, and others rise after. */
    @Test
    void drawArmed() throws IOException
    {
        var scene = scene(64, 32, glebe ->
        {
            glebe.plant(Genome.pure(ARMED, THORNED, FIXED), at(16, 16));
            for (int x : new int[] { 40, 47, 54 })
                glebe.plant(Genome.pure(SESSILE, ARMED, THORNED, FIXED), at(x, 16));
        });
        draw("armed", scene, new int[] { 100, 300, 699, 705, 730 }, 5, step ->
        {
            if (step != 700)
                return;
            for (var planting : scene.glebe.plantings())
            {
                for (long head : scene.glebe.heads(planting.id()))
                    scene.glebe.strike(head);
            }
        });
    }

    @Test
    void writeFillTimes() throws IOException
    {
        FOLDER.mkdirs();
        var lines = new ArrayList<String>();
        for (var genome : List.of(GlebeTest.LIGHT_STRAIN, Genome.pure(ESSENCE, THORNED, OVERGROWS), GlebeTest.HEAVY_STRAIN))
        {
            int total = 0;
            for (long seed = 0; seed < 8; seed++)
                total += GlebeTest.stepsToFill(genome, seed);
            int steps = total / 8;
            lines.add("weight %2d, reach %3d: fills in %4d steps, %.1f minutes".formatted(genome.weight(), genome.reach(), steps,
                    steps * GlebeBalance.STEP_TICKS / 20F / 60F));
        }
        Files.write(new File(FOLDER, "summary.txt").toPath(), lines);
    }

    private static Scene scene(int width, int depth, Consumer<Glebe> planting)
    {
        var field = new GlebeField(width, depth);
        var glebe = new Glebe();
        planting.accept(glebe);
        var scene = new Scene(field, glebe, new ArrayList<>(), new HashMap<>());
        for (var planted : glebe.plantings())
            scene.found(planted);
        return scene;
    }

    private static void draw(String name, Scene scene, int[] frames, long seed) throws IOException
    {
        draw(name, scene, frames, seed, step -> {});
    }

    private static void draw(String name, Scene scene, int[] frames, long seed, Consumer<Integer> during) throws IOException
    {
        FOLDER.mkdirs();
        int panelWidth = scene.field.width * SCALE;
        int panelHeight = scene.field.depth * SCALE;
        var image = new BufferedImage(frames.length * (panelWidth + MARGIN) + MARGIN, panelHeight + MARGIN * 2, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x0D0A14));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));

        var random = new SplittableRandom(seed);
        var sports = new Int2IntOpenHashMap();
        int step = 0;
        for (int frame = 0; frame < frames.length; frame++)
        {
            while (step < frames[frame])
            {
                during.accept(step);
                GlebeTest.round(scene.glebe, scene.field, random);
                step++;
            }
            int left = MARGIN + frame * (panelWidth + MARGIN);
            for (int x = 0; x < scene.field.width; x++)
            {
                for (int z = 0; z < scene.field.depth; z++)
                {
                    long position = at(x, z);
                    var cell = scene.glebe.cell(position);
                    Color color;
                    if (scene.field.salted.contains(position))
                        color = new Color(0xD8D4CC);
                    else if (cell == null)
                        color = scene.field.fed(position, LIGHT) ? new Color(0x2A2620) : new Color(0x141210);
                    else
                        color = cellColor(scene, cell, sports);
                    g.setColor(color);
                    g.fillRect(left + x * SCALE, MARGIN + z * SCALE, SCALE, SCALE);
                }
            }
            g.setColor(new Color(0xC8C0D8));
            g.drawString("step " + step + " (" + Math.round(step * GlebeBalance.STEP_TICKS / 20F / 60F) + " min)", left, MARGIN - 5);
        }
        g.dispose();
        ImageIO.write(image, "png", new File(FOLDER, name + ".png"));
    }

    private static Color cellColor(Scene scene, Glebe.Cell cell, Int2IntOpenHashMap sports)
    {
        var planting = scene.glebe.planting(cell.planting());
        int lineage = scene.lineages.indexOf(planting.lineage());
        float hue = HUES[Math.max(0, lineage) % HUES.length];
        if (!sports.containsKey(planting.id()))
            sports.put(planting.id(), sports.size());
        int sport = sports.get(planting.id());
        if (!planting.genome().equals(scene.founders.get(planting.lineage())))
            hue += 0.07F * ((sport % 5) - 2);
        float brightness = switch (cell.stage())
        {
            case SPROUT -> 0.4F;
            case GROWN -> 0.65F;
            case RIPE -> 0.95F;
        };
        return Color.getHSBColor(hue, 0.65F, brightness);
    }
}
