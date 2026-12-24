package net.voxelindustry.voidheart.common.content.blight;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Charged rapier hits puncture their target, and enough of them unseam it: it is folded out of the world for a moment, held where it was, and takes the
 * Unseaming when it snaps back. The punctures live on the target and are sent to everyone who sees it.
 */
public final class RapierStrikes
{
    public static final AttachmentType<Punctured> PUNCTURED = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "punctured"),
            builder -> builder.syncWith(Punctured.STREAM_CODEC, AttachmentSyncPredicate.all()));

    public static final ResourceKey<DamageType> UNSEAMING = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "unseaming"));

    /** How far a puncture lands from where the thrust went, in blocks. */
    private static final float SLIT_SPREAD = 0.16F;

    /** Those carrying punctures or a fold, ticked until nothing is left on them. */
    private static final Set<LivingEntity>         TRACKED = Collections.newSetFromMap(new IdentityHashMap<>());

    private RapierStrikes()
    {
    }

    public static void register()
    {
        // Touching the class is enough to register the attachment
    }

    public static Punctured of(Entity entity)
    {
        return entity.getAttachedOrElse(PUNCTURED, Punctured.NONE);
    }

    /** A rapier hit that landed. It punctures only when its swing was charged. */
    public static void onHit(LivingEntity target, LivingEntity attacker)
    {
        onHit(target, attacker, false);
    }

    /**
     * A rapier hit that landed. It punctures only when its swing was charged.
     *
     * @param warp whether a warp blight's rapier struck, which unseams sooner and harder and whose punctures run on when their foe dies
     */
    public static void onHit(LivingEntity target, LivingEntity attacker, boolean warp)
    {
        if (!(attacker instanceof Player player) || !(target.level() instanceof ServerLevel level))
            return;
        if (!ChargedSwings.isCharged(player) || !target.isAlive())
            return;
        puncture(level, target, player.getUUID(), slitFor(target, player), warp);
    }

    /**
     * Leaves one puncture of a wielder's in a target, unseaming it once enough are open.
     *
     * @return whether it took
     */
    public static boolean puncture(ServerLevel level, LivingEntity target, UUID wielder, Wound.Slit slit, boolean warp)
    {
        long now = level.getGameTime();
        var punctured = of(target);
        var wound = punctured.woundOf(wielder);
        if (!target.isAlive() || wound.isLocked(now) || punctured.fold().isPresent())
            return false;

        wound = wound.hit(slit, now, warp);
        level.playSound(null, target.getX(), target.getY(0.5), target.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.5F,
                1.4F + 0.08F * wound.open(now));

        if (wound.isReady(now))
        {
            var fold = new Punctured.Fold(wielder, now, target.position(), wound.openSlits(now), wound.warp());
            punctured = punctured.with(wielder, wound.unseam(now)).withFold(Optional.of(fold));
            level.playSound(null, target.getX(), target.getY(0.5), target.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 1, 1.6F);
        }
        else
            punctured = punctured.with(wielder, wound);

        target.setAttached(PUNCTURED, punctured);
        TRACKED.add(target);
        return true;
    }

    /** Closes every puncture of a wielder's in a target at once. */
    public static void close(LivingEntity target, UUID wielder)
    {
        var punctured = of(target);
        if (punctured.woundOf(wielder) != Wound.NONE)
            target.setAttached(PUNCTURED, punctured.with(wielder, Wound.NONE));
    }

    /** A puncture somewhere on the target's front, for those not left by a thrust: passed on from a dead foe, or stepped through. */
    public static Wound.Slit anySlit(RandomSource random)
    {
        float angle = (random.nextFloat() - 0.5F) * Mth.PI * 0.6F;
        return new Wound.Slit((random.nextFloat() - 0.5F) * 0.8F, 0.25F + random.nextFloat() * 0.6F, -0.5F, angle);
    }

    /** Where the thrust went into the target, in its own frame, scattered a little across the thrust and turned at random. */
    private static Wound.Slit slitFor(LivingEntity target, Player player)
    {
        var box = target.getBoundingBox();
        var eye = player.getEyePosition();
        var look = player.getLookAngle();
        var through = eye.add(look.scale(player.entityInteractionRange() + 2));
        var point = box.clip(eye, through).orElse(box.getCenter());

        // Thrusts at one spot would stack their slits into one blot
        var random = target.getRandom();
        var across = new Vec3(-look.z, 0, look.x);
        across = across.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : across.normalize();
        point = point.add(across.scale((random.nextFloat() - 0.5F) * 2 * SLIT_SPREAD)).add(0, (random.nextFloat() - 0.5F) * 2 * SLIT_SPREAD, 0);

        var offset = point.subtract(target.position());
        float yaw = target.yBodyRot * Mth.DEG_TO_RAD;
        double side = offset.x * Math.cos(yaw) + offset.z * Math.sin(yaw);
        double depth = -offset.x * Math.sin(yaw) + offset.z * Math.cos(yaw);
        float width = Math.max(0.1F, target.getBbWidth());
        float height = Math.max(0.1F, target.getBbHeight());
        float angle = (random.nextFloat() - 0.5F) * Mth.PI * 0.6F;
        return new Wound.Slit((float) (side / width), Mth.clamp((float) (offset.y / height), 0.08F, 0.92F), (float) (depth / width), angle);
    }

    public static void tickServer(MinecraftServer server)
    {
        if (TRACKED.isEmpty())
            return;

        var runsOn = new ArrayList<RunOn>();
        var iterator = TRACKED.iterator();
        while (iterator.hasNext())
        {
            var target = iterator.next();
            if (target.isRemoved() || !(target.level() instanceof ServerLevel level))
            {
                iterator.remove();
                continue;
            }

            long now = level.getGameTime();
            var punctured = of(target);
            var fold = punctured.fold();
            if (fold.isPresent())
            {
                if (now >= fold.get().end())
                {
                    punctured = punctured.withFold(Optional.empty());
                    target.setAttached(PUNCTURED, punctured);
                    unseam(level, target, fold.get());
                }
                else
                    hold(target, fold.get().anchor());
            }

            if (!target.isAlive())
            {
                runsOn.add(new RunOn(level, target, punctured, now));
                target.removeAttached(PUNCTURED);
                iterator.remove();
                continue;
            }

            var pruned = punctured.pruned(now);
            if (pruned.isEmpty())
            {
                target.removeAttached(PUNCTURED);
                iterator.remove();
            }
            else if (pruned != punctured)
                target.setAttached(PUNCTURED, pruned);
        }
        // Passed on once the loop is done, since the foes they reach join those ticked
        runsOn.forEach(RapierStrikes::runOn);
    }

    private record RunOn(ServerLevel level, LivingEntity dead, Punctured punctured, long now)
    {
    }

    /**
     * A foe that dies holding a warp rapier's punctures passes those still open to the nearest other foe in reach that can take them, every wielder's to
     * their own. A wielder's pets are spared even while the wielder is away.
     */
    private static void runOn(RunOn run)
    {
        run.punctured().wounds().forEach((wielderId, wound) ->
        {
            int open = wound.warpOpen(run.now());
            if (open == 0)
                return;
            var wielder = run.level().getServer().getPlayerList().getPlayer(wielderId);
            var dead = run.dead();
            var next = run.level().getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(BlightBalance.SEAM_RUN_RANGE),
                            living -> living != dead && !ThrownBlightSpear.isSpared(living, wielder) && !ownedBy(living, wielderId)
                                      && canTake(living, wielderId, run.now())
                                      && living.distanceToSqr(dead) <= BlightBalance.SEAM_RUN_RANGE * BlightBalance.SEAM_RUN_RANGE)
                    .stream()
                    .min(Comparator.comparingDouble(living -> living.distanceToSqr(dead)));
            if (next.isEmpty())
                return;
            var to = next.get();
            int landed = 0;
            for (int i = 0; i < open; i++)
            {
                if (!puncture(run.level(), to, wielderId, anySlit(to.getRandom()), true))
                    break;
                landed++;
            }
            if (landed > 0)
                run.level().playSound(null, to.getX(), to.getY(0.5), to.getZ(), SoundEvents.LEAD_BREAK, SoundSource.PLAYERS, 0.8F, 0.6F);
        });
    }

    /** Whether a wielder, there or not, owns this creature. */
    private static boolean ownedBy(LivingEntity living, UUID wielder)
    {
        return living instanceof OwnableEntity ownable && ownable.getOwnerReference() != null && wielder.equals(ownable.getOwnerReference().getUUID());
    }

    /** Whether a puncture of this wielder's would take in a target now, as {@link #puncture} judges it. */
    private static boolean canTake(LivingEntity target, UUID wielder, long now)
    {
        var punctured = of(target);
        return target.isAlive() && !punctured.woundOf(wielder).isLocked(now) && punctured.fold().isEmpty();
    }

    private static void hold(LivingEntity target, Vec3 anchor)
    {
        target.setDeltaMovement(Vec3.ZERO);
        if (target.position().distanceToSqr(anchor) > 1.0E-4)
            target.teleportTo(anchor.x, anchor.y, anchor.z);
    }

    private static void unseam(ServerLevel level, LivingEntity target, Punctured.Fold fold)
    {
        Entity wielder = level.getServer().getPlayerList().getPlayer(fold.wielder());
        var source = wielder == null ? level.damageSources().source(UNSEAMING) : level.damageSources().source(UNSEAMING, wielder);
        target.hurtServer(level, source, BlightBalance.unseamingDamage(target.getMaxHealth(), fold.warp()));
        level.playSound(null, target.getX(), target.getY(0.5), target.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.7F, 1.8F);
    }
}
