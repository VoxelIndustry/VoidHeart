package net.voxelindustry.voidheart.common.content.glebe;

/**
 * What {@link Glebe} asks of the place it grows in, so its rules stay pure: the level answers it in play, a made-up field in tests and the preview. Positions
 * are packed as {@code BlockPos.asLong} packs them.
 */
public interface GlebeGround
{
    /**
     * Whether a cell of this habit by this lineage's planter could stand at the position: on ground it may grow on, never across salt, and over built
     * materials only near the planter's own Trellis.
     */
    boolean holds(long position, Allele habit, int lineage);

    /** Whether salt lies on the straight way between two positions, so a spore or rhizome can't jump it. */
    boolean barred(long from, long to);

    /** Whether what this feed allele needs is present at the position. */
    boolean fed(long position, Allele feed);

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

    /** Whether a weed could stand where this cell does: on the ground, in the open and with nothing of its stalk over it. */
    default boolean sprouts(long position)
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
