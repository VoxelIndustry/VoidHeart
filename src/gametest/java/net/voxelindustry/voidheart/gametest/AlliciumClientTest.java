package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.screen.ReactorIntakeScreen;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumShade;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorTile;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorBalance;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorCycle.Phase;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorEssence;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorIntakeTile;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorLayout;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expectClient;
import static net.voxelindustry.voidheart.gametest.GameTestKit.id;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.rightClick;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * Allicium: a bundle draws the dark around it on the server and the client alike and gives the light back when broken, breaks only into shards, is
 * grown in the Daedalus, and fuses in a reactor that burns Contravoid only to light. Its research waits for a shard to be held.
 */
public class AlliciumClientTest implements FabricClientGameTest
{
    // A closed stone room lit from its ceiling, far from the reactor
    private static final int     ROOM_Y = -50;
    private static final BlockPos BUNDLE = new BlockPos(8, ROOM_Y + 1, 8);

    private static final BlockPos CORE = new BlockPos(60, -58, 0);
    private static final BlockPos WELL = CORE.offset(0, 0, 8);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set midnight");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            checkTheDark(context, server);
            checkBreaking(context, server);
            checkResearchClue(context, server);
            checkFusion(context, server);
            checkDaedalus(context, server);
        }
    }

    //
    // The dark
    //

    private static void checkTheDark(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            fill(level, 0, ROOM_Y, 0, 16, ROOM_Y + 6, 16, Blocks.STONE);
            fill(level, 1, ROOM_Y + 1, 1, 15, ROOM_Y + 5, 15, Blocks.AIR);
            for (int x = 3; x <= 13; x += 5)
                for (int z = 3; z <= 13; z += 5)
                    level.setBlockAndUpdate(new BlockPos(x, ROOM_Y + 6, z), Blocks.GLOWSTONE.defaultBlockState());
        });
        server.runCommand("gamemode spectator @a");
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 2.5, ROOM_Y + 1, 2.5, BUNDLE.getX() + 0.5, BUNDLE.getY() + 0.4, BUNDLE.getZ() + 0.5, 20);
        context.takeScreenshot("allicium-room-unshaded");

        int[] before = server.computeOnServer(minecraft -> lightsAround(minecraft.overworld()));
        expect(before[0] > 8 && before[3] > 4, "The room should be lit before the bundle grows, it reads " + java.util.Arrays.toString(before));

        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(BUNDLE,
                AlliciumContent.LARGE_ALLICIUM_BUNDLE.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP)));
        context.waitTicks(10);
        int[] after = server.computeOnServer(minecraft -> lightsAround(minecraft.overworld()));
        expect(after[0] == 0, "Right over the bundle should be wholly dark, it reads " + after[0]);
        expect(after[1] < before[1] && after[1] < before[1] - 4, "Two blocks out should be much darker, " + before[1] + " became " + after[1]);
        expect(after[2] < before[2], "Five blocks out should be a little darker, " + before[2] + " became " + after[2]);
        expect(after[3] == before[3], "Past its reach the light should be untouched, " + before[3] + " became " + after[3]);
        expect(after[1] <= after[2], "The dark should fade going out from it");

        waitForClient(context, 40, "The client should read the same dark as the server", minecraft ->
                java.util.Arrays.equals(lightsAround(minecraft.level), after));
        context.waitTicks(10);
        context.takeScreenshot("allicium-room-shaded");
        aimFrom(context, server, BUNDLE.getX() + 0.5, ROOM_Y + 1, BUNDLE.getZ() + 2.2, BUNDLE.getX() + 0.5, BUNDLE.getY() + 0.5, BUNDLE.getZ() + 0.5, 10);
        context.takeScreenshot("allicium-bundle-close");
        aimFrom(context, server, BUNDLE.getX() - 1.4, ROOM_Y + 0.6, BUNDLE.getZ() + 1.6, BUNDLE.getX() + 0.5, BUNDLE.getY() + 0.5, BUNDLE.getZ() + 0.5, 10);
        context.takeScreenshot("allicium-bundle-low");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    /** Block light right over the bundle, 2 and 5 blocks east of it, and about 10 blocks off in the room's corner, at the same height. */
    private static int[] lightsAround(net.minecraft.world.level.Level level)
    {
        var over = BUNDLE.above();
        return new int[] { level.getBrightness(LightLayer.BLOCK, over), level.getBrightness(LightLayer.BLOCK, over.east(2)),
                level.getBrightness(LightLayer.BLOCK, over.east(5)), level.getBrightness(LightLayer.BLOCK, over.offset(-7, 0, -7)) };
    }

    private static void checkBreaking(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.destroyBlock(BUNDLE, true);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(BUNDLE).inflate(2));
            var shards = drops.stream().filter(drop -> drop.getItem().is(AlliciumContent.ALLICIUM_SHARD)).mapToInt(drop -> drop.getItem().getCount()).sum();
            expect(shards == 4, "A large bundle should break into 4 shards, it gave " + shards);
            expect(drops.stream().noneMatch(drop -> drop.getItem().is(AlliciumContent.LARGE_ALLICIUM_BUNDLE.asItem())), "A bundle should never come away whole");
            drops.forEach(ItemEntity::discard);
            expect(((AlliciumShade.Holder) level).voidheart$alliciumSources().isEmpty(), "The broken bundle should no longer draw the dark on the server");
            expect(level.getBrightness(LightLayer.BLOCK, BUNDLE.above()) > 8, "The light should come back once it is broken");
        });
        waitForClient(context, 40, "The client should give the light back too", minecraft ->
                ((AlliciumShade.Holder) minecraft.level).voidheart$alliciumSources().isEmpty() && minecraft.level.getBrightness(LightLayer.BLOCK, BUNDLE.above()) > 8);
    }

    //
    // Research
    //

    private static void checkResearchClue(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart research grant voidheart:contravoid_reactor");
        server.runCommand("execute as @a run voidheart research grant voidheart:daedalus");
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(!discoverable(minecraft), "The fusion should stay out of reach before a shard was ever held"));

        server.runOnServer(minecraft -> player(minecraft).getInventory().add(new ItemStack(AlliciumContent.ALLICIUM_SHARD)));
        waitFor(context, server, 100, "Holding a shard should bring the fusion's research into reach", AlliciumClientTest::discoverable);
        server.runCommand("execute as @a run voidheart research grant voidheart:allicium_fusion");
        server.runOnServer(minecraft -> expect(Knowledge.hasCompleted(minecraft, player(minecraft).getUUID(), AlliciumContent.RESEARCH),
                "The fusion should be granted"));
    }

    private static boolean discoverable(MinecraftServer minecraft)
    {
        var research = Knowledge.tree(minecraft.registryAccess()).get(AlliciumContent.RESEARCH);
        expect(research != null, "The fusion's research should be loaded");
        return Knowledge.of(minecraft, player(minecraft).getUUID()).isDiscoverable(research);
    }

    //
    // Fusion
    //

    private static void checkFusion(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(CORE, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState());
            for (var expected : ReactorLayout.shell(Direction.Axis.X))
                level.setBlockAndUpdate(CORE.offset(expected.offset()), (expected.part() == ReactorLayout.Part.INTAKE ? ContravoidReactorContent.REACTOR_INTAKE
                        : ContravoidReactorContent.REACTOR_CONTAINMENT).defaultBlockState());
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        });
        waitFor(context, server, 60, "The reactor should stand whole", minecraft -> core(minecraft).missing(minecraft.overworld()).isEmpty());

        // Contravoid into one intake, under its kindling, and shards through a hopper onto the other
        server.runOnServer(minecraft ->
        {
            expect(core(minecraft).fill(EssenceRegistry.CONTRAVOID, ReactorBalance.FUSION_KINDLING - 200) > 0, "The Contravoid should go in");
            var level = minecraft.overworld();
            var hopperAt = outside(shardIntake(minecraft).getBlockPos());
            level.setBlockAndUpdate(hopperAt, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, inward(hopperAt)));
            if (level.getBlockEntity(hopperAt) instanceof HopperBlockEntity hopper)
                hopper.setItem(0, new ItemStack(AlliciumContent.ALLICIUM_SHARD, 4));
        });
        waitFor(context, server, 200, "The hopper should feed its 4 shards into the intake", minecraft -> shardIntake(minecraft).shardCount() == 4);
        server.runOnServer(minecraft ->
        {
            var intake = shardIntake(minecraft);
            expect(intake.holdsAllicium() && intake.burnable() == ReactorEssence.ALLICIUM, "The intake should hold allicium");
            expect(intake.spaceFor(EssenceRegistry.FIERY) == 0, "An intake holding allicium should take no essence");
            minecraft.overworld().removeBlock(outside(intake.getBlockPos()), false);
        });

        // Short of its kindling, it won't light
        server.runOnServer(minecraft ->
        {
            core(minecraft).use(player(minecraft));
            expect(core(minecraft).phase() == Phase.COLD, "A fusion short of its kindling should not light, it is " + core(minecraft).phase());
            expect(core(minecraft).fill(EssenceRegistry.CONTRAVOID, 1_200) > 0, "More Contravoid should go in");
            core(minecraft).use(player(minecraft));
            expect(core(minecraft).phase() == Phase.IGNITING, "With its kindling it should start to light, it is " + core(minecraft).phase() + ", missing "
                    + core(minecraft).missing(minecraft.overworld()) + ", powered " + core(minecraft).isPowered() + ", Contravoid " + contravoidIntake(minecraft).amount()
                    + ", shards " + shardIntake(minecraft).shardCount());
        });
        int held = ReactorBalance.FUSION_KINDLING - 200 + 1_200;
        waitFor(context, server, 600, "The fusion should light from the creative well", minecraft -> core(minecraft).phase() == Phase.LIT);
        server.runOnServer(minecraft -> expect(contravoidIntake(minecraft).amount() == held - ReactorBalance.FUSION_KINDLING,
                "Lighting should burn the kindling, " + held + " became " + contravoidIntake(minecraft).amount()));

        context.waitTicks(200);
        server.runOnServer(minecraft ->
        {
            var core = core(minecraft);
            expect(core.phase() == Phase.LIT, "The fusion should burn on, it is " + core.phase());
            expect(core.burning() == ReactorEssence.ALLICIUM, "It should burn allicium, it burns " + core.burning());
            expect(contravoidIntake(minecraft).amount() == held - ReactorBalance.FUSION_KINDLING, "A lit fusion should take no more Contravoid");
            expect(core.lastOutput() == ReactorEssence.ALLICIUM.fullOutput(), "The creative well takes all, so it should give " + ReactorEssence.ALLICIUM.fullOutput()
                    + " VE a tick, it gives " + core.lastOutput());
            expect(shardIntake(minecraft).shardCount() == 3, "One shard should be drawn into the burn, " + shardIntake(minecraft).shardCount() + " are left");
        });

        server.runCommand("gamemode spectator @a");
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, CORE.getX() + 4.5, CORE.getY() + 2, CORE.getZ() - 4.5, CORE.getX() + 0.5, CORE.getY() + 0.5, CORE.getZ() + 0.5, 20);
        context.takeScreenshot("allicium-fusion-burning");
        context.getInput().pressKey(InputConstants.KEY_F1);

        // Its screen, opened by sneaking with an empty hand
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        var intakePos = server.computeOnServer(minecraft -> shardIntake(minecraft).getBlockPos());
        var side = intakePos.getX() > CORE.getX() ? 1 : -1;
        // Standing on the ground, since shift held in flight sinks the player off their aim
        aimFrom(context, server, intakePos.getX() + 0.5 + side * 2.5, GameTestKit.FLAT_FEET, intakePos.getZ() + 0.5, intakePos.getX() + 0.5, intakePos.getY() + 0.6,
                intakePos.getZ() + 0.5, 2);
        server.runOnServer(minecraft ->
        {
            player(minecraft).getAbilities().flying = false;
            player(minecraft).onUpdateAbilities();
        });
        context.waitTicks(10);
        context.getInput().holdShift();
        context.waitTicks(3);
        rightClick(context);
        context.getInput().releaseShift();
        waitForClient(context, 40, "Sneaking and using the intake should open its screen", minecraft -> minecraft.gui.screen() instanceof ReactorIntakeScreen);
        context.waitTicks(10);
        context.takeScreenshot("allicium-intake-screen");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(5);

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(CORE.above(2), Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        waitFor(context, server, 40, "A redstone signal should shut the fusion down", minecraft -> core(minecraft).phase() == Phase.COLD);
    }

    /** The block just past an intake, away from the core. */
    private static BlockPos outside(BlockPos intake)
    {
        return intake.offset(Integer.signum(intake.getX() - CORE.getX()), 0, Integer.signum(intake.getZ() - CORE.getZ()));
    }

    private static Direction inward(BlockPos outside)
    {
        return Direction.getApproximateNearest(CORE.getX() - outside.getX(), 0, CORE.getZ() - outside.getZ());
    }

    private static ContravoidReactorTile core(MinecraftServer minecraft)
    {
        return (ContravoidReactorTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static ReactorIntakeTile contravoidIntake(MinecraftServer minecraft)
    {
        return core(minecraft).intakes().stream().filter(intake -> intake != null && intake.holdsContravoid()).findFirst()
                .orElseThrow(() -> new AssertionError("No intake holds Contravoid"));
    }

    private static ReactorIntakeTile shardIntake(MinecraftServer minecraft)
    {
        return core(minecraft).intakes().stream().filter(intake -> intake != null && !intake.holdsContravoid()).findFirst()
                .orElseThrow(() -> new AssertionError("No intake is free for allicium"));
    }

    //
    // The Daedalus
    //

    private static void checkDaedalus(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus enter");
        waitFor(context, server, 1_200, "The player should reach the Daedalus", minecraft -> player(minecraft).level().dimension() == VoidDaedalus.WORLD_KEY);
        world(context);
        server.runCommand("gamemode spectator @a");
        // The district beside the arrival bridge, and its allicium nearest the player
        double[] view = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = VoidDaedalus.level(minecraft);
            var district = nearestDistrict(player.getBlockX(), player.getBlockZ());
            var plan = DistrictPlans.get(level.getSeed(), district);
            expect(!plan.allicium().isEmpty(), "The district " + district + " should grow allicium");
            var bundle = plan.allicium().stream()
                    .min(java.util.Comparator.comparingDouble(b -> (double) (b.x() - player.getBlockX()) * (b.x() - player.getBlockX())
                                                                   + (double) (b.z() - player.getBlockZ()) * (b.z() - player.getBlockZ())))
                    .orElseThrow();
            var pos = new BlockPos(bundle.x(), bundle.y(), bundle.z());
            expect(level.getBlockState(pos).getBlock() == AlliciumContent.bundle(bundle.size()),
                    "The chunk should grow the planned bundle at " + pos + ", found " + level.getBlockState(pos));
            var facing = Direction.from3DDataValue(bundle.facing());
            var eye = facing.getAxis() == Direction.Axis.Y ? pos.relative(facing, facing == Direction.UP ? 2 : -1).relative(Direction.NORTH, 0) : pos.relative(facing, 2);
            return new double[] { eye.getX() + 0.5, eye.getY() - 1.2, eye.getZ() + 0.5, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5 };
        });
        // A plain tp from the server would take the player back to the overworld
        server.runCommand("execute in voidheart:daedalus run tp @a " + GameTestKit.aimedPose(view[0], view[1], view[2], view[3], view[4], view[5]));
        context.waitTicks(10);
        world(context);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("allicium-daedalus");
        context.getInput().pressKey(InputConstants.KEY_F1);
        var bundleAt = BlockPos.containing(view[3], view[4], view[5]);
        server.runOnServer(minecraft -> expect(((AlliciumShade.Holder) VoidDaedalus.level(minecraft)).voidheart$alliciumSources()
                        .darkAt(bundleAt.getX(), bundleAt.getY(), bundleAt.getZ()) == 15,
                "A bundle the Daedalus grew should draw its dark once its chunk is held: " + describe(VoidDaedalus.level(minecraft), bundleAt) + ", player at "
                        + player(minecraft).blockPosition() + " in " + player(minecraft).level().dimension()));
        waitForClient(context, 40, "The client should draw the grown bundle's dark too", minecraft -> ((AlliciumShade.Holder) minecraft.level).voidheart$alliciumSources()
                .darkAt(bundleAt.getX(), bundleAt.getY(), bundleAt.getZ()) == 15);
        server.runCommand("gamemode creative @a");
    }

    private static String describe(ServerLevel level, BlockPos pos)
    {
        var sources = ((AlliciumShade.Holder) level).voidheart$alliciumSources();
        var entity = level.getBlockEntity(pos);
        return "state " + level.getBlockState(pos) + ", entity " + entity + (entity != null ? " removed " + entity.isRemoved() : "") + ", dark "
                + sources.darkAt(pos.getX(), pos.getY(), pos.getZ()) + ", any filed " + !sources.isEmpty();
    }

    private static void world(ClientGameTestContext context)
    {
        context.waitFor(minecraft -> minecraft.levelRenderer.hasRenderedAllSections(), 400);
        context.waitTicks(10);
    }

    private static DistrictPos nearestDistrict(int x, int z)
    {
        DistrictPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                var district = DistrictPos.at(x + dx * DistrictPos.PITCH, z + dz * DistrictPos.PITCH);
                double cx = district.originX() + DistrictPos.SIZE / 2D - x;
                double cz = district.originZ() + DistrictPos.SIZE / 2D - z;
                if (cx * cx + cz * cz < bestDistance)
                {
                    bestDistance = cx * cx + cz * cz;
                    best = district;
                }
            }
        }
        return best;
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, net.minecraft.world.level.block.Block block)
    {
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                for (int z = z0; z <= z1; z++)
                    level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 2);
    }
}
