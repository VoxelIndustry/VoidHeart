package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Void-fed glebe pays for its growth. On the real clock, a cell in the field of a pylon a creative well supplies grows, and one in the field of a pylon
 * with nothing supplying it stays a sprout; with the well taken away the first stops growing too. In a pocket, which has no grid, a cell waits while the
 * pocket's reserve holds no Void, and grows once Void is poured in, the reserve paying for it.
 */
public class GlebeVoidDrawClientTest implements FabricClientGameTest
{
    private static final int CELL = FLAT_FEET;

    private static final BlockPos WELL       = new BlockPos(0, CELL, 40);
    private static final BlockPos PYLON      = new BlockPos(12, CELL, 40);
    private static final BlockPos FED        = new BlockPos(26, CELL, 40);
    // Further from the lit pylon than two large fields link, and out of the well's field
    private static final BlockPos DARK_PYLON = new BlockPos(-24, CELL, 40);
    private static final BlockPos STARVED    = new BlockPos(-30, CELL, 40);

    private static final Genome VOID_STRAIN = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.VOID, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);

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
                tpFlying(server, 0.5, CELL + 10, 30.5);
                context.waitTicks(10);
                inTheWorld(context, server);
                inAPocket(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void inTheWorld(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            placePylon(level, PYLON);
            placePylon(level, DARK_PYLON);
        });
        waitFor(context, server, 200, () -> "the plots never came under their pylons alone: " + server.computeOnServer(minecraft ->
                        VoidGrid.pylonsCovering(minecraft.overworld(), FED).size() + " pylons and " + VoidGrid.creativeWellsCovering(minecraft.overworld(), FED).size()
                        + " wells over the fed plot, " + VoidGrid.pylonsCovering(minecraft.overworld(), STARVED).size() + " pylons and "
                        + VoidGrid.creativeWellsCovering(minecraft.overworld(), STARVED).size() + " wells over the starved one"),
                minecraft -> !VoidGrid.pylonsCovering(minecraft.overworld(), FED).isEmpty() && VoidGrid.creativeWellsCovering(minecraft.overworld(), FED).isEmpty()
                             && !VoidGrid.pylonsCovering(minecraft.overworld(), STARVED).isEmpty() && VoidGrid.creativeWellsCovering(minecraft.overworld(), STARVED).isEmpty());

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            GlebeState.get(level).plant(level, VOID_STRAIN, FED, owner);
            GlebeState.get(level).plant(level, VOID_STRAIN, STARVED, owner);
        });
        waitFor(context, server, 40 * GlebeBalance.STEP_TICKS, () -> "the cell under a supplied pylon never grew out of a sprout, age " + age(server, FED),
                minecraft -> age(minecraft.overworld(), FED) >= GlebeBalance.GROWN_STEPS);
        int starved = age(server, STARVED);
        expect(starved == 0, "the cell under a pylon nothing supplies grew to age " + starved);

        // Without its well the pylon passes nothing: once the step under way is done, the cell stops
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, Blocks.AIR.defaultBlockState()));
        context.waitTicks(2 * GlebeBalance.STEP_TICKS + 20);
        int before = age(server, FED);
        context.waitTicks(3 * GlebeBalance.STEP_TICKS);
        int after = age(server, FED);
        expect(after == before, "the cell kept growing with its pylon unsupplied, from age " + before + " to " + after);
        System.out.println("[GlebeVoidDraw] fed cell stopped at age " + after + ", starved cell at " + age(server, STARVED));

        // Jade says why the starved cell waits, with the HUD shown
        hideGui(context, false);
        JadeSeen.cellData = null;
        aimFrom(context, server, STARVED.getX() + 0.5, CELL + 2, STARVED.getZ() - 1.5, STARVED.getX() + 0.5, CELL + 0.05, STARVED.getZ() + 0.5);
        context.waitFor(minecraft -> JadeSeen.cellData != null && JadeSeen.cellData.contains("fed"), 400);
        expect(!JadeSeen.cellData.getBooleanOr("fed", true), "Jade was told the starved cell is fed: " + JadeSeen.cellData);
        context.waitTicks(10);
        context.takeScreenshot("glebe-void-draw-jade-starved");

        hideGui(context, true);
        aimFrom(context, server, FED.getX() + 0.5, CELL + 3, FED.getZ() - 3.5, FED.getX() + 0.5, CELL, FED.getZ() + 0.5);
        context.takeScreenshot("glebe-void-draw-fed");
        aimFrom(context, server, STARVED.getX() + 0.5, CELL + 3, STARVED.getZ() - 3.5, STARVED.getX() + 0.5, CELL, STARVED.getZ() + 0.5);
        context.takeScreenshot("glebe-void-draw-starved");
        hideGui(context, false);
    }

    private static void inAPocket(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("voidheart pocket create @a");
        context.waitTicks(10);
        var heart = server.computeOnServer(minecraft -> pocket(minecraft).pocketPos());
        var cell = heart.offset(3, 2, 3);
        server.runCommand("execute in voidheart:void run tp @a " + (heart.getX() + 0.5) + " " + (heart.getY() + 3) + " " + (heart.getZ() + 0.5));
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var level = voidLevel(minecraft);
            expect(pocket(minecraft).contains(cell), "the pocket plot " + cell + " lies outside the pocket");
            level.setBlockAndUpdate(cell.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            for (int up = 0; up < 3; up++)
                level.setBlockAndUpdate(cell.above(up), Blocks.AIR.defaultBlockState());
            // A Ravenous Storage in the pocket gives its reserve room
            level.setBlockAndUpdate(heart.offset(-3, 2, -3), VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
        });
        context.waitTicks(20);
        server.runOnServer(minecraft -> GlebeState.get(voidLevel(minecraft)).plant(voidLevel(minecraft), VOID_STRAIN, cell, player(minecraft).getUUID()));
        context.waitTicks(3 * GlebeBalance.STEP_TICKS);
        int empty = age(server, voidLevel(server), cell);
        expect(empty == 0, "the pocket cell grew to age " + empty + " with no Void in the reserve");

        server.runCommand("execute as @a run voidheart hoard reserve voidheart:void 500");
        long poured = reserveVoid(server);
        expect(poured > 0, "the reserve took no Void");
        waitFor(context, server, 20 * GlebeBalance.STEP_TICKS, () -> "the pocket cell never grew on its reserve's Void, age " + age(server, voidLevel(server), cell),
                minecraft -> age(voidLevel(minecraft), cell) >= 3);
        long left = reserveVoid(server);
        expect(left < poured, "the reserve paid nothing for the pocket cell's growth: " + poured + " before, " + left + " after");
        System.out.println("[GlebeVoidDraw] pocket reserve paid " + (poured - left) + " Void");
    }

    private static void placePylon(ServerLevel level, BlockPos pylon)
    {
        level.setBlockAndUpdate(pylon, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
        level.setBlockAndUpdate(pylon.above(), VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
    }

    private static long reserveVoid(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> PocketHoard.get(minecraft).of(player(minecraft).getUUID()).reserve().amountOf(EssenceRegistry.VOID));
    }

    private static VoidHeartData pocket(MinecraftServer minecraft)
    {
        return VoidPocketState.getVoidPocketState(voidLevel(minecraft)).getHeartData(player(minecraft).getUUID());
    }

    private static ServerLevel voidLevel(MinecraftServer minecraft)
    {
        return minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
    }

    private static ServerLevel voidLevel(TestServerContext server)
    {
        return server.computeOnServer(GlebeVoidDrawClientTest::voidLevel);
    }

    private static int age(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> age(minecraft.overworld(), pos));
    }

    private static int age(TestServerContext server, ServerLevel level, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> age(level, pos));
    }

    private static int age(ServerLevel level, BlockPos pos)
    {
        var cell = GlebeState.get(level).glebe().cell(pos.asLong());
        return cell == null ? -1 : cell.age();
    }
}
