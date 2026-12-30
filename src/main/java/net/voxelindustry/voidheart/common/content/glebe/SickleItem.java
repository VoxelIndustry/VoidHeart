package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.abomination.labour.Harvests;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin;
import net.voxelindustry.voidheart.common.content.mycosis.EmberMyceliumBlock;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures;
import net.voxelindustry.voidheart.common.item.LoreItem;

import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Cuts a scion from wild growth, a void-touched weed or a dungeon's flora, from a hedge cross or from a glebe's ripe cell, taking what it cut with it. A ripe
 * crop it reaps and plants back.
 */
public class SickleItem extends LoreItem
{
    public SickleItem(Properties properties, String... loreKeys)
    {
        super(properties, loreKeys);
    }

    /** Used on a made creature, it cuts a Perennial Seed of it, see {@code Perennials}; on a kneeling Changeling, it cuts the graft off its host. */
    @Override
    public InteractionResult interactLivingEntity(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.player.Player player,
                                                  net.minecraft.world.entity.LivingEntity target, net.minecraft.world.InteractionHand hand)
    {
        if (target instanceof net.voxelindustry.voidheart.common.content.abomination.Abomination body)
            return net.voxelindustry.voidheart.common.content.abomination.Perennials.cut(player, body);
        if (target instanceof net.minecraft.world.entity.Mob host)
            return net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings.sickle(player, host, hand);
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (state.is(Verdures.VERDURE))
        {
            if (level instanceof ServerLevel server)
            {
                Verdures.reap(server, pos, context.getPlayer() instanceof ServerPlayer player ? player : null);
                if (context.getPlayer() != null)
                    context.getItemInHand().hurtAndBreak(1, context.getPlayer(), context.getHand().asEquipmentSlot());
            }
            return InteractionResult.SUCCESS;
        }
        if (Harvests.ripeCrop(state))
        {
            if (level instanceof ServerLevel server)
            {
                for (var drop : Harvests.reap(server, pos, state, context.getPlayer()))
                    Block.popResource(server, pos, drop);
                if (context.getPlayer() != null)
                    context.getItemInHand().hurtAndBreak(1, context.getPlayer(), context.getHand().asEquipmentSlot());
            }
            return InteractionResult.SUCCESS;
        }
        var wild = GlebeContent.wildSource(state);
        // Ember mycelium is a floor, cut from its live growth only and left as ash to grow back
        if (wild == WildStock.Source.EMBER_MYCELIUM && state.getValue(EmberMyceliumBlock.PHASE) != EmberMyceliumBlock.Phase.DORMANT)
            return InteractionResult.PASS;
        boolean hedge = state.is(GlebeContent.HEDGE_CROSS);
        boolean weed = wild != null || hedge;
        if (!weed && !GlebeContent.isCell(state))
            return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;

        Genome genome;
        Origin origin;
        if (hedge)
        {
            // One no glebe raised, set by hand, is only a weed
            var cross = GlebeState.growsIn(server) ? GlebeState.get(server).crossAt(pos) : null;
            genome = cross != null ? cross : WildStock.cut(new SplittableRandom(server.getRandom().nextLong()));
            origin = cross != null ? crossed(GlebeState.get(server).glebe(), pos) : Origin.wild(WildStock.Source.WEED);
        }
        else if (weed)
        {
            genome = WildStock.cut(wild, new SplittableRandom(server.getRandom().nextLong()));
            origin = Origin.wild(wild);
        }
        else
        {
            var glebe = GlebeState.get(server).glebe();
            var cell = glebe.cell(pos.asLong());
            var planting = cell == null ? null : glebe.planting(cell.planting());
            if (planting == null)
                return InteractionResult.FAIL;
            if (!glebe.givesScion(pos.asLong()))
            {
                if (context.getPlayer() instanceof ServerPlayer player)
                    player.sendOverlayMessage(Component.translatable(MODID + ".sickle.unripe"));
                return InteractionResult.FAIL;
            }
            genome = planting.genome();
            var founder = glebe.founder(planting.lineage());
            var shaped = planting.shaped();
            origin = glebe.isSport(planting) ? Origin.sport(founder == planting ? null : founder.genome(), shaped.isEmpty() ? null : shaped.getLast()) : Origin.GLEBE;
        }
        // Wild growth goes with its cutting, leaving the water a sea plant stood in
        if (wild == WildStock.Source.EMBER_MYCELIUM)
            server.setBlock(pos, state.setValue(EmberMyceliumBlock.PHASE, EmberMyceliumBlock.Phase.ASH), Block.UPDATE_ALL);
        else if (weed)
            server.removeBlock(pos, false);
        else
            server.setBlock(pos, GlebeContent.emptyState(state), Block.UPDATE_ALL);
        Block.popResource(server, pos, ScionItem.of(genome));
        server.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8F, 1.2F);
        if (context.getPlayer() instanceof ServerPlayer player)
            Herbals.cut(player, genome, origin);
        if (context.getPlayer() != null)
            context.getItemInHand().hurtAndBreak(1, context.getPlayer(), context.getHand().asEquipmentSlot());
        return InteractionResult.SUCCESS;
    }

    /** Where a hedge cross came from: the two strains it stood between, as far as they still grow. */
    private static Origin crossed(Glebe glebe, BlockPos pos)
    {
        var hedge = glebe.hedgeAt(pos.asLong());
        var mother = hedge == null ? null : glebe.planting(hedge.mother());
        var father = hedge == null ? null : glebe.planting(hedge.father());
        return Origin.hedge(mother == null ? null : mother.genome(), father == null ? null : father.genome());
    }
}
