package net.voxelindustry.voidheart.common.content.research;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartMenus;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Holds no slot: its only use is telling the server who is looking at a repository, and for how long.
 */
public class KnowledgeRepositoryMenu extends AbstractContainerMenu
{
    @Getter
    private final BlockPos pos;

    /** On the server, the owner of the repository a covenant mate is reading, or null when the owner reads their own. Nothing is done in their name. */
    @Getter
    private @Nullable UUID visiting;

    public void setVisiting(@Nullable UUID visiting)
    {
        this.visiting = visiting;
    }

    public KnowledgeRepositoryMenu(int containerId, Inventory inventory, BlockPos pos)
    {
        super(VoidHeartMenus.KNOWLEDGE_REPOSITORY, containerId);
        this.pos = pos;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex)
    {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player)
    {
        // A mate reading someone else's repository only stays while they are still a mate
        if (visiting != null && player.level() instanceof net.minecraft.server.level.ServerLevel level
            && !net.voxelindustry.voidheart.common.content.covenant.Covenants.allied(level.getServer(), visiting, player.getUUID()))
            return false;
        return player.level().getBlockState(pos).is(VoidHeartBlocks.KNOWLEDGE_REPOSITORY)
                && net.voxelindustry.voidheart.common.content.body.farhand.FarHand.keeps(player, pos, 8);
    }
}
