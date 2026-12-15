package net.voxelindustry.voidheart.common.content.beam;

/**
 * How a Shatter Forge's tracks are built. Forges raised before the conduit columns keep the frame they were built on.
 */
public enum ForgeFrame
{
    /**
     * Monolith columns, a pair every three blocks, a single pillar holding the one ingredient.
     */
    OLD(3, 32, false),
    /**
     * Conduit columns, a pair every four blocks, so a track crossing another meets it in the middle of a gap, clear of both rows. Every track may end at
     * a pillar holding one of the ingredients.
     */
    GRAVEN(4, 41, true);

    private final int     pitch;
    private final int     maxTrackLength;
    private final boolean manyIngredients;

    ForgeFrame(int pitch, int maxTrackLength, boolean manyIngredients)
    {
        this.pitch = pitch;
        this.maxTrackLength = maxTrackLength;
        this.manyIngredients = manyIngredients;
    }

    /**
     * @return the distance from one pair's row to the next, the conduits between them one less
     */
    public int pitch()
    {
        return pitch;
    }

    /**
     * @return how far from its origin a track looks for its emitter
     */
    public int maxTrackLength()
    {
        return maxTrackLength;
    }

    /**
     * @return the most pairs one track can hold
     */
    public int maxTrackPairs()
    {
        return (maxTrackLength - 1) / pitch;
    }

    public boolean manyIngredients()
    {
        return manyIngredients;
    }

    /**
     * An old forge still takes conduits standing in for its monoliths, since monoliths are no longer made.
     */
    public boolean isColumn(BeamNodeKind kind)
    {
        return kind == BeamNodeKind.CONDUIT || this == OLD && kind == BeamNodeKind.MONOLITH;
    }

    /**
     * @return what a new column is built of
     */
    public BeamNodeKind column()
    {
        return this == OLD ? BeamNodeKind.MONOLITH : BeamNodeKind.CONDUIT;
    }
}
