package net.voxelindustry.voidheart.common.invasion.keep;

/**
 * One part of a keep's fortress that rises out of the ground as one body: its blocks, by place relative to the tear's column at the ground's level, and
 * the lamps it lights once it has landed, in the order they light. Pure.
 *
 * @param places packed with {@link KeepPlan#pack}, each with its code at the same index
 * @param lamps  packed places of its lamps
 * @param sinks  whether it opens into the ground rather than rising out of it, as a pit does
 */
public record KeepPiece(int index, String name, KeepStage stage, boolean sinks, int[] places, int[] codes, int[] lamps, int bottom, int top)
{
    public int size()
    {
        return places.length;
    }

    public int x(int at)
    {
        return KeepPlan.x(places[at]);
    }

    public int y(int at)
    {
        return KeepPlan.y(places[at]);
    }

    public int z(int at)
    {
        return KeepPlan.z(places[at]);
    }

    /** How many blocks it rises, from its top just under the ground, or under the floor it stands on inside the keep, to where it stands. */
    public int rise()
    {
        if (sinks)
            return 0;
        return inside() ? top - bottom + 1 : Math.max(1, top + 1);
    }

    /** Whether it stands on a floor of the keep rather than the ground, and rises out of that floor. */
    public boolean inside()
    {
        return bottom > 0;
    }

    /** The height of the top of the ground or floor it rises through, from the courtyard's feet. */
    public int ground()
    {
        return inside() ? bottom : 0;
    }
}
