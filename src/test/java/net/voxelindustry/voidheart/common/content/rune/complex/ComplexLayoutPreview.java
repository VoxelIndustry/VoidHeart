package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.SlateSize.GREATER;
import static net.voxelindustry.voidheart.common.content.rune.SlateSize.LESSER;

/**
 * Draws complexes laid in a pit, unfolded like a box: the floor in the middle and each wall laid flat beside the edge it rises from. Nodes are numbered, lines
 * drawn in violet, and the chosen face ringed in white; a refused layout shows what fit in red. Run with {@code DUNGEON_PREVIEW=true}, images go to
 * build/complex-preview.
 */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class ComplexLayoutPreview
{
    private static final File FOLDER = new File("build/complex-preview");
    private static final int  CELL   = 28;

    private record Scene(String name, int width, int depth, int deep, ComplexGraph graph, RuneFace start)
    {
    }

    @Test
    void draw() throws IOException
    {
        FOLDER.mkdirs();
        var edges = List.of(new ComplexGraph.Edge(0, 1), new ComplexGraph.Edge(0, 2), new ComplexGraph.Edge(0, 3),
                new ComplexGraph.Edge(1, 4), new ComplexGraph.Edge(2, 4), new ComplexGraph.Edge(3, 4));
        var scenes = List.of(
                new Scene("open-floor", 13, 13, 0, ComplexGraph.chain(LESSER, GREATER, LESSER, LESSER, GREATER, LESSER), RuneFace.of(6, 0, 6, Direction.UP)),
                new Scene("small-pit-chain", 3, 3, 3, ComplexGraph.chain(sizes(14)), RuneFace.of(1, 0, 1, Direction.UP)),
                new Scene("pit-branching", 6, 6, 4, new ComplexGraph(List.of(GREATER, LESSER, LESSER, LESSER, GREATER), edges), RuneFace.of(2, 0, 2, Direction.UP)),
                new Scene("from-a-wall", 4, 4, 3, ComplexGraph.chain(GREATER, LESSER, LESSER, GREATER, LESSER, LESSER), RuneFace.of(1, 2, -1, Direction.SOUTH)),
                new Scene("too-small", 2, 2, 2, ComplexGraph.chain(sizes(9)), RuneFace.of(0, 0, 0, Direction.UP)));
        for (var scene : scenes)
        {
            var solid = scene.deep() == 0 ? ComplexWorlds.floor(scene.width(), scene.depth()) : ComplexWorlds.pit(scene.width(), scene.depth(), scene.deep());
            var surface = ComplexWorlds.surface(solid);
            var layout = ComplexLayout.solve(scene.graph(), surface, scene.start());
            ImageIO.write(draw(scene, surface, layout), "png", new File(FOLDER, scene.name() + ".png"));
            System.out.println(scene.name() + ": " + (layout.complete() ? "laid" : layout.refusal() + " at " + layout.stuck()));
        }
    }

    private static SlateSize[] sizes(int count)
    {
        var sizes = new SlateSize[count];
        java.util.Arrays.fill(sizes, LESSER);
        return sizes;
    }

    private static BufferedImage draw(Scene scene, FaceSurface surface, ComplexLayout layout)
    {
        int h = scene.deep();
        int columns = scene.width() + 2 * h + 2;
        int rows = scene.depth() + 2 * h + 2;
        var image = new BufferedImage(columns * CELL, rows * CELL + CELL, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x0B0910));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());

        for (var face : surface.faces())
        {
            var at = net(scene, face);
            if (at == null)
                continue;
            g.setColor(new Color(face.facing() == Direction.UP ? 0x575060 : 0x2A2630));
            g.fillRect(at.x * CELL + 1, at.y * CELL + 1, CELL - 2, CELL - 2);
        }

        g.setStroke(new BasicStroke(3));
        g.setColor(new Color(0xA060F0));
        var graph = scene.graph();
        for (int edge = 0; edge < layout.lines().size(); edge++)
        {
            var from = layout.nodes().get(graph.edges().get(edge).from());
            var to = layout.nodes().get(graph.edges().get(edge).to());
            Point previous = centre(scene, nearest(scene, from, layout.lines().get(edge).isEmpty() ? to.getFirst() : layout.lines().get(edge).getFirst()));
            for (var face : layout.lines().get(edge))
            {
                var here = centre(scene, face);
                g.drawLine(previous.x, previous.y, here.x, here.y);
                previous = here;
            }
            var end = centre(scene, nearest(scene, to, layout.lines().get(edge).isEmpty() ? from.getFirst() : layout.lines().get(edge).getLast()));
            g.drawLine(previous.x, previous.y, end.x, end.y);
        }

        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        for (int node = 0; node < layout.nodes().size(); node++)
        {
            var faces = layout.nodes().get(node);
            if (faces == null)
                continue;
            g.setColor(layout.complete() ? Color.getHSBColor(node * 0.13F % 1, 0.55F, 0.85F) : new Color(0xC04040));
            for (var face : faces)
            {
                var at = net(scene, face);
                g.fillRect(at.x * CELL + 4, at.y * CELL + 4, CELL - 8, CELL - 8);
            }
            var label = centre(scene, faces.getFirst());
            g.setColor(Color.BLACK);
            g.drawString(String.valueOf(node), label.x - 4, label.y + 5);
        }

        var start = net(scene, scene.start());
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(2));
        g.drawRect(start.x * CELL + 1, start.y * CELL + 1, CELL - 2, CELL - 2);
        g.drawString(scene.name() + ": " + (layout.complete() ? "laid" : layout.refusal() + " at " + layout.stuck()), 4, rows * CELL + CELL - 8);
        g.dispose();
        return image;
    }

    private static RuneFace nearest(Scene scene, List<RuneFace> node, RuneFace to)
    {
        var target = centre(scene, to);
        RuneFace best = node.getFirst();
        for (var face : node)
            if (centre(scene, face).distanceSq(target) < centre(scene, best).distanceSq(target))
                best = face;
        return best;
    }

    private static Point centre(Scene scene, RuneFace face)
    {
        var at = net(scene, face);
        return new Point(at.x * CELL + CELL / 2, at.y * CELL + CELL / 2);
    }

    /** Where a face lands on the unfolded box, or null for faces it doesn't show, such as the outer rim. */
    private static Point net(Scene scene, RuneFace face)
    {
        int h = scene.deep() + 1;
        var block = face.block();
        int x = block.getX();
        int y = block.getY();
        int z = block.getZ();
        return switch (face.facing())
        {
            case UP -> y == 0 ? new Point(x + h, z + h) : null;
            case SOUTH -> z == -1 && y > 0 ? new Point(x + h, h - y) : null;
            case NORTH -> z == scene.depth() && y > 0 ? new Point(x + h, h + scene.depth() + y - 1) : null;
            case EAST -> x == -1 && y > 0 ? new Point(h - y, z + h) : null;
            case WEST -> x == scene.width() && y > 0 ? new Point(h + scene.width() + y - 1, z + h) : null;
            default -> null;
        };
    }
}
