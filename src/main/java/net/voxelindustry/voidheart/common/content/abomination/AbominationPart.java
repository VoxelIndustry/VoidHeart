package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * A part built into a body. Each gives a look and an ability, weighs on the blood's budget, and is paid with a reagent that dungeon and Daedalus mobs drop.
 */
public enum AbominationPart implements StringRepresentable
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
    ARMS(PartFamily.CARRIAGE, 1);

    public static final Codec<AbominationPart> CODEC = StringRepresentable.fromEnum(AbominationPart::values);

    private final PartFamily family;
    private final int        weight;

    AbominationPart(PartFamily family, int weight)
    {
        this.family = family;
        this.weight = weight;
    }

    public PartFamily family()
    {
        return family;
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
