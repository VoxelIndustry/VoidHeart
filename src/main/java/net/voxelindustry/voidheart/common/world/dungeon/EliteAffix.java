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
    VOID_TOUCHED("void_touched"),

    // The Underway's machines are refitted rather than gifted: these are only ever drawn for them, and they for these

    /** Runs with its governor gone: moves faster, as a hastened elite, and aims a third faster. */
    OVERDRIVEN("overdriven"),
    /** Turns the first hits aside behind amber panes, as a warded elite's ward. */
    SCREENED("screened"),
    /** Its rubrum heart bursts a moment after it is wrecked. */
    VOLATILE("volatile"),
    /** Whoever it sees, its whole section knows of, as though a searchlight had caught them. */
    LINKED("linked"),
    /** Its blows and shots set burning. */
    SEARING("searing");

    /** The traits a living thing can be gifted, which are none of a machine's refits. */
    public static final java.util.List<EliteAffix> GIFTS = java.util.Arrays.stream(values()).filter(affix -> !affix.isRefit()).toList();
    /** A machine's refits. */
    public static final java.util.List<EliteAffix> REFITS = java.util.Arrays.stream(values()).filter(EliteAffix::isRefit).toList();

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
        return this == VAMPIRIC || this == VOID_TOUCHED || this == SEARING;
    }

    /** @return whether it is one of the Underway's refits */
    public boolean isRefit()
    {
        return ordinal() >= OVERDRIVEN.ordinal();
    }

    /** @return whether it moves its bearer faster */
    public boolean hastens()
    {
        return this == HASTENED || this == OVERDRIVEN;
    }

    /** @return whether it guards its bearer behind a ward that turns the first hits aside */
    public boolean wards()
    {
        return this == WARDED || this == SCREENED;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }
}
