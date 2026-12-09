package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.screen.PinnedPage;
import net.voxelindustry.voidheart.client.screen.ReadKey;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A page pinned from its pin icon stays on the screen as a card: in the world's corner, beside an inventory with room for it, and read again by the key
 * held over nothing. Pressing the icon again takes it off.
 */
public class PinnedPageClientTest implements FabricClientGameTest
{
    private static final int        GROUND       = -60;
    private static final Identifier ALTAR_RITE   = id("altar_rite");
    private static final Identifier ENDER_SHARD  = id("ender_shard");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        var scale = context.computeOnClient(minecraft -> minecraft.options.guiScale().get());
        var width = context.computeOnClient(minecraft -> minecraft.getWindow().getScreenWidth());
        var height = context.computeOnClient(minecraft -> minecraft.getWindow().getScreenHeight());
        try
        {
            run(context);
        }
        finally
        {
            context.getInput().releaseKey(options -> ReadKey.READ);
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(camera);
                if (PinnedPage.pinned() != null)
                    PinnedPage.toggle(PinnedPage.pinned());
            });
            resize(context, width, height, scale);
        }
    }

    private void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 -90 -30");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            waitForClient(context, 60, "The item pages' recipes should come with joining", client -> !ResearchScreen.recipeSheets.isEmpty());
            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).grant(ALTAR_RITE);
                Knowledge.sendSnapshot(player(minecraft));
                // Some of what the rite asks, so the card marks only the rest as short
                player(minecraft).getInventory().add(new ItemStack(Items.CRYING_OBSIDIAN));
            });
            waitForClient(context, 40, "The snapshot should know the Altar Rite", client -> ResearchScreen.snapshot.completed().contains(ALTAR_RITE));
            expectClient(context, "Nothing should be pinned yet", client -> PinnedPage.pinned() == null && !PinnedPage.showing());

            // Pinned from its page
            openPage(context);
            context.takeScreenshot("pinned-page-icon");
            click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).pagePinPosition()));
            expectClient(context, "The pin icon should pin the ender shard's page", client -> PinnedPage.isPinned(ENDER_SHARD));
            context.takeScreenshot("pinned-page-pinned");
            leave(context);

            // On the screen while building
            expectClient(context, "Back in the world, the card should be shown", client -> client.gui.screen() == null && PinnedPage.showing());
            context.takeScreenshot("pinned-page-hud");

            // The key held over nothing it reads opens the pinned page
            context.getInput().holdKey(options -> ReadKey.READ);
            waitForClient(context, 30, "Held over nothing, the key should read the pinned page",
                    client -> client.gui.screen() instanceof ResearchScreen screen && ENDER_SHARD.equals(screen.pageItem()));
            context.getInput().releaseKey(options -> ReadKey.READ);
            leave(context);

            // Beside an inventory with room left of it
            resize(context, 1280, 720, 2);
            context.getInput().pressKey(options -> options.keyInventory);
            waitForClient(context, 20, "The inventory should open", client -> client.gui.screen() instanceof InventoryScreen);
            context.waitTicks(5);
            context.takeScreenshot("pinned-page-inventory");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            waitForClient(context, 20, "The inventory should close", client -> client.gui.screen() == null);

            // Unpinned from its page again
            openPage(context);
            click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).pagePinPosition()));
            expectClient(context, "The pin icon again should unpin it", client -> PinnedPage.pinned() == null);
            leave(context);
            expectClient(context, "Unpinned, no card should be shown", client -> !PinnedPage.showing());
        }
    }

    private static void openPage(ClientGameTestContext context)
    {
        context.runOnClient(client -> ResearchScreen.read(ENDER_SHARD));
        waitForClient(context, 40, "The ender shard's page should open",
                client -> client.gui.screen() instanceof ResearchScreen screen && ENDER_SHARD.equals(screen.pageItem()));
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
