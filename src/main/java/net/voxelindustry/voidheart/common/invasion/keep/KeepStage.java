package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * What a keep has raised, in order. Each stage stands from a number of minutes on its clock.
 */
public enum KeepStage implements StringRepresentable
{
    KEEP("keep", 0),
    CURTAIN("curtain", KeepBalance.CURTAIN_MINUTES),
    ARMAMENT("armament", KeepBalance.ARMAMENT_MINUTES),
    CITY("city", KeepBalance.CITY_MINUTES),
    HANGAR("hangar", KeepBalance.HANGAR_MINUTES);

    public static final Codec<KeepStage> CODEC = StringRepresentable.fromEnum(KeepStage::values);

    private final String name;
    private final double fromMinutes;

    KeepStage(String name, double fromMinutes)
    {
        this.name = name;
        this.fromMinutes = fromMinutes;
    }

    /**
     * Minutes on the keep's clock from which this stage stands.
     */
    public double fromMinutes()
    {
        return fromMinutes;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }
}
