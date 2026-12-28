package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStoreys;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.energy.storage.CellSocketTile;
import net.voxelindustry.voidheart.common.energy.storage.RubrumBalance;
import net.voxelindustry.voidheart.common.energy.storage.RubrumCellItem;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What strains of one side lend each other in the level. A root by a channel carries its water inland to a carpet growing over it, which one over bare
 * ground never gets, until the root is cut between them. A Dark carpet ripens at noon under a canopy and waits in the open. A creeper set on a stalk by hand
 * climbs it away from any wall, binds it, and falls with it. A root carries a pylon's field to a carpet past its edge, drawing on it where the root meets
 * the field, so the carpet stops when the field runs dry. One in the field of a pylon nothing supplies is fed by the root all the same, and paid for where
 * the root meets the other. A root feeds a canopy up its own trunk. Jade names what lends a feed.
 */
public class GlebeStoreysClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    // The channel, the lane its root runs down and the carpets over it and beside it
    private static final int      CHANNEL_X = 40;
    private static final int      LANE_END  = 60;
    private static final BlockPos ROOT      = new BlockPos(CHANNEL_X + 1, GROUND, 0);
    private static final BlockPos INLAND    = new BlockPos(56, CELL, 0);
    private static final BlockPos ROOTLESS  = new BlockPos(56, CELL, 9);

    private static final BlockPos CANOPY = new BlockPos(75, CELL + 2, 0);
    private static final BlockPos SHADED = new BlockPos(76, CELL, 1);
    private static final BlockPos BRIGHT = new BlockPos(75, CELL, 10);

    private static final BlockPos STALK = new BlockPos(90, CELL, 0);

    private static final BlockPos WELL  = new BlockPos(200, CELL, 40);
    private static final BlockPos PYLON = new BlockPos(212, CELL, 40);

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
                server.runCommand("execute as @a run voidheart research grant voidheart:climbing_things");
                tpFlying(server, 65.5, CELL + 14, -12.5);
                context.waitTicks(20);
                world.getConnection().waitForChunksRender();
                server.runCommand("fill 36 " + GROUND + " -8 100 " + GROUND + " 14 oak_planks");
                server.runCommand("fill 36 " + CELL + " -8 100 " + (CELL + 8) + " 14 air");
                rootCarriesWater(context, server);
                canopyShades(context, server);
                creeperClimbsStalks(context, server);
                rootCarriesVoid(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static Genome strain(Allele habit, Allele spread, Allele feed, Allele yield)
    {
        return Genome.pure(habit, spread, feed, yield, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    }

    private static void rootCarriesWater(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill " + (CHANNEL_X + 1) + " " + GROUND + " -1 " + LANE_END + " " + GROUND + " 1 grass_block");
        server.runCommand("fill " + CHANNEL_X + " " + GROUND + " -1 " + CHANNEL_X + " " + GROUND + " 1 water");
        server.runCommand("fill 55 " + GROUND + " 8 57 " + GROUND + " 10 grass_block");
        context.waitTicks(5);
        plant(server, strain(Allele.CARPET, Allele.RUNNER, Allele.WATER, Allele.FRUIT), INLAND);
        plant(server, strain(Allele.CARPET, Allele.RUNNER, Allele.WATER, Allele.FRUIT), ROOTLESS);
        grow(server, 20);
        expect(age(server, INLAND) == 0, "the carpet grew inland to age " + age(server, INLAND) + " before any root came");

        plant(server, strain(Allele.ROOT, Allele.RUNNER, Allele.WATER, Allele.NOTHING), ROOT);
        grow(server, 1500);
        context.waitTicks(5);
        int inland = age(server, INLAND);
        expect(inland == GlebeBalance.RIPE_STEPS, "the carpet over the root is only of age " + inland);
        expect(lender(server, INLAND) == GlebeStoreys.Lender.ROOT, "the inland carpet is fed by " + lender(server, INLAND) + ", not the root under it");
        expect(lender(server, INLAND.below()) == GlebeStoreys.Lender.ROOT, "the root under the carpet isn't fed along itself");
        expect(age(server, ROOTLESS) == 0, "the carpet with no root under it grew to age " + age(server, ROOTLESS));
        expect(server.computeOnServer(GlebeStoreysClientTest::mismatched) == 0, "a cell's block isn't its strain's habit once a carpet lies over a root");
        System.out.println("[Glebe storeys] root lane " + cells(server, Allele.ROOT) + " cells, carpets " + cells(server, Allele.CARPET));

        jade(context, server, INLAND, "root", "glebe-storeys-jade-root");
        hideGui(context, true);
        aimFrom(context, server, 50.5, CELL + 6, -8.5, 50.5, GROUND, 0.5);
        context.takeScreenshot("glebe-storeys-root-lane");
        aimFrom(context, server, INLAND.getX() - 1.5, CELL + 1.5, -3.2, INLAND.getX() + 0.5, CELL, 0.5);
        context.takeScreenshot("glebe-storeys-carpet-over-root");

        // A canopy's trunk stands between it and the root, which feeds it through it
        var treetop = new BlockPos(52, CELL + 2, -5);
        server.runCommand("fill " + (CHANNEL_X + 1) + " " + GROUND + " -5 53 " + GROUND + " -5 grass_block");
        server.runCommand("setblock " + CHANNEL_X + " " + GROUND + " -5 water");
        context.waitTicks(5);
        plant(server, strain(Allele.ROOT, Allele.RUNNER, Allele.WATER, Allele.NOTHING), new BlockPos(CHANNEL_X + 1, GROUND, -5));
        for (int grown = 0; grown < 12000 && !server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(treetop.atY(GROUND)).is(GlebeContent.GLEBE_ROOT)); grown += 300)
        {
            grow(server, 300);
            context.waitTicks(2);
        }
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(treetop.atY(GROUND)).is(GlebeContent.GLEBE_ROOT)), "the root never came under the canopy's place");
        plant(server, strain(Allele.CANOPY, Allele.RUNNER, Allele.WATER, Allele.NOTHING), treetop);
        grow(server, 60);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(treetop.below()).is(GlebeContent.GLEBE_TRUNK)), "no trunk stands under the canopy");
        expect(lender(server, treetop) == GlebeStoreys.Lender.ROOT, "the canopy is fed by " + lender(server, treetop) + ", not the root under its trunk");
        expect(age(server, treetop) == GlebeBalance.RIPE_STEPS, "the canopy over the root is only of age " + age(server, treetop));

        // Stone laid across the lane cuts the root in two
        server.runCommand("fill 50 " + (GROUND - 2) + " -1 50 " + GROUND + " 1 stone");
        context.waitTicks(5);
        grow(server, 1);
        expect(!fed(server, INLAND), "the inland carpet is still fed with its root cut off from the water");
        expect(age(server, INLAND) == GlebeBalance.RIPE_STEPS, "the inland carpet wilted with its root cut");
    }

    private static void canopyShades(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 71 " + GROUND + " -4 79 " + GROUND + " 4 grass_block");
        server.runCommand("fill 74 " + GROUND + " 9 76 " + GROUND + " 11 grass_block");
        context.waitTicks(5);
        plant(server, strain(Allele.CANOPY, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING), CANOPY);
        plant(server, strain(Allele.CARPET, Allele.RUNNER, Allele.DARK, Allele.GLOW), SHADED);
        plant(server, strain(Allele.CARPET, Allele.RUNNER, Allele.DARK, Allele.GLOW), BRIGHT);
        grow(server, 6);
        expect(age(server, SHADED) == 0, "the Dark carpet grew before the canopy stood over it");
        grow(server, 600);
        context.waitTicks(5);
        expect(age(server, SHADED) == GlebeBalance.RIPE_STEPS, "the Dark carpet under the canopy is only of age " + age(server, SHADED));
        expect(lender(server, SHADED) == GlebeStoreys.Lender.CANOPY, "the shaded carpet is fed by " + lender(server, SHADED) + ", not the canopy over it");
        expect(age(server, BRIGHT) == 0, "the Dark carpet in the open grew at noon to age " + age(server, BRIGHT));

        jade(context, server, SHADED, "canopy", "glebe-storeys-jade-canopy");
        hideGui(context, true);
        aimFrom(context, server, 75.5, CELL + 0.6, -7.5, 75.5, CELL + 1, 0.5);
        context.takeScreenshot("glebe-storeys-canopy");
    }

    private static void creeperClimbsStalks(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 86 " + GROUND + " -4 94 " + GROUND + " 4 grass_block");
        context.waitTicks(5);
        // Set apart, so there is room to climb between them
        for (var pos : List.of(STALK, STALK.offset(2, 0, 1), STALK.offset(0, 0, 3)))
            plant(server, strain(Allele.STALK, Allele.BUD, Allele.LIGHT, Allele.NOTHING), pos);
        grow(server, 60);
        context.waitTicks(5);
        // By hand, on the stalk's side, with no wall anywhere near
        var set = STALK.west();
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int up = 0; up < 4; up++)
                if (!level.getBlockState(set.above(up)).isAir())
                    level.setBlockAndUpdate(set.above(up), Blocks.AIR.defaultBlockState());
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(strain(Allele.CREEPER, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT)));
            var hit = new BlockHitResult(Vec3.atCenterOf(STALK).relative(Direction.WEST, 0.18), Direction.WEST, STALK, false);
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        });
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(set).is(GlebeContent.GLEBE_CREEPER)),
                "a creeper scion didn't take on a stalk's side, but left " + server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(set)));
        // How fast it climbs is chance's
        for (int more = 0; more < 8 && cells(server, Allele.CREEPER) < 9; more++)
            grow(server, 360);
        context.waitTicks(5);
        int climbing = cells(server, Allele.CREEPER);
        expect(climbing >= 9, "the creeper grew only " + climbing + " cells on the stalks");
        expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).boundAt(minecraft.overworld(), STALK)), "the creeper doesn't bind the stalk it climbs");
        System.out.println("[Glebe storeys] " + climbing + " creeper cells on " + cells(server, Allele.STALK) + " of stalk");

        hideGui(context, true);
        aimFrom(context, server, STALK.getX() - 4.5, CELL + 1.5, -4.5, STALK.getX() + 0.5, CELL + 1.3, 1);
        context.takeScreenshot("glebe-storeys-creeper");
        aimFrom(context, server, STALK.getX() - 2.2, CELL + 1.2, -1.2, STALK.getX() + 0.5, CELL + 1.2, 0.5);
        context.takeScreenshot("glebe-storeys-creeper-near");

        // One stalk alone, with room all round it
        var lone = new BlockPos(97, CELL, 10);
        server.runCommand("setblock 97 " + GROUND + " 10 grass_block");
        context.waitTicks(2);
        plant(server, strain(Allele.STALK, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING), lone);
        grow(server, 1200);
        plant(server, strain(Allele.CREEPER, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING), lone.west());
        grow(server, 1500);
        context.waitTicks(5);
        int wound = server.computeOnServer(minecraft ->
        {
            int sides = 0;
            for (var side : Direction.Plane.HORIZONTAL)
                if (minecraft.overworld().getBlockState(lone.relative(side)).is(GlebeContent.GLEBE_CREEPER))
                    sides++;
            return sides;
        });
        expect(wound == 4, "the creeper wound round only " + wound + " sides of a lone stalk");
        aimFrom(context, server, lone.getX() - 2.8, CELL + 1.6, lone.getZ() - 3.2, lone.getX() + 0.5, CELL + 1.4, lone.getZ() + 0.5);
        context.takeScreenshot("glebe-storeys-creeper-lone");

        server.runCommand("fill 85 " + CELL + " -5 98 " + (CELL + 6) + " 11 air replace voidheart:glebe_stalk");
        context.waitTicks(10);
        expect(cells(server, Allele.CREEPER) == 0, cells(server, Allele.CREEPER) + " creeper cells hang on nothing with their stalks gone");
    }

    /**
     * One of two cells a root feeds stands in a field of its own, hung so high that it reaches neither the root under it nor the cell beside it. Able to feed it,
     * the field leaves it to the root while that feeds it well, and takes it back once the root falls short.
     */
    private static void ownFieldTakesBack(ClientGameTestContext context, TestServerContext server, int edge, BlockPos carpet, List<BlockPos> gone)
    {
        server.runCommand("fill " + (edge - 3) + " " + CELL + " 40 " + (edge + 8) + " " + CELL + " 40 torch");
        server.runCommand("fill " + carpet.getX() + " " + CELL + " 40 " + (carpet.getX() - 1) + " " + CELL + " 40 air");
        server.runCommand("fill " + (carpet.getX() + 1) + " " + GROUND + " 40 " + (edge + 8) + " " + GROUND + " 40 oak_planks");
        var bundle = server.computeOnServer(minecraft ->
        {
            int radius = VoidGrid.pylonsCovering(minecraft.overworld(), PYLON.offset(4, -1, 0)).getFirst().radius();
            for (int up = radius * 3 / 5; up <= radius; up++)
            {
                int along = (int) Math.sqrt(radius * radius - up * up);
                if (along * along + (up + 1) * (up + 1) > radius * radius)
                    return carpet.offset(along, up, 0);
            }
            throw new AssertionError("no field of radius " + radius + " ends between the carpet and the root under it");
        });
        var socket = bundle.offset(1, 0, 1);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var pos : gone)
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(bundle.below(), VoidGridContent.AZURIUM_PYLON.defaultBlockState());
            level.setBlockAndUpdate(bundle, VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            level.setBlockAndUpdate(socket, RubrumContent.CELL_SOCKET.defaultBlockState());
            charge(minecraft, socket, RubrumBalance.CELL_CAPACITY);
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        });
        waitFor(context, server, 200, "the high field never gave the carpet's place anything, or the first never came back", minecraft ->
                VoidEnergy.availableStanding(minecraft.overworld(), carpet) > 0 && VoidEnergy.availableStanding(minecraft.overworld(), new BlockPos(edge, GROUND, 40)) > 0);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(VoidEnergy.drawsFrom(level, carpet.below()).isEmpty() && VoidEnergy.drawsFrom(level, carpet.west()).isEmpty(), "the high field reaches past the carpet");
            expect(java.util.Collections.disjoint(VoidEnergy.drawsFrom(level, carpet), VoidEnergy.drawsFrom(level, new BlockPos(edge, GROUND, 40))), "the high pylon is linked to the supplied one");
            charge(minecraft, socket, 0);
        });
        plant(server, strain(Allele.CARPET, Allele.SESSILE, Allele.VOID, Allele.NOTHING), carpet);
        server.runOnServer(minecraft ->
        {
            var state = GlebeState.get(minecraft.overworld());
            expect(state.sow(minecraft.overworld(), state.glebe().cell(carpet.asLong()).planting(), carpet.west()) != null, "no second cell was sown");
        });
        waitFor(context, server, 12 * GlebeBalance.STEP_TICKS, () -> "the root never fed both cells, ages " + age(server, carpet) + " and " + age(server, carpet.west()),
                minecraft -> age(minecraft, carpet) >= 2 && age(minecraft, carpet.west()) >= 2);
        server.runOnServer(minecraft -> charge(minecraft, socket, RubrumBalance.CELL_CAPACITY));
        int fedByRoot = age(server, carpet);
        waitFor(context, server, 4 * GlebeBalance.STEP_TICKS, "the carpet stopped", minecraft -> age(minecraft, carpet) >= fedByRoot + 2);
        expect(!server.computeOnServer(minecraft -> drawnAt(minecraft, carpet)), "the carpet left a root that feeds it well");

        // Short for half a step, and back before it ends
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, Blocks.AIR.defaultBlockState()));
        context.waitTicks(GlebeBalance.STEP_TICKS / 2);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState()));
        waitFor(context, server, GlebeBalance.STEP_TICKS, "the carpet's own field never took it back from a root that fell short", minecraft -> drawnAt(minecraft, carpet));
        int own = age(server, carpet);
        waitFor(context, server, 3 * GlebeBalance.STEP_TICKS, "the carpet never grew on its own field again", minecraft -> age(minecraft, carpet) > own);
    }

    /** Sets a rubrum cell of that charge in a socket. */
    private static void charge(MinecraftServer minecraft, BlockPos socket, long charge)
    {
        var cell = new ItemStack(RubrumContent.RUBRUM_CELL);
        RubrumCellItem.setCharge(cell, charge);
        ((CellSocketTile) minecraft.overworld().getBlockEntity(socket)).setCell(cell);
    }

    /** Whether any field gives something at that very place. */
    private static boolean drawnAt(MinecraftServer minecraft, BlockPos pos)
    {
        return VoidGrid.get(minecraft.overworld()).flow().pylons().stream().anyMatch(pylon -> pylon.fed().getOrDefault(pos, 0L) > 0);
    }

    private static void rootCarriesVoid(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, PYLON.getX() + 0.5, CELL + 10, 30.5);
        context.waitTicks(20);
        server.runCommand("fill 194 " + GROUND + " 32 250 " + GROUND + " 48 oak_planks");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(PYLON, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
            level.setBlockAndUpdate(PYLON.above(), VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        });
        waitFor(context, server, 200, "the pylon's field never rose",
                minecraft -> !VoidGrid.pylonsCovering(minecraft.overworld(), PYLON.offset(4, -1, 0)).isEmpty());
        int edge = server.computeOnServer(minecraft ->
        {
            int x = PYLON.getX() + 4;
            while (!VoidGrid.pylonsCovering(minecraft.overworld(), new BlockPos(x + 1, GROUND, PYLON.getZ())).isEmpty())
                x++;
            return x;
        });
        expect(server.computeOnServer(minecraft -> VoidGrid.creativeWellsCovering(minecraft.overworld(), new BlockPos(edge, GROUND, PYLON.getZ())).isEmpty()),
                "the creative well covers the field's edge itself");
        int past = edge + 5;
        server.runCommand("fill " + (edge - 3) + " " + GROUND + " 40 " + (edge + 8) + " " + GROUND + " 40 grass_block");
        context.waitTicks(5);
        plant(server, strain(Allele.ROOT, Allele.RUNNER, Allele.VOID, Allele.NOTHING), new BlockPos(edge - 2, GROUND, 40));
        grow(server, 2100);
        var carpet = new BlockPos(past, CELL, 40);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(carpet.below()).is(GlebeContent.GLEBE_ROOT)),
                "the root never grew " + (past - edge) + " blocks out of the field");

        // On the real clock, so what the carpet takes is drawn
        plant(server, strain(Allele.CARPET, Allele.SESSILE, Allele.VOID, Allele.NOTHING), carpet);
        waitFor(context, server, 40 * GlebeBalance.STEP_TICKS, () -> "the carpet past the field never grew on what the root carries, age " + age(server, carpet),
                minecraft -> age(minecraft, carpet) >= GlebeBalance.GROWN_STEPS);
        expect(lender(server, carpet) == GlebeStoreys.Lender.ROOT, "the carpet past the field is fed by " + lender(server, carpet) + ", not the root");

        // Another in the field of a pylon nothing supplies, too far from the first to be linked to it
        server.runCommand("setblock " + past + " " + CELL + " 40 air");
        var idle = new BlockPos(past + edge - PYLON.getX(), CELL, 40);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(idle, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
            level.setBlockAndUpdate(idle.above(), VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        });
        waitFor(context, server, 200, "the idle pylon's field never rose over the carpet", minecraft -> !VoidGrid.pylonsCovering(minecraft.overworld(), carpet).isEmpty());
        expect(server.computeOnServer(minecraft -> java.util.Collections.disjoint(VoidEnergy.drawsFrom(minecraft.overworld(), carpet),
                VoidEnergy.drawsFrom(minecraft.overworld(), new BlockPos(edge, GROUND, 40)))), "the idle pylon is linked to the supplied one");
        plant(server, strain(Allele.CARPET, Allele.SESSILE, Allele.VOID, Allele.NOTHING), carpet);
        waitFor(context, server, 40 * GlebeBalance.STEP_TICKS, () -> "the carpet in an idle field never grew on what the root carries, age " + age(server, carpet),
                minecraft -> age(minecraft, carpet) >= GlebeBalance.GROWN_STEPS);
        expect(server.computeOnServer(minecraft -> VoidGrid.get(minecraft.overworld()).flow().pylons().stream().anyMatch(pylon ->
                pylon.fed().entrySet().stream().anyMatch(fed -> fed.getKey().getY() == GROUND && fed.getValue() > 0))),
                "nothing is drawn where the root meets the supplied field for the carpet in the idle one");

        // Cut off just after a step, it isn't fed the next one by the little its own field comes to hold, which nothing was drawn from
        var socket = idle.offset(2, 0, 2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(socket, RubrumContent.CELL_SOCKET.defaultBlockState());
            charge(minecraft, socket, 0);
        });
        context.waitTicks(20);
        int carried = age(server, carpet);
        waitFor(context, server, 3 * GlebeBalance.STEP_TICKS, () -> "the carpet stopped at age " + carried, minecraft -> age(minecraft, carpet) > carried);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, Blocks.AIR.defaultBlockState()));
        int before = age(server, carpet);
        // As late as this, or the root's sprouts there drink it first
        context.waitTicks(GlebeBalance.STEP_TICKS - 15);
        server.runOnServer(minecraft -> charge(minecraft, socket, GlebeBalance.VOID_DRAW_PER_CELL * GlebeBalance.STEP_TICKS / 2));
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> VoidEnergy.availableStanding(minecraft.overworld(), carpet)) > 0, "the idle field holds nothing of its cell's");
        context.waitTicks(4 * GlebeBalance.STEP_TICKS);
        expect(age(server, carpet) == before, "the carpet kept growing with the field its root meets unsupplied, from age " + before + " to " + age(server, carpet));

        ownFieldTakesBack(context, server, edge, carpet, List.of(idle, idle.above(), socket));
        System.out.println("[Glebe storeys] field ends at x " + edge + ", carried carpet stopped at age " + before);
    }

    /** Looks down at a cell until Jade is told what lends its feed, and captures the tooltip. */
    private static void jade(ClientGameTestContext context, TestServerContext server, BlockPos cell, String lent, String name)
    {
        hideGui(context, false);
        JadeSeen.cellData = null;
        aimFrom(context, server, cell.getX() + 0.5, CELL + 0.2, cell.getZ() - 1.4, cell.getX() + 0.5, CELL + 0.05, cell.getZ() + 0.5);
        context.waitFor(minecraft -> cell.equals(JadeSeen.shown) && JadeSeen.cellData != null && lent.equals(JadeSeen.cellData.getStringOr("lent", "")), 400);
        context.waitTicks(10);
        context.takeScreenshot(name);
    }

    private static void plant(TestServerContext server, Genome genome, BlockPos pos)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(GlebeState.get(level).holds(level, pos, genome.expressed(Locus.HABIT), player(minecraft).getUUID()),
                    "nothing holds a " + genome.expressed(Locus.HABIT) + " at " + pos);
            GlebeState.get(level).plant(level, genome, pos, player(minecraft).getUUID());
        });
    }

    private static void grow(TestServerContext server, int steps)
    {
        server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).grow(minecraft.overworld(), steps));
    }

    private static GlebeStoreys.Lender lender(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).lenderAt(minecraft.overworld(), pos));
    }

    private static boolean fed(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> Boolean.TRUE.equals(GlebeState.get(minecraft.overworld()).fedAt(minecraft.overworld(), pos)));
    }

    private static int age(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> age(minecraft, pos));
    }

    private static int age(MinecraftServer minecraft, BlockPos pos)
    {
        var cell = GlebeState.get(minecraft.overworld()).glebe().cell(pos.asLong());
        return cell == null ? -1 : cell.age();
    }

    private static int cells(TestServerContext server, Allele habit)
    {
        return server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().stream()
                .filter(planting -> planting.genome().expressed(Locus.HABIT) == habit).mapToInt(planting -> planting.size()).sum());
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
}
