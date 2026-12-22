package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One of the automatons felled in the sealed throne's citadel or on the way up to it: where the block that draws it stands in world coordinates, how it fell
 * and the {@link Compass} way it faces. Pure.
 */
public record FelledMess(int x, int y, int z, Pose pose, int facing)
{
    public enum Pose implements StringRepresentable
    {
        /** Sunk onto its knees and bowed over them. */
        KNEELING,
        /** On its face, an arm still reaching the way it was going. */
        PRONE,
        /** Thrown on its back with its chest torn open. */
        SUPINE,
        /** What is left over its waist, toppled onto its left side. */
        TORSO,
        /** A hulk driven back into a wall, hung there by its shoulders. */
        HUNG,
        /** A hulk driven into a wall askew, one arm pinned over its head. */
        WRENCHED;

        /** Whether it is the larger, heavier build that was driven into a wall. */
        public boolean hulk()
        {
            return this == HUNG || this == WRENCHED;
        }

        public boolean lying()
        {
            return this == PRONE || this == SUPINE;
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What a block of it is: the one that draws it all, or one that only gives it a body to walk into. */
    public enum Part implements StringRepresentable
    {
        CORE,
        LOW,
        FULL,
        /** The part of a hulk standing out of its wall, against the face behind it. */
        FRONT;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Cell(int x, int y, int z, Part part, FelledMess of)
    {
    }

    /** How far ahead and behind the block that draws it one lying down reaches. */
    static final int LENGTH = 2;
    /** Over its feet, a hulk's height and the rows its chest and shoulders fill, a block either side of its middle. */
    private static final int HULK_TOP = 6, CHEST_LOW = 3, CHEST_HIGH = 5;

    /** Its blocks, the one that draws it first. */
    public List<Cell> cells()
    {
        var cells = new ArrayList<Cell>();
        cells.add(cell(0, 0, 0, Part.CORE));
        switch (pose)
        {
            case KNEELING ->
            {
                cells.add(cell(0, 0, 1, Part.LOW));
                cells.add(cell(1, 0, 0, Part.FULL));
            }
            case PRONE, SUPINE ->
            {
                for (int ahead = -LENGTH; ahead <= LENGTH; ahead++)
                    if (ahead != 0)
                        cells.add(cell(ahead, 0, 0, Part.LOW));
            }
            case TORSO ->
            {
                cells.add(cell(0, 0, 1, Part.LOW));
                cells.add(cell(0, -1, 0, Part.FULL));
            }
            case HUNG, WRENCHED ->
            {
                for (int up = 0; up <= HULK_TOP; up++)
                {
                    int half = up >= CHEST_LOW && up <= CHEST_HIGH ? 1 : 0;
                    for (int across = -half; across <= half; across++)
                    {
                        if (up > 0 || across != 0)
                            cells.add(cell(0, across, up, Part.FULL));
                        cells.add(cell(1, across, up, Part.FRONT));
                    }
                }
            }
        }
        return cells;
    }

    private Cell cell(int ahead, int across, int up, Part part)
    {
        int right = facing + 1 & 3;
        return new Cell(x + ahead * Compass.dx(facing) + across * Compass.dx(right), y + up, z + ahead * Compass.dz(facing) + across * Compass.dz(right), part, this);
    }
}
