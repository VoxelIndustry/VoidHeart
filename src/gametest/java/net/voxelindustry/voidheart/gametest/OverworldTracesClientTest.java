package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.voxelindustry.voidheart.client.render.AnchorGlintRender;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import net.voxelindustry.voidheart.common.ley.anchor.LeyAnchorState;
import net.voxelindustry.voidheart.common.ley.anchor.OldAnchor;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.ley.anchor.OldAnchors;
import net.voxelindustry.voidheart.common.ley.trace.LeyMenhirPlan;
import net.voxelindustry.voidheart.common.ley.trace.LeyMenhirs;
import net.voxelindustry.voidheart.common.world.overworld.RuinOfferingProcessor;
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
    /** Visits are counted once a second or so, so this is long enough for one to have been. */
    private static final int DISCOVERY_SETTLE = 60;
    private static final int OFFERING_PILLARS = 32;
    /** A floor laid in the sky, clear of the land and anything on it. */
    private static final int FLOOR_Y = 250;
    private static final java.util.Set<String> OFFERINGS = java.util.Set.of("voidheart:ender_shard", "voidheart:obsidian_shard", "minecraft:ender_pearl",
            "voidheart:void_pearl", "voidheart:knowledge_tablet");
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
            // All tests share one client, so whatever this one changes goes back as it was, whether it passes or not
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft ->
                {
                    minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                    if (!minecraft.gui.hud.isHidden())
                        minecraft.gui.hud.toggle();
                });

                ruins(context, world);
                anchor(context, world);
                menhirs(context, world);
                wholeStones(server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void ruins(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        // Not discovered before setting foot in one, so the visit is what grants it
        context.waitTicks(DISCOVERY_SETTLE);
        expect(!server.computeOnServer(minecraft -> knowledge(minecraft).getDiscovered().contains(id("overworld_ruin"))),
                "A voidstone ruin was discovered before visiting one");
        expectOfferingsOnEmptyPillars(server);

        BlockPos ritual = null;
        for (var structure : List.of("ruined_ritual", "monolith_circle"))
        {
            var box = server.computeOnServer(minecraft -> generate(minecraft, structure));
            expect(box != null, "No " + structure + " within 100 chunks");
            var held = server.computeOnServer(minecraft -> offerings(minecraft, box));
            System.out.println("[OverworldTraces] " + structure + " at " + box.getCenter().toShortString() + " holds " + held);
            if (ritual == null)
                ritual = box.getCenter();
        }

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

        // Waking an anchor takes its research
        server.runOnServer(minecraft ->
        {
            var anchors = OldAnchors.get(minecraft.overworld()).orElseThrow();
            if (!anchors.isActive(chosen))
            {
                Knowledge.of(minecraft, player(minecraft).getUUID()).grant(OldAnchors.AWAKENING_RESEARCH);
                anchors.use(player(minecraft), chosenLower);
            }
            expect(anchors.isActive(chosen), "The Old Anchor " + chosen.name() + " did not wake");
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
                // A stone missing from the line leaves the one before it to frame the next
                if (foot == null)
                    continue;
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
        expect(lineFrom != null, "No two stones raised on one line to look along");
        // From behind one stone along the line, toward the next on it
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
            if (state.is(VoidHeartBlocks.LEY_MENHIR) && state.getValue(RotatedPillarBlock.AXIS).isVertical()
                && !level.getBlockState(pos.below()).is(VoidHeartBlocks.LEY_MENHIR))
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

    /**
     * Runs the offering processor over a row of empty pillars and one a template furnished: about half the empty ones get an item from the
     * offering table, whatever an empty saved stack says, and the furnished one keeps its own.
     */
    private static void expectOfferingsOnEmptyPillars(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server)
    {
        String problem = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            var pillar = VoidHeartBlocks.VOID_PILLAR.defaultBlockState();
            var infos = new ArrayList<StructureTemplate.StructureBlockInfo>();
            for (int i = 0; i < OFFERING_PILLARS; i++)
            {
                var nbt = new net.minecraft.nbt.CompoundTag();
                nbt.putString("id", "voidheart:void_pillar");
                // Half saved the way a structure block saves an empty pillar
                if (i % 2 == 1)
                    nbt.put("stack", ItemStack.OPTIONAL_CODEC.encodeStart(ops, ItemStack.EMPTY).getOrThrow());
                infos.add(new StructureTemplate.StructureBlockInfo(new BlockPos(i * 3, 100, 0), pillar, nbt));
            }
            var furnished = new net.minecraft.nbt.CompoundTag();
            furnished.putString("id", "voidheart:void_pillar");
            furnished.put("stack", ItemStack.CODEC.encodeStart(ops, new ItemStack(VoidHeartBlocks.VOID_LAMP)).getOrThrow());
            infos.add(new StructureTemplate.StructureBlockInfo(new BlockPos(0, 100, 9), pillar, furnished));

            var processed = RuinOfferingProcessor.INSTANCE.finalizeProcessing(level, BlockPos.ZERO, BlockPos.ZERO, infos, infos, new StructurePlaceSettings());
            int filled = 0;
            for (int i = 0; i < OFFERING_PILLARS; i++)
            {
                var stack = stackOf(processed.get(i), ops);
                if (stack.isEmpty())
                    continue;
                filled++;
                var item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                if (!OFFERINGS.contains(item))
                    return "An empty pillar was given " + item + ", which is not an offering";
            }
            var kept = stackOf(processed.get(OFFERING_PILLARS), ops);
            if (!kept.is(VoidHeartBlocks.VOID_LAMP.asItem()))
                return "A furnished pillar lost its void lamp for " + kept;
            System.out.println("[OverworldTraces] offerings on " + filled + " of " + OFFERING_PILLARS + " empty pillars");
            return filled < OFFERING_PILLARS / 5 || filled > OFFERING_PILLARS * 4 / 5 ? "Offerings on " + filled + " of " + OFFERING_PILLARS + " empty pillars, not about half" : null;
        });
        expect(problem == null, problem);
    }

    private static ItemStack stackOf(StructureTemplate.StructureBlockInfo info, net.minecraft.resources.RegistryOps<net.minecraft.nbt.Tag> ops)
    {
        var tag = info.nbt() == null ? null : info.nbt().get("stack");
        return tag == null ? ItemStack.EMPTY : ItemStack.OPTIONAL_CODEC.parse(ops, tag).result().orElse(ItemStack.EMPTY);
    }

    /**
     * On a level grass floor high in the air, with nothing in the way: a standing stone rises its whole planned height, and a fallen one
     * lays its whole piece along its fall, even over the ground its own stump seared.
     */
    private static void wholeStones(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server)
    {
        String problem = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var spawn = player(minecraft).blockPosition();
            int baseX = ((spawn.getX() >> 4) + 40) << 4;
            int baseZ = (spawn.getZ() >> 4) << 4;
            level.getChunk(baseX >> 4, baseZ >> 4);
            for (var pos : BlockPos.betweenClosed(baseX, FLOOR_Y, baseZ, baseX + 15, FLOOR_Y, baseZ + 15))
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);

            var standing = new LeyMenhirPlan.Menhir(baseX + 8, baseZ + 4, LeyMenhirPlan.MAX_HEIGHT, null, 0, 1L);
            // A seed whose seared patch takes the first column the fallen piece lies on
            long seed = 0;
            LeyMenhirPlan.Menhir fallen = null;
            while (fallen == null)
            {
                var candidate = new LeyMenhirPlan.Menhir(baseX + 4, baseZ + 11, 1, net.minecraft.core.Direction.EAST, LeyMenhirPlan.MAX_FALLEN, seed++);
                if (LeyMenhirPlan.searedPatch(candidate).stream().anyMatch(cell -> cell[0] == candidate.x() + 1 && cell[1] == candidate.z()))
                    fallen = candidate;
            }
            LeyMenhirs.raise(level, standing);
            LeyMenhirs.raise(level, fallen);

            var stone = VoidHeartBlocks.LEY_MENHIR;
            for (int y = 1; y <= LeyMenhirPlan.MAX_HEIGHT; y++)
            {
                var state = level.getBlockState(new BlockPos(standing.x(), FLOOR_Y + y, standing.z()));
                if (!state.is(stone) || !state.getValue(RotatedPillarBlock.AXIS).isVertical())
                    return "The standing stone stops at " + (y - 1) + " of " + LeyMenhirPlan.MAX_HEIGHT + " blocks";
            }
            if (!level.getBlockState(new BlockPos(standing.x(), FLOOR_Y + LeyMenhirPlan.MAX_HEIGHT + 1, standing.z())).isAir())
                return "The standing stone rises past its planned height";
            if (!level.getBlockState(new BlockPos(fallen.x(), FLOOR_Y + 1, fallen.z())).is(stone))
                return "The fallen stone left no stump";
            if (!level.getBlockState(new BlockPos(fallen.x() + 1, FLOOR_Y, fallen.z())).is(VoidHeartBlocks.LEY_SEARED_SOIL))
                return "The ground under the fallen piece's first block was not seared, so the case is not tested";
            for (int i = 1; i <= fallen.fallen(); i++)
            {
                var state = level.getBlockState(new BlockPos(fallen.x() + i, FLOOR_Y + 1, fallen.z()));
                if (!state.is(stone) || state.getValue(RotatedPillarBlock.AXIS) != net.minecraft.core.Direction.Axis.X)
                    return "The fallen piece stops at " + (i - 1) + " of " + fallen.fallen() + " blocks lying east";
            }
            if (level.getBlockState(new BlockPos(fallen.x() + fallen.fallen() + 1, FLOOR_Y + 1, fallen.z())).is(stone))
                return "The fallen piece runs past its planned length";
            return null;
        });
        expect(problem == null, problem);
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
