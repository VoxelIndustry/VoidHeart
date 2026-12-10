package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayList;
import java.util.List;

/**
 * The ridge of living stone the Ingrown raises with its slam. The line is laid toward its foe when the slam starts, so the floor can ripple along it for
 * the {@value #WINDUP} ticks of the tell, then rises a cell every {@value #TICKS_PER_CELL} tick from in front of the Ingrown out to {@value #REACH}
 * blocks, {@value #HEIGHT} high. It runs only over the floor it starts on: a wall, a prop, a stair or a drop ends it. Whatever stands over a cell is
 * thrown up and aside {@value #THROW_LEAD} ticks before it rises, and a cell a creature still stands in stays open. A ridge crumbles after
 * {@value #CRUMBLE_AFTER} ticks.
 * <p>
 * Pure, so the rules are unit tested; {@code content/mob/Ingrown} runs them.
 */
public final class IngrownRidge
{
    public static final int    WINDUP         = 20;
    public static final int    REACH          = 10;
    public static final int    HEIGHT         = 2;
    public static final int    TICKS_PER_CELL = 1;
    public static final int    THROW_LEAD     = 2;
    public static final int    CRUMBLE_AFTER  = 200;
    /** How far from the Ingrown's middle the first cell is, past the front of its slab. */
    public static final double START          = 1.5;
    public static final float  DAMAGE         = 8;
    public static final double THROW_UP       = 0.75;
    public static final double THROW_ASIDE    = 0.5;
    /** Samples per block along the line, enough that no cell it crosses is skipped. */
    private static final int   SAMPLES        = 4;

    /** The blocks around the line, as the world shows them. */
    public interface Ground
    {
        /** Whether the block has a full top a ridge may rise from. */
        boolean isFloor(int x, int y, int z);

        /** Whether the block is free for the ridge: air, or something as slight as a plant. */
        boolean isOpen(int x, int y, int z);
    }

    /**
     * One column of the ridge.
     *
     * @param y      its lowest block, the one standing on the floor
     * @param throwAt ticks after the slam lands that whatever stands over it is thrown
     * @param risesAt ticks after the slam lands that it rises
     */
    public record Cell(int x, int y, int z, int throwAt, int risesAt)
    {
    }

    private IngrownRidge()
    {
    }

    /**
     * Lays the ridge from the Ingrown toward its foe, on the floor under the Ingrown's feet.
     *
     * @param y the block the Ingrown's feet stand in, one above its floor
     */
    /** Whether a ridge could rise here: floor under it and room for its height. */
    public static boolean passes(Ground ground, int x, int y, int z)
    {
        if (!ground.isFloor(x, y - 1, z))
            return false;
        for (int up = 0; up < HEIGHT; up++)
        {
            if (!ground.isOpen(x, y + up, z))
                return false;
        }
        return true;
    }

    public static List<Cell> line(double fromX, double fromZ, int y, double towardX, double towardZ, Ground ground)
    {
        double dx = towardX - fromX;
        double dz = towardZ - fromZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        var cells = new ArrayList<Cell>();
        if (length < 1e-6)
            return cells;
        dx /= length;
        dz /= length;

        int lastX = Integer.MIN_VALUE;
        int lastZ = Integer.MIN_VALUE;
        for (int sample = (int) Math.ceil(START * SAMPLES); sample < (START + REACH) * SAMPLES; sample++)
        {
            double along = (double) sample / SAMPLES;
            int x = (int) Math.floor(fromX + dx * along);
            int z = (int) Math.floor(fromZ + dz * along);
            if (x == lastX && z == lastZ)
                continue;
            // Stepping across a corner, the line passes through one of the two cells beside it, which must let it by too: it never slips between
            // two blocks touching at a corner
            if (lastX != Integer.MIN_VALUE && x != lastX && z != lastZ)
            {
                double acrossX = ((dx > 0 ? lastX + 1 : lastX) - fromX) / dx;
                double acrossZ = ((dz > 0 ? lastZ + 1 : lastZ) - fromZ) / dz;
                if (acrossX < acrossZ ? !passes(ground, x, y, lastZ) : !passes(ground, lastX, y, z))
                    break;
            }
            lastX = x;
            lastZ = z;
            if (!passes(ground, x, y, z))
                break;
            int risesAt = THROW_LEAD + cells.size() * TICKS_PER_CELL;
            cells.add(new Cell(x, y, z, risesAt - THROW_LEAD, risesAt));
        }
        return cells;
    }

    /** Ticks after the slam lands until the last cell has risen. */
    public static int duration(List<Cell> cells)
    {
        return cells.isEmpty() ? 0 : cells.getLast().risesAt();
    }

    /**
     * How a creature over a rising cell is thrown: up, and aside from the line on whichever side of it the creature stands, to its left when
     * it stands right on it.
     *
     * @return the velocity it is given, x, y, z
     */
    public static double[] throwOf(double fromX, double fromZ, double towardX, double towardZ, double creatureX, double creatureZ)
    {
        double dx = towardX - fromX;
        double dz = towardZ - fromZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1e-6)
            return new double[] { 0, THROW_UP, 0 };
        dx /= length;
        dz /= length;
        // Left of the line as it runs: (dz, -dx) turns the way it runs a quarter anticlockwise seen from above, with z growing south
        double leftX = dz;
        double leftZ = -dx;
        double side = (creatureX - fromX) * leftX + (creatureZ - fromZ) * leftZ;
        double sign = side < -1e-6 ? -1 : 1;
        return new double[] { leftX * sign * THROW_ASIDE, THROW_UP, leftZ * sign * THROW_ASIDE };
    }
}
