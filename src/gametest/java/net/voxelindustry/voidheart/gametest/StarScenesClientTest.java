package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.star.nursery.KindlingLanceTile;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryMouthBlock;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryPartBlock;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** What Astra Husbandry teaches: the nursery its first scene raises stands and is fed in the world as shown, then both scenes looked at, each step and its moments. */
public class StarScenesClientTest implements FabricClientGameTest
{
    /** Raised clear of the flat world's few layers, so the ground the scene digs stands whole in the air. */
    private static final BlockPos AT      = new BlockPos(40, FLAT_FEET + 8, 40);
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
                standsAsShown(context, server);
                lectern(context, server);
                scene(context, server, "ad_astra", new int[][] { { 0, 30 }, { 1, 24 }, { 2, 30 }, { 2, 60 }, { 3, 22 }, { 3, 60 }, { 4, 40 }, { 4, 100 }, { 4, 186 }, { 5, 14 }, { 5, 60 },
                        { 5, 140 }, { 6, 40 }, { 6, 72 }, { 6, 86 }, { 6, 98 }, { 6, 112 }, { 6, 130 }, { 6, 180 } });
                scene(context, server, "per_aspera", new int[][] { { 0, 30 }, { 0, 60 }, { 0, 130 }, { 1, 130 }, { 2, 60 }, { 2, 160 }, { 3, 60 }, { 3, 100 }, { 3, 112 }, { 3, 124 },
                        { 3, 150 }, { 4, 28 }, { 4, 120 }, { 5, 28 }, { 5, 110 } });
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The first scene's nursery, its lance set last as in the scene, with the relay and pylon that feed it. */
    private static void standsAsShown(ClientGameTestContext context, TestServerContext server)
    {
        var scene = ResearchScenes.all(id("ad_astra")).getFirst();
        var finished = scene.finished();
        var lance = finished.stream().filter(place -> place.state().is(NurseryContent.KINDLING_LANCE)).findFirst().orElseThrow().pos();
        var relay = finished.stream().filter(place -> place.state().is(VoidHeartBlocks.RAVENOUS_RELAY)).findFirst().orElseThrow().pos();
        aimFrom(context, server, AT.getX() + 9, AT.getY() + 7, AT.getZ() + 11, AT.getX(), AT.getY() + 1, AT.getZ(), 20);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var place : finished)
            {
                var block = place.state().getBlock();
                if (!place.pos().equals(lance) && !place.state().is(NurseryContent.NURSERY_MOUTH))
                    level.setBlockAndUpdate(AT.offset(place.pos()), block instanceof NurseryPartBlock ? block.defaultBlockState() : place.state());
            }
            level.setBlockAndUpdate(AT.offset(lance), NurseryContent.KINDLING_LANCE.defaultBlockState());
        });
        waitFor(context, server, 80, "The scene's nursery should form", minecraft -> minecraft.overworld().getBlockEntity(AT.offset(lance)) instanceof KindlingLanceTile tile && tile.isFormed());
        server.runOnServer(minecraft ->
        {
            for (var place : finished)
            {
                var stands = minecraft.overworld().getBlockState(AT.offset(place.pos()));
                if (place.state().getBlock() instanceof NurseryPartBlock)
                    expect(stands == place.state(), "The scene shows " + place.state() + " where the game stands " + stands);
                else if (place.state().is(NurseryContent.NURSERY_MOUTH))
                    expect(stands.is(NurseryContent.NURSERY_MOUTH) && stands.getValue(NurseryMouthBlock.SPOT)
                            .equals(place.state().getValue(NurseryMouthBlock.SPOT)), "The scene shows " + place.state() + " where the game stands " + stands);
            }
        });
        waitFor(context, server, 120, "The scene's relay should find the lance", minecraft -> minecraft.overworld().getBlockEntity(AT.offset(relay)) instanceof RavenousRelayTile tile
                && tile.linkedReceivers().contains(AT.offset(lance)));
        waitFor(context, server, 120, "The scene's lance should stand in its pylon's field", minecraft -> !VoidGrid.pylonsCovering(minecraft.overworld(), AT.offset(lance)).isEmpty());
        aimFrom(context, server, AT.getX() + 5, AT.getY(), AT.getZ() - 6, AT.getX() + 0.5, AT.getY() + 1, AT.getZ() + 0.5, 5);
        context.takeScreenshot("star-scene-in-world");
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
        resize(context, 854, 480, 2);
    }

    private static void scene(ClientGameTestContext context, TestServerContext server, String name, int[][] moments)
    {
        var research = id(name);
        var all = ResearchScenes.all(research);
        expect(all.size() == 1, name + " has " + all.size() + " scenes");
        var scene = all.getFirst();
        var language = Language.getInstance();
        expect(language.has(scene.titleKey()), "A scene has no title, " + scene.titleKey());
        for (int step = 0; step < scene.steps().size(); step++)
            expect(language.has(scene.textKey(step)), "A step has no text, " + scene.textKey(step));
        var timeline = scene.timeline(key -> 0);
        for (int tick = 0; tick <= timeline.total() + 1; tick++)
            SceneFrame.of(scene, timeline, tick);

        server.runOnServer(minecraft -> knowledge(minecraft).grant(research));
        context.waitTicks(10);
        context.runOnClient(client -> client.gui.toastManager().clear());
        context.runOnClient(client -> screen(client).showScene(research));
        context.waitTicks(3);
        hover(context, new int[] { 2, 2 });
        for (int[] moment : moments)
        {
            context.runOnClient(client -> screen(client).holdScene(moment[0], moment[1]));
            context.waitTicks(2);
            context.takeScreenshot("star-scene-" + name + "-" + moment[0] + "-" + (moment[1] < 100 ? "0" : "") + moment[1]);
        }
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
