package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.survey.SurveyCairnBlock;
import net.voxelindustry.voidheart.common.content.shores.survey.SurveyStakeBlock;
import net.voxelindustry.voidheart.common.world.shores.ShoresIsletTower;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresSurvey;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The sealed dominion's survey and the snapped towers off the coast's ends on real blocks. Every cairn stands two blocks tall and every stake one, each
 * rag turned to the next station as planned; a cairn broken by its top with a pickaxe drops one cairn and takes its foot with it, and a stake broken by
 * hand drops itself. The last islet off each end holds its tower, its chain running out to hang over the void. Takes pictures of the survey from the
 * landing, a cairn and a stake close, the tower from its door and its top, and its chain from the side.
 */
public class ShoresSurveyClientTest implements FabricClientGameTest
{
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    CHUNK_WAIT_TICKS    = 400;
    /** How many marks along the line the landing's picture looks. */
    private static final int    LOOK_ALONG          = 5;
    private static final String IN                  = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores fret stop");
            server.runCommand("voidheart shores muster drill calm 600");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand("execute as @a run voidheart shores survey");
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("voidheart curse stop @a");
                server.runCommand("gamemode creative @a");
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                hideGui(context, true);
                checkSurvey(context, world, server, plan);
                checkIslet(context, world, server, plan, false);
                checkIslet(context, world, server, plan, true);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void checkSurvey(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresPlan plan)
    {
        var survey = plan.survey();
        var marks = survey.marks();
        var first = marks.getFirst();
        var along = marks.get(Math.min(LOOK_ALONG, marks.size() - 1));
        int[] start = survey.start();
        aim(context, server, start[0] + 0.5, first.y() + 4, start[1] + 6.5, along.x() + 0.5, along.y(), along.z() + 0.5);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.takeScreenshot("shores-survey-landing");

        // Every mark stands as planned, its rag turned to the next station
        for (int index = 0; index < marks.size(); index++)
        {
            var mark = marks.get(index);
            var as = "the survey's mark " + index + " at " + mark.x() + " " + mark.y() + " " + mark.z();
            server.runCommand("execute as @a run voidheart shores survey " + index);
            waitFor(context, server, CHUNK_WAIT_TICKS, as + " should be loaded", minecraft -> VoidShores.level(minecraft).isLoaded(new BlockPos(mark.x(), mark.y(), mark.z())));
            server.runOnServer(minecraft ->
            {
                var level = VoidShores.level(minecraft);
                var facing = facing(mark);
                var foot = level.getBlockState(new BlockPos(mark.x(), mark.y(), mark.z()));
                if (mark.cairn())
                {
                    var top = level.getBlockState(new BlockPos(mark.x(), mark.y() + 1, mark.z()));
                    expect(foot.is(ShoresContent.SURVEY_CAIRN) && foot.getValue(SurveyCairnBlock.HALF) == DoubleBlockHalf.LOWER
                           && foot.getValue(SurveyCairnBlock.FACING) == facing, as + " should be a cairn's foot facing " + facing + ", not " + foot);
                    expect(top.is(ShoresContent.SURVEY_CAIRN) && top.getValue(SurveyCairnBlock.HALF) == DoubleBlockHalf.UPPER
                           && top.getValue(SurveyCairnBlock.FACING) == facing, as + " should be topped by a cairn's top, not " + top);
                }
                else
                    expect(foot.is(ShoresContent.SURVEY_STAKE) && foot.getValue(SurveyStakeBlock.FACING) == facing,
                            as + " should be a stake facing " + facing + ", not " + foot);
                expect(!level.getBlockState(new BlockPos(mark.x(), mark.y() - 1, mark.z())).isAir(), as + " should stand on the ground");
                expect(level.getBlockState(new BlockPos(mark.x(), mark.y() + mark.height(), mark.z())).isAir(), as + " should stand in the open");
            });
        }

        // A cairn and a stake close
        var cairn = marks.stream().filter(ShoresSurvey.Mark::cairn).skip(1).findFirst().orElseThrow();
        var stake = marks.stream().filter(mark -> !mark.cairn()).findFirst().orElseThrow();
        aim(context, server, cairn.x() + 2.5, cairn.y() + 0.4, cairn.z() + 2.5, cairn.x() + 0.5, cairn.y() + 0.9, cairn.z() + 0.5);
        context.takeScreenshot("shores-survey-cairn");
        aim(context, server, cairn.x() - 1.5, cairn.y() + 0.4, cairn.z() + 2.5, cairn.x() + 0.5, cairn.y() + 0.9, cairn.z() + 0.5);
        context.takeScreenshot("shores-survey-cairn-other-side");
        aim(context, server, stake.x() + 2.0, stake.y() + 0.2, stake.z() + 1.5, stake.x() + 0.5, stake.y() + 0.6, stake.z() + 0.5);
        context.takeScreenshot("shores-survey-stake");

        // A cairn broken by its top drops one cairn and takes its foot with it; a stake broken by hand drops itself
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 1000 4 true");
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            var top = new BlockPos(cairn.x(), cairn.y() + 1, cairn.z());
            expect(player.gameMode.destroyBlock(top), "A cairn's top should break");
            expect(level.getBlockState(top).isAir() && level.getBlockState(top.below()).isAir(), "Breaking a cairn's top should take its foot with it");
            int dropped = dropped(minecraft, top, ShoresContent.SURVEY_CAIRN.asItem());
            expect(dropped == 1, "A broken cairn should drop one cairn, not " + dropped);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var foot = new BlockPos(stake.x(), stake.y(), stake.z());
            expect(player.gameMode.destroyBlock(foot), "A stake should break");
            dropped = dropped(minecraft, foot, ShoresContent.SURVEY_STAKE.asItem());
            expect(dropped == 1, "A stake broken by hand should drop one stake, not " + dropped);
        });
        server.runCommand("gamemode creative @a");
    }

    private static void checkIslet(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresPlan plan, boolean west)
    {
        var end = west ? "west" : "east";
        ShoresIsletTower tower = plan.isletTower(west);
        expect(tower != null, "The last islet off the " + end + " end should hold a tower");
        var mooring = tower.mooring();
        var chain = mooring.chain();
        server.runCommand("execute as @a run voidheart shores islet " + end);
        fly(server);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot("shores-islet-" + end + "-door");
        server.runCommand("execute as @a run voidheart shores islet " + end + " top");
        fly(server);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot("shores-islet-" + end + "-top");

        // Its chain runs out to hang over the void
        int last = chain.cells() - 1;
        int lastZ = chain.lastZ();
        expect(ShoresTerrain.top(plan, chain.x(), lastZ) == ShoresTerrain.NONE, "The " + end + " tower's chain should end over the void");
        waitFor(context, server, CHUNK_WAIT_TICKS, () -> "The " + end + " tower's chain should hang over the void at " + chain.x() + " " + lastZ, minecraft ->
        {
            var level = VoidShores.level(minecraft);
            int y = chain.halves(last) / 2;
            if (!level.isLoaded(new BlockPos(chain.x(), y, lastZ)))
                return false;
            for (int dy = -3; dy <= 2; dy++)
            {
                if (level.getBlockState(new BlockPos(chain.x(), y + dy, lastZ)).is(ShoresContent.MOORING_CHAIN))
                    return true;
            }
            return false;
        });
        int middle = chain.cells() / 2;
        double middleZ = chain.firstZ() + middle + 0.5;
        double side = west ? -26 : 26;
        aim(context, server, chain.x() + side + 0.5, mooring.deck() + 6, middleZ, chain.x() + 0.5, chain.halves(middle) / 2.0 - 4, middleZ);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot("shores-islet-" + end + "-chain");
    }

    /** The way a mark's rag is turned, as the survey's compass names it. */
    private static Direction facing(ShoresSurvey.Mark mark)
    {
        return switch (mark.facing())
        {
            case 0 -> Direction.NORTH;
            case 1 -> Direction.EAST;
            case 2 -> Direction.SOUTH;
            default -> Direction.WEST;
        };
    }

    private static int dropped(MinecraftServer minecraft, BlockPos at, Item item)
    {
        return VoidShores.level(minecraft).getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3), entity -> entity.getItem().is(item))
                .stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static void aim(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand(IN + aimedPose(feetX, feetY, feetZ, x, y, z));
        // Landing ends creative flight, so it is set again before the wait, or the player falls out of the pose
        fly(server);
        context.waitTicks(5);
    }

    private static void fly(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }
}
