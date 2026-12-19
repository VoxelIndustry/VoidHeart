package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The mod's own parts, which code tells apart through {@link AbominationPart#kind()}. Each gives a look and an ability, weighs on the blood's budget, and is
 * paid with a reagent that dungeon and Daedalus mobs drop.
 */
public enum BuiltInPart implements StringRepresentable
{
    /** A third pair of legs: quicker on the ground. */
    LEGS(PartFamily.LIMBS, 1),
    /** Hooked claws on the forelegs: harder blows. */
    CLAWS(PartFamily.WEAPONS, 1),
    /** A wide toothed jaw: a bite that hits harder, and mends a Flesh body by what it tears. */
    MAW(PartFamily.WEAPONS, 2),
    /** Sacs slung along its flanks: a labourer carries more on each trip. */
    POUCH(PartFamily.CARRIAGE, 1),
    /** A pair of jointed arms under its chest: a labourer reaps, fells and tends furnaces. */
    ARMS(PartFamily.CARRIAGE, 1),
    /** Hooks on every foot: it climbs walls as a spider does. */
    HOOKED_LEGS(PartFamily.LIMBS, 1),
    /** Fins down its back and flanks: it breathes underwater and swims fast. */
    FINS(PartFamily.LIMBS, 1),
    /** Membrane wings at its shoulders: ridden it flies, and unridden it glides, except where wings fold. */
    WINGS(PartFamily.LIMBS, 2),
    /** A broad seat over its back: a mount carries riders. Taught with the second rank rather than its family's research. */
    SADDLE_BACK(PartFamily.CARRIAGE, 1, "second_rank"),
    HORNS(PartFamily.WEAPONS, 1),
    SPINES(PartFamily.WEAPONS, 1),
    SPIT(PartFamily.WEAPONS, 2),
    /** A feeding mouth on a jutting tube, grown from a harvesting tentacle's tissue: its bites drain life to heal it, the more the bigger it is. */
    FEEDING_MOUTH(PartFamily.WEAPONS, 2),
    EYES(PartFamily.SENSES, 1),
    EARS(PartFamily.SENSES, 1),
    CARAPACE(PartFamily.SENSES, 2),
    /**
     * A strain of the Glebe rooted in the body, paid with its scion: its temper is the creature's trait while its feed is met where it stands, its yield
     * a side gift and its habit its look. One more weight for a heavy strain, see {@link GraftRules#weight}.
     */
    GRAFT(PartFamily.GROWTH, 1),
    /**
     * A sac at the throat that bellows in a fight, drawing the monsters hunting its maker, a mate or their creatures, and the idle ones that see it, onto
     * itself and holding them there. Taught by a research of its own after the senses and the second rank.
     */
    BELLOWS(PartFamily.SENSES, 2, "bellows");

    private final PartFamily family;
    private final int        weight;
    private final String     research;

    BuiltInPart(PartFamily family, int weight)
    {
        this(family, weight, family.research());
    }

    BuiltInPart(PartFamily family, int weight, String research)
    {
        this.family = family;
        this.weight = weight;
        this.research = research;
    }

    public PartFamily family()
    {
        return family;
    }

    /** The path of the research that teaches it, in the mod's namespace: its family's, but for the saddle back. */
    public String research()
    {
        return research;
    }

    /** What it weighs on the blood's budget, and how much more blood it takes. */
    public int weight()
    {
        return weight;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
