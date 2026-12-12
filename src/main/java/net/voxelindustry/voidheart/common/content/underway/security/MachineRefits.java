package net.voxelindustry.voidheart.common.content.underway.security;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.underway.UnderwayBlasts;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a refitted unit of the Underway does beyond an elite's greater health and harder blows, by its refit. Screened works as Warded does and
 * Searing through {@link EliteMobs}; the rest is here.
 */
public final class MachineRefits
{
    private static final int RUBRUM = 0xE0402A;
    private static final DustParticleOptions SPARK = new DustParticleOptions(RUBRUM, 1.0F);

    /** A volatile unit's heart, hissing in its wreck until it bursts. Not saved: a burst a restart cut short never comes. */
    private record Burst(ServerLevel level, Vec3 at, long when)
    {
    }

    private static final List<Burst> BURSTS = new ArrayList<>();

    private MachineRefits()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BURSTS.clear());
    }

    public static boolean is(Entity unit, EliteAffix refit)
    {
        return EliteMobs.affix(unit) == refit;
    }

    /**
     * @param aimTicks  the whole of a unit's aim
     * @param lockTicks the last of it, when the line holds still
     * @return how many ticks of the aim before its lock the unit skips, which only an overdriven one does
     */
    public static int aimSkipped(Entity unit, int aimTicks, int lockTicks)
    {
        if (!is(unit, EliteAffix.OVERDRIVEN))
            return 0;
        return (int) Math.round((aimTicks - lockTicks) * (1 - UnderwayBalance.OVERDRIVEN_AIM));
    }

    /** @return the whole of a gun's aim, shortened before its lock if it is overdriven */
    public static int gunAim(Entity unit, int aimTicks, int lockTicks)
    {
        return aimTicks - aimSkipped(unit, aimTicks, lockTicks);
    }

    /** @return the fastest a ram cart runs */
    public static double cartTopSpeed(Entity cart, double topSpeed)
    {
        return is(cart, EliteAffix.OVERDRIVEN) ? topSpeed * UnderwayBalance.OVERDRIVEN_CART_SPEED : topSpeed;
    }

    /** Tells a linked unit's whole section of whoever it sees now and then, as a searchlight's catch does. */
    public static void watch(ServerLevel level, Mob unit, UnitLink link, @Nullable Player seen)
    {
        if (seen == null || unit.tickCount % UnderwayBalance.LINKED_EVERY != 0 || !is(unit, EliteAffix.LINKED) || seen.isCreative() || seen.isSpectator())
            return;
        link.spot(level, seen);
        level.sendParticles(SPARK, unit.getX(), unit.getY() + unit.getBbHeight() + 0.2, unit.getZ(), 3, 0.1, 0.1, 0.1, 0);
    }

    /** A linked walker tells of the one it hunts, while it sees them. */
    public static void watch(ServerLevel level, Mob unit, UnitLink link)
    {
        if (unit.getTarget() instanceof Player player && unit.getSensing().hasLineOfSight(player))
            watch(level, unit, link, player);
    }

    /** A linked mounted unit tells of the nearest it sees. */
    public static void watchFrom(ServerLevel level, Mob unit, UnitLink link, Vec3 eye)
    {
        if (unit.tickCount % UnderwayBalance.LINKED_EVERY == 0 && is(unit, EliteAffix.LINKED))
            watch(level, unit, link, UnderwayShots.nearestSeen(level, unit, eye, UnderwayBalance.LINKED_RANGE));
    }

    /** A refitted unit is wrecked: it leaves a few rubrum shards, and a volatile one's heart starts to hiss. */
    public static void wrecked(ServerLevel level, LivingEntity unit)
    {
        var refit = EliteMobs.affix(unit);
        if (refit == null || !refit.isRefit())
            return;
        if (level.getGameRules().get(GameRules.MOB_DROPS))
        {
            int shards = UnderwayBalance.REFIT_SHARDS_MIN + unit.getRandom().nextInt(UnderwayBalance.REFIT_SHARDS_MAX - UnderwayBalance.REFIT_SHARDS_MIN + 1);
            unit.spawnAtLocation(level, new ItemStack(VoidHeartItems.RUBRUM_SHARD, shards));
        }
        if (refit == EliteAffix.VOLATILE)
        {
            var at = unit.getBoundingBox().getCenter();
            BURSTS.add(new Burst(level, at, level.getGameTime() + UnderwayBalance.VOLATILE_FUSE_TICKS));
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 1.0F, 1.4F);
        }
    }

    private static void tick()
    {
        if (BURSTS.isEmpty())
            return;
        var due = new ArrayList<Burst>();
        BURSTS.removeIf(burst ->
        {
            if (burst.level.getGameTime() < burst.when)
            {
                // The hiss: rubrum sparks and steam out of the wreck
                if (burst.level.getGameTime() % 2 == 0)
                {
                    burst.level.sendParticles(SPARK, burst.at.x, burst.at.y, burst.at.z, 2, 0.2, 0.2, 0.2, 0);
                    burst.level.sendParticles(ParticleTypes.CLOUD, burst.at.x, burst.at.y, burst.at.z, 1, 0.1, 0.1, 0.1, 0.02);
                }
                return false;
            }
            due.add(burst);
            return true;
        });
        for (var burst : due)
        {
            if (burst.level.isLoaded(net.minecraft.core.BlockPos.containing(burst.at)))
            {
                burst.level.explode(null, burst.at.x, burst.at.y, burst.at.z, UnderwayBalance.VOLATILE_POWER, Level.ExplosionInteraction.NONE);
                UnderwayBlasts.blast(burst.level, burst.at, UnderwayBalance.VOLATILE_REACH);
            }
        }
    }
}
