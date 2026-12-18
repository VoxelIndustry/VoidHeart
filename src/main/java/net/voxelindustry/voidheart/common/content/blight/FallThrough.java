package net.voxelindustry.voidheart.common.content.blight;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The warp spear's art: while the hole it opened is open, its thrower right clicks with an empty main hand and falls through it, see
 * {@link ThrownBlightSpear#fallThrough}. Vanilla sends nothing for an empty hand used at the air, so the client asks with {@link Request}.
 */
public final class FallThrough
{
    /** How far from its thrower a hole may be and still be fallen through: further than any throw carries. */
    public static final double REACH = 160;
    /** How far from where its thrower fell from others still see them go. */
    public static final double SEEN  = 64;

    /** Its thrower asking to fall through their open hole. */
    public record Request() implements CustomPacketPayload
    {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "fall_through"));

        public static final StreamCodec<FriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** The server refused a thrower's fall, nowhere in the hole having room for them, so their client stops the fall it began. */
    public record Refused() implements CustomPacketPayload
    {
        public static final Type<Refused> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "fall_refused"));

        public static final StreamCodec<FriendlyByteBuf, Refused> STREAM_CODEC = StreamCodec.unit(new Refused());

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** A thrower fell through their hole from where they stood, for the ground opening there and, on their own client, their fall. */
    public record Fell(int thrower, Vec3 from) implements CustomPacketPayload
    {
        public static final Type<Fell> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "fell_through"));

        public static final StreamCodec<FriendlyByteBuf, Fell> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fell::thrower,
                Vec3.STREAM_CODEC, Fell::from,
                Fell::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private FallThrough()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE, Request.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fell.TYPE, Fell.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Refused.TYPE, Refused.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (request, context) ->
        {
            var player = context.player();
            if (!player.isAlive())
                return;
            var spear = player.getMainHandItem().isEmpty() && !player.isSpectator() ? openHole(player) : null;
            if (spear == null || !spear.fallThrough(player))
                ServerPlayNetworking.send(player, new Refused());
        });
    }

    /** Tells everyone near where the thrower fell from, and the thrower wherever they now stand. */
    static void fell(ServerLevel level, ServerPlayer thrower, Vec3 from)
    {
        var fell = new Fell(thrower.getId(), from);
        for (var player : PlayerLookup.around(level, from, SEEN))
            if (player != thrower)
                ServerPlayNetworking.send(player, fell);
        ServerPlayNetworking.send(thrower, fell);
    }

    /** The warp spear this player threw whose hole is open, on either side, or null. */
    public static @Nullable ThrownBlightSpear openHole(Player player)
    {
        var holes = player.level().getEntities(EntityTypeTest.forClass(ThrownBlightSpear.class), player.getBoundingBox().inflate(REACH),
                spear -> spear.getType() == VoidHeartEntities.THROWN_BLIGHT_SPEAR && spear.isWarp() && spear.isHoleOpen() && spear.getOwner() == player);
        return holes.isEmpty() ? null : holes.getFirst();
    }
}
