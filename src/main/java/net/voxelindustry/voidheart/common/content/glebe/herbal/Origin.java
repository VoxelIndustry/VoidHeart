package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import org.jspecify.annotations.Nullable;

/**
 * Where a strain came from, or where a gene was first met.
 *
 * @param mother one parent of a graft or a hedge cross, or the strain a sport was thrown by
 * @param father the other parent of a graft or a hedge cross
 * @param source the wild growth it was cut from
 */
public record Origin(Where where, @Nullable Genome mother, @Nullable Genome father, WildStock.@Nullable Source source)
{
    public enum Where
    {
        /** Nothing is known of it: a seed, a mate's gift, or a scion from before the Herbal. */
        SCION,
        WILD,
        GRAFT,
        /** Forced on a graft by a mutagen. Only a gene is met so. */
        MUTAGEN,
        HEDGE,
        SPORT,
        /** Cut from a glebe whose strain the Herbal never saw planted. */
        GLEBE
    }

    public static final Origin UNKNOWN = new Origin(Where.SCION, null, null, null);
    public static final Origin GLEBE   = new Origin(Where.GLEBE, null, null, null);
    static final        Origin MUTAGEN = new Origin(Where.MUTAGEN, null, null, null);

    public static Origin wild(WildStock.Source source)
    {
        return new Origin(Where.WILD, null, null, source);
    }

    public static Origin graft(Genome mother, Genome father)
    {
        return new Origin(Where.GRAFT, mother, father, null);
    }

    public static Origin hedge(@Nullable Genome mother, @Nullable Genome father)
    {
        return new Origin(Where.HEDGE, mother, father, null);
    }

    public static Origin sport(Genome of)
    {
        return new Origin(Where.SPORT, of, null, null);
    }

    /** The same place without the parents, as a gene's first meeting is kept. */
    Origin place()
    {
        return mother == null && father == null ? this : new Origin(where, null, null, source);
    }
}
