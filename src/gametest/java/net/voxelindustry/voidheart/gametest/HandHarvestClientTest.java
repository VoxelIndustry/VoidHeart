package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.rime.RimeContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Wood, cloth, glass and crystal come away in the hand, through the real survival break, while stone and metal still drop nothing without a pickaxe.
 */
public class HandHarvestClientTest implements FabricClientGameTest
{
    private static final int GROUND = -60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("fill -4 " + (GROUND - 1) + " -4 20 " + (GROUND - 1) + " 4 voidheart:voidstone_polished");
            server.runCommand("tp @a 8 " + GROUND + " 2");
            context.waitTicks(20);

            List<Block> byHand = List.of(
                    VoidHeartBlocks.SMALL_RUBRUM_BUNDLE,
                    VoidHeartBlocks.MEDIUM_MEMORIAM_BUNDLE,
                    VoidHeartBlocks.daedalusProp(DaedalusProp.BOOKS),
                    VoidHeartBlocks.daedalusProp(DaedalusProp.CRATES),
                    VoidHeartBlocks.daedalusProp(DaedalusProp.MIRROR),
                    VoidHeartBlocks.underwayProp(UnderwayProp.CRATE),
                    VoidHeartBlocks.underwayProp(UnderwayProp.PAPERS),
                    VoidHeartBlocks.underwayProp(UnderwayProp.WALL_LAMP),
                    AtelierContent.prop(AtelierProp.STOOL));
            List<Block> pickaxeOnly = List.of(
                    VoidHeartBlocks.VOIDSTONE,
                    VoidHeartBlocks.daedalusProp(DaedalusProp.GEARS),
                    VoidHeartBlocks.underwayProp(UnderwayProp.DRUM));

            for (int i = 0; i < byHand.size(); i++)
                breakByHand(context, server, byHand.get(i), new BlockPos(-3 + i * 2, GROUND, -2), true);
            for (int i = 0; i < pickaxeOnly.size(); i++)
                breakByHand(context, server, pickaxeOnly.get(i), new BlockPos(-3 + i * 2, GROUND, 2), false);

            // Void ice keeps vanilla ice's rule: silk touch takes it, on any tool now, not only a pickaxe
            var ice = new BlockPos(18, GROUND, 0);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                var level = player.level();
                level.setBlockAndUpdate(ice, RimeContent.VOID_ICE.defaultBlockState());
                var shovel = new ItemStack(Items.IRON_SHOVEL);
                shovel.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
                player.setItemInHand(InteractionHand.MAIN_HAND, shovel);
                player.gameMode.destroyBlock(ice);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            });
            context.waitTicks(2);
            server.runOnServer(minecraft ->
            {
                var level = player(minecraft).level();
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(ice).inflate(1.5));
                if (drops.size() != 1 || !drops.getFirst().getItem().is(RimeContent.VOID_ICE.asItem()))
                    throw new AssertionError("Void ice taken with a silk touch shovel should drop itself, got " + drops);
                drops.forEach(ItemEntity::discard);

                // The tool their material suits still takes them fastest
                checkTag(VoidHeartBlocks.SMALL_RUBRUM_BUNDLE, BlockTags.MINEABLE_WITH_PICKAXE);
                checkTag(RimeContent.VOID_ICE, BlockTags.MINEABLE_WITH_PICKAXE);
                checkTag(VoidHeartBlocks.underwayProp(UnderwayProp.CRATE), BlockTags.MINEABLE_WITH_AXE);
                checkTag(VoidHeartBlocks.daedalusProp(DaedalusProp.CRATES), BlockTags.MINEABLE_WITH_AXE);
                checkTag(VoidHeartBlocks.underwayProp(UnderwayProp.WALL_LAMP), BlockTags.MINEABLE_WITH_PICKAXE);
                if (VoidHeartBlocks.underwayProp(UnderwayProp.CRATE).defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE))
                    throw new AssertionError("A wooden crate should no longer be a pickaxe's");
            });
        }
    }

    private static void breakByHand(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
                                    Block block, BlockPos pos, boolean drops)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.level().setBlockAndUpdate(pos, block.defaultBlockState());
            if (!player.level().getBlockState(pos).is(block))
                throw new AssertionError(block + " could not be placed for the test");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.destroyBlock(pos);
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = player(minecraft).level();
            if (!level.getBlockState(pos).isAir())
                throw new AssertionError(block + " should have been broken");
            var items = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.9));
            boolean dropped = items.stream().anyMatch(item -> item.getItem().is(block.asItem()));
            if (dropped != drops)
                throw new AssertionError(block + (drops ? " broken by hand should drop itself" : " broken by hand should drop nothing") + ", got " + items);
            items.forEach(ItemEntity::discard);
        });
    }

    private static void checkTag(Block block, net.minecraft.tags.TagKey<Block> tag)
    {
        if (!block.defaultBlockState().is(tag))
            throw new AssertionError(block + " should be in " + tag.location());
    }
}
