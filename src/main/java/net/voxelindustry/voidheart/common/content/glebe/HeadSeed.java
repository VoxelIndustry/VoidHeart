package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The seeds the head mobs of the bubbles leave, one rare gene each, after what the creature is or does. Named after their entities. Between them they give
 * every gene wild growth hides now and then and never shows.
 */
public enum HeadSeed
{
    TREANT(Allele.CANOPY),
    CAP_MOTHER(Allele.PARASITIC),
    /** Sings its bubble's Fallen into line. */
    CANTOR(Allele.SOPORIFIC),
    /** Runs hot, and what grows round its presses hides it too. */
    FOREMAN(Allele.SAP),
    /** Waits in rooms it has trapped. */
    SENESCHAL(Allele.ARMED),
    /** A dark core that draws everything in. */
    UNDERTOW(Allele.SHADE),
    /** Bells that live only as long as they hang together. */
    COLONY_BELL(Allele.SYMBIONT),
    AUROCHS(Allele.NOURISHING),
    /** Never keeps one coat. */
    SANDCLAD(Allele.WILD),
    PENITENT(Allele.HUNGRY),
    /** Grows gems out of what it grazes. */
    PEACOCK(Allele.ESSENCE),
    /** Takes others' places. */
    UNDERSTUDY(Allele.OVERGROWS),
    /** Feeds on what it has dropped. */
    LAMMERGEIER(Allele.CARRION);

    public final Allele gene;

    HeadSeed(Allele gene)
    {
        this.gene = gene;
    }

    /** The seed a creature of this type may leave, or null for one that leaves none. */
    static @Nullable HeadSeed of(Identifier entity)
    {
        if (!entity.getNamespace().equals(MODID))
            return null;
        for (var seed : values())
        {
            if (seed.name().toLowerCase(Locale.ROOT).equals(entity.getPath()))
                return seed;
        }
        return null;
    }
}
