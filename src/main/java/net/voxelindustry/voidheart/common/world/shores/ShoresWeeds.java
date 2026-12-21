package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowth;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;
import org.jspecify.annotations.Nullable;

/**
 * The coast's wild growth, sprouted once as its land is written: strand wrack heaped along the tide's highest reach, and blood rushes in clumps on the
 * ash past the strand, where the Weeping's pools gather. Each grows in drifts the noise lays, on open ground no structure stands over. Pure, so it is
 * unit tested.
 */
public final class ShoresWeeds
{
    /** How far below and above the tide's highest reach the wrack is heaped. */
    static final int WRACK_BELOW = 3;
    static final int WRACK_ABOVE = 5;
    /** How far past the strand the rushes grow. */
    static final int RUSHES_TO = ShoresTerrain.MUSTERS;
    static final float         WRACK_DRIFT  = 0.62F;
    private static final float RUSHES_DRIFT = 0.78F;
    /** Within a drift, one column in this many bears growth. */
    private static final int WRACK_ODDS  = 4;
    private static final int RUSHES_ODDS = 4;
    private static final long SALT = 0x5EED_C0A5L;

    private ShoresWeeds()
    {
    }

    /** How thickly wrack drifts at a column of the strand, over {@link #WRACK_DRIFT} where it grows. */
    static float wrackDrift(long seed, int x, int inland)
    {
        return ShoresNoise.smooth(x / 7F, inland / 3F, seed + 71);
    }

    /** The growth on a column's top, or null for none; the column must stand clear of every structure, which the writer checks. */
    public static @Nullable PlaceGrowth at(long seed, int x, int z, ShoresTerrain.Ground ground)
    {
        int inland = -z;
        long bits = DaedalusHash.mix(seed, x, z, SALT);
        if ((ground == ShoresTerrain.Ground.BONE_SAND || ground == ShoresTerrain.Ground.BLACK_GLASS)
            && inland >= ShoresTerrain.TIDE - WRACK_BELOW && inland <= ShoresTerrain.TIDE + WRACK_ABOVE)
            return wrackDrift(seed, x, inland) > WRACK_DRIFT && DaedalusHash.pick(bits, WRACK_ODDS) == 0 ? PlaceGrowth.STRAND_WRACK : null;
        if (ground == ShoresTerrain.Ground.ASH && inland >= ShoresTerrain.STRAND && inland <= RUSHES_TO)
            return ShoresNoise.smooth(x / 9F, inland / 9F, seed + 73) > RUSHES_DRIFT && DaedalusHash.pick(bits, RUSHES_ODDS) == 0 ? PlaceGrowth.BLOOD_RUSHES : null;
        return null;
    }
}
