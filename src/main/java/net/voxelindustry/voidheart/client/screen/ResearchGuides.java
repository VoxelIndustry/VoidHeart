package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.crystal.CradleResearch;

import java.util.Map;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Guide pages of the repository: pages that gather what several researches teach into one place, linked from their text as {@code <<crystal_habits>>}.
 * Each is opened by a research, and stays Unknown while that research is hidden.
 */
final class ResearchGuides
{
    static final Identifier CRYSTAL_HABITS = Identifier.fromNamespaceAndPath(MODID, "crystal_habits");

    private static final Map<Identifier, Identifier> OWNERS = Map.of(CRYSTAL_HABITS, CradleResearch.CRYSTAL_CRADLE);

    private ResearchGuides()
    {
    }

    /** The research a guide belongs to, or empty for no guide by that name. */
    static Optional<Identifier> ownerOf(Identifier guide)
    {
        return Optional.ofNullable(OWNERS.get(guide));
    }

    static String titleKey(Identifier guide)
    {
        return "voidheart.guide." + guide.getPath();
    }
}
