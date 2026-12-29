package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.scene.SceneTimeline;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** What an overgrowth teaches: Jade on each thing of one, what standing near its flower and closing it leave known, and Fallow Ground's two scenes. */
public class OvergrowthTeachesClientTest implements FabricClientGameTest
{
    private static final int      G       = FLAT_FEET;
    private static final BlockPos LECTERN = new BlockPos(0, G, 63);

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
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                clearArea(server, 0);
                tpFlying(server, 6.5, G, 6.5);
                context.waitTicks(20);
                jade(context, server);
                closes(context, server);
                scenes(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute as @a at @s positioned 0 " + G + " 0 run voidheart invasion overgrowth " + command);
    }

    private static boolean earned(MinecraftServer minecraft, String name)
    {
        return player(minecraft).getAdvancements().getOrStartProgress(minecraft.getAdvancements().get(id(name))).isDone();
    }

    /** Looks at the middle of something from a few blocks off until Jade says what it should of it. */
    private static void looks(ClientGameTestContext context, TestServerContext server, String type, double away, String picture, String... lines)
    {
        var at = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Entity.class, new AABB(BlockPos.ZERO).inflate(64),
                any -> any.getType().toShortString().equals(type)).stream().map(any -> any.getBoundingBox().getCenter()).findFirst()
                .orElseThrow(() -> new AssertionError("there is no " + type)));
        JadeSeen.overgrowth = java.util.List.of();
        aimFrom(context, server, at.x + away * 0.6, Math.max(G, at.y - 1.6), at.z + away * 0.8, at.x, at.y, at.z, 10);
        for (var line : lines)
            try
            {
                context.waitFor(minecraft -> JadeSeen.overgrowth.stream().anyMatch(said -> said.contains(line)), 300);
            }
            catch (AssertionError late)
            {
                context.takeScreenshot("overgrowth-jade-missing");
                throw new AssertionError("Jade never said \"" + line + "\" of a " + type + ", only " + JadeSeen.overgrowth, late);
            }
        context.waitTicks(3);
        context.takeScreenshot("overgrowth-jade-" + picture);
    }

    private static void jade(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "bud");
        run(server, "bud at 60");
        context.waitTicks(10);
        looks(context, server, "garden_bud_head", 4, "bud", "A sickle cuts it for its seed");
        expect(JadeSeen.overgrowth.stream().noneMatch(line -> line.contains("About to open")), "a bud long from opening is said to be about to");
        run(server, "bud at 97");
        context.waitTicks(10);
        looks(context, server, "garden_bud_head", 5, "bud-late", "About to open");
        server.runOnServer(minecraft -> expect(!knowledge(minecraft).knowsBlueprint(Blueprints.FALLOW_GROUND) && !earned(minecraft, "monstrance"), "a bud alone teaches how its flower is closed"));

        run(server, "open");
        run(server, "monstrance at 100");
        run(server, "monstrance free");
        waitFor(context, server, 200, "standing near an open Monstrance never teaches how it is closed", minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.FALLOW_GROUND));
        server.runOnServer(minecraft -> expect(earned(minecraft, "monstrance"), "seeing a Monstrance earned nothing"));
        // By the size its stage gives it
        context.waitTicks(100);
        looks(context, server, "garden_bud_head", 5, "whole", "Nothing cuts it down", "Its stem would take a Barren scion: ");
        expect(JadeSeen.overgrowth.stream().noneMatch(line -> line.contains("voidheart.")), "a gene has no name in " + JadeSeen.overgrowth);

        server.runCommand("execute as @a positioned 12 " + G + " 4 run voidheart invasion overgrowth changeling cow");
        context.waitTicks(20);
        run(server, "truce spare");
        looks(context, server, "cow", 3, "changeling", "Walked in its sleep by a strain: ");
        server.runCommand("execute as @a positioned 12 " + G + " 4 run voidheart invasion overgrowth changeling kneel");
        looks(context, server, "cow", 3, "changeling-down", "A sickle cuts it free");
        server.runCommand("kill @e[type=cow]");
        context.waitTicks(30);

        server.runOnServer(minecraft -> spawn(minecraft, EntityTypes.PIG, 12.5, G, -6.5));
        context.waitTicks(3);
        server.runCommand("execute as @a positioned 12.5 " + G + " -6.5 run voidheart invasion overgrowth pod lay");
        waitFor(context, server, 200, "a pig was never laid in a pod", minecraft -> minecraft.overworld().getEntities(EntityTypes.PIG, any -> true).getFirst().isPassenger());
        looks(context, server, "sleeper_pod", 3, "pod", "Pig sleeps in it", "A sickle opens it, or a few blows");

        server.runCommand("execute as @a positioned -12.5 " + G + " 9.5 rotated 90 0 run voidheart invasion overgrowth espalier raise inert");
        run(server, "espalier grow");
        context.waitTicks(20);
        looks(context, server, "espalier", 5, "espalier", "Its wood takes no harm");
        run(server, "espalier fall");
        server.runCommand("kill @e[type=pig]");
    }

    /** Grafted and paid, what it leaves whoever is near knowing. */
    private static void closes(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 6.5, G, 6.5);
        run(server, "graft set");
        context.waitTicks(20);
        looks(context, server, "barren_graft", 3, "graft", "The graft has only just been let in");
        run(server, "graft at 60");
        looks(context, server, "barren_graft", 3, "graft-half", "The graft is taking");
        run(server, "graft at 99");
        run(server, "graft free");
        looks(context, server, "barren_graft", 3, "wound", "Contravoid in the wound: 0 of ");
        server.runOnServer(minecraft -> expect(!earned(minecraft, "overgrowth_closed"), "an overgrowth still open counts as closed"));
        run(server, "graft shut");
        waitFor(context, server, 400, "closing an overgrowth is never discovered", minecraft -> earned(minecraft, "overgrowth_closed"));
        run(server, "scar forget");
    }

    private static void scenes(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 0.5, G, 60.5);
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

        var research = id("fallow_ground");
        var all = ResearchScenes.all(research);
        expect(all.size() == 2, "Fallow Ground has " + all.size() + " scenes");
        var language = Language.getInstance();
        int steps = 0;
        for (var scene : all)
        {
            expect(language.has(scene.titleKey()), "A scene has no title, " + scene.titleKey());
            for (int step = 0; step < scene.steps().size(); step++)
                expect(language.has(scene.textKey(step)), "A step has no text, " + scene.textKey(step));
            var timeline = scene.timeline(key -> 0);
            for (int tick = 0; tick <= timeline.total() + 1; tick++)
                SceneFrame.of(scene, timeline, tick);
            steps += scene.steps().size();
        }
        // Beaten to its knees, then cut free, and itself again after
        var closing = all.getLast();
        var timeline = closing.timeline(key -> 0);
        expect(mood(closing, timeline, 1, 20) == ChangelingGraft.Mood.WALKING, "the scene's Changeling is " + mood(closing, timeline, 1, 20) + " as it comes");
        expect(mood(closing, timeline, 1, 180) == ChangelingGraft.Mood.KNEELING, "the scene's Changeling is " + mood(closing, timeline, 1, 180) + " once beaten");
        expect(mood(closing, timeline, 1, 205) == ChangelingGraft.Mood.CUT, "the scene's Changeling is " + mood(closing, timeline, 1, 205) + " once cut");
        expect(SceneFrame.of(closing, timeline, timeline.at(3, 0)).creatures().stream().anyMatch(shown -> shown.type() == EntityTypes.COW), "the scene's cow is gone once cut free");
        expect(mood(closing, timeline, 3, 0) == null, "the scene's cow is never itself again");
        expect(steps == 8, "Fallow Ground's scenes have " + steps + " steps");

        server.runOnServer(minecraft -> knowledge(minecraft).grant(research));
        context.waitTicks(20);
        context.runOnClient(client -> client.gui.toastManager().clear());
        shown(context, 0, new int[][] { { 0, 17 }, { 0, 60 }, { 1, 13 }, { 1, 40 }, { 2, 60 } });
        shown(context, 1, new int[][] { { 0, 20 }, { 0, 90 }, { 1, 50 }, { 1, 86 }, { 1, 120 }, { 1, 178 }, { 1, 194 }, { 1, 214 }, { 2, 30 }, { 2, 110 },
                { 3, 60 }, { 3, 130 }, { 3, 210 }, { 4, 30 }, { 4, 80 }, { 4, 130 }, { 4, 180 }, { 4, 240 } });
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
    }

    private static ChangelingGraft.@Nullable Mood mood(Scene scene, SceneTimeline timeline, int step, int offset)
    {
        return SceneFrame.of(scene, timeline, timeline.at(step, offset)).creatures().stream().map(SceneFrame.ShownCreature::strain).filter(Objects::nonNull)
                .map(shown -> shown.graft().mood()).findFirst().orElse(null);
    }

    private static void shown(ClientGameTestContext context, int scene, int[][] moments)
    {
        context.runOnClient(client -> screen(client).showScene(id("fallow_ground")));
        context.waitTicks(3);
        // The second opens from its tab
        if (scene > 0)
        {
            context.getInput().pressKey(InputConstants.KEY_TAB);
            context.waitTicks(3);
        }
        hover(context, new int[] { 2, 2 });
        for (int[] moment : moments)
        {
            context.runOnClient(client -> screen(client).holdScene(moment[0], moment[1]));
            context.waitTicks(2);
            context.takeScreenshot("overgrowth-scene-" + scene + "-" + moment[0] + "-" + (moment[1] < 100 ? "0" : "") + moment[1]);
        }
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
