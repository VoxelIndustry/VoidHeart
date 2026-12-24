package net.voxelindustry.voidheart.common.content.palatine.quickening;

/** The five limbs it grows one at a time, where each reaches the floor round it while it is soft and what it brings with it. */
public enum QuickPart
{
    CLAW(-50, QuickeningMove.CLAW),
    WINGS(180, QuickeningMove.GALE),
    ARMS(0, QuickeningMove.HANDS),
    COILS(118, QuickeningMove.COIL),
    GLAIVE(50, QuickeningMove.SWEEP);

    /** How far from its middle a limb touches the floor. */
    public static final double OUT = 13;

    public enum State
    {
        /** Not there yet, or cut away. */
        ABSENT,
        /** Growing, and to be cut. */
        SOFT,
        /** Crystal over it: it is there for good. */
        HARD
    }

    private final int bearing;
    private final QuickeningMove move;

    QuickPart(int bearing, QuickeningMove move)
    {
        this.bearing = bearing;
        this.move = move;
    }

    /** The way it reaches, in degrees to the right of where it faces. */
    public int bearing()
    {
        return bearing;
    }

    public QuickeningMove move()
    {
        return move;
    }

    /** The state of one limb among all of them packed together. */
    public State in(int packed)
    {
        return State.values()[Math.min(packed >> ordinal() * 2 & 3, 2)];
    }

    public int with(int packed, State state)
    {
        return packed & ~(3 << ordinal() * 2) | state.ordinal() << ordinal() * 2;
    }
}
