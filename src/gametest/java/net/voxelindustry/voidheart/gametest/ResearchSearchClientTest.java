package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.client.screen.ResearchSearch;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.Research;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The research screen's search, typed into for real. An item's name finds its page and Enter opens it, a word only its text holds finds it with an
 * excerpt, Ctrl+F focuses the field from the map, and typing never reaches the map or closes the screen. A research still hidden is never found, by name
 * or by the item it describes.
 */
public class ResearchSearchClientTest implements FabricClientGameTest
{
    private static final int        GROUND         = -60;
    private static final Identifier ALTAR_RITE     = id("altar_rite");
    private static final Identifier VOID_ALTAR     = id("void_altar");
    private static final Identifier UNDERWAY_KEY   = id("underway_key");
    private static final Identifier KERNACIAN_CORE = id("kernacian_core");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 -90 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);
            waitForClient(context, 60, "The item pages' recipes should come with joining", client -> !ResearchScreen.recipeSheets.isEmpty());
            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).grant(ALTAR_RITE);
                Knowledge.sendSnapshot(player(minecraft));
            });
            waitForClient(context, 40, "The snapshot should know the Altar Rite", client -> ResearchScreen.snapshot.completed().contains(ALTAR_RITE));

            expect(context.computeOnClient(client -> ResearchScreen.read(null)), "The research should open");
            context.waitTicks(10);

            // A click on the plate, then an item's name
            click(context, screen(context).searchPosition());
            expectClient(context, "A click on the plate should focus the search", client -> ((ResearchScreen) client.gui.screen()).searchFocused());
            context.getInput().typeChars("void altar");
            context.waitTicks(3);
            expectClient(context, "Typing should not close the screen", client -> client.gui.screen() instanceof ResearchScreen);
            expectClient(context, "The Void Altar should be found first", client -> first(client).kind() == ResearchSearch.Kind.ITEM && first(client).id().equals(VOID_ALTAR));
            context.takeScreenshot("research-search-name");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(5);
            expectClient(context, "Enter should open the Void Altar's page", client -> VOID_ALTAR.equals(((ResearchScreen) client.gui.screen()).pageItem()));
            expectClient(context, "Opening a result should let the search go", client -> !((ResearchScreen) client.gui.screen()).searchFocused());
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);

            // Part of a name is finished in faint text after the caret, which Tab takes, and a right click on the plate clears the search
            click(context, screen(context).searchPosition());
            context.getInput().typeChars("void al");
            context.waitTicks(3);
            var hint = context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).searchHint());
            expect(hint.equals("tar"), "Typing 'void al' should suggest 'tar', suggested '" + hint + "'");
            context.takeScreenshot("research-search-hint");
            context.getInput().pressKey(InputConstants.KEY_TAB);
            context.waitTicks(2);
            var query = context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).searchQuery());
            expect(query.equals("void altar"), "Tab should take the suggestion, the search holds '" + query + "'");
            int[] plate = screen(context).searchPosition();
            double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
            context.getInput().setCursorPos(plate[0] * scale, plate[1] * scale);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(2);
            expectClient(context, "A right click on the plate should clear the search", client -> ((ResearchScreen) client.gui.screen()).searchQuery().isEmpty());
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);

            // Ctrl+F from the map, a word found only in a text
            context.getInput().holdControl();
            context.getInput().pressKey(InputConstants.KEY_F);
            context.getInput().releaseControl();
            context.waitTicks(2);
            expectClient(context, "Ctrl+F should focus the search", client -> ((ResearchScreen) client.gui.screen()).searchFocused());
            context.getInput().typeChars("fortune");
            context.waitTicks(3);
            var found = context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).searchQuery() + " -> "
                    + hits(client).stream().map(hit -> hit.entry().name() + " " + hit.rank()).toList());
            expectClient(context, "A word of the texts should be found with an excerpt, found " + found,
                    client -> hits(client).stream().anyMatch(hit -> hit.rank() == ResearchSearch.Rank.BODY));
            context.takeScreenshot("research-search-text");

            // Escape clears the query, then lets the field go, and the map takes its keys again
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);
            expectClient(context, "Escape should first clear the query, keeping the field", client -> ((ResearchScreen) client.gui.screen()).searchFocused() && hits(client).isEmpty());

            // Nothing hidden is found, by the research's name or by its item's
            var hiddenName = context.computeOnClient(client -> Component.translatable(Research.nameKey(UNDERWAY_KEY)).getString());
            context.getInput().typeChars(hiddenName);
            context.waitTicks(3);
            expectClient(context, "A hidden research should not be found by name, typed \"" + hiddenName + "\"",
                    client -> hits(client).stream().noneMatch(hit -> hit.entry().id().equals(UNDERWAY_KEY) || hit.entry().id().equals(KERNACIAN_CORE)));
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.getInput().typeChars("kernacian core");
            context.waitTicks(3);
            expectClient(context, "The item of a hidden research should not be found",
                    client -> hits(client).stream().noneMatch(hit -> hit.entry().id().equals(KERNACIAN_CORE)));
            context.takeScreenshot("research-search-hidden");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);
            expectClient(context, "A second Escape should let the field go", client -> client.gui.screen() instanceof ResearchScreen screen && !screen.searchFocused());

            // A constellation's name pans to its island and selects nothing
            click(context, screen(context).searchPosition());
            var rites = context.computeOnClient(client -> Component.translatable(Constellation.RITES.nameKey()).getString());
            context.getInput().typeChars(rites);
            context.waitTicks(3);
            expectClient(context, "The Rites should be found as a constellation, typed \"" + rites + "\"",
                    client -> hits(client).stream().anyMatch(hit -> hit.entry().kind() == ResearchSearch.Kind.CONSTELLATION));
            leaveAll(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static ResearchScreen screen(ClientGameTestContext context)
    {
        return context.computeOnClient(client -> (ResearchScreen) client.gui.screen());
    }

    private static List<ResearchSearch.Hit> hits(Minecraft client)
    {
        return ((ResearchScreen) client.gui.screen()).searchHits();
    }

    private static ResearchSearch.Entry first(Minecraft client)
    {
        var hits = hits(client);
        if (hits.isEmpty())
            throw new AssertionError("The search found nothing");
        return hits.getFirst().entry();
    }

    private static void leaveAll(ClientGameTestContext context)
    {
        for (int press = 0; press < 6 && context.computeOnClient(client -> client.gui.screen() instanceof ResearchScreen); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
        }
    }
}
