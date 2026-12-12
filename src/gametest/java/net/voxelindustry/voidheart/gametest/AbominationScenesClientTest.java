package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.abomination.labour.Depot;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Abominations' scenes: each plays through, the organ and the labourer's depot they show are accepted by the game when set down, and every step is
 * looked at with the moments of the hymn, the fight and the reaping.
 */
public class AbominationScenesClientTest implements FabricClientGameTest
{
    private static final BlockPos REPOSITORY = new BlockPos(0, FLAT_FEET, 3);
    private static final BlockPos ORGAN_AT   = new BlockPos(20, FLAT_FEET, 20);
    private static final BlockPos LABOUR_AT  = new BlockPos(-20, FLAT_FEET, 20);

    private static final Identifier MAKING = id("maker_of_life");
    private static final Identifier LABOUR = id("burden_and_hand");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 10");
            context.waitTicks(5);

            server.runOnServer(AbominationScenesClientTest::assertScenesPlayThrough);
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                build(level, ORGAN_AT, ResearchScenes.all(MAKING).getFirst());
                build(level, LABOUR_AT, ResearchScenes.all(LABOUR).getFirst());
            });
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                if (!(level.getBlockEntity(ORGAN_AT) instanceof AmalgamationOrganTile organ))
                    throw new AssertionError("The organ scene's console should stand in the world");
                organ.survey();
                expect(organ.ranks() == 1, "The organ scene's pipes should make one whole rank, found " + organ.ranks());
                expect(organ.hasFont(), "The organ scene's font should stand where the console looks for it");
                expect(Depot.around(level, LABOUR_AT).exists(), "The labourer scene's barrel should be a depot of its chime");
            });

            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
                useOn(player, REPOSITORY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                useOn(player, REPOSITORY);
                var data = knowledge(minecraft);
                ResearchScenes.researches().forEach(data::grant);
                data.grant(id("tooth_and_talon"));
                data.notice(id("ghoul_jaw"));
            });
            context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
            context.waitTicks(30);
            resize(context, 854, 480, 2);

            context.runOnClient(client -> screen(client).showScene(MAKING));
            context.waitTicks(3);
            expect(context.computeOnClient(client -> screen(client).sceneTabs()) == 2, "The making research should show two scenes");
            hover(context, new int[] { 2, 2 });
            captureSteps(context, "organ");
            captureMoment(context, "organ-laying", 3, 50);
            captureMoment(context, "organ-hymn-rising", 4, 70);
            captureMoment(context, "organ-hymn-half", 4, 120);
            captureMoment(context, "organ-hymn-skin", 4, 175);
            captureMoment(context, "organ-jar-laid", 3, 100);
            captureMoment(context, "organ-hymn-cork", 4, 198);
            captureMoment(context, "organ-hymn-streak", 4, 206);
            captureMoment(context, "organ-hymn-jar-filling", 4, 212);
            captureMoment(context, "organ-hymn-jar-filled", 4, 230);
            captureMoment(context, "organ-release-jar", 5, 34);
            captureMoment(context, "organ-release-out", 5, 90);

            click(context, context.computeOnClient(client -> screen(client).sceneTabCentre(1)));
            context.waitTicks(3);
            captureSteps(context, "chime");
            captureMoment(context, "chime-release", 1, 60);
            captureMoment(context, "chime-alarm", 3, 50);
            captureMoment(context, "chime-bite", 3, 92);
            captureMoment(context, "chime-fallen", 3, 140);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);

            context.runOnClient(client -> screen(client).showScene(LABOUR));
            context.waitTicks(3);
            captureSteps(context, "labourer");
            captureMoment(context, "labourer-haul", 2, 36);
            captureMoment(context, "labourer-barrel", 2, 126);
            captureMoment(context, "labourer-reap", 3, 50);
            captureMoment(context, "labourer-reaped", 3, 120);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);

            // A part's research lists the reagents it grants among its unlocks, those never held darkened
            context.runOnClient(client -> screen(client).show(id("tooth_and_talon")));
            context.waitTicks(5);
            hover(context, context.computeOnClient(client -> screen(client).unlockPosition(0)));
            context.waitTicks(2);
            context.takeScreenshot("abomination-research-grants");
            context.runOnClient(client -> screen(client).deselect());
            context.waitTicks(2);

            context.runOnClient(client -> client.player.closeContainer());
            context.waitFor(client -> client.gui.screen() == null);
        }
    }

    /** Every step has its line, and every moment a cue waits for falls on the timeline, or drawing it crashes the screen. */
    private static void assertScenesPlayThrough(MinecraftServer minecraft)
    {
        var language = net.minecraft.locale.Language.getInstance();
        for (var research : List.of(MAKING, LABOUR))
        {
            for (var scene : ResearchScenes.all(research))
            {
                expect(language.has(scene.titleKey()), "A scene has no title, " + scene.titleKey());
                for (int step = 0; step < scene.steps().size(); step++)
                    expect(language.has(scene.textKey(step)), "A step has no text, " + scene.textKey(step));
                var timeline = scene.timeline(key -> 0);
                for (int tick = 0; tick <= timeline.total() + 1; tick++)
                    SceneFrame.of(scene, timeline, tick);
            }
        }
    }

    private static void build(ServerLevel level, BlockPos origin, Scene scene)
    {
        for (var place : scene.floor())
            level.setBlockAndUpdate(origin.offset(place.pos()), place.state());
        for (var place : scene.finished())
            level.setBlockAndUpdate(origin.offset(place.pos()), place.state());
    }

    private static void captureSteps(ClientGameTestContext context, String name)
    {
        int steps = context.computeOnClient(client -> screen(client).sceneSteps());
        for (int step = 0; step < steps; step++)
        {
            int held = step;
            context.runOnClient(client -> screen(client).holdScene(held));
            context.waitTicks(2);
            context.takeScreenshot("abomination-scene-" + name + "-step" + step);
        }
    }

    private static void captureMoment(ClientGameTestContext context, String name, int step, int offset)
    {
        context.runOnClient(client -> screen(client).holdScene(step, offset));
        context.waitTicks(2);
        context.takeScreenshot("abomination-scene-" + name);
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
