package net.voxelindustry.voidheart.common.content.shatterforge;

import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.Comparator;
import java.util.List;

/**
 * One thing a forge's build lacks to run a recipe.
 *
 * @param need    pillars or pairs the recipe asks, the forge's own pair counted; else 0
 * @param have    pillars or pairs the build holds, the forge's own pair counted; else 0
 * @param aspects the essences its beam falls short of; else empty
 */
public record ForgeLack(Kind kind, int need, int have, List<EssenceType> aspects)
{
    public enum Kind
    {
        /** The build itself doesn't stand. */
        BROKEN,
        /** An old forge takes one ingredient, and the recipe asks several. */
        ONE_INGREDIENT,
        /** Fewer source pillars than the recipe has ingredients. */
        PILLARS,
        /** Fewer column pairs than the recipe asks. */
        PAIRS,
        /** The beam carries too little of an essence, and too little untuned to attune to it. */
        ASPECTS
    }

    /** What two builds lack for one recipe, the build nearest to running it first. */
    public static final Comparator<List<ForgeLack>> NEAREST_FIRST = Comparator.<List<ForgeLack>>comparingInt(lacks -> lacks.stream().anyMatch(ForgeLack::needsAnotherForge) ? 1 : 0)
            .thenComparingInt(List::size)
            .thenComparingInt(lacks -> lacks.stream().mapToInt(lack -> lack.need() - lack.have() + lack.aspects().size()).sum());

    static ForgeLack of(Kind kind)
    {
        return new ForgeLack(kind, 0, 0, List.of());
    }

    static ForgeLack tooFew(Kind kind, int need, int have)
    {
        return new ForgeLack(kind, need, have, List.of());
    }

    static ForgeLack aspects(List<EssenceType> aspects)
    {
        return new ForgeLack(Kind.ASPECTS, 0, 0, List.copyOf(aspects));
    }

    private boolean needsAnotherForge()
    {
        return kind == Kind.BROKEN || kind == Kind.ONE_INGREDIENT;
    }
}
