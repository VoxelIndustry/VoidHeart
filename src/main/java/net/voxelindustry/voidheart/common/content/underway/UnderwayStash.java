package net.voxelindustry.voidheart.common.content.underway;

import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import org.jspecify.annotations.Nullable;

/**
 * The props of a fort that look like they hold something, and so do: a little of what their people kept there, in a few slots. Those left open or
 * broken stay empty props.
 */
public enum UnderwayStash
{
    /** What someone kept by their bunk, or was carried in with. */
    EFFECTS(5, UnderwayProp.LOCKER, UnderwayProp.FOOTLOCKER, UnderwayProp.KIT_BAG, UnderwayProp.LUGGAGE, UnderwayProp.MORGUE_DRAWERS),
    /** Plain stores. */
    STORES(9, UnderwayProp.CRATE, UnderwayProp.CRATE_STACK, UnderwayProp.SACKS, UnderwayProp.WAGON_LOADED),
    /** Papers and what was written on them. */
    RECORDS(5, UnderwayProp.FILING_CABINET, UnderwayProp.DESK),
    /** Dressings and draughts. */
    INFIRMARY(5, UnderwayProp.MEDICINE_CABINET),
    /** Crockery and the last of the tins. */
    GALLEY(5, UnderwayProp.COUNTER),
    /** What was thrown away. */
    REFUSE(5, UnderwayProp.TRASH_BIN);

    private static final UnderwayStash[] BY_PROP = new UnderwayStash[UnderwayProp.values().length];

    static
    {
        for (var stash : values())
        {
            for (var prop : stash.props)
                BY_PROP[prop.ordinal()] = stash;
        }
    }

    private final int slots;
    private final UnderwayProp[] props;

    UnderwayStash(int slots, UnderwayProp... props)
    {
        this.slots = slots;
        this.props = props;
    }

    /** @return how many slots it holds: a hopper's five, or a dispenser's nine for stores */
    public int slots()
    {
        return slots;
    }

    /** @return the path of its loot table under {@code chests/} */
    public String table()
    {
        return "underway_stash/" + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** @return what a prop holds, or null for a prop that holds nothing */
    public static @Nullable UnderwayStash of(UnderwayProp prop)
    {
        return BY_PROP[prop.ordinal()];
    }
}
