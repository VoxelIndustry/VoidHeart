package net.voxelindustry.voidheart.common.content.body.bearing;

import java.util.Arrays;
import java.util.List;

/** Which of a bearer's splinters each of those kneeling to them lights. One keeps its own until it gets up, and past the last nobody lights any. */
public final class Splinters
{
    public static final int COUNT = 10;

    private static final int   NOBODY = -1;
    /** The tallest first, then here and there round the ring. */
    private static final int[] ORDER  = {5, 2, 7, 0, 4, 9, 6, 1, 3, 8};

    private final int[] lighters = new int[COUNT];

    public Splinters()
    {
        Arrays.fill(lighters, NOBODY);
    }

    /** @return the splinters lit, a bit each */
    public int light(List<Integer> kneeling)
    {
        for (int splinter = 0; splinter < COUNT; splinter++)
            if (!kneeling.contains(lighters[splinter]))
                lighters[splinter] = NOBODY;
        for (int kneeler : kneeling)
            if (!lights(kneeler) && !give(kneeler))
                break;
        int lit = 0;
        for (int splinter = 0; splinter < COUNT; splinter++)
            if (lighters[splinter] != NOBODY)
                lit |= 1 << splinter;
        return lit;
    }

    private boolean lights(int kneeler)
    {
        for (int lighter : lighters)
            if (lighter == kneeler)
                return true;
        return false;
    }

    private boolean give(int kneeler)
    {
        for (int splinter : ORDER)
            if (lighters[splinter] == NOBODY)
            {
                lighters[splinter] = kneeler;
                return true;
            }
        return false;
    }
}
