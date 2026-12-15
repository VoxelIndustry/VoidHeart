package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.item.LoreItem;

import java.util.SplittableRandom;

/** Cuts a scion from a void-touched weed, or from a glebe's cell, taking the cell with it. */
public class SickleItem extends LoreItem
{
    public SickleItem(Properties properties, String... loreKeys)
    {
        super(properties, loreKeys);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        boolean weed = state.is(GlebeContent.VOID_WEED);
        if (!weed && !GlebeContent.isCell(state))
            return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;

        Genome genome;
        if (weed)
            genome = WildStock.cut(new SplittableRandom(server.getRandom().nextLong()));
        else
        {
            var glebe = GlebeState.get(server).glebe();
            var cell = glebe.cell(pos.asLong());
            var planting = cell == null ? null : glebe.planting(cell.planting());
            if (planting == null)
                return InteractionResult.FAIL;
            genome = planting.genome();
        }
        server.setBlock(pos, weed ? Blocks.AIR.defaultBlockState() : GlebeContent.emptyState(state), Block.UPDATE_ALL);
        Block.popResource(server, pos, ScionItem.of(genome));
        server.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8F, 1.2F);
        if (context.getPlayer() != null)
            context.getItemInHand().hurtAndBreak(1, context.getPlayer(), EquipmentSlot.MAINHAND);
        return InteractionResult.SUCCESS;
    }
}
