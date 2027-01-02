package net.voxelindustry.voidheart.common.content.body.unfinished;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BuiltInPart;
import org.jspecify.annotations.Nullable;

/** What an unfinished body can be made to grow, one at a time, each out of the reagent that gives a creature the same. */
public enum Organ implements StringRepresentable
{
    HOOKED_FEET("hooked_feet", BuiltInPart.HOOKED_LEGS),
    FINS("fins", BuiltInPart.FINS),
    HORNS("horns", BuiltInPart.HORNS),
    GLAND("gland", BuiltInPart.SPIT),
    QUILLS("quills", BuiltInPart.SPINES),
    EYES("eyes", BuiltInPart.EYES),
    EARS("ears", BuiltInPart.EARS);

    public static final Codec<Organ> CODEC = StringRepresentable.fromEnum(Organ::values);
    public static final StreamCodec<ByteBuf, Organ> STREAM_CODEC =
            ByteBufCodecs.idMapper(ByIdMap.continuous(Organ::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Organ::ordinal);

    private final String      id;
    private final BuiltInPart part;

    Organ(String id, BuiltInPart part)
    {
        this.id = id;
        this.part = part;
    }

    /** What a creature's part is on a player, or null for one no player can grow. */
    public static @Nullable Organ of(AbominationPart part)
    {
        for (var organ : values())
            if (organ.part == part.kind())
                return organ;
        return null;
    }

    @Override
    public String getSerializedName()
    {
        return id;
    }
}
