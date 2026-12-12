package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.resources.Identifier;

import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Where a creature's wings stay folded: the dungeons dimension, which holds every armillary dungeon, the mausoleums and the sanctums, and the Daedalus
 * dimension, which holds its districts, the Underway and the ateliers. Everywhere else, the overworld, the Nether, the End and the pockets among them, wings
 * open. Pure, so the rule is unit tested.
 */
public final class WingFold
{
    private static final Set<Identifier> FOLDED = Set.of(Identifier.fromNamespaceAndPath(MODID, "dungeons"), Identifier.fromNamespaceAndPath(MODID, "daedalus"));

    private WingFold()
    {
    }

    public static boolean folds(Identifier dimension)
    {
        return FOLDED.contains(dimension);
    }
}
