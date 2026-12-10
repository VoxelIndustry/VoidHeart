package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block of a breach's rib. It can't be mined: a player's blow on it harms the whole rib instead, through {@link BreachRibs}.
 */
public class BreachRibBlock extends Block
{
    public BreachRibBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player)
    {
        super.attack(state, level, pos, player);
        if (level instanceof ServerLevel server)
            BreachRibs.strike(server, pos, player);
        else
            // A blow spends the swing on the client too, so its cooldown shows as the server reckons it
            player.resetAttackStrengthTicker();
    }
}
