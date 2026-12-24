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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.client.glebe.GlebeOutlineRender;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.screen.HerbalScreen;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.BowerGarden;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How bowers look and read. Every one is raised by the review command and captured by day and at night, whole, from within and at its Trellis, with dew
 * gathering drop by drop. Jade names it and what it does, says when it sleeps and what a garden not yet one lacks; the sickle outlines its floor; the
 * Herbal's fourth page, there once The Bower is studied, shows those raised and hints at the rest at every window size; and its research scene plays.
 */
public class GlebeBowerLookClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;
    private static final int PITCH  = 40;
    private static final int CLEAR  = 11;

    private static final BlockPos LECTERN = new BlockPos(0, CELL, -40);

    /** Each raised, with what its creepers add. */
    private record Raised(Bower first, Bower second)
    {
        String name()
        {
            return second == null ? first.id() : first.id() + "-" + second.id();
        }
    }

    private static final List<Raised> GARDENS = List.of(new Raised(Bower.LENT, null), new Raised(Bower.POPPIED_REST, Bower.HARVEST_HOME),
            new Raised(Bower.HARVEST_HOME, null), new Raised(Bower.LONG_STEEPING, null), new Raised(Bower.SHARP_STEEPING, Bower.LONG_STEEPING));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule random_tick_speed 0");
                context.waitTicks(5);
                herbalBefore(context, server);
                for (int i = 0; i < GARDENS.size(); i++)
                    garden(context, server, i);
                begun(context, server);
                herbal(context, server);
                scene(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void herbalBefore(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            knowledge(minecraft).grant(id("the_hidden_seed"));
            Knowledge.sendSnapshot(player(minecraft));
        });
        waitForClient(context, 60, "the research never reached the client", minecraft -> ClientHerbal.seesHidden());
        open(context);
        expect(value(context, HerbalScreen::bowersTabMiddle) == null, "the bowers' page shows before The Bower is studied");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        server.runOnServer(minecraft ->
        {
            knowledge(minecraft).grant(id("the_bower"));
            Knowledge.sendSnapshot(player(minecraft));
        });
        waitForClient(context, 60, "the research never reached the client", minecraft -> ClientHerbal.knowsBowers());
    }

    private static BlockPos trellis(int garden)
    {
        return new BlockPos(garden * PITCH, CELL, 0);
    }

    private static void ground(ClientGameTestContext context, TestServerContext server, BlockPos trellis)
    {
        tpFlying(server, trellis.getX() + 0.5, CELL + 6, trellis.getZ() - 12.5);
        waitFor(context, server, 200, "the ground at " + trellis + " never loaded", minecraft ->
                BlockPos.betweenClosedStream(trellis.offset(-CLEAR, 0, -CLEAR), trellis.offset(CLEAR, 0, CLEAR)).allMatch(pos -> minecraft.overworld().isLoaded(pos)
                        && minecraft.overworld().shouldTickBlocksAt(ChunkPos.pack(pos))));
        server.runCommand("fill " + (trellis.getX() - CLEAR) + " " + GROUND + " " + (trellis.getZ() - CLEAR) + " " + (trellis.getX() + CLEAR) + " " + GROUND + " "
                + (trellis.getZ() + CLEAR) + " grass_block");
        context.waitTicks(3);
    }

    private static void garden(ClientGameTestContext context, TestServerContext server, int garden)
    {
        var raised = GARDENS.get(garden);
        var trellis = trellis(garden);
        ground(context, server, trellis);
        server.runCommand("execute as @a positioned " + (trellis.getX() + 0.5) + " " + CELL + " " + (trellis.getZ() - 5.5) + " run tp @s ~ ~ ~ 0 0");
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart glebe bower " + raised.first.id() + (raised.second == null ? "" : " " + raised.second.id()));
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).bowers().told(trellis).does().contains(raised.first)),
                "the command raised no " + raised.name() + " at " + trellis);
        expect(raised.second == null || server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).bowers().told(trellis).does().contains(raised.second)),
                "its creepers add no " + raised.second + ": " + told(server, trellis));
        if (garden == 0)
            sickle(context, server, trellis);
        jade(context, server, trellis, raised.first.id(), "glebe-bower-jade-" + raised.name());

        hideGui(context, true);
        var at = Vec3.atBottomCenterOf(trellis);
        for (var time : new String[] { "noon", "midnight" })
        {
            freezeTime(server, time);
            context.waitTicks(5);
            aimFrom(context, server, at.x + 5.5, CELL + 3.6, at.z - 8.5, at.x - 0.8, CELL + 1, at.z);
            context.takeScreenshot("glebe-bower-" + raised.name() + "-" + time);
            aimFrom(context, server, at.x + 0.9, CELL + 0.1, at.z - 1.7, at.x, CELL + 0.75, at.z);
            context.takeScreenshot("glebe-bower-trellis-" + raised.name() + "-" + time);
        }
        freezeTime(server, "noon");
        if (garden == 0)
        {
            var inside = server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).bowers().floorOf(trellis).stream().map(BlockPos::of)
                    .min(java.util.Comparator.comparingInt(BlockPos::getX)).orElseThrow());
            aimFrom(context, server, inside.getX() + 0.5, CELL, inside.getZ() + 0.5, at.x, CELL + 1, at.z);
            context.takeScreenshot("glebe-bower-from-within");
        }
        // A sweep past the Trellis, where vines, bars and blossoms lie close over one another
        server.runCommand("tick freeze");
        if (garden == 1)
            for (int step = 0; step < 5; step++)
            {
                aimFrom(context, server, at.x + 1.4 - step * 0.25, CELL + 0.4 + step * 0.1, at.z - 1.6, at.x, CELL + 0.7, at.z, 2);
                context.takeScreenshot("glebe-bower-sweep-" + step);
            }
        server.runCommand("tick unfreeze");
        if (!raised.first.rests())
            for (int drops = 1; drops <= GlebeBalance.DEW_HOLDS; drops++)
            {
                aimFrom(context, server, at.x + 0.9, CELL + 0.1, at.z - 1.7, at.x, CELL + 0.75, at.z);
                server.runCommand("execute as @a at @s run voidheart glebe bower dew " + drops);
                context.waitTicks(5);
                int hung = server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).bowers().told(trellis).drops());
                expect(hung == drops, hung + " drops hang there rather than " + drops);
                context.takeScreenshot("glebe-bower-dew-" + raised.first.id() + "-" + drops);
            }
        hideGui(context, false);
    }

    private static void sickle(ClientGameTestContext context, TestServerContext server, BlockPos trellis)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE)));
        hideGui(context, true);
        // From under the leaves, which hide the floor from over them
        aimFrom(context, server, trellis.getX() - 3.5, CELL, trellis.getZ() - 1.2, trellis.getX() + 0.5, CELL + 0.8, trellis.getZ() + 0.5);
        waitForClient(context, 60, "looking at the Trellis with the sickle outlined nothing", minecraft -> GlebeOutlineRender.edgeCount() > 0);
        context.waitTicks(15);
        context.takeScreenshot("glebe-bower-sickle");
        hideGui(context, false);
        server.runCommand("clear @a");
        context.waitTicks(5);
    }

    private static void jade(ClientGameTestContext context, TestServerContext server, BlockPos trellis, String bower, String picture)
    {
        look(context, server, trellis);
        seen(context, trellis, "the bower " + bower, data -> data.getStringOr("bowers", "").startsWith(bower));
        expect(!JadeSeen.cellData.getBooleanOr("asleep", true), "Jade was told a bower on a Dark carpet sleeps");
        context.waitTicks(5);
        context.takeScreenshot(picture);
    }

    /** Waits until Jade shows the Trellis with what is looked for, telling what it showed instead when it never does. */
    private static void seen(ClientGameTestContext context, BlockPos trellis, String what, java.util.function.Predicate<net.minecraft.nbt.CompoundTag> data)
    {
        try
        {
            context.waitFor(minecraft -> trellis.equals(JadeSeen.shown) && JadeSeen.cellData != null && data.test(JadeSeen.cellData), 400);
        }
        catch (AssertionError error)
        {
            throw new AssertionError("Jade never told " + what + " at " + trellis + ", it showed "
                    + context.computeOnClient(minecraft -> (JadeSeen.shown == null ? "nothing" : JadeSeen.shown + " " + minecraft.level.getBlockState(JadeSeen.shown))
                    + ", told " + JadeSeen.cellData), error);
        }
    }

    private static void look(ClientGameTestContext context, TestServerContext server, BlockPos trellis)
    {
        JadeSeen.shown = null;
        JadeSeen.cellData = null;
        // From over what grows round it, which Jade would name instead
        aimFrom(context, server, trellis.getX() + 0.9, CELL + 0.6, trellis.getZ() - 1.2, trellis.getX() + 0.5, CELL + 0.95, trellis.getZ() + 0.4);
    }

    /** Gardens not bowers yet: one of carpet and leaves alone, then with stalks that match nothing over it, and a bower whose carpet's feed is gone. */
    private static void begun(ClientGameTestContext context, TestServerContext server)
    {
        var trellis = trellis(GARDENS.size());
        ground(context, server, trellis);
        // Bare where the Trellis is looked at from, or now and then a stalk comes up in the way
        server.runCommand("fill " + trellis.getX() + " " + GROUND + " " + (trellis.getZ() - 2) + " " + trellis.getX() + " " + GROUND + " " + (trellis.getZ() - 1) + " smooth_stone");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            var owner = player(minecraft).getUUID();
            level.setBlockAndUpdate(trellis, GlebeContent.TRELLIS.defaultBlockState());
            state.setTrellis(trellis, owner);
            state.plant(level, strain(Allele.CANOPY, Allele.LIGHT, Allele.NOTHING, Allele.SNARING), trellis.offset(-4, 2, 0), owner);
            state.plant(level, strain(Allele.CARPET, Allele.DARK, Allele.NOTHING, Allele.INERT), trellis.offset(-3, 0, 1), owner);
            state.grow(level, 200);
        });
        lacks(context, server, trellis, "stalks", "glebe-bower-jade-lacks-stalks");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            for (var at : List.of(trellis.offset(3, 0, 0), trellis.offset(3, 0, 3)))
            {
                // The carpet may have come this far
                level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
                state.plant(level, strain(Allele.STALK, Allele.LIGHT, Allele.FRUIT, Allele.INERT), at, player(minecraft).getUUID());
            }
            state.grow(level, 200);
        });
        lacks(context, server, trellis, "match", "glebe-bower-jade-lacks-match");

        // One on a watered carpet, its water then filled in
        var asleep = trellis(GARDENS.size() + 1);
        ground(context, server, asleep);
        server.runCommand("fill " + (asleep.getX() - 7) + " " + GROUND + " -3 " + (asleep.getX() - 1) + " " + GROUND + " -3 water");
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> BowerGarden.raise(minecraft.overworld(), player(minecraft).getUUID(), asleep, Bower.LENT, null, Allele.WATER)),
                "no bower stood on a watered carpet: " + told(server, asleep));
        expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).bowers().told(asleep).awake()), "a bower on a watered carpet sleeps");
        server.runCommand("fill " + (asleep.getX() - 7) + " " + GROUND + " -3 " + (asleep.getX() - 1) + " " + GROUND + " -3 grass_block");
        waitFor(context, server, 3 * GlebeBalance.STEP_TICKS, () -> "its water gone the bower tells " + told(server, asleep), minecraft ->
                !GlebeState.get(minecraft.overworld()).bowers().told(asleep).awake());
        expect(server.computeOnServer(minecraft -> !GlebeState.get(minecraft.overworld()).bowers().told(asleep).does().isEmpty()), "its water gone the bower no longer stands");
        look(context, server, asleep);
        seen(context, asleep, "that the bower sleeps", data -> data.getBooleanOr("asleep", false));
        context.waitTicks(5);
        context.takeScreenshot("glebe-bower-jade-asleep");
    }

    private static String told(TestServerContext server, BlockPos trellis)
    {
        return server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).bowers().told(trellis).toString());
    }

    private static void lacks(ClientGameTestContext context, TestServerContext server, BlockPos trellis, String lack, String picture)
    {
        look(context, server, trellis);
        waitFor(context, server, 3 * GlebeBalance.STEP_TICKS, () -> "a garden lacking " + lack + " tells " + told(server, trellis), minecraft ->
                GlebeState.get(minecraft.overworld()).bowers().told(trellis).lacks().stream().anyMatch(one -> one.name().equalsIgnoreCase(lack)));
        seen(context, trellis, "a garden lacking " + lack, data -> data.getStringOr("lacks", "").contains(lack));
        context.waitTicks(5);
        context.takeScreenshot(picture);
    }

    private static Genome strain(Allele habit, Allele feed, Allele yield, Allele temper)
    {
        return Genome.pure(habit, Allele.RUNNER, feed, yield, temper, Allele.YIELDS, Allele.FIXED);
    }

    private static void herbal(ClientGameTestContext context, TestServerContext server)
    {
        // Back to a gardener with two of them raised, and strains to raise some of the others with
        server.runCommand("execute as @a at @s run voidheart glebe herbal forget");
        server.runOnServer(minecraft ->
        {
            Herbals.planted(player(minecraft), strain(Allele.CANOPY, Allele.LIGHT, Allele.NOTHING, Allele.HUNGRY), null);
            Herbals.planted(player(minecraft), strain(Allele.CANOPY, Allele.WATER, Allele.NOTHING, Allele.HUNGRY), null);
            Herbals.planted(player(minecraft), strain(Allele.STALK, Allele.LIGHT, Allele.FRUIT, Allele.INERT), null);
            Herbals.planted(player(minecraft), strain(Allele.CREEPER, Allele.LIGHT, Allele.NOTHING, Allele.SOPORIFIC), null);
            Herbals.raised(minecraft, player(minecraft).getUUID(), List.of(Bower.LENT, Bower.LONG_STEEPING));
        });
        waitForClient(context, 60, "the Herbal wasn't written anew", minecraft -> ClientHerbal.get().bowers().equals(java.util.Set.of(Bower.LENT, Bower.LONG_STEEPING))
                && ClientHerbal.get().grown().size() == 4);
        context.waitTicks(5);
        context.takeScreenshot("glebe-bower-overlay");
        resize(context, 1280, 720, 2);
        open(context);
        expect(value(context, HerbalScreen::bowersTabMiddle) != null, "the bowers' page doesn't show once The Bower is studied");
        click(context, value(context, HerbalScreen::bowersTabMiddle));
        context.takeScreenshot("bowers-none-picked");
        for (var bower : List.of(Bower.LENT, Bower.LONG_STEEPING, Bower.POPPIED_REST))
        {
            click(context, value(context, screen -> screen.bowerMiddle(bower)));
            expect(value(context, HerbalScreen::pickedBower) == bower, "a click on " + bower + " picked " + value(context, HerbalScreen::pickedBower));
            hover(context, new int[] { 2, 2 });
            context.takeScreenshot("bowers-" + bower.id());
        }

        // The arrows reach every one, each in view, in the smallest window
        resize(context, 854, 480, 2);
        for (int i = 0; i < Bower.values().length; i++)
            context.getInput().pressKey(InputConstants.KEY_LEFT);
        for (var bower : Bower.values())
        {
            expect(value(context, HerbalScreen::pickedBower) == bower, "the arrows came to " + value(context, HerbalScreen::pickedBower) + " and not " + bower);
            expect(value(context, screen -> screen.inList(screen.bowerMiddle(bower))), bower + " was picked out of view");
            if (bower == Bower.LENT)
                context.takeScreenshot("bowers-small");
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
        }
        resize(context, 640, 480, 2);
        context.takeScreenshot("bowers-narrow");
        resize(context, 1920, 1080, 3);
        context.takeScreenshot("bowers-large");
        resize(context, 1280, 720, 2);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        context.waitTicks(3);
    }

    private static void scene(ClientGameTestContext context, TestServerContext server)
    {
        var research = id("the_bower");
        var all = ResearchScenes.all(research);
        expect(all.size() == 1, "The Bower has " + all.size() + " scenes");
        var scene = all.getFirst();
        var language = Language.getInstance();
        expect(language.has(scene.titleKey()), "the scene has no title, " + scene.titleKey());
        for (int step = 0; step < scene.steps().size(); step++)
            expect(language.has(scene.textKey(step)), "a step has no text, " + scene.textKey(step));
        var timeline = scene.timeline(key -> 0);
        for (int tick = 0; tick <= timeline.total() + 1; tick++)
            SceneFrame.of(scene, timeline, tick);

        tp(server, LECTERN.getX() + 0.5, CELL, LECTERN.getZ() - 2.5);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.level().setBlockAndUpdate(LECTERN, Blocks.LECTERN.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
            useOn(player, LECTERN);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player, LECTERN);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen, 200);
        context.waitTicks(30);
        resize(context, 854, 480, 2);
        context.runOnClient(client -> screen(client).showScene(research));
        context.waitTicks(3);
        hover(context, new int[] { 2, 2 });
        for (int step = 0; step < scene.steps().size(); step++)
        {
            int held = step;
            int length = scene.steps().get(step).ticks();
            for (int part = 1; part <= 2; part++)
            {
                int offset = length * part / 2 - 2;
                context.runOnClient(client -> screen(client).holdScene(held, offset));
                context.waitTicks(2);
                context.takeScreenshot("glebe-bower-scene-step" + step + "-" + part);
            }
        }
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }

    private static void open(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
    }

    private static <T> T value(ClientGameTestContext context, Function<HerbalScreen, T> read)
    {
        return context.computeOnClient(minecraft -> read.apply((HerbalScreen) minecraft.gui.screen()));
    }
}
