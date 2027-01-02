package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.abomination.PartsGrown;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** What stands proud of a die's face round the hollow a design's blank body is pressed in, cut to that body's own outline from the side. Pure and unit tested. */
record Mould(List<Block> proud)
{
    /** In pixels across the die from the west and up it. */
    record Block(int x0, int y0, int x1, int y1)
    {
    }

    static final int CELL = 2;
    static final int WIDE = (StationGeometry.DIE_X1 - StationGeometry.DIE_X0) / CELL, TALL = StationGeometry.DIE_TALL / CELL;

    static Mould of(AbominationDesign design, boolean east)
    {
        return new Mould(merged(hollow(design, east)));
    }

    /** Which cells of the die a body hung before it covers, never those at its rim. */
    static boolean[][] hollow(AbominationDesign design, boolean east)
    {
        var shape = HungShape.of(design);
        var hollow = new boolean[TALL][WIDE];
        var places = new HashMap<String, Matrix4f>();
        var hung = station(shape, east);
        for (var bone : PartsGrown.with(design, List.of()).bones())
        {
            var place = HungShape.place(bone, bone.parent() == null ? new Matrix4f() : places.get(bone.parent()));
            places.put(bone.name(), place);
            for (var cube : bone.cubes())
                for (float x = 0; x <= cube.width(); x += step(cube.width()))
                    for (float y = 0; y <= cube.height(); y += step(cube.height()))
                        for (float z = 0; z <= cube.depth(); z += step(cube.depth()))
                        {
                            var at = hung.transformPosition(HungShape.stood(place.transformPosition(cube.x() + x, cube.y() + y, cube.z() + z, new Vector3f())));
                            int column = Mth.floor((at.x * 16 + 24 - StationGeometry.DIE_X0) / CELL), row = Mth.floor((at.y * 16 - StationGeometry.DIE_LOW) / CELL);
                            if (column > 0 && column < WIDE - 1 && row > 0 && row < TALL - 1)
                                hollow[row][column] = true;
                        }
        }
        return hollow;
    }

    /** From looking north under the middle of a body to the floor of the station it hangs in, the way the chain goes through it. */
    static Matrix4f station(HungShape shape, boolean east)
    {
        return new Matrix4f().translate(0, shape.feet(), 0).rotateY((east ? -Mth.HALF_PI : Mth.HALF_PI) + (shape.upright() ? -Mth.HALF_PI : 0));
    }

    private static float step(float side)
    {
        return Math.max(0.5F, side / Math.max(1, Mth.ceil(side)));
    }

    private static List<Block> merged(boolean[][] hollow)
    {
        var blocks = new ArrayList<Block>();
        var taken = new boolean[TALL][WIDE];
        for (int row = 0; row < TALL; row++)
            for (int column = 0; column < WIDE; column++)
            {
                if (hollow[row][column] || taken[row][column])
                    continue;
                int right = column;
                while (right < WIDE && !hollow[row][right] && !taken[row][right])
                    right++;
                int top = row + 1;
                while (top < TALL && clear(hollow[top], taken[top], column, right))
                    top++;
                for (int y = row; y < top; y++)
                    for (int x = column; x < right; x++)
                        taken[y][x] = true;
                blocks.add(new Block(column * CELL, row * CELL, right * CELL, top * CELL));
            }
        return List.copyOf(blocks);
    }

    private static boolean clear(boolean[] hollow, boolean[] taken, int from, int to)
    {
        for (int x = from; x < to; x++)
            if (hollow[x] || taken[x])
                return false;
        return true;
    }
}
