package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Nightjar's Mask, of the keeper that goes through whatever flies. Falling or gliding fast, its wearer goes through the foes in their way, striking each
 * once a stoop, harder the faster they go ({@link MaskStoop}), and the fall that led there is forgiven them. A foe in the air is driven to the ground and
 * kept there a while. Nothing of it is saved.
 */
public final class NightjarsMask
{
    private static final int INK = 12;

    /** A wearer's way so far: where they were last tick, whom this stoop went through and until when a landing is forgiven them. */
    private static final class Way
    {
        private ServerLevel     level;
        private Vec3            at;
        private boolean         stooping;
        private long            forgiven;
        private final Set<UUID> through = new HashSet<>();
    }

    private record Downed(LivingEntity flyer, long until)
    {
    }

    private static final Map<UUID, Way>    WAYS   = new HashMap<>();
    private static final Map<UUID, Downed> DOWNED = new HashMap<>();

    private NightjarsMask()
    {
    }

    static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(NightjarsMask::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer wearer) || !source.is(DamageTypeTags.IS_FALL)
                || !forgives(wearer));
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            WAYS.clear();
            DOWNED.clear();
        });
    }

    private static boolean forgives(ServerPlayer wearer)
    {
        var way = WAYS.get(wearer.getUUID());
        return way != null && way.level == wearer.level() && wearer.level().getGameTime() <= way.forgiven;
    }

    /** Whether a flyer is kept on the ground now. */
    public static boolean isDowned(LivingEntity flyer)
    {
        return DOWNED.containsKey(flyer.getUUID());
    }

    private static void tick(MinecraftServer server)
    {
        for (var player : server.getPlayerList().getPlayers())
        {
            if (!player.isAlive() || player.isSpectator() || !KeeperMasks.wears(player, KeeperMask.NIGHTJAR))
            {
                WAYS.remove(player.getUUID());
                continue;
            }
            follow(player, WAYS.computeIfAbsent(player.getUUID(), id -> new Way()));
        }
        WAYS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (Iterator<Downed> downed = DOWNED.values().iterator(); downed.hasNext(); )
            if (!press(downed.next()))
                downed.remove();
    }

    /** Takes their speed from where they were, as the server is never told how fast a player goes. */
    private static void follow(ServerPlayer wearer, Way way)
    {
        var level = wearer.level();
        var at = wearer.position();
        var step = way.at == null || way.level != level ? Vec3.ZERO : at.subtract(way.at);
        way.level = level;
        way.at = at;
        boolean stoops = !wearer.isPassenger() && !wearer.isInWater()
                && MaskStoop.stoops(step.x, step.y, step.z, wearer.isFallFlying(), wearer.onGround());
        if (!stoops)
        {
            way.stooping = false;
            way.through.clear();
            return;
        }
        if (!way.stooping)
        {
            way.stooping = true;
            level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.NIGHTJARS_MASK_STOOP, SoundSource.PLAYERS, 0.7F, 0.95F + wearer.getRandom().nextFloat() * 0.1F);
        }
        // Behind them, where it isn't in their eyes
        var behind = at.subtract(step).add(0, wearer.getBbHeight() / 2, 0);
        level.sendParticles(ParticleTypes.SMOKE, behind.x, behind.y, behind.z, 3, 0.25, 0.3, 0.25, 0);
        // A tick ahead too, so that they are through a foe before they land beside it
        var swept = wearer.getBoundingBox().move(step.scale(-1)).expandTowards(step.scale(2)).inflate(MaskStoop.WIDE, MaskStoop.HIGH, MaskStoop.WIDE);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, swept, found -> !way.through.contains(found.getUUID())
                && MaskStoop.passes(wearer.getBoundingBox(), step, found.getBoundingBox()) && KeeperMasks.mayStrike(level, wearer, found)))
        {
            if (level.clip(new ClipContext(wearer.getEyePosition(), foe.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, wearer))
                    .getType() != HitResult.Type.MISS)
                continue;
            way.through.add(foe.getUUID());
            way.forgiven = level.getGameTime() + MaskStoop.FORGIVEN;
            wearer.resetFallDistance();
            through(level, wearer, foe, MaskStoop.damage(step.length()));
        }
    }

    private static void through(ServerLevel level, ServerPlayer wearer, LivingEntity foe, float damage)
    {
        var center = foe.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.SQUID_INK, center.x, center.y, center.z, INK, foe.getBbWidth() * 0.3, foe.getBbHeight() * 0.25, foe.getBbWidth() * 0.3, 0.06);
        level.playSound(null, center.x, center.y, center.z, VoidHeartSounds.NIGHTJARS_MASK_THROUGH, SoundSource.PLAYERS, 1, 0.9F + wearer.getRandom().nextFloat() * 0.2F);
        boolean aloft = aloft(foe);
        OilCoating.bladeless(() -> foe.hurtServer(level, level.damageSources().playerAttack(wearer), damage));
        if (!aloft || !foe.isAlive() || KeeperMasks.unmoved(foe))
            return;
        if (foe instanceof Player flyer)
            StolenLift.strip(flyer);
        else
            DOWNED.put(foe.getUUID(), new Downed(foe, level.getGameTime() + MaskStoop.GROUNDED));
    }

    /** Whether nothing stands close under a creature. */
    private static boolean aloft(LivingEntity foe)
    {
        return !foe.onGround() && !foe.isInWater() && foe.level().noBlockCollision(foe, foe.getBoundingBox().expandTowards(0, -MaskStoop.ALOFT, 0));
    }

    /** Drives a flyer down, or keeps it there. Returns whether it is still to be. */
    private static boolean press(Downed downed)
    {
        var flyer = downed.flyer;
        if (!flyer.isAlive() || flyer.isRemoved() || flyer.level().getGameTime() >= downed.until)
            return false;
        var motion = flyer.getDeltaMovement();
        flyer.setDeltaMovement(motion.x * 0.5, Math.min(motion.y, -MaskStoop.DRIVEN), motion.z * 0.5);
        flyer.needsSync = true;
        return true;
    }
}
