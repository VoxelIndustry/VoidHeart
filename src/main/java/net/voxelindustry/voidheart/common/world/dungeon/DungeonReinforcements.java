package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Makes a dungeon grow with the party in it. Each newcomer to a dungeon not yet cleared brings a wave planned by
 * {@link DungeonPlan#reinforcements}, which takes shape mob by mob wherever no player is near enough to see it come.
 */
public final class DungeonReinforcements
{
    private static final int SPAWN_INTERVAL_TICKS = 20;
    private static final Map<DungeonAddress, Integer> SKIPPED = new ConcurrentHashMap<>();

    private DungeonReinforcements()
    {
    }

    /**
     * Called for every way into a dungeon, before the player is moved there.
     */
    public static void arrive(ServerPlayer player, DungeonAddress address)
    {
        arrive(player.level().getServer(), player.getUUID(), address);
    }

    /**
     * @return how many mobs the arrival brought
     */
    public static int arrive(MinecraftServer server, UUID player, DungeonAddress address)
    {
        // A bubble being hauled brings no more of its mobs
        if (ArmillaryConnections.get(server).isHauled(address))
            return 0;
        var level = VoidDungeons.level(server);
        var state = VoidDungeons.state(server);
        var plan = VoidDungeons.plan(level.getSeed(), address);
        int planned = plan.mobs().size();

        var before = state.updateParty(address, planned, party -> party);
        if (!before.arrivals().isEmpty() && !before.arrivals().contains(player))
            ArmillaryConnections.newcomer(server, address);
        if (!before.bringsWave(player))
        {
            state.updateParty(address, planned, party -> party.arrive(player));
            return 0;
        }

        var wave = plan.reinforcements(before.waves());
        var pending = new ArrayList<VoidDungeonState.Pending>();
        for (int index = 0; index < wave.size(); index++)
            pending.add(new VoidDungeonState.Pending(before.waves(), index));
        state.addPending(address, pending);
        state.updateParty(address, planned, party -> party.arrive(player).reinforced(wave.size()));
        return wave.size();
    }

    /**
     * A creature a player made has come in: the first time, into a dungeon not yet cleared, it brings its share of a wave.
     *
     * @param share the part of a wave it brings, from 0 to 1
     * @return how many mobs it brought
     */
    public static int creatureArrives(MinecraftServer server, UUID creature, double share, DungeonAddress address)
    {
        var level = VoidDungeons.level(server);
        var state = VoidDungeons.state(server);
        var plan = VoidDungeons.plan(level.getSeed(), address);
        int planned = plan.mobs().size();

        var before = state.updateParty(address, planned, party -> party);
        if (before.creatures().contains(creature))
            return 0;
        if (!before.bringsShare(creature))
        {
            state.updateParty(address, planned, party -> party.creatureArrives(creature));
            return 0;
        }

        var wave = plan.reinforcements(before.waves());
        var picked = WaveShare.pick(WaveShare.loose(wave.size()), share, creature.getLeastSignificantBits() ^ before.waves());
        var pending = new ArrayList<VoidDungeonState.Pending>();
        for (int index : picked)
            pending.add(new VoidDungeonState.Pending(before.waves(), index));
        state.addPending(address, pending);
        state.updateParty(address, planned, party -> party.creatureArrives(creature).reinforced(picked.size()));
        return picked.size();
    }

    /**
     * Placements a chunk could not stand up as it generated, on fire, fluid or with no floor: they never existed, so they cannot die toward the
     * dungeon being cleared. Called from generation threads, and taken off the party's count on the next server tick that looks.
     */
    static void skippedAtGeneration(DungeonAddress address, int mobs)
    {
        SKIPPED.merge(address, mobs, Integer::sum);
    }

    public static void tickServer(ServerLevel level)
    {
        if (level.getServer().getTickCount() % SPAWN_INTERVAL_TICKS != 0)
            return;

        var state = VoidDungeons.state(level.getServer());
        for (var address : List.copyOf(SKIPPED.keySet()))
        {
            Integer skipped = SKIPPED.remove(address);
            if (skipped == null)
                continue;
            var plan = VoidDungeons.plan(level.getSeed(), address);
            state.updateParty(address, plan.mobs().size(), party -> party.withdrawn(skipped));
        }

        for (var entry : state.allPending().entrySet())
        {
            var address = entry.getKey();
            var players = playersInside(level, address);
            if (players.isEmpty() || ArmillaryConnections.get(level.getServer()).isHauled(address))
                continue;

            var plan = VoidDungeons.plan(level.getSeed(), address);
            for (var pending : List.copyOf(entry.getValue()))
            {
                var placement = plan.reinforcements(pending.wave()).get(pending.index());
                var pos = address.origin().offset(placement.x(), placement.y(), placement.z());
                if (!level.isPositionEntityTicking(pos))
                    continue;

                var spot = DungeonMobSpawner.resolve(level, placement, address.origin());
                if (spot == null)
                {
                    // Something now fills its room: the dungeon holds one mob fewer
                    state.removePending(address, pending);
                    state.updateParty(address, plan.mobs().size(), party -> party.withdrawn(1));
                    continue;
                }
                if (isWatched(level, players, spot))
                    continue;

                state.removePending(address, pending);
                if (!DungeonMobSpawner.spawnAt(level, placement, spot))
                    state.updateParty(address, plan.mobs().size(), party -> party.withdrawn(1));
            }
        }
    }

    /**
     * A mob a dungeon spawned has died: one more step towards it being cleared.
     */
    public static void onDeath(LivingEntity entity, DamageSource source)
    {
        if (!(entity instanceof Mob) || !entity.entityTags().contains(DungeonMobSpawner.TRACKED_TAG))
            return;
        if (!(entity.level() instanceof ServerLevel level) || level.dimension() != VoidDungeons.WORLD_KEY)
            return;

        var address = DungeonAddress.at(entity.getBlockX(), entity.getBlockZ());
        if (address == null)
            return;
        var plan = VoidDungeons.plan(level.getSeed(), address);
        VoidDungeons.state(level.getServer()).updateParty(address, plan.mobs().size(), DungeonParty::kill);
    }

    static List<ServerPlayer> playersInside(ServerLevel level, DungeonAddress address)
    {
        return level.players().stream()
                .filter(player -> !player.isSpectator() && address.equals(DungeonAddress.at(player.getBlockX(), player.getBlockZ())))
                .toList();
    }

    /**
     * Whether any of the players is near enough to the spot, or sees it, for a mob to take shape there unnoticed.
     */
    public static boolean isWatched(ServerLevel level, List<ServerPlayer> players, BlockPos spot)
    {
        var body = Vec3.atCenterOf(spot);
        for (var player : players)
        {
            double distance = player.getEyePosition().distanceTo(body);
            if (distance < DungeonBalance.REINFORCEMENT_CLEARANCE)
                return true;
            if (distance < DungeonBalance.REINFORCEMENT_SIGHT && canSee(level, player, body))
                return true;
        }
        return false;
    }

    private static boolean canSee(ServerLevel level, ServerPlayer player, Vec3 target)
    {
        var hit = level.clip(new ClipContext(player.getEyePosition(), target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }
}
