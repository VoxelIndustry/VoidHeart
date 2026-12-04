package net.voxelindustry.voidheart.common.invasion;

/**
 * What the flesh makes of a block, from a few plain traits read off it, so it takes everything breakable, builds included: soil to flesh, stone and metal
 * to gristle, wood to bone, glass to membrane, and whatever stands or hangs without a body of its own eaten away. What it can't change, a block holding
 * a block entity as a chest or a machine, or one that can't be mined, it leaves whole and grows veins over. Pure, so it is unit tested.
 */
public final class FleshPalette
{
    /**
     * What a block sounds like, which tells soil from stone from wood without a list of every block.
     */
    public enum Matter
    {
        SOIL,
        STONE,
        METAL,
        WOOD,
        GLASS,
        CLOTH
    }

    public enum Result
    {
        /** Left as it is */
        KEEP,
        /** Left whole, its open faces grown over with veins */
        COVER,
        /** Taken away, leaving air */
        EATEN,
        FLESH,
        GRISTLE,
        BONE,
        MEMBRANE;

        public boolean changes()
        {
            return this != KEEP && this != COVER;
        }

        /**
         * Whether it leaves something solid, which counts toward how deep the flesh goes.
         */
        public boolean solid()
        {
            return this.ordinal() >= FLESH.ordinal();
        }
    }

    /**
     * @param air         nothing there
     * @param liquid      a fluid of its own, as water or lava: the flesh leaves them
     * @param unbreakable can't be mined, as bedrock or the breach itself
     * @param holdsEntity holds a block entity, as a chest, a furnace or a machine, whose contents and workings must not be lost
     * @param flesh       already the breach's own
     * @param foliage     leaves, plants, crops and the like, which are eaten
     * @param bodiless    nothing to collide with, as a torch or a flower
     */
    public record Traits(boolean air, boolean liquid, boolean unbreakable, boolean holdsEntity, boolean flesh, boolean foliage, boolean bodiless, Matter matter)
    {
    }

    private FleshPalette()
    {
    }

    public static Result of(Traits traits)
    {
        if (traits.air() || traits.liquid() || traits.flesh())
            return Result.KEEP;
        if (traits.holdsEntity() || traits.unbreakable())
            return Result.COVER;
        if (traits.foliage() || traits.bodiless())
            return Result.EATEN;
        return switch (traits.matter())
        {
            case STONE, METAL -> Result.GRISTLE;
            case WOOD -> Result.BONE;
            case GLASS -> Result.MEMBRANE;
            case SOIL, CLOTH -> Result.FLESH;
        };
    }
}
