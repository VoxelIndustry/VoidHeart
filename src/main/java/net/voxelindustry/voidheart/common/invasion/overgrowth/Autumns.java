package net.voxelindustry.voidheart.common.invasion.overgrowth;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.WeakHashMap;

/**
 * What becomes of an overgrowth once its wound is shut: its flower withers, a front runs out from it that turns its Verdure and lets go whoever it held, and
 * its place is scarred. Where that is worked out from is only when it closed, by the pure {@link AutumnRules}, so that whatever wasn't loaded is put right
 * as it next is.
 */
final class Autumns
{
    private static final String CLOSES_KEY = "voidheart.overgrowth.closes";
    /** How often each chunk is gone over while its Verdure turns, in ticks, and how far past what lay out the front matters to creatures, in blocks. */
    private static final int    GOES_OVER  = 20, STRAYS = 64;
    /** How long a creature may take to be seen to once the front is past it, in ticks. */
    private static final int    LATE       = 100;
    /** How often it rustles as it runs, in ticks, and how near its front somebody has to be to hear it, in blocks. */
    private static final int    RUSTLES    = 9, HEARD = 40;

    /** Chunks loaded since with Verdure sown in them, to be gone over once all round them is loaded too. */
    private static final Map<ServerLevel, LongSet> LOADED = new WeakHashMap<>();

    private Autumns()
    {
    }

