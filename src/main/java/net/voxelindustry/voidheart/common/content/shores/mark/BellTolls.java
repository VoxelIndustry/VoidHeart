package net.voxelindustry.voidheart.common.content.shores.mark;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.content.shores.army.Herald;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.BellFrame;
import net.voxelindustry.voidheart.common.world.shores.BellToll;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Precentor's bells as lures: pulling a bell frame's rope tolls its bell unless it still hangs still from its last toll. A toll turns every Herald
 * within reach of it to it for a while, watching only toward it ({@link #lure}), and tells its dominion's muster of it as if the throne had seen someone
 * there ({@link ThroneWatch#heard}), so the muster sends its wave to the bell. Which Heralds a bell holds is kept here, unsaved.
 */
public final class BellTolls
{
    /** How far up from a rope's block its bell is looked for. */
    private static final int ROPE_REACH = 4;

    private record Lure(BlockPos bell, long until)
    {
    }

    private static final Map<UUID, Lure> LURED = new HashMap<>();

    private BellTolls()
    {
    }

    public static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LURED.clear());
    }

    /** A pull on a bell's rope, or on the bell itself: tolls it, or if it still hangs still, only creaks. */
    public static boolean pull(ServerLevel level, BlockPos pulled, Player player)
    {
        var tile = bellOver(level, pulled);
        if (tile == null)
            return false;
        long now = level.getGameTime();
        if (tile.still(now))
        {
            level.playSound(null, pulled, VoidHeartSounds.BELL_ROPE_TAUT, SoundSource.BLOCKS, 0.8F, 1);
            return false;
        }
        toll(level, tile, now);
        return true;
    }

    /** Tolls a bell now, still or not: it swings, the Heralds near turn to it and its muster hears of it. */
    public static void toll(ServerLevel level, GreatBellTile tile, long now)
    {
        tile.toll(now);
        var bell = tile.getBlockPos();
        var at = Vec3.atCenterOf(bell);
        for (var herald : level.getEntitiesOfClass(Herald.class, new AABB(bell).inflate(BellToll.REACH)))
        {
            if (BellToll.hears(herald.getX(), herald.getEyeY(), herald.getZ(), at.x, at.y, at.z))
                LURED.put(herald.getUUID(), new Lure(bell, now + BellToll.WATCH));
        }
        // On the platform under it, where the wave will hunt
        ThroneWatch.heard(level, ShoresTerrain.dominionNear(bell.getX()), bell.below(BellFrame.BELL));
    }

    /** Lets every bell within reach of a place swing again at once and frees the Heralds they hold, for review; how many bells it found. */
    public static int hush(ServerLevel level, BlockPos around, int reach)
    {
        int bells = 0;
        for (var pos : BlockPos.betweenClosed(around.offset(-reach, -reach, -reach), around.offset(reach, reach, reach)))
        {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof GreatBellTile tile)
            {
                tile.hush();
                bells++;
            }
        }
        LURED.clear();
        return bells;
    }

    /** The bell a Herald watches toward, or null if none holds it. */
    public static @Nullable BlockPos lure(Herald herald, long now)
    {
        var lure = LURED.get(herald.getUUID());
        if (lure == null)
            return null;
        if (now >= lure.until())
        {
            LURED.remove(herald.getUUID());
            return null;
        }
        return lure.bell();
    }

    /** The bell a rope hangs from, or the bell itself, or null. */
    private static @Nullable GreatBellTile bellOver(ServerLevel level, BlockPos pulled)
    {
        for (int up = 0; up <= ROPE_REACH; up++)
        {
            if (level.getBlockEntity(pulled.above(up)) instanceof GreatBellTile tile)
                return tile;
        }
        return null;
    }
}
