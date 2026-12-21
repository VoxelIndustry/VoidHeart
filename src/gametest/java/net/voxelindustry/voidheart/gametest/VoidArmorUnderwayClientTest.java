package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.underway.UnderwayDoorBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayHatch;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.HatchOpening;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayMaterial;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.BATTERY_CELL;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.EXOSKELETON_POWER;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Void Armor's frame walks the Underway's way in by its own keys, crouched and a little off the middle as a player would: through every double
 * door of the entry level, a hand on one leaf swinging both, and up the opened hatch's last flight, two lanes wide past the coaming.
 */
public class VoidArmorUnderwayClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final double OFF_MIDDLE = 0.25;
    private static final int WALK_TICKS = 200;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty peaceful");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("execute as @a run voidheart underway hatch station");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            var fort = server.computeOnServer(minecraft ->
            {
                var player = player(minecraft);
                return UnderwayPlans.fort(VoidDaedalus.level(minecraft).getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ()));
            });
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                var hatch = new UnderwayHatch(fort);
                for (int stage = 0; stage < HatchOpening.STAGES; stage++)
                    hatch.retreat(level, stage);
                hatch.layStairs(level);
            });
            stepIn(context, server);
            climbOutOfTheHatch(context, server, fort);
            for (var doorway : doorways(fort))
                walkThrough(context, server, world, doorway);
            server.runCommand("effect clear @a");
            server.runOnServer(minecraft -> ArmorWear.stepOut(player(minecraft)));
            context.waitTicks(ArmorBalance.STEP_OUT_TICKS + ArmorBalance.STEP_OUT_HOLD_TICKS + 5);
        }
    }

    private static void stepIn(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var grids = ArmorGrids.EMPTY.with(LIMBS, new Placement(EXOSKELETON_POWER, 0, 0, 0)).with(CORE, new Placement(BATTERY_CELL, 0, 3, 0));
            var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
            frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
            frame.set(RubrumContent.VOID_CHARGE, grids.stats().capacity());
            var player = player(minecraft);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 10, 4));
            ArmorWear.stepIn(player, frame, player.position());
        });
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        var phase = server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)) == null ? null : ArmorWear.worn(player(minecraft)).phase());
        expect(phase == WornArmor.Phase.WORN, "Expected the frame worn, got " + phase);
        double width = server.computeOnServer(minecraft -> (double) player(minecraft).getBbWidth());
        expect(width > 0.85, "Expected the frame's width on the wearer, got " + width);
    }

    /** From the landing under the coaming, up the last flight between its two lanes, out onto the district's floor. */
    private static void climbOutOfTheHatch(ClientGameTestContext context, TestServerContext server, UnderwayFort fort)
    {
        var steps = HatchOpening.stairs(fort).stream().filter(change -> change.part() == HatchOpening.Part.STEP).toList();
        var first = steps.stream().min(java.util.Comparator.comparingInt(HatchOpening.Change::y)).orElseThrow();
        int climb = first.climb();
        var direction = Direction.fromYRot(Compass.yaw(climb));
        expect(direction.getStepX() == Compass.dx(climb) && direction.getStepZ() == Compass.dz(climb), "Compass " + climb + " read as " + direction);
        // The outer lane's step beside the first inward one, in the shaft as it was written
        var outer = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var side : new Direction[] { direction.getClockWise(), direction.getCounterClockWise() })
            {
                var beside = new BlockPos(first.x(), first.y(), first.z()).relative(side);
                if (level.getBlockState(beside).getBlock() == level.getBlockState(new BlockPos(first.x(), first.y(), first.z())).getBlock())
                    return beside;
            }
            return null;
        });
        expect(outer != null, "No outer lane beside the inward step at " + first);
        double middleX = (first.x() + outer.getX()) / 2.0 + 0.5;
        double middleZ = (first.z() + outer.getZ()) / 2.0 + 0.5;
        var side = new Vec3(outer.getX() - first.x(), 0, outer.getZ() - first.z());
        var start = new Vec3(middleX - direction.getStepX() * 1.5, first.y(), middleZ - direction.getStepZ() * 1.5).add(side.scale(OFF_MIDDLE));
        var goal = new Vec3(middleX + direction.getStepX() * 6.5, UnderwayLevels.HATCH_FLOOR + 1, middleZ + direction.getStepZ() * 6.5);
        walk(context, server, start, direction, goal, "up the hatch's last flight");
        server.runOnServer(minecraft -> expect(player(minecraft).getY() >= UnderwayLevels.HATCH_FLOOR + 1 - 0.01,
                "The frame did not come out onto the district's floor, stopped at " + player(minecraft).position()));

        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(start.x, start.y, start.z, goal.x, start.y + 1, goal.z));
        context.waitTicks(10);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.getInput().holdKey(options -> options.keyShift);
        hideGui(context, true);
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("void-armor-hatch-flight").withSize(1280, 720));
        hideGui(context, false);
        context.getInput().releaseKey(options -> options.keyShift);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private record Doorway(BlockPos clicked, BlockPos other, Direction through)
    {
    }

    /** Every double door the fort writes on its entry level, as its two lower leaves. */
    private static List<Doorway> doorways(UnderwayFort fort)
    {
        var frame = fort.frame();
        var doorways = new ArrayList<Doorway>();
        for (var stroke : fort.strokes())
        {
            if (stroke.material() != UnderwayMaterial.DOOR || stroke.y0() != UnderwayLevels.ENTRY_FLOOR + 1)
                continue;
            var leaves = new ArrayList<BlockPos>();
            for (int along = stroke.a0(); along <= stroke.a1(); along++)
                for (int across = stroke.c0(); across <= stroke.c1(); across++)
                    leaves.add(new BlockPos(frame.x(along, across), stroke.y0(), frame.z(along, across)));
            expect(leaves.size() == 2, "A door on the entry level is " + leaves.size() + " leaves wide at " + leaves.getFirst());
            var a = leaves.get(0);
            var b = leaves.get(1);
            var through = a.getX() == b.getX() ? Direction.EAST : Direction.SOUTH;
            doorways.add(new Doorway(a, b, through));
        }
        expect(doorways.size() >= 3, "Expected the hatch lobby's, the vestibule's and a bulkhead's door, found " + doorways.size());
        return doorways;
    }

    private static void walkThrough(ClientGameTestContext context, TestServerContext server, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world, Doorway doorway)
    {
        double middleX = (doorway.clicked().getX() + doorway.other().getX()) / 2.0 + 0.5;
        double middleZ = (doorway.clicked().getZ() + doorway.other().getZ()) / 2.0 + 0.5;
        int y = doorway.clicked().getY();
        var through = server.computeOnServer(minecraft ->
        {
            // Walk in from whichever side has floor to stand on
            var level = VoidDaedalus.level(minecraft);
            for (var way : new Direction[] { doorway.through(), doorway.through().getOpposite() })
            {
                var before = BlockPos.containing(middleX - way.getStepX() * 2.5, y, middleZ - way.getStepZ() * 2.5);
                if (level.getBlockState(before).isAir() && level.getBlockState(before.above()).isAir() && !level.getBlockState(before.below()).isAir())
                    return way;
            }
            return doorway.through();
        });
        var start = new Vec3(middleX - through.getStepX() * 2.5, y, middleZ - through.getStepZ() * 2.5);
        var toClicked = new Vec3(doorway.clicked().getX() + 0.5 - middleX, 0, doorway.clicked().getZ() + 0.5 - middleZ).normalize();
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(start.x, start.y, start.z, doorway.clicked().getX() + 0.5, y + 0.8, doorway.clicked().getZ() + 0.5));
        context.waitTicks(5);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var leaf : new BlockPos[] { doorway.clicked(), doorway.other() })
            {
                var state = level.getBlockState(leaf);
                expect(state.getBlock() instanceof UnderwayDoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && !state.getValue(DoorBlock.OPEN),
                        "Expected a shut Underway door leaf at " + leaf + ", found " + state);
            }
        });
        rightClick(context);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var leaf : new BlockPos[] { doorway.clicked(), doorway.other(), doorway.clicked().above(), doorway.other().above() })
                expect(level.getBlockState(leaf).getValue(DoorBlock.OPEN), "A hand on one leaf left " + leaf + " shut");
        });
        var goal = new Vec3(middleX + through.getStepX() * 2.5, y, middleZ + through.getStepZ() * 2.5);
        walk(context, server, start.add(toClicked.scale(OFF_MIDDLE)), through, goal.add(toClicked.scale(OFF_MIDDLE)), "through the door at " + doorway.clicked());
        // Shut again, so the next walk finds every door as the fort wrote it
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var state = level.getBlockState(doorway.clicked());
            ((DoorBlock) state.getBlock()).setOpen(null, level, state, doorway.clicked(), false);
            var other = level.getBlockState(doorway.other());
            ((DoorBlock) other.getBlock()).setOpen(null, level, other, doorway.other(), false);
        });
    }

    /** Crouches and holds forward from the start, facing one way, until the frame passes the goal along that way or stalls. */
    private static void walk(ClientGameTestContext context, TestServerContext server, Vec3 start, Direction facing, Vec3 goal, String what)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + start.x + " " + start.y + " " + start.z + " " + facing.toYRot() + " 10");
        context.waitTicks(10);
        double target = goal.x * facing.getStepX() + goal.z * facing.getStepZ();
        context.getInput().holdKey(options -> options.keyShift);
        context.getInput().holdKey(options -> options.keyUp);
        try
        {
            waitForClient(context, WALK_TICKS, what + ": the frame stalled short of " + goal, minecraft ->
            {
                var at = minecraft.player.position();
                return at.x * facing.getStepX() + at.z * facing.getStepZ() >= target;
            });
        }
        catch (AssertionError stalled)
        {
            var report = server.computeOnServer(minecraft ->
            {
                var player = player(minecraft);
                var level = VoidDaedalus.level(minecraft);
                var around = new StringBuilder(", stopped at " + player.position() + " box " + player.getBoundingBox() + ", around:");
                var feet = player.blockPosition();
                for (int dy = 0; dy <= 2; dy++)
                    for (int dx = -2; dx <= 2; dx++)
                        for (int dz = -2; dz <= 2; dz++)
                        {
                            var pos = feet.offset(dx, dy, dz);
                            var state = level.getBlockState(pos);
                            if (!state.getCollisionShape(level, pos).isEmpty())
                                around.append("\n  ").append(pos.toShortString()).append(' ').append(state);
                        }
                return around.toString();
            });
            throw new AssertionError(stalled.getMessage() + report, stalled);
        }
        finally
        {
            context.getInput().releaseKey(options -> options.keyUp);
            context.getInput().releaseKey(options -> options.keyShift);
            context.waitTicks(5);
        }
    }
}
