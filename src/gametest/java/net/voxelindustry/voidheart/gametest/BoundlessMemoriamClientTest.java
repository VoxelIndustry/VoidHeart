package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.crystal.CradleResearch;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Boundless Memoriam's first step: a memoriam cradle near its owner's repository drinks their stored knowledge and folds into Boundless Memoriam, which set
 * into a Knowledge Column makes it boundless. A boundless column holds a plain one per ten insights spent, stays boundless when broken and placed again, and
 * shows a window onto runes inside it. Knowing the Boundless Archive cuts the growth of insight prices for good.
 */
public class BoundlessMemoriamClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final BlockPos REPOSITORY = new BlockPos(0, Y, 6);
    private static final BlockPos WELL       = new BlockPos(-3, Y, 3);
    private static final BlockPos CRADLE     = new BlockPos(3, Y, 3);
    private static final BlockPos COLUMN     = new BlockPos(0, Y, 10);
    private static final double   KNOWLEDGE  = 20000;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + Y + " 0.5 0 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);

            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
                useOn(player, REPOSITORY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

                var knowledge = Knowledge.of(minecraft, player.getUUID());
                knowledge.grant(CradleResearch.CRYSTAL_CRADLE);
                knowledge.grant(CradleResearch.researchFor(CrystalHabit.DEEP));
                // The archives Boundless Archive grows from, without which no column counts
                knowledge.grant(id("archive_expansion"));
                knowledge.grant(id("vast_archive"));
                knowledge.grant(PlayerKnowledge.BOUNDLESS_ARCHIVE);
                knowledge.addKnowledge(KNOWLEDGE);
            });
            context.waitTicks(20);

            checkCut(server);
            checkThought(context, server);
            checkColumn(context, server);
            checkBrokenAndPlaced(context, server);
            checkCluster(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /** The Boundless Archive takes the Void Loom's share of the price growth for good, with no Loom near. */
    private static void checkCut(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            expect(knowledge.insightCuts() == 1, "The Boundless Archive alone should take one cut, got " + knowledge.insightCuts());
            double step = Knowledge.rules().insightStep(knowledge.insightCuts());
            expect(step < Knowledge.rules().insightStep(0), "The cut should lower the step between insight prices, got " + step);
        });
    }

    /** A memoriam cradle by the repository drinks knowledge as it grows, and comes out as Boundless Memoriam. */
    private static void checkThought(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + at(WELL) + " voidheart:creative_void_well");
        server.runCommand("setblock " + at(CRADLE) + " voidheart:crystal_cradle");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var cradle = cradle(minecraft.overworld(), CRADLE);
            cradle.claim(player(minecraft).getUUID());
            cradle.seed(CrystalKind.MEMORIAM, 2, CrystalHabit.NONE);
        });
        waitFor(context, server, 100, "A memoriam cradle by its owner's repository should grow on thought",
                minecraft -> cradle(minecraft.overworld(), CRADLE).source() == CrystalCradleTile.Source.THOUGHT);

        double before = server.computeOnServer(minecraft -> knowledge(minecraft).getKnowledge());
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            var cradle = cradle(minecraft.overworld(), CRADLE);
            double after = knowledge(minecraft).getKnowledge();
            expect(after < before, "Growing on thought should drink the knowledge held, it went from " + before + " to " + after);
            expect(cradle.grownOnThought() && cradle.growth().grown() > 0, "The cradle should be growing on thought");
        });

        hideGui(context, true);
        aimFrom(context, server, 1.5, Y + 1.6, 0.5, 2.5, Y + 0.8, 4.5, 20);
        context.takeScreenshot("boundless-thought-motes");
        hideGui(context, false);

        server.runOnServer(minecraft ->
        {
            var cradle = cradle(minecraft.overworld(), CRADLE);
            cradle.finish(CrystalHabit.PLAIN);
            var items = cradle.harvest();
            expect(items.size() == 1 && items.getFirst().is(BoundlessContent.BOUNDLESS_MEMORIAM) && items.getFirst().getCount() == 1,
                    "Two shards grown on thought should come out as one Boundless Memoriam, got " + items);
        });
    }

    /** Pressed into a linked column, the memoriam makes it boundless, and the repository counts it apart with its larger store. */
    private static void checkColumn(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + at(COLUMN) + " voidheart:knowledge_column");
        waitFor(context, server, 200, "The repository should count the column", minecraft -> knowledge(minecraft).getColumns() == 1);
        double plainCap = server.computeOnServer(minecraft -> knowledge(minecraft).cap(Knowledge.rules(), Knowledge.tree(minecraft.registryAccess())));

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BoundlessContent.BOUNDLESS_MEMORIAM));
            useOn(player, COLUMN);
            var state = minecraft.overworld().getBlockState(COLUMN);
            expect(KnowledgeColumnBlock.boundlessMaskOf(state) != 0, "Pressing the memoriam into the column should make it boundless");
            expect(player.getMainHandItem().isEmpty(), "The memoriam should be used up");
        });
        waitFor(context, server, 200, "The repository should count the column as boundless",
                minecraft -> knowledge(minecraft).getBoundlessColumns() == 1 && knowledge(minecraft).getColumns() == 0);
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            var tree = Knowledge.tree(minecraft.registryAccess());
            double cap = knowledge.cap(Knowledge.rules(), tree);
            double expected = plainCap - knowledge.columnCapacity(tree) + knowledge.boundlessCapacity(tree);
            expect(Math.abs(cap - expected) < 1E-6 && cap > plainCap,
                    "A boundless column should hold a plain one per ten insights spent, the cap is " + cap + " where " + expected + " was expected");
        });

        hideGui(context, true);
        double centerX = COLUMN.getX() + 0.25;
        double centerZ = COLUMN.getZ() + 0.25;
        aimFrom(context, server, centerX, Y + 0.2, centerZ - 1.6, centerX, Y + 0.9, centerZ, 20);
        context.takeScreenshot("boundless-column-front");
        aimFrom(context, server, centerX + 1.2, Y + 0.5, centerZ - 1.2, centerX, Y + 0.9, centerZ, 10);
        context.takeScreenshot("boundless-column-angled");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, centerX - 0.6 + step * 0.24, Y + 0.3, centerZ - 1.4, centerX, Y + 0.9, centerZ, 2);
            context.takeScreenshot("boundless-column-sweep-" + step);
        }
        hideGui(context, false);
    }

    /**
     * Boundless columns beside plain and boundless ones, and stacked over them. Seen through a window, the frame's inner walls lie a hair inside
     * the faces of the columns around it, so the two never fight.
     */
    private static void checkCluster(ClientGameTestContext context, TestServerContext server)
    {
        var cluster = COLUMN.east(4);
        String all = "voidheart:knowledge_column[north_west=true,north_east=true,south_west=true,south_east=true";
        server.runCommand("setblock " + at(cluster) + " " + all + ",boundless_north_west=true,boundless_north_east=true]");
        server.runCommand("setblock " + at(cluster.above()) + " " + all + ",boundless_north_west=true,boundless_south_west=true]");
        server.runCommand("setblock " + at(cluster.west()) + " " + all + "]");
        context.waitTicks(40);

        hideGui(context, true);
        double x = cluster.getX() + 0.25;
        double z = cluster.getZ() + 0.25;
        aimFrom(context, server, x - 0.15, Y + 0.9, z - 0.9, x + 0.2, Y + 0.9, z, 20);
        context.takeScreenshot("boundless-cluster-inside-east");
        aimFrom(context, server, x + 0.15, Y + 0.9, z - 0.9, x - 0.2, Y + 0.9, z, 10);
        context.takeScreenshot("boundless-cluster-inside-west");
        aimFrom(context, server, x, Y + 0.5, z - 0.9, x, Y + 1.5, z, 10);
        context.takeScreenshot("boundless-cluster-inside-up");
        aimFrom(context, server, x - 2, Y + 1.4, z - 2.5, x + 0.25, Y + 1, z + 0.25, 10);
        context.takeScreenshot("boundless-cluster");
        hideGui(context, false);
    }

    /** Broken, the column drops as a boundless column, which places boundless again. */
    private static void checkBrokenAndPlaced(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            // A column only drops for a pickaxe
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            player.gameMode.destroyBlock(COLUMN);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(COLUMN).inflate(2));
            expect(drops.stream().anyMatch(drop -> drop.getItem().is(BoundlessContent.BOUNDLESS_KNOWLEDGE_COLUMN)),
                    "The broken column should drop as a boundless column, dropped " + drops.stream().map(drop -> drop.getItem().toString()).toList());
            drops.forEach(ItemEntity::discard);

            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BoundlessContent.BOUNDLESS_KNOWLEDGE_COLUMN));
            useOn(player, COLUMN.below());
            var state = level.getBlockState(COLUMN);
            expect(state.getBlock() instanceof KnowledgeColumnBlock && KnowledgeColumnBlock.boundlessMaskOf(state) != 0,
                    "The boundless column should place boundless again, placed " + state);
        });
    }

    private static CrystalCradleTile cradle(ServerLevel level, BlockPos pos)
    {
        if (level.getBlockEntity(pos) instanceof CrystalCradleTile cradle)
            return cradle;
        throw new AssertionError("Expected a cradle at " + pos);
    }

    private static String at(BlockPos pos)
    {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
