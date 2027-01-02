package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.screen.WarLeanScreen;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A player uses a table with a war on it with an empty hand and leans over it: their view glides above it while they stay where they are, whatever they
 * point at is told, the chronicle is the server's, and the view goes back once they leave, are struck, are moved or the war ends.
 */
public class ConquestLeanClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final BlockPos TABLE      = new BlockPos(0, Y, 0);
    private static final BlockPos ANCHOR     = TABLE.offset(-1, 0, -1);
    private static final Vec3     STANDS     = new Vec3(0.5, Y, 3.1);
    private static final int      SHOWN_WAIT = 1200;
    private static final int      GLIDE      = 20;
    private static final int      WIDE       = 1280;
    private static final int      HIGH       = 720;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = saveClient(context);
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("fill -9 " + FLAT_GROUND + " -9 9 " + FLAT_GROUND + " 9 voidheart:voidstone_bricks");
                server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
                resize(context, WIDE, HIGH, 2);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, false);
                table(context, server);
                onlyWithAnEmptyHand(context, server);
                hears(context);
                glides(context, server);
                points(context, server);
                reads(context, server);
                moves(context, server);
                sizes(context, server);
                leaves(context, server);
                goingBadly(context, server);
                losesIt(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void table(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
            player.getInventory().setSelectedSlot(0);
            useOn(player, TABLE);
        });
        server.runCommand("execute as @a run voidheart conquest war start middling 1 verdant feudal strong");
        server.runCommand("execute as @a run voidheart conquest war skip 25");
        context.waitFor(minecraft -> WarTables.describe(ANCHOR).contains("land shown"), SHOWN_WAIT);
        context.waitTicks(60);
    }

    private static void stand(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, STANDS.x, STANDS.y, STANDS.z, 0.5, Y + 0.7, 0.8, 6);
    }

    private static void onlyWithAnEmptyHand(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, new ItemStack(Items.STICK)));
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        expectClient(context, "With something in hand nobody leans over the table", minecraft -> !WarLean.leaning());
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, ItemStack.EMPTY));
        context.waitTicks(6);
    }

    private static void lean(ClientGameTestContext context)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(1);
        expectClient(context, "Using the table with an empty hand should lean over it", minecraft -> minecraft.gui.screen() instanceof WarLeanScreen);
        context.getInput().setCursorPos(4, 4);
    }

    private static void hears(ClientGameTestContext context)
    {
        try (var heard = HeardSounds.listen(context, List.of(VoidHeartSounds.DOMINION_LENS_LEAN, VoidHeartSounds.DOMINION_LENS_RISE)))
        {
            rest(context);
            heard.waitFor(VoidHeartSounds.DOMINION_LENS_LEAN, 1, "Somebody leaned over the table unheard");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            waitForClient(context, GLIDE * 2, "The view should go back", minecraft -> !WarLean.leaning());
            expect(heard.pitches(VoidHeartSounds.DOMINION_LENS_RISE).size() == 1, "The lens should be heard drawing back once, not " + heard.pitches(VoidHeartSounds.DOMINION_LENS_RISE).size());
        }
        context.waitTicks(6);
    }

    private static void rest(ClientGameTestContext context)
    {
        lean(context);
        waitForClient(context, GLIDE, "The view should come to rest over the table", minecraft -> screen(minecraft).lean().over());
        context.waitTicks(4);
    }

    private static WarLeanScreen screen(Minecraft minecraft)
    {
        if (minecraft.gui.screen() instanceof WarLeanScreen screen)
            return screen;
        throw new AssertionError("The player should still be leaning over the table, found " + minecraft.gui.screen());
    }

    private static Vec3 eye(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> minecraft.gameRenderer.mainCamera().position());
    }

    private static void glides(ClientGameTestContext context, TestServerContext server)
    {
        shot(context, "before");
        var before = eye(context);
        lean(context);
        for (int moment = 0; moment < 4; moment++)
        {
            shot(context, "glide-" + moment);
            context.waitTicks(2);
        }
        waitForClient(context, GLIDE, "The view should come to rest over the table", minecraft -> screen(minecraft).lean().over());
        context.waitTicks(8);
        shot(context, "over");
        var over = eye(context);
        expect(over.y > before.y && Math.abs(over.z - 0.5) < Math.abs(before.z - 0.5), "The view should be higher and nearer the table's middle, was " + over);
        expectClient(context, "The HUD should be put away", minecraft -> minecraft.gui.hud.isHidden());
        expectClient(context, "The player should stay where they stood", minecraft -> minecraft.player.position().distanceTo(STANDS) < 0.1);
    }

    private static int[] at(ClientGameTestContext context, int territory)
    {
        return context.computeOnClient(minecraft ->
        {
            var seen = screen(minecraft).lean().seen(territory);
            var window = minecraft.getWindow();
            return new int[] { (int) ((seen.x + 1) / 2 * window.getGuiScaledWidth()), (int) ((1 - seen.y) / 2 * window.getGuiScaledHeight()) };
        });
    }

    private static int pointed(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).pointed());
    }

    private static WarSight sight(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> WarSight.of(Wars.of(player(minecraft).getUUID()).war()));
    }

    private static int territory(WarSight sight, Function<WarSight.Field, Boolean> which, int otherwise)
    {
        return IntStream.range(0, sight.fields().size()).filter(index -> which.apply(sight.fields().get(index))).findFirst().orElse(otherwise);
    }

    private static void points(ClientGameTestContext context, TestServerContext server)
    {
        for (int minute = 0; minute < 30 && sight(server).fields().stream().noneMatch(WarSight.Field::fought); minute++)
        {
            server.runCommand("execute as @a run voidheart conquest war skip 1");
            context.waitTicks(1);
        }
        context.waitTicks(20);
        var sight = sight(server);
        int found = 0;
        for (int territory = 0; territory < sight.fields().size(); territory++)
        {
            hover(context, at(context, territory));
            found += pointed(context) == territory ? 1 : 0;
        }
        expect(found >= sight.fields().size() * 0.85, "Pointing at a territory's middle should find it, found " + found + " of " + sight.fields().size());

        int landing = WorldPlan.of(sight.spec()).landing();
        point(context, "landing", landing);
        point(context, "fought", territory(sight, WarSight.Field::fought, landing));
        point(context, "walled", territory(sight, WarSight.Field::walled, landing));
        point(context, "mist", territory(sight, field -> !field.seen(), landing));
        point(context, "held", territory(sight, field -> field.held() && field.steeped() < 1, landing));
    }

    private static void point(ClientGameTestContext context, String name, int territory)
    {
        hover(context, at(context, territory));
        context.waitTicks(6);
        shot(context, "point-" + name);
    }

    private static void reads(ClientGameTestContext context, TestServerContext server)
    {
        int told = server.computeOnServer(minecraft -> Wars.of(player(minecraft).getUUID()).war().chronicle().size());
        expect(told > 20, "The war should have something to tell, told " + told);
        waitForClient(context, 60, "The table should have heard all " + told + " reports", minecraft -> screen(minecraft).lean().chronicle().heard() >= told);
        hover(context, context.computeOnClient(minecraft -> screen(minecraft).firstPlaced()));
        context.waitTicks(6);
        expect(pointed(context) != WorldPlan.OUTSIDE, "Pointing at a line should light the place it tells of");
        shot(context, "line");
        context.getInput().scroll(-3);
        context.waitTicks(3);
        expectClient(context, "The chronicle should scroll", minecraft -> screen(minecraft).scrolled() > 0);
        shot(context, "scrolled");
        context.getInput().scroll(30);
        context.waitTicks(3);
        expectClient(context, "It should scroll back to its latest", minecraft -> screen(minecraft).scrolled() == 0);
    }

    private static void moves(ClientGameTestContext context, TestServerContext server)
    {
        int landing = WorldPlan.of(sight(server).spec()).landing();
        var far = eye(context);
        hover(context, at(context, landing));
        for (int notch = 0; notch < 4; notch++)
            context.getInput().scroll(1);
        context.waitTicks(16);
        expect(eye(context).y < far.y - 0.3, "The wheel should bring the view closer");
        expect(pointed(context) == landing, "What was under the pointer should stay there as it comes closer");
        shot(context, "close");

        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        var from = at(context, landing);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        for (int step = 1; step <= 5; step++)
        {
            context.getInput().setCursorPos((from[0] - step * 12) * scale, (from[1] - step * 8) * scale);
            context.waitTicks(1);
        }
        context.waitTicks(12);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        var to = at(context, landing);
        expect(Math.abs(to[0] - from[0] + 60) < 8 && Math.abs(to[1] - from[1] + 40) < 8,
                "The land should follow the pointer that holds it, went from %s %s to %s %s".formatted(from[0], from[1], to[0], to[1]));
        shot(context, "dragged");

        click(context, context.computeOnClient(minecraft -> screen(minecraft).firstPlaced()));
        context.waitTicks(16);
        shot(context, "line-followed");
        for (int notch = 0; notch < 12; notch++)
            context.getInput().scroll(-1);
        hover(context, at(context, landing));
        for (int notch = 0; notch < 12; notch++)
            context.getInput().scroll(-1);
        context.waitTicks(16);
        expect(eye(context).distanceTo(far) < 0.05, "Going back out should show the whole land again");
    }

    private static void sizes(ClientGameTestContext context, TestServerContext server)
    {
        int landing = WorldPlan.of(sight(server).spec()).landing();
        for (int scale : new int[] { 1, 3, 4 })
        {
            resize(context, scale == 4 ? 1920 : WIDE, scale == 4 ? 1080 : HIGH, scale);
            context.waitTicks(4);
            hover(context, at(context, landing));
            context.waitTicks(6);
            context.takeScreenshot("conquest-lean-gui-" + scale);
        }
        resize(context, WIDE, HIGH, 2);
        freezeTime(server, "noon");
        context.waitTicks(10);
        shot(context, "day");
        freezeTime(server, "midnight");
    }

    private static void leaves(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);
        shot(context, "leaving");
        backInPlace(context, "Escape");
        rest(context);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        backInPlace(context, "a second use");
        shot(context, "after");
        context.waitTicks(10);
        expectClient(context, "Leaving by a second use must not lean over the table again", minecraft -> !WarLean.leaning());
    }

    /** Another war, going badly against walls, looked at from the table's east side. */
    private static void goingBadly(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart conquest war start middling 8 highland feudal mixed");
        server.runCommand("execute as @a run voidheart conquest war skip 70");
        aimFrom(context, server, 3.1, Y, 0.5, 0.8, Y + 0.7, 0.5, 6);
        waitForClient(context, SHOWN_WAIT, "The other war should be shown", minecraft -> WarTables.describe(ANCHOR).contains("land shown")
                && WarTables.second(ANCHOR) >= 70 * 60);
        context.waitTicks(60);
        rest(context);
        expectClient(context, "From the east side the west should be up", minecraft -> screen(minecraft).lean().facing() == 1);
        var sight = sight(server);
        int landing = WorldPlan.of(sight.spec()).landing();
        context.waitTicks(20);
        point(context, "badly-walled", territory(sight, WarSight.Field::walled, landing));
        point(context, "badly-fought", territory(sight, WarSight.Field::fought, landing));
        hover(context, context.computeOnClient(minecraft -> screen(minecraft).firstPlaced()));
        context.waitTicks(6);
        shot(context, "badly-line");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        backInPlace(context, "Escape");
        stand(context, server);
    }

    private static void backInPlace(ClientGameTestContext context, String by)
    {
        waitForClient(context, GLIDE * 2, "The view should go back after " + by, minecraft -> !WarLean.leaning());
        context.waitTicks(2);
        expectClient(context, "No screen should be left after " + by, minecraft -> minecraft.gui.screen() == null);
        expectClient(context, "The view should be the player's own again after " + by, minecraft ->
                minecraft.gameRenderer.mainCamera().position().distanceTo(minecraft.player.getEyePosition()) < 0.05);
    }

    private static void losesIt(ClientGameTestContext context, TestServerContext server)
    {
        rest(context);
        server.runCommand("damage @p 2");
        backInPlace(context, "a blow");
        heal(server);
        context.waitTicks(20);
        rest(context);
        tp(server, STANDS.x + 3, STANDS.y, STANDS.z);
        backInPlace(context, "being moved away");
        stand(context, server);
        rest(context);
        server.runCommand("execute as @a run voidheart conquest war stop");
        waitForClient(context, SHOWN_WAIT, "The view should go back once the war is gone", minecraft -> !WarLean.leaning());
        backInPlace(context, "the war's end");
    }

    private static void heal(TestServerContext server)
    {
        server.runOnServer(GameTestKit::heal);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("conquest-lean-" + name).withSize(WIDE, HIGH));
    }
}
