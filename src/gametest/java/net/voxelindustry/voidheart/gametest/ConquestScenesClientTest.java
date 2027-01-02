package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** What conquest's researches teach: each scene told whole, then looked at, each step and its moments. */
public class ConquestScenesClientTest implements FabricClientGameTest
{
    private static final BlockPos LECTERN = new BlockPos(0, FLAT_FEET, 3);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                lectern(context, server);
                scene(context, server, "abomination_factory", 0, new int[][] { { 0, 60 }, { 1, 20 }, { 1, 100 }, { 2, 34 }, { 2, 60 }, { 2, 120 }, { 3, 34 }, { 3, 100 }, { 3, 138 },
                        { 4, 60 }, { 4, 110 }, { 4, 158 }, { 5, 50 }, { 5, 100 }, { 5, 138 }, { 6, 50 }, { 6, 100 }, { 6, 124 }, { 6, 165 }, { 6, 205 }, { 7, 110 } });
                scene(context, server, "the_muster", 0, new int[][] { { 0, 60 }, { 1, 60 }, { 1, 130 }, { 1, 200 }, { 2, 50 }, { 2, 110 }, { 3, 40 }, { 3, 110 }, { 3, 170 }, { 3, 225 },
                        { 4, 40 }, { 4, 80 }, { 4, 140 }, { 4, 205 } });
                scene(context, server, "borrowed_daylight", 0, new int[][] { { 0, 40 }, { 0, 110 }, { 0, 180 }, { 1, 30 }, { 1, 80 }, { 1, 180 }, { 2, 50 }, { 2, 100 }, { 2, 180 }, { 3, 36 },
                        { 3, 90 }, { 3, 190 } });
                scene(context, server, "worlds_adrift", 0, new int[][] { { 0, 30 }, { 1, 30 }, { 1, 100 }, { 2, 60 }, { 2, 140 }, { 3, 60 }, { 4, 60 }, { 4, 92 }, { 4, 150 } });
                scene(context, server, "conquest_core", 0, new int[][] { { 0, 60 }, { 1, 30 }, { 1, 90 }, { 2, 90 }, { 2, 145 }, { 3, 50 }, { 3, 90 }, { 3, 150 }, { 4, 70 }, { 5, 20 }, { 5, 60 } });
                scene(context, server, "conquest_core", 1, new int[][] { { 0, 30 }, { 0, 100 }, { 1, 40 }, { 1, 120 }, { 2, 60 }, { 2, 180 }, { 3, 60 }, { 3, 120 }, { 4, 60 }, { 4, 105 }, { 4, 150 } });
                scene(context, server, "poured_rites", 0, new int[][] { { 0, 90 }, { 1, 70 }, { 2, 70 }, { 3, 70 }, { 4, 70 }, { 5, 70 }, { 6, 70 }, { 7, 70 } });
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void lectern(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 0.5, FLAT_FEET, 0.5);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.level().setBlockAndUpdate(LECTERN, Blocks.LECTERN.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
            useOn(player, LECTERN);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player, LECTERN);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(30);
        resize(context, 1280, 720, 2);
    }

    private static void scene(ClientGameTestContext context, TestServerContext server, String name, int tab, int[][] moments)
    {
        var research = id(name);
        for (var scene : ResearchScenes.all(research))
            told(scene);
        server.runOnServer(minecraft -> knowledge(minecraft).grant(research));
        context.waitTicks(10);
        context.runOnClient(client -> client.gui.toastManager().clear());
        context.runOnClient(client -> screen(client).showScene(research));
        context.waitTicks(3);
        if (tab > 0)
            click(context, context.computeOnClient(client -> screen(client).sceneTabCentre(tab)));
        context.waitFor(client -> screen(client).sceneTab() == tab);
        hover(context, new int[] { 2, 2 });
        for (int[] moment : moments)
        {
            context.runOnClient(client -> screen(client).holdScene(moment[0], moment[1]));
            context.waitTicks(6);
            context.takeScreenshot("conquest-scene-" + name + "-" + tab + "-" + moment[0] + "-" + (moment[1] < 100 ? "0" : "") + moment[1]);
        }
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
    }

    private static void told(Scene scene)
    {
        var language = Language.getInstance();
        expect(language.has(scene.titleKey()), "A scene has no title, " + scene.titleKey());
        for (int step = 0; step < scene.steps().size(); step++)
            expect(language.has(scene.textKey(step)), "A step has no text, " + scene.textKey(step));
        var timeline = scene.timeline(key -> 0);
        for (int tick = 0; tick <= timeline.total() + 1; tick++)
            SceneFrame.of(scene, timeline, tick);
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
