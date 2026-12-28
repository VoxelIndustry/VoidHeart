package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;

import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Each habit past the carpet, set on an island of grass in a plank floor: refused before Climbing Things, then a stalk stands in columns no taller than
 * four, a creeper climbs a stone wall clinging to it, a canopy roofs its island three blocks up and a root grows through the soil, going back to dirt
 * when cut. None leaves its island.
 */
public class GlebeHabitsClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;
    private static final int HALF   = 3;

    private static final int STALK_X   = 47;
    private static final int CREEPER_X = 59;
    private static final int CANOPY_X  = 71;
    private static final int ROOT_X    = 83;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                tpFlying(server, 65.5, CELL + 18, -16.5);
                context.waitTicks(20);
                world.getConnection().waitForChunksRender();
                server.runCommand("fill 40 " + GROUND + " -10 90 " + GROUND + " 10 oak_planks");
                server.runCommand("fill 40 " + CELL + " -10 90 " + (CELL + 8) + " 10 air");
                for (int x : new int[] { STALK_X, CREEPER_X, CANOPY_X, ROOT_X })
                    server.runCommand("fill " + (x - HALF) + " " + GROUND + " " + -HALF + " " + (x + HALF) + " " + GROUND + " " + HALF + " grass_block");
                // The creeper's wall runs across its island, stone the glebe takes as ground
                server.runCommand("fill " + CREEPER_X + " " + CELL + " " + -HALF + " " + CREEPER_X + " " + (CELL + 4) + " " + HALF + " stone");
                context.waitTicks(5);

                // Before Climbing Things, a stalk won't take
                plant(server, Allele.STALK, Allele.RUNNER, new BlockPos(STALK_X, GROUND, 0), Direction.UP);
                context.waitTicks(2);
                expect(plantings(server) == 0, "a stalk took before Climbing Things");

                server.runCommand("execute as @a run voidheart research grant voidheart:climbing_things");
                context.waitTicks(5);
                plant(server, Allele.STALK, Allele.RUNNER, new BlockPos(STALK_X, GROUND, 0), Direction.UP);
                plant(server, Allele.CREEPER, Allele.RUNNER, new BlockPos(CREEPER_X, CELL + 1, 0), Direction.WEST);
                plant(server, Allele.CANOPY, Allele.RUNNER, new BlockPos(CANOPY_X, GROUND, 0), Direction.UP);
                plant(server, Allele.ROOT, Allele.RHIZOME, new BlockPos(ROOT_X, GROUND, 0), Direction.UP);
                context.waitTicks(2);
                expect(plantings(server) == 4, "only " + plantings(server) + " of the four habits took");
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(new BlockPos(CANOPY_X, CELL + 2, 0)).is(GlebeContent.GLEBE_CANOPY)),
                        "the canopy wasn't hung three blocks over its ground");
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(new BlockPos(ROOT_X, GROUND, 0)).is(GlebeContent.GLEBE_ROOT)),
                        "the root didn't take the soil it was set in");

                server.runCommand("voidheart glebe grow 600");
                context.waitTicks(5);

                expect(server.computeOnServer(GlebeHabitsClientTest::mismatched) == 0, "a cell's block isn't its strain's habit");
                expect(server.computeOnServer(GlebeHabitsClientTest::strayed) == 0, "a glebe left its island");

                int stalks = count(server, Allele.STALK, pos -> true);
                expect(stalks >= 15, "the stalk grew only " + stalks + " cells");
                expect(count(server, Allele.STALK, pos -> pos.getY() > CELL) > 0, "no stalk stood more than one block");
                expect(count(server, Allele.STALK, pos -> pos.getY() > CELL + 3) == 0, "a stalk grew past four blocks");

                int creepers = count(server, Allele.CREEPER, pos -> true);
                expect(creepers >= 8, "the creeper grew only " + creepers + " cells");
                expect(count(server, Allele.CREEPER, pos -> pos.getY() >= CELL + 3) > 0, "the creeper never climbed its wall");
                expect(server.computeOnServer(minecraft -> cellsOf(minecraft, Allele.CREEPER, pos ->
                {
                    var state = minecraft.overworld().getBlockState(pos);
                    return GlebeCreeperBlock.CLINGS.stream().noneMatch(face -> state.getValue(GlebeCreeperBlock.FACES.get(face)));
                })) == 0, "a creeper cell clings to nothing");

                int canopies = count(server, Allele.CANOPY, pos -> true);
                expect(canopies >= 15, "the canopy grew only " + canopies + " cells");
                expect(count(server, Allele.CANOPY, pos -> pos.getY() != CELL + 2) == 0, "a canopy cell hangs at the wrong height");

                int roots = count(server, Allele.ROOT, pos -> true);
                expect(roots >= 15, "the root grew only " + roots + " cells");
                expect(count(server, Allele.ROOT, pos -> pos.getY() > GROUND) == 0, "a root grew out of the ground");

                hideGui(context, true);
                aimFrom(context, server, 53.5, CELL + 6, -10.5, STALK_X + 0.5, CELL + 1, 0.5);
                context.takeScreenshot("glebe-habit-stalk");
                aimFrom(context, server, CREEPER_X - 6.5, CELL + 4, -7.5, CREEPER_X + 0.5, CELL + 2, 0.5);
                context.takeScreenshot("glebe-habit-creeper");
                aimFrom(context, server, CANOPY_X - 1.5, CELL + 0.2, -5.5, CANOPY_X + 0.5, CELL + 2.9, 0.5);
                context.takeScreenshot("glebe-habit-canopy-under");
                aimFrom(context, server, CANOPY_X + 0.5, CELL + 9, -8.5, CANOPY_X + 0.5, CELL + 2, 0.5);
                context.takeScreenshot("glebe-habit-canopy-over");
                aimFrom(context, server, ROOT_X + 0.5, CELL + 5, -7.5, ROOT_X + 0.5, GROUND, 0.5);
                context.takeScreenshot("glebe-habit-root");

                // Cut, a root gives its scion and leaves dirt
                var root = server.computeOnServer(minecraft -> firstCell(minecraft, Allele.ROOT));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
                    useOn(player, root);
                });
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(root).is(Blocks.DIRT)), "a cut root didn't go back to dirt");
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(1.5),
                        item -> item.getItem().is(GlebeContent.SCION)).size()) == 1, "the cut root gave no scion");

                // A cell swapped for another habit's block, as when a rival of another habit takes it, stays held
                var swapped = server.computeOnServer(minecraft -> firstCell(minecraft, Allele.STALK));
                server.runOnServer(minecraft -> minecraft.overworld().setBlock(swapped, GlebeContent.GLEBE_CANOPY.defaultBlockState(), 3));
                context.waitTicks(1);
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().cell(swapped.asLong()) != null),
                        "a cell swapped for another habit's block was dropped from its glebe");

                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void plant(TestServerContext server, Allele habit, Allele spread, BlockPos clicked, Direction face)
    {
        var genome = Genome.pure(habit, spread, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(genome));
            var hit = new BlockHitResult(Vec3.atCenterOf(clicked).relative(face, 0.5), face, clicked, false);
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        });
    }

    private static int plantings(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().size());
    }

    private static int count(TestServerContext server, Allele habit, Predicate<BlockPos> check)
    {
        return server.computeOnServer(minecraft -> cellsOf(minecraft, habit, check));
    }

    private static int cellsOf(MinecraftServer minecraft, Allele habit, Predicate<BlockPos> check)
    {
        int count = 0;
        for (var planting : GlebeState.get(minecraft.overworld()).glebe().plantings())
        {
            if (planting.genome().expressed(Locus.HABIT) != habit)
                continue;
            for (long cell : planting.cells())
            {
                if (check.test(BlockPos.of(cell)))
                    count++;
            }
        }
        return count;
    }

    private static BlockPos firstCell(MinecraftServer minecraft, Allele habit)
    {
        for (var planting : GlebeState.get(minecraft.overworld()).glebe().plantings())
        {
            long[] ripe = GlebeState.get(minecraft.overworld()).glebe().ripe(planting.id());
            if (planting.genome().expressed(Locus.HABIT) == habit && ripe.length > 0)
                return BlockPos.of(ripe[0]);
        }
        throw new AssertionError("no ripe " + habit + " cell");
    }

    private static int mismatched(MinecraftServer minecraft)
    {
        int count = 0;
        for (var planting : GlebeState.get(minecraft.overworld()).glebe().plantings())
        {
            var block = GlebeContent.blockFor(planting.genome().expressed(Locus.HABIT));
            for (long cell : planting.cells())
            {
                if (!minecraft.overworld().getBlockState(BlockPos.of(cell)).is(block))
                    count++;
            }
        }
        return count;
    }

    private static int strayed(MinecraftServer minecraft)
    {
        int count = 0;
        for (var planting : GlebeState.get(minecraft.overworld()).glebe().plantings())
        {
            int home = switch (planting.genome().expressed(Locus.HABIT).kind())
            {
                case STALK -> STALK_X;
                case CREEPER -> CREEPER_X;
                case CANOPY -> CANOPY_X;
                default -> ROOT_X;
            };
            for (long cell : planting.cells())
            {
                var pos = BlockPos.of(cell);
                // A creeper may cling to the wall's far ends, a block past the island
                int reach = HALF + (planting.genome().expressed(Locus.HABIT) == Allele.CREEPER ? 1 : 0);
                if (Math.abs(pos.getX() - home) > reach || Math.abs(pos.getZ()) > reach)
                    count++;
            }
        }
        return count;
    }
}
