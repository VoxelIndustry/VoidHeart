package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.curse.StrainSense;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.BreachWarnings;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import net.voxelindustry.voidheart.common.util.VoidVoice;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The void whispers over the hotbar as a player's corruption nears what they bear, passes it and falls back under, and to players near a ley node
 * tainted enough to break and near a tear that has just opened.
 */
public class VoidWarningsClientTest implements FabricClientGameTest
{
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
            server.runCommand("difficulty peaceful");
            server.runCommand("gamemode survival @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            // The whispers are on the hotbar, so the screenshots need the HUD
            hideGui(context, false);

            strain(context, server);
            urgent(context, server);
            breach(context, server, () -> world.getConnection().waitForChunksRender());

            server.runCommand("voidheart curse stop @a");
            server.runCommand("voidheart corruption set 0 @a");
            server.runCommand("gamemode creative @a");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    private static void strain(ClientGameTestContext context, TestServerContext server)
    {
        // The marrow bears 45, so the void whispers it nears from 37
        server.runOnServer(minecraft -> Knowledge.attune(minecraft, player(minecraft).getUUID(), 3));
        clearOverlay(context);
        setCorruption(context, server, 20);
        expectSilent(context, "Corruption well under what the player bears");

        setCorruption(context, server, 40);
        expectHeard(context, StrainSense.NEAR_KEY, "Corruption nearing what the player bears");
        context.takeScreenshot("void-warnings-strain-near");

        clearOverlay(context);
        setCorruption(context, server, 44);
        expectSilent(context, "Corruption still nearing what the player bears");

        setCorruption(context, server, 50);
        expectHeard(context, StrainSense.PAST_KEY, "Corruption past what the player bears");
        server.runCommand("voidheart curse stop @a");
        context.takeScreenshot("void-warnings-strain-past");

        clearOverlay(context);
        setCorruption(context, server, 45);
        expectSilent(context, "Corruption falling back onto the line it crossed");
        setCorruption(context, server, 30);
        expectHeard(context, StrainSense.EASED_KEY, "Corruption falling back under what the player bears");

        clearOverlay(context);
        setCorruption(context, server, 0);
        expectSilent(context, "Corruption fading to nothing");
    }

    private static void breach(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("gamemode creative @a");
        // Only the explicit break below may break the node
        server.runOnServer(minecraft -> BreachState.get(minecraft.overworld()).setBreaking(false));
        var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
        expect(node != null, "Expected a ley lattice in the overworld");
        int x = node.x(), z = node.z();
        server.runCommand("forceload add " + (x - 64) + " " + (z - 64) + " " + (x + 64) + " " + (z + 64));

        // Far from the node first: the taint alone says nothing
        aimFrom(context, server, x + 80.5, FLAT_FEET + 4, z + 0.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 20);
        server.runOnServer(minecraft -> LeyTaintState.get(minecraft.overworld()).set(node.id(), 85));
        clearOverlay(context);
        context.waitTicks(120);
        expectSilent(context, "A breakable node 80 blocks away");

        aimFrom(context, server, x + 30.5, FLAT_FEET + 4, z + 0.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 20);
        waitForChunks.run();
        context.waitFor(minecraft -> !overlay(minecraft).isEmpty(), 200);
        expectHeard(context, BreachWarnings.STIRRING_KEY, "Coming within 30 blocks of a breakable node");
        context.takeScreenshot("void-warnings-breach-stirring");

        clearOverlay(context);
        context.waitTicks(120);
        expectSilent(context, "Staying near a node already warned of");

        // Past the warning's own radius, but within the simulation distance that loads the tear's ground
        int simulated = server.computeOnServer(minecraft -> minecraft.getPlayerList().getSimulationDistance());
        int far = Math.max(InvasionBalance.OPENED_WARN_RADIUS + 32, simulated * 16 - 16);
        expect(far > InvasionBalance.OPENED_WARN_RADIUS, "The far check should stand past the warning's radius");
        aimFrom(context, server, x + far + 0.5, FLAT_FEET + 4, z + 0.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 20);
        clearOverlay(context);
        // Broken by id, since the nearest node to where the player now stands may be another
        expect(server.computeOnServer(minecraft -> Breaches.breakNode(minecraft.overworld(), node.id()) != null), "The node should break");
        expect(server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).isFormed()), "Its forced ground should open the tear");
        context.waitTicks(5);
        expectHeard(context, BreachWarnings.OPENED_KEY, "A tear opening " + far + " blocks away");
        context.takeScreenshot("void-warnings-breach-opened");

        server.runOnServer(minecraft -> Breaches.reset(minecraft.overworld(), node.id()));
        server.runOnServer(minecraft -> LeyTaintState.get(minecraft.overworld()).set(node.id(), 0));
        server.runCommand("forceload remove all");
        server.runOnServer(minecraft -> BreachState.get(minecraft.overworld()).setBreaking(true));
    }

    /** A message that must be read, such as a connection about to close, holds the void's line back until it has been shown long enough. */
    private static void urgent(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            VoidVoice.sendUrgent(player, Component.literal("urgent"));
            VoidVoice.whisper(player, StrainSense.PAST_KEY);
        });
        context.waitTicks(5);
        var shown = overlay(context);
        expect(shown.equals("urgent"), "An urgent message should stay over a whisper sent right after it, showed \"" + shown + "\"");
        context.waitTicks(VoidVoice.HOLD_TICKS);
        expectHeard(context, StrainSense.PAST_KEY, "Once the urgent message has been shown");
        clearOverlay(context);
    }

    private static void setCorruption(ClientGameTestContext context, TestServerContext server, int level)
    {
        server.runOnServer(minecraft -> Corruption.set(player(minecraft), level));
        // Sensed once a second
        context.waitTicks(30);
    }

    private static void clearOverlay(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.gui.hud.setOverlayMessage(Component.empty(), false));
    }

    private static void expectHeard(ClientGameTestContext context, String key, String when)
    {
        var expected = context.computeOnClient(minecraft -> Language.getInstance().getOrDefault(key));
        var shown = overlay(context);
        expect(!expected.equals(key), "The line " + key + " should be translated");
        expect(shown.equals(expected), when + " should whisper \"" + expected + "\", showed \"" + shown + "\"");
    }

    private static void expectSilent(ClientGameTestContext context, String when)
    {
        var shown = overlay(context);
        expect(shown.isEmpty(), when + " should whisper nothing, showed \"" + shown + "\"");
    }
}
