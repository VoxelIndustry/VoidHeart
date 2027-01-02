package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a creature with eyes or ears senses, shown to the player it follows and no one else, as silhouettes through walls. The server sends a creature's
 * foes only when they change, and an empty list once its player strays out of range or it leaves the world.
 */
public final class CreatureSenses
{
    private CreatureSenses()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
    }

    static List<Integer> sense(ServerLevel level, Abomination body)
    {
        var stats = body.stats();
        double sight = body.design().has(AbominationPart.EYES) ? stats.followRange() : 0;
        double hearing = stats.hearRange();
        double reach = Math.max(sight, hearing);
        if (reach <= 0)
            return List.of();
        var found = new ArrayList<LivingEntity>();
        for (var candidate : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(reach)))
        {
            if (candidate == body || !candidate.isAlive() || !body.wantsToAttack(candidate) || !hostile(level, body.makerId(), candidate))
                continue;
            double distance = body.distanceTo(candidate);
            boolean inSight = sight > 0 && distance <= sight && body.getSensing().hasLineOfSight(candidate);
            if (SenseRules.senses(distance, sight, inSight, hearing, hearing > 0 && heard(candidate)))
                found.add(candidate);
        }
        found.sort((a, b) -> Double.compare(body.distanceToSqr(a), body.distanceToSqr(b)));
        return found.stream().map(LivingEntity::getId).toList();
    }

    public static boolean heard(LivingEntity candidate)
    {
        var motion = candidate.getDeltaMovement();
        int sinceStruck = candidate.getLastHurtByMob() == null ? SenseRules.NO_FIGHT : candidate.tickCount - candidate.getLastHurtByMobTimestamp();
        int sinceStriking = candidate.getLastHurtMob() == null ? SenseRules.NO_FIGHT : candidate.tickCount - candidate.getLastHurtMobTimestamp();
        int sinceFight = sinceStruck == SenseRules.NO_FIGHT ? sinceStriking
                : sinceStriking == SenseRules.NO_FIGHT ? sinceStruck : Math.min(sinceStruck, sinceStriking);
        return SenseRules.noisy(candidate.isSprinting(), Math.hypot(motion.x, motion.z), candidate.hurtTime > 0 ? 0 : sinceFight);
    }

    /** A monster, or anything set on a player, a mate or one of their creatures. */
    public static boolean hostile(ServerLevel level, @Nullable UUID player, LivingEntity candidate)
    {
        if ((candidate instanceof Enemy || Changelings.hostile(candidate)) && !(candidate instanceof Player))
            return true;
        return player != null && candidate instanceof Mob mob && mob.getTarget() != null && RuneAllies.allied(level, player, mob.getTarget());
    }

    static void send(ServerPlayer player, Abomination body, List<Integer> sensed)
    {
        send(player, body.getId(), sensed);
    }

    public static void send(ServerPlayer player, int sensing, List<Integer> sensed)
    {
        if (!player.hasDisconnected())
            ServerPlayNetworking.send(player, new Payload(sensing, sensed));
    }

    /**
     * @param creature the sensing creature's entity id
     * @param sensed   the ids of the foes it senses
     */
    public record Payload(int creature, List<Integer> sensed) implements CustomPacketPayload
    {
        public static final Type<Payload>                                TYPE  = new Type<>(Identifier.fromNamespaceAndPath(MODID, "creature_senses"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Payload::creature,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Payload::sensed,
                Payload::new);

        @Override
        public Type<Payload> type()
        {
            return TYPE;
        }
    }
}
