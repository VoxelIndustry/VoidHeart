package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;

/**
 * Watches the floor under a chandelier. A player passing beneath it, or a mob hunting someone, sets it swaying loose. Mobs only wandering by leave it be,
 * so a hall keeps its chandeliers until someone comes.
 */
public class ChandelierTile extends TileBase
{
    /** How far from under its hub a passer starts it. */
    public static final double REACH = 3.0;
    /** How far down it looks for its floor. */
    public static final int MAX_DROP = 24;

    private static final int CHECK_INTERVAL = 4;

    public ChandelierTile(BlockPos pos, BlockState state)
    {
        super(TheatreContent.CHANDELIER_TILE, pos, state);
    }

    void tickServer(ServerLevel level)
    {
        var pos = getBlockPos();
        if ((level.getGameTime() + pos.asLong()) % CHECK_INTERVAL != 0)
            return;
        if (!level.getEntitiesOfClass(LivingEntity.class, below(level, pos), ChandelierTile::startsIt).isEmpty())
            ChandelierBlock.loosen(level, pos);
    }

    public static AABB below(BlockGetter level, BlockPos hub)
    {
        int drop = floorDrop(level, hub);
        return new AABB(hub.getX() + 0.5 - REACH, hub.getY() - drop, hub.getZ() + 0.5 - REACH, hub.getX() + 0.5 + REACH, hub.getY(), hub.getZ() + 0.5 + REACH);
    }

    /**
     * How many blocks of open air hang under the hub before its floor.
     */
    public static int floorDrop(BlockGetter level, BlockPos hub)
    {
        var cursor = hub.mutable();
        for (int drop = 1; drop <= MAX_DROP; drop++)
        {
            cursor.move(0, -1, 0);
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty())
                return drop - 1;
        }
        return MAX_DROP;
    }

    private static boolean startsIt(LivingEntity entity)
    {
        if (!entity.isAlive() || entity.isSpectator())
            return false;
        if (entity instanceof Player player)
            return !player.isCreative();
        return entity instanceof Mob mob && mob.getTarget() != null;
    }
}
