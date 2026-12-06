package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.voxelindustry.voidheart.client.render.AnchorGlintRender;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import net.voxelindustry.voidheart.common.ley.anchor.LeyAnchorState;
import net.voxelindustry.voidheart.common.ley.anchor.OldAnchor;
import net.voxelindustry.voidheart.common.ley.anchor.OldAnchors;
import net.voxelindustry.voidheart.common.ley.trace.LeyMenhirPlan;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * In a generated overworld: ruins leave offerings on their pillars and count as a discovery once stood in; an Old Anchor stands on its
 * plaza and, awake, glints over the land from afar; ley lines carry standing stones on seared ground, lined up toward the next node.
 */
public class OverworldTracesClientTest implements FabricClientGameTest
{
    private static final int LINES_CHECKED = 2;
    private static final int STONE_WAIT = 40;
    private static final int GLINT_DISTANCE = 110;
    private static final int ANCHORS_TRIED = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("traces"))
                .create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            ruins(context, world);
            anchor(context, world);
            menhirs(context, world);

            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static void ruins(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        int offerings = 0;
        BlockPos ritual = null;
        for (var structure : List.of("ruined_ritual", "monolith_circle"))
        {
            var box = server.computeOnServer(minecraft -> generate(minecraft, structure));
            expect(box != null, "No " + structure + " within 100 chunks");
            var held = server.computeOnServer(minecraft -> offerings(minecraft, box));
            System.out.println("[OverworldTraces] " + structure + " at " + box.getCenter().toShortString() + " holds " + held);
            offerings += held.size();
            if (ritual == null)
                ritual = box.getCenter();
        }
        expect(offerings > 0, "No ruin pillar holds an offering");

        // Standing in the ritual is a discovery
        var feet = ritual;
        var standing = server.computeOnServer(minecraft -> minecraft.overworld().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet));
        server.runCommand("tp @a " + (standing.getX() + 0.5) + " " + standing.getY() + " " + (standing.getZ() + 0.5));
        waitFor(context, server, 100, "standing in a ruin was not discovered",
                minecraft -> knowledge(minecraft).getDiscovered().contains(id("overworld_ruin")));

        look(context, world, standing, 9, 6, "overworld-traces-ritual");
    }

    /**
     * Generates the nearest such ruin whole, and returns its bounds.
     */
    private static BoundingBox generate(MinecraftServer minecraft, String structure)
    {
        var level = minecraft.overworld();
        var holder = minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, id(structure)));
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), player(minecraft).blockPosition(), 100, false);
        if (found == null)
            return null;
        var pos = found.getFirst();
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                level.getChunk((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz);
        var start = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4).getStartForStructure(holder.value());
        return start == null || !start.isValid() ? null : start.getBoundingBox();
    }

    private static List<String> offerings(MinecraftServer minecraft, BoundingBox box)
    {
        var level = minecraft.overworld();
        var held = new ArrayList<String>();
        for (var pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
        {
            if (level.getBlockEntity(pos) instanceof VoidPillarTile pillar)
                held.add(pillar.getStack().isEmpty() ? "empty" : pillar.getStack().toString());
        }
        held.removeIf("empty"::equals);
        return held;
    }

    private static void anchor(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        var nearest = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var spawn = player(minecraft).blockPosition();
            var anchors = OldAnchors.get(level).orElseThrow();
            return anchors.network().anchorsWithin(spawn.getX() - 1500, spawn.getZ() - 1500, spawn.getX() + 1500, spawn.getZ() + 1500).stream()
                    .sorted(Comparator.comparingDouble(found -> Math.hypot(found.x() - spawn.getX(), found.z() - spawn.getZ())))
                    .limit(ANCHORS_TRIED)
                    .toList();
        });
        expect(!nearest.isEmpty(), "No Old Anchor within 1500 blocks");

        // Anchors standing in a village or on water keep the ground they have, so the first on open land shows its plaza
        OldAnchor anchor = null;
        BlockPos lower = null;
        for (var tried : nearest)
        {
            server.runCommand("tp @a " + (tried.x() + 0.5) + " 200 " + (tried.z() + 0.5));
            waitFor(context, server, 400, "the Old Anchor at " + tried.x() + ", " + tried.z() + " was never built",
                    minecraft -> LeyAnchorState.get(minecraft.overworld()).placedY(tried.nodeId()).isPresent());
            int y = server.computeOnServer(minecraft -> LeyAnchorState.get(minecraft.overworld()).placedY(tried.nodeId()).getAsInt());
            var at = new BlockPos(tried.x(), y, tried.z());
            int paved = server.computeOnServer(minecraft -> paved(minecraft, at));
            System.out.println("[OverworldTraces] Old Anchor " + tried.name() + " at " + at.toShortString() + " stands on " + paved + " paving stones, "
                               + server.computeOnServer(minecraft -> surroundings(minecraft, at)));
            if (paved >= 12)
            {
                anchor = tried;
                lower = at;
                break;
            }
        }
        expect(anchor != null, "None of the " + nearest.size() + " nearest Old Anchors stands on a plaza");
        look(context, world, lower, 6, 5, "overworld-traces-plaza");
        int lowerY = lower.getY();
        var chosen = anchor;
        var chosenLower = lower;

        server.runOnServer(minecraft ->
        {
            var anchors = OldAnchors.get(minecraft.overworld()).orElseThrow();
            if (!anchors.isActive(chosen))
                anchors.use(player(minecraft), chosenLower);
        });

        // From well away, by day and by night, a few frames apart to catch a flare
        server.runCommand("tp @a " + (chosen.x() + GLINT_DISTANCE + 0.5) + " " + (lowerY + 30) + " " + (chosen.z() + 0.5)
                          + " facing " + (chosen.x() + 0.5) + " " + (lowerY + 2.4) + " " + (chosen.z() + 0.5));
        waitForClient(context, 200, "the client never heard of the awake anchor's glint",
                client -> AnchorGlintRender.glints().stream().anyMatch(glint -> glint.x() == chosen.x() && glint.z() == chosen.z()));
        world.getConnection().waitForChunksRender();
        for (var time : List.of("noon", "midnight"))
        {
            freezeTime(server, time);
            for (int frame = 0; frame < 4; frame++)
            {
                context.waitTicks(12);
                context.takeScreenshot("overworld-traces-glint-" + time + "-" + frame);
            }
        }
        freezeTime(server, "noon");
    }

    /**
     * What the anchor and the ground two blocks off on each side stand on, to tell why a plaza was not laid.
     */
    private static String surroundings(MinecraftServer minecraft, BlockPos lower)
    {
        var level = minecraft.overworld();
        var described = new StringBuilder("under it " + level.getBlockState(lower.below()).getBlock().getDescriptionId());
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
        {
            var column = lower.relative(side, 2);
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            described.append(", ").append(side).append(" top ").append(top).append(" ")
                    .append(level.getBlockState(new BlockPos(column.getX(), top - 1, column.getZ())).getBlock().getDescriptionId());
        }
        return described.toString();
    }

    private static int paved(MinecraftServer minecraft, BlockPos lower)
    {
        var level = minecraft.overworld();
        int paved = 0;
        for (var pos : BlockPos.betweenClosed(lower.getX() - 4, lower.getY() - 3, lower.getZ() - 4, lower.getX() + 4, lower.getY() + 1, lower.getZ() + 4))
        {
            var state = level.getBlockState(pos);
            if (state.is(VoidHeartBlocks.VOIDSTONE_POLISHED) || state.is(VoidHeartBlocks.VOIDSTONE_BRICKS) || state.is(VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED)
                || state.is(VoidHeartBlocks.VOIDSTONE))
                paved++;
        }
        return paved;
    }

    private static void menhirs(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        // The stones of the lines nearest the spawn, each line's in order along it
        var lines = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var spawn = player(minecraft).blockPosition();
            var lattice = LeyLattice.get(level).orElseThrow();
            var edges = new ArrayList<List<LeyMenhirPlan.Menhir>>();
            for (var region : lattice.regionsAround(spawn.getX(), spawn.getZ(), 600, true))
                for (var edge : region.edges())
                    if (LeyMenhirPlan.along(edge).size() >= 3 && edges.stream().noneMatch(seen -> seen.equals(LeyMenhirPlan.along(edge))))
                        edges.add(LeyMenhirPlan.along(edge));
            edges.sort(Comparator.comparingDouble(line -> line.stream().mapToDouble(menhir -> Math.hypot(menhir.x() - spawn.getX(), menhir.z() - spawn.getZ())).min().orElse(0)));
            return List.copyOf(edges.subList(0, Math.min(LINES_CHECKED, edges.size())));
        });
        expect(lines.size() == LINES_CHECKED, "Only " + lines.size() + " ley lines with stones near the spawn");

        int planned = 0;
        int raisedCount = 0;
        BlockPos best = null;
        int bestSeared = -1;
        BlockPos lineFrom = null;
        BlockPos lineTo = null;
        for (var line : lines)
        {
            BlockPos previous = null;
            for (var menhir : line)
            {
                planned++;
                server.runOnServer(minecraft -> minecraft.overworld().getChunk(menhir.x() >> 4, menhir.z() >> 4));
                // The server raises them a tick after the chunk is new, and may trail the client
                for (int wait = 0; wait < STONE_WAIT && server.computeOnServer(minecraft -> raisedAt(minecraft, menhir)) == null; wait += 5)
                    context.waitTicks(5);
                var foot = server.computeOnServer(minecraft -> raisedAt(minecraft, menhir));
                int seared = foot == null ? 0 : server.computeOnServer(minecraft -> seared(minecraft, foot));
                System.out.println("[OverworldTraces] ley stone at " + menhir.x() + ", " + menhir.z()
                                   + (foot == null ? " not raised, ground " + server.computeOnServer(minecraft -> groundAt(minecraft, menhir))
                                                   : " raised on " + foot.toShortString() + " with " + seared + " seared blocks"));
                if (foot == null)
                {
                    previous = null;
                    continue;
                }
                raisedCount++;
                if (seared > bestSeared)
                {
                    best = foot;
                    bestSeared = seared;
                }
                if (previous != null && lineFrom == null)
                {
                    lineFrom = previous;
                    lineTo = foot;
                }
                previous = foot;
            }
        }
        expect(raisedCount * 2 >= planned, "Only " + raisedCount + " of " + planned + " ley stones were raised");
        expect(bestSeared > 0, "No ley stone stands on seared ground");

        look(context, world, best, 4, 3, "overworld-traces-menhir");
        // From behind one stone along the line, toward the next on it
        if (lineFrom != null)
        {
            double dx = lineTo.getX() - lineFrom.getX();
            double dz = lineTo.getZ() - lineFrom.getZ();
            double length = Math.hypot(dx, dz);
            double x = lineFrom.getX() + 0.5 - dx / length * 10;
            double z = lineFrom.getZ() + 0.5 - dz / length * 10;
            server.runCommand("tp @a " + x + " " + (lineFrom.getY() + 12) + " " + z
                              + " facing " + (lineTo.getX() + 0.5) + " " + (lineTo.getY() + 1) + " " + (lineTo.getZ() + 0.5));
            context.waitTicks(20);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("overworld-traces-menhir-line");
        }
    }

    /**
     * The ground under the stone, if it stands or lies there.
     */
    private static BlockPos raisedAt(MinecraftServer minecraft, LeyMenhirPlan.Menhir menhir)
    {
        var level = minecraft.overworld();
        // Nothing holds the chunk loaded, and an unloaded column's height is the world's floor
        level.getChunk(menhir.x() >> 4, menhir.z() >> 4);
        // Heightmaps leave the stone out, so it stands above the column's top
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, menhir.x(), menhir.z());
        for (int y = top + LeyMenhirPlan.MAX_HEIGHT; y > top - 6; y--)
        {
            var pos = new BlockPos(menhir.x(), y, menhir.z());
            var state = level.getBlockState(pos);
            if (state.is(VoidHeartBlocks.VOIDSTONE_WEATHERED_PILLAR) && state.getValue(RotatedPillarBlock.AXIS).isVertical()
                && !level.getBlockState(pos.below()).is(VoidHeartBlocks.VOIDSTONE_WEATHERED_PILLAR))
                return pos.below();
        }
        return null;
    }

    /**
     * What the stone's column tops out with, to tell why it was not raised.
     */
    private static String groundAt(MinecraftServer minecraft, LeyMenhirPlan.Menhir menhir)
    {
        var level = minecraft.overworld();
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, menhir.x(), menhir.z());
        var column = new StringBuilder();
        for (int y = top + 3; y >= top - 2; y--)
            column.append(y).append('=').append(level.getBlockState(new BlockPos(menhir.x(), y, menhir.z())).getBlock().getDescriptionId().replace("block.", "")).append(' ');
        return column + "in " + level.getBiome(new BlockPos(menhir.x(), top, menhir.z())).getRegisteredName()
               + ", loaded " + level.hasChunk(menhir.x() >> 4, menhir.z() >> 4);
    }

    private static int seared(MinecraftServer minecraft, BlockPos foot)
    {
        var level = minecraft.overworld();
        int seared = 0;
        for (var pos : BlockPos.betweenClosed(foot.offset(-3, -2, -3), foot.offset(3, 2, 3)))
        {
            var state = level.getBlockState(pos);
            if (state.is(VoidHeartBlocks.LEY_SEARED_SOIL) || state.is(VoidHeartBlocks.LEY_SEARED_STONE) || state.is(VoidHeartBlocks.LEY_SEARED_SAND))
                seared++;
        }
        return seared;
    }

    private static void look(ClientGameTestContext context, TestSingleplayerContext world, BlockPos target, int distance, int rise, String screenshot)
    {
        world.getServer().runCommand("tp @a " + (target.getX() + distance + 0.5) + " " + (target.getY() + rise) + " " + (target.getZ() + distance * 0.6 + 0.5)
                                     + " facing " + (target.getX() + 0.5) + " " + (target.getY() + 1) + " " + (target.getZ() + 0.5));
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
        context.takeScreenshot(screenshot);
    }
}
