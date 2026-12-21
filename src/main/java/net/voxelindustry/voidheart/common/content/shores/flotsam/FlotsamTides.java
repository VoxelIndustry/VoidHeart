package net.voxelindustry.voidheart.common.content.shores.flotsam;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.content.shores.natives.Gleaner;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.shores.ShoresFlotsam;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Lays what each falling tide leaves near the survival players on the strand ({@link ShoresFlotsam}), each bundle as the line passes its spot, and keeps
 * the bundles lying loaded so the Gleaners of the wrecks near can make for them. One wash a player a tide, and only so many a dominion; none of it is
 * saved, the bundles keeping their own tide to crumble at.
 */
public final class FlotsamTides
{
    /** How often it looks for players on the strand and bundles due. */
    private static final int    LOOK_EVERY   = 10;
    /** How far inland of the strand's edge someone may stand and still have the tide leave things near them, and how far seaward. */
    public static final int     INLAND_MOST  = ShoresTide.REACH + 64;
    public static final int     SEAWARD_MOST = -16;
    /** How far from its home a Gleaner comes down for a bundle. */
    public static final double  GLEAN_REACH  = 48;
    /** How long a bundle lying loaded may go unheard from before it is taken for unloaded. */
    private static final int    FORGET_AFTER = 60;
    /** The places along the coast tried round a bundle's own when something stands on it, in turn. */
    private static final int[]  NUDGES       = {0, 2, -2, 4, -4};

    private static final Map<UUID, Long>     WASHED    = new HashMap<>();
    private static final List<Pending>       PENDING   = new ArrayList<>();
    private static final Map<BlockPos, Long> LYING     = new HashMap<>();
    private static final Map<BlockPos, UUID> CLAIMS    = new HashMap<>();
    // What this tide has left in each dominion, for spacing and the cap
    private static final List<List<ShoresFlotsam.Washed>> LEFT = new ArrayList<>();
    private static long counted = Long.MIN_VALUE;

    private record Pending(ShoresFlotsam.Washed washed, long due, long takenAt, long seed)
    {
    }

    private FlotsamTides()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(FlotsamTides::tickServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
    }

    public static void reset()
    {
        WASHED.clear();
        PENDING.clear();
        LYING.clear();
        CLAIMS.clear();
        LEFT.clear();
        counted = Long.MIN_VALUE;
    }

    /** The table a bundle of a world is filled from. */
    public static ResourceKey<LootTable> table(TakenOrigin origin)
    {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/shores_flotsam_" + origin.name().toLowerCase(Locale.ROOT)));
    }

