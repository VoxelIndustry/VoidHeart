package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glassed.BrittleGlassBlock;
import net.voxelindustry.voidheart.common.content.glassed.BrittleGlassStage;
import net.voxelindustry.voidheart.common.content.glassed.CrabMoundBlock;
import net.voxelindustry.voidheart.common.content.glassed.SandfallCycle;
import net.voxelindustry.voidheart.common.content.glassed.SandfallSourceTile;
import net.voxelindustry.voidheart.common.content.mob.CorruptedCrab;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;

/**
 * The Glassed Wastes' hazards on a test pad built inside one: sinking sand swallows and lets go after a few jumps, brittle glass breaks under a
 * step and mends from its rim but never over a creature, a pouring sandfall hurts and blinds, and a crab mound bursts as a player comes near.
 * Then every placed hazard matches the plan, the blocks drop as ruled, and a walk through the rooms of both sizes.
 */
public class GlassedWastesClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 64;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int PAD_HEIGHT = 40;
    private static final int PAD_RADIUS = 12;
    private static final int PAD_CLEARANCE = 12;
    private static final int PIT_DEPTH = 3;
    private static final int SINK_TICKS = 90;
    /** How deep a player should be after {@link #SINK_TICKS}: the sand takes a block every three seconds. */
    private static final double SUNK_AT_LEAST = 1;
    /** A mob jumps and wanders as it sinks, so it only needs to be half under. */
    private static final double MOB_SUNK_AT_LEAST = 0.5;
    private static final int ESCAPE_TICKS = 400;
    private static final int GLASS_PIT_DEPTH = 3;
    private static final int SHATTER_TICKS = 60;
    private static final int SANDFALL_DROP = 8;
    private static final int SANDFALL_HURT_TICKS = 25;
    private static final int HUNGRY_FOOD = 17;
    private static final double SANDFALL_DRIFT_AT_MOST = 0.1;
    private static final int SWEEP_STEPS = 6;
    private static final double SWEEP_RADIUS = 2.5;
    private static final double SWEEP_START_DEGREES = 20;
    private static final double SWEEP_STEP_DEGREES = 8;
    private static final int SANDFALL_TAIL_TICKS = (int) Math.ceil(SANDFALL_DROP / SandfallCycle.FALL_SPEED) + 5;
    private static final int SANDFALL_PHASE_TIMEOUT = 600;
    private static final int MOUND_TIMEOUT_TICKS = 60;
    private static final int MOMENT_TICKS = 12;
    /** How far into its waking the mound is shot, about halfway to its burst. */
    private static final int WAKING_SHOT_TICKS = 4;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            Runnable waitForChunks = () ->
            {
                context.waitTicks(CHUNK_ARRIVAL_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            };
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            server.runCommand("difficulty normal");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            var medium = find(seed, DungeonSize.MEDIUM);
            var large = find(seed, DungeonSize.LARGE);

            server.runOnServer(minecraft -> checkPlaced(minecraft, medium, seed));
            var pad = buildPad(context, server, medium, waitForChunks);
            checkSinking(context, server, pad);
            checkBrittleGlass(context, server, pad);
            checkSandfall(context, server, pad);
            checkCrabMound(context, server, pad);
            checkDrops(server, medium);

            shootRooms(context, server, medium, seed, waitForChunks);
            shootRooms(context, server, large, seed, waitForChunks);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
        }
    }

    /** The first dungeon of a size whose plan has the most kinds of room, so the walk through sees as many as one can. */
    private static DungeonAddress find(long seed, DungeonSize size)
    {
        DungeonAddress best = null;
        long bestKinds = -1;
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(size, DungeonTheme.GLASSED, 3, index);
            long kinds = VoidDungeons.plan(seed, address).rooms().stream().map(room -> room.kind.name()).distinct().count();
            if (kinds > bestKinds)
            {
                best = address;
                bestKinds = kinds;
            }
        }
        return best;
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
     * Every hazard and shadow the plan calls for stands where it should once generated.
     */
    private static void checkPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var grid = VoidDungeons.plan(seed, address).grid();
        int edge = address.size().edge();

        var counts = new EnumMap<DungeonMaterial, Integer>(DungeonMaterial.class);
        var wrong = new ArrayList<String>();
        var pos = new BlockPos.MutableBlockPos();
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    var material = grid.material(x, y, z);
                    var expected = expectedBlock(material);
                    if (expected == null)
                        continue;
                    counts.merge(material, 1, Integer::sum);
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    var state = level.getBlockState(pos);
                    boolean right = state.is(expected) || material == DungeonMaterial.GLASS_FLOOR && state.is(VoidHeartBlocks.SHADOWED_GLASS);
                    if (!right && wrong.size() < 10)
                        wrong.add(material + " at " + pos.toShortString() + " is " + state);
                    if (material == DungeonMaterial.SANDFALL && !(level.getBlockEntity(pos) instanceof SandfallSourceTile))
                        wrong.add("sandfall at " + pos.toShortString() + " has no block entity");
                }
            }
        }
        System.out.println("[GlassedWastes] placed " + counts);
        if (!wrong.isEmpty())
            throw new AssertionError("Glassed cells not placed as planned: " + wrong);
        for (var needed : List.of(DungeonMaterial.SAND, DungeonMaterial.SHADOW, DungeonMaterial.SANDFALL, DungeonMaterial.GLASS_FLOOR))
        {
            if (counts.getOrDefault(needed, 0) == 0)
                throw new AssertionError("A medium Glassed Wastes dungeon should hold some " + needed);
        }
    }

    private static Block expectedBlock(DungeonMaterial material)
    {
        return switch (material)
        {
            case SAND -> VoidHeartBlocks.VOID_SAND;
            case SINKING_SAND -> VoidHeartBlocks.SINKING_SAND;
            case SANDFALL -> VoidHeartBlocks.SANDFALL_SOURCE;
            case BRITTLE_GLASS -> VoidHeartBlocks.BRITTLE_GLASS;
            case GLASS_FLOOR -> VoidHeartBlocks.FUSED_GLASS;
            case SHADOW -> VoidHeartBlocks.SHADOWED_SANDSTONE;
            case CRAB_MOUND_SMALL, CRAB_MOUND_MEDIUM -> VoidHeartBlocks.CRAB_MOUND;
            default -> null;
        };
    }

    private record Pad(BlockPos centre, BlockPos pit, BlockPos glass, BlockPos sandfall, BlockPos mound)
    {
        int floor()
        {
            return centre.getY();
        }
    }

    /**
     * A sandstone floor high in the dungeon with each hazard laid on it apart: a pit of sinking sand, a patch of brittle glass over a drop, a
     * sandfall's lip in a roof over the floor, and a mound on sand.
     */
    private static Pad buildPad(ClientGameTestContext context, TestServerContext server, DungeonAddress address, Runnable waitForChunks)
    {
        var centre = address.origin().offset(address.size().edge() / 2, PAD_HEIGHT, address.size().edge() / 2);
        var pad = new Pad(centre, centre.offset(-6, 0, 0), centre.offset(6, 0, 0), centre.offset(0, SANDFALL_DROP, 7), centre.offset(-6, 1, 8));
        server.runOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            generate(level, address);
            var sandstone = VoidHeartBlocks.SUN_SANDSTONE.defaultBlockState();
            for (var pos : BlockPos.betweenClosed(centre.offset(-PAD_RADIUS, -GLASS_PIT_DEPTH - 1, -PAD_RADIUS), centre.offset(PAD_RADIUS, PAD_CLEARANCE, PAD_RADIUS)))
                level.setBlock(pos, pos.getY() <= centre.getY() ? sandstone : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

            for (var pos : BlockPos.betweenClosed(pad.pit.offset(-1, -PIT_DEPTH + 1, -1), pad.pit.offset(1, 0, 1)))
                level.setBlock(pos, VoidHeartBlocks.SINKING_SAND.defaultBlockState(), Block.UPDATE_CLIENTS);

            for (var pos : BlockPos.betweenClosed(pad.glass.offset(-1, -GLASS_PIT_DEPTH, -1), pad.glass.offset(1, 0, 1)))
            {
                int depth = centre.getY() - pos.getY();
                var state = depth == 0 ? VoidHeartBlocks.BRITTLE_GLASS.defaultBlockState()
                        : depth == GLASS_PIT_DEPTH ? VoidHeartBlocks.VOID_SAND.defaultBlockState() : Blocks.AIR.defaultBlockState();
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            }

            // A roof over the sandfall, with its lip in it
            for (var pos : BlockPos.betweenClosed(pad.sandfall.offset(-3, 0, -3), pad.sandfall.offset(3, 0, 3)))
                level.setBlock(pos, sandstone, Block.UPDATE_CLIENTS);
            level.setBlockAndUpdate(pad.sandfall, VoidHeartBlocks.SANDFALL_SOURCE.defaultBlockState());

            level.setBlockAndUpdate(pad.mound.below(), VoidHeartBlocks.VOID_SAND.defaultBlockState());
        });
        server.runCommand("kill @e[type=!player]");
        place(server, centre.getX() + 0.5, centre.getY() + 1, centre.getZ() + 0.5);
        context.waitTicks(10);
        waitForChunks.run();
        return pad;
    }

    /**
     * A player stood in the sand sinks over a block in a few seconds, and holding jump while walking out brings them back onto the floor. A zombie
     * sinks too; a crab walks on it.
     */
    private static void checkSinking(ClientGameTestContext context, TestServerContext server, Pad pad)
    {
        double surface = pad.floor() + 1;
        heal(server);
        server.runCommand("gamemode survival @a");
        // Facing the pad's middle, which lies east of the pit
        look(server, pad.pit.getX() + 0.5, surface, pad.pit.getZ() + 0.5, pad.centre.getX() + 0.5, surface, pad.pit.getZ() + 0.5);
        context.waitTicks(SINK_TICKS);
        double sunk = surface - context.computeOnClient(minecraft -> minecraft.player.getY());
        System.out.println("[GlassedWastes] sank " + sunk + " blocks in " + SINK_TICKS + " ticks");
        if (sunk < SUNK_AT_LEAST)
            throw new AssertionError("A player in sinking sand for " + SINK_TICKS + " ticks should sink a block, sank " + sunk);

        context.takeScreenshot("glassed-sinking-player");
        context.getInput().holdKey(options -> options.keyJump);
        context.getInput().holdKey(options -> options.keyUp);
        int escaped = -1;
        for (int tick = 0; tick < ESCAPE_TICKS; tick += 5)
        {
            context.waitTicks(5);
            double x = context.computeOnClient(minecraft -> minecraft.player.getX());
            double y = context.computeOnClient(minecraft -> minecraft.player.getY());
            if (x > pad.pit.getX() + 2 && y >= surface - 0.01)
            {
                escaped = tick;
                break;
            }
        }
        context.getInput().releaseKey(options -> options.keyJump);
        context.getInput().releaseKey(options -> options.keyUp);
        if (escaped < 0)
            throw new AssertionError("A player holding jump and walking should climb out of sinking sand in " + ESCAPE_TICKS + " ticks");
        System.out.println("[GlassedWastes] climbed out of the sand in about " + escaped + " ticks");

        server.runCommand("gamemode spectator @a");
        server.runOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            // A low wall round the pit keeps both in the sand
            for (var pos : BlockPos.betweenClosed(pad.pit.offset(-2, 1, -2), pad.pit.offset(2, 2, 2)))
            {
                if (Math.abs(pos.getX() - pad.pit.getX()) == 2 || Math.abs(pos.getZ() - pad.pit.getZ()) == 2)
                    level.setBlockAndUpdate(pos, VoidHeartBlocks.SUN_SANDSTONE.defaultBlockState());
            }
            var zombie = new Zombie(EntityTypes.ZOMBIE, level);

            zombie.setPos(pad.pit.getX() + 0.5, surface, pad.pit.getZ() + 0.5);
            level.addFreshEntity(zombie);
            var crab = VoidHeartEntities.CORRUPTED_CRAB_SMALL.create(level, EntitySpawnReason.COMMAND);
            crab.setPos(pad.pit.getX() + 0.5, surface, pad.pit.getZ() + 1.5);
            level.addFreshEntity(crab);
        });
        // Watching as a spectator, or the zombie would leap at the wall after the player, and every leap lifts it out
        server.runCommand("gamemode spectator @a");
        look(server, pad.pit.getX() + 4.5, surface + 2, pad.pit.getZ() + 0.5, pad.pit.getX() + 0.5, surface, pad.pit.getZ() + 0.5);
        // Sampled through the wait, since a mob's jump can catch it out of the sand at any one moment
        double zombieDeepest = -1;
        double crabDeepest = -1;
        for (int tick = 0; tick < SINK_TICKS; tick += 10)
        {
            context.waitTicks(10);
            zombieDeepest = Math.max(zombieDeepest, deepest(server, pad, Zombie.class, surface));
            crabDeepest = Math.max(crabDeepest, deepest(server, pad, CorruptedCrab.class, surface));
        }
        context.takeScreenshot("glassed-sinking-zombie-and-crab");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("gamemode survival @a");
        System.out.println("[GlassedWastes] zombie sank " + zombieDeepest + ", crab sank " + crabDeepest);
        if (zombieDeepest < MOB_SUNK_AT_LEAST)
            throw new AssertionError("A zombie should sink, though it fights the sand, sank " + zombieDeepest);
        if (crabDeepest < 0 || crabDeepest > 0.01)
            throw new AssertionError("A crab should walk on sinking sand, sank " + crabDeepest);
    }

    /** How far below the surface the deepest of a kind of mob in the pit stands, or -1 if none is there. */
    private static double deepest(TestServerContext server, Pad pad, Class<? extends net.minecraft.world.entity.Entity> kind, double surface)
    {
        return server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getEntitiesOfClass(kind, new AABB(pad.pit).inflate(1, 4, 1)).stream()
                .mapToDouble(entity -> surface - entity.getY()).max().orElse(-1));
    }

    /**
     * A step on whole glass cracks it to breaking, the patch around gives way after it with no drops, and it mends back from its rim except over
     * whatever stands in a cell.
     */
    private static void checkBrittleGlass(ClientGameTestContext context, TestServerContext server, Pad pad)
    {
        var glass = pad.glass;
        heal(server);
        server.runCommand("gamemode spectator @a");
        look(server, glass.getX() - 4.5, pad.floor() + 3, glass.getZ() + 0.5, glass.getX() + 0.5, pad.floor(), glass.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("glassed-glass-1-whole");

        server.runCommand("gamemode survival @a");
        place(server, glass.getX() + 0.5, pad.floor() + 1, glass.getZ() + 0.5);
        context.waitTicks(BrittleGlassStage.CRACK_STEP_TICKS + 2);
        server.runCommand("gamemode spectator @a");
        look(server, glass.getX() - 4.5, pad.floor() + 3, glass.getZ() + 0.5, glass.getX() + 0.5, pad.floor(), glass.getZ() + 0.5);
        context.waitTicks(1);
        context.takeScreenshot("glassed-glass-2-cracking");

        context.waitTicks(SHATTER_TICKS);
        int broken = countStage(server, glass, BrittleGlassStage.BROKEN);
        int drops = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getEntitiesOfClass(ItemEntity.class, new AABB(glass).inflate(3)).size());
        context.takeScreenshot("glassed-glass-3-broken");
        System.out.println("[GlassedWastes] " + broken + " of 9 glass cells broke, " + drops + " items dropped");
        if (stage(server, glass) != BrittleGlassStage.BROKEN)
            throw new AssertionError("Glass stepped on should break within " + SHATTER_TICKS + " ticks, is " + stage(server, glass));
        if (broken < 9)
            throw new AssertionError("The whole patch should give way after the first cell, " + broken + " of 9 broke");
        if (drops > 0)
            throw new AssertionError("Glass broken by its own weight should drop nothing, dropped " + drops);

        // An armor stand stands in the middle cell, which the glass must not close over
        server.runCommand("kill @e[type=!player]");
        server.runCommand("execute in voidheart:dungeons run summon armor_stand " +(glass.getX() + 0.5) + " " + glass.getY() + " " + (glass.getZ() + 0.5) + " {NoGravity:1b}");
        BrittleGlassStage mendingSeen = null;
        for (int tick = 0; tick < BrittleGlassStage.MEND_STEP_TICKS * 6; tick += 10)
        {
            context.waitTicks(10);
            var edge = stage(server, glass.north());
            if (mendingSeen == null && edge.isMending())
            {
                mendingSeen = edge;
                context.takeScreenshot("glassed-glass-4-mending");
            }
            if (countStage(server, glass, BrittleGlassStage.WHOLE) == 8)
                break;
        }
        int whole = countStage(server, glass, BrittleGlassStage.WHOLE);
        System.out.println("[GlassedWastes] mended " + whole + " cells around the stand, the middle is " + stage(server, glass));
        if (mendingSeen == null)
            throw new AssertionError("No edge cell was seen mending");
        if (whole != 8)
            throw new AssertionError("The eight cells around the stand should mend whole, " + whole + " did");

        // The middle mends to its last step and holds there while the stand is in it
        for (int tick = 0; tick < BrittleGlassStage.MEND_STEP_TICKS * 4 && stage(server, glass) != BrittleGlassStage.MENDING_3; tick += 10)
            context.waitTicks(10);
        if (stage(server, glass) != BrittleGlassStage.MENDING_3)
            throw new AssertionError("The middle cell should mend to its last step around the stand, is " + stage(server, glass));
        context.waitTicks(BrittleGlassStage.MEND_STEP_TICKS * 2);
        context.takeScreenshot("glassed-glass-5-mended-around-stand");
        var middle = stage(server, glass);
        int stands = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getEntitiesOfClass(LivingEntity.class, new AABB(glass),
                entity -> entity.getType() == EntityTypes.ARMOR_STAND).size());
        System.out.println("[GlassedWastes] " + stands + " stand in the middle cell, which is " + middle);
        if (stands != 1)
            throw new AssertionError("The armor stand should stand in the middle cell, " + stands + " found there");
        if (middle != BrittleGlassStage.MENDING_3)
            throw new AssertionError("Glass must stop one step short of closing over a creature, the middle cell is " + middle);

        server.runCommand("kill @e[type=!player]");
        for (int tick = 0; tick < BrittleGlassStage.MEND_STEP_TICKS * 6 && stage(server, glass) != BrittleGlassStage.WHOLE; tick += 10)
            context.waitTicks(10);
        if (stage(server, glass) != BrittleGlassStage.WHOLE)
            throw new AssertionError("The middle cell should mend once the stand is gone, is " + stage(server, glass));
    }

    private static BrittleGlassStage stage(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft ->
        {
            var state = VoidDungeons.level(minecraft).getBlockState(pos);
            if (!state.is(VoidHeartBlocks.BRITTLE_GLASS))
                throw new AssertionError("Brittle glass at " + pos.toShortString() + " became " + state);
            return BrittleGlassStage.of(state.getValue(BrittleGlassBlock.STAGE));
        });
    }

    private static int countStage(TestServerContext server, BlockPos middle, BrittleGlassStage wanted)
    {
        int count = 0;
        for (var pos : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1)))
        {
            if (stage(server, pos.immutable()) == wanted)
                count++;
        }
        return count;
    }

    /**
     * Standing under a pouring sandfall hurts a little and slows, and buries the view; nothing hurts while it is dry.
     */
    private static void checkSandfall(ClientGameTestContext context, TestServerContext server, Pad pad)
    {
        var lip = pad.sandfall;
        long seed = SandfallCycle.seed(lip);
        double x = lip.getX() + 0.5;
        double z = lip.getZ() + 0.5;
        double floor = pad.floor() + 1;

        server.runCommand("gamemode spectator @a");
        look(server, x + 6, floor + 2.5, z + 0.5, x, floor + 3, z);
        waitForPhase(context, server, seed, SandfallCycle.Phase.DRY);
        context.waitTicks(MOMENT_TICKS);
        context.takeScreenshot("glassed-sandfall-1-dry");
        waitForPhase(context, server, seed, SandfallCycle.Phase.TRICKLE);
        context.waitTicks(MOMENT_TICKS);
        context.takeScreenshot("glassed-sandfall-2-trickle");
        waitForPhase(context, server, seed, SandfallCycle.Phase.POURING);
        context.waitTicks(MOMENT_TICKS);
        context.takeScreenshot("glassed-sandfall-3-pour-start");
        context.waitTicks(MOMENT_TICKS * 3);
        context.takeScreenshot("glassed-sandfall-4-pouring");
        look(server, x - 6, floor + 2.5, z - 0.5, x, floor + 3, z);
        context.waitTicks(2);
        context.takeScreenshot("glassed-sandfall-5-pouring-other-side");
        // Frozen, the sheets hold still while the camera steps round them close, so a face popping between frames shows as a change
        server.runCommand("tick freeze");
        try
        {
            for (int step = 0; step < SWEEP_STEPS; step++)
            {
                double angle = Math.toRadians(SWEEP_START_DEGREES + step * SWEEP_STEP_DEGREES);
                look(server, x + Math.cos(angle) * SWEEP_RADIUS, floor + 2, z + Math.sin(angle) * SWEEP_RADIUS, x, floor + 2.5, z);
                context.waitTicks(2);
                context.takeScreenshot("glassed-sandfall-sweep-" + step);
            }
        }
        finally
        {
            server.runCommand("tick unfreeze");
        }

        waitForPhase(context, server, seed, SandfallCycle.Phase.DRY);
        // The last of the pour is still falling as the dry spell starts
        context.waitTicks(SANDFALL_TAIL_TICKS);
        heal(server);
        server.runCommand("gamemode survival @a");
        place(server, x, floor, z);
        context.waitTicks(SANDFALL_HURT_TICKS);
        if (health(server) < 20)
            throw new AssertionError("A dry sandfall should not hurt, health is " + health(server) + " from " + lastDamage(server));

        waitForPhase(context, server, seed, SandfallCycle.Phase.POURING);
        context.waitTicks(4);
        heal(server);
        place(server, x, floor, z);
        context.waitTicks(SANDFALL_HURT_TICKS);
        float after = health(server);
        double drift = context.computeOnClient(minecraft -> Math.hypot(minecraft.player.getX() - x, minecraft.player.getZ() - z));
        boolean slowed = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().hasEffect(MobEffects.SLOWNESS));
        String source = lastDamage(server);
        long buried = context.computeOnClient(minecraft -> minecraft.level.getGameTime() - SandfallSourceTile.eyesBuriedAt);
        context.takeScreenshot("glassed-sandfall-6-inside");
        System.out.println("[GlassedWastes] sandfall took " + (20 - after) + " health in " + SANDFALL_HURT_TICKS + " ticks, slowed " + slowed + ", eyes buried "
                + buried + " ticks ago, drifted " + drift + " blocks");
        if (drift > SANDFALL_DRIFT_AT_MOST)
            throw new AssertionError("A sandfall should press a player down, not knock them about, they drifted " + drift + " blocks");
        if (after > 18.01F || after < 17)
            throw new AssertionError("A pouring sandfall should take 2 to 3 health in " + SANDFALL_HURT_TICKS + " ticks, health is " + after);
        if (!source.equals("voidheart:sandfall"))
            throw new AssertionError("Damage should come from the sandfall, got " + source);
        if (!slowed)
            throw new AssertionError("A player under a pouring sandfall should be slowed");
        if (buried < 0 || buried > 3)
            throw new AssertionError("The client should see its eyes buried in the sand");
        server.runCommand("gamemode spectator @a");
    }

    private static void waitForPhase(ClientGameTestContext context, TestServerContext server, long seed, SandfallCycle.Phase phase)
    {
        for (int tick = 0; tick < SANDFALL_PHASE_TIMEOUT; tick++)
        {
            long time = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getGameTime());
            if (SandfallCycle.phase(seed, time) == phase)
                return;
            context.waitTicks(1);
        }
        throw new AssertionError("A sandfall never reached " + phase);
    }

    /**
     * A mound sleeps under a spectator, wakes as a survival player comes within reach and bursts into its crab.
     */
    private static void checkCrabMound(ClientGameTestContext context, TestServerContext server, Pad pad)
    {
        var mound = pad.mound;
        server.runCommand("gamemode spectator @a");
        server.runCommand("kill @e[type=!player]");
        server.runOnServer(minecraft -> VoidDungeons.level(minecraft).setBlockAndUpdate(mound, VoidHeartBlocks.CRAB_MOUND.defaultBlockState().setValue(CrabMoundBlock.SIZE, 1)));
        look(server, mound.getX() + 0.5, mound.getY() + 1.2, mound.getZ() + 2.5, mound.getX() + 0.5, mound.getY(), mound.getZ() + 0.5);
        context.waitTicks(40);
        context.takeScreenshot("glassed-crab-1-mound");
        if (!server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getBlockState(mound).is(VoidHeartBlocks.CRAB_MOUND)))
            throw new AssertionError("A mound should sleep beside a spectator");

        heal(server);
        server.runCommand("gamemode survival @a");
        look(server, mound.getX() + 0.5, mound.getY() + 0.2, mound.getZ() + 3.5, mound.getX() + 0.5, mound.getY(), mound.getZ() + 0.5);
        boolean shotWaking = false;
        int burst = -1;
        for (int tick = 0; tick < MOUND_TIMEOUT_TICKS; tick++)
        {
            context.waitTicks(1);
            var state = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getBlockState(mound));
            if (!shotWaking && state.is(VoidHeartBlocks.CRAB_MOUND) && state.getValue(CrabMoundBlock.WAKING))
            {
                context.waitTicks(WAKING_SHOT_TICKS);
                context.takeScreenshot("glassed-crab-2-waking");
                shotWaking = true;
            }
            if (!state.is(VoidHeartBlocks.CRAB_MOUND))
            {
                burst = tick;
                break;
            }
        }
        context.waitTicks(3);
        context.takeScreenshot("glassed-crab-3-burst");
        int crabs = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getEntitiesOfClass(CorruptedCrab.class, new AABB(mound).inflate(4)).size());
        server.runCommand("gamemode spectator @a");
        server.runCommand("kill @e[type=!player]");
        System.out.println("[GlassedWastes] mound burst after " + burst + " ticks into " + crabs + " crab");
        if (burst < 0)
            throw new AssertionError("A mound should burst within " + MOUND_TIMEOUT_TICKS + " ticks of a player coming near");
        if (crabs != 1)
            throw new AssertionError("A mound should burst into one crab, found " + crabs);
    }

    private static void checkDrops(TestServerContext server, DungeonAddress address)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var at = address.origin().offset(8, 8, 8);
            var bare = new ItemStack(Items.DIAMOND_PICKAXE);
            var shovel = new ItemStack(Items.DIAMOND_SHOVEL);
            var silk = new ItemStack(Items.DIAMOND_PICKAXE);
            silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
            var player = minecraft.getPlayerList().getPlayers().getFirst();

            for (var block : List.of(VoidHeartBlocks.SUN_SANDSTONE, VoidHeartBlocks.SUN_SANDSTONE_STAIRS, VoidHeartBlocks.SUN_SANDSTONE_SLAB, VoidHeartBlocks.SUN_SANDSTONE_WALL,
                    VoidHeartBlocks.SUN_SANDSTONE_BRICKS, VoidHeartBlocks.SUN_SANDSTONE_BRICK_STAIRS, VoidHeartBlocks.SUN_SANDSTONE_BRICK_SLAB,
                    VoidHeartBlocks.SUN_SANDSTONE_BRICK_WALL, VoidHeartBlocks.CUT_SUN_SANDSTONE, VoidHeartBlocks.CARVED_SUN_SANDSTONE, VoidHeartBlocks.GLASSED_SANDSTONE,
                    VoidHeartBlocks.SHADOWED_SANDSTONE, VoidHeartBlocks.TURQUOISE_TILE, VoidHeartBlocks.LAPIS_TILE, VoidHeartBlocks.FUSED_GLASS, VoidHeartBlocks.SHADOWED_GLASS))
                expectDrop(level, player, at, block.defaultBlockState(), bare, block);
            expectDrop(level, player, at, VoidHeartBlocks.VOID_SAND.defaultBlockState(), shovel, VoidHeartBlocks.VOID_SAND);
            expectDrop(level, player, at, VoidHeartBlocks.BRITTLE_GLASS.defaultBlockState(), bare, VoidHeartBlocks.FUSED_GLASS);
            expectDrop(level, player, at, VoidHeartBlocks.BRITTLE_GLASS.defaultBlockState(), ItemStack.EMPTY, VoidHeartBlocks.FUSED_GLASS);
            expectDrop(level, player, at, VoidHeartBlocks.SANDFALL_SOURCE.defaultBlockState(), bare, VoidHeartBlocks.SUN_SANDSTONE);
            expectDrop(level, player, at, VoidHeartBlocks.SANDFALL_SOURCE.defaultBlockState(), silk, VoidHeartBlocks.SANDFALL_SOURCE);
            expectDrop(level, player, at, VoidHeartBlocks.SINKING_SAND.defaultBlockState(), shovel, VoidHeartBlocks.VOID_SAND);
            if (!Block.getDrops(VoidHeartBlocks.CRAB_MOUND.defaultBlockState(), level, at, null, player, shovel).isEmpty())
                throw new AssertionError("A crab mound should drop nothing, it bursts");
        });
    }

    private static void expectDrop(ServerLevel level, ServerPlayer player, BlockPos at, BlockState state, ItemStack tool, Block expected)
    {
        var drops = Block.getDrops(state, level, at, null, player, tool);
        if (drops.stream().noneMatch(stack -> stack.is(expected.asItem())))
            throw new AssertionError(BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " broken with " + tool + " should drop " + BuiltInRegistries.BLOCK.getKey(expected) + ", got " + drops);
    }

    private static void place(TestServerContext server, double x, double y, double z)
    {
        server.runCommand("execute in voidheart:dungeons run tp @a " + x + " " + y + " " + z);
    }

    private static void look(TestServerContext server, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in voidheart:dungeons run tp @a " + x + " " + y + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }

    /**
     * Also clears the dungeon's mobs, which only load once the player is near and would otherwise kill a player standing still.
     */
    private static void heal(TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            player.removeAllEffects();
            player.setHealth(player.getMaxHealth());
            // Too hungry to heal, so health counts every hit
            player.getFoodData().setFoodLevel(HUNGRY_FOOD);
            player.getFoodData().setSaturation(0);
        });
    }

    private static String lastDamage(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var damage = minecraft.getPlayerList().getPlayers().getFirst().getLastDamageSource();
            return damage == null ? "none" : damage.typeHolder().unwrapKey().map(key -> key.identifier().toString()).orElse("unknown");
        });
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
    }

    /**
     * Inside each kind of room the dungeon holds, from its middle toward the far end, plus the entry and an overlook.
     */
    private static void shootRooms(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        server.runCommand("gamemode spectator @a");
        DungeonPlan plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        var name = "glassed-" + address.size().name().toLowerCase() + "-" + plan.blueprint().layout().name().toLowerCase();
        int[] entry = plan.entry();
        double centre = address.size().edge() / 2.0;
        look(server, origin.getX() + entry[0] + 0.5, origin.getY() + entry[1] + 1.6, origin.getZ() + entry[2] + 0.5, origin.getX() + centre, origin.getY() + entry[1] + 3,
                origin.getZ() + centre);
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(30);
        context.takeScreenshot(name + "-entry");

        var seen = new ArrayList<String>();
        for (var room : plan.rooms())
        {
            if (seen.contains(room.kind.name()))
                continue;
            seen.add(room.kind.name());
            boolean alongX = room.maxX() - room.minX() >= room.maxZ() - room.minZ();
            double cx = origin.getX() + (room.minX() + room.maxX()) / 2.0 + 0.5;
            double cz = origin.getZ() + (room.minZ() + room.maxZ()) / 2.0 + 0.5;
            double eye = origin.getY() + room.minY() + 2.6;
            look(server, cx, eye, cz, alongX ? origin.getX() + room.maxX() : cx, eye + 1.4, alongX ? cz : origin.getZ() + room.maxZ());
            context.waitTicks(10);
            waitForChunks.run();
            context.waitTicks(30);
            context.takeScreenshot(name + "-" + room.kind.name());
        }
        System.out.println("[GlassedWastes] " + name + " rooms: " + seen);

        var overlook = origin.offset(address.size().edge() * 3 / 4, address.size().edge() * 2 / 3, address.size().edge() * 3 / 4);
        look(server, overlook.getX(), overlook.getY(), overlook.getZ(), origin.getX() + centre / 2, origin.getY() + centre / 2, origin.getZ() + centre / 2);
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(30);
        context.takeScreenshot(name + "-overview");
    }
}
