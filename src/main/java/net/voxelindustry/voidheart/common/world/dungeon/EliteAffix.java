package net.voxelindustry.voidheart.common.world.dungeon;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * The one trait an elite carries on top of its greater health and harder blows.
 */
public enum EliteAffix implements StringRepresentable
{
    /** Moves much faster. */
    HASTENED("hastened"),
    /** Turns the first hits aside, and regrows its ward when left alone. */
    WARDED("warded"),
    /** Heals from the harm it deals. */
    VAMPIRIC("vampiric"),
    /** Breaks into two lesser copies of itself when it dies. */
    SPLITTING("splitting"),
    /** Its hits wither. */
    VOID_TOUCHED("void_touched");

    public static final Codec<EliteAffix> CODEC = StringRepresentable.fromEnum(EliteAffix::values);
    public static final StreamCodec<ByteBuf, EliteAffix> STREAM_CODEC = ByteBufCodecs.idMapper(id -> values()[id], Enum::ordinal);

    private final String name;

    EliteAffix(String name)
    {
        this.name = name;
    }

    /** @return whether the trait only works through the mob's own blows or shots */
    public boolean needsBlows()
    {
        return this == VAMPIRIC || this == VOID_TOUCHED;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }
}
