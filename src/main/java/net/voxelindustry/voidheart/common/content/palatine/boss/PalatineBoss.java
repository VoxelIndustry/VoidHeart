package net.voxelindustry.voidheart.common.content.palatine.boss;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** The three the palatine halls hold back until they are called on. */
public enum PalatineBoss implements StringRepresentable
{
    SENESCHAL("seneschal"),
    FORGE_MASTER("forge_master"),
    QUICKENING("quickening");

    public static final Codec<PalatineBoss> CODEC = StringRepresentable.fromEnum(PalatineBoss::values);

    private final String id;

    PalatineBoss(String id)
    {
        this.id = id;
    }

    public String id()
    {
        return id;
    }

    int bit()
    {
        return 1 << ordinal();
    }

    @Override
    public String getSerializedName()
    {
        return id;
    }
}
