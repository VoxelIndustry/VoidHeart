package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.curse.CorruptionBalance;
import net.voxelindustry.voidheart.common.curse.VoidExposure;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachCapillaryBlock;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.HarvestLift;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A docked breach's harvest on a flat world: its front eats out from past the pools, taking a build down to harvested ground and spreading the raft over
 * water; a cow left on the harvested ground is lifted up to the tentacle and swallowed; capillary towers rise whole over an infestation; jumped out past
 * loaded land, the front eats what it skipped; and harvested ground raises corruption as deep as the harvest does. Its ribs broken, it halts until they stand again. Run it alone with
 * -PgameTest=BreachHarvest.
 */
public class BreachHarvestClientTest implements FabricClientGameTest
{
    private static final int OUT = 52;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule spawn_mobs false");

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 100) + " " + (z - 100) + " " + (x + 100) + " " + (z + 100));
            server.runCommand("tp @a " + (x + OUT + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + 12.5));
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());

            int ground = FLAT_FEET - 1;
            // A pillar built on the land, water let into it, and a nexus out past them
            var pillar = new BlockPos(x + OUT - 4, FLAT_FEET, z);
            server.runCommand("fill " + pillar.getX() + " " + FLAT_FEET + " " + pillar.getZ() + " " + pillar.getX() + " " + (FLAT_FEET + 3) + " " + pillar.getZ() + " stone_bricks");
            var water = new BlockPos(x + OUT - 2, ground, z + 4);
            server.runCommand("setblock " + water.getX() + " " + water.getY() + " " + water.getZ() + " water");
            server.runCommand("execute positioned " + (x + 80.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion stage call");
            server.runCommand("execute positioned " + (x + 80.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion nexus");

            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion stage harvest");
            waitFor(context, server, 400, "Expected the breach to harvest", minecraft -> breach(minecraft, node).stage() == HarvestStage.HARVEST
                    && breach(minecraft, node).harvestRadius() > 0);

            // The front eats out past the build and the water
            waitFor(context, server, 20 * 60 * 20, () -> "Expected the front past the build", minecraft -> breach(minecraft, node).harvestRadius() > OUT + 1);
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                expect(level.getBlockState(pillar.atY(ground)).is(InvasionContent.HARVESTED_GROUND), "Expected the land under the build harvested");
                expect(level.getBlockState(pillar.atY(ground - 1)).is(InvasionContent.HARVESTED_GROUND), "Expected the harvested ground two deep");
                expect(level.getBlockState(pillar.atY(ground - 2)).is(Blocks.DIRT) || !level.getBlockState(pillar.atY(ground - 2)).is(InvasionContent.HARVESTED_GROUND),
                        "Expected the harvest no deeper than two");
                for (int y = FLAT_FEET; y <= FLAT_FEET + 3; y++)
                    expect(level.getBlockState(pillar.atY(y)).isAir(), "Expected the build eaten away at y " + y);
                var breach = breach(minecraft, node);
                boolean rafted = net.voxelindustry.voidheart.common.invasion.RaftFront.rafted(breach.seed(), water.getX() - breach.core().getX(), water.getZ() - breach.core().getZ());
                expect(level.getBlockState(water).is(rafted ? InvasionContent.BREACH_BLOAT : Blocks.WATER),
                        "Expected the water " + (rafted ? "rafted" : "left open") + ", found " + level.getBlockState(water));
            });

            // A cow on the harvested ground is lifted to the tentacle and swallowed
            double before = server.computeOnServer(minecraft -> breach(minecraft, node).mass());
            UUID cow = cow(server, x + OUT - 6, z + 6);
            // A player's creature beside it is left alone
            UUID kept = server.computeOnServer(minecraft ->
            {
                var body = net.voxelindustry.voidheart.common.content.abomination.AbominationContent.MEDIUM_ABOMINATION.create(minecraft.overworld(),
                        net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                body.snapTo(x + OUT - 6 + 0.5, FLAT_FEET, z + 9.5, 0, 0);
                minecraft.overworld().addFreshEntity(body);
                return body.getUUID();
            });
            waitFor(context, server, 100, "Expected the cow taken up", minecraft ->
                    minecraft.overworld().getEntity(cow) instanceof net.minecraft.world.entity.Mob mob && HarvestLift.lifted(mob));
            hideGui(context, true);
            aimFrom(context, server, x + OUT + 10.5, FLAT_FEET + 3, z + 20.5, x + OUT - 20, FLAT_FEET + 20, z, 20);
            context.takeScreenshot("breach-harvest-lift");
            waitFor(context, server, 2400, "Expected the cow swallowed by the tentacle", minecraft -> minecraft.overworld().getEntity(cow) == null);
            server.runOnServer(minecraft ->
            {
                expect(minecraft.overworld().getEntity(kept) instanceof net.minecraft.world.entity.Mob mob && mob.isAlive() && !HarvestLift.lifted(mob),
                        "Expected an abomination on harvested ground left alone");
                minecraft.overworld().getEntity(kept).discard();
            });
            double gained = server.computeOnServer(minecraft -> breach(minecraft, node).mass()) - before;
            expect(gained >= 9.9, "Expected the swallowed cow's mass the breach's, gained " + gained);

            // Capillary towers rise whole over the infestation
            waitFor(context, server, 2400, "Expected a capillary tower whole, a bulb on its top", minecraft ->
            {
                var level = minecraft.overworld();
                for (int dx = -24; dx <= 24; dx++)
                    for (int dz = -24; dz <= 24; dz++)
                        for (int y = FLAT_FEET + 10; y < FLAT_FEET + 24; y++)
                        {
                            var state = level.getBlockState(new BlockPos(x + 80 + dx, y, z + dz));
                            if (state.is(InvasionContent.BREACH_CAPILLARY) && state.getValue(BreachCapillaryBlock.BULB))
                                return true;
                        }
                return false;
            });

            // On harvested ground, corruption climbs as deep as the harvest's flesh
            server.runCommand("tp @a " + (x + OUT - 6 + 0.5) + " " + FLAT_FEET + " " + (z + 0.5));
            context.waitTicks(5);
            var depth = server.computeOnServer(minecraft -> VoidExposure.depthAt(GameTestKit.player(minecraft)));
            expect(depth == CorruptionBalance.BREACH_HARVEST, "Expected harvested ground as deep as the harvest, is " + depth);

            // Jumped out past loaded land, it eats what it passed
            var far = new BlockPos(x + 85, ground, z + 3);
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion harvest jump 95");
            waitFor(context, server, 2400, "Expected the land the front jumped over eaten", minecraft ->
                    minecraft.overworld().getBlockState(far).is(InvasionContent.HARVESTED_GROUND));

            aimFrom(context, server, x + 0.5, FLAT_FEET + 30, z + 110.5, x + 0.5, FLAT_FEET + 10, z + 0.5, 40);
            context.takeScreenshot("breach-harvest-land");
            aimFrom(context, server, x + 96.5, FLAT_FEET + 4, z + 20.5, x + 80.5, FLAT_FEET + 12, z + 0.5, 20);
            context.takeScreenshot("breach-harvest-towers");

            // Last, as the ribs broken let out spreaders whose infestations move the towers
            checkHalt(context, server, node, x, z);
        }
        finally
        {
            hideGui(context, hidden);
        }
    }

    /**
     * Its tentacle fallen loose, the harvest halts, letting go of what it lifted and taking nothing up, and goes on from where it was once the ribs have
     * regrown.
     */
    private static void checkHalt(ClientGameTestContext context, TestServerContext server, LeyNode node, int x, int z)
    {
        UUID held = cow(server, x + OUT - 6, z + 6);
        waitFor(context, server, 100, "Expected a second cow taken up", minecraft ->
                minecraft.overworld().getEntity(held) instanceof net.minecraft.world.entity.Mob mob && HarvestLift.lifted(mob));
        server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion ribs break all");
        waitFor(context, server, 40, "Expected the tentacle loose", minecraft -> breach(minecraft, node).grip().loose());
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(held) instanceof net.minecraft.world.entity.Mob mob && mob.isAlive() && !HarvestLift.lifted(mob)
                && !mob.isNoGravity()), "Expected the cow let go as the harvest halted");
        UUID later = cow(server, x + OUT - 6, z + 6);
        int[] at = front(server, node);
        context.waitTicks(200);
        expect(java.util.Arrays.equals(at, front(server, node)), "Expected the front still while the tentacle is loose");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(later) instanceof net.minecraft.world.entity.Mob mob && !HarvestLift.lifted(mob)),
                "Expected nothing taken up while the tentacle is loose");
        waitFor(context, server, 12000, "Expected the harvest to go on once the ribs have regrown", minecraft ->
                breach(minecraft, node).isHarvesting() && (breach(minecraft, node).harvestRadius() > at[0] || breach(minecraft, node).harvestIndex() > at[1]));
    }

    private static int[] front(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft -> new int[] { breach(minecraft, node).harvestRadius(), breach(minecraft, node).harvestIndex() });
    }

    private static UUID cow(TestServerContext server, int x, int z)
    {
        return server.computeOnServer(minecraft ->
        {
            var spawned = EntityTypes.COW.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            spawned.snapTo(x + 0.5, FLAT_FEET, z + 0.5, 0, 0);
            minecraft.overworld().addFreshEntity(spawned);
            return spawned.getUUID();
        });
    }

    private static Breach breach(MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }
}
