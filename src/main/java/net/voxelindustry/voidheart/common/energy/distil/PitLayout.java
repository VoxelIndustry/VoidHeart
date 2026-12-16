package net.voxelindustry.voidheart.common.energy.distil;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reads a Distilling Pit from its Head: a 5x5 curb round a 3x3 opening, then a 3x3 hollow shaft walled by the ground, two layers a band, down to a
 * solid floor or the deepest band. Pure, read through a {@link Reader} relative to the Head, and unit tested.
 */
public final class PitLayout
{
    /**
     * What stands in one cell, as the block layer sorts it.
     */
    public enum Cell
    {
        /** Nothing solid: air, a ladder or a vine. */
        OPEN,
        /** A full solid block of the ground or anything else. */
        SOLID,
        CURB,
        HEAD,
        COIL,
        TAP,
        /** A fluid, a non-full block or anything else that breaks a wall or a shaft. */
        OTHER;

        private boolean walls()
        {
            return this == SOLID || this == CURB || this == COIL || this == TAP;
        }

        private boolean floors()
        {
            return this == SOLID || this == CURB;
        }
    }

    @FunctionalInterface
    public interface Reader
    {
        /**
         * @return the cell at this offset from the Head
         */
        Cell at(int dx, int dy, int dz);
    }

    /**
     * An offset from the Head.
     */
    public record Offset(int dx, int dy, int dz)
    {
    }

    /**
     * @param whole whether both its layers have an open shaft and an unbroken wall
     * @param coils coils in its walls, more than {@link DistillBalance#MAX_COILS} included
     * @param taps  where its taps stand
     */
    public record Band(DistillRung rung, boolean whole, int coils, List<Offset> taps)
    {
    }

    /**
     * @param centreDx the shaft's centre, from the Head
     * @param bands    from the shallowest, as many as whole layers lie above the floor
     */
    public record Pit(int centreDx, int centreDz, List<Band> bands)
    {
        public int depth()
        {
            return bands.size();
        }
    }

    private enum Shaft
    {
        OPEN,
        FLOOR,
        BROKEN
    }

    private PitLayout()
    {
    }

    /**
     * @return the pit the Head stands on the curb of, empty when its curb isn't whole
     */
    public static Optional<Pit> scan(Reader reader)
    {
        var ring = DistillBalance.RING_RADIUS;
        for (int cx = -ring; cx <= ring; cx++)
            for (int cz = -ring; cz <= ring; cz++)
                if (Math.max(Math.abs(cx), Math.abs(cz)) == ring && curbWhole(reader, cx, cz))
                    return Optional.of(new Pit(cx, cz, bands(reader, cx, cz)));
        return Optional.empty();
    }

    /**
     * @return the band whose open shaft holds this offset from the Head, or -1 when it lies outside every band's shaft, its walls included
     */
    public static int bandAt(Pit pit, int dx, int dy, int dz)
    {
        var radius = DistillBalance.SHAFT_RADIUS;
        if (Math.abs(dx - pit.centreDx()) > radius || Math.abs(dz - pit.centreDz()) > radius || dy >= 0)
            return -1;
        int band = (-dy - 1) / DistillBalance.BAND_HEIGHT;
        return band < pit.depth() ? band : -1;
    }

    /**
     * @return the height of a band's upper layer under the curb, from 0; its other layers lie below it
     */
    public static int topLayer(int band)
    {
        return -(band * DistillBalance.BAND_HEIGHT + 1);
    }

    private static boolean curbWhole(Reader reader, int cx, int cz)
    {
        var ring = DistillBalance.RING_RADIUS;
        for (int x = -ring; x <= ring; x++)
            for (int z = -ring; z <= ring; z++)
            {
                var dx = cx + x;
                var dz = cz + z;
                var onRing = Math.max(Math.abs(x), Math.abs(z)) == ring;
                var expected = !onRing ? Cell.OPEN : dx == 0 && dz == 0 ? Cell.HEAD : Cell.CURB;
                if (reader.at(dx, 0, dz) != expected)
                    return false;
            }
        return true;
    }

    private static List<Band> bands(Reader reader, int cx, int cz)
    {
        var bands = new ArrayList<Band>();
        for (int band = 0; band < DistillBalance.MAX_BANDS; band++)
        {
            var whole = true;
            var coils = 0;
            var taps = new ArrayList<Offset>();
            for (int layer = 0; layer < DistillBalance.BAND_HEIGHT; layer++)
            {
                var dy = topLayer(band) - layer;
                var shaft = shaft(reader, cx, dy, cz);
                if (shaft == Shaft.FLOOR)
                    return bands;
                whole &= shaft == Shaft.OPEN;

                var ring = DistillBalance.RING_RADIUS;
                for (int x = -ring; x <= ring; x++)
                    for (int z = -ring; z <= ring; z++)
                    {
                        if (Math.max(Math.abs(x), Math.abs(z)) != ring)
                            continue;
                        var cell = reader.at(cx + x, dy, cz + z);
                        whole &= cell.walls();
                        if (cell == Cell.COIL)
                            coils++;
                        else if (cell == Cell.TAP)
                            taps.add(new Offset(cx + x, dy, cz + z));
                    }
            }
            bands.add(new Band(DistillRung.ofBand(band), whole, coils, List.copyOf(taps)));
        }
        return bands;
    }

    private static Shaft shaft(Reader reader, int cx, int dy, int cz)
    {
        var open = 0;
        var floor = 0;
        var radius = DistillBalance.SHAFT_RADIUS;
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++)
            {
                var cell = reader.at(cx + x, dy, cz + z);
                if (cell == Cell.OPEN)
                    open++;
                else if (cell.floors())
                    floor++;
            }
        var cells = (2 * radius + 1) * (2 * radius + 1);
        if (open == cells)
            return Shaft.OPEN;
        return floor == cells ? Shaft.FLOOR : Shaft.BROKEN;
    }
}
