package net.voxelindustry.voidheart.common.invasion.worm;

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
 * died. Over water it rises out of the breach's throat with fins; on land it bursts out of the ground in front of the tear.
 */
public final class Jormungandrs
{
    private static final int CHECK_TICKS = 100;
    // How far in front of the tear a land worm bursts out
    private static final double LANDING = 7;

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
        return sendOut(level, breach, Gorgers.hasThroat(level, breach));
    }

    public static @Nullable Jormungandr sendOut(ServerLevel level, Breach breach, boolean sea)
    {
        var core = breach.core();
        if (sea)
        {
            var middle = BreachThroat.middle(breach.yaw());
            double x = core.getX() + middle[0] + 0.5, z = core.getZ() + middle[1] + 0.5;
            double y = Jormungandr.seaTop(level, x, z) - JormungandrBalance.SWIM_DEPTH;
            return Jormungandr.emerge(level, breach, true, x, y, z, breach.yaw() + 180);
        }
        double angle = Math.toRadians(breach.yaw());
        double x = core.getX() + 0.5 - Math.sin(angle) * LANDING, z = core.getZ() + 0.5 + Math.cos(angle) * LANDING;
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)) + JormungandrBalance.HEAD_GIRTH / 2 - 0.7;
        return Jormungandr.emerge(level, breach, false, x, y, z, breach.yaw());
    }
}
