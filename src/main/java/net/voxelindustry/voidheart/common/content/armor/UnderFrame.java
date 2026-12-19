package net.voxelindustry.voidheart.common.content.armor;

/**
 * The Chthonian and Firmament armour worn under a frame, piece by piece, and what each lends it. Each piece works on the grid it sits under: the helmet
 * on the helm's sights, the chestplate on the core's plating, the leggings and boots on the limbs, each giving half of their row. Firmament keeps every
 * Chthonian piece's gift and adds its own, a full set of either adds one more, and a Chthonian piece worn to nothing is seated as nothing.
 */
public record UnderFrame(Seat helmet, Seat chestplate, Seat leggings, Seat boots)
{
    public enum Seat
    {
        NONE,
        CHTHONIAN,
        FIRMAMENT;

        public boolean chthonian()
        {
            return this != NONE;
        }

        public boolean firmament()
        {
            return this == FIRMAMENT;
        }
    }

    public static final UnderFrame NONE = new UnderFrame(Seat.NONE, Seat.NONE, Seat.NONE, Seat.NONE);

    public boolean any()
    {
        return helmet.chthonian() || chestplate.chthonian() || leggings.chthonian() || boots.chthonian();
    }

    /** How many of the two limb pieces are seated at least as Chthonian. */
    private int limbs()
    {
        return (leggings.chthonian() ? 1 : 0) + (boots.chthonian() ? 1 : 0);
    }

    // Chthonian

    /** The Fire-control link: what the night vision draws a tick, nothing with a Chthonian helmet. */
    public long nightVisionDrain(long drain)
    {
        return helmet.chthonian() ? 0 : drain;
    }

    /** The Fire-control link: what the spectral lens draws, halved with a Chthonian helmet. */
    public long spectralDrain(long drain)
    {
        return helmet.chthonian() ? Math.round(drain * ArmorBalance.LINKED_SPECTRAL_SHARE) : drain;
    }

    /** The Lining: what the ablative plating draws for each point it catches. */
    public long platingDrainPerPoint()
    {
        return chestplate.chthonian() ? ArmorBalance.LINED_PLATING_DRAIN_PER_POINT : ArmorBalance.PLATING_DRAIN_PER_POINT;
    }

    /** The Underframe: the share of walking and sprinting's cost still paid, a quarter less with both limb pieces. */
    public double walkShare()
    {
        return 1 - limbs() * ArmorBalance.UNDERFRAME_WALK_CUT / 2;
    }

    /** The Underframe: how much a limp frame slows its wearer, from 65% bare to 30% on both limb pieces. */
    public double limpSlow()
    {
        return ArmorBalance.LIMP_SLOW - limbs() * (ArmorBalance.LIMP_SLOW - ArmorBalance.UNDERFRAME_LIMP_SLOW) / 2;
    }

    /** The Underframe: whether a limp frame can still sprint, carried on both limb pieces. */
    public boolean limpSprints()
    {
        return limbs() == 2;
    }

    /** Walker's gait: a full Chthonian set passes for one of the Underway's own walkers. */
    public boolean walkersGait()
    {
        return helmet.chthonian() && chestplate.chthonian() && leggings.chthonian() && boots.chthonian();
    }

    // Firmament

    /** Clear sight: a Firmament helmet sees through the Shores' fogs, never the convoy's dark. */
    public boolean clearSight()
    {
        return helmet.firmament();
    }

    /** Kept charge: a Firmament chestplate carries the frame's charge through its wearer's death. */
    public boolean keptCharge()
    {
        return chestplate.firmament();
    }

    /**
     * Tide-stride: how far in a tide may have come, 0 at low water and 1 at high, for the frame to wade it unharmed and undrawn while it stands under
     * that, 0 for never. Each Firmament limb piece gives half: both wade it rising and falling, never at high water.
     */
    public float strideReach()
    {
        int firm = (leggings.firmament() ? 1 : 0) + (boots.firmament() ? 1 : 0);
        return firm * ArmorBalance.STRIDE_REACH_PER_PIECE;
    }

    /** Tide-stride: whether the frame wades a tide come this far in, 0 at low water and 1 at high. */
    public boolean wades(float reach)
    {
        return reach < strideReach();
    }

    /** Heartline: a full Firmament set breathes the void as one more intake, past the frame's limit and in no grid. */
    public boolean heartline()
    {
        return helmet.firmament() && chestplate.firmament() && leggings.firmament() && boots.firmament();
    }
}
