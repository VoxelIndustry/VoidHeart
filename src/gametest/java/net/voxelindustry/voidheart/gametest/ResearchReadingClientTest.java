package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Research read away from any repository, over an open chest. The item pages' recipes come with the player as they join, the screen opens on the
 * Void Altar's page with a mate's tree last read still cached, and the server keeps the reader's snapshot current while nothing can be worked from it.
 * Closing it brings back the very chest screen, still in step with the chest. A stack held on the cursor refuses it, and opened from the world it
 * closes back to the world.
 */
public class ResearchReadingClientTest implements FabricClientGameTest
{
    private static final int        GROUND     = -60;
    private static final BlockPos   CHEST      = new BlockPos(2, GROUND, 0);
    private static final Identifier ALTAR_RITE = id("altar_rite");
    private static final Identifier VOID_FLESH = id("void_flesh");
    private static final Identifier ARCHIVE    = id("archive_expansion");
    private static final Identifier VOID_ALTAR = id("void_altar");
    private static final Identifier OBSIDIAN_SHARD = id("obsidian_shard");
    private static final Identifier KERNACIAN_CORE = id("kernacian_core");
    private static final Identifier MONOLITH_CAP   = id("void_monolith_cap");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        // All tests share one client, so it gets back the camera it came with
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        // What an earlier test's repository sent must not pass for what this world sends on joining
        context.runOnClient(minecraft -> ResearchScreen.recipeSheets = List.of());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(camera);
                ResearchScreen.visit = KnowledgePayloads.Visit.NONE;
            });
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
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 -90 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);

            waitForClient(context, 60, "The item pages' recipes should come with joining, before any repository is opened",
                    client -> !ResearchScreen.recipeSheets.isEmpty());

            server.runOnServer(minecraft ->
            {
                var knowledge = knowledge(minecraft);
                knowledge.grant(ALTAR_RITE);
                knowledge.addInsights(10);
                Knowledge.sendSnapshot(player(minecraft));

                var level = player(minecraft).level();
                level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
                ((ChestBlockEntity) level.getBlockEntity(CHEST)).setItem(0, new ItemStack(Items.BREAD, 3));
                useOn(player(minecraft), CHEST);
            });
            waitForClient(context, 40, "The chest should open", client -> client.gui.screen() instanceof ContainerScreen);
            waitForClient(context, 40, "The snapshot should know the Altar Rite", client -> ResearchScreen.snapshot.completed().contains(ALTAR_RITE));
            var chestScreen = new AtomicReference<Screen>();
            context.runOnClient(client -> chestScreen.set(client.gui.screen()));

            // A mate's tree, read last, is still what the client holds
            context.runOnClient(client -> ResearchScreen.visit = new KnowledgePayloads.Visit(true, "Mate", List.of(), List.of(VOID_FLESH)));

            expect(context.computeOnClient(client -> ResearchScreen.read(VOID_ALTAR)), "The research should open over the chest");
            context.waitTicks(10);
            expectClient(context, "The screen should be read from afar", client -> client.gui.screen() instanceof ResearchScreen screen && screen.reading());
            expectClient(context, "It should open on the Void Altar's page", client -> VOID_ALTAR.equals(((ResearchScreen) client.gui.screen()).pageItem()));
            expectClient(context, "Read from afar, the tree should be the reader's own", client -> !ResearchScreen.visit.visiting());
            waitFor(context, server, 20, "The server should count the player as reading", minecraft -> Knowledge.isReading(player(minecraft)));
            expect(server.computeOnServer(minecraft -> player(minecraft).containerMenu instanceof ChestMenu), "The chest should stay open on the server");
            context.takeScreenshot("research-reading-page");

            // Nothing is worked from afar, even sent past the screen
            var revealedBefore = server.computeOnServer(minecraft -> knowledge(minecraft).getRevealed().size());
            context.runOnClient(client -> ClientPlayNetworking.send(new KnowledgePayloads.Action(KnowledgePayloads.Action.Kind.REVEAL, Optional.of(VOID_FLESH))));
            context.waitTicks(10);
            var revealedAfter = server.computeOnServer(minecraft -> knowledge(minecraft).getRevealed().size());
            expect(revealedBefore.equals(revealedAfter), "Nothing should be revealed from afar, revealed went from " + revealedBefore + " to " + revealedAfter);

            // The snapshot follows what changes while reading, though nothing else sends it
            server.runOnServer(minecraft -> knowledge(minecraft).grant(ARCHIVE));
            waitForClient(context, 100, "The reader's snapshot should be kept current", client -> ResearchScreen.snapshot.completed().contains(ARCHIVE));

            // The map, once the page is put down
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
            expectClient(context, "Escape should first put the page down", client -> client.gui.screen() instanceof ResearchScreen screen && screen.pageItem() == null);
            context.takeScreenshot("research-reading-map");

            // A research still to study says where it is studied, and pressing it does nothing
            context.runOnClient(client -> ((ResearchScreen) client.gui.screen()).show(VOID_FLESH));
            context.waitTicks(5);
            expectClient(context, "An unfinished research read from afar should say it is studied at the repository",
                    client -> ((ResearchScreen) client.gui.screen()).actionMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents contents
                            && contents.getKey().equals("voidheart.research.at_repository"));
            context.takeScreenshot("research-reading-unfinished");
            var revealedBeforeClick = server.computeOnServer(minecraft -> knowledge(minecraft).getRevealed().size());
            click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).actionPosition()));
            context.waitTicks(10);
            var revealedAfterClick = server.computeOnServer(minecraft -> knowledge(minecraft).getRevealed().size());
            expect(revealedBeforeClick.equals(revealedAfterClick), "Pressing the plate should reveal nothing, revealed went from " + revealedBeforeClick + " to " + revealedAfterClick);

            leave(context);
            expectClient(context, "Closing should bring back the very chest screen", client -> client.gui.screen() == chestScreen.get());
            waitFor(context, server, 20, "The server should stop counting the player as reading", minecraft -> !Knowledge.isReading(player(minecraft)));
            expect(server.computeOnServer(minecraft -> player(minecraft).containerMenu instanceof ChestMenu), "The chest should still be open on the server");

            server.runOnServer(minecraft -> ((ChestBlockEntity) player(minecraft).level().getBlockEntity(CHEST)).setItem(1, new ItemStack(Items.DIAMOND, 2)));
            waitForClient(context, 40, "The chest screen should still follow the chest",
                    client -> client.gui.screen() instanceof ContainerScreen screen && screen.getMenu().getSlot(1).getItem().is(Items.DIAMOND));
            context.takeScreenshot("research-reading-chest-back");

            // A stack on the cursor refuses it, so nothing falls out of the chest
            server.runOnServer(minecraft ->
            {
                var menu = player(minecraft).containerMenu;
                menu.setCarried(new ItemStack(Items.BREAD, 1));
                menu.broadcastChanges();
            });
            waitForClient(context, 20, "The cursor should carry the bread", client -> !client.player.containerMenu.getCarried().isEmpty());
            expect(!context.computeOnClient(client -> ResearchScreen.read(VOID_ALTAR)), "The research should not open with a stack on the cursor");
            server.runOnServer(minecraft ->
            {
                var menu = player(minecraft).containerMenu;
                menu.setCarried(ItemStack.EMPTY);
                menu.broadcastChanges();
            });
            waitForClient(context, 20, "The cursor should be empty again", client -> client.player.containerMenu.getCarried().isEmpty());

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            waitForClient(context, 20, "The chest should close", client -> client.gui.screen() == null);

            // Opened from the world, on no item, it shows the map and closes back to the world
            expect(context.computeOnClient(client -> ResearchScreen.read(null)), "The research should open from the world");
            context.waitTicks(10);
            expectClient(context, "Opened on no item, no page should be open", client -> client.gui.screen() instanceof ResearchScreen screen && screen.pageItem() == null);
            leave(context);
            expectClient(context, "Closing should go back to the world", client -> client.gui.screen() == null);

            // An item the Altar Rite describes without making opens its own page
            expect(context.computeOnClient(client -> ResearchScreen.read(OBSIDIAN_SHARD)), "The research should open on the obsidian shard");
            context.waitTicks(10);
            expectClient(context, "The obsidian shard should open its page", client -> OBSIDIAN_SHARD.equals(((ResearchScreen) client.gui.screen()).pageItem()));
            context.takeScreenshot("research-reading-described");
            leave(context);

            // One whose research is still out of sight opens on no page, like an item the research never mentions
            expectClient(context, "Out of sight, the Kernacian Core should lead nowhere", client -> !ResearchScreen.destinationOf(KERNACIAN_CORE).leadsAnywhere());
            expectClient(context, "Decoration should lead nowhere", client -> !ResearchScreen.destinationOf(MONOLITH_CAP).leadsAnywhere());
            expect(context.computeOnClient(client -> ResearchScreen.read(KERNACIAN_CORE)), "The research should still open");
            context.waitTicks(10);
            expectClient(context, "Out of sight, the Kernacian Core should open no page", client -> ((ResearchScreen) client.gui.screen()).pageItem() == null);
            leave(context);
        }
    }

    /** Escape steps back through what is open, a selected research included, before it leaves the screen. */
    private static void leave(ClientGameTestContext context)
    {
        for (int press = 0; press < 4 && context.computeOnClient(client -> client.gui.screen() instanceof ResearchScreen); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
    }

    private static PlayerKnowledge knowledge(MinecraftServer minecraft)
    {
        return KnowledgeState.get(minecraft).of(player(minecraft).getUUID());
    }
}
