package net.voxelindustry.voidheart.common.content.abomination.bell;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.CombatStance;
import net.voxelindustry.voidheart.common.content.abomination.MovementStance;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The Tending Bell's ring of stances: opened by the server at the creature rung at, and what is picked on it sent back. */
public final class BellPayloads
{
    private static final StreamCodec<ByteBuf, CombatStance>   COMBAT   = ByteBufCodecs.VAR_INT.map(
            ordinal -> CombatStance.values()[Math.clamp(ordinal, 0, CombatStance.values().length - 1)], CombatStance::ordinal);
    private static final StreamCodec<ByteBuf, MovementStance> MOVEMENT = ByteBufCodecs.VAR_INT.map(
            ordinal -> MovementStance.values()[Math.clamp(ordinal, 0, MovementStance.values().length - 1)], MovementStance::ordinal);

    /**
     * Opens the ring at a creature, as it stands now.
     *
     * @param keepsHome whether it is a guardian or labourer, which keeps to a chime rather than moving as told, and whose note the ring can take
     * @param name      the name it bears, empty for none
     */
    public record Open(int entity, CombatStance combat, MovementStance movement, boolean keepsHome, String name) implements CustomPacketPayload
    {
        public static final Type<Open> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "bell_open"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Open> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Open::entity,
                COMBAT, Open::combat,
                MOVEMENT, Open::movement,
                ByteBufCodecs.BOOL, Open::keepsHome,
                ByteBufCodecs.stringUtf8(AbominationRoster.NAME_LENGTH * 4), Open::name,
                Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** What was picked on the ring for that creature: a stance of either kind, a name, or to take up its note. */
    public record Tend(int entity, Optional<CombatStance> combat, Optional<MovementStance> movement, Optional<String> name, boolean note)
            implements CustomPacketPayload
    {
        public static final Type<Tend> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "bell_tend"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Tend> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Tend::entity,
                ByteBufCodecs.optional(COMBAT), Tend::combat,
                ByteBufCodecs.optional(MOVEMENT), Tend::movement,
                ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(AbominationRoster.NAME_LENGTH * 4)), Tend::name,
                ByteBufCodecs.BOOL, Tend::note,
                Tend::new);

        public static Tend combat(int entity, CombatStance combat)
        {
            return new Tend(entity, Optional.of(combat), Optional.empty(), Optional.empty(), false);
        }

        public static Tend movement(int entity, MovementStance movement)
        {
            return new Tend(entity, Optional.empty(), Optional.of(movement), Optional.empty(), false);
        }

        public static Tend name(int entity, String name)
        {
            return new Tend(entity, Optional.empty(), Optional.empty(), Optional.of(name), false);
        }

        public static Tend note(int entity)
        {
            return new Tend(entity, Optional.empty(), Optional.empty(), Optional.empty(), true);
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Tend tend, ServerPlayNetworking.Context context)
        {
            TendingBellItem.tend(context.player(), tend);
        }
    }

    private BellPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Open.TYPE, Open.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Tend.TYPE, Tend.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Tend.TYPE, Tend::handle);
    }
}
