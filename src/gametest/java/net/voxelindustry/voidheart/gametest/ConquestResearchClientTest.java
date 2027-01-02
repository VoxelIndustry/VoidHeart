package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.ResearchPage;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** The researches conquest and its Firstlight hang on the star's face, once all of them are done: the whole face, then each one's tablet. */
public class ConquestResearchClientTest implements FabricClientGameTest
{
    private static final BlockPos     REPOSITORY = new BlockPos(3, FLAT_FEET, 0);
    private static final int          WIDE       = 1280, HIGH = 720;
    private static final int          FIELD      = 150, FIELD_FOOT = 20;
    private static final List<String> BEFORE     = List.of("the_shores", "rubicon", "third_rank", "twin_giants", "pantheon");
    private static final List<String> TAUGHT     = List.of("abomination_factory", "the_muster", "poured_rites", "borrowed_daylight", "worlds_adrift", "conquest_core", "far_hand",
            "shed_skin", "bearing", "unfinished_flesh");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                tp(server, 0.5, FLAT_FEET, 0.5);
                resize(context, WIDE, HIGH, 2);
                for (var research : BEFORE)
                    server.runCommand("execute as @a run voidheart research grant voidheart:" + research);
                for (var research : TAUGHT)
                    server.runCommand("execute as @a run voidheart research grant voidheart:" + research);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
                    useOn(player, REPOSITORY);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    useOn(player, REPOSITORY);
                });
                context.waitFor(client -> client.gui.screen() instanceof ResearchScreen research && research.starOpen(), 200);
                context.waitTicks(40);
                if (context.computeOnClient(client -> screen(client).face()) != ResearchPage.STAR)
                    click(context, context.computeOnClient(client -> screen(client).eyePosition()));
                context.waitFor(client -> screen(client).face() == ResearchPage.STAR, 60);
                context.runOnClient(client -> client.gui.toastManager().clear());
                hover(context, new int[] { 4, 4 });
                context.waitTicks(60);
                shot(context, "star");
                for (var research : TAUGHT)
                {
                    expectClient(context, research + " should show on the star's face", client -> screen(client).showsOnFace(id(research)));
                    context.runOnClient(client -> screen(client).show(id(research)));
                    context.waitTicks(20);
                    shot(context, research);
                    int[] tablet = context.computeOnClient(client -> screen(client).detailRect());
                    expect(tablet[1] >= FIELD_FOOT || tablet[0] >= (WIDE / 2 + FIELD) / 2 || tablet[0] + tablet[2] <= (WIDE / 2 - FIELD) / 2, research + "'s tablet should leave the search field be");
                    context.runOnClient(client -> screen(client).deselect());
                    context.waitTicks(4);
                }
            }
            finally
            {
                ResearchScreen.resetFace();
                ResearchScreen.resetPan();
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("conquest-research-" + name).withSize(WIDE, HIGH));
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
