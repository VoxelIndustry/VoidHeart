package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachClosing;
import net.voxelindustry.voidheart.common.invasion.BreachCoreTile;
import net.voxelindustry.voidheart.common.invasion.BreachGrowth;
import net.voxelindustry.voidheart.common.invasion.BreachRibs;
import net.voxelindustry.voidheart.common.invasion.BreachShapes;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.invasion.Gorger;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.Swarm;
import net.voxelindustry.voidheart.client.render.invasion.SwarmClient;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.RibBars;
import net.voxelindustry.voidheart.common.invasion.RibPlan;
import net.voxelindustry.voidheart.common.ley.Ley;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LatticeLeyFlow;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_GROUND;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimCamera;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * Closing a breach on a real node of a flat world: a player in survival breaks a rib with a sword, the breach's gorgers turn on them, a rib left
 * alone regrows, a relay of Contravoid sutures the tear once every rib is down, it draws shut, its flesh dies back to barren earth, and the node is
 * left scarred: its taint held at the scar's floor, its flow cut, and broken again it is weaker. Run it alone with -PgameTest=BreachClosing.
 */
public class BreachClosingClientTest implements FabricClientGameTest
{
    // A netherite sword recovers in 12.5 ticks
    private static final int SWING_TICKS = 14;
    private static final int MAX_BLOWS   = 30;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 64) + " " + (z - 64) + " " + (x + 64) + " " + (z + 64));
            aimFrom(context, server, x + 14.5, FLAT_FEET + 4, z + 14.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 40);
            world.getConnection().waitForChunksRender();

            server.runCommand("execute as @a run voidheart invasion break");
            grow(context, server, node, InvasionBalance.RIB_MASS[1], 2);
            var breach = breach(server, node);
            double mass = breach.mass();
            expect(breach.sutureCost() == 2 * InvasionBalance.SUTURE_PER_RIB, "Two ribs should cost two ribs' worth to suture, costs " + breach.sutureCost());

            hideGui(context, true);
            view(context, server, breach, 13, 30, "breach-closing-ribs-standing");
            hideGui(context, false);

            strikeRising(context, server, node, breach);
            strikeRib(context, server, node, breach);
            strikeRegrowing(context, server, node, breach);
            checkRegrowth(context, server, node);
            checkLeak(context, server, node);
            checkSwarm(context, server, x, z, true);
            suture(context, server, node);
            checkSwarm(context, server, x, z, false);
            checkWithered(context, server, node, x, z);
            checkScar(context, server, node, mass);
            readPage(context, server);
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                if (minecraft.gui.screen() != null)
                    minecraft.gui.setScreen(null);
            });
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /** The research that teaches the breach carries a page on closing one. */
    private static void readPage(ClientGameTestContext context, TestServerContext server)
    {
        var research = net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "ley_conversion");
        var page = net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "rib_bone");
        server.runOnServer(minecraft ->
        {
            GameTestKit.knowledge(minecraft).grant(research);
            net.voxelindustry.voidheart.common.content.research.Knowledge.sendSnapshot(player(minecraft));
        });
        GameTestKit.waitForClient(context, 40, "The snapshot should know Bleeding the Ley",
                client -> net.voxelindustry.voidheart.client.screen.ResearchScreen.snapshot.completed().contains(research));
        context.runOnClient(client -> net.voxelindustry.voidheart.client.screen.ResearchScreen.read(page));
        GameTestKit.waitForClient(context, 40, "The rib bone's page should open",
                client -> client.gui.screen() instanceof net.voxelindustry.voidheart.client.screen.ResearchScreen screen && page.equals(screen.pageItem()));
        context.waitTicks(5);
        context.takeScreenshot("breach-closing-page");
    }

    private static Breach breach(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()));
    }

    private static void grow(ClientGameTestContext context, TestServerContext server, LeyNode node, int mass, int ribs)
    {
        double held = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).mass());
        server.runCommand("execute as @a run voidheart invasion mass " + (mass - held + 0.01));
        server.runCommand("execute as @a run voidheart invasion grow");
        waitFor(context, server, 200, () -> "The breach should raise " + ribs + " ribs and take its reach",
                minecraft -> {
                    var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                    return breach.ribs() >= ribs && breach.front() >= BreachShapes.front(breach).within(BreachGrowth.reach(breach.ribs()));
                });
        context.waitTicks(10);
    }

    /**
     * A survival player with a sword strikes rib 0 low on its outer side, by real left clicks, until it falls. Mining does nothing to it; the blows
     * harm it, a gorger of the breach turns on the striker, and once broken its blocks are gone and the tear stands smaller.
     */
    private static void strikeRib(ClientGameTestContext context, TestServerContext server, LeyNode node, Breach breach)
    {
        var core = breach.core();
        var target = server.computeOnServer(minecraft -> lowOuterBlock(minecraft.overworld(), breach, 0));
        expect(target != null, "Rib 0 should have a block low on its outer side");
        double ox = target.getX() + 0.5 - (core.getX() + 0.5), oz = target.getZ() + 0.5 - (core.getZ() + 0.5);
        double length = Math.sqrt(ox * ox + oz * oz);
        double feetX = target.getX() + 0.5 + ox / length * 2.6, feetZ = target.getZ() + 0.5 + oz / length * 2.6;

        server.runCommand("execute as @a run voidheart invasion gorger");
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a resistance infinite 4 true");
        server.runCommand("effect give @a regeneration infinite 3 true");
        server.runCommand("effect give @a saturation infinite 0 true");
        server.runCommand("item replace entity @a weapon.mainhand with netherite_sword");
        aimCamera(server, feetX, FLAT_FEET, feetZ, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
        context.waitTicks(20);
        var aimed = context.computeOnClient(minecraft -> minecraft.hitResult instanceof BlockHitResult hit ? hit.getBlockPos() : null);
        expect(aimed != null && server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(aimed).is(InvasionContent.RIB_BONE)
                || minecraft.overworld().getBlockState(aimed).is(InvasionContent.RIB_SINEW)), "The player should be looking at a rib block, looks at " + aimed);

        int blows = 0;
        boolean broken = false;
        boolean turned = false;
        var history = new StringBuilder();
        while (!broken && blows < MAX_BLOWS)
        {
            // The gorger turned on the player knocks them about, so they stand and aim again before each blow
            if (blows > 0)
            {
                aimCamera(server, feetX, FLAT_FEET, feetZ, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
                context.waitTicks(2);
            }
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            blows++;
            context.waitTicks(SWING_TICKS);
            if (blows == 1)
            {
                float harm = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).siege().harm(0));
                expect(harm > 0, "A blow should harm the rib");
                float left = 1 - harm / InvasionBalance.RIB_HEALTH;
                GameTestKit.waitForClient(context, 20, "Expected a bar showing what the struck rib has left", minecraft -> bars(minecraft).stream()
                        .anyMatch(bar -> Math.abs(bar.getProgress() - left) < 0.02F));
                context.takeScreenshot("breach-closing-rib-bar");
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(aimed).is(InvasionContent.RIB_BONE)
                        || minecraft.overworld().getBlockState(aimed).is(InvasionContent.RIB_SINEW)), "A rib block can't be mined away");
                turned = server.computeOnServer(minecraft -> !minecraft.overworld().getEntitiesOfClass(Gorger.class,
                        new net.minecraft.world.phys.AABB(core).inflate(InvasionBalance.BLOW_GORGER_RANGE),
                        gorger -> gorger.node() == node.id() && gorger.getTarget() == player(minecraft)).isEmpty());
            }
            broken = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).siege().isBroken(0));
            float harmNow = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).siege().harm(0));
            history.append(" ").append(harmNow);
        }
        expect(turned, "A blow on a rib should turn the breach's gorgers on the striker");
        expect(broken, "Rib 0 should break within " + MAX_BLOWS + " sword blows, its harm after each:" + history);
        int took = blows;
        expect(took >= 10 && took <= 20, "A netherite sword should break a rib in 10 to 20 blows, took " + took);
        server.runCommand("gamemode creative @a");
        server.runCommand("kill @e[type=voidheart:gorger]");

        int left = server.computeOnServer(minecraft -> ribBlocksStanding(minecraft.overworld(), breach(server, node), 0));
        expect(left == 0, "A broken rib should fall whole, " + left + " of its blocks still stand");
        GameTestKit.waitForClient(context, 40, "The client should see one rib standing with one down", minecraft ->
                minecraft.level.getBlockEntity(core) instanceof BreachCoreTile tile && Math.abs(tile.ribsStanding() - 1) < 0.05F);

        GameTestKit.waitForClient(context, RibBars.BROKEN_TICKS + 20, "Expected the fallen rib's bar gone", minecraft -> bars(minecraft).isEmpty());
        hideGui(context, true);
        view(context, server, breach, 13, 30, "breach-closing-rib-broken");
        hideGui(context, false);
    }

    /**
     * A third rib, caught half risen, takes blows and falls, and rises no further while the breach is under siege.
     */
    private static void strikeRising(ClientGameTestContext context, TestServerContext server, LeyNode node, Breach breach)
    {
        double mass = breach.mass();
        server.runCommand("execute as @a run voidheart invasion mass " + (InvasionBalance.RIB_MASS[2] - mass + 0.01));
        waitFor(context, server, 2400, "A third rib should start to rise",
                minecraft -> ribBlocksStanding(minecraft.overworld(), breach(server, node), 2) >= 30);
        // Paid back at once, so the breach stays one of two ribs for what follows
        server.runCommand("execute as @a run voidheart invasion mass " + (mass - InvasionBalance.RIB_MASS[2] - 0.01));
        expect(breach(server, node).ribs() == 2 && breach(server, node).ribBlocks() > 0, "The third rib should be caught partway up");
        strikeDown(context, server, node, 2);
        expect(breach(server, node).ribBlocks() == 0 && breach(server, node).ribs() == 2, "A rib felled as it rose should start over from its root");
    }

    /**
     * A broken rib is caught half regrown as another breaks, which starts its regrowth over: what stands of it still takes blows and falls.
     */
    private static void strikeRegrowing(ClientGameTestContext context, TestServerContext server, LeyNode node, Breach breach)
    {
        waitFor(context, server, InvasionBalance.RIB_REGROW_TICKS + 1200, "The broken rib should start to regrow",
                minecraft -> ribBlocksStanding(minecraft.overworld(), breach(server, node), 0) >= 30);
        server.runOnServer(minecraft -> BreachRibs.collapse(minecraft.overworld(),
                BreachState.get(minecraft.overworld()).breach(node.id()), 1));
        expect(breach(server, node).siege().isBroken(0) && breach(server, node).siege().isBroken(1), "Both ribs should count as broken");
        strikeDown(context, server, node, 0);
        // Whole again for what follows
        waitFor(context, server, InvasionBalance.RIB_REGROW_TICKS + 3600, "Both ribs should regrow once the breach is left alone",
                minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).ribsUnbroken() == 2);
    }

    /**
     * Strikes a rib that only partly stands by real left clicks until none of it is left, in fewer blows than a whole one takes.
     */
    private static void strikeDown(ClientGameTestContext context, TestServerContext server, LeyNode node, int rib)
    {
        var core = breach(server, node).core();
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a resistance infinite 4 true");
        server.runCommand("item replace entity @a weapon.mainhand with netherite_sword");
        int blows = 0;
        while (server.computeOnServer(minecraft -> ribBlocksStanding(minecraft.overworld(), breach(server, node), rib)) > 0 && blows < MAX_BLOWS)
        {
            var target = server.computeOnServer(minecraft -> lowOuterBlock(minecraft.overworld(), breach(server, node), rib));
            expect(target != null, "What stands of rib " + rib + " should have a block low on its outer side");
            double ox = target.getX() - core.getX(), oz = target.getZ() - core.getZ();
            double length = Math.sqrt(ox * ox + oz * oz);
            aimCamera(server, target.getX() + 0.5 + ox / length * 2.6, FLAT_FEET, target.getZ() + 0.5 + oz / length * 2.6,
                    target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
            context.waitTicks(blows == 0 ? 20 : 2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            blows++;
            context.waitTicks(SWING_TICKS);
        }
        int left = server.computeOnServer(minecraft -> ribBlocksStanding(minecraft.overworld(), breach(server, node), rib));
        int took = blows;
        System.out.println("[Breach] Partly standing rib " + rib + " fell in " + took + " blows, " + left + " blocks left");
        expect(left == 0, "What stands of rib " + rib + " should fall to blows, " + left + " blocks stand after " + took);
        expect(took < 15, "A rib partly standing should take fewer blows than a whole one, took " + took);
        server.runCommand("gamemode creative @a");
        server.runCommand("kill @e[type=voidheart:gorger]");
    }

    /**
     * Left alone, the breach mends the harm on a standing rib, and the rib that regrew stands whole.
     */
    private static void checkRegrowth(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runOnServer(minecraft ->
        {
            var breach = BreachState.get(minecraft.overworld()).breach(node.id());
            BreachRibs.blast(minecraft.overworld(), breach, 1, 10, breach.core());
            expect(breach.siege().harm(1) > 0, "A blast should harm the rib it lands on");
        });
        waitFor(context, server, InvasionBalance.RIB_REGROW_TICKS + 1200, "The harm on a standing rib should mend once the breach is left alone",
                minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).siege().harm(1) == 0);
        expect(!breach(server, node).siege().isBroken(0), "The regrown rib should no longer count as broken");
        int standing = server.computeOnServer(minecraft -> ribBlocksStanding(minecraft.overworld(), breach(server, node), 0));
        int planned = server.computeOnServer(minecraft -> (int) BreachShapes.rib(breach(server, node), 0).stream().filter(block -> block.part() != RibPlan.Part.MOUND).count());
        expect(standing >= planned * 9 / 10, "The regrown rib should stand whole, " + standing + " of " + planned + " blocks");
    }

    /**
     * Left alone, its standing ribs breathe Contravoid into a collector attuned to it nearby, with no relay; every rib down, it breathes no more.
     */
    private static void checkLeak(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var breach = breach(server, node);
        var core = breach.core();
        double yaw = Math.toRadians(breach.yaw());
        var collectorPos = BlockPos.containing(core.getX() + 0.5 - Math.sin(yaw) * 8, core.getY() + 2, core.getZ() + 0.5 + Math.cos(yaw) * 8);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(collectorPos, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            if (!(level.getBlockEntity(collectorPos) instanceof RavenousCollectorTile collector))
                throw new AssertionError("No collector");
            collector.storage().attune(EssenceRegistry.CONTRAVOID);
        });
        context.waitTicks(100);
        int leaked = server.computeOnServer(minecraft -> held(minecraft.overworld(), collectorPos));
        System.out.println("[Breach] Contravoid breathed out by " + breach(server, node).ribs() + " standing ribs in 100 ticks: " + leaked);
        expect(leaked >= 3, "The breach left alone should breathe Contravoid into the collector by it, it holds " + leaked);
        expect(breach(server, node).siege().paid() == 0, "The breach should take none of its own leak with no relay");

        server.runCommand("execute as @a run voidheart invasion ribs break all");
        context.waitTicks(5);
        int before = server.computeOnServer(minecraft -> held(minecraft.overworld(), collectorPos));
        context.waitTicks(60);
        int after = server.computeOnServer(minecraft -> held(minecraft.overworld(), collectorPos));
        expect(after == before, "With every rib down the breach should breathe no more, the collector went from " + before + " to " + after);
        server.runOnServer(minecraft -> minecraft.overworld().removeBlock(collectorPos, false));
    }

    private static int held(ServerLevel level, BlockPos pos)
    {
        return level.getBlockEntity(pos) instanceof RavenousCollectorTile collector ? collector.storage().amount() : -1;
    }

    /**
     * Every rib down, a relay of Contravoid pours into the suture until it is paid; the tear narrows, draws shut and is gone.
     */
    private static void suture(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runCommand("execute as @a run voidheart invasion ribs break all");
        var breach = breach(server, node);
        expect(BreachClosing.allDown(breach.ribs(), breach.siege().brokenMask()), "Every rib should be down");
        var core = breach.core();
        double yaw = Math.toRadians(breach.yaw());
        double nx = -Math.sin(yaw), nz = Math.cos(yaw);
        var relay = BlockPos.containing(core.getX() + 0.5 + nx * 4, core.getY() + 2, core.getZ() + 0.5 + nz * 4);
        var collectorPos = BlockPos.containing(core.getX() + 0.5 + nx * 8, core.getY() + 2, core.getZ() + 0.5 + nz * 8);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(collectorPos, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            if (!(level.getBlockEntity(collectorPos) instanceof RavenousCollectorTile collector))
                throw new AssertionError("No collector");
            collector.storage().attune(EssenceRegistry.CONTRAVOID);
            collector.storage().fill(EssenceRegistry.CONTRAVOID, breach.sutureCost() + 500);
            level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        });
        // It feeds the suture only once bound to the breach by hand
        context.waitTicks(50);
        server.runOnServer(minecraft ->
        {
            expect(minecraft.overworld().getBlockEntity(relay) instanceof RavenousRelayTile tile && !tile.linkedReceivers().contains(core),
                    "A relay not bound to the breach should not link to its core");
            expect(BreachState.get(minecraft.overworld()).breach(node.id()).siege().paid() == 0, "A relay not bound to the breach paid its suture");
            expect(((RavenousRelayTile) minecraft.overworld().getBlockEntity(relay)).toggleBound() == 1, "The relay should bind to the breach it sees");
        });
        context.waitTicks(30);
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockEntity(relay) instanceof RavenousRelayTile tile && tile.linkedReceivers().contains(core),
                "The relay should link to the breach's core"));
        waitFor(context, server, 600, "The relay should pay part of the suture",
                minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).siege().paid() >= breach.sutureCost() / 2);
        hideGui(context, true);
        view(context, server, breach, 9, 0, "breach-closing-sutured-half");
        waitFor(context, server, 900, "The relay should pay the suture and the tear draw shut", minecraft ->
        {
            var open = BreachState.get(minecraft.overworld()).breach(node.id());
            return open == null || open.siege().isClosing();
        });
        view(context, server, breach, 9, 0, "breach-closing-drawing-shut");
        hideGui(context, false);
        waitFor(context, server, InvasionBalance.SUTURE_CLOSE_TICKS + 40, "The sutured breach should close",
                minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()) == null);
        expect(server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(core).is(InvasionContent.BREACH_CORE)), "The core should be gone");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockEntity(relay) instanceof RavenousRelayTile), "The relay should still stand");
    }

    /**
     * The swarm lives over the flesh and strikes whoever flies there while the breach stands, and is gone once it has closed, though flesh is still there.
     */
    private static void checkSwarm(ClientGameTestContext context, TestServerContext server, int x, int z, boolean alive)
    {
        aimFrom(context, server, x + 6.5, FLAT_FEET + 7, z + 6.5, x + 0.5, FLAT_FEET + 5, z + 0.5, 1);
        if (alive)
            context.waitFor(minecraft -> SwarmClient.clouds() > 0 && SwarmClient.gnats() > 0, 600);
        else
        {
            context.waitFor(minecraft -> SwarmClient.clouds() == 0 && SwarmClient.gnats() == 0, 400);
            expect(server.computeOnServer(minecraft -> !fleshWithin(minecraft.overworld(), x, z, 48).isEmpty()),
                    "Flesh should still be dying back when the swarm is gone");
            context.takeScreenshot("breach-closing-swarm-gone");
        }
        // Over flesh the withering, from the middle out, hasn't come to
        var over = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int out = 14; out > 4; out--)
                for (int[] way : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                    if (Swarm.infestedGround(level, new BlockPos(x + way[0] * out, FLAT_FEET + 9, z + way[1] * out)) != Integer.MIN_VALUE)
                        return new BlockPos(x + way[0] * out, FLAT_FEET + 9, z + way[1] * out);
            return null;
        });
        expect(over != null, "Expected flesh to fly over");
        server.runCommand("effect give @a minecraft:resistance 30 1 true");
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.teleportTo(over.getX() + 0.5, over.getY(), over.getZ() + 0.5);
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        var bitten = new boolean[1];
        for (int tick = 0; tick < 60 && !bitten[0]; tick += 5)
        {
            context.waitTicks(5);
            bitten[0] = server.computeOnServer(minecraft ->
            {
                var source = player(minecraft).getLastDamageSource();
                return source != null && source.is(Swarm.DAMAGE);
            });
        }
        expect(bitten[0] == alive, alive ? "The swarm of a standing breach should strike a flier" : "The swarm of a closed breach struck a flier");
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(50);
    }

    /**
     * The flesh dies back from the core outward to barren earth.
     */
    private static void checkWithered(ClientGameTestContext context, TestServerContext server, LeyNode node, int x, int z)
    {
        var shot = new boolean[1];
        waitFor(context, server, 6000, "The flesh should finish dying back", minecraft ->
        {
            var withering = BreachState.get(minecraft.overworld()).withering();
            if (!shot[0] && !withering.isEmpty() && withering.getFirst().done() > withering.getFirst().radius() * withering.getFirst().radius())
                shot[0] = true;
            return withering.isEmpty();
        });
        // Bile that ran back into columns already withered, from a pool not yet reached, drains once its source is gone
        waitFor(context, server, 300, () -> "No flesh should stand round a closed breach (" + x + ", " + z + "), left: "
                + server.computeOnServer(minecraft -> fleshWithin(minecraft.overworld(), x, z, 48)), minecraft -> fleshWithin(minecraft.overworld(), x, z, 48).isEmpty());
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(new BlockPos(x, FLAT_GROUND, z)).is(Blocks.COARSE_DIRT)),
                "Flesh in the ground should rot to coarse dirt");
        hideGui(context, true);
        aimFrom(context, server, x + 0.5, FLAT_FEET + 30, z + 30.5, x + 0.5, FLAT_FEET, z + 0.5, 30);
        context.takeScreenshot("breach-closing-withered");
        hideGui(context, false);
    }

    /**
     * The node is left at the scar's floor, heals no lower, carries a quarter less, and broken again starts weaker with a rib fewer at most.
     */
    private static void checkScar(ClientGameTestContext context, TestServerContext server, LeyNode node, double mass)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(Breaches.isScarred(level, node.id()), "The node should bear a scar");
            float taint = LeyTaintState.get(level).taint(node.id());
            expect(taint >= InvasionBalance.SCAR_TAINT_FLOOR, "A scarred node's taint should stand at its floor, stands at " + taint);
            Ley.addTaint(level, node.id(), -30);
            expect(LeyTaintState.get(level).taint(node.id()) >= InvasionBalance.SCAR_TAINT_FLOOR, "Healing should stop at the scar's floor");
            double flow = LatticeLeyFlow.nodeFlow(level, node.id());
            double unscarred = net.voxelindustry.voidheart.common.ley.flow.LeyFlowMath.nodeFlow(node.power(), LatticeLeyFlow.moonPhase(level),
                    LatticeLeyFlow.isAwakened(level, node.id()), LeyTaintState.get(level).taint(node.id()));
            expect(Math.abs(flow - unscarred * InvasionBalance.SCAR_FLOW) < 1e-6, "A scarred node should keep " + InvasionBalance.SCAR_FLOW + " of its flow, " + flow
                    + " of " + unscarred);
        });
        context.waitTicks(200);
        expect(server.computeOnServer(minecraft -> LeyTaintState.get(minecraft.overworld()).taint(node.id())) >= InvasionBalance.SCAR_TAINT_FLOOR,
                "Over time a scarred node should heal no lower than its floor");

        server.runCommand("execute as @a run voidheart invasion break");
        var again = breach(server, node);
        expect(again != null, "A scarred node should break again");
        expect(Math.abs(again.mass() - mass * InvasionBalance.REBREAK_MASS_SHARE) < 1e-6, "Broken again it should start with half the last breach's mass, has "
                + again.mass() + " of " + mass);
        expect(again.siege().maxRibs() == 1, "Broken again it should grow a rib fewer than the last, at most " + again.siege().maxRibs());
        server.runCommand("execute as @a run voidheart invasion reset");
        server.runCommand("execute as @a run voidheart invasion scar heal");
        expect(!server.computeOnServer(minecraft -> Breaches.isScarred(minecraft.overworld(), node.id())), "Healing the scar should remove it");
    }

    /**
     * The block of a rib low on its outer side, where a player standing on the ground outside the cage can reach it.
     */
    private static BlockPos lowOuterBlock(ServerLevel level, Breach breach, int rib)
    {
        var core = breach.core();
        BlockPos best = null;
        double bestDistance = -1;
        for (var block : BreachShapes.rib(breach, rib))
        {
            if (block.part() == RibPlan.Part.MOUND || block.dy() < 1 || block.dy() > 2)
                continue;
            var pos = core.offset(block.dx(), block.dy(), block.dz());
            if (!level.getBlockState(pos).is(InvasionContent.RIB_BONE) && !level.getBlockState(pos).is(InvasionContent.RIB_SINEW))
                continue;
            double distance = block.dx() * block.dx() + block.dz() * block.dz();
            if (distance > bestDistance)
            {
                bestDistance = distance;
                best = pos;
            }
        }
        return best;
    }

    private static int ribBlocksStanding(ServerLevel level, Breach breach, int rib)
    {
        int standing = 0;
        for (var block : BreachShapes.rib(breach, rib))
        {
            if (block.part() == RibPlan.Part.MOUND)
                continue;
            var state = level.getBlockState(breach.core().offset(block.dx(), block.dy(), block.dz()));
            if (state.is(InvasionContent.RIB_BONE) || state.is(InvasionContent.RIB_SINEW))
                standing++;
        }
        return standing;
    }

    private static List<String> fleshWithin(ServerLevel level, int x, int z, int radius)
    {
        var flesh = new ArrayList<String>();
        for (var pos : BlockPos.betweenClosed(x - radius, FLAT_GROUND - 4, z - radius, x + radius, FLAT_FEET + 16, z + radius))
            if (InvasionContent.isFlesh(level.getBlockState(pos).getBlock()) || level.getBlockState(pos).is(InvasionContent.BREACH_ACID))
                flesh.add(pos.toShortString() + " " + level.getBlockState(pos).getBlock().getName().getString());
        return flesh;
    }

    /**
     * From this far off the tear, this many degrees round from its face, at the height of its middle.
     */
    private static void view(ClientGameTestContext context, TestServerContext server, Breach breach, double distance, float around, String name)
    {
        var core = breach.core();
        float height = BreachGrowth.tearHeight(breach.ribs());
        double angle = Math.toRadians(breach.yaw() + around);
        double fx = -Math.sin(angle), fz = Math.cos(angle);
        double midY = core.getY() + InvasionBalance.TEAR_LIFT + height * 0.5;
        aimFrom(context, server, core.getX() + 0.5 + fx * distance, Math.max(FLAT_FEET, midY - 1.6), core.getZ() + 0.5 + fz * distance,
                core.getX() + 0.5, midY, core.getZ() + 0.5, 20);
        context.takeScreenshot(name);
    }

    /**
     * The bars over the screen of ribs lately struck.
     */
    private static List<net.minecraft.client.gui.components.LerpingBossEvent> bars(net.minecraft.client.Minecraft minecraft)
    {
        try
        {
            var overlay = minecraft.gui.hud.getBossOverlay();
            var field = overlay.getClass().getDeclaredField("events");
            field.setAccessible(true);
            var name = net.minecraft.network.chat.Component.translatable("voidheart.breach.rib");
            return ((java.util.Map<?, ?>) field.get(overlay)).values().stream().map(net.minecraft.client.gui.components.LerpingBossEvent.class::cast)
                    .filter(bar -> bar.getName().equals(name)).toList();
        }
        catch (ReflectiveOperationException exception)
        {
            throw new AssertionError(exception);
        }
    }
}
