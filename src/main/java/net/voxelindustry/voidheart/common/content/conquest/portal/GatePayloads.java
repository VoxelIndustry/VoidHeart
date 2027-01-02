package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What happens at a portal's surface, told to whoever is near it. */
public final class GatePayloads
{
    private GatePayloads()
    {
    }

    /** Something touched the surface: whoever went on through it, or nobody for what was thrown back. */
    public record Through(BlockPos core, Vec3 at, Optional<Crosser> body, float yaw) implements CustomPacketPayload
    {
        public static final Type<Through> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_gate_through"));

        private static final Codec<Through> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("core").forGetter(Through::core),
                Vec3.CODEC.fieldOf("at").forGetter(Through::at),
                Crosser.CODEC.optionalFieldOf("body").forGetter(Through::body),
                Codec.FLOAT.fieldOf("yaw").forGetter(Through::yaw)
        ).apply(instance, Through::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Through> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

        @Override
        public Type<Through> type()
        {
            return TYPE;
        }
    }

    /** Whoever came onto the landing through another portal than this one. */
    public record Beside(BlockPos core, Crosser body) implements CustomPacketPayload
    {
        public static final Type<Beside> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_gate_beside"));

        private static final Codec<Beside> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("core").forGetter(Beside::core),
                Crosser.CODEC.fieldOf("body").forGetter(Beside::body)
        ).apply(instance, Beside::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Beside> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

        @Override
        public Type<Beside> type()
        {
            return TYPE;
        }
    }

    static void ripple(ConquestCoreTile core, Vec3 at)
    {
        tell(core, new Through(core.getBlockPos(), at, Optional.empty(), 0));
    }

    static void cross(ConquestCoreTile core, Crosser body, Vec3 at, float yaw)
    {
        tell(core, new Through(core.getBlockPos(), at, Optional.of(body), yaw));
    }

    static void beside(ConquestCoreTile core, Crosser body)
    {
        tell(core, new Beside(core.getBlockPos(), body));
    }

    private static void tell(ConquestCoreTile core, CustomPacketPayload told)
    {
        for (var player : PlayerLookup.tracking(core))
            ServerPlayNetworking.send(player, told);
    }
}
