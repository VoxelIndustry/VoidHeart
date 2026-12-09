package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.voxelindustry.voidheart.common.content.foundry.DropPressTile;
import net.voxelindustry.voidheart.common.content.foundry.FoundryContent;
import net.voxelindustry.voidheart.common.content.foundry.FoundrySounds;
import net.voxelindustry.voidheart.common.content.foundry.PressCycle;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Foundry's machines: a press and its belt show in daylight, the hammer is caught resting, warning, down on the die and lifting; a player on the die
 * is struck and thrown off it; a belt carries a player and an item; the plan's presses, dies and belts stand in a generated Foundry, each press over the
 * stroke the plan gave it; and a look at a press in the dungeon.
 */
public class FoundryClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 96;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    /** Ticks a belt is given to carry what stands on it */
    private static final int CARRY_TICKS = 40;
    /** How far that must take it, well short of the belt's own speed */
    private static final double LEAST_CARRY = 2;
    private static final int BELT_LENGTH = 8;
    /** The press's housing, this many blocks over the die: the plan's taller choice */
    private static final int HOUSING_HEIGHT = 5;

    /** A vanilla block that crafts back into ingots or gems, as the palettes' guard in {@code java_guard.py} names them */
    private static final java.util.regex.Pattern RESOURCE_BLOCK = java.util.regex.Pattern.compile(
            "minecraft:(waxed_)?(iron|gold|copper|coal|lapis|redstone|diamond|emerald|netherite|raw_[a-z]+)_block");

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            Runnable waitForChunks = () ->
            {
                context.waitTicks(CHUNK_ARRIVAL_TICKS);
                world.getConnection().waitForChunksRender(true, CHUNK_TIMEOUT_TICKS);
            };
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            server.runCommand("difficulty normal");
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            context.waitTicks(10);
            // All tests share one client, so the camera and HUD go back as they were, whether this passes or not
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                GameTestKit.hideGui(context, true);

                context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
                context.runOnClient(FoundryClientTest::checkSoundsResolve);

                long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());

                pressStroke(context, server, waitForChunks);
                pressStrikes(context, server, waitForChunks);
                beltCarries(context, server, waitForChunks);
                server.runCommand("gamemode spectator @a");
                expectHeard(List.of(FoundrySounds.PRESS_WARN, FoundrySounds.PRESS_SLAM, FoundrySounds.PRESS_LIFT, FoundrySounds.CONVEYOR_RUN), "the machines");

                for (var layout : new DungeonLayout[] { DungeonLayout.FLOATING, DungeonLayout.BURIED })
                {
                    var address = find(seed, layout);
                    var press = server.computeOnServer(minecraft -> checkMachinesPlaced(minecraft, address, seed));
                    pressInDungeon(context, server, address, press, waitForChunks);
                }
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
                GameTestKit.restoreClient(context, server, saved);
            }
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(FoundrySounds.PRESS_WARN, FoundrySounds.PRESS_SLAM, FoundrySounds.PRESS_LIFT, FoundrySounds.CONVEYOR_RUN);
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(11);
        for (var event : sounds())
        {
            var events = minecraft.getSoundManager().getSoundEvent(event.location());
            if (events == null)
                throw new AssertionError("The client does not know the sound " + event.location());
            var files = new java.util.HashSet<Identifier>();
            for (int draw = 0; draw < SOUND_DRAWS; draw++)
                files.add(events.getSound(random).getPath());
            for (var file : files)
            {
                if (minecraft.getResourceManager().getResource(file).isEmpty())
                    throw new AssertionError(event.location() + " picks the missing file " + file);
            }
        }
    }

    private static void expectHeard(List<SoundEvent> events, String where)
    {
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    // The bench ----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos BENCH = new BlockPos(0, 150, 0);

    /**
     * A press hung from a slab of basalt over its die, a belt running into the die from the south and a belt of each facing beside it. Returns the
     * housing.
     */
    private static BlockPos buildBench(ServerLevel level, BlockPos o)
    {
        for (int x = -4; x <= 8; x++)
        {
            for (int z = -4; z <= BELT_LENGTH + 2; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 0; y <= HOUSING_HEIGHT + 1; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                level.setBlockAndUpdate(o.offset(x, HOUSING_HEIGHT, z), Blocks.SMOOTH_BASALT.defaultBlockState());
        var housing = o.above(HOUSING_HEIGHT - 1);
        level.setBlockAndUpdate(housing, FoundryContent.DROP_PRESS.defaultBlockState());
        level.setBlockAndUpdate(o.below(), FoundryContent.PRESS_DIE.defaultBlockState());
        for (int z = 1; z <= 3; z++)
            level.setBlockAndUpdate(o.offset(0, -1, z), belt(Direction.NORTH));
        Direction[] facings = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
        for (int i = 0; i < facings.length; i++)
            level.setBlockAndUpdate(o.offset(3 + i, -1, 0), belt(facings[i]));
        return housing;
    }

    private static net.minecraft.world.level.block.state.BlockState belt(Direction facing)
    {
        return FoundryContent.CONVEYOR.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
    }

    /** The bench from two sides, then the hammer at each moment of its beat. */
    private static void pressStroke(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = BENCH;
        var housing = server.computeOnServer(minecraft -> buildBench(minecraft.overworld(), o));
        int travel = server.computeOnServer(minecraft -> ((DropPressTile) minecraft.overworld().getBlockEntity(housing)).travel());
        System.out.println("[Foundry] the bench press falls " + travel + " blocks");
        if (travel != HOUSING_HEIGHT - 2)
            throw new AssertionError("The bench press should fall " + (HOUSING_HEIGHT - 2) + " blocks onto its die, falls " + travel);

        look(server, "minecraft:overworld", o.getX() + 7.5, o.getY() + 3, o.getZ() + 7.5, o.getX() + 2, o.getY() + 1, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("foundry-bench-south-east");
        look(server, "minecraft:overworld", o.getX() - 4.5, o.getY() + 2.5, o.getZ() - 3.5, o.getX() + 2, o.getY() + 1, o.getZ() + 1);
        settle(context, waitForChunks);
        context.takeScreenshot("foundry-bench-north-west");

        // From the side, level with the stroke, at each moment of the beat
        look(server, "minecraft:overworld", o.getX() + 4.5, o.getY() + 2, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.5, o.getZ() + 0.5);
        settle(context, waitForChunks);
        long pressSeed = PressCycle.seed(housing);
        waitForPhase(context, pressSeed, PressCycle.Phase.REST, 0);
        context.takeScreenshot("foundry-press-rest");
        waitForPhase(context, pressSeed, PressCycle.Phase.WARNING, PressCycle.WARNING_TICKS - 2);
        context.takeScreenshot("foundry-press-warning");
        waitForPhase(context, pressSeed, PressCycle.Phase.DOWN, 3);
        context.takeScreenshot("foundry-press-down");
        waitForPhase(context, pressSeed, PressCycle.Phase.LIFTING, PressCycle.LIFT_TICKS / 2);
        context.takeScreenshot("foundry-press-lifting");
    }

    /** Waits, on the client's own clock, until the press is {@code into} ticks into the phase. */
    private static void waitForPhase(ClientGameTestContext context, long pressSeed, PressCycle.Phase phase, int into)
    {
        int period = PressCycle.period(pressSeed);
        for (int tick = 0; tick < period * 3; tick++)
        {
            long time = context.computeOnClient(minecraft -> minecraft.level.getGameTime());
            if (PressCycle.phase(pressSeed, time) == phase && PressCycle.phase(pressSeed, time - into) == phase
                    && (into == 0 || PressCycle.phase(pressSeed, time - into - 1) != phase))
                return;
            context.waitTick();
        }
        throw new AssertionError("The press never reached " + into + " ticks into " + phase);
    }

    /** A player standing on the die, a little off its centre, is hurt as the hammer lands and thrown off it. */
    private static void pressStrikes(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = BENCH;
        var housing = o.above(HOUSING_HEIGHT - 1);
        long pressSeed = PressCycle.seed(housing);
        // Wait for the hammer to rise clear before stepping in
        waitForPhase(context, pressSeed, PressCycle.Phase.REST, 0);
        server.runCommand("gamemode adventure @a");
        server.runCommand("effect clear @a");
        server.runCommand("execute in minecraft:overworld run tp @a " + (o.getX() + 0.7) + " " + o.getY() + " " + (o.getZ() + 0.6) + " facing " + (o.getX() + 6) + " " + (o.getY() + 1) + " " + o.getZ());
        context.waitTicks(4);
        float before = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
        waitFor(context, server, "the hammer to land on the player", minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            return player.getHealth() < before;
        });
        context.waitTicks(2);
        context.takeScreenshot("foundry-press-struck");
        float after = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
        System.out.println("[Foundry] the press took the player from " + before + " to " + after);
        if (before - after < DropPressTile.DAMAGE_AMOUNT * 0.5F)
            throw new AssertionError("The press should strike hard, took the player from " + before + " to " + after);
        waitFor(context, server, "the player to be thrown off the die", minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            return !DropPressTile.sweep(housing, HOUSING_HEIGHT - 2).intersects(player.getBoundingBox());
        });
        server.runCommand("effect give @a minecraft:instant_health 1 5");
        server.runCommand("gamemode spectator @a");
    }

    private static final BlockPos BELTS = new BlockPos(40, 150, 0);

    /** A belt runs east: a player and a dropped item set on its start are both carried along it. */
    private static void beltCarries(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = BELTS;
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = -2; x <= BELT_LENGTH + 6; x++)
            {
                for (int z = -2; z <= 4; z++)
                {
                    level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                    for (int y = 0; y <= 3; y++)
                        level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
            for (int x = 0; x < BELT_LENGTH; x++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, 0), belt(Direction.EAST));
                level.setBlockAndUpdate(o.offset(x, -1, 2), belt(Direction.EAST));
            }
        });
        look(server, "minecraft:overworld", o.getX() + BELT_LENGTH / 2.0, o.getY() + 3.5, o.getZ() + 6, o.getX() + BELT_LENGTH / 2.0, o.getY(), o.getZ() + 1);
        settle(context, waitForChunks);
        context.takeScreenshot("foundry-belts");

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var item = new ItemEntity(level, o.getX() + 0.5, o.getY(), o.getZ() + 2.5, new ItemStack(Items.COPPER_INGOT));
            item.setDeltaMovement(0, 0, 0);
            item.setNeverPickUp();
            level.addFreshEntity(item);
        });
        server.runCommand("gamemode adventure @a");
        server.runCommand("execute in minecraft:overworld run tp @a " + (o.getX() + 0.5) + " " + o.getY() + " " + (o.getZ() + 0.5) + " facing " + o.getX() + " " + (o.getY() + 1) + " " + (o.getZ() + 6));
        double start = o.getX() + 0.5;
        context.waitTicks(CARRY_TICKS);
        double player = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getX());
        double item = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class,
                new net.minecraft.world.phys.AABB(o).inflate(BELT_LENGTH + 6, 3, 4)).stream().mapToDouble(ItemEntity::getX).max().orElse(start));
        context.takeScreenshot("foundry-belt-carried");
        System.out.println("[Foundry] in " + CARRY_TICKS + " ticks the belt carried the player " + (player - start) + " and the item " + (item - start) + " blocks");
        if (player - start < LEAST_CARRY)
            throw new AssertionError("The belt should carry a player standing on it, moved them " + (player - start));
        if (item - start < LEAST_CARRY)
            throw new AssertionError("The belt should carry an item lying on it, moved it " + (item - start));
        server.runCommand("gamemode spectator @a");
        server.runCommand("kill @e[type=item]");
    }

    // The dungeon ---------------------------------------------------------------------------------------------------------------------

    private static DungeonAddress find(long seed, DungeonLayout layout)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.FOUNDRY, 3, index);
            if (DungeonBlueprint.of(seed, address).layout() == layout)
                return address;
        }
        throw new AssertionError("No " + layout + " Foundry found");
    }

    private static void generate(ServerLevel level, DungeonAddress address)
    {
        var origin = address.origin();
        int edge = address.size().edge();
        for (int z = 0; z < edge; z += 16)
        {
            for (int x = 0; x < edge; x += 16)
                level.getChunk((origin.getX() + x) >> 4, (origin.getZ() + z) >> 4);
        }
    }

    /**
     * Every press, die and belt of the plan stands in the world, each belt facing the way the plan runs it and each press falling the stroke down to its
     * die. No vanilla resource block stands anywhere in it. Returns the first press's housing.
     */
    private static BlockPos checkMachinesPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var plan = VoidDungeons.plan(seed, address);
        var grid = plan.grid();
        int edge = address.size().edge();
        int dies = 0, belts = 0, resourceBlocks = 0;
        var wrong = new ArrayList<String>();
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    var pos = origin.offset(x, y, z);
                    var state = level.getBlockState(pos);
                    if (RESOURCE_BLOCK.matcher(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()).matches())
                        resourceBlocks++;
                    var material = grid.material(x, y, z);
                    Block expected = switch (material)
                    {
                        case DROP_PRESS -> FoundryContent.DROP_PRESS;
                        case PRESS_DIE -> FoundryContent.PRESS_DIE;
                        case CONVEYOR -> FoundryContent.CONVEYOR;
                        default -> null;
                    };
                    if (expected == null)
                        continue;
                    if (!state.is(expected))
                    {
                        wrong.add(material + " at " + pos.toShortString() + " is " + state);
                        continue;
                    }
                    switch (material)
                    {
                        case PRESS_DIE -> dies++;
                        case CONVEYOR ->
                        {
                            belts++;
                            var runs = DungeonCell.facing(grid.cell(x, y, z));
                            if (state.getValue(HorizontalDirectionalBlock.FACING) != runs)
                                wrong.add("belt at " + pos.toShortString() + " faces " + state.getValue(HorizontalDirectionalBlock.FACING) + ", the plan runs it " + runs);
                        }
                        default -> { }
                    }
                }
            }
        }
        BlockPos first = null;
        for (var press : plan.presses())
        {
            var housing = origin.offset(press[0], press[1], press[2]);
            int open = 0;
            while (grid.material(press[0], press[1] - open - 1, press[2]).isOpen())
                open++;
            if (!(level.getBlockEntity(housing) instanceof DropPressTile tile))
                wrong.add("no press machinery at " + housing.toShortString());
            else if (tile.travel() != open - 1)
                wrong.add("press at " + housing.toShortString() + " falls " + tile.travel() + ", the plan leaves it " + (open - 1));
            else if (first == null)
                first = housing;
        }
        System.out.println("[Foundry] " + address + ": " + plan.presses().size() + " presses, " + dies + " dies, " + belts + " belt blocks, " + resourceBlocks + " resource blocks");
        if (!wrong.isEmpty())
            throw new AssertionError("Foundry machines out of place: " + wrong.subList(0, Math.min(20, wrong.size())));
        if (resourceBlocks > 0)
            throw new AssertionError("A Foundry should hold no vanilla resource blocks, holds " + resourceBlocks);
        if (first == null || dies != plan.presses().size())
            throw new AssertionError("A Foundry should hold presses over dies, found " + plan.presses().size() + " presses and " + dies + " dies");
        return first;
    }

    /** A press in the dungeon, from a few blocks off at head height, at rest and then down on its die. */
    private static void pressInDungeon(ClientGameTestContext context, TestServerContext server, DungeonAddress address, BlockPos housing, Runnable waitForChunks)
    {
        var name = "foundry-" + server.computeOnServer(minecraft -> VoidDungeons.plan(VoidDungeons.level(minecraft).getSeed(), address).blueprint().layout().name().toLowerCase());
        int travel = server.computeOnServer(minecraft -> ((DropPressTile) VoidDungeons.level(minecraft).getBlockEntity(housing)).travel());
        double floor = housing.getY() - 1 - travel;
        // Back off along whichever way has open floor and a clear view of the stroke, so walls don't hide it
        double[] eye = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var target = new net.minecraft.world.phys.Vec3(housing.getX() + 0.5, floor + 1.5, housing.getZ() + 0.5);
            for (int back = 5; back >= 2; back--)
            {
                for (var direction : Direction.Plane.HORIZONTAL)
                {
                    var spot = BlockPos.containing(housing.getX() + direction.getStepX() * back, floor, housing.getZ() + direction.getStepZ() * back);
                    if (!level.getBlockState(spot).isAir() || !level.getBlockState(spot.above()).isAir())
                        continue;
                    var from = new net.minecraft.world.phys.Vec3(spot.getX() + 0.5, spot.getY() + EYE_HEIGHT, spot.getZ() + 0.5);
                    var hit = level.clip(new net.minecraft.world.level.ClipContext(from, target, net.minecraft.world.level.ClipContext.Block.VISUAL,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().distanceTo(target) < 0.75)
                        return new double[] { from.x, from.y, from.z };
                }
            }
            return new double[] { housing.getX() + 3.5, floor + EYE_HEIGHT, housing.getZ() + 0.5 };
        });
        look(server, eye[0], eye[1], eye[2], housing.getX() + 0.5, floor + 1.5, housing.getZ() + 0.5);
        settle(context, waitForChunks);
        long pressSeed = PressCycle.seed(housing);
        waitForPhase(context, pressSeed, PressCycle.Phase.REST, 0);
        context.takeScreenshot(name + "-press-rest");
        waitForPhase(context, pressSeed, PressCycle.Phase.DOWN, 3);
        context.takeScreenshot(name + "-press-down");
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition)
    {
        for (int tick = 0; tick < WAIT_LIMIT; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    private static void settle(ClientGameTestContext context, Runnable waitForChunks)
    {
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(SETTLE_TICKS);
    }

    private static void look(TestServerContext server, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        look(server, "voidheart:dungeons", x, y, z, targetX, targetY, targetZ);
    }

    // Puts the eye at x y z: tp places the feet, and the eye stands above them
    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
