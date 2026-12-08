package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;

import java.util.List;

/**
 * The two crystals the Geode Reliquary's geodes grow. Memoriam stays a chest find.
 */
public enum GeodeCrystal implements StringRepresentable
{
    AZURIUM(CrystalKind.AZURIUM, List.of(CrystalHabit.CLEAR, CrystalHabit.SEARING, CrystalHabit.STILL)),
    RUBRUM(CrystalKind.RUBRUM, List.of(CrystalHabit.SEARING, CrystalHabit.STILL));

    private final CrystalKind kind;
    private final List<CrystalHabit> foundHabits;

    GeodeCrystal(CrystalKind kind, List<CrystalHabit> foundHabits)
    {
        this.kind = kind;
        this.foundHabits = foundHabits;
    }

    public CrystalKind kind()
    {
        return kind;
    }

    /**
     * The middle game's habits this crystal can be found already carrying: Clear, Searing and Still. Deep, Wrung, Fouled and Scoured stay made by players.
     */
    public List<CrystalHabit> foundHabits()
    {
        return foundHabits;
    }

    /**
     * How a burst of this crystal reads: azure or rubrum pink.
     */
    public int color()
    {
        return this == AZURIUM ? 0x5FB8F0 : 0xF0507E;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase();
    }
}
