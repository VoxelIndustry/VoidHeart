package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The client learns which recipes research still locks, which REI reads to hide them, for an altar recipe and a crafting one alike. REI itself is
 * compile only, so it isn't loaded here.
 */
public class ReiResearchGateClientTest implements FabricClientGameTest
{
    private static final List<Identifier> RECIPES = List.of(id("altar/armillary_core"), id("crystal_cradle"));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean gating = VoidHeartConfig.get().researchGating;
        VoidHeartConfig.get().researchGating = true;
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            context.waitTicks(40);
            for (var recipe : RECIPES)
                expectClient(context, recipe + " should be locked before its research", minecraft -> ResearchUnlocks.isLocked(recipe));
            expectClient(context, "A recipe no research names should never be locked", minecraft -> !ResearchUnlocks.isLocked(Identifier.withDefaultNamespace("stick")));

            server.runOnServer(minecraft ->
            {
                for (var recipe : RECIPES)
                    Knowledge.lockOf(minecraft.registryAccess(), recipe).ifPresent(knowledge(minecraft)::grant);
            });
            for (var recipe : RECIPES)
                waitForClient(context, 100, recipe + " should unlock once its research is done", minecraft -> !ResearchUnlocks.isLocked(recipe));

            server.runOnServer(minecraft -> knowledge(minecraft).getCompleted().clear());
            waitForClient(context, 100, "A forgotten research should lock its recipe again", minecraft -> ResearchUnlocks.isLocked(RECIPES.getFirst()));

            VoidHeartConfig.get().researchGating = false;
            waitForClient(context, 100, "Nothing should be locked with research gating off", minecraft -> !ResearchUnlocks.isLocked(RECIPES.getFirst()));
        }
        finally
        {
            VoidHeartConfig.get().researchGating = gating;
        }
    }
}
