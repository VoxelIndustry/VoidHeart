package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A portal as whoever has its hold open is told of it, {@code dark} being the Void it holds, {@code room} none once its land drinks no more,
 * {@code allied} whether they may have it hauled, {@code portals} how many stand onto that world, and {@code joins} the wars it could be opened onto.
 */
public record GateSight(Optional<WorldSpec> world, int dark, int lacking, int room, boolean allied, Optional<HaulSight> haul, Component told, boolean troubled,
                        int portals, List<Joinable> joins)
        implements CustomPacketPayload
{
    /** A war another portal may be opened onto, {@code whose} being blank for one of whoever asks. */
    public record Joinable(long war, String whose, WorldSpec world)
    {
        private static final Codec<Joinable> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("war").forGetter(Joinable::war),
                Codec.STRING.fieldOf("whose").forGetter(Joinable::whose),
                WorldSpec.CODEC.fieldOf("world").forGetter(Joinable::world)
        ).apply(instance, Joinable::new));
    }

    public static final GateSight NONE = new GateSight(Optional.empty(), 0, 0, 0, false, Optional.empty(), Component.empty(), false, 0, List.of());

    public static final Type<GateSight> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_gate_sight"));

    private static final Codec<GateSight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            WorldSpec.CODEC.optionalFieldOf("world").forGetter(GateSight::world),
            Codec.INT.fieldOf("void").forGetter(GateSight::dark),
            Codec.INT.fieldOf("lacking").forGetter(GateSight::lacking),
            Codec.INT.fieldOf("room").forGetter(GateSight::room),
            Codec.BOOL.fieldOf("allied").forGetter(GateSight::allied),
            HaulSight.CODEC.optionalFieldOf("haul").forGetter(GateSight::haul),
            ComponentSerialization.CODEC.fieldOf("told").forGetter(GateSight::told),
            Codec.BOOL.fieldOf("troubled").forGetter(GateSight::troubled),
            Codec.INT.fieldOf("portals").forGetter(GateSight::portals),
            Joinable.CODEC.listOf().fieldOf("joins").forGetter(GateSight::joins)
    ).apply(instance, GateSight::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GateSight> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
