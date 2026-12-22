package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.research.ResearchPage;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Setting foot on the Shores brings the research over the eye into sight once the Shores are studied. Finished, it turns the eye violet, and a click on
 * the eye turns the repository over onto the star's face, which it opens on again next time, until a click on the star turns it back.
 */
public class ResearchStarFaceClientTest implements FabricClientGameTest
{
    private static final int        GROUND     = -60;
    private static final BlockPos   REPOSITORY = new BlockPos(3, GROUND, 0);
    private static final Identifier THRESHOLD  = id("rubicon");
    private static final Identifier SHORES     = id("the_shores");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            ResearchScreen.resetFace();
            ResearchScreen.resetPan();
        }
    }

    private static void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 0 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);

            expect(!server.computeOnServer(minecraft -> knows(minecraft)), "The research over the eye should stay hidden before the Shores");
            server.runCommand("execute as @a run voidheart shores enter");
            waitFor(context, server, 600, "Setting foot on the Shores should be remembered", minecraft -> knowledge(minecraft).getDiscovered().contains(DiscoveryPlaces.SHORES));
            waitFor(context, server, 100, "Setting foot on the Shores should bring the research over the eye into sight", ResearchStarFaceClientTest::knows);
            server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + GROUND + " 0.5 0 10");
            context.waitTicks(20);

            openRepository(context, server);
            expectClient(context, "Before the Shores are studied the research over the eye should stay hidden", client -> !screen(client).isShown(THRESHOLD));
            expectClient(context, "The eye should not turn over before the threshold is finished", client -> !screen(client).starOpen());

            server.runCommand("execute as @a run voidheart research grant " + SHORES);
            context.waitFor(client -> screen(client).isShown(THRESHOLD), 100);
            expectClient(context, "The threshold should stand on the eye's face", client -> screen(client).showsOnFace(THRESHOLD));
            int[] node = context.computeOnClient(client -> screen(client).nodePosition(THRESHOLD));
            int[] eye = context.computeOnClient(client -> screen(client).eyePosition());
            expect(node[1] < eye[1], "The threshold should stand over the eye, it is at " + node[1] + " and the eye at " + eye[1]);
            context.takeScreenshot("star-face-threshold-shown");

            // A click on the eye before the threshold is finished does nothing of the sort
            click(context, eye);
            context.waitTicks(5);
            expectClient(context, "A click on the eye before the threshold is finished should leave the map on the eye", client -> screen(client).face() == ResearchPage.EYE);

            server.runCommand("execute as @a run voidheart research grant " + THRESHOLD);
            context.waitFor(client -> screen(client).starOpen(), 100);
            waitFor(context, server, 100, "Finishing the Rubicon should grant Crossing the Rubicon", minecraft ->
            {
                var advancement = minecraft.getAdvancements().get(id("rubicon"));
                return advancement != null && player(minecraft).getAdvancements().getOrStartProgress(advancement).isDone();
            });
            context.waitTicks(30);
            eye = context.computeOnClient(client -> screen(client).eyePosition());
            hover(context, eye);
            context.waitTicks(5);
            context.takeScreenshot("star-face-eye-open-hovered");

            click(context, eye);
            context.waitTicks(5);
            expectClient(context, "A click on the open eye should turn the map over onto the star", client -> screen(client).face() == ResearchPage.STAR);
            expectClient(context, "The threshold stays on the eye's face", client -> !screen(client).showsOnFace(THRESHOLD));
            context.waitTicks(30);
            hover(context, new int[] { eye[0] + 120, eye[1] - 60 });
            context.waitTicks(5);
            context.takeScreenshot("star-face-star");

            // Closed and opened again, the repository is still turned to the star
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
            openRepository(context, server);
            expectClient(context, "The repository should open on the star again", client -> screen(client).face() == ResearchPage.STAR);
            context.waitTicks(30);
            int[] star = context.computeOnClient(client -> screen(client).eyePosition());
            hover(context, star);
            context.waitTicks(5);
            context.takeScreenshot("star-face-reopened-hovered");

            // With no insight to feed an astra, the whisper falls back on what the eye's face would say
            int held = server.computeOnServer(minecraft -> knowledge(minecraft).getInsights());
            server.runCommand("execute as @a run voidheart research insights " + -held);
            context.waitTicks(120);
            context.takeScreenshot("star-face-no-insights");

            click(context, star);
            context.waitTicks(5);
            expectClient(context, "A click on the star should turn the map back to the eye", client -> screen(client).face() == ResearchPage.EYE);
            context.waitTicks(30);
            context.takeScreenshot("star-face-back-to-eye");

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
    }

    private static ResearchScreen screen(net.minecraft.client.Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }

    private static boolean knows(net.minecraft.server.MinecraftServer minecraft)
    {
        return KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).knowsBlueprint(Blueprints.RUBICON);
    }

    /** Opens a repository standing in front of the player, setting it up the first time. */
    private static void openRepository(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (!player.level().getBlockState(REPOSITORY).is(Blocks.LECTERN) && player.level().getBlockState(REPOSITORY).isAir())
            {
                player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
                useOn(player, REPOSITORY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            useOn(player, REPOSITORY);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(20);
    }
}
