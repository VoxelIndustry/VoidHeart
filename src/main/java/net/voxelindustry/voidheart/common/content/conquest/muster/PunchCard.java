package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;

/** A skull's instructions as holes: its squad's doctrine, scores and number, each row four bits and then the four turned about, so always half punched. */
public final class PunchCard
{
    public static final int ACROSS = 8, ROWS = 8;
    /** Every way to punch two holes of four, those that run together last. */
    private static final int[] EVEN = { 0b0101, 0b1010, 0b1001, 0b0110, 0b0011, 0b1100 };

    private PunchCard()
    {
    }

    public static long punch(Doctrine doctrine, Roll roll, int number)
    {
        long card = row(0, EVEN[doctrine.role().ordinal()]) | row(1, EVEN[doctrine.seek().ordinal()]) | row(2, EVEN[EVEN.length - 1 - doctrine.losses().ordinal()])
                | row(3, doctrine.backs() == null ? 0 : EVEN[doctrine.backs().ordinal()]);
        for (int entry = 0; entry < Roll.SCORES; entry++)
            card |= row(4 + entry, entry < roll.entries().size() ? roll.entries().get(entry).count() : 0);
        return card | row(7, number * 7 + 5);
    }

    private static long row(int row, int bits)
    {
        return (long) (bits & 0xF | (~bits & 0xF) << 4) << row * ACROSS;
    }

    public static boolean hole(long card, int row, int across)
    {
        return (card >>> (Math.floorMod(row, ROWS) * ACROSS + across) & 1) != 0;
    }
}
