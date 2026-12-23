package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One of the Kernacian machines felled in the halls: where the block that draws it stands, how it lies, and which quarter it faces, 0 south, 1 west,
 * 2 north and 3 east, as directions count them. Pure.
 */
public record Wreck(Kind kind, int x, int y, int z, int facing)
{
    /** The most layers a block of a wreck's body is thick, a whole block. */
    public static final int WHOLE = 8;

    public enum Kind implements StringRepresentable
    {
        /** A Dragoon on its face, on its back, sat down where it stood, cut in two at the waist, or pressed to the chest into the floor by hands of stone. */
        DRAGOON_PRONE(2, 1), DRAGOON_SUPINE(2, 1), DRAGOON_SLUMPED(1, 1), DRAGOON_HALVED(2, 1), DRAGOON_PRESSED(1, 1),
        /** A Mess with a tower shield on either arm, knelt behind the two of them. */
        BULWARK(3, 2),
        /** A Mess with drills for hands, head down in the hole it was cutting. */
        SAPPER(3, 3),
        /** A Mess with one great mortar over its back, on its hands and knees under it. */
        BOMBARD(3, 2),
        /** The tank, on its tracks, its lance before it. */
        RAM(9, 5);

        /** How far the room it takes reaches ahead and behind, and to either side of, its middle. */
        final int ahead;
        final int aside;

        Kind(int ahead, int aside)
        {
            this.ahead = ahead;
            this.aside = aside;
        }

        public boolean dragoon()
        {
            return ordinal() <= DRAGOON_PRESSED.ordinal();
        }

        public boolean mess()
        {
            return this == BULWARK || this == SAPPER || this == BOMBARD;
        }

        /** How high the room it takes is. */
        int high()
        {
            return this == RAM ? 11 : mess() ? 6 : 4;
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** How it lies in degrees, as its {@code facing} turns it. */
    public float yaw()
    {
        return facing * 90;
    }

    /** A block of its body, so many eighths of a block thick from its foot. */
    public record Cell(int x, int y, int z, int layers)
    {
    }

    private static final int[] STEP_X = { 0, -1, 0, 1 };
    private static final int[] STEP_Z = { 1, 0, -1, 0 };

    /** Where a place so far ahead of its middle and to its left lies. */
    public int worldX(int ahead, int left)
    {
        return x + ahead * STEP_X[facing] + left * STEP_X[facing + 3 & 3];
    }

    public int worldZ(int ahead, int left)
    {
        return z + ahead * STEP_Z[facing] + left * STEP_Z[facing + 3 & 3];
    }

    /** Its body, but the block that draws it, which stands in its middle. */
    public List<Cell> cells()
    {
        var cells = new ArrayList<Cell>();
        switch (kind)
        {
            case DRAGOON_PRONE, DRAGOON_SUPINE ->
            {
                cell(cells, -1, 0, 0, 5);
                cell(cells, 1, 0, 0, 5);
            }
            case DRAGOON_HALVED -> cell(cells, -1, 0, 0, 4);
            case DRAGOON_SLUMPED -> cell(cells, 0, 0, 1, 5);
            case DRAGOON_PRESSED ->
            {
            }
            case BULWARK ->
            {
                for (int left = -1; left <= 1; left += 2)
                {
                    cell(cells, 1, left, 0, WHOLE);
                    cell(cells, 1, left, 1, WHOLE);
                    cell(cells, 1, left, 2, WHOLE);
                }
                cell(cells, 0, 0, 1, WHOLE);
                cell(cells, 0, 0, 2, WHOLE);
            }
            case SAPPER ->
            {
                cell(cells, 0, 0, 1, WHOLE);
                cell(cells, -1, 0, 0, 4);
            }
            case BOMBARD ->
            {
                cell(cells, 0, 0, 1, WHOLE);
                cell(cells, -1, 0, 0, WHOLE);
                cell(cells, 1, 0, 0, WHOLE);
                cell(cells, -1, 0, 1, WHOLE);
                cell(cells, 1, 0, 1, 4);
            }
            case RAM -> RamHull.body(this, cells);
        }
        return cells;
    }

    void cell(List<Cell> out, int ahead, int left, int up, int layers)
    {
        out.add(new Cell(worldX(ahead, left), y + up, worldZ(ahead, left), layers));
    }

    /** The room it takes, one clear block round it counted, from the floor under it: {x0, y0, z0, x1, y1, z1}. */
    int[] room()
    {
        int along = kind.ahead + 1, across = kind.aside + 1;
        int reachX = facing % 2 == 0 ? across : along, reachZ = facing % 2 == 0 ? along : across;
        return new int[] { x - reachX, y - 1, z - reachZ, x + reachX, y + kind.high(), z + reachZ };
    }
}
