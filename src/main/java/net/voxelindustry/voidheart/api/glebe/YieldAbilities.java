package net.voxelindustry.voidheart.api.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;

/** What an addon's yield gives, called on the server. */
@ApiStatus.Experimental
public interface YieldAbilities
{
    /** Called for each ripe cell whose feed is met, once a step of the glebe, every eight seconds. A large glebe holds hundreds, so keep it light. */
    default void ripe(ServerLevel level, BlockPos cell)
    {
    }

    /**
     * A player uses what they hold, or an empty hand, on a ripe cell. What is returned falls at the cell, which goes back to grown to ripen again; return
     * nothing to leave it ripe. Take what it costs from {@code held} yourself, and only when you return something.
     */
    default List<ItemStack> harvest(ServerLevel level, BlockPos cell, Player player, ItemStack held)
    {
        return List.of();
    }
}