    private static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null)
            return;
        long now = level.getGameTime();
        if (now % LOOK_EVERY != 0)
            return;
        long tideTime = now + ShoresClocks.get(server).tideShift();
        long tide = ShoresFlotsam.tide(tideTime);
        if (tide != counted)
        {
            counted = tide;
            LEFT.clear();
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
                LEFT.add(new ArrayList<>());
        }
        LYING.values().removeIf(heard -> now - heard > FORGET_AFTER);
        CLAIMS.keySet().retainAll(LYING.keySet());
        if (ShoresTide.phase(tideTime) == ShoresTide.Phase.FALLING)
        {
            for (var player : level.players())
            {
                if (washes(player) && !Long.valueOf(tide).equals(WASHED.get(player.getUUID())))
                {
                    WASHED.put(player.getUUID(), tide);
                    wash(level, player.getBlockX(), tideTime, tide);
                }
            }
        }
        PENDING.removeIf(pending ->
        {
            if (pending.due() > now)
                return false;
            lay(level, pending);
            return true;
        });
    }

    /** Whether the tide leaves things near someone: a survival player standing on the strand or near it. */
    private static boolean washes(ServerPlayer player)
    {
        if (player.isCreative() || player.isSpectator() || !player.isAlive())
            return false;
        int inland = -player.getBlockZ();
        return inland >= SEAWARD_MOST && inland <= INLAND_MOST;
    }

    /**
     * What the tide falling now leaves near a place along the coast, each bundle due as the line passes it, as many as its dominion has room for this tide.
     *
     * @return how many it will leave
     */
    public static int wash(ServerLevel level, int x, long tideTime, long tide)
    {
        int dominion = ShoresTerrain.dominionNear(x);
        if (LEFT.size() <= dominion)
            return 0;
        var left = LEFT.get(dominion);
        long now = level.getGameTime();
        int fallAge = (int) (ShoresTide.inCycle(tideTime) - ShoresTide.start(ShoresTide.Phase.FALLING));
        var washed = ShoresFlotsam.wash(level.getSeed(), tide, x, left, ShoresFlotsam.DOMINION_MOST - left.size());
        for (int index = 0; index < washed.size(); index++)
        {
            var each = washed.get(index);
            left.add(each);
            long due = now + Math.max(0, each.at() - fallAge);
            long seed = DaedalusHash.mix(level.getSeed(), tide, each.x(), index);
            PENDING.add(new Pending(each, due, ShoresFlotsam.takenAt(tideTime, each.inland()), seed));
        }
        return washed.size();
    }

    /** Lays a bundle where the line just left, or beside it if something stands there; where the strand is gone it is lost. */
    private static boolean lay(ServerLevel level, Pending pending)
    {
        var washed = pending.washed();
        for (int nudge : NUDGES)
        {
            int x = washed.x() + nudge;
            int z = washed.z();
            if (!level.hasChunkAt(new BlockPos(x, 0, z)))
                return false;
            var at = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
            if (!strand(level, at))
                continue;
            place(level, at, washed.origin(), pending.takenAt(), pending.seed());
            return true;
        }
        return false;
    }

    /** Lays what a falling tide would leave near a place along the coast, all at once whatever the tide, past its dominion's cap, for review. */
    public static int washNow(ServerLevel level, int x)
    {
        long now = level.getGameTime();
        long tideTime = now + ShoresClocks.get(level.getServer()).tideShift();
        var lying = new ArrayList<ShoresFlotsam.Washed>();
        for (var pos : LYING.keySet())
            lying.add(new ShoresFlotsam.Washed(pos.getX(), -pos.getZ(), TakenOrigin.OVERWORLD, 0));
        var washed = ShoresFlotsam.wash(level.getSeed(), now, x, lying, ShoresFlotsam.MOST);
        int laid = 0;
        for (int index = 0; index < washed.size(); index++)
        {
            var each = washed.get(index);
            var pending = new Pending(each, now, ShoresFlotsam.takenAt(tideTime, each.inland()), DaedalusHash.mix(level.getSeed(), now, each.x(), index));
            if (lay(level, pending))
                laid++;
        }
        return laid;
    }

    /** Lays one bundle of a world on the ground at a place, wet, to be taken by the next tide over it, for review. */
    public static BlockPos layNow(ServerLevel level, BlockPos at, TakenOrigin origin)
    {
        long now = level.getGameTime();
        long tideTime = now + ShoresClocks.get(level.getServer()).tideShift();
        place(level, at, origin, ShoresFlotsam.takenAt(tideTime, -at.getZ()), DaedalusHash.mix(level.getSeed(), now, at.getX(), at.getZ()));
        return at;
    }

    /** Crumbles, or dries, every bundle loaded within a reach of a place, opened or not, for review. */
    public static int each(ServerLevel level, BlockPos near, int reach, boolean crumble)
    {
        var found = new ArrayList<FlotsamTile>();
        for (int cx = (near.getX() - reach) >> 4; cx <= (near.getX() + reach) >> 4; cx++)
        {
            for (int cz = (near.getZ() - reach) >> 4; cz <= (near.getZ() + reach) >> 4; cz++)
            {
                if (!level.hasChunk(cx, cz))
                    continue;
                for (var entity : level.getChunk(cx, cz).getBlockEntities().values())
                {
                    if (entity instanceof FlotsamTile tile && tile.getBlockPos().closerThan(near, reach))
                        found.add(tile);
                }
            }
        }
        for (var tile : found)
        {
            if (crumble)
                tile.crumble(level);
            else if (tile.getBlockState().getValue(FlotsamBlock.FRESH))
                level.setBlockAndUpdate(tile.getBlockPos(), tile.getBlockState().setValue(FlotsamBlock.FRESH, false));
        }
        return found.size();
    }

    /** Whether a bundle may lie here: open air on the bare strand, the ash, sand or glass the tide leaves. */
    private static boolean strand(ServerLevel level, BlockPos at)
    {
        var ground = level.getBlockState(at.below());
        boolean bare = ground.is(ShoresContent.BONE_SAND) || ground.is(ShoresContent.BLACK_GLASS) || ground.is(ShoresContent.ASH_SOIL);
        return bare && level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir();
    }

    /** Sets a bundle of a world down wet on the strand, filled from its world's table, to crumble at a tide time. */
    public static void place(ServerLevel level, BlockPos at, TakenOrigin origin, long takenAt, long seed)
    {
        var random = level.getRandom();
        var kind = ShoresFlotsam.kindOf(origin);
        var state = ShoresContent.FLOTSAM.defaultBlockState()
                .setValue(FlotsamBlock.SHAPE, FlotsamBlock.Shape.of(kind))
                .setValue(FlotsamBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random))
                .setValue(FlotsamBlock.FRESH, true)
                .setValue(FlotsamBlock.CLOTH, kind == ShoresFlotsam.Kind.BUNDLE ? DungeonTheme.valueOf(origin.name()).ordinal() : 0);
        level.setBlock(at, state, Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof FlotsamTile tile)
        {
            tile.wash(table(origin), seed, takenAt);
            LYING.put(at.immutable(), level.getGameTime());
        }
        level.scheduleTick(at, ShoresContent.FLOTSAM, FlotsamBlock.FRESH_TICKS);
        level.playSound(null, at, SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 0.9F, 0.7F);
        level.sendParticles(ParticleTypes.SQUID_INK, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.02);
    }

    /** A bundle lying loaded says so now and then, so Gleaners can find it. */
    static void lies(ServerLevel level, BlockPos pos, FlotsamTile tile)
    {
        if (tile.sealed())
            LYING.put(pos.immutable(), level.getGameTime());
        else
            gone(level, pos);
    }

    static void gone(ServerLevel level, BlockPos pos)
    {
        LYING.remove(pos);
        CLAIMS.remove(pos);
    }

    /**
     * The nearest unopened bundle within {@link #GLEAN_REACH} of a Gleaner's home that no other Gleaner is making for and it hasn't lately given up on,
     * now claimed by this one, or null.
     */
    public static @Nullable BlockPos claim(ServerLevel level, Gleaner gleaner, BlockPos home)
    {
        BlockPos best = null;
        double nearest = Double.MAX_VALUE;
        for (var pos : LYING.keySet())
        {
            var claimant = CLAIMS.get(pos);
            if (claimant != null && !claimant.equals(gleaner.getUUID()) && level.getEntity(claimant) instanceof Gleaner other && other.isAlive())
                continue;
            if (gleaner.shuns(pos) || home.distSqr(pos) > GLEAN_REACH * GLEAN_REACH || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof FlotsamTile tile) || !tile.sealed())
                continue;
            double away = gleaner.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            if (away < nearest)
            {
                nearest = away;
                best = pos;
            }
        }
        if (best != null)
            CLAIMS.put(best, gleaner.getUUID());
        return best;
    }

    /** Lets go of a Gleaner's claim on a bundle. */
    public static void release(BlockPos pos, Gleaner gleaner)
    {
        CLAIMS.remove(pos, gleaner.getUUID());
    }

    /** The bundles lying loaded, for review. */
    public static List<BlockPos> lying()
    {
        return List.copyOf(LYING.keySet());
    }

    /** Forgets which players the falling tide has already left things near, so it washes for them again, for review. */
    public static void forget()
    {
        WASHED.clear();
        LEFT.forEach(List::clear);
    }
}
