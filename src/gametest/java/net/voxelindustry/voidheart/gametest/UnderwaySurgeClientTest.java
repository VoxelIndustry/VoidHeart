package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.underway.SurgeRun;
import net.voxelindustry.voidheart.common.content.underway.SurgeWaves;
import net.voxelindustry.voidheart.common.content.underway.UnderwayBlasts;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySurgeDoorBlock;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.energy.storage.RubrumBalance;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySurge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The surge doors of a flooded fort: a held door, written facing its gallery with its bay full of water behind it, won't turn by hand in a dark section. On power, burst from a distance, it
 * shudders a second and bursts: its bay empties, the water crosses the gallery and runs along it the way it sweeps, carrying the zombies standing there and throwing them against what stops
 * it, the unarmoured one for 10 and the one in netherite for less. The gallery holds a film of water a while and dries without a block of water left. A blast bursts a held door in a dark
 * section, and a player who opens one by hand on power is swept along and hurt.
 */
public class UnderwaySurgeClientTest implements FabricClientGameTest
{
    private static final int SEARCH = 12;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final String TAG = "underway_surge_staged";
    private static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;
    private static final Direction[] COMPASS = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    /** Long enough for the front to cross the widest gallery and run its reach, and for what it carries to reach its end. */
    private static final int RUN_TICKS = (int) Math.ceil((UnderwayBalance.SURGE_REACH + 12) / UnderwayBalance.SURGE_SPEED) + 80;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule advance_time false");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);

            var fort = server.computeOnServer(minecraft -> findFort(VoidDaedalus.level(minecraft).getSeed()));
            var door = new Door(fort, fort.surges().getFirst());
            System.out.println("[UnderwaySurge] " + fort.node() + " under " + fort.pos() + " holds " + fort.surges().size() + " bays; the door of its " + door.surge.bay().kind()
                    + " at " + door.origin.toShortString() + " faces " + door.out + " and sweeps " + door.along);

