package net.voxelindustry.voidheart.common.content.palatine.quickening;

/** What it does to whoever stands under it: crystal shaken down from the start, and one more for each limb it has. */
public enum QuickeningMove
{
    /** Splinters fall on marks round each of its foes, three times over. */
    SPLINTERS(66, 66),
    /** The claw comes down on a mark, and grown hard rakes along its arc after. */
    CLAW(38, 66),
    /** The wings beat, and whatever isn't behind something is blown outward. */
    GALE(76, 92),
    /** Hands reach up out of the floor on marks. */
    HANDS(56, 72),
    /** The tail closes in along the floor from far out, to be jumped. */
    COIL(92, 118),
    /** The blade goes once round the floor, to be jumped; grown hard, two do. */
    SWEEP(76, 76);

    private final int softTicks, hardTicks;

    QuickeningMove(int softTicks, int hardTicks)
    {
        this.softTicks = softTicks;
        this.hardTicks = hardTicks;
    }

    /** How long it lasts, by whether the limb it is done with is hard. */
    public int ticks(boolean hard)
    {
        return hard ? hardTicks : softTicks;
    }
}
