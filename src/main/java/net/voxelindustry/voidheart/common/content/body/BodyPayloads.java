package net.voxelindustry.voidheart.common.content.body;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class BodyPayloads
{
    private BodyPayloads()
    {
    }

    /** The body key asks this of its player's body. */
    public record Act(BodyAct act) implements CustomPacketPayload
    {
        public static final Type<Act> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "body_act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(BodyAct.STREAM_CODEC, Act::act, Act::new);

        @Override
        public Type<Act> type()
        {
            return TYPE;
        }
    }

    static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Act.TYPE, (asked, context) -> Body.act(context.player(), asked.act()));
    }
}
