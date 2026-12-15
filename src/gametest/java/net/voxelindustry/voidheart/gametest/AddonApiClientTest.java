package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.api.VoidHeartApi;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Constellations;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.testmod.TestAddon;
import net.voxelindustry.voidheart.testmod.TestClientAddon;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The test addon is called through both its entrypoints under its own id, and the research the API reports is the player's own. Its constellation, a look
 * of its own from its data, and its two researches join the tree, hanging from the Altar Rite, and show on the map as an island beside the mod's.
 */
public class AddonApiClientTest implements FabricClientGameTest
{
    private static final Constellation HUSBANDRY = Constellation.of(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "husbandry"));
    private static final Identifier    HUSK_LORE = Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "husk_lore");
    private static final Identifier    DEEP_HUSK = Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "deep_husk");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        expect(TestAddon.MOD_ID.equals(TestAddon.registeredAs), "The addon's voidheart entrypoint should be called under its id, got " + TestAddon.registeredAs);
        expect(TestAddon.MOD_ID.equals(TestClientAddon.registeredAs),
                "The addon's voidheart-client entrypoint should be called under its id, got " + TestClientAddon.registeredAs);

        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            context.waitTicks(20);
            var research = id("altar_rite");
            var blueprint = id("addon_api_test");

            server.runOnServer(minecraft ->
            {
                var api = VoidHeartApi.research();
                var player = player(minecraft);
                expect(api.exists(minecraft, research), "The API should see VoidHeart's own research");
                expect(!api.exists(minecraft, id("no_such_research")), "The API should not see a research no one ships");
                expect(!api.isComplete(player, research), "A new player should not have finished " + research);

                knowledge(minecraft).grant(research);
                expect(api.isComplete(player, research), "The API should see a research once the player finished it");

                expect(!api.knowsBlueprint(player, blueprint), "A new player should know no blueprint");
                expect(api.teachBlueprint(player, blueprint), "Teaching a new blueprint should say it was new");
                expect(!api.teachBlueprint(player, blueprint), "Teaching it again should say it was known");
                expect(api.knowsBlueprint(player, blueprint), "The API should see a blueprint once taught");
                expect(api.exists(minecraft, HUSK_LORE), "The API should see the addon's research");
            });

            expectClient(context, "The client should have the addon's constellation look from its data",
                    client -> Constellations.style(HUSBANDRY).map(style -> style.colour() == 0x8FD18B && style.sigil().isPresent()).orElse(false));
            expectClient(context, "The client's tree should hold the addon's researches in its constellation", client ->
            {
                var tree = Knowledge.tree(client.level.registryAccess());
                return tree.containsKey(HUSK_LORE) && tree.get(DEEP_HUSK).constellation() == HUSBANDRY;
            });
            expectClient(context, "The addon's constellation should be named in its own namespace",
                    client -> Component.translatable(HUSBANDRY.nameKey()).getString().equals("Husbandry"));

            var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
            try
            {
                world.getConnection().waitForChunksRender();
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runOnServer(minecraft ->
                {
                    knowledge(minecraft).grant(HUSK_LORE);
                    Knowledge.sendSnapshot(player(minecraft));
                });
                waitForClient(context, 40, "The snapshot should know the addon's first research", client -> ResearchScreen.snapshot.completed().contains(HUSK_LORE));

                expect(context.computeOnClient(client -> ResearchScreen.read(null)), "The research should open");
                context.waitTicks(10);
                context.runOnClient(client -> ((ResearchScreen) client.gui.screen()).show(DEEP_HUSK));
                context.waitTicks(10);
                context.takeScreenshot("addon-constellation-island");
                context.runOnClient(client -> ((ResearchScreen) client.gui.screen()).deselect());
                context.waitTicks(5);
                context.takeScreenshot("addon-constellation-map");
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            }
        }
    }
}
