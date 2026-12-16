package net.voxelindustry.voidheart.common.content.abomination;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * Which bodies take a graft and what it weighs. Earth takes any strain; Flesh only one whose habit, feed and temper suit a body of meat; Metal, with no
 * soil to hold roots, and an addon's form take none. A graft weighs one on the blood's budget, and one more for a strain heavier than
 * {@link #HEAVY_STRAIN}. Pure, so it is unit tested.
 */
public final class GraftRules
{
    /** A strain whose expressed genes weigh more than this weighs two on the blood's budget. */
    public static final int HEAVY_STRAIN = 8;

    /** What Flesh takes at each locus it is particular about; the others it takes as they come. */
    static final Set<Allele> FLESH_HABITS  = EnumSet.of(Allele.ROOT, Allele.CREEPER);
    static final Set<Allele> FLESH_FEEDS   = EnumSet.of(Allele.CARRION, Allele.SEEP);
    static final Set<Allele> FLESH_TEMPERS = EnumSet.of(Allele.HUNGRY, Allele.NOURISHING, Allele.THORNED);

    private GraftRules()
    {
    }

    /** Whether a body of this form takes a graft of this strain. */
    public static boolean fits(@Nullable BuiltInForm form, Genome strain)
    {
        if (form == null)
            return false;
        return switch (form)
        {
            case EARTH -> true;
            case FLESH -> FLESH_HABITS.contains(strain.expressed(Locus.HABIT)) && FLESH_FEEDS.contains(strain.expressed(Locus.FEED))
                          && FLESH_TEMPERS.contains(strain.expressed(Locus.TEMPER));
            case METAL -> false;
        };
    }

    /** What a graft of this strain weighs on the blood's budget. */
    public static int weight(Genome strain)
    {
        return strain.weight() > HEAVY_STRAIN ? 2 : 1;
    }
}
