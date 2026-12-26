package net.voxelindustry.voidheart.common.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPropBox;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Shapes that follow a block's model box by box. Gaps too narrow to aim through are closed and trim half a pixel proud is left out, so a grate or a row of
 * candles reads as one thing. Whatever a model holds outside its own block is left out too.
 */
public final class FittedShape
{
    /** Cells to a pixel, since many models place their boxes on half pixels. */
    private static final int CELLS = 2;
    private static final int SIZE  = 16 * CELLS;
    private static final int GAP   = 2 * CELLS;

    private static final String MODELS = "/assets/voidheart/models/block/";

    private final BitSet filled = new BitSet(SIZE * SIZE * SIZE);

    private FittedShape()
    {
    }

    public static VoxelShape of(List<UnderwayPropBox> boxes)
    {
        var shape = new FittedShape();
        for (var box : boxes)
            shape.fill(new double[] { box.x0(), box.y0(), box.z0() }, new double[] { box.x1(), box.y1(), box.z1() });
        return shape.build();
    }

    /**
     * Reads the model from the mod's own jar, which a server has too. Only for models written by hand: the generated ones aren't there while datagen runs.
     *
     * @param models files of models/block drawn together
     */
    public static VoxelShape ofModel(String... models)
    {
        var shape = new FittedShape();
        for (var model : models)
        {
            for (var element : elements(model))
            {
                var box = element.getAsJsonObject();
                double[] from = corner(box.getAsJsonArray("from"));
                double[] to = corner(box.getAsJsonArray("to"));
                if (box.has("rotation") && !turns(box.getAsJsonObject("rotation")).isEmpty())
                    shape.fillTurned(from, to, box.getAsJsonObject("rotation"));
                else
                    shape.fill(from, to);
            }
        }
        return shape.build();
    }