            var over = Vec3.atBottomCenterOf(door.origin.relative(door.out, 3));
            aim(context, server, over.x, over.y, over.z, over.x + 1, over.y, over.z);
            int x0 = fort.pos().originX();
            int z0 = fort.pos().originZ();
            server.runCommand("execute in voidheart:daedalus run forceload add " + x0 + " " + z0 + " " + (x0 + DistrictPos.SIZE - 1) + " " + (z0 + DistrictPos.SIZE - 1));
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The surge door was not written", minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                return door.leaves.stream().allMatch(pos -> level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof UnderwaySurgeDoorBlock);
            });
            server.runOnServer(minecraft -> door.snapshot(VoidDaedalus.level(minecraft)));

            held(context, server, door);
            watch(context, server, fort, door);
            blast(context, server, door);
            swept(context, server, door);

            server.runCommand("tick unfreeze");
            server.runOnServer(minecraft -> SurgeWaves.clear(VoidDaedalus.level(minecraft)));
            server.runCommand("execute in voidheart:daedalus run forceload remove all");
            server.runCommand("effect clear @a");
            server.runCommand("gamemode creative @a");
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** Held: written whole and still, its bay full; in the dark, a hand on it does nothing. */
    private static void held(ClientGameTestContext context, TestServerContext server, Door door)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : door.leaves)
            {
                var state = level.getBlockState(pos);
                expect(state.getValue(UnderwaySurgeDoorBlock.FACING) == door.out, "The surge door at " + pos.toShortString() + " faces " + state.getValue(UnderwaySurgeDoorBlock.FACING)
                        + ", not its gallery " + door.out);
                expect(!state.getValue(UnderwaySurgeDoorBlock.BURSTING), "The surge door at " + pos.toShortString() + " was written bursting");
                expect(UnderwaySurgeDoorBlock.sweep(state) == door.along, "The surge door at " + pos.toShortString() + " sweeps " + UnderwaySurgeDoorBlock.sweep(state) + ", not " + door.along);
                expect(state.getDestroySpeed(level, pos) < 0, "The surge door at " + pos.toShortString() + " can be broken");
            }
            int water = door.water(level);
            expect(water >= door.bayCells() / 2, "The held bay holds only " + water + " blocks of water of " + door.bayCells());
            for (int leaf = 0; leaf < SurgeRun.LEAVES; leaf++)
                expect(level.getBlockState(door.at(leaf, 1, 0)).isAir(), "The gallery before the door at " + door.at(leaf, 1, 0).toShortString() + " is not air");
            expect(!door.isLive(level), "The living level of the flooded fort already had power");
            System.out.println("[UnderwaySurge] its bay holds " + water + " blocks of water");
        });

        server.runCommand("gamemode survival @a");
        var feet = door.point(0.5, 3, 0);
        var face = door.point(0.5, 0.4, 1);
        aim(context, server, feet.x, feet.y, feet.z, face.x, face.y, face.z);
        context.waitTicks(20);
        context.takeScreenshot(TestScreenshotOptions.of("underway-surge-held").withSize(1280, 720));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(UnderwayBalance.SURGE_TELL_TICKS + 10);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : door.leaves)
            {
                var state = level.getBlockState(pos);
                expect(state.getBlock() instanceof UnderwaySurgeDoorBlock && !state.getValue(UnderwaySurgeDoorBlock.BURSTING), "A hand on the surge door in a dark section left "
                        + pos.toShortString() + " " + state);
            }
            expect(SurgeWaves.count(level) == 0, "A held door surged in a dark section");
        });
        server.runCommand("gamemode creative @a");
    }

    /** On power, burst from afar: the bay empties, the water runs along the gallery carrying two zombies, throws them, lies a while and dries. */
    private static void watch(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, Door door)
    {
        var run = server.computeOnServer(minecraft -> door.plan(VoidDaedalus.level(minecraft)));
        int along = run.slices().size() - run.width() - 1;
        System.out.println("[UnderwaySurge] its run crosses " + run.width() + " and runs " + along + " along, " + (run.blocked() ? "stopped by a wall" : "out of reach"));
        expect(run.width() >= 2, "The gallery before the door is only " + run.width() + " wide");
        expect(along >= 6, "The surge only runs " + along + " along its gallery");
        int middle = Math.max(1, run.width() / 2);
        var box = door.around(door.places(run));
        var standing = server.computeOnServer(minecraft -> door.waterIn(VoidDaedalus.level(minecraft), box));
        var plainAt = door.point(SurgeRun.LEAVES + Math.min(4, along / 3), middle, 0);
        var armouredAt = door.point(SurgeRun.LEAVES + Math.min(8, 2 * along / 3), middle, 0);

        var staged = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            // The fort's own units would wake with the power
            var district = new AABB(fort.pos().originX(), UnderwayLevels.MIN_Y, fort.pos().originZ(), fort.pos().originX() + DistrictPos.SIZE, UnderwayLevels.TOP_Y,
                    fort.pos().originZ() + DistrictPos.SIZE);
            level.getEntitiesOfClass(Mob.class, district, mob -> mob instanceof SecurityMob || mob instanceof MountedUnit).forEach(Entity::discard);
            UnderwaySecurity.of(level).insertCell(level, door.key(), RubrumBalance.CELL_CAPACITY);
            expect(door.isLive(level), "The living level did not take the cell's power");
            var plain = stage(level, plainAt);
            var armoured = stage(level, armouredAt);
            armoured.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            armoured.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            armoured.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            armoured.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            return List.of(plain.getId(), armoured.getId());
        });

        server.runCommand("gamemode spectator @a");
        var camera = door.point(-3, Math.max(2, run.width() - 1), 0);
        var face = door.point(0.5, 0, 1);
        aim(context, server, camera.x, camera.y, camera.z, face.x, face.y, face.z);
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(UnderwaySurgeDoorBlock.burst(VoidDaedalus.level(minecraft), door.origin), "The held door did not start bursting"));
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : door.leaves)
                expect(level.getBlockState(pos).getValue(UnderwaySurgeDoorBlock.BURSTING), "The door's block at " + pos.toShortString() + " did not shudder with the rest");
            expect(SurgeWaves.count(level) == 0, "The door surged before its tell was over");
        });
        context.takeScreenshot(TestScreenshotOptions.of("underway-surge-tell").withSize(1280, 720));

        waitFor(context, server, UnderwayBalance.SURGE_TELL_TICKS, "The held door never burst", minecraft -> SurgeWaves.count(VoidDaedalus.level(minecraft)) == 1);
        var released = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : door.leaves)
                expect(!(level.getBlockState(pos).getBlock() instanceof UnderwaySurgeDoorBlock), "The burst door's block at " + pos.toShortString() + " stayed");
            return new ArrayList<>(SurgeWaves.slices(level).stream().flatMap(List::stream).toList());
        });
        var down = door.point(SurgeRun.LEAVES + 8, middle, 0);
        aim(context, server, camera.x, camera.y, camera.z, down.x, down.y, down.z);
        waitFor(context, server, RUN_TICKS, "The surge's front never got five slices along", minecraft -> SurgeWaves.front(VoidDaedalus.level(minecraft)) >= run.width() + 6);
        server.runCommand("tick freeze");
        context.waitTicks(4);
        context.takeScreenshot(TestScreenshotOptions.of("underway-surge-front").withSize(1280, 720));
        server.runCommand("tick unfreeze");
        waitFor(context, server, 30, "The held bay never emptied", minecraft -> door.water(VoidDaedalus.level(minecraft)) == 0);

        waitFor(context, server, RUN_TICKS, "The surge never dashed what it carried against what stops it", minecraft -> SurgeWaves.isSpent(VoidDaedalus.level(minecraft)));
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var plain = (LivingEntity) level.getEntity(staged.get(0));
            var armoured = (LivingEntity) level.getEntity(staged.get(1));
            double carriedPlain = door.alongOf(plain.position()) - door.alongOf(plainAt);
            double carriedArmoured = door.alongOf(armoured.position()) - door.alongOf(armouredAt);
            System.out.println("[UnderwaySurge] the plain zombie was carried " + carriedPlain + " and left on " + plain.getHealth() + ", the one in netherite carried " + carriedArmoured
                    + " and left on " + armoured.getHealth());
            expect(carriedPlain >= 3, "The surge carried the plain zombie only " + carriedPlain + " along the gallery");
            expect(carriedArmoured >= 2, "The surge carried the zombie in netherite only " + carriedArmoured + " along the gallery");
            expect(plain.getHealth() <= 20 - 9 && plain.getHealth() >= 20 - 10.5, "The surge left the plain zombie on " + plain.getHealth() + ", not about 10");
            expect(armoured.getHealth() < 20 - 0.5 && armoured.getHealth() > plain.getHealth(), "The zombie in netherite was left on " + armoured.getHealth()
                    + ", which armour should have softened against the plain one's " + plain.getHealth());
        });
        // Behind the front the water has thinned to a film over the floor, the rails dry again
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (int slice = 0; slice <= run.last() - 2 * 3; slice++)
            {
                for (var cell : run.slices().get(slice).cells())
                {
                    var pos = door.at(cell[0], cell[1], cell[2]);
                    var fluid = level.getFluidState(pos);
                    if (cell[2] > 0)
                        expect(fluid.isEmpty(), "The water stood " + (cell[2] + 1) + " deep at " + pos.toShortString() + " behind the surge's front");
                    else
                        expect(fluid.isEmpty() || fluid.getAmount() <= 2, "The water behind the surge's front at " + pos.toShortString() + " is " + fluid.getAmount() + " eighths deep, not a film");
                }
            }
        });
        context.takeScreenshot(TestScreenshotOptions.of("underway-surge-after").withSize(1280, 720));
        var bay = door.point(0.5, -6, 1);
        var doorway = door.point(0.5, 2, 0);
        aim(context, server, doorway.x, doorway.y, doorway.z, bay.x, bay.y, bay.z);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("underway-surge-bay").withSize(1280, 720));

        waitFor(context, server, UnderwayBalance.SURGE_AFTER_TICKS + 40, "The surge's water never drained", minecraft -> SurgeWaves.count(VoidDaedalus.level(minecraft)) == 0);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : released)
                expect(!level.getFluidState(pos).is(FluidTags.WATER), "Water was left at " + pos.toShortString() + " after the surge drained");
            var left = door.waterIn(level, box);
            left.removeAll(standing);
            expect(left.isEmpty(), left.size() + " blocks of water were left round the gallery after the surge drained, as at " + left.stream().limit(4).map(BlockPos::toShortString).toList());
            expect(door.water(level) == 0, "Water was left in the bay after the surge drained");
            for (int id : staged)
                level.getEntity(id).discard();
        });
    }

    /** A blast bursts a held door even in a dark section. */
    private static void blast(ClientGameTestContext context, TestServerContext server, Door door)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            door.restore(level);
            UnderwaySecurity.of(level).removeCell(level, door.key());
            expect(!door.isLive(level), "The living level kept its power without its cell");
            UnderwayBlasts.blast(level, door.point(0.5, 2, 1), 3);
            expect(level.getBlockState(door.origin).getValue(UnderwaySurgeDoorBlock.BURSTING), "A blast did not burst the held door in a dark section");
        });
        waitFor(context, server, UnderwayBalance.SURGE_TELL_TICKS + 10, "The blasted door never burst", minecraft -> SurgeWaves.count(VoidDaedalus.level(minecraft)) == 1);
        server.runOnServer(minecraft -> SurgeWaves.clear(VoidDaedalus.level(minecraft)));
    }

    /** A player who opens the door by hand on power is carried along with the water and thrown against what stops it. */
    private static void swept(ClientGameTestContext context, TestServerContext server, Door door)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            door.restore(level);
            UnderwaySecurity.of(level).insertCell(level, door.key(), RubrumBalance.CELL_CAPACITY);
        });
        server.runCommand("gamemode survival @a");
        var feet = door.point(0.5, 2, 0);
        var face = door.point(0.5, 0.4, 1);
        aim(context, server, feet.x, feet.y, feet.z, face.x, face.y, face.z);
        // Hungry enough not to heal back what the throw takes
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(16);
            player.getFoodData().setSaturation(0);
        });
        context.waitTicks(5);
        var start = server.computeOnServer(minecraft -> player(minecraft).position());
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitFor(context, server, 10, "A hand on the held door on power did not burst it",
                minecraft -> VoidDaedalus.level(minecraft).getBlockState(door.origin).getBlock() instanceof UnderwaySurgeDoorBlock
                        && VoidDaedalus.level(minecraft).getBlockState(door.origin).getValue(UnderwaySurgeDoorBlock.BURSTING));
        waitFor(context, server, UnderwayBalance.SURGE_TELL_TICKS + 10, "The opened door never burst", minecraft -> SurgeWaves.count(VoidDaedalus.level(minecraft)) == 1);
        waitFor(context, server, RUN_TICKS, "The surge never dashed the player against what stops it", minecraft -> SurgeWaves.isSpent(VoidDaedalus.level(minecraft)));
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            double carried = door.alongOf(player.position()) - door.alongOf(start);
            System.out.println("[UnderwaySurge] the player was carried " + carried + " and left on " + player.getHealth());
            expect(carried >= 3, "The surge carried the player who opened the door only " + carried + " along the gallery");
            expect(player.getHealth() <= 20 - 8 && player.getHealth() >= 20 - 10.5, "The surge left the player on " + player.getHealth() + ", not about 10");
            SurgeWaves.clear(VoidDaedalus.level(minecraft));
        });
        server.runCommand("gamemode creative @a");
    }

    /** A held door and its bay, in the world, and the frame its surge is worked out in. */
    private static final class Door
    {
        final UnderwaySurge surge;
        final UnderwayFort fort;
        final Direction out;
        final Direction along;
        /** The sill of the leaf its surge sweeps away from. */
        final BlockPos origin;
        final List<BlockPos> leaves = new ArrayList<>();
        final Map<BlockPos, BlockState> states = new HashMap<>();
        final List<BlockPos> water = new ArrayList<>();

        Door(UnderwayFort fort, UnderwaySurge surge)
        {
            this.fort = fort;
            this.surge = surge;
            var frame = fort.frame();
            out = COMPASS[frame.compass(surge.faceAlong(), surge.faceAcross())];
            along = COMPASS[frame.compass(surge.sweepAlong(), surge.sweepAcross())];
            var sills = new ArrayList<BlockPos>();
            for (int leaf = 0; leaf < UnderwaySurge.LEAVES; leaf++)
            {
                var sill = new BlockPos(frame.x(surge.leafAlong(leaf), surge.leafAcross(leaf)), UnderwayLevels.LIVING_FLOOR + 1, frame.z(surge.leafAlong(leaf), surge.leafAcross(leaf)));
                sills.add(sill);
                for (int row = 0; row < 3; row++)
                    leaves.add(sill.above(row));
            }
            origin = sills.contains(sills.get(0).relative(along)) ? sills.get(0) : sills.get(1);
        }

        BlockPos at(int a, int o, int u)
        {
            return origin.relative(along, a).relative(out, o).above(u);
        }

        /** @return a point of the door's frame, its cells' middles at whole numbers and the floor at up 0 */
        Vec3 point(double a, double o, double u)
        {
            var base = Vec3.atBottomCenterOf(origin);
            return base.add(along.getStepX() * a + out.getStepX() * o, u, along.getStepZ() * a + out.getStepZ() * o);
        }

        double alongOf(Vec3 point)
        {
            return (point.x - (origin.getX() + 0.5)) * along.getStepX() + (point.z - (origin.getZ() + 0.5)) * along.getStepZ();
        }

        UnderwaySecurity.Key key()
        {
            return UnderwaySecurity.Key.at(origin);
        }

        boolean isLive(ServerLevel level)
        {
            return UnderwaySecurity.of(level).isLive(level, key());
        }

        List<BlockPos> bay()
        {
            var bay = surge.bay();
            var frame = fort.frame();
            var cells = new ArrayList<BlockPos>();
            for (int a = bay.a0(); a <= bay.a1(); a++)
                for (int c = bay.c0(); c <= bay.c1(); c++)
                    for (int y = bay.floorY() + 1; y <= bay.floorY() + bay.height(); y++)
                        cells.add(new BlockPos(frame.x(a, c), y, frame.z(a, c)));
            return cells;
        }

        int bayCells()
        {
            return bay().size();
        }

        int water(ServerLevel level)
        {
            int count = 0;
            for (var pos : bay())
            {
                if (level.getFluidState(pos).is(FluidTags.WATER))
                    count++;
            }
            return count;
        }

        void snapshot(ServerLevel level)
        {
            for (var pos : leaves)
                states.put(pos, level.getBlockState(pos));
            for (var pos : bay())
            {
                if (level.getBlockState(pos).is(Blocks.WATER))
                    water.add(pos);
            }
        }

        /** Shuts the door again over its bay full of water, as the fort was written. */
        void restore(ServerLevel level)
        {
            SurgeWaves.clear(level);
            for (var pos : water)
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), STILL);
            states.forEach((pos, state) -> level.setBlock(pos, state, STILL));
        }

        /** @return the way its surge would run, worked out from the world as it stands */
        SurgeRun.Run plan(ServerLevel level)
        {
            return SurgeRun.of((a, o, u) ->
            {
                var pos = at(a, o, u);
                var state = level.getBlockState(pos);
                if (state.getBlock() instanceof UnderwaySurgeDoorBlock)
                    return leaves.contains(pos);
                if (state.getBlock() instanceof DoorBlock)
                    return false;
                return state.isAir() || state.is(Blocks.WATER) || !state.isCollisionShapeFullBlock(level, pos);
            }, UnderwayBalance.SURGE_HEIGHT, UnderwayBalance.SURGE_REACH, 8);
        }

        /** @return the places of the world a planned run fills */
        List<BlockPos> places(SurgeRun.Run run)
        {
            var places = new ArrayList<BlockPos>();
            for (var slice : run.slices())
                for (var cell : slice.cells())
                    places.add(at(cell[0], cell[1], cell[2]));
            return places;
        }

        /** @return the water in a box, as it stands */
        Set<BlockPos> waterIn(ServerLevel level, BlockPos[] box)
        {
            var water = new HashSet<BlockPos>();
            for (var pos : BlockPos.betweenClosed(box[0], box[1]))
            {
                if (level.getFluidState(pos).is(FluidTags.WATER))
                    water.add(pos.immutable());
            }
            return water;
        }

        /** @return the corners of a box round the places a surge fills, a little wider and up to the vault */
        BlockPos[] around(List<BlockPos> places)
        {
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (var pos : places)
            {
                minX = Math.min(minX, pos.getX());
                minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX());
                maxZ = Math.max(maxZ, pos.getZ());
            }
            return new BlockPos[] { new BlockPos(minX - 2, UnderwayLevels.LIVING_FLOOR, minZ - 2), new BlockPos(maxX + 2, UnderwayLevels.LIVING_FLOOR + UnderwayLevels.LIVING_HEIGHT, maxZ + 2) };
        }
    }

    /** A zombie that stands where it is put but is carried as anything living is. */
    private static Zombie stage(ServerLevel level, Vec3 at)
    {
        var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        zombie.snapTo(at.x, at.y, at.z, 0, 0);
        zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        zombie.setPersistenceRequired();
        zombie.addTag(TAG);
        level.addFreshEntity(zombie);
        return zombie;
    }

    private static UnderwayFort findFort(long seed)
    {
        for (int radius = 0; radius <= SEARCH; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var fort = UnderwayPlans.fort(seed, new DistrictPos(x, z));
                    if (fort.ruin() == UnderwayRuin.FLOODED && !fort.surges().isEmpty())
                        return fort;
                }
            }
        }
        throw new AssertionError("No flooded fort within " + SEARCH + " districts");
    }

    private static void aim(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(5);
    }
}
