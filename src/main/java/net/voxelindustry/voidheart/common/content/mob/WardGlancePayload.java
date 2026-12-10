package net.voxelindustry.voidheart.common.content.mob;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A blow turned aside by a warded elite's ward, sent to everyone who sees it so they draw the shards where it glanced off.
 *
 * @param at      where the blow met the ward
 * @param outward the way the shards fly, toward where the blow came from
 * @param broken  whether that was the ward's last charge
 */
public record WardGlancePayload(int entityId, Vec3 at, Vec3 outward, boolean broken, int seed) implements CustomPacketPayload
{
    public static final Type<WardGlancePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "ward_glance"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WardGlancePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WardGlancePayload::entityId,
            Vec3.STREAM_CODEC, WardGlancePayload::at,
            Vec3.STREAM_CODEC, WardGlancePayload::outward,
            ByteBufCodecs.BOOL, WardGlancePayload::broken,
            ByteBufCodecs.INT, WardGlancePayload::seed,
            WardGlancePayload::new);

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<WardGlancePayload> type()
    {
        return TYPE;
    }
}
