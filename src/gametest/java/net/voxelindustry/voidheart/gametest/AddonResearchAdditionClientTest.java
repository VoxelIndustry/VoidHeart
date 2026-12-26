package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.testmod.TestAddon;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The test addon has VoidHeart's own Azurium Lantern research give more, by data alone: a recipe, locked until the research is done and shown on its tablet
 * beside what the research gives itself, and a glyph. Its costs and own rewards stay as they were, on both sides.
 */
public class AddonResearchAdditionClientTest implements FabricClientGameTest
{
    private static final Identifier LANTERN     = id("azurium_lantern");
    private static final Identifier SEA_LANTERN = Identifier.withDefaultNamespace("sea_lantern");
    private static final Identifier RECIPE      = Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "sea_lantern");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var harpoon = Glyph.byId(TestAddon.harpoonGlyph);
            server.runOnServer(minecraft ->
            {
                var own = minecraft.registryAccess().lookupOrThrow(Knowledge.REGISTRY).listElements()
                        .filter(entry -> entry.key().identifier().equals(LANTERN)).findFirst().orElseThrow().value();
                var tree = Knowledge.tree(minecraft.registryAccess());
                var research = tree.get(LANTERN);
                expect(research.unlocks().containsAll(own.unlocks()) && research.unlocks().contains(SEA_LANTERN),
                        "The research should unlock its own and the addon's item, got " + research.unlocks());
                expect(research.insightCost() == own.insightCost() && research.requires().equals(own.requires()), "The research should cost and require what it did");

                expect(minecraft.getRecipeManager().getRecipes().stream().anyMatch(recipe -> recipe.id().identifier().equals(RECIPE)), "The addon's recipe should load");
                expect(!Knowledge.canUse(player(minecraft), RECIPE), "The addon's recipe should wait for the research");
                expect(!knowledge(minecraft).knowsGlyph(harpoon, tree), "Harpoon should be unknown before the research");
            });
            expectClient(context, "The client should lock the addon's recipe too", client -> ResearchUnlocks.isLocked(RECIPE));

            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).grant(LANTERN);
                Knowledge.sendSnapshot(player(minecraft));
                expect(Knowledge.canUse(player(minecraft), RECIPE), "The research should open the addon's recipe");
                expect(knowledge(minecraft).knowsGlyph(harpoon, Knowledge.tree(minecraft.registryAccess())), "The research should teach the addon's glyph");
            });
            waitForClient(context, 60, "The client should open the addon's recipe", client -> !ResearchUnlocks.isLocked(RECIPE));
            waitForClient(context, 60, "The snapshot should know the research", client -> ResearchScreen.snapshot.completed().contains(LANTERN));

            expect(context.computeOnClient(client -> ResearchScreen.read(null)), "The research should open");
            context.waitTicks(10);
            context.runOnClient(client -> ((ResearchScreen) client.gui.screen()).show(LANTERN));
            context.waitTicks(10);
            context.takeScreenshot("addon-research-addition");
            context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }
}