    static void register()
    {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
        {
            if (!generated && chunk.getAttached(VerdureSown.SOWN) != null)
                LOADED.computeIfAbsent(level, any -> new LongOpenHashSet()).add(chunk.getPos().pack());
        });
    }

    /** Closes one for good, and its daughters with it. */
    static OvergrowthState.Scar begin(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        Daughters.close(level, OvergrowthState.get(level), overgrowth);
        var scar = begin(level, overgrowth, false);
        Grafts.unseat(level, overgrowth.spot);
        scar.standing = overgrowth.standing;
        if (scar.standing != null)
        {
            scar.standing.wither(level, 0, false);
            Monstrances.sound(level, scar.standing.headAt(), VoidHeartSounds.MONSTRANCE_SHUTS, 1);
        }
        Monstrances.tell(level, overgrowth.spot, CLOSES_KEY);
        for (var player : level.players())
            if (!player.isSpectator() && player.distanceToSqr(Vec3.atCenterOf(overgrowth.spot)) <= Monstrances.TOLD * Monstrances.TOLD)
                player.getInventory().placeItemBackInInventory(ScionItem.of(BudSeed.of(BudPosture.GROWS, overgrowth.strains,
                        new SplittableRandom(overgrowth.seed ^ player.getUUID().getLeastSignificantBits()))), Prediction.SERVER_ONLY);
        return scar;
    }

    /** Has the front run out from where one stood, whatever becomes of its flower. */
    static OvergrowthState.Scar begin(ServerLevel level, OvergrowthState.Overgrowth overgrowth, boolean daughter)
    {
        var state = OvergrowthState.get(level);
        var scar = new OvergrowthState.Scar(overgrowth.spot, overgrowth.seed, overgrowth.spread, level.getGameTime(), daughter);
        state.overgrowths.remove(overgrowth);
        state.scars.add(scar);
        state.setDirty();
        return scar;
    }

    static void tick(ServerLevel level)
    {
        var state = OvergrowthState.get(level);
        long now = level.getGameTime();
        for (var scar : state.scars)
        {
            long elapsed = scar.elapsed(now);
            if (elapsed == OvergrowthRewards.CREDITED_AFTER && !scar.daughter)
                OvergrowthRewards.closed(level, scar.spot);
            if (scar.standing != null)
            {
                if (scar.standing.isRemoved())
                    scar.standing = null;
                else
                    scar.standing.wither(level, (int) elapsed, scar.kept >= 0);
            }
            if (scar.running(now))
                runs(level, scar, now);
        }
        lateChunks(level, state, now);
    }

    private static void runs(ServerLevel level, OvergrowthState.Scar scar, long now)
    {
        float front = AutumnRules.front(scar.elapsed(now));
        if (scar.kept < 0 && now % RUSTLES == 0)
            rustle(level, scar, Math.min(front, scar.spread));
        // Its edge is stretched in places
        int chunks = Mth.ceil(scar.spread * 2) + 15 >> 4;
        for (int x = -chunks; x <= chunks; x++)
            for (int z = -chunks; z <= chunks; z++)
            {
                if (Math.floorMod(x * 7 + z * 3 + now, GOES_OVER) != 0 || Math.hypot(x, z) * 16 > front * 2 + 32)
                    continue;
                goOver(level, scar, new ChunkPos((scar.spot.getX() >> 4) + x, (scar.spot.getZ() >> 4) + z), now);
            }
    }

    /** Brings a chunk's Verdure as far along as it is. False where that has to wait for what is round it to load. */
    private static boolean goOver(ServerLevel level, OvergrowthState.Scar scar, ChunkPos at, long now)
    {
        var chunk = level.getChunkSource().getChunkNow(at.x(), at.z());
        var sown = chunk == null ? null : chunk.getAttached(VerdureSown.SOWN);
        if (sown == null || !sown.from().equals(scar.spot))
            return true;
        if (!level.shouldTickBlocksAt(at.pack()))
        {
            LOADED.computeIfAbsent(level, any -> new LongOpenHashSet()).add(at.pack());
            return false;
        }
        if (!Verdures.turn(level, chunk, pos -> scar.since(now, pos)))
            chunk.setAttached(VerdureSown.SOWN, null);
        return true;
    }

    private static void lateChunks(ServerLevel level, OvergrowthState state, long now)
    {
        var loaded = LOADED.get(level);
        if (loaded == null || loaded.isEmpty() || now % GOES_OVER != 0)
            return;
        for (long packed : loaded.toLongArray())
        {
            var at = ChunkPos.unpack(packed);
            var chunk = level.getChunkSource().getChunkNow(at.x(), at.z());
            var sown = chunk == null ? null : chunk.getAttached(VerdureSown.SOWN);
            var scar = sown == null ? null : state.scar(sown.from());
            if (scar == null || state.founded(sown.from()) != null || goOver(level, scar, at, now))
                loaded.remove(packed);
        }
    }

    /** Leaves rustle where the front is, on whoever's side of the flower they stand. */
    private static void rustle(ServerLevel level, OvergrowthState.Scar scar, float front)
    {
        var middle = Vec3.atBottomCenterOf(scar.spot);
        for (var player : level.players())
        {
            var way = new Vec3(player.getX() - middle.x, 0, player.getZ() - middle.z);
            if (Math.abs(way.length() - front) > HEARD)
                continue;
            var at = middle.add((way.lengthSqr() < 1 ? new Vec3(1, 0, 0) : way.normalize()).scale(front));
            level.playSound(null, at.x, player.getY(), at.z, VoidHeartSounds.VERDURE_TURNS, SoundSource.BLOCKS, 1.6F, Mth.nextFloat(level.getRandom(), 0.85F, 1.1F));
        }
    }

    /** Whether nothing holds what belongs to an overgrowth at a place any more: it was closed and that has come there, or it is simply gone. */
    static boolean passed(ServerLevel level, BlockPos home, BlockPos at)
    {
        var scar = OvergrowthState.get(level).scar(home);
        return scar == null || scar.since(level.getGameTime(), at) >= 0;
    }

    /** Whether the overgrowth something is of was closed and that has come to it. */
    static boolean turned(ServerLevel level, BlockPos home, BlockPos at)
    {
        var state = OvergrowthState.get(level);
        return state.founded(home) == null && state.scar(home) != null && passed(level, home, at);
    }

    /** Whether a Changeling was of an overgrowth whose closing has come to it. It keeps no record of which, so whichever stood nearest counts. */
    static boolean frees(ServerLevel level, Mob host, ChangelingGraft graft)
    {
        var state = OvergrowthState.get(level);
        if (state.scars.isEmpty())
            return false;
        var at = host.blockPosition();
        OvergrowthState.Scar nearest = null;
        for (var scar : state.scars)
            if (scar.spot.closerThan(at, OvergrowthStage.EDEN.reach + STRAYS) && (nearest == null || scar.spot.distSqr(at) < nearest.spot.distSqr(at)))
                nearest = scar;
        if (nearest == null)
            return false;
        for (var overgrowth : state.overgrowths)
            if (overgrowth.spot.distSqr(at) <= nearest.spot.distSqr(at))
                return false;
        long now = level.getGameTime();
        // One that came to be since has nothing to do with it
        return nearest.since(now, at) >= 0 && (nearest.running(now) || graft.rooted() <= nearest.began + AutumnRules.arrives(nearest.distance(at)) + LATE);
    }

    /** Has one be so far along for review, and stay so. */
    static void hold(OvergrowthState.Scar scar, float front)
    {
        scar.kept = AutumnRules.arrives(front);
    }

    static void free(ServerLevel level, OvergrowthState.Scar scar)
    {
        if (scar.kept < 0)
            return;
        scar.began = level.getGameTime() - scar.kept;
        scar.kept = -1;
        OvergrowthState.get(level).setDirty();
    }

    static void forget(ServerLevel level, OvergrowthState.Scar scar)
    {
        var state = OvergrowthState.get(level);
        if (scar.standing != null)
            scar.standing.discard();
        state.scars.remove(scar);
        state.setDirty();
    }

    /** The scar nearest a place, or null. */
    static OvergrowthState.Scar nearest(ServerLevel level, BlockPos to)
    {
        return List.copyOf(OvergrowthState.get(level).scars).stream().min(java.util.Comparator.comparingDouble(scar -> scar.spot.distSqr(to))).orElse(null);
    }
}
