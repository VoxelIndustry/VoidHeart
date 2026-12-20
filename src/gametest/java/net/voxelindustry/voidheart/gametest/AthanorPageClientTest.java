package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.screen.PinnedPage;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.RecipeSheet;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Sulfur's page shows it forged from gunpowder, and an athanor brew's page shows its base amid the crucibles' reagents and the aspects the intake gathers, once the research that teaches it is done.
 */
public class AthanorPageClientTest implements FabricClientGameTest
{
    private static final Identifier SULFUR_RITE = id("sulfur_rite");
    private static final Identifier KINDRED_OILS = id("kindred_oils");
    private static final Identifier TRIA_PRIMA  = id("tria_prima");
    private static final Identifier SEARING_OIL = id("searing_oil");
    private static final Identifier CONCUSSIVE_OIL = id("concussive_oil");
    private static final Identifier SALT_RITE = id("salt_rite");
    private static final Identifier SALT = id("salt");
    private static final Identifier ROCK_SALT = id("rock_salt");
    private static final Identifier SULFUR = Identifier.withDefaultNamespace("sulfur");
    private static final Identifier GUNPOWDER = Identifier.withDefaultNamespace("gunpowder");
    private static final Identifier CHTHONIAN_ARMOR = id("chthonian_armor");
    private static final Identifier CHTHONIAN_HELMET = id("chthonian_helmet");
    private static final Identifier FIRMAMENT_ARMOR = id("firmament_armor");
    private static final Identifier FIRMAMENT_HELMET = id("firmament_helmet");
    private static final Identifier NETHERITE_HELMET = Identifier.withDefaultNamespace("netherite_helmet");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            waitForClient(context, 60, "The item pages' recipes should come with joining", client -> !ResearchScreen.recipeSheets.isEmpty());
            expectClient(context, "The searing oil's athanor brew should be among the sheets, with its Fiery",
                    client -> ResearchScreen.recipeSheets.stream().anyMatch(sheet -> sheet.kind() == RecipeSheet.Kind.ATHANOR
                            && sheet.output().filter(output -> output.item().equals(SEARING_OIL)).isPresent()
                            && sheet.aspects().containsKey(Identifier.fromNamespaceAndPath("voidheart", "fiery"))));

            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).grant(SULFUR_RITE);
                knowledge(minecraft).grant(KINDRED_OILS);
                knowledge(minecraft).grant(TRIA_PRIMA);
                knowledge(minecraft).grant(SALT_RITE);
                knowledge(minecraft).grant(CHTHONIAN_ARMOR);
                knowledge(minecraft).grant(FIRMAMENT_ARMOR);
                Knowledge.sendSnapshot(player(minecraft));
            });
            waitForClient(context, 40, "The snapshot should know both researches",
                    client -> ResearchScreen.snapshot.completed().contains(SULFUR_RITE) && ResearchScreen.snapshot.completed().contains(KINDRED_OILS));
            expectClient(context, "The searing oil's brew should be open to the player",
                    client -> RecipeSheet.making(ResearchScreen.recipeSheets, SEARING_OIL, ResearchScreen.snapshot.completed()).stream()
                            .anyMatch(sheet -> sheet.kind() == RecipeSheet.Kind.ATHANOR));

            open(context, SEARING_OIL);
            context.takeScreenshot("athanor-page-searing-oil");
            leave(context);

            // Sulfur caves are rare, so the rite also teaches burning it back out of gunpowder in the forge
            expectClient(context, "Sulfur should be forged from gunpowder once the Rite of Sulfur is done",
                    client -> RecipeSheet.making(ResearchScreen.recipeSheets, SULFUR, ResearchScreen.snapshot.completed()).stream()
                            .anyMatch(sheet -> sheet.kind() == RecipeSheet.Kind.FORGE && sheet.inputs().stream().anyMatch(input -> input.item().equals(GUNPOWDER))));
            // Salt comes from the Salt Pits' rock salt as well as the Still Depths' silt
            expectClient(context, "Salt should be forged from rock salt once the Salt Rite is done",
                    client -> RecipeSheet.making(ResearchScreen.recipeSheets, SALT, ResearchScreen.snapshot.completed()).stream()
                            .anyMatch(sheet -> sheet.kind() == RecipeSheet.Kind.FORGE && sheet.inputs().stream().anyMatch(input -> input.item().equals(ROCK_SALT))));
            open(context, SALT);
            context.takeScreenshot("athanor-page-salt");
            leave(context);

            // The smithing table's upgrade reads as its three slots, template, base and plate
            expectClient(context, "The Chthonian helmet should be upgraded from a netherite helmet at the smithing table",
                    client -> RecipeSheet.making(ResearchScreen.recipeSheets, CHTHONIAN_HELMET, ResearchScreen.snapshot.completed()).stream()
                            .anyMatch(sheet -> sheet.kind() == RecipeSheet.Kind.SMITHING && sheet.inputs().size() == 3
                                    && sheet.inputs().get(1).item().equals(NETHERITE_HELMET)));
            open(context, CHTHONIAN_HELMET);
            context.takeScreenshot("smithing-page-chthonian-helmet");
            leave(context);

            // Its raising at the altar reads from the card, so its text no longer names the offerings
            expectClient(context, "The Firmament helmet should be raised from a Chthonian helmet at the altar",
                    client -> RecipeSheet.making(ResearchScreen.recipeSheets, FIRMAMENT_HELMET, ResearchScreen.snapshot.completed()).stream()
                            .anyMatch(sheet -> sheet.kind() == RecipeSheet.Kind.ALTAR && sheet.inputs().getFirst().item().equals(CHTHONIAN_HELMET)));
            open(context, FIRMAMENT_HELMET);
            context.takeScreenshot("altar-page-firmament-helmet");
            leave(context);

            open(context, SULFUR);
            context.takeScreenshot("athanor-page-sulfur");
            leave(context);

            // Three reagents fill the crucibles above, right and below the core
            open(context, CONCUSSIVE_OIL);
            context.takeScreenshot("athanor-page-concussive-oil");
            context.runOnClient(client -> PinnedPage.toggle(CONCUSSIVE_OIL));
            leave(context);
            expectClient(context, "The pinned card should be shown", client -> PinnedPage.showing());
            context.takeScreenshot("athanor-page-card");
            context.runOnClient(client -> PinnedPage.toggle(CONCUSSIVE_OIL));
        }
    }

    private static void open(ClientGameTestContext context, Identifier item)
    {
        context.runOnClient(client -> ResearchScreen.read(item));
        waitForClient(context, 40, "The page of " + item + " should open",
                client -> client.gui.screen() instanceof ResearchScreen screen && item.equals(screen.pageItem()));
        context.waitTicks(3);
    }

    private static void leave(ClientGameTestContext context)
    {
        for (int press = 0; press < 4 && context.computeOnClient(client -> client.gui.screen() instanceof ResearchScreen); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
        waitForClient(context, 20, "The research screen should close", client -> client.gui.screen() == null);
    }
}
