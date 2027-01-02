package net.voxelindustry.voidheart.common.content.body;

import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import io.netty.buffer.ByteBuf;
import net.minecraft.sounds.SoundEvent;

import java.util.function.Supplier;

/** What a player may have their body made into, each eaten once and borne for good beside the others. */
public enum BodyExtension implements StringRepresentable
{
    FAR_HAND("far_hand", () -> VoidHeartSounds.FAR_HAND_TAKEN),
    SHED_SKIN("shed_skin", () -> VoidHeartSounds.SHED_SKIN_TAKEN),
    BEARING("bearing", () -> VoidHeartSounds.BEARING_TAKEN),
    UNFINISHED_FLESH("unfinished_flesh", () -> VoidHeartSounds.UNFINISHED_FLESH_TAKEN);

    public static final Codec<BodyExtension> CODEC = StringRepresentable.fromEnum(BodyExtension::values);
    public static final StreamCodec<ByteBuf, BodyExtension> STREAM_CODEC =
            ByteBufCodecs.idMapper(ByIdMap.continuous(BodyExtension::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), BodyExtension::ordinal);

    private final String               id;
    private final Supplier<SoundEvent> taken;

    BodyExtension(String id, Supplier<SoundEvent> taken)
    {
        this.id = id;
        this.taken = taken;
    }

    @Override
    public String getSerializedName()
    {
        return id;
    }

    public SoundEvent takenSound()
    {
        return taken.get();
    }
}
