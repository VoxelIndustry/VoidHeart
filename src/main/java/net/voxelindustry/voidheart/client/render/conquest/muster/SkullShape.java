package net.voxelindustry.voidheart.client.render.conquest.muster;

import net.voxelindustry.voidheart.client.render.overgrowth.Lumps;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A commanding skull and the hood it waits under, in whole pixels round the middle of its brow, its face toward +Z. It has no lower jaw. Each piece of its
 * casting is a part of it, and each skull has its own chips and its own sparks. Pure and unit tested.
 */
final class SkullShape
{
    enum Kind
    {
        BONE, TOOTH, LEAD, SOCKET,
        /** What lights as it wakes: the heart of an eye and what glows round it. */
        EYE, EYE_RIM,
        /** What glows from the first, bright and faint. */
        SPARK, SPARK_COOL, SPARK_DIM,
        LEATHER, PANEL, STRAP, PLUME
    }

    /** The pieces in the order they are cast: what its teeth stand in, the back, a side each, the face, the crown, then in lead its teeth's line and its band. */
    static final int FOOT = 0, NAPE = 1, LEFT = 2, RIGHT = 3, FACE = 4, CROWN = 5, TEETH = 6, BAND = 7;

    /** The rows its band runs round it on, and where what it rests on meets it. */
    static final int BAND_Y = 4, REST = -1;
    /** How many looks there are, each its own chips and sparks. */
    static final int LOOKS = 24;

    private static final int SIDE = 8, LOW = -7, HIGH = 14, CHIPS = 4, SPARKS = 3;

    private SkullShape()
    {
    }

    /** @param pieces how much of it is cast */
    static List<Lumps.Face<Kind>> skull(int pieces, int look)
    {
        var chips = marks(look, CHIPS, 0);
        var sparks = marks(look, SPARKS, CHIPS);
        return Lumps.faces(1, -SIDE, LOW, SIDE, HIGH, (x, y, z) ->
        {
            var kind = at(x, y, z, pieces);
            if (kind != Kind.BONE)
                return kind;
            for (int i = 0; i < chips.length; i++)
                if (away(chips[i], x, y, z) < (i == 0 ? 1.5F : 0.5F))
                    return null;
            return pieces < MusterBalance.PIECES ? kind : sparked(sparks, x, y, z);
        });
    }

    static List<Lumps.Face<Kind>> hood()
    {
        return Lumps.faces(1, -SIDE, LOW, SIDE, HIGH, SkullShape::hooded);
    }

    static @Nullable Kind at(float x, float y, float z, int pieces)
    {
        var kind = whole(x, y, z);
        if (kind == null || pieces <= piece(kind, x, y, z))
            return null;
        return kind == Kind.LEAD && y > 0 && pieces <= BAND ? Kind.BONE : kind;
    }

    private static int piece(Kind kind, float x, float y, float z)
    {
        if (kind == Kind.TOOTH || kind == Kind.LEAD && y < 0)
            return TEETH;
        if (y > BAND_Y + 1)
            return CROWN;
        if (y < 0)
            return FOOT;
        if (z < -2)
            return NAPE;
        return z > 1 ? FACE : x < 0 ? LEFT : RIGHT;
    }

    private static @Nullable Kind whole(float x, float y, float z)
    {
        float out = Math.abs(x);
        if (y < -4)
            return tooth(out, y, z);
        if (y < -1)
            return out < 3 && z > 1 && z < 5 ? out < 1 && y > -2 && z > 4 ? Kind.SOCKET : y < -3 ? Kind.LEAD : Kind.BONE : null;
        if (y < 0)
            return cheek(out, z);
        if (y < 3 && z > 2 && out > 1 && out < 4)
            return z > 3 ? null : eye(out, y);
        if (z > 5)
            return z < 6 && (out < 5 && y > 3 && y < 4 || out < 1 && y > 1 && y < 4) ? Kind.BONE : null;
        int edges = (out > 4 ? 1 : 0) + (y > 6 ? 1 : 0) + (Math.abs(z) > 4 ? 1 : 0);
        if (out > 5 || y > 7 || z < -5 || edges > 1)
            return null;
        return y > BAND_Y && y < BAND_Y + 1 && edges > 0 ? Kind.LEAD : Kind.BONE;
    }

