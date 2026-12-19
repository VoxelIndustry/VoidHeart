package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.client.screen.LineMapScreen;
import net.voxelindustry.voidheart.common.content.underway.UnderwayGateOpening;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayGates;
import net.voxelindustry.voidheart.common.world.underway.UnderwayGates.Gate;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A station's signal cabin works the blast gates of its line: its levers jam while the rail level's security stands, and once it is secured a pull draws
 * the nearest gate each way up into its lintel a row at a time, for good, which the line map then shows open.
 */
public class UnderwayGateClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    /** How far a player's crosshair picks a block. */
    private static final double REACH = 4.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("execute as @a run voidheart underway enter station");
            context.waitTicks(20);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            server.runCommand("execute as @a run voidheart underway gate cabin");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.waitTicks(10);

            var cabin = server.computeOnServer(minecraft -> player(minecraft).position());
            var district = server.computeOnServer(minecraft -> DistrictPos.at(player(minecraft).getBlockX(), player(minecraft).getBlockZ()));
            var gates = server.computeOnServer(minecraft -> UnderwayGates.ofLevers(VoidDaedalus.level(minecraft).getSeed(), district));
            System.out.println("[UnderwayGate] district " + district + " gates " + gates);
            expect(gates.size() == 2, "A station's levers should reach a gate each way along its line, not " + gates);
            expectClient(context, "The cabin command did not leave the crosshair on a lever frame", minecraft -> minecraft.hitResult instanceof BlockHitResult hit
                    && minecraft.level.getBlockState(hit.getBlockPos()).is(VoidHeartBlocks.underwayProp(UnderwayProp.LEVER_FRAME)));
            context.takeScreenshot(TestScreenshotOptions.of("gate-cabin").withSize(1280, 720));

            pullUnsecured(context, world, district, gates);
            secure(world, district);
            // Time stands still from the pull until the gate is in sight, so it is seen from its first row
            server.runCommand("tick freeze");
            pull(context, "voidheart.underway.levers.thrown");
            expect(server.computeOnServer(minecraft -> gates.stream().allMatch(UnderwayGateOpening.of(VoidDaedalus.level(minecraft))::isOpen)),
                    "Pulling the secured levers did not open the line's gates");
            pull(context, "voidheart.underway.levers.open");

            watchItRise(context, world, gates);
            readLineMap(context, world, cabin, gates);
        } finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    /** With the rail level's security standing, the levers jam and nothing opens. */
    private static void pullUnsecured(ClientGameTestContext context, TestSingleplayerContext world, DistrictPos district, List<Gate> gates)
    {
        var server = world.getServer();
        boolean secured = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var key = UnderwaySecurity.Key.at(player(minecraft).blockPosition());
            expect(key != null && key.section() == UnderwaySection.RAIL, "The levers do not stand in the rail level: " + key);
            return UnderwaySecurity.of(level).isSecured(level, key);
        });
        if (secured)
        {
            System.out.println("[UnderwayGate] The station's rail level held no security, so its levers were never locked");
            return;
        }
        pull(context, "voidheart.underway.levers.locked");
        expect(server.computeOnServer(minecraft -> gates.stream().noneMatch(UnderwayGateOpening.of(VoidDaedalus.level(minecraft))::isOpen)),
                "The levers opened a gate while the rail level's security stood");
    }

    /**
     * The rail level as a fort written before some of today's units were planned leaves it once cleared: one unit was never posted, so its count of
     * wrecks falls short of the plan, and every unit standing in the world falls.
     */
    private static void secure(TestSingleplayerContext world, DistrictPos district)
    {
        world.getServer().runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var key = new UnderwaySecurity.Key(district.x(), district.z(), UnderwaySection.RAIL);
            var security = UnderwaySecurity.of(level);
            var units = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(player(minecraft).blockPosition()).inflate(160, 64, 160),
                    mob -> mob instanceof net.voxelindustry.voidheart.common.content.underway.security.SecurityMob unit && key.equals(unit.link().key())
                           || mob instanceof net.voxelindustry.voidheart.common.content.underway.security.MountedUnit mounted && key.equals(mounted.link().key()));
            expect(units.size() >= 2, "Too few units stand in the rail level to stage an old fort: " + units.size());
            units.getFirst().discard();
            units.stream().skip(1).forEach(unit -> unit.kill(level));
            expect(!security.isSecured(level, key), "The rail level counts as secured though a unit of the plan never fell");
        });
    }

    static void pull(ClientGameTestContext context, String key)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        var line = Component.translatable(key).getString();
        waitForClient(context, 40, "Pulling the levers did not answer \"" + line + "\", the overlay reads \"" + context.computeOnClient(GameTestKit::overlay) + "\"",
                minecraft -> line.equals(overlay(minecraft)));
    }

    /**
     * Goes to the nearer gate and watches it draw up into its lintel, until the tunnel is clear from the ballast to the crown. The caller freezes time
     * before pulling, so the gate is first seen with only its foot raised; this lets time run again.
     */
    static void watchItRise(ClientGameTestContext context, TestSingleplayerContext world, List<Gate> gates)
    {
        var server = world.getServer();
        server.runCommand("execute as @a run voidheart underway gate goto");
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var gate = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return gates.stream().min(java.util.Comparator.comparingDouble(each -> Math.hypot(each.centreX() - player.getX(), each.centreZ() - player.getZ()))).orElseThrow();
        });
        // The rows are counted from the foot up: the first is drawn as soon as the gate's chunks load
        var foot = new BlockPos(gate.minX(), Gate.minY(), gate.minZ());
        var middle = new BlockPos(gate.minX(), Gate.minY() + UnderwayGates.ROWS / 2, gate.minZ());
        var crown = new BlockPos(gate.minX(), Gate.maxY(), gate.minZ());
        waitForRows(context, world, gate, "its foot drawn up", foot, crown);
        context.takeScreenshot(TestScreenshotOptions.of("gate-rising-start").withSize(1280, 720));

        server.runCommand("tick unfreeze");
        waitForRows(context, world, gate, "half of it drawn up", middle, crown);
        context.takeScreenshot(TestScreenshotOptions.of("gate-rising-middle").withSize(1280, 720));

        waitForRows(context, world, gate, "all of it drawn up", crown, null);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var at : BlockPos.betweenClosed(new BlockPos(gate.minX(), Gate.minY(), gate.minZ()), new BlockPos(gate.maxX(), Gate.maxY(), gate.maxZ())))
                expect(!level.getBlockState(at).is(VoidHeartBlocks.UNDERWAY_BLAST_GATE), "The risen gate still holds a block at " + at);
        });
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("gate-rising-end").withSize(1280, 720));
    }

    /** Waits until a row of the gate is clear while, if given, a higher one still stands shut, and fails if the higher one rises first. */
    private static void waitForRows(ClientGameTestContext context, TestSingleplayerContext world, Gate gate, String what, BlockPos clear, BlockPos shut)
    {
        var server = world.getServer();
        int most = UnderwayGates.ROWS * UnderwayGates.TICKS_PER_ROW + CHUNK_TIMEOUT_TICKS;
        for (int waited = 0; waited < most; waited += 2)
        {
            var seen = server.computeOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                if (!level.hasChunksAt(gate.minX(), gate.minZ(), gate.maxX(), gate.maxZ()))
                    return 0;
                if (shut != null && !level.getBlockState(shut).is(VoidHeartBlocks.UNDERWAY_BLAST_GATE))
                    return -1;
                return level.getBlockState(clear).is(VoidHeartBlocks.UNDERWAY_BLAST_GATE) ? 0 : 1;
            });
            expect(seen >= 0, "The gate at " + gate + " rose to " + shut + " before " + what);
            if (seen > 0)
                return;
            context.waitTicks(2);
        }
        throw new AssertionError("The gate at " + gate + " never had " + what);
    }

    /** The station's line map shows each gate it opened, where that gate stands on it. */
    private static void readLineMap(ClientGameTestContext context, TestSingleplayerContext world, net.minecraft.world.phys.Vec3 cabin, List<Gate> gates)
    {
        var server = world.getServer();
        server.runCommand("execute in voidheart:daedalus run tp @a " + cabin.x + " " + cabin.y + " " + cabin.z);
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        openLineMap(context, world, 12);
        expectClient(context, "The line map does not show each opened gate where it stands, " + gates, minecraft ->
        {
            var chart = ((LineMapScreen) minecraft.gui.screen()).chart();
            int shown = 0;
            for (var gate : gates)
            {
                int x = gate.x() - chart.minX(), z = gate.z() - chart.minZ();
                if (x < 0 || z < 0 || x >= chart.size() || z >= chart.size())
                    continue;
                if (!chart.isOpened(x, z, gate.alongX()))
                    return false;
                shown++;
            }
            return shown > 0;
        });
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("gate-line-map").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
    }

    /**
     * Stands before the nearest line map in reach, or one set on the wall ahead when none hangs there, and opens it with a right click as a player would.
     */
    static void openLineMap(ClientGameTestContext context, TestSingleplayerContext world, int search)
    {
        var server = world.getServer();
        var aim = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var origin = player.blockPosition();
            var mapBlock = VoidHeartBlocks.underwayProp(UnderwayProp.LINE_MAP);
            BlockPos map = null;
            net.minecraft.world.phys.Vec3 stand = null;
            double nearest = Double.MAX_VALUE;
            for (var at : BlockPos.betweenClosed(origin.offset(-search, -12, -search), origin.offset(search, 12, search)))
            {
                if (!level.getBlockState(at).is(mapBlock) || at.distSqr(origin) >= nearest)
                    continue;
                var before = standBefore(level, at);
                if (before != null)
                {
                    map = at.immutable();
                    stand = before;
                    nearest = at.distSqr(origin);
                }
            }
            if (map == null && player.pick(6, 0, false) instanceof BlockHitResult hit && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK)
            {
                map = hit.getBlockPos().relative(hit.getDirection());
                level.setBlockAndUpdate(map, mapBlock.defaultBlockState());
                stand = standBefore(level, map);
            }
            expect(map != null && stand != null, "No line map to stand before near " + origin);
            var centre = centreOf(level, map);
            return "execute in voidheart:daedalus run tp @a " + aimedPose(stand.x, stand.y, stand.z, centre.x, centre.y, centre.z);
        });
        server.runCommand(aim);
        waitForClient(context, 40, "Could not aim at a line map", minecraft -> minecraft.hitResult instanceof BlockHitResult hit
                && minecraft.level.getBlockState(hit.getBlockPos()).is(VoidHeartBlocks.underwayProp(UnderwayProp.LINE_MAP)));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForClient(context, 40, "Using the line map did not open its screen", minecraft -> minecraft.gui.screen() instanceof LineMapScreen);
    }

    private static net.minecraft.world.phys.Vec3 centreOf(net.minecraft.server.level.ServerLevel level, BlockPos at)
    {
        var shape = level.getBlockState(at).getShape(level, at);
        return shape.isEmpty() ? net.minecraft.world.phys.Vec3.atCenterOf(at) : shape.bounds().getCenter().add(at.getX(), at.getY(), at.getZ());
    }

    /** @return a free place on the floor two to four blocks from a block, as high as it or below, that sees it, or null */
    private static net.minecraft.world.phys.Vec3 standBefore(net.minecraft.server.level.ServerLevel level, BlockPos target)
    {
        for (int away = 2; away <= 4; away++)
        {
            for (int below = 0; below <= 4; below++)
            {
                for (int dz = -away; dz <= away; dz++)
                {
                    for (int dx = -away; dx <= away; dx++)
                    {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != away)
                            continue;
                        var feet = target.offset(dx, -below, dz);
                        if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                            || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP))
                            continue;
                        var eye = net.minecraft.world.phys.Vec3.atBottomCenterOf(feet).add(0, 1.62, 0);
                        // Past the middle of what is drawn there, which may hang against the back of its block
                        var aim = centreOf(level, target);
                        if (eye.distanceTo(aim) > REACH)
                            continue;
                        var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, aim.add(aim.subtract(eye).normalize()), net.minecraft.world.level.ClipContext.Block.OUTLINE,
                                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                        if (hit.getBlockPos().equals(target))
                            return net.minecraft.world.phys.Vec3.atBottomCenterOf(feet);
                    }
                }
            }
        }
        return null;
    }
}
