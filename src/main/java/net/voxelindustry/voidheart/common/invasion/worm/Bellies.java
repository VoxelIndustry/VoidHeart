package net.voxelindustry.voidheart.common.invasion.worm;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sanctum.BilePool;
import net.voxelindustry.voidheart.common.invasion.BreachPustuleBlock;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.belly.BellyAddress;
import net.voxelindustry.voidheart.common.world.belly.BellyPlan;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

/**
 * Going into a worm's belly and out of it: swallowed, a player lands on the ledge at its gullet's end, or comes up on the bile in their boat with
 * whoever rode it; dying inside while its heart beats, they come back on that ledge; and once its heart is broken, its portal by the heart leads out to
 * its cadaver's maw. The bile hurts whatever is not of the void in it, and once the portals close anyone still inside is put out at the maw.
 */
public final class Bellies
{
    private static final int CHECK_TICKS = 20;

    private Bellies()
    {
    }

    public static void install()
    {
        ServerPlayerEvents.AFTER_RESPAWN.register(Bellies::respawned);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WormEnds.payOwed(handler.getPlayer()));
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == VoidDungeons.WORLD_KEY)
                tick(level);
        });
    }

    public static BlockPos origin(int index)
    {
        return BellyAddress.origin(index);
    }

    /** @return the index of the belly a place in the dungeons' dimension lies in, or -1 */
    public static int at(ServerLevel level, double x, double z)
    {
        return level.dimension() == VoidDungeons.WORLD_KEY ? BellyAddress.at((int) Math.floor(x), (int) Math.floor(z)) : -1;
    }

    public static Vec3 arrival(int index)
    {
        var origin = origin(index);
        return new Vec3(origin.getX() + BellyPlan.ARRIVAL_X + 0.5, origin.getY() + BellyPlan.ARRIVAL_Y + 1.5, origin.getZ() + BellyPlan.ARRIVAL_Z + 0.5);
    }

    public static Vec3 heart(int index)
    {
        var origin = origin(index);
        return new Vec3(origin.getX() + BellyPlan.HEART_X + 0.5, origin.getY() + BellyPlan.HEART_Y, origin.getZ() + BellyPlan.HEART_Z + 0.5);
    }

    /** Swallows a player into a belly, onto its ledge. */
    public static boolean swallow(MinecraftServer server, int index, ServerPlayer player)
    {
        var level = VoidDungeons.level(server);
        if (level == null)
            return false;
        player.stopRiding();
        TeleportUtil.teleport(player, level, arrival(index), BellyPlan.ARRIVAL_YAW, 20);
        swallowed(level, player);
        return true;
    }

    /** Swallows a boat with whoever rides it: it comes up on the bile, its riders still aboard. */
    public static boolean swallowBoat(MinecraftServer server, int index, AbstractBoat boat)
    {
        var level = VoidDungeons.level(server);
        if (level == null)
            return false;
        var origin = origin(index);
        var at = new Vec3(origin.getX() + BellyPlan.BOAT_X + 0.5, origin.getY() + BellyPlan.BOAT_Y + 0.1, origin.getZ() + BellyPlan.BOAT_Z + 0.5);
        var riders = boat.getPassengers();
        var moved = boat.teleport(new TeleportTransition(level, at, Vec3.ZERO, BellyPlan.ARRIVAL_YAW, 0, TeleportTransition.DO_NOTHING));
        if (moved == null)
            return false;
        for (var rider : moved.getPassengers())
            if (rider instanceof ServerPlayer player)
                swallowed(level, player);
        // Anyone left behind by the crossing still goes in
        for (var rider : riders)
            if (rider instanceof ServerPlayer player && player.level() != level)
                swallow(server, index, player);
        return true;
    }

    private static void swallowed(ServerLevel level, ServerPlayer player)
    {
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_BURP, SoundSource.HOSTILE, 1.5F, 0.4F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2, 0.5F);
    }

    /** Through the cadaver's maw into a belly whose worm is dead, to fetch what was left there. */
    public static void enter(ServerPlayer player, int index)
    {
        var level = VoidDungeons.level(player.level().getServer());
        if (level != null)
            TeleportUtil.teleport(player, level, arrival(index), BellyPlan.ARRIVAL_YAW, 0);
    }

    /** Out of a belly to its cadaver's maw, or where its worm was last seen, or failing both the player's spawn. */
    public static void leave(ServerPlayer player, int index)
    {
        var server = player.level().getServer();
        var belly = BellyState.get(server).get(index);
        var where = belly == null ? null : belly.maw() != null ? belly.maw() : belly.seen();
        var level = where == null ? null : server.getLevel(where.dimension());
        if (level == null)
        {
            player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
            return;
        }
        float yaw = belly.maw() != null ? belly.mawYaw() : player.getYRot();
        var spot = WormCadaver.before(level, where.pos(), yaw);
        TeleportUtil.teleport(player, level, spot, yaw + 180, 0);
    }

    /** Whoever died in a belly whose heart still beats comes back on its ledge. */
    private static void respawned(ServerPlayer old, ServerPlayer player, boolean alive)
    {
        if (alive)
            return;
        var death = old.getLastDeathLocation().orElse(null);
        if (death == null || death.dimension() != VoidDungeons.WORLD_KEY)
            return;
        int index = BellyAddress.at(death.pos().getX(), death.pos().getZ());
        if (index < 0)
            return;
        var belly = BellyState.get(player.level().getServer()).get(index);
        if (belly == null || belly.heartBroken())
            return;
        swallow(player.level().getServer(), index, player);
    }

    private static void tick(ServerLevel level)
    {
        long time = level.getGameTime();
        if (time % JormungandrBalance.BILE_TICKS == 0)
            burn(level);
        if (time % CHECK_TICKS == 0)
            putOut(level);
    }

    /** The bile hurts what lies in it, all but the void's own. */
    private static void burn(ServerLevel level)
    {
        for (var player : level.players())
        {
            int index = at(level, player.getX(), player.getZ());
            if (index < 0)
                continue;
            var origin = origin(index);
            var box = new AABB(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + BellyPlan.WIDTH, origin.getY() + BellyPlan.HEIGHT,
                    origin.getZ() + BellyPlan.LENGTH);
            for (var living : level.getEntitiesOfClass(LivingEntity.class, box, Bellies::burns))
                living.hurtServer(level, level.damageSources().source(BilePool.DAMAGE), JormungandrBalance.BILE_DAMAGE);
        }
    }

    private static boolean burns(LivingEntity living)
    {
        if (!living.isAlive() || !living.isInWater() || BreachPustuleBlock.ofTheVoid(living))
            return false;
        return !(living instanceof ServerPlayer player) || !player.isCreative() && !player.isSpectator();
    }

    /** Once a belly's portals have closed, anyone still in it is put out at the maw. */
    private static void putOut(ServerLevel level)
    {
        var state = BellyState.get(level.getServer());
        long now = level.getServer().overworld().getGameTime();
        for (var player : java.util.List.copyOf(level.players()))
        {
            int index = at(level, player.getX(), player.getZ());
            var belly = state.get(index);
            if (belly != null && belly.over() && !belly.portalsOpen(now))
                leave(player, index);
        }
    }
}
