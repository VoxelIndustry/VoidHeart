package net.voxelindustry.voidheart.common.content.glebe;

/**
 * What {@link Glebe} asks of the place it grows in, so its rules stay pure: the level answers it in play, a made-up field in tests and the preview. Positions
 * are packed as {@code BlockPos.asLong} packs them.
 */
public interface GlebeGround
{
    long[] NO_TRELLISES = {};

    /**
     * Whether a cell of this habit by this lineage's planter could stand at the position: on ground it may grow on, never across salt, and over built
     * materials only near the planter's own Trellis.
     */
    boolean holds(long position, Allele habit, int lineage);

    /** Whether a creeper could hold on there by a wall or an overhang, a stalk it would climb not counting: what makes a place ask for one. */
    default boolean walled(long position, int lineage)
    {
        return holds(position, Allele.CREEPER, lineage);
    }

    /** Whether salt lies on the straight way between two positions, so a spore or rhizome can't jump it. */
    boolean barred(long from, long to);

    /** Whether the place itself meets this feed allele at the position. What strains lend each other is the glebe's to say, see {@link GlebeStoreys}. */
    boolean fed(long position, Allele feed);

    /** Whether nothing but soil, air and growth lies between a root and a cell somewhere over it, so what the root carries comes up to it. */
    default boolean opens(long root, long position)
    {
        return true;
    }

    /** Whether enough of a feed the place gives at one position comes through the root carrying it to feed a cell at another: a carried draw has to be met too. */
    default boolean carries(long source, long position, Allele feed)
    {
        return true;
    }

    /** Whether two lineages are one side's, a planter's or their covenant's, whose Armed cells keep their heads apart and whose strains cross in hedges. */
    default boolean sameSide(int lineage, int other)
    {
        return lineage == other;
    }

    /**
     * Whether two lineages were planted by different members of one covenant, so neither takes the other's ground nor feeds on it. A planter's own strains
     * still contest each other.
     */
    default boolean mates(int lineage, int other)
    {
        return false;
    }

    /**
     * Whether a place still bears the mark of what befell it lately: feet crossing it, things lying or dying on it, or ripe cells cut away. Only
     * {@link Pressure#TREAD}, {@link Pressure#LITTER} and {@link Pressure#BLADE} are ever asked for.
     */
    default boolean marked(long position, Pressure pressure)
    {
        return false;
    }

    /** Whether what a place asks shapes the sports of this lineage, once its planter knows a strain can be pushed. */
    default boolean shapes(int lineage)
    {
        return true;
    }

    /** Whether Teeming lies dormant at the position, so a strain planted there that shows it grows as a plain Drifting one. */
    default boolean dormant(long position)
    {
        return false;
    }

    /** Whether a new strain of this lineage springing at the position may carry Teeming, given a garden round it that would slip it in. */
    default boolean conceives(int lineage, long position)
    {
        return false;
    }

    /** Whether a weed could stand where this cell does: on the ground, in the open and with nothing of its stalk over it. */
    default boolean sprouts(long position)
    {
        return true;
    }

    /** Where Trellises stand, which the hedges of strains meeting at them are trained to. */
    default long[] trellises()
    {
        return NO_TRELLISES;
    }

    /** Whether the Trellis there serves whoever planted the lineage. */
    default boolean trains(long trellis, int lineage)
    {
        return true;
    }

    /**
     * The odds a fed cell here ripens one step further on a step, faster than its feed alone would have it, as a Void-fed cell whose draw is met does and
     * a Ley-fed one by a Ley Grower; 0 for none.
     */
    default double quickening(long position, Allele feed)
    {
        return 0;
    }
}
