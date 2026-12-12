package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachGrowth;
import net.voxelindustry.voidheart.common.invasion.BreachRefit;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.BreachWaters;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.FleshBlocks;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.RaftFront;
import net.voxelindustry.voidheart.common.invasion.RibPlan;
import net.voxelindustry.voidheart.common.invasion.Tentacle;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A breach on a real node over deep ocean: it forms on a raft heart tethered to the sea floor, each rib's mound rides a tether, the front lays raft over
 * the water and opens no air under it, every pool is a cyst whose acid touches no water, and mined raft leaves water. Then the breach is laid back as one
 * made before breaches knew of water, with a pool dug into the sea, and its refit puts it right in place, keeping its mass and ribs, and changes nothing
 * the second time. Closed, its flesh dies back and gives the sea back as water, its sea floor as sand, gravel or clay. Run it alone with -PgameTest=BreachAtSea.
 */
public class BreachAtSeaClientTest implements FabricClientGameTest
{
    private static final int MIN_DEPTH = 10;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("breach-at-sea"))
                .create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var node = oceanNode(server);
            expect(node != null, "Expected a ley node over deep ocean near the spawn");
            int x = node.x(), z = node.z();
            int reach = InvasionBalance.REACH_LAST + 8;
            server.runCommand("forceload add " + (x - reach) + " " + (z - reach) + " " + (x + reach) + " " + (z + reach));
            server.runOnServer(minecraft ->
            {
                var player = GameTestKit.player(minecraft);
                player.teleportTo(x + 0.5, 90, z + 0.5);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            world.getConnection().waitForChunksRender();

            server.runCommand("execute as @a at @a run voidheart invasion break");
            waitFor(context, server, 200, "The breach over the sea should form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());
            checkFooting(server, node);

            growAll(context, server, node);
            checkStage(server, node, "grown");
            hideGui(context, true);
            view(context, server, node, "breach-at-sea-grown");
            hideGui(context, false);
            checkMinedRaftLeavesWater(context, server, node);

            refitLegacy(context, server, node);
            growAll(context, server, node);
            checkStage(server, node, "refitted");
            hideGui(context, true);
            view(context, server, node, "breach-at-sea-refitted");
            hideGui(context, false);

            checkClosingGivesWater(context, server, node);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /**
     * The node nearest the spawn whose ground lies under at least {@link #MIN_DEPTH} blocks of water as the world was made.
     */
    private static LeyNode oceanNode(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lattice = LeyTopology.get(level).map(topology -> topology.lattice()).orElse(null);
            if (lattice == null)
                return null;
            var spawn = GameTestKit.player(minecraft).blockPosition();
            for (int ring = 0; ring <= 40; ring++)
                for (int dx = -ring; dx <= ring; dx++)
                    for (int dz = -ring; dz <= ring; dz++)
                    {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                            continue;
                        var candidate = lattice.nearestNode(spawn.getX() + dx * 64, spawn.getZ() + dz * 64).orElse(null);
                        if (candidate != null && depth(level, candidate.x(), candidate.z()) >= MIN_DEPTH
                                && depth(level, candidate.x() + 30, candidate.z()) > 0 && depth(level, candidate.x() - 30, candidate.z()) > 0
                                && depth(level, candidate.x(), candidate.z() + 30) > 0 && depth(level, candidate.x(), candidate.z() - 30) > 0)
                            return candidate;
                    }
            return null;
        });
    }

    private static int depth(ServerLevel level, int x, int z)
    {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
        int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
        return surface - floor;
    }

    private static Breach breach(MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }

    /** Formed: fitted with most of its land wet, the core in the first air over the water on a raft heart, tethered to the sea floor. */
    private static void checkFooting(TestServerContext server, LeyNode node)
    {
        var failure = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var breach = breach(minecraft, node);
            if (!breach.isFitted() || breach.wetShare() < 0.5F)
                return "the breach should be fitted with most of its land wet, has " + breach.wetShare();
            var core = breach.core();
            var water = waterTop(level, core.getX(), core.getZ());
            if (core.getY() != water + 1)
                return "the core should stand on the water's top at " + water + ", stands at " + core.getY();
            if (!level.getBlockState(core.below()).is(InvasionContent.BREACH_BLOAT))
                return "a raft heart should lie under the core, found " + level.getBlockState(core.below());
            return tether(level, core.below(2), "the core");
        });
        expect(failure == null, "Breach at sea footing: " + failure);
    }

    /** Sinew from a block down to the sea floor, with no water left between. */
    private static String tether(ServerLevel level, BlockPos top, String what)
    {
        var cursor = top.mutable();
        int laid = 0;
        while (level.getBlockState(cursor).is(InvasionContent.RIB_SINEW))
        {
            cursor.move(Direction.DOWN);
            laid++;
        }
        if (laid == 0)
            return "a tether should run down under " + what + " from " + top.toShortString() + ", found " + level.getBlockState(top);
        var under = level.getBlockState(cursor);
        if (under.getFluidState().is(FluidTags.WATER) || under.isAir())
            return what + "'s tether should reach the sea floor, ends over " + under + " at " + cursor.toShortString();
        return null;
    }

    /**
     * The first y over the sea floor where the world was made.
     */
    private static int seaFloor(ServerLevel level, int x, int z)
    {
        return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
    }

    private static int waterTop(ServerLevel level, int x, int z)
    {
        var generator = level.getChunkSource().getGenerator();
        return BreachWaters.waterTop(generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState()));
    }

    /** Every rib, its whole reach, and every tentacle done with its pool. */
    private static void growAll(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        double held = server.computeOnServer(minecraft -> breach(minecraft, node).mass());
        double due = InvasionBalance.RIB_MASS[InvasionBalance.RIBS - 1] + 1;
        if (held < due)
            server.runCommand("execute as @a run voidheart invasion mass " + (due - held));
        for (int round = 0; round < 60; round++)
        {
            server.runCommand("execute as @a run voidheart invasion grow");
            context.waitTicks(10);
            if (server.computeOnServer(minecraft -> breach(minecraft, node).isStageDone()))
                return;
        }
        var breach = server.computeOnServer(minecraft -> breach(minecraft, node));
        expect(false, "The breach should finish its stage: ribs " + breach.ribs() + ", front " + breach.front() + ", tentacles "
                + breach.tentacles().stream().map(tentacle -> tentacle.stage().name()).toList());
    }

    /**
     * Grown: each rib on a tether, the raft over the water round the ribcage, no air under the water's top anywhere in its reach, each pool a cyst, and
     * no acid against water.
     */
    private static void checkStage(TestServerContext server, LeyNode node, String when)
    {
        var failure = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var breach = breach(minecraft, node);
            var core = breach.core();
            for (int rib = 0; rib < breach.ribs(); rib++)
            {
                var root = RibPlan.root(rib, breach.yaw(), breach.seed());
                var wrong = tether(level, core.offset(root[0], -2, root[1]), "rib " + rib);
                if (wrong != null)
                    return wrong;
            }

            int reach = BreachGrowth.reach(breach.ribs());
            int caged = 0, cagedRafted = 0, air = 0;
            BlockPos airAt = null;
            for (int dx = -reach; dx <= reach; dx++)
                for (int dz = -reach; dz <= reach; dz++)
                {
                    if (dx * dx + dz * dz > reach * reach)
                        continue;
                    int x = core.getX() + dx, z = core.getZ() + dz;
                    int water = waterTop(level, x, z);
                    if (water != core.getY() - 1)
                        continue;
                    var top = level.getBlockState(new BlockPos(x, water, z));
                    // Of the ribcage's columns open to the raft, its water's top or raft, not those a mound, a rib or a tentacle took
                    boolean bloat = top.is(InvasionContent.BREACH_BLOAT);
                    if (dx * dx + dz * dz <= RaftFront.CAGE * RaftFront.CAGE && (bloat || top.getFluidState().is(FluidTags.WATER)))
                    {
                        caged++;
                        if (bloat)
                            cagedRafted++;
                    }
                    for (int y = water - 1; y > water - 40; y--)
                    {
                        var state = level.getBlockState(new BlockPos(x, y, z));
                        if (state.isAir())
                        {
                            air++;
                            airAt = new BlockPos(x, y, z);
                        }
                        else if (!state.getFluidState().is(FluidTags.WATER) && !state.is(InvasionContent.RIB_SINEW))
                            break;
                    }
                }
            if (cagedRafted < caged * 0.85F)
                return "the raft should cover the ribcage's water, covers " + cagedRafted + " of " + caged;
            if (air > 0)
                return air + " blocks of air lie under the water's top, as at " + airAt.toShortString();

            int cysts = 0;
            for (var tentacle : breach.tentacles())
            {
                if (tentacle.stage() != Tentacle.Stage.DONE)
                    return "every tentacle should be done";
                if (!tentacle.build().isEmpty())
                    cysts++;
            }
            if (cysts == 0)
                return "a breach over open sea should raise cysts, raised none";

            int acid = 0;
            int around = InvasionBalance.POOL_REACH + 2;
            for (int dx = -around; dx <= around; dx++)
                for (int dz = -around; dz <= around; dz++)
                    for (int y = core.getY() - 12; y <= core.getY() + 6; y++)
                    {
                        var pos = core.offset(dx, y - core.getY(), dz);
                        if (!level.getBlockState(pos).is(InvasionContent.BREACH_ACID))
                            continue;
                        acid++;
                        for (var side : Direction.values())
                            if (level.getBlockState(pos.relative(side)).getFluidState().is(FluidTags.WATER))
                                return "acid at " + pos.toShortString() + " touches water on its " + side;
                    }
            if (acid == 0)
                return "its cysts should hold acid";
            System.out.println("BREACH_AT_SEA," + when + ",wet " + breach.wetShare() + ",ribcage rafted " + cagedRafted + "/" + caged + ",cysts " + cysts
                    + ",acid " + acid);
            return null;
        });
        expect(failure == null, "Breach at sea, " + when + ": " + failure);
    }

    /** A raft block a player mines leaves water behind, as ice does. */
    private static void checkMinedRaftLeavesWater(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runCommand("gamemode survival @a");
        var failure = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var breach = breach(minecraft, node);
            var core = breach.core();
            BlockPos raft = null;
            for (int dx = 4; dx <= 12 && raft == null; dx++)
                for (int dz = -6; dz <= 6 && raft == null; dz++)
                {
                    var pos = core.offset(dx, -1, dz);
                    if (level.getBlockState(pos).is(InvasionContent.BREACH_BLOAT) && level.getBlockState(pos.above()).isAir()
                            && level.getBlockState(pos.below()).getFluidState().is(FluidTags.WATER))
                        raft = pos;
                }
            if (raft == null)
                return "no raft over water to mine";
            var player = GameTestKit.player(minecraft);
            player.teleportTo(raft.getX() + 0.5, raft.getY() + 1, raft.getZ() + 2.5);
            if (!player.gameMode.destroyBlock(raft))
                return "the player couldn't mine the raft at " + raft.toShortString();
            var left = level.getBlockState(raft);
            if (!left.is(Blocks.WATER))
                return "mined raft should leave water, left " + left;
            // Over shallows, where the floor under the raft turned to flesh, it leaves water too
            BlockPos shallow = null;
            for (int dx = 4; dx <= 12 && shallow == null; dx++)
                for (int dz = -6; dz <= 6 && shallow == null; dz++)
                {
                    var pos = core.offset(-dx, -1, dz);
                    if (level.getBlockState(pos).is(InvasionContent.BREACH_BLOAT) && level.getBlockState(pos.above()).isAir())
                        shallow = pos;
                }
            if (shallow == null)
                return "no second raft to mine";
            level.setBlockAndUpdate(shallow.below(), InvasionContent.BREACH_FLESH.defaultBlockState());
            player.teleportTo(shallow.getX() + 0.5, shallow.getY() + 1, shallow.getZ() + 2.5);
            if (!player.gameMode.destroyBlock(shallow))
                return "the player couldn't mine the raft at " + shallow.toShortString();
            left = level.getBlockState(shallow);
            return left.is(Blocks.WATER) ? null : "mined raft over a flesh floor should leave water, left " + left;
        });
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        expect(failure == null, "Breach at sea, mining: " + failure);
    }

    /**
     * Laid back as the old code left it, with a pool dug into the sea and no tethers, then refitted by its core on its next tick: tethers back, the
     * pool drained and planned anew as a cyst, mass, ribs and siege kept; refitted again it changes nothing.
     */
    private static void refitLegacy(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        // A nexus of its own on the water, made a buoy, which laying the breach back unties again
        var nexus = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var core = breach(minecraft, node).core();
            for (int out = 30; out <= 52; out++)
            {
                var top = core.offset(out, -1, 0);
                if (level.getBlockState(top).is(Blocks.WATER) && level.getBlockState(top.below()).is(Blocks.WATER)
                        && net.voxelindustry.voidheart.common.invasion.Infestations.plant(level, top, node.id()))
                    return top;
            }
            return null;
        });
        expect(nexus != null, "Expected open water to plant a nexus on");
        waitFor(context, server, 100, "A nexus planted on the water should tether itself as a buoy",
                minecraft -> minecraft.overworld().getBlockState(nexus.below()).is(InvasionContent.RIB_SINEW));
        // Held until the old state is seen, so the core doesn't refit it while the shot is taken
        BreachRefit.hold(true);
        var before = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var breach = breach(minecraft, node);
            int pools = BreachRefit.unfit(level, breach);
            expect(level.getBlockState(nexus.below()).is(Blocks.WATER), "Laying the breach back should untie its buoy");
            var core = breach.core();
            boolean acidInWater = false;
            for (var tentacle : breach.tentacles())
                for (var pos : tentacle.fill())
                    for (var side : Direction.values())
                        if (level.getBlockState(pos).is(InvasionContent.BREACH_ACID) && level.getBlockState(pos.relative(side)).getFluidState().is(FluidTags.WATER))
                            acidInWater = true;
            boolean tethered = level.getBlockState(core.below(2)).is(InvasionContent.RIB_SINEW);
            return new Object[] { pools, acidInWater, tethered, breach.isFitted(), breach.mass(), breach.ribs() };
        });
        expect((int) before[0] > 0, "Laying the breach back should dig its pools into the sea");
        expect((boolean) before[1], "The legacy pools should stand in the sea");
        expect(!(boolean) before[2], "The legacy breach should have no tether under its core");
        expect(!(boolean) before[3], "The legacy breach should have forgotten its fitting");
        try
        {
            hideGui(context, true);
            view(context, server, node, "breach-at-sea-legacy");
            hideGui(context, false);
            expect(!server.computeOnServer(minecraft -> breach(minecraft, node).isFitted()), "A held refit should wait while the old state is seen");
        }
        finally
        {
            BreachRefit.hold(false);
        }

        waitFor(context, server, 200, "The legacy breach should refit itself", minecraft -> breach(minecraft, node).isFitted());
        var after = server.computeOnServer(minecraft -> new Object[] { breach(minecraft, node).mass(), breach(minecraft, node).ribs() });
        expect((double) after[0] >= (double) before[4], "The refit should keep the breach's mass, " + before[4] + " became " + after[0]);
        expect((int) after[1] == (int) before[5], "The refit should keep the breach's ribs, " + before[5] + " became " + after[1]);
        checkFooting(server, node);
        expect(server.computeOnServer(minecraft -> tether(minecraft.overworld(), nexus.below(), "the buoy") == null),
                "The refit should tether the breach's nexus on the water as a buoy");

        // Refitted again once its front has walked on, it changes nothing and keeps the front where it stands
        waitFor(context, server, 400, "The refitted breach's front should walk on", minecraft -> breach(minecraft, node).front() > 100);
        var again = server.computeOnServer(minecraft ->
        {
            var breach = breach(minecraft, node);
            int front = breach.front();
            var refit = BreachRefit.refit(minecraft.overworld(), breach);
            return new Object[] { refit, front, breach.front() };
        });
        var refit = (BreachRefit.Refit) again[0];
        expect(refit != null && refit.tethers() == 0 && refit.pools() == 0 && refit.acid() == 0 && refit.nexuses() == 0,
                "A second refit should change nothing, did " + refit);
        expect(again[1].equals(again[2]), "A second refit should keep the front, " + again[1] + " became " + again[2]);
    }

    /** Closed, everything it laid under the water's top dies back to water, not air, and its sea floor rots to sand, gravel or clay. */
    private static void checkClosingGivesWater(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var core = server.computeOnServer(minecraft -> breach(minecraft, node).core());
        // The top of each sea floor the flesh took within the floor the world made, to see what it rots to
        var fleshFloor = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var taken = new ArrayList<BlockPos>();
            int reach = InvasionBalance.REACH_LAST;
            for (int dx = -reach; dx <= reach; dx += 2)
                for (int dz = -reach; dz <= reach; dz += 2)
                {
                    int x = core.getX() + dx, z = core.getZ() + dz;
                    int water = waterTop(level, x, z);
                    if (water != core.getY() - 1)
                        continue;
                    for (int y = water - 1; y > water - 40; y--)
                    {
                        var state = level.getBlockState(new BlockPos(x, y, z));
                        if (state.getFluidState().is(FluidTags.WATER) || state.is(InvasionContent.RIB_SINEW))
                            continue;
                        // Only flesh within the floor as the world made it rots to the floor; what stood on it, as a wreck turned to flesh, goes to water
                        if ((state.is(InvasionContent.BREACH_FLESH) || state.is(InvasionContent.BREACH_GRISTLE)) && y < seaFloor(level, x, z))
                            taken.add(new BlockPos(x, y, z));
                        break;
                    }
                }
            return taken;
        });
        expect(!fleshFloor.isEmpty(), "The breach should have taken some of the sea floor");
        // Closed as if sutured, its flesh and its buoy's die back from their middles outward
        server.runCommand("execute as @a run voidheart invasion close");
        waitFor(context, server, 20 * 60 * 20, "The closed breach's flesh should die back", minecraft -> BreachState.get(minecraft.overworld()).withering().isEmpty());
        var failure = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            List<String> wrong = new ArrayList<>();
            int reach = InvasionBalance.REACH_LAST;
            for (int dx = -reach; dx <= reach && wrong.size() < 3; dx += 2)
                for (int dz = -reach; dz <= reach && wrong.size() < 3; dz += 2)
                {
                    int x = core.getX() + dx, z = core.getZ() + dz;
                    int water = waterTop(level, x, z);
                    if (water != core.getY() - 1)
                        continue;
                    for (int y = water; y > water - 40; y--)
                    {
                        var state = level.getBlockState(new BlockPos(x, y, z));
                        if (state.isAir() || state.is(InvasionContent.BREACH_BLOAT) || state.is(InvasionContent.RIB_SINEW))
                        {
                            wrong.add(state + " at " + x + " " + y + " " + z);
                            break;
                        }
                        if (!state.getFluidState().is(FluidTags.WATER))
                        {
                            // Nothing of the flesh is left anywhere under the water
                            if (FleshBlocks.isFlesh(state))
                                wrong.add("flesh of " + state + " at " + x + " " + y + " " + z);
                            break;
                        }
                    }
                }
            // Each sea floor the flesh took rotted in place to sand, gravel or clay, with water over it to the water's top
            for (var floor : fleshFloor)
            {
                if (wrong.size() >= 6)
                    break;
                var state = level.getBlockState(floor);
                if (!state.is(Blocks.SAND) && !state.is(Blocks.GRAVEL) && !state.is(Blocks.CLAY))
                    wrong.add("sea floor of " + state + " at " + floor.toShortString());
                for (int y = floor.getY() + 1; y <= core.getY() - 1; y++)
                    if (!level.getBlockState(floor.atY(y)).getFluidState().is(FluidTags.WATER))
                    {
                        wrong.add(level.getBlockState(floor.atY(y)) + " over the sea floor at " + floor.atY(y).toShortString());
                        break;
                    }
            }
            return wrong.isEmpty() ? null : String.join(", ", wrong);
        });
        expect(failure == null, "Closing the breach should give the sea back as water, found " + failure);
    }

    private static void view(ClientGameTestContext context, TestServerContext server, LeyNode node, String name)
    {
        var core = server.computeOnServer(minecraft -> breach(minecraft, node).core());
        aimFrom(context, server, core.getX() + 26.5, core.getY() + 18, core.getZ() + 20.5, core.getX() + 0.5, core.getY() + 3, core.getZ() + 0.5, 40);
        context.takeScreenshot(name);
    }
}
