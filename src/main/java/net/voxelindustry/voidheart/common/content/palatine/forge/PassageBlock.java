package net.voxelindustry.voidheart.common.content.palatine.forge;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.palatine.quickening.SeatWays;
import net.voxelindustry.voidheart.common.world.palatine.SeatFoot;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

/**
 * The dark in a door at the foot of a descent, and in the forge's own: whoever walks into the one comes out of the other, see {@link ForgeWays}. At the Seat's
 * foot it leads back, see {@link SeatWays}.
 */
public class PassageBlock extends Block
{
    public PassageBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise)
    {
        if (!(level instanceof ServerLevel halls) || !(entity instanceof ServerPlayer player))
            return;
        if (halls.dimension() == VoidPalatine.WORLD_KEY && SeatFoot.holds(pos.getX(), pos.getY(), pos.getZ()))
            SeatWays.tread(player);
        else
            ForgeWays.tread(halls, player, pos);
    }
}
