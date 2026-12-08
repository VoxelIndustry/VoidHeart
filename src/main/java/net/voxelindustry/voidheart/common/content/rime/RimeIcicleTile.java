package net.voxelindustry.voidheart.common.content.rime;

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
 * Watches the way under an icicle's tip. A player passing under it, or a mob hunting someone, shakes it loose. Mobs only wandering by leave it be, so a
 * hall keeps its icicles until someone comes.
 */
public class RimeIcicleTile extends TileBase
{
    /** How far to either side of the column a passer starts it. */
    public static final double REACH = 1.0;
    /** How far down it looks for its floor, and how far it reaches when it finds none. */
    public static final int MAX_DROP = 10;

    private static final int CHECK_INTERVAL = 4;

    public RimeIcicleTile(BlockPos pos, BlockState state)
    {
        super(RimeContent.ICICLE_TILE, pos, state);
    }

    void tickServer(ServerLevel level)
    {
        var pos = getBlockPos();
        if ((level.getGameTime() + pos.asLong()) % CHECK_INTERVAL != 0)
            return;

        var below = below(level, pos);
        if (!level.getEntitiesOfClass(LivingEntity.class, below, RimeIcicleTile::startsIt).isEmpty())
            RimeIcicleBlock.loosen(level, pos);
    }

    public static AABB below(BlockGetter level, BlockPos tip)
    {
        int drop = floorDrop(level, tip);
        return new AABB(tip.getX() + 0.5 - REACH, tip.getY() - drop, tip.getZ() + 0.5 - REACH, tip.getX() + 0.5 + REACH, tip.getY(), tip.getZ() + 0.5 + REACH);
    }

    /**
     * How many blocks of open air hang under the tip before its floor.
     */
    public static int floorDrop(BlockGetter level, BlockPos tip)
    {
        var cursor = tip.mutable();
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
