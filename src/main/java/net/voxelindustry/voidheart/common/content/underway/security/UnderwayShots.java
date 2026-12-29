package net.voxelindustry.voidheart.common.content.underway.security;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.underway.SteamClouds;
import net.voxelindustry.voidheart.common.content.underway.UnderwayBlasts;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What the Underway's guns share: who they can see, and a bullet that flies straight along a line shown beforehand. */
public final class UnderwayShots
{
    /** A bullet passes armour but not Protection, nor a raised shield. */
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "underway_gun"));

    private UnderwayShots()
    {
    }

    public static Vec3 vec(Vector3fc point)
    {
        return new Vec3(point.x(), point.y(), point.z());
    }

    /** The breath of steam that leaves with every bolt: the Underway's guns are driven by pressure, not powder. */
    public static void puff(ServerLevel level, Vec3 muzzle)
    {
        level.sendParticles(ParticleTypes.CLOUD, muzzle.x, muzzle.y, muzzle.z, 3, 0.04, 0.04, 0.04, 0.02);
    }

    /** @return whether nothing solid stands between a point and the middle of a body */
    public static boolean isClear(ServerLevel level, LivingEntity watcher, Vec3 from, LivingEntity body)
    {
        var to = body.getBoundingBox().getCenter();
        // Steam blinds a lens in it, and hides whoever stands in it or behind it
        if (SteamClouds.isBlind(watcher) || SteamClouds.hides(level, from, to))
            return false;
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, watcher)).getType() == HitResult.Type.MISS;
    }

    /** @return the nearest player a unit can see from a point, who is neither in creative nor a spectator nor unseen */
    public static @Nullable Player nearestSeen(ServerLevel level, LivingEntity watcher, Vec3 from, double range)
    {
        return nearestSeen(level, watcher, from, range, player -> true);
    }

    /** @return the nearest player a unit can see from a point among those it can do something about */
    public static @Nullable Player nearestSeen(ServerLevel level, LivingEntity watcher, Vec3 from, double range, Predicate<Player> eligible)
    {
        if (level.getDifficulty() == Difficulty.PEACEFUL)
            return null;
        Player nearest = null;
        double best = range * range;
        for (var player : level.getEntitiesOfClass(Player.class, new AABB(from, from).inflate(range), EntitySelector.NO_CREATIVE_OR_SPECTATOR))
        {
            double distance = player.getBoundingBox().getCenter().distanceToSqr(from);
            if (distance <= best && player.isAlive() && !player.isInvisible() && !WalkersGait.fools(watcher, player) && eligible.test(player) && isClear(level, watcher, from, player))
            {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    /**
     * The bodies an Underway shot, shell or blast strikes in a box: players out of creative and spectating, and Abominations, which stand in for the players
     * they serve and draw fire onto themselves.
     */
    public static List<LivingEntity> bodiesIn(ServerLevel level, AABB box)
    {
        var bodies = new ArrayList<LivingEntity>(level.getEntitiesOfClass(Player.class, box, EntitySelector.NO_CREATIVE_OR_SPECTATOR));
        bodies.addAll(level.getEntitiesOfClass(Abomination.class, box, Abomination::isAlive));
        return bodies;
    }

    /**
     * Fires one bullet from a point toward another, as far as the first block or the gun's reach. It strikes the first body, a player's or an Abomination's,
     * the line passes within {@code width} of.
     *
     * @return where the bullet stopped
     */
    public static Vec3 fire(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 toward, double range, double width, float damage)
    {
        var way = toward.subtract(from);
        if (way.lengthSqr() < 1.0E-6)
            return from;
        var reach = from.add(way.normalize().scale(range));
        var wall = level.clip(new ClipContext(from, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        var end = wall.getLocation();

        LivingEntity struck = null;
        double nearest = Double.MAX_VALUE;
        for (var body : bodiesIn(level, new AABB(from, end).inflate(1)))
        {
            var hit = body.getBoundingBox().inflate(width).clip(from, end);
            if (hit.isPresent() && hit.get().distanceToSqr(from) < nearest)
            {
                nearest = hit.get().distanceToSqr(from);
                struck = body;
                end = hit.get();
            }
        }
        level.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 4, 0.05, 0.05, 0.05, 0.2);
        level.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 2, 0.05, 0.05, 0.05, 0.01);
        if (struck == null)
        {
            // A bolt that misses still strikes what it stops against, and a cell case cooks
            if (wall.getType() == HitResult.Type.BLOCK)
                UnderwayBlasts.shot(level, wall.getBlockPos());
            return end;
        }

        strike(level, shooter, shooter, struck, DAMAGE, damage);
        return end;
    }

    /**
     * Has a bullet of an armour piercing type strike a body, unless a shield raised toward the gun stops it.
     *
     * @param gun what fired it, which is the shooter itself unless it works guns that stand apart from it
     */
    public static void strike(ServerLevel level, LivingEntity shooter, Entity gun, LivingEntity struck, ResourceKey<DamageType> type, float damage)
    {
        // The armour piercing type also passes shields, so a shield gets its say with an ordinary hit first
        if (struck.applyItemBlocking(level, shooter.damageSources().source(DamageTypes.MOB_ATTACK, gun, shooter), damage) <= 0)
            struck.hurtServer(level, shooter.damageSources().source(type, gun, shooter), damage);
    }
}
