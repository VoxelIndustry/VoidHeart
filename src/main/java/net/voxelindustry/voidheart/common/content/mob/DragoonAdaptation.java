package net.voxelindustry.voidheart.common.content.mob;

/**
 * How far a Kernacian Dragoon has adapted to each kind of damage. Every hit of a kind takes a share off that kind for good, up to a cap, so it stays killable
 * but punishes leaning on one weapon. The counts are packed four bits each into one int, to be synced and saved as a single value.
 */
public final class DragoonAdaptation
{
    public enum Kind
    {
        BLADE,
        BLUNT,
        PROJECTILE,
        FIRE,
        EXPLOSION,
        MAGIC,
        /**
         * Only Kernacian Oil deals it. Appended last so saved counts keep their slots, and seven kinds of four bits still fit the int.
         */
        KERNACIAN
    }

    public static final int MAX_HITS = 10;
    public static final float PER_HIT = 0.08F;
    /**
     * Health a kind must take off it for each step of adaptation, about one blow of a netherite sword through its armour. Counted by health lost, not
     * by hits, so a blow that only lands its excess during the damage cooldown, or a party piling on, counts for what it took and no more.
     */
    public static final float DAMAGE_PER_STEP = 4;

    /** The counts after some damage of a kind, and the damage left towards its next step. */
    public record Absorbed(int packed, float left)
    {
    }
    /**
     * Hits at which each next set of parts grows onto the model.
     */
    public static final int[] TIERS = { 1, 4, 8 };

    private static final int BITS = 4;
    private static final int MASK = (1 << BITS) - 1;

    private DragoonAdaptation()
    {
    }

    public static int count(int packed, Kind kind)
    {
        return packed >>> kind.ordinal() * BITS & MASK;
    }

    /**
     * @return the counts with one more hit of this kind, never past the cap
     */
    public static int adapt(int packed, Kind kind)
    {
        int count = count(packed, kind);
        if (count >= MAX_HITS)
            return packed;
        int shift = kind.ordinal() * BITS;
        return packed & ~(MASK << shift) | (count + 1) << shift;
    }

    /**
     * Adds damage of a kind to what it took since its last step, adapting once for each full step.
     *
     * @param pooled what the kind took since its last step
     * @param dealt  the health the blow took off
     * @param step   the health each step needs
     */
    public static Absorbed absorb(int packed, Kind kind, float pooled, float dealt, float step)
    {
        float total = pooled + Math.max(0, dealt);
        while (total >= step && count(packed, kind) < MAX_HITS)
        {
            packed = adapt(packed, kind);
            total -= step;
        }
        return new Absorbed(packed, count(packed, kind) >= MAX_HITS ? 0 : total);
    }

    /**
     * @return what is left of a hit of this kind
     */
    public static float multiplier(int packed, Kind kind)
    {
        return 1 - PER_HIT * Math.min(count(packed, kind), MAX_HITS);
    }

    /**
     * @return how many of the kind's sets of parts have grown, from 0 to 3
     */
    public static int tier(int count)
    {
        int tier = 0;
        for (int threshold : TIERS)
        {
            if (count >= threshold)
                tier++;
        }
        return tier;
    }

    /**
     * @return whether this hit just grew a new set of parts
     */
    public static boolean grewTier(int before, int after)
    {
        return tier(after) > tier(before);
    }
}
