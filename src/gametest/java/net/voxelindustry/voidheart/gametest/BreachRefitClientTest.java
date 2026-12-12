package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachRefit;
import net.voxelindustry.voidheart.common.invasion.BreachRibs;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.BreachWaters;
import net.voxelindustry.voidheart.common.invasion.Infestations;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.RibPlan;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A breach saved as one made before breaches knew of water is refitted when its world is loaded again, as the playtest server's will be. It grows over
 * deep ocean with a nexus on the water, a rib broken and some of its suture paid, is laid back as the old code left it (no tethers, no raft, its pools
 * dug into the sea, its buoy untied, no wet share) and saved so, with its refit held. Loaded again, it is still unfitted until its refit is let go; then
 * it lays its tethers, but none under the broken rib, drains its pools and plans them again as cysts, ties its buoy, and keeps its mass, ribs, broken
 * rib and suture paid. A second refit changes nothing. Run it alone with -PgameTest=BreachRefit.
 */
public class BreachRefitClientTest implements FabricClientGameTest
{
    private static final int PAID = 500;

    // The indices of the legacy breach's pools that stood in the water
    private final java.util.List<Integer> wetPools = new java.util.concurrent.CopyOnWriteArrayList<>();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        LeyNode node;
        BlockPos nexus;
        double mass;
        int ribs;
        int broken;
        try
        {
            try (var world = context.worldBuilder()
                    .setUseConsistentSettings(false)
                    .adjustSettings(settings -> settings.setSeed("breach-at-sea"))
                    .create())
            {
                save = world.getWorldSave();
                var server = world.getServer();
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("difficulty normal");
                server.runCommand("gamerule spawn_mobs false");

                node = oceanNode(server);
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
                var found = node;
                waitFor(context, server, 200, "The breach over the sea should form", minecraft -> breach(minecraft, found) != null && breach(minecraft, found).isFormed());
                server.runCommand("execute as @a run voidheart invasion mass " + (InvasionBalance.RIB_MASS[InvasionBalance.RIBS - 1] + 1));
                for (int round = 0; round < 60 && !server.computeOnServer(minecraft -> breach(minecraft, found).isStageDone()); round++)
                {
                    server.runCommand("execute as @a run voidheart invasion grow");
                    context.waitTicks(10);
                }
                expect(server.computeOnServer(minecraft -> breach(minecraft, found).isStageDone()), "The breach should finish its stage");

                // A nexus of its own on the water, tied down as a buoy
                nexus = server.computeOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    var core = breach(minecraft, found).core();
                    for (int out = 30; out <= 52; out++)
                    {
                        var top = core.offset(-out, -1, 0);
                        if (level.getBlockState(top).is(Blocks.WATER) && level.getBlockState(top.below()).is(Blocks.WATER)
                                && Infestations.plant(level, top, found.id()))
                            return top;
                    }
                    return null;
                });
                expect(nexus != null, "Expected open water to plant a nexus on");
                var buoy = nexus;
                waitFor(context, server, 100, "The nexus on the water should tie itself down",
                        minecraft -> minecraft.overworld().getBlockState(buoy.below()).is(InvasionContent.RIB_SINEW));

                // A rib broken, held under siege so it doesn't regrow, and part of the suture paid
                server.runOnServer(minecraft ->
                {
                    var breach = breach(minecraft, found);
                    BreachRibs.collapse(minecraft.overworld(), breach, 2);
                    if (minecraft.overworld().getBlockEntity(breach.core()) instanceof net.voxelindustry.voidheart.common.invasion.BreachCoreTile core)
                        core.pay(PAID);
                });
                expect(server.computeOnServer(minecraft -> breach(minecraft, found).siege().isBroken(2)), "Rib 2 should be broken before the save");

