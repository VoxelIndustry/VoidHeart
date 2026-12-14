package net.voxelindustry.voidheart.client.screen;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * How the hoard's hole stacks the viewer's hoards: each a band under an eyebrow naming it, its essence reserve in a strip of chips under that,
 * its plates in rows under the strip, an empty band a single row
 * that says why, the bands a little apart. The hole scrolls by the pixel through them, and the eyebrow of the band at its top stays pinned there until
 * the next one pushes it off. Pure, so it is unit tested.
 */
public final class HoardShelf
{
    public static final int EYEBROW_H = 12;
    public static final int GAP       = 5;
    /** One essence of the reserve strip: its glyph, its amount and a thin gauge under them. */
    public static final int CHIP_W    = 2 * HoardFrame.CELL;
    public static final int CHIP_H    = 12;
    /** Room left under the strip's last row, before the plates. */
    public static final int STRIP_PAD = 2;

    /**
     * One hoard's band, in pixels down the shelf from its top.
     *
     * @param section which hoard, as {@link net.voxelindustry.voidheart.common.content.hoard.HoardPayloads} numbers them
     * @param top     where its eyebrow starts
     * @param count   how many plates it shows
     */
    public record Band(int section, int top, int count, int columns, int chips)
    {
        public Band(int section, int top, int count, int columns)
        {
            this(section, top, count, columns, 0);
        }

        /** How many chips of the reserve strip stand in one row. */
        public int chipsPerRow()
        {
            return Math.max(1, columns * HoardFrame.CELL / CHIP_W);
        }

        public int stripTop()
        {
            return top + EYEBROW_H;
        }

        /** How tall its reserve strip is: none without chips. */
        public int stripHeight()
        {
            if (chips <= 0)
                return 0;
            return (chips + chipsPerRow() - 1) / chipsPerRow() * CHIP_H + STRIP_PAD;
        }

        public int rows()
        {
            return (count + columns - 1) / columns;
        }

        public int platesTop()
        {
            return stripTop() + stripHeight();
        }

        /**
         * @return the chip of the reserve strip under a point down the shelf, or -1 where there is none
         */
        public int chipAt(int x, int y)
        {
            if (y < stripTop() || y >= stripTop() + stripHeight() - STRIP_PAD || x < 0 || x >= chipsPerRow() * CHIP_W)
                return -1;
            int index = (y - stripTop()) / CHIP_H * chipsPerRow() + x / CHIP_W;
            return index < chips ? index : -1;
        }

        /** Where its last row ends; an empty band keeps one row, to say why. */
        public int bottom()
        {
            return platesTop() + Math.max(1, rows()) * HoardFrame.CELL;
        }
    }

    private HoardShelf()
    {
    }

    /**
     * @param counts how many plates each section shows, by section, and -1 for a section the viewer has not got
     */
    public static List<Band> bands(int[] counts, int columns)
    {
        return bands(counts, new int[counts.length], columns);
    }

    /**
     * @param counts how many plates each section shows, by section, and -1 for a section the viewer has not got
     * @param chips  how many chips each section's reserve strip shows
     */
    public static List<Band> bands(int[] counts, int[] chips, int columns)
    {
        var bands = new ArrayList<Band>();
        int top = 0;
        for (int section = 0; section < counts.length; section++)
        {
            if (counts[section] < 0)
                continue;
            var band = new Band(section, top, counts[section], columns, chips[section]);
            bands.add(band);
            top = band.bottom() + GAP;
        }
        return bands;
    }

    public static int height(List<Band> bands)
    {
        return bands.isEmpty() ? 0 : bands.getLast().bottom();
    }

    public static int maxScroll(List<Band> bands, int viewHeight)
    {
        return Math.max(0, height(bands) - viewHeight);
    }

    /**
     * @return the band whose eyebrow is pinned over the top of the view, its own having scrolled past; null while every eyebrow in view shows in place
     */
    public static @Nullable Band pinned(List<Band> bands, int scroll)
    {
        for (var band : bands)
            if (band.top() < scroll && scroll < band.bottom())
                return band;
        return null;
    }

    /** Where a pinned eyebrow stands: at the top of the view, until the end of its band pushes it up. */
    public static int pinnedTop(Band band, int scroll)
    {
        return Math.min(scroll, band.bottom() - EYEBROW_H);
    }

    /**
     * @return the band a point down the shelf belongs to, with the gap under it; above the first, the first, and past the last, the last
     */
    public static @Nullable Band bandAt(List<Band> bands, int y)
    {
        for (var band : bands)
            if (y < band.bottom() + GAP)
                return band;
        return bands.isEmpty() ? null : bands.getLast();
    }

    /**
     * @return the index of the plate under a point in a band, or -1 where there is none: on its eyebrow, past its plates, or under the eyebrow pinned at
     * the top of the view
     */
    public static int plateAt(List<Band> bands, int x, int y, int scroll)
    {
        var pinned = pinned(bands, scroll);
        if (pinned != null)
        {
            int pinnedTop = pinnedTop(pinned, scroll);
            if (y >= pinnedTop && y < pinnedTop + EYEBROW_H)
                return -1;
        }
        var band = bandAt(bands, y);
        if (band == null || x < 0 || x >= band.columns() * HoardFrame.CELL || y < band.platesTop() || y >= band.bottom())
            return -1;
        int index = (y - band.platesTop()) / HoardFrame.CELL * band.columns() + x / HoardFrame.CELL;
        return index < band.count() ? index : -1;
    }
}
