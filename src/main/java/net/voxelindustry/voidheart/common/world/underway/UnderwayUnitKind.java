package net.voxelindustry.voidheart.common.world.underway;

import org.jspecify.annotations.Nullable;

/** A piece of a fort's security that still works. */
public enum UnderwayUnitKind
{
    /** Watches from a wall and raises the alarm. */
    SENTINEL_EYE,
    /** A gun that drops out of a ceiling housing. */
    TURRET_CUPOLA,
    /** A gun behind a guard room's slit, covering the gallery in front of it. */
    EMBRASURE_GUN,
    /** A walking machine of copper and brass. */
    AUTOMATON,
    /** A beam at ankle height across a passage. */
    TRIPWIRE,
    /** A mortar that rises out of a platform's floor. */
    TURRET_WELL,
    /** A lamp that sweeps a hall and tells the rest of the section whom it caught. */
    SEARCHLIGHT,
    /** A walking machine behind a shield. */
    MANTLET,
    /** An armoured wagon on the forts' narrow track. */
    RAM_CART,
    /** A small crawler that bursts, kept folded in a duct. */
    SAPPER,
    /** A crawler that rebuilds wrecks. */
    FITTER,
    /** A walking boiler that burns its section's cell as it fights: a station's head unit. */
    STOKER,
    /** A command automaton with a signal lamp for a head, which marks a player for its whole section: a hub's head unit. */
    MARSHAL,
    /** A tall gunner whose rifle banks its rounds off the fort's iron: a post's head unit. */
    GUNLAYER;

    /** How many blocks clear a head unit needs over its floor. */
    public static final int HEAD_CLEAR = 3;

    /**
     * @return how many blocks of floor a head unit keeps clear to each side of where it stands: one for the broad Stoker and Marshal, none for the narrow
     * Gunlayer, which stands in a post's vestibule between the lanes kept to its doors
     */
    public int headReach()
    {
        return this == GUNLAYER ? 0 : 1;
    }

    /** @return the one unit a fort's kind stands above the rest, in the room it is built around, or null for a fort with none */
    public static @Nullable UnderwayUnitKind headOf(UnderwayNode node)
    {
        return switch (node)
        {
            case STATION -> STOKER;
            case HUB -> MARSHAL;
            case POST -> GUNLAYER;
        };
    }

    /** @return whether it is a fort's head unit: never refitted, never rebuilt, and nothing of a wave */
    public boolean isHead()
    {
        return this == STOKER || this == MARSHAL || this == GUNLAYER;
    }

    /** @return whether it stays where it was built, mounted on the fort itself */
    public boolean isMounted()
    {
        return switch (this)
        {
            case SENTINEL_EYE, TURRET_CUPOLA, EMBRASURE_GUN, TRIPWIRE, TURRET_WELL, SEARCHLIGHT -> true;
            default -> false;
        };
    }

    /** @return whether it needs the block over its own clear as well */
    public boolean isTall()
    {
        return this == AUTOMATON || this == MANTLET || isHead();
    }
}
