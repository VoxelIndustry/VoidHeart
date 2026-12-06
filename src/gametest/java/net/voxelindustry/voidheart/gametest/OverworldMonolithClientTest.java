package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.overworld.MonolithRuin;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Broken monoliths stand on real ground in a generated overworld, never on a canopy, in water or under the sea, and are
 * rarer than one a chunk in thirty. Circles and rituals still generate, scattered rather than on a near grid.
 */
public class OverworldMonolithClientTest implements FabricClientGameTest
{
    private static final int RADIUS_CHUNKS = 16;
    /** Land round a ruin may rise this far over its floor, a step or two of the terrain, not a wall. */
    private static final int MAX_WALL = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("monoliths"))
                .create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode spectator @a");
            // All tests share one client, so whatever this one changes goes back as it was, whether it passes or not
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                inspect(context, world);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void inspect(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

        var found = server.computeOnServer(OverworldMonolithClientTest::survey);
        int chunks = (2 * RADIUS_CHUNKS) * (2 * RADIUS_CHUNKS);
        System.out.println("[OverworldMonolith] " + found.standing.size() + " monoliths in " + chunks + " chunks, "
                           + found.misplaced.size() + " misplaced, " + found.kinds + ", at " + found.standing);
        expect(found.misplaced.isEmpty(), "Monoliths stand on canopies, logs, fluids or loose ground: " + found.misplaced);
        expect(!found.standing.isEmpty(), "No monolith generated in " + chunks + " chunks");
        expect(found.standing.size() * 30 < chunks, found.standing.size() + " monoliths in " + chunks + " chunks, as common as before");

        expectScattered(server, "monolith_circle");
        expectScattered(server, "ruined_ritual");

        // Deserts, badlands, mountain slopes and hills hold ruins too now
        var drier = server.computeOnServer(OverworldMonolithClientTest::ruinInNewBiome);
        System.out.println("[OverworldMonolith] ruin in a newly allowed biome: " + drier);
        expect(drier != null, "No circle or ritual generated in a desert, badlands, slope or hill near the spawn");

        // Ruins stand on level land, never in a notch cut into a slope
        for (var structure : List.of("monolith_circle", "ruined_ritual"))
        {
            var walls = server.computeOnServer(minecraft -> notches(minecraft, structure));
            System.out.println("[OverworldMonolith] land over the floor round the nearest " + structure + "s: " + walls);
            expect(walls.stream().allMatch(wall -> wall <= MAX_WALL), "A " + structure + " sits in a notch: " + walls);
        }

        context.runOnClient(minecraft ->
        {
            if (!minecraft.gui.hud.isHidden())
                minecraft.gui.hud.toggle();
        });
        // Low, under any canopy, to see what each column stands on
        for (int i = 0; i < Math.min(5, found.standing.size()); i++)
            look(context, world, found.standing.get(i), 5, 1, "overworld-monolith-" + i);
        look(context, world, locate(server, "monolith_circle"), 12, 9, "overworld-monolith-circle");
        look(context, world, locate(server, "ruined_ritual"), 12, 9, "overworld-ruined-ritual");
        var drierFoot = server.computeOnServer(minecraft ->
        {
            // An unloaded column's height is the world's floor
            minecraft.overworld().getChunk(drier.pos().getX() >> 4, drier.pos().getZ() >> 4);
            return minecraft.overworld().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, drier.pos());
        });
        look(context, world, drierFoot, 12, 9, "overworld-ruin-" + drier.biome().replace(':', '-'));
    }

    private record Survey(List<BlockPos> standing, List<String> misplaced, java.util.Map<String, Integer> kinds)
    {
    }

    private record Found(String structure, BlockPos pos, String biome)
    {
    }

    /**
     * For the ruins of a kind starting in the cells round the spawn, how far the land just outside each rises over its floor.
     */
    private static List<Integer> notches(MinecraftServer minecraft, String set)
    {
        var level = minecraft.overworld();
        var placement = (RandomSpreadStructurePlacement) minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, id(set))).value().placement();
        var structure = minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, id(set))).value();
        var spawn = player(minecraft).blockPosition();
        int cellX = Math.floorDiv(spawn.getX() >> 4, placement.spacing());
        int cellZ = Math.floorDiv(spawn.getZ() >> 4, placement.spacing());
        var walls = new ArrayList<Integer>();
        for (int dx = -2; dx <= 2; dx++)
        {
            for (int dz = -2; dz <= 2; dz++)
            {
                var start = placement.getPotentialStructureChunk(level.getSeed(), (cellX + dx) * placement.spacing(), (cellZ + dz) * placement.spacing());
                for (int ox = -2; ox <= 2; ox++)
                    for (int oz = -2; oz <= 2; oz++)
                        level.getChunk(start.x() + ox, start.z() + oz);
                var generated = level.getChunk(start.x(), start.z()).getStartForStructure(structure);
                if (generated == null || !generated.isValid())
                    continue;
                // The start's own box is padded for terrain adaptation, the piece's is the ruin itself
                var box = generated.getPieces().getFirst().getBoundingBox();
                int highest = Integer.MIN_VALUE;
                String tallest = "";
                for (int x = box.minX() - 2; x <= box.maxX() + 2; x++)
                {
                    for (int z = box.minZ() - 2; z <= box.maxZ() + 2; z++)
                    {
                        if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ())
                            continue;
                        // The ground itself, under any tree standing there, whose leaves the heightmap may still count
                        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                        while (level.getBlockState(new BlockPos(x, top - 1, z)).is(BlockTags.LOGS)
                               || level.getBlockState(new BlockPos(x, top - 1, z)).is(BlockTags.LEAVES))
                            top--;
                        if (top > highest)
                            tallest = level.getBlockState(new BlockPos(x, top - 1, z)).getBlock().getDescriptionId() + " at " + x + ", " + (top - 1) + ", " + z;
                        highest = Math.max(highest, top);
                    }
                }
                if (highest - (box.minY() + 1) > MAX_WALL)
                    System.out.println("[OverworldMonolith] " + set + " floor " + (box.minY() + 1) + " box " + box + ", tallest " + tallest);
                walls.add(highest - (box.minY() + 1));
            }
        }
        return walls;
    }

    /**
     * The nearest circle or ritual whose start falls in a biome the ruins tag only just took in, generated.
     */
    private static Found ruinInNewBiome(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        var biomes = generator.getBiomeSource().createUncachedResolver(randomState);
        var spawn = player(minecraft).blockPosition();
        for (int ring = 0; ring <= 12; ring++)
        {
            for (var set : List.of("ruined_ritual", "monolith_circle"))
            {
                var placement = (RandomSpreadStructurePlacement) minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                        .getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, id(set))).value().placement();
                var structure = minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, id(set))).value();
                int cellX = Math.floorDiv(spawn.getX() >> 4, placement.spacing());
                int cellZ = Math.floorDiv(spawn.getZ() >> 4, placement.spacing());
                for (int dx = -ring; dx <= ring; dx++)
                {
                    for (int dz = -ring; dz <= ring; dz++)
                    {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                            continue;
                        var start = placement.getPotentialStructureChunk(level.getSeed(), (cellX + dx) * placement.spacing(), (cellZ + dz) * placement.spacing());
                        int x = start.getMiddleBlockX();
                        int z = start.getMiddleBlockZ();
                        int y = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                        var biome = biomes.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x), net.minecraft.core.QuartPos.fromBlock(y),
                                net.minecraft.core.QuartPos.fromBlock(z));
                        if (!biome.is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags.IS_DESERT)
                            && !biome.is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags.IS_BADLANDS)
                            && !biome.is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags.IS_MOUNTAIN_SLOPE)
                            && !biome.is(net.minecraft.tags.BiomeTags.IS_HILL))
                            continue;
                        for (int ox = -2; ox <= 2; ox++)
                            for (int oz = -2; oz <= 2; oz++)
                                level.getChunk(start.x() + ox, start.z() + oz);
                        var generated = level.getChunk(start.x(), start.z()).getStartForStructure(structure);
                        if (generated != null && generated.isValid())
                            return new Found(set, generated.getBoundingBox().getCenter(), biome.getRegisteredName());
                    }
                }
            }
        }
        return null;
    }

    /**
     * Generates the chunks round the spawn and finds each column's foot, skipping those built into ruins.
     */
    private static Survey survey(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var spawn = player(minecraft).blockPosition();
        var standing = new ArrayList<BlockPos>();
        var misplaced = new ArrayList<String>();
        var kinds = new java.util.TreeMap<String, Integer>();
        int cx = spawn.getX() >> 4;
        int cz = spawn.getZ() >> 4;
        for (int x = cx - RADIUS_CHUNKS; x < cx + RADIUS_CHUNKS; x++)
            for (int z = cz - RADIUS_CHUNKS; z < cz + RADIUS_CHUNKS; z++)
            {
                var chunk = level.getChunk(x, z);
                for (int bx = 0; bx < 16; bx++)
                    for (int bz = 0; bz < 16; bz++)
                    {
                        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz);
                        for (int y = top; y > top - 12; y--)
                        {
                            var pos = new BlockPos((x << 4) + bx, y, (z << 4) + bz);
                            var state = level.getBlockState(pos);
                            if (!state.is(VoidHeartBlocks.VOID_MONOLITH) || state.getValue(StateProperties.DOWN))
                                continue;
                            var below = level.getBlockState(pos.below());
                            if (below.getBlock().getDescriptionId().contains("voidstone") || below.is(VoidHeartBlocks.VOID_PILLAR) || below.is(Blocks.OBSIDIAN))
                                break;
                            if (below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS) || !below.getFluidState().isEmpty()
                                || !below.isFaceSturdy(level, pos.below(), Direction.UP))
                                misplaced.add(pos.toShortString() + " on " + below.getBlock().getDescriptionId());
                            // A toppled monolith's fallen pieces stand on the ground as feet of their own, count each ruin once
                            else if (standing.stream().noneMatch(other -> sameRuin(level, other, pos)))
                            {
                                standing.add(pos);
                                kinds.merge(kindOf(level, pos), 1, Integer::sum);
                            }
                            break;
                        }
                    }
            }
        return new Survey(standing, misplaced, kinds);
    }

    private static final int RUIN_REACH = MonolithRuin.MAX_FALLEN + 2;

    private static boolean isLone(net.minecraft.world.level.block.state.BlockState state)
    {
        return state.is(VoidHeartBlocks.VOID_MONOLITH) && !state.getValue(StateProperties.UP) && !state.getValue(StateProperties.DOWN);
    }

    /**
     * Two feet near each other where one is a lone block, as a fallen piece always is. Two whole columns side by side stay two ruins.
     */
    private static boolean sameRuin(net.minecraft.server.level.ServerLevel level, BlockPos a, BlockPos b)
    {
        return (isLone(level.getBlockState(a)) || isLone(level.getBlockState(b)))
               && Math.abs(a.getX() - b.getX()) <= RUIN_REACH && Math.abs(a.getZ() - b.getZ()) <= RUIN_REACH && Math.abs(a.getY() - b.getY()) <= 2;
    }

    /**
     * Toppled when the foot itself is a lone monolith block, touching nothing above or below, or another lone block lies beside it. Only a
     * toppled ruin leaves any: its stump may be a single block, its fallen piece always is, and every other column is taller than a block
     * or runs on underground. A fall cut short to one piece beside a two-block stump still counts. Buried when the ground round it stands
     * above its foot. Only logged, the survey asserts nothing on it.
     */
    private static String kindOf(net.minecraft.server.level.ServerLevel level, BlockPos foot)
    {
        if (isLone(level.getBlockState(foot)))
            return "toppled";
        for (var pos : BlockPos.betweenClosed(foot.offset(-RUIN_REACH, -2, -RUIN_REACH), foot.offset(RUIN_REACH, 2, RUIN_REACH)))
        {
            if ((pos.getX() != foot.getX() || pos.getZ() != foot.getZ()) && isLone(level.getBlockState(pos)))
                return "toppled";
        }
        int above = 0;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            var next = foot.relative(side, 2);
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, next.getX(), next.getZ()) > foot.getY())
                above++;
        }
        return above >= 3 ? "buried" : "standing";
    }

    /**
     * Where a structure set may start in each of a hundred cells must wander by more than half a cell, not huddle in a corner of it.
     */
    private static void expectScattered(TestServerContext server, String set)
    {
        String spread = server.computeOnServer(minecraft ->
        {
            var placement = (RandomSpreadStructurePlacement) minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                    .getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, id(set))).value().placement();
            long seed = minecraft.overworld().getSeed();
            int min = Integer.MAX_VALUE;
            int max = Integer.MIN_VALUE;
            for (int cellX = 0; cellX < 10; cellX++)
                for (int cellZ = 0; cellZ < 10; cellZ++)
                {
                    var start = placement.getPotentialStructureChunk(seed, cellX * placement.spacing(), cellZ * placement.spacing());
                    int offset = start.x() - cellX * placement.spacing();
                    min = Math.min(min, offset);
                    max = Math.max(max, offset);
                }
            return max - min > placement.spacing() / 2 ? null : set + " starts only wander " + (max - min) + " chunks in cells of " + placement.spacing();
        });
        expect(spread == null, spread);
    }

    private static BlockPos locate(TestServerContext server, String structure)
    {
        var found = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var holder = minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, id(structure)));
            var pair = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), player(minecraft).blockPosition(), 100, false);
            if (pair == null)
                return null;
            var pos = pair.getFirst();
            level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
            return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
        });
        expect(found != null, "No " + structure + " within 100 chunks");
        System.out.println("[OverworldMonolith] nearest " + structure + " at " + found.toShortString());
        return found;
    }

    private static void look(ClientGameTestContext context, TestSingleplayerContext world, BlockPos target, int distance, int rise, String screenshot)
    {
        world.getServer().runCommand("tp @a " + (target.getX() + distance + 0.5) + " " + (target.getY() + rise) + " " + (target.getZ() + distance + 0.5)
                                     + " facing " + (target.getX() + 0.5) + " " + (target.getY() + 1) + " " + (target.getZ() + 0.5));
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
        context.takeScreenshot(screenshot);
    }
}
