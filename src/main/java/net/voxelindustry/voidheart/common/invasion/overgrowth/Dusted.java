package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a Suitor's dust makes of a creature: one asleep on its feet, whatever it is.
 *
 * @param since the game time it came to this
 */
public record Dusted(Phase phase, long since)
{
    public enum Phase implements StringRepresentable
    {
        /** Standing where it was caught while its eyes fall shut. */
        DROWSING,
        /** Walking after the Suitor. */
        FOLLOWING,
        /** Lying in a pod. */
        LYING,
        /** Its eyes coming open where it stands, itself again in a moment. */
        WAKING,
        /** Getting up out of a pod, itself again in a moment as well. */
        RISING;

        private static final Codec<Phase> CODEC = StringRepresentable.fromEnum(Phase::values);
        private static final StreamCodec<ByteBuf, Phase> SENT = ByteBufCodecs.idMapper(id -> values()[Math.clamp(id, 0, values().length - 1)], Phase::ordinal);

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** How long its eyes take to fall shut, and how long it takes to lie down or to get up, in ticks. */
    public static final int DROWSES = 40, LIES = 20, WAKES = 20;

    private static final Codec<Dusted> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Phase.CODEC.fieldOf("phase").forGetter(Dusted::phase),
            Codec.LONG.fieldOf("since").forGetter(Dusted::since)
    ).apply(instance, Dusted::new));

    private static final StreamCodec<ByteBuf, Dusted> SENT = StreamCodec.composite(Phase.SENT, Dusted::phase, ByteBufCodecs.VAR_LONG, Dusted::since, Dusted::new);

    public static final AttachmentType<Dusted> DUSTED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "dusted"),
            builder -> builder.persistent(CODEC).syncWith(SENT, AttachmentSyncPredicate.all()));

    /** Loads the attachment with the mod: a client is only ever sent those known before it joined. */
    static void register()
    {
    }
}
