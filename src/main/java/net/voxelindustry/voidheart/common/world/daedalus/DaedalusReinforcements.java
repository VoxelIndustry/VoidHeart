package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonParty;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeonState.Pending;
import net.voxelindustry.voidheart.common.world.dungeon.WaveShare;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Makes a district grow with the party walking it, as a dungeon does: each newcomer to a district not yet cleared brings a wave planned by
 * {@link DaedalusMobPlan#reinforcements}, which takes shape mob by mob wherever no player is near enough to see it come. Walking back into a district
 * brings nothing more, and the Underway under it is no part of it.
 */
public final class DaedalusReinforcements
{
    private static final int TICK_INTERVAL = 20;
    /** Chunks painted to find spots in each pass, since painting one is the costly part. */
    private static final int CANVASES_PER_PASS = 8;

    private static final Map<DistrictPos, Integer> SKIPPED = new ConcurrentHashMap<>();
    private static final Map<UUID, DistrictPos> lastDistrict = new HashMap<>();

    private DaedalusReinforcements()
    {
    }

    public static DaedalusPartyState state(MinecraftServer server)
    {
        return VoidDaedalus.level(server).getDataStorage().computeIfAbsent(DaedalusPartyState.TYPE);
    }

    /**
     * @return how many mobs the arrival brought
     */
    public static int arrive(MinecraftServer server, UUID player, DistrictPos pos)
    {
        var level = VoidDaedalus.level(server);
        var state = state(server);
        var plan = DistrictPlans.get(level.getSeed(), pos).mobs();
        int planned = plan.mobCount();

        var before = state.updateParty(pos, planned, party -> party);
        if (!before.bringsWave(player))
        {
            state.updateParty(pos, planned, party -> party.arrive(player));
            return 0;
        }

        var wave = plan.reinforcements(before.waves());
        var pending = new ArrayList<Pending>();
        for (int index = 0; index < wave.size(); index++)
            pending.add(new Pending(before.waves(), index));
        state.addPending(pos, pending);
        state.updateParty(pos, planned, party -> party.arrive(player).reinforced(wave.size()));
        return wave.size();
    }

    /**
     * A creature a player made has come into a district: the first time, into one not yet cleared, it brings its share of a wave, a Legionary pair
     * whole or not at all.
     *
     * @param share the part of a wave it brings, from 0 to 1
     * @return how many mobs it brought
     */
    public static int creatureArrives(MinecraftServer server, UUID creature, double share, DistrictPos pos)
    {
        var level = VoidDaedalus.level(server);
        var state = state(server);
        var plan = DistrictPlans.get(level.getSeed(), pos).mobs();
        int planned = plan.mobCount();

        var before = state.updateParty(pos, planned, party -> party);
        if (before.creatures().contains(creature))
            return 0;
        if (!before.bringsShare(creature))
        {
            state.updateParty(pos, planned, party -> party.creatureArrives(creature));
            return 0;
        }

        var wave = plan.reinforcements(before.waves());
        var groups = wave.stream().map(DaedalusMobPlan.Placement::group).toList();
        var picked = WaveShare.pick(groups, share, creature.getLeastSignificantBits() ^ before.waves());
        var pending = new ArrayList<Pending>();
        for (int index : picked)
            pending.add(new Pending(before.waves(), index));
        state.addPending(pos, pending);
        state.updateParty(pos, planned, party -> party.creatureArrives(creature).reinforced(picked.size()));
        return picked.size();
    }

    /**
     * Placements a chunk could not stand up as it generated: they never existed, so they cannot die toward the district being cleared. Called from
     * generation threads, and taken off the party's count on a later pass.
     */
    static void skippedAtGeneration(DistrictPos pos, int mobs)
    {
        SKIPPED.merge(pos, mobs, Integer::sum);
    }

    public static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % TICK_INTERVAL != 0)
            return;
        var level = VoidDaedalus.level(server);
        if (level == null)
            return;

        var state = state(server);
        // Kept until someone walks into the district, so that the many districts only ever generated keep nothing saved
        for (var pos : List.copyOf(SKIPPED.keySet()))
        {
            if (state.party(pos) == null)
                continue;
            Integer skipped = SKIPPED.remove(pos);
            if (skipped == null)
                continue;
            int planned = DistrictPlans.get(level.getSeed(), pos).mobs().mobCount();
            state.updateParty(pos, planned, party -> party.withdrawn(skipped));
        }

        for (var player : level.players())
        {
            var pos = districtOf(player);
            if (pos != null && !pos.equals(lastDistrict.put(player.getUUID(), pos)))
                arrive(server, player.getUUID(), pos);
        }

        int canvases = 0;
        for (var entry : state.allPending().entrySet())
        {
            if (canvases >= CANVASES_PER_PASS)
                break;
            canvases += standUp(level, state, entry.getKey(), entry.getValue(), CANVASES_PER_PASS - canvases);
        }
    }

    /**
     * @return how many chunks it painted
     */
    private static int standUp(ServerLevel level, DaedalusPartyState state, DistrictPos pos, List<Pending> pendings, int canvasesLeft)
    {
        var players = level.players().stream().filter(player -> pos.equals(districtOf(player))).toList();
        if (players.isEmpty())
            return 0;

        var district = DistrictPlans.get(level.getSeed(), pos);
        var plan = district.mobs();
        int planned = plan.mobCount();
        var canvases = new HashMap<Long, DaedalusCanvas>();
        for (var pending : List.copyOf(pendings))
        {
            // Gone with the other half of its pair earlier in this pass
            if (!state.pending(pos).contains(pending))
                continue;
            var placement = plan.reinforcements(pending.wave()).get(pending.index());
            int chunkX = placement.chunkX(pos);
            int chunkZ = placement.chunkZ(pos);
            if (!level.isPositionEntityTicking(new BlockPos(chunkX * 16 + 8, DistrictPos.floorY(placement.k()), chunkZ * 16 + 8)))
                continue;

            long chunk = (long) chunkX << 32 | (chunkZ & 0xFFFFFFFFL);
            var canvas = canvases.get(chunk);
            if (canvas == null)
            {
                if (canvases.size() >= canvasesLeft)
                    continue;
                canvas = new DaedalusCanvas(16, 16);
                canvas.reset(chunkX * 16, chunkZ * 16);
                DistrictPainter.paint(district, canvas);
                canvases.put(chunk, canvas);
            }

            // A Legionary brings its own partner, which stands for the other half of its pair in the wave: the pair comes or goes as one
            var partner = placement.mob() == DaedalusMob.LEGIONARY ? partnerOf(plan.reinforcements(pending.wave()), pending) : null;
            var spot = DaedalusMobSpawner.resolve(level, canvas, pos, placement);
            if (spot == null)
            {
                // Something now fills its spot: the district holds fewer mobs
                int dropped = drop(state, pos, pending, partner);
                state.updateParty(pos, planned, party -> party.withdrawn(dropped));
                continue;
            }
            if (DungeonReinforcements.isWatched(level, players, spot))
                continue;

            int wanted = drop(state, pos, pending, partner);
            var partnerPlacement = partner == null ? null : plan.reinforcements(partner.wave()).get(partner.index());
            int stood = DaedalusMobSpawner.spawnAt(level, pos, placement, partnerPlacement, spot);
            if (stood < wanted)
            {
                int missing = wanted - stood;
                state.updateParty(pos, planned, party -> party.withdrawn(missing));
            }
        }
        return canvases.size();
    }

    /**
     * @return how many placements it took off the pending list: the one, and its partner if that still waited
     */
    private static int drop(DaedalusPartyState state, DistrictPos pos, Pending pending, Pending partner)
    {
        int dropped = state.removePending(pos, pending) ? 1 : 0;
        if (partner != null && state.removePending(pos, partner))
            dropped++;
        return dropped;
    }

    private static Pending partnerOf(List<DaedalusMobPlan.Placement> wave, Pending pending)
    {
        int group = wave.get(pending.index()).group();
        for (int index = 0; index < wave.size(); index++)
        {
            if (index != pending.index() && wave.get(index).group() == group)
                return new Pending(pending.wave(), index);
        }
        return null;
    }

    /**
     * A mob a district spawned has died: one more step towards it being cleared.
     */
    public static void onDeath(LivingEntity entity, DamageSource source)
    {
        if (!(entity instanceof Mob) || !entity.entityTags().contains(DaedalusMobSpawner.TRACKED_TAG))
            return;
        if (!(entity.level() instanceof ServerLevel level) || level.dimension() != VoidDaedalus.WORLD_KEY)
            return;
        if (!DistrictPos.isInsideDistrict(entity.getBlockX(), entity.getBlockZ()))
            return;

        var pos = DistrictPos.at(entity.getBlockX(), entity.getBlockZ());
        var state = state(level.getServer());
        // A district no one has walked into yet keeps no party: what dies there is not yet counted against anyone's arrival
        if (state.party(pos) == null)
            return;
        int planned = DistrictPlans.get(level.getSeed(), pos).mobs().mobCount();
        state.updateParty(pos, planned, DungeonParty::kill);
    }

    /**
     * The district a player walks in, or null on a bridge, over a chasm or down in the Underway.
     */
    static DistrictPos districtOf(ServerPlayer player)
    {
        if (player.isSpectator())
            return null;
        return districtAt(player.getBlockX(), player.getBlockY(), player.getBlockZ());
    }

    /**
     * The district a block stands in, or null on a bridge, over a chasm or down in the Underway.
     */
    public static DistrictPos districtAt(int x, int y, int z)
    {
        if (y < 0 || !DistrictPos.isInsideDistrict(x, z))
            return null;
        return DistrictPos.at(x, z);
    }

    public static void clear()
    {
        lastDistrict.clear();
        SKIPPED.clear();
    }
}
