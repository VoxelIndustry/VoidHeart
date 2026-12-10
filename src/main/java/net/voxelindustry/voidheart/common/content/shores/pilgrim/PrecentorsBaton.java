package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Precentor's Baton, carried in the relic slot ({@link PilgrimRelics}): it keeps a beat for its carrier from their first blow, at the tempo of the
 * weapon they swing, and their blows struck by hand on the beat chain and strike harder, never a projectile's ({@link BatonBeat}). The carrier's client,
 * and everyone who sees them, is told the beat at each blow that changes it, to pulse it at their crosshair and on the baton.
 * <p>
 * A blow is weighed as it is struck ({@link #weigh}) and only kept once it lands ({@link #landed}), so one a foe's guard turns away leaves the beat be.
 */
public final class PrecentorsBaton
{
    private static final int   GLINT       = 0x9CF6B5;
    /** Motes off a foe struck on the beat, more the longer the chain. */
    private static final int   MOTES       = 3;
    private static final float CHIME_PITCH = 0.8F;
    private static final float CHIME_RISE  = 0.12F;

    /** Each carrier's beat, by who they are. */
    private static final Map<UUID, BatonBeat.Keep> BEATS = new HashMap<>();

    private PrecentorsBaton()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Beat.TYPE, Beat.STREAM_CODEC);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BEATS.clear());
    }

    public static boolean carries(Player player)
    {
        return PilgrimRelics.carries(player, VoidHeartItems.PRECENTORS_BATON);
    }

    /** The carrier whose blow by hand this is, if they carry the baton. */
    private static @Nullable ServerPlayer carrier(LivingEntity foe, DamageSource source)
    {
        if (!(source.getEntity() instanceof ServerPlayer carrier) || source.getDirectEntity() != carrier || foe == carrier || !carries(carrier))
            return null;
        return carrier;
    }

    /** What a blow would make of its carrier's beat, or nothing for one the baton doesn't count. */
    public static BatonBeat.@Nullable Keep weigh(LivingEntity foe, DamageSource source)
    {
        var carrier = carrier(foe, source);
        if (carrier == null)
            return null;
        long now = carrier.level().getGameTime();
        return BatonBeat.strike(BEATS.get(carrier.getUUID()), now, BatonBeat.period(carrier.getCurrentItemAttackStrengthDelay()));
    }

    /** Keeps a blow weighed as it was struck once it has landed: its chain, a chime and motes on the beat, and every client told of a changed beat. */
    public static void landed(LivingEntity foe, DamageSource source, BatonBeat.Keep keep)
    {
        var carrier = carrier(foe, source);
        if (carrier == null)
            return;
        var was = BEATS.put(carrier.getUUID(), keep);
        if (keep.equals(was))
            return;
        var level = (ServerLevel) carrier.level();
        tell(carrier, keep, level.getGameTime());
        if (keep.chain() < 2)
            return;
        level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), VoidHeartSounds.PRECENTORS_BATON_CHIME, SoundSource.PLAYERS, 0.8F,
                CHIME_PITCH + CHIME_RISE * keep.chain());
        double y = foe.getY() + foe.getBbHeight() * 0.6;
        level.sendParticles(new DustParticleOptions(GLINT, 1), foe.getX(), y, foe.getZ(), MOTES * keep.chain(), foe.getBbWidth() * 0.4,
                foe.getBbHeight() * 0.25, foe.getBbWidth() * 0.4, 0.02);
    }

    private static void tell(ServerPlayer carrier, BatonBeat.Keep keep, long now)
    {
        var beat = new Beat(carrier.getId(), (int) (now - keep.start()), keep.period(), keep.chain());
        ServerPlayNetworking.send(carrier, beat);
        for (var watcher : PlayerLookup.tracking(carrier))
            if (watcher != carrier)
                ServerPlayNetworking.send(watcher, beat);
    }

    /** A carrier's beat as it stands after a blow: how long ago it started, its period and the chain, all in ticks but the chain. */
    public record Beat(int entity, int since, int period, int chain) implements CustomPacketPayload
    {
        public static final Type<Beat> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "baton_beat"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Beat> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Beat::entity,
                ByteBufCodecs.VAR_INT, Beat::since,
                ByteBufCodecs.VAR_INT, Beat::period,
                ByteBufCodecs.VAR_INT, Beat::chain,
                Beat::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }
}
