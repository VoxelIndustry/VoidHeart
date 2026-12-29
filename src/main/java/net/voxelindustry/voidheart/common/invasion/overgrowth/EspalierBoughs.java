package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCodecs;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalCodecs;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Bearing;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Seat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What an Espalier is and how it stands, saved with it and told to clients whole.
 *
 * @param seed  what its arms' heights and which side each is on are drawn from
 * @param since the game time its stage began
 * @param risen how much of it was out of the ground as it was stopped or fell
 */
public record EspalierBoughs(int seed, Stage stage, long since, float risen, List<Arm> arms)
{
    public enum Stage
    {
        RISING, STANDING, FALLING
    }

    /**
     * One of its arms.
     *
     * @param strain the lineage it is of
     * @param host   whom it bears, and {@code id} what that one goes by until the world is next loaded
     * @param since  the game time it took up its bearing, and {@code start} where it was then
     * @param aim    where its blow lands
     */
    public record Arm(Genome strain, UUID host, int id, Bearing bearing, long since, Seat start, Seat aim)
    {
        private static final Codec<Seat> SEAT = Codec.DOUBLE.listOf(3, 3).xmap(at -> new Seat(at.get(0), at.get(1), at.get(2)), seat -> List.of(seat.x(), seat.y(), seat.z()));
        private static final StreamCodec<ByteBuf, Seat> SEAT_SENT = StreamCodec.composite(ByteBufCodecs.DOUBLE, Seat::x, ByteBufCodecs.DOUBLE, Seat::y, ByteBufCodecs.DOUBLE, Seat::z,
                Seat::new);

        private static final Codec<Arm> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlebeCodecs.GENOME.fieldOf("strain").forGetter(Arm::strain),
                UUIDUtil.CODEC.fieldOf("host").forGetter(Arm::host),
                Codec.INT.xmap(at -> Bearing.values()[Math.clamp(at, 0, Bearing.values().length - 1)], Bearing::ordinal).fieldOf("bearing").forGetter(Arm::bearing),
                Codec.LONG.fieldOf("since").forGetter(Arm::since),
                SEAT.fieldOf("start").forGetter(Arm::start),
                SEAT.fieldOf("aim").forGetter(Arm::aim)
        ).apply(instance, (strain, host, bearing, since, start, aim) -> new Arm(strain, host, -1, bearing, since, start, aim)));

        private static final StreamCodec<ByteBuf, Arm> SENT = StreamCodec.composite(
                HerbalCodecs.STRAIN_SENT, Arm::strain,
                UUIDUtil.STREAM_CODEC, Arm::host,
                ByteBufCodecs.VAR_INT, Arm::id,
                ByteBufCodecs.idMapper(at -> Bearing.values()[Math.clamp(at, 0, Bearing.values().length - 1)], Bearing::ordinal), Arm::bearing,
                ByteBufCodecs.VAR_LONG, Arm::since,
                SEAT_SENT, Arm::start,
                SEAT_SENT, Arm::aim,
                Arm::new);

        Arm turned(Bearing to, long now, Seat from, Seat aim)
        {
            return new Arm(strain, host, id, to, now, from, aim);
        }

        Arm known(int as)
        {
            return new Arm(strain, host, as, bearing, since, start, aim);
        }

        /** Whether it can still strike. */
        public boolean able()
        {
            return bearing != Bearing.BARE && bearing != Bearing.DROOPING;
        }
    }

    private static final Codec<EspalierBoughs> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("seed").forGetter(EspalierBoughs::seed),
            Codec.INT.xmap(at -> Stage.values()[Math.clamp(at, 0, Stage.values().length - 1)], Stage::ordinal).fieldOf("stage").forGetter(EspalierBoughs::stage),
            Codec.LONG.fieldOf("since").forGetter(EspalierBoughs::since),
            Codec.FLOAT.fieldOf("risen").forGetter(EspalierBoughs::risen),
            Arm.CODEC.listOf(EspalierShape.ARMS, EspalierShape.ARMS).fieldOf("arms").forGetter(EspalierBoughs::arms)
    ).apply(instance, EspalierBoughs::new));

    private static final StreamCodec<ByteBuf, EspalierBoughs> SENT = StreamCodec.composite(
            ByteBufCodecs.INT, EspalierBoughs::seed,
            ByteBufCodecs.idMapper(at -> Stage.values()[Math.clamp(at, 0, Stage.values().length - 1)], Stage::ordinal), EspalierBoughs::stage,
            ByteBufCodecs.VAR_LONG, EspalierBoughs::since,
            ByteBufCodecs.FLOAT, EspalierBoughs::risen,
            Arm.SENT.apply(ByteBufCodecs.list()), EspalierBoughs::arms,
            EspalierBoughs::new);

    static final AttachmentType<EspalierBoughs> BOUGHS = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "espalier_boughs"),
            builder -> builder.persistent(CODEC).syncWith(SENT, AttachmentSyncPredicate.all()));

    static void register()
    {
    }

    EspalierBoughs with(int arm, Arm as)
    {
        var all = new ArrayList<>(arms);
        all.set(arm, as);
        return new EspalierBoughs(seed, stage, since, risen, List.copyOf(all));
    }

    EspalierBoughs turned(Stage to, long now, float risen)
    {
        return new EspalierBoughs(seed, to, now, risen, arms);
    }

    /** How many of its arms still bear somebody. */
    public int laden()
    {
        return (int) arms.stream().filter(arm -> arm.bearing != Bearing.BARE).count();
    }
}
