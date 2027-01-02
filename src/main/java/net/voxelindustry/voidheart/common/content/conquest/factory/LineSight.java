package net.voxelindustry.voidheart.common.content.conquest.factory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A line as whoever has its screen open is told of it, or the one station alone where it stands on no drum's line.
 *
 * @param troubles for each score laid in the drum why the line can't make it, empty for one it can and for a bare place
 */
public record LineSight(boolean onLine, List<Stop> stops, List<Hung> bodies, List<Component> troubles) implements CustomPacketPayload
{
    /** @param worked beats spent on what hangs in it, -1 while it works on nothing */
    public record Stop(Station station, int cell, BlockPos foot, int worked, Optional<Component> lack, Map<EssenceType, Integer> essence, long charge, long room)
    {
        private static final Codec<Stop> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Station.CODEC.fieldOf("station").forGetter(Stop::station),
                Codec.INT.fieldOf("cell").forGetter(Stop::cell),
                BlockPos.CODEC.fieldOf("foot").forGetter(Stop::foot),
                Codec.INT.fieldOf("worked").forGetter(Stop::worked),
                ComponentSerialization.CODEC.optionalFieldOf("lack").forGetter(Stop::lack),
                Codec.unboundedMap(EssenceRegistry.ASPECT_CODEC, Codec.INT).fieldOf("essence").forGetter(Stop::essence),
                Codec.LONG.fieldOf("charge").forGetter(Stop::charge),
                Codec.LONG.fieldOf("room").forGetter(Stop::room)
        ).apply(instance, Stop::new));
    }

    public record Hung(int cell, HungBody.Stage stage)
    {
        private static final Codec<Hung> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("cell").forGetter(Hung::cell),
                HungBody.Stage.CODEC.fieldOf("stage").forGetter(Hung::stage)
        ).apply(instance, Hung::new));
    }

    public static final LineSight NONE = new LineSight(false, List.of(), List.of(), List.of());

    public static final Type<LineSight> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "line_sight"));

    private static final Codec<LineSight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("on_line").forGetter(LineSight::onLine),
            Stop.CODEC.listOf().fieldOf("stops").forGetter(LineSight::stops),
            Hung.CODEC.listOf().fieldOf("bodies").forGetter(LineSight::bodies),
            ComponentSerialization.CODEC.listOf().fieldOf("troubles").forGetter(LineSight::troubles)
    ).apply(instance, LineSight::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, LineSight> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
