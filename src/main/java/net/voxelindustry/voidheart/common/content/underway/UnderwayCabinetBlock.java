package net.voxelindustry.voidheart.common.content.underway;

import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.energy.storage.RubrumCellItem;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

/**
 * The breaker cabinet at the threshold of a section. A rubrum cell set in it powers the section until the cell runs dry, and wakes all of its security. A Breaker Fuse set across a live one blows its board out for a while. The cell and its charge are kept by {@link UnderwaySecurity}, not by the block, which only shows them.
 */
public class UnderwayCabinetBlock extends UnderwayPropBlock
{
    public UnderwayCabinetBlock(Properties properties, UnderwayProp prop)
    {
        super(properties, prop);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.is(UnderwayTools.BREAKER_FUSE))
            return blowFuse(stack, level, pos, player);
        if (!stack.is(RubrumContent.RUBRUM_CELL))
            return stack.isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer visitor))
            return InteractionResult.SUCCESS;

        var security = UnderwaySecurity.of(server);
        var key = UnderwaySecurity.Key.at(pos);
        String refusal = null;
        if (security == null || key == null)
            refusal = "unwired";
        else if (security.hasCell(key))
            refusal = "busy";
        else if (RubrumCellItem.charge(stack) <= 0)
            refusal = "empty_cell";
        if (refusal != null)
        {
            visitor.sendOverlayMessage(Component.translatable("voidheart.underway_cabinet." + refusal));
            return InteractionResult.SUCCESS;
        }
        long charge = RubrumCellItem.charge(stack);
        var habit = CrystalBundles.habitOf(stack);
        stack.consume(1, player);
        boolean wasLive = security.isLive(server, key);
        security.insertCell(server, key, charge, habit);
        if (!wasLive && security.isLive(server, key))
            Milestone.SECTION_RESTORED.reach(visitor);
        return InteractionResult.SUCCESS;
    }

    /** Sets a Breaker Fuse across a live section's board, which blows it out for a while, the fuse with it. */
    private static InteractionResult blowFuse(ItemStack stack, Level level, BlockPos pos, Player player)
    {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer visitor))
            return InteractionResult.SUCCESS;
        var security = UnderwaySecurity.of(server);
        var key = UnderwaySecurity.Key.at(pos);
        var refusal = security == null || key == null ? "unwired" : security.blowFuse(server, key);
        if (refusal != null)
        {
            visitor.sendOverlayMessage(Component.translatable("voidheart.underway_cabinet." + refusal));
            return InteractionResult.SUCCESS;
        }
        stack.consume(1, player);
        server.playSound(null, pos, net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.4F);
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 16, 0.3, 0.3, 0.3, 0.2);
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;
        var security = UnderwaySecurity.of(server);
        var key = UnderwaySecurity.Key.at(pos);
        if (security == null || key == null || !security.hasCell(key))
            return InteractionResult.PASS;

        var cell = CrystalBundles.withHabit(new ItemStack(RubrumContent.RUBRUM_CELL), security.cellHabit(key));
        RubrumCellItem.setCharge(cell, security.removeCell(server, key));
        player.getInventory().placeItemBackInInventory(cell, Prediction.SERVER_ONLY);
        return InteractionResult.SUCCESS;
    }
}
