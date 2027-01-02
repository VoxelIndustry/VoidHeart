package net.voxelindustry.voidheart.common.content.conquest.muster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A perch as whoever has its screen open is told of it, {@code lacking} the experience its mould still lacks for so many. */
public record PerchSight(List<Row> rows, Doctrine doctrine, String name, int pieces, int offering, int experience, int lacking, int most, boolean leaving, Component told, boolean troubled)
        implements CustomPacketPayload
{
    /** A score that can be asked for, {@code coming} those finished or on a line, {@code made} whether any line near can make it. */
    public record Row(AbominationDesign design, int count, int standing, int coming, boolean made)
    {
        private static final Codec<Row> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                AbominationDesign.CODEC.fieldOf("design").forGetter(Row::design),
                Codec.INT.fieldOf("count").forGetter(Row::count),
                Codec.INT.fieldOf("standing").forGetter(Row::standing),
                Codec.INT.fieldOf("coming").forGetter(Row::coming),
                Codec.BOOL.fieldOf("made").forGetter(Row::made)
        ).apply(instance, Row::new));
    }

    public static final PerchSight NONE = new PerchSight(List.of(), Doctrine.PLAIN, "", 0, 0, 0, 0, MusterBalance.MOST, false, Component.empty(), false);

    public static final Type<PerchSight> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "perch_sight"));

    private static final Codec<PerchSight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Row.CODEC.listOf().fieldOf("rows").forGetter(PerchSight::rows),
            Doctrine.CODEC.fieldOf("doctrine").forGetter(PerchSight::doctrine),
            Codec.STRING.fieldOf("name").forGetter(PerchSight::name),
            Codec.INT.fieldOf("pieces").forGetter(PerchSight::pieces),
            Codec.INT.fieldOf("offering").forGetter(PerchSight::offering),
            Codec.INT.fieldOf("experience").forGetter(PerchSight::experience),
            Codec.INT.fieldOf("lacking").forGetter(PerchSight::lacking),
            Codec.INT.fieldOf("most").forGetter(PerchSight::most),
            Codec.BOOL.fieldOf("leaving").forGetter(PerchSight::leaving),
            ComponentSerialization.CODEC.fieldOf("told").forGetter(PerchSight::told),
            Codec.BOOL.fieldOf("troubled").forGetter(PerchSight::troubled)
    ).apply(instance, PerchSight::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PerchSight> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public int total()
    {
        return rows.stream().mapToInt(Row::count).sum();
    }

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
