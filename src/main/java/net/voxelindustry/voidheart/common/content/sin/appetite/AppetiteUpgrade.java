package net.voxelindustry.voidheart.common.content.sin.appetite;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a Ravenous tool can learn from what it eats, ring by ring outward. One of a ring needs two of the ring inside it.
 */
public enum AppetiteUpgrade implements StringRepresentable
{
    LEAN_APPETITE(1, "ravenous_digging", true),
    TEMPERED(1, "ravenous_digging", true),
    GOLD_HUNGER(1, "ravenous_digging", true),
    SEALING_MAW(2, "loyal_tools", false),
    ORE_SCENT(2, "loyal_tools", false),
    SECOND_MOUTH(3, "loyal_tools", false);

    public static final Codec<AppetiteUpgrade> CODEC = StringRepresentable.fromEnum(AppetiteUpgrade::values);
    public static final StreamCodec<ByteBuf, AppetiteUpgrade> STREAM_CODEC = ByteBufCodecs.idMapper(id -> values()[id], Enum::ordinal);

    private final int        ring;
    private final Identifier research;
    private final boolean    built;

    /**
     * @param built whether it does anything yet, so one still being built can't be taken
     */
    AppetiteUpgrade(int ring, String research, boolean built)
    {
        this.ring = ring;
        this.research = Identifier.fromNamespaceAndPath(MODID, research);
        this.built = built;
    }

    public int ring()
    {
        return ring;
    }

    /** The research that lets a tool take it. */
    public Identifier research()
    {
        return research;
    }

    public boolean built()
    {
        return built;
    }

    public String translationKey()
    {
        return "voidheart.appetite.upgrade." + getSerializedName();
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
