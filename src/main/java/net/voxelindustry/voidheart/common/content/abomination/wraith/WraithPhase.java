package net.voxelindustry.voidheart.common.content.abomination.wraith;

/** Whether a Wraith body is there to be struck, sent to clients as its place in this list. */
public enum WraithPhase
{
    SOLID,
    /** Out of phase a moment while a blow goes through it. */
    SLIPPING,
    /** On its way through a wall. */
    CROSSING;

    public static WraithPhase byId(byte id)
    {
        return id >= 0 && id < values().length ? values()[id] : SOLID;
    }
}
