package net.voxelindustry.voidheart.common.invasion.worm;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachThroat;
import net.voxelindustry.voidheart.common.invasion.Gorgers;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import org.jspecify.annotations.Nullable;

/**
 * Sends a breach's worm out once the breach has called its sky tear: one at a time, the next {@link JormungandrBalance#RESPAWN_TICKS} after the last
 * died. Over the sea it rises with fins out of the deep water nearest the breach's throat; on land it bursts out of the ground in front of the tear.
 */
public final class Jormungandrs
{
    private static final int CHECK_TICKS = 100;
    // How far in front of the tear a land worm bursts out
    private static final double LANDING = 7;
    // How far from its throat a sea worm may rise, how deep the water must be there for it to swim, and how much of its land under water makes a
    // breach a sea breach even with no water under its throat
    private static final int    SEA_SEARCH = 20;
    private static final int    SEA_DEPTH  = 3;
    private static final float  SEA_SHARE  = 0.5F;

    private Jormungandrs()
    {
    }

    public static void tick(ServerLevel level, Breach breach)
    {
        if (Math.floorMod(level.getGameTime() + breach.node(), CHECK_TICKS) != 0)
            return;
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.isSpawningMonsters())
            return;
        if (breach.stage().ordinal() < HarvestStage.CALL.ordinal())
            return;
        var state = BellyState.get(level.getServer());
        int living = state.livingOf(breach.instance());
        if (living >= 0)
        {
            forgetLost(level, state, living);
            return;
        }
        if (level.getServer().overworld().getGameTime() < state.nextWormAt(breach.instance()))
            return;
        sendOut(level, breach);
    }

    /**
     * A worm gone from where it was last seen, its ground loaded and it nowhere, as one killed by a command that left no word: its breach may send
     * another after the usual wait.
     */
    private static void forgetLost(ServerLevel level, BellyState state, int index)
    {
        var belly = state.get(index);
        if (belly == null || belly.seen() == null || belly.seen().dimension() != level.dimension())
            return;
        var pos = belly.seen().pos();
        if (!level.areEntitiesLoaded(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4)) || level.getEntity(belly.worm()) != null)
            return;
        state.breakHeart(index);
        state.wormDied(index, belly.seen(), 0, level.getServer().overworld().getGameTime());
    }

    /** One worm out of a breach now, whatever its stage and wait, for review. */
    public static @Nullable Jormungandr sendOut(ServerLevel level, Breach breach)
    {
        var rise = seaRise(level, breach);
        // A breach over the sea sends out its sea worm, as does one whose landing in front of the tear lies in deep water, where a land worm can't go
        boolean sea = rise != null && (Gorgers.hasThroat(level, breach) || breach.isFitted() && breach.wetShare() >= SEA_SHARE || deep(level, landing(breach)));
        return sea ? rise(level, breach, rise) : land(level, breach);
    }

    public static @Nullable Jormungandr sendOut(ServerLevel level, Breach breach, boolean sea)
    {
        if (!sea)
            return land(level, breach);
        var rise = seaRise(level, breach);
        if (rise == null)
        {
            var core = breach.core();
            var middle = BreachThroat.middle(breach.yaw());
            rise = new double[] { core.getX() + middle[0] + 0.5, core.getZ() + middle[1] + 0.5 };
        }
        return rise(level, breach, rise);
    }

    private static @Nullable Jormungandr rise(ServerLevel level, Breach breach, double[] at)
    {
        double y = Jormungandr.seaTop(level, at[0], at[1]) - JormungandrBalance.SWIM_DEPTH;
        return Jormungandr.emerge(level, breach, true, at[0], y, at[1], breach.yaw() + 180);
    }

    private static @Nullable Jormungandr land(ServerLevel level, Breach breach)
    {
        var at = landing(breach);
        double x = at[0], z = at[1];
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)) + JormungandrBalance.HEAD_GIRTH / 2 - 0.7;
        return Jormungandr.emerge(level, breach, false, x, y, z, breach.yaw());
    }

    private static double[] landing(Breach breach)
    {
        var core = breach.core();
        double angle = Math.toRadians(breach.yaw());
        return new double[] { core.getX() + 0.5 - Math.sin(angle) * LANDING, core.getZ() + 0.5 + Math.cos(angle) * LANDING };
    }

    /** Whether open water at least {@link #SEA_DEPTH} deep lies at a column, under any raft laid over it. */
    private static boolean deep(ServerLevel level, double[] at)
    {
        return level.isLoaded(BlockPos.containing(at[0], level.getSeaLevel(), at[1])) && Jormungandr.seaDepth(level, at[0], at[1]) >= SEA_DEPTH;
    }

    /**
     * Where a sea worm rises: the water deep enough for it to swim nearest the breach's throat, its throat first, or null where no such water lies near.
     * The throat alone can't tell, as the raft, the ribs or a shallow bank may lie under it while the breach floats over open sea.
     */
    static double @Nullable [] seaRise(ServerLevel level, Breach breach)
    {
        var core = breach.core();
        var middle = BreachThroat.middle(breach.yaw());
        int tx = core.getX() + middle[0], tz = core.getZ() + middle[1];
        double[] best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int dx = -SEA_SEARCH; dx <= SEA_SEARCH; dx += 2)
            for (int dz = -SEA_SEARCH; dz <= SEA_SEARCH; dz += 2)
            {
                int distance = dx * dx + dz * dz;
                if (distance >= bestDistance || distance > SEA_SEARCH * SEA_SEARCH)
                    continue;
                double[] at = { tx + dx + 0.5, tz + dz + 0.5 };
                if (deep(level, at))
                {
                    best = at;
                    bestDistance = distance;
                }
            }
        return best;
    }
}
