package net.voxelindustry.voidheart.common.content.conquest.muster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The roads near whoever holds a waymark, where that one would be set down and the mark or perch it would go on from. */
public record RoadSight(List<Leg> legs, Optional<BlockPos> set, Optional<BlockPos> last) implements CustomPacketPayload
{
    /** The way from one mark to the next, whole if it gets there and laid if it is there already. */
    public record Leg(List<Vec3> points, BlockPos to, boolean whole, boolean laid)
    {
        private static final Codec<Leg> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3.CODEC.listOf().fieldOf("points").forGetter(Leg::points),
                BlockPos.CODEC.fieldOf("to").forGetter(Leg::to),
                Codec.BOOL.fieldOf("whole").forGetter(Leg::whole),
                Codec.BOOL.fieldOf("laid").forGetter(Leg::laid)
        ).apply(instance, Leg::new));
    }

    public static final RoadSight NONE = new RoadSight(List.of(), Optional.empty(), Optional.empty());

    public static final Type<RoadSight> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "road_sight"));

    private static final Codec<RoadSight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Leg.CODEC.listOf().fieldOf("legs").forGetter(RoadSight::legs),
            BlockPos.CODEC.optionalFieldOf("set").forGetter(RoadSight::set),
            BlockPos.CODEC.optionalFieldOf("last").forGetter(RoadSight::last)
    ).apply(instance, RoadSight::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RoadSight> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
