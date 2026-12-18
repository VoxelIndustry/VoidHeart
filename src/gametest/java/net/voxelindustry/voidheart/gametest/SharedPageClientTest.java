package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.screen.ReadingDestination;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.client.screen.SharedPageLinks;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.SharedPages;

import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A pinnable page's share button names it in chat, and a click on that name opens the page in the reader's own research. A page past what the reader
 * knows stays shut.
 */
public class SharedPageClientTest implements FabricClientGameTest
{
    private static final int        GROUND      = -60;
    private static final Identifier ALTAR_RITE  = id("altar_rite");
    private static final Identifier ENDER_SHARD = id("ender_shard");
    private static final Identifier CRYSTAL_CRADLE = id("crystal_cradle");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 -90 -30");
            waitForClient(context, 60, "The item pages' recipes should come with joining", client -> !ResearchScreen.recipeSheets.isEmpty());
            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).grant(ALTAR_RITE);
                knowledge(minecraft).grant(CRYSTAL_CRADLE);
                Knowledge.sendSnapshot(player(minecraft));
            });
            waitForClient(context, 40, "The snapshot should know the Altar Rite", client -> ResearchScreen.snapshot.completed().contains(ALTAR_RITE));

            // Sent from its page
            context.runOnClient(client -> ResearchScreen.read(ENDER_SHARD));
            waitForClient(context, 40, "The ender shard's page should open",
                    client -> client.gui.screen() instanceof ResearchScreen screen && ENDER_SHARD.equals(screen.pageItem()));
            context.waitTicks(3);
            var share = context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).pageSharePosition());
            context.getInput().setCursorPos(share[0] * guiScale(context), share[1] * guiScale(context));
            context.waitTicks(3);
            context.takeScreenshot("shared-page-button");
            click(context, share);
            leave(context);

            // Named in chat, its name opens it
            context.runOnClient(client -> client.gui.setScreen(new ChatScreen("", false)));
            waitForClient(context, 40, "The shared page's name should be clickable in chat", client -> sharedLink(client).isPresent());
            context.takeScreenshot("shared-page-chat");
            var link = context.computeOnClient(client -> sharedLink(client).orElseThrow());
            click(context, link);
            waitForClient(context, 40, "A click on the name should open the ender shard's page",
                    client -> client.gui.screen() instanceof ResearchScreen screen && ENDER_SHARD.equals(screen.pageItem()));
            context.takeScreenshot("shared-page-opened");
            leave(context);

            // The Chart of Habits shares and opens the same way, once the server's wait between two shares has passed
            context.waitTicks(70);
            context.runOnClient(client -> ResearchScreen.readGuide(SharedPages.CRYSTAL_HABITS));
            waitForClient(context, 40, "The Chart of Habits should open",
                    client -> client.gui.screen() instanceof ResearchScreen screen && screen.guideOpen());
            context.waitTicks(3);
            var guideShare = context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).guideSharePosition());
            context.getInput().setCursorPos(guideShare[0] * guiScale(context), guideShare[1] * guiScale(context));
            context.waitTicks(3);
            context.takeScreenshot("shared-guide-button");
            click(context, guideShare);
            leave(context);
            context.runOnClient(client -> client.gui.setScreen(new ChatScreen("", false)));
            waitForClient(context, 40, "The guide's name should be clickable in chat",
                    client -> sharedLinkTo(client, SharedPages.Kind.GUIDE).isPresent());
            context.takeScreenshot("shared-guide-chat");
            click(context, context.computeOnClient(client -> sharedLinkTo(client, SharedPages.Kind.GUIDE).orElseThrow()));
            waitForClient(context, 40, "A click on the guide's name should open the Chart of Habits",
                    client -> client.gui.screen() instanceof ResearchScreen screen && screen.guideOpen());
            context.takeScreenshot("shared-guide-opened");
            leave(context);

            // A page whose research is hidden from the reader stays shut
            var hidden = context.computeOnClient(SharedPageClientTest::hiddenItem);
            context.runOnClient(client -> SharedPageLinks.open(new SharedPages.Link(SharedPages.Kind.ITEM, hidden)));
            context.waitTicks(10);
            expectClient(context, "A page past what the reader knows should not open", client -> !(client.gui.screen() instanceof ResearchScreen));
        }
    }

    private static double guiScale(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
    }

    /** Where the chat shows a shared page's name, found as the chat screen finds what a click lands on. */
    private static Optional<int[]> sharedLink(Minecraft client)
    {
        return sharedLinkTo(client, SharedPages.Kind.ITEM);
    }

    private static Optional<int[]> sharedLinkTo(Minecraft client, SharedPages.Kind kind)
    {
        int width = client.getWindow().getGuiScaledWidth();
        int height = client.getWindow().getGuiScaledHeight();
        for (int y = height - 1; y >= 0; y--)
        {
            for (int x = 0; x < width; x += 2)
            {
                var finder = new ActiveTextCollector.ClickableStyleFinder(client.font, x, y);
                client.gui.hud.getChat().captureClickableText(finder, height, client.gui.hud.getGuiTicks(), ChatComponent.DisplayMode.FOREGROUND);
                var style = finder.result();
                if (style != null && style.getClickEvent() instanceof ClickEvent.Custom custom && custom.id().equals(SharedPages.READ)
                    && SharedPages.Link.fromTag(custom.payload()).filter(link -> link.kind() == kind).isPresent())
                    return Optional.of(new int[] { x, y });
            }
        }
        return Optional.empty();
    }

    /** An item with a page under a research the reader cannot see yet. */
    private static Identifier hiddenItem(Minecraft client)
    {
        var tree = Knowledge.tree(client.level.registryAccess());
        return BuiltInRegistries.ITEM.keySet().stream()
                .filter(item -> ReadingDestination.owner(item, tree).isPresent())
                .filter(item -> !ResearchScreen.destinationOf(item).leadsAnywhere())
                .sorted()
                .findFirst()
                .orElseThrow(() -> new AssertionError("Some page should lie under a hidden research"));
    }

    private static void leave(ClientGameTestContext context)
    {
        for (int press = 0; press < 4 && context.computeOnClient(client -> client.gui.screen() != null); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
        waitForClient(context, 20, "The screens should close", client -> client.gui.screen() == null);
    }
}