                // Laid back as the old code left it, and saved so
                BreachRefit.hold(true);
                var before = server.computeOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    var breach = breach(minecraft, found);
                    int pools = BreachRefit.unfit(level, breach);
                    expect(pools > 0, "Laying the breach back should dig its pools into the sea");
                    expect(!level.getBlockState(breach.core().below(2)).is(InvasionContent.RIB_SINEW), "The legacy breach should have no tether under its core");
                    expect(level.getBlockState(buoy.below()).is(Blocks.WATER), "The legacy breach's buoy should float untied");
                    // The pools now standing in the water, each of which the refit must plan anew as a cyst
                    for (int index = 0; index < breach.tentacles().size(); index++)
                        for (var pos : breach.tentacles().get(index).fill())
                            if (level.getBlockState(pos).is(InvasionContent.BREACH_ACID)
                                    && java.util.Arrays.stream(Direction.values()).anyMatch(side -> level.getFluidState(pos.relative(side)).is(FluidTags.WATER)))
                            {
                                wetPools.add(index);
                                break;
                            }
                    return new double[] { breach.mass(), breach.ribs(), breach.siege().brokenMask(), breach.siege().paid() };
                });
                expect(!wetPools.isEmpty(), "The legacy breach should have pools standing in the water");
                mass = before[0];
                ribs = (int) before[1];
                broken = (int) before[2];
                expect((int) before[3] == PAID, "The suture should hold what was paid, holds " + before[3]);
                context.waitTicks(20);
                expect(!server.computeOnServer(minecraft -> breach(minecraft, found).isFitted()), "A held refit should wait");
            }

            // Loaded again: the breach comes back unfitted, and refits once let go
            try (var world = save.open())
            {
                var server = world.getServer();
                world.getConnection().waitForChunksRender();
                var found = node;
                context.waitTicks(20);
                expect(server.computeOnServer(minecraft -> breach(minecraft, found) != null && !breach(minecraft, found).isFitted()),
                        "The breach should load back unfitted, as one saved before breaches knew of water");
                BreachRefit.hold(false);
                waitFor(context, server, 400, "The loaded breach should refit itself", minecraft -> breach(minecraft, found).isFitted());

                var buoy = nexus;
                var failure = server.computeOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    var breach = breach(minecraft, found);
                    var core = breach.core();
                    if (breach.mass() < mass)
                        return "the refit should keep the breach's mass, " + mass + " became " + breach.mass();
                    if (breach.ribs() != ribs)
                        return "the refit should keep the breach's ribs, " + ribs + " became " + breach.ribs();
                    if (breach.siege().brokenMask() != broken || breach.siege().paid() != PAID)
                        return "the refit should keep its siege, broken " + broken + " became " + breach.siege().brokenMask() + ", paid " + breach.siege().paid();
                    if (!level.getBlockState(core.below(2)).is(InvasionContent.RIB_SINEW))
                        return "the refit should tether the core";
                    for (int rib = 0; rib < breach.ribs(); rib++)
                    {
                        var root = RibPlan.root(rib, breach.yaw(), breach.seed());
                        boolean tethered = level.getBlockState(core.offset(root[0], -2, root[1])).is(InvasionContent.RIB_SINEW);
                        if (tethered == breach.siege().isBroken(rib))
                            return "rib " + rib + (tethered ? " is broken but was tethered" : " stands but wasn't tethered");
                    }
                    if (!level.getBlockState(buoy.below()).is(InvasionContent.RIB_SINEW))
                        return "the refit should tie the buoy down";
                    for (int index : wetPools)
                        if (breach.tentacles().get(index).build().isEmpty())
                            return "the refit should plan pool " + index + ", which stood in the water, anew as a cyst";
                    int around = InvasionBalance.POOL_REACH + 2;
                    for (int dx = -around; dx <= around; dx++)
                        for (int dz = -around; dz <= around; dz++)
                            for (int y = core.getY() - 12; y <= core.getY() + 6; y++)
                            {
                                var pos = core.offset(dx, y - core.getY(), dz);
                                if (!level.getBlockState(pos).is(InvasionContent.BREACH_ACID))
                                    continue;
                                for (var side : Direction.values())
                                    if (level.getBlockState(pos.relative(side)).getFluidState().is(FluidTags.WATER))
                                        return "acid at " + pos.toShortString() + " still touches water";
                            }
                    return null;
                });
                expect(failure == null, "Breach refit from a save: " + failure);

                // Refitted again once its front has walked on, it changes nothing and keeps the front where it stands
                waitFor(context, server, 400, "The refitted breach's front should walk on", minecraft -> breach(minecraft, found).front() > 100);
                var again = server.computeOnServer(minecraft ->
                {
                    var breach = breach(minecraft, found);
                    int front = breach.front();
                    var refit = BreachRefit.refit(minecraft.overworld(), breach);
                    return refit == null || refit.tethers() != 0 || refit.pools() != 0 || refit.acid() != 0 || refit.nexuses() != 0
                            ? "a second refit should change nothing, did " + refit
                            : breach.front() != front ? "a second refit should keep the front, " + front + " became " + breach.front() : null;
                });
                expect(again == null, "Breach refit from a save: " + again);
            }
        }
        finally
        {
            BreachRefit.hold(false);
        }
    }

    private static Breach breach(MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }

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
                        if (candidate != null && depth(level, candidate.x(), candidate.z()) >= 10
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
        return generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random) - generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
    }
}
