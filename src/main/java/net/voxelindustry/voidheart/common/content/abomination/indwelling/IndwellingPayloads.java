package net.voxelindustry.voidheart.common.content.abomination.indwelling;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Indwelling's messages: the server tells a player which creature they see from and when they are back, and the player sends how they drive it and what
 * they do through it.
 */
public final class IndwellingPayloads
{
    private IndwellingPayloads()
    {
    }

    /** The player now sees from this creature, or from their own body again for an id of -1. */
    public record Hold(int entity) implements CustomPacketPayload
    {
        public static final Type<Hold> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "indwelling_hold"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hold> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Hold::entity, Hold::new);

        @Override
        public Type<Hold> type()
        {
            return TYPE;
        }
    }

    /** An action just taken, and how long before it can be taken again, for the hotbar to show. */
    public record Spent(int action, int ticks) implements CustomPacketPayload
    {
        public static final Type<Spent> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "indwelling_spent"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Spent> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Spent::action,
                ByteBufCodecs.VAR_INT, Spent::ticks,
                Spent::new);

        @Override
        public Type<Spent> type()
        {
            return TYPE;
        }
    }

    /** How the player drives the creature this tick: their movement keys and where they look. */
    public record Drive(float forward, float strafe, boolean jump, boolean sprint, float yaw, float pitch) implements CustomPacketPayload
    {
        public static final Drive STILL = new Drive(0, 0, false, false, 0, 0);

        public static final Type<Drive> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "indwelling_drive"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Drive> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Drive::forward,
                ByteBufCodecs.FLOAT, Drive::strafe,
                ByteBufCodecs.BOOL, Drive::jump,
                ByteBufCodecs.BOOL, Drive::sprint,
                ByteBufCodecs.FLOAT, Drive::yaw,
                ByteBufCodecs.FLOAT, Drive::pitch,
                Drive::new);

        /** Clamped to what keys can give, whatever a client sends. */
        public Drive clamped()
        {
            return new Drive(Float.isFinite(forward) ? Math.clamp(forward, -1, 1) : 0, Float.isFinite(strafe) ? Math.clamp(strafe, -1, 1) : 0, jump, sprint,
                    Float.isFinite(yaw) ? yaw : 0,
                    Float.isFinite(pitch) ? Math.clamp(pitch, -90, 90) : 0);
        }

        @Override
        public Type<Drive> type()
        {
            return TYPE;
        }
    }

    /**
     * The player acts through the creature: the action in a hotbar slot, or a bite for {@link #ATTACK}, at the creature in their crosshair if any.
     *
     * @param target the entity id in the crosshair, -1 for none
     */
    public record Act(int slot, int target) implements CustomPacketPayload
    {
        public static final int ATTACK = -1;

        public static final Type<Act> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "indwelling_act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Act::slot,
                ByteBufCodecs.VAR_INT, Act::target,
                Act::new);

        @Override
        public Type<Act> type()
        {
            return TYPE;
        }
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Hold.TYPE, Hold.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Spent.TYPE, Spent.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Drive.TYPE, Drive.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Drive.TYPE, (drive, context) -> Indwelling.drive(context.player(), drive.clamped()));
        ServerPlayNetworking.registerGlobalReceiver(Act.TYPE, (act, context) -> Indwelling.act(context.player(), act));
    }
}