    /** The row its eyes stand on: narrow behind, with cheekbones standing out at the sides and the hollow of a nose. */
    private static @Nullable Kind cheek(float out, float z)
    {
        if (out > 5)
            return out < 6 && z > -1 && z < 4 ? Kind.BONE : null;
        if (z > 5 || z < -4 || z < 1 && out > 4)
            return null;
        return out < 1 && z > 4 ? Kind.SOCKET : Kind.BONE;
    }

    private static Kind eye(float out, float y)
    {
        boolean middle = out > 2 && out < 3, level = y > 1 && y < 2;
        return middle && level ? Kind.EYE : middle || level ? Kind.EYE_RIM : Kind.SOCKET;
    }

    /** Upper teeth alone, the dog teeth longest, standing round the front of its palate. */
    private static @Nullable Kind tooth(float out, float y, float z)
    {
        if (out > 3 || z > 5 || z < 2 || z < 4 && out < 2)
            return null;
        int longs = z < 4 ? z < 3 ? 1 : 2 : out > 2 ? 3 : 2;
        return y > -4 - longs ? Kind.TOOTH : null;
    }

    private static @Nullable Kind sparked(int[][] sparks, float x, float y, float z)
    {
        for (var spark : sparks)
        {
            float away = away(spark, x, y, z);
            if (away < 0.5F)
                return Kind.SPARK;
            if (away < 1.5F)
                return Math.floorMod(spark[0] * 3 + (int) Math.floor(x + y * 2 + z), 3) == 0 ? Kind.SPARK_COOL : Kind.SPARK_DIM;
        }
        return Kind.BONE;
    }

    private static float away(int[] mark, float x, float y, float z)
    {
        return Math.abs(mark[0] + 0.5F - x) + Math.abs(mark[1] + 0.5F - y) + Math.abs(mark[2] + 0.5F - z);
    }

    /** Places on the bone of its hide, the same for the same look. */
    private static int[][] marks(int look, int count, int from)
    {
        var marks = new int[count][];
        long roll = (look * 31L + from + 1) * 0x9E3779B97F4A7C15L;
        for (int i = 0; i < count; )
        {
            roll = (roll ^ roll >>> 29) * 0xBF58476D1CE4E5B9L;
            long bits = roll >>> 16;
            int across = (int) (bits % 9) - 4, up = (int) (bits / 9 % 7);
            marks[i] = switch ((int) (bits / 63 % 4))
            {
                case 0 -> new int[] { -5, up, across };
                case 1 -> new int[] { 4, up, across };
                case 2 -> new int[] { across, 6, (int) (bits / 252 % 9) - 4 };
                default -> new int[] { across, up, from == 0 ? -5 : 4 };
            };
            if (whole(marks[i][0] + 0.5F, marks[i][1] + 0.5F, marks[i][2] + 0.5F) == Kind.BONE)
                i++;
        }
        return marks;
    }

    /** A falconer's hood: a shell over its crown, brow and eyes with a boss over each eye, tied behind, a plume on its top. */
    private static @Nullable Kind hooded(float x, float y, float z)
    {
        float out = Math.abs(x);
        if (y > 8)
            return z > 0 && z < 2 && out < 1 && y < 9 ? Kind.STRAP : z > 0 && z < 1 && y > 9 && (out < 1 && y < 13 || out < 2 && y > 10 && y < 12) ? Kind.PLUME : null;
        if (y < 0 || z > 7 || out > 7)
            return null;
        if (out > 6)
            return y > 1 && y < 4 && z > 2 && z < 5 ? Kind.PANEL : null;
        if (z < -1)
            return y > 2 && y < 3 && z > -6 && (out > 5 || z < -5) ? Kind.STRAP : null;
        int edges = (out > 5 ? 1 : 0) + (y > 7 ? 1 : 0) + (z > 6 ? 1 : 0);
        if (edges != 1)
            return null;
        return y < 1 ? Kind.STRAP : out < 1 || z < 0 ? Kind.PANEL : Kind.LEATHER;
    }
}