    private static JsonArray elements(String model)
    {
        try (var stream = FittedShape.class.getResourceAsStream(MODELS + model + ".json"))
        {
            if (stream == null)
                throw new IllegalArgumentException("No block model named " + model);
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            if (json.has("elements"))
                return json.getAsJsonArray("elements");
            return elements(json.get("parent").getAsString().replace("voidheart:block/", ""));
        } catch (IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    private static double[] corner(JsonArray corner)
    {
        return new double[] { corner.get(0).getAsDouble(), corner.get(1).getAsDouble(), corner.get(2).getAsDouble() };
    }

    private void fill(double[] from, double[] to)
    {
        int[] low = new int[3];
        int[] high = new int[3];
        for (int axis = 0; axis < 3; axis++)
        {
            low[axis] = (int) Math.round(Math.min(from[axis], to[axis]) * CELLS);
            high[axis] = (int) Math.round(Math.max(from[axis], to[axis]) * CELLS);
            // A flat sheet still needs a pixel of depth to aim at, but one past the block's far side stays out of it
            if (high[axis] - low[axis] < CELLS && low[axis] <= SIZE)
            {
                low[axis] = Math.min(low[axis], SIZE - CELLS);
                high[axis] = low[axis] + CELLS;
            }
        }
        fill(low, high, true);
    }

    private void fill(int[] low, int[] high, boolean value)
    {
        for (int x = Math.max(0, low[0]); x < Math.min(SIZE, high[0]); x++)
        {
            for (int y = Math.max(0, low[1]); y < Math.min(SIZE, high[1]); y++)
            {
                int from = Math.max(0, low[2]);
                int to = Math.min(SIZE, high[2]);
                if (from < to)
                    filled.set(index(x, y, from), index(x, y, to - 1) + 1, value);
            }
        }
    }

    /** One turn about an axis, in radians. */
    private record Turn(int axis, double angle) {}

    private static List<Turn> turns(JsonObject rotation)
    {
        var turns = new ArrayList<Turn>();
        if (rotation.has("axis"))
            turns.add(new Turn("xyz".indexOf(rotation.get("axis").getAsString()), Math.toRadians(rotation.get("angle").getAsDouble())));
        else
        {
            for (int axis = 0; axis < 3; axis++)
            {
                var name = "xyz".substring(axis, axis + 1);
                if (rotation.has(name))
                    turns.add(new Turn(axis, Math.toRadians(rotation.get(name).getAsDouble())));
            }
        }
        turns.removeIf(turn -> turn.angle() == 0);
        return turns;
    }

    /** Fills whole pixels whose middle lies in a turned box, thickened where the box is thinner than one. */
    private void fillTurned(double[] from, double[] to, JsonObject rotation)
    {
        var turns = turns(rotation);
        double[] origin = corner(rotation.getAsJsonArray("origin"));
        for (int x = 0; x < 16; x++)
        {
            for (int y = 0; y < 16; y++)
            {
                for (int z = 0; z < 16; z++)
                {
                    double[] point = { x + 0.5 - origin[0], y + 0.5 - origin[1], z + 0.5 - origin[2] };
                    for (int turn = turns.size() - 1; turn >= 0; turn--)
                        turnBack(point, turns.get(turn));
                    boolean inside = true;
                    for (int axis = 0; axis < 3 && inside; axis++)
                    {
                        double low = Math.min(from[axis], to[axis]) - origin[axis];
                        double high = Math.max(from[axis], to[axis]) - origin[axis];
                        double thicken = Math.max(0, (1 - (high - low)) / 2);
                        inside = point[axis] >= low - thicken - 1.0E-6 && point[axis] <= high + thicken + 1.0E-6;
                    }
                    if (inside)
                        fill(new int[] { x * CELLS, y * CELLS, z * CELLS }, new int[] { (x + 1) * CELLS, (y + 1) * CELLS, (z + 1) * CELLS }, true);
                }
            }
        }
    }

    private static void turnBack(double[] point, Turn turn)
    {
        int first = (turn.axis() + 1) % 3;
        int second = (turn.axis() + 2) % 3;
        double cos = Math.cos(turn.angle());
        double sin = Math.sin(turn.angle());
        double along = point[first] * cos + point[second] * sin;
        point[second] = point[second] * cos - point[first] * sin;
        point[first] = along;
    }

    private VoxelShape build()
    {
        closeGaps();
        dropTrim();
        var shape = Shapes.empty();
        for (int cell = filled.nextSetBit(0); cell >= 0; cell = filled.nextSetBit(0))
        {
            int[] low = { cell / (SIZE * SIZE), cell / SIZE % SIZE, cell % SIZE };
            int[] high = { low[0] + 1, low[1] + 1, low[2] + 1 };
            for (int axis = 2; axis >= 0; axis--)
            {
                while (high[axis] < SIZE && isLayerFilled(low, high, axis))
                    high[axis]++;
            }
            fill(low, high, false);
            shape = Shapes.joinUnoptimized(shape, Block.box((double) low[0] / CELLS, (double) low[1] / CELLS, (double) low[2] / CELLS,
                    (double) high[0] / CELLS, (double) high[1] / CELLS, (double) high[2] / CELLS), BooleanOp.OR);
        }
        return shape.optimize();
    }

    private boolean isLayerFilled(int[] low, int[] high, int axis)
    {
        int[] from = low.clone();
        int[] to = high.clone();
        from[axis] = high[axis];
        to[axis] = high[axis] + 1;
        for (int x = from[0]; x < to[0]; x++)
        {
            for (int y = from[1]; y < to[1]; y++)
            {
                for (int z = from[2]; z < to[2]; z++)
                {
                    if (!filled.get(index(x, y, z)))
                        return false;
                }
            }
        }
        return true;
    }

    private void closeGaps()
    {
        var model = (BitSet) filled.clone();
        for (int stride : new int[] { SIZE * SIZE, SIZE, 1 })
        {
            for (int start = 0; start < SIZE * SIZE * SIZE; start++)
            {
                // Only the first cell of each line along this axis
                if (start / stride % SIZE != 0)
                    continue;
                int last = -1;
                for (int step = 0; step < SIZE; step++)
                {
                    if (!model.get(start + step * stride))
                        continue;
                    if (last >= 0 && step - last - 1 <= GAP)
                    {
                        for (int between = last + 1; between < step; between++)
                            filled.set(start + between * stride);
                    }
                    last = step;
                }
            }
        }
    }

    /** Keeps the cells some whole pixel cube of filled cells covers. */
    private void dropTrim()
    {
        var kept = new BitSet(filled.size());
        for (int x = 0; x <= SIZE - CELLS; x++)
        {
            for (int y = 0; y <= SIZE - CELLS; y++)
            {
                for (int z = 0; z <= SIZE - CELLS; z++)
                {
                    if (!isCubeFilled(x, y, z))
                        continue;
                    for (int dx = 0; dx < CELLS; dx++)
                    {
                        for (int dy = 0; dy < CELLS; dy++)
                            kept.set(index(x + dx, y + dy, z), index(x + dx, y + dy, z) + CELLS);
                    }
                }
            }
        }
        filled.clear();
        filled.or(kept);
    }

    private boolean isCubeFilled(int x, int y, int z)
    {
        for (int dx = 0; dx < CELLS; dx++)
        {
            for (int dy = 0; dy < CELLS; dy++)
            {
                int start = index(x + dx, y + dy, z);
                if (filled.nextClearBit(start) < start + CELLS)
                    return false;
            }
        }
        return true;
    }

    private static int index(int x, int y, int z)
    {
        return (x * SIZE + y) * SIZE + z;
    }
}
