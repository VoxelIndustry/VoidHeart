package net.voxelindustry.voidheart.common.energy.distil;

import org.jspecify.annotations.Nullable;

/**
 * The ladder a Distilling Pit climbs down, one rung per band, rarest at the bottom. Each band takes the rung above it and adds void energy. Pure, so
 * the prices are tested without the essence registry; the rungs match essences by name.
 */
public enum DistillRung
{
    STILLNESS(0, DistillBalance.STILLNESS_ENERGY, DistillBalance.COIL_ENERGY),
    FIERY(DistillBalance.INPUT, DistillBalance.FIERY_ENERGY, DistillBalance.COIL_ENERGY),
    SUFFERING(DistillBalance.INPUT, DistillBalance.SUFFERING_ENERGY, DistillBalance.COIL_ENERGY),
    OFFERING(DistillBalance.INPUT, DistillBalance.OFFERING_ENERGY, DistillBalance.COIL_ENERGY),
    VOID(DistillBalance.INPUT, DistillBalance.VOID_ENERGY, DistillBalance.COIL_ENERGY),
    CONTRAVOID(DistillBalance.CONTRAVOID_INPUT, DistillBalance.CONTRAVOID_ENERGY, DistillBalance.CONTRAVOID_COIL_ENERGY);

    private final int    input;
    private final double energy;
    private final double coilEnergy;

    DistillRung(int input, double energy, double coilEnergy)
    {
        this.input = input;
        this.energy = energy;
        this.coilEnergy = coilEnergy;
    }

    /**
     * @param band from 0, the shallowest
     */
    public static @Nullable DistillRung ofBand(int band)
    {
        return band >= 0 && band < values().length ? values()[band] : null;
    }

    public int band()
    {
        return ordinal();
    }

    /**
     * The rung its band takes in, null for Stillness, which is distilled from void energy alone.
     */
    public @Nullable DistillRung above()
    {
        return ofBand(ordinal() - 1);
    }

    /**
     * Units of {@link #above()} taken for each unit made.
     */
    public int input()
    {
        return input;
    }

    /**
     * Void energy the band adds per unit, at the Steady pace with no catalyst.
     */
    public double energy()
    {
        return energy;
    }

    /**
     * Void energy per unit counting every band above it, at the Steady pace with no catalyst: what a unit costs from void energy alone.
     */
    public double totalEnergy()
    {
        var above = above();
        return energy + (above == null ? 0 : input * above.totalEnergy());
    }

    /**
     * The band's draw cap at the Steady pace, coils past {@link DistillBalance#MAX_COILS} adding nothing.
     */
    public double cap(int coils)
    {
        return Math.clamp(coils, 0, DistillBalance.MAX_COILS) * coilEnergy;
    }

    /**
     * Whether the band distils only over a tainted node, at a pace set by its taint, and taints it further.
     */
    public boolean tainting()
    {
        return this == CONTRAVOID;
    }
}
