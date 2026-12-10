package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import net.voxelindustry.voidheart.client.curse.MatinsCurse;
import net.voxelindustry.voidheart.common.curse.CorruptionBalance;
import net.voxelindustry.voidheart.common.curse.CurseGrades;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Lying down in a small dim bedroom at night with corruption past what the player bears strikes them in bed. The sleep darkens the screen, then lifts
 * on a black sky with nothing heard and no leaving the bed, the figure stands bowed at the foot of the bed, turns of the head are kept within a head's
 * reach, it leans in until its face is before the player's, all goes black on a breath, and the night passes. A figure with a wall behind the bed
 * stands on its foot instead, and leaving the bed before the dream ends the curse.
 */
public class MatinsClientTest implements FabricClientGameTest
{
    private static final int      F    = FLAT_FEET;
    private static final BlockPos HEAD = new BlockPos(0, F, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set midnight");
            server.runCommand("gamerule advance_time true");
            server.runCommand("gamemode creative @a");
            clearArea(server, 0);
            buildBedroom(server);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, false);
            context.waitTicks(20);

            testDream(context, server);
            testStandsOnTheBedAgainstAWall(context, server);
            testLeavingTheBedEndsIt(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    /**
     * A plank room three blocks high inside, a bed with its head to the north, a window past its foot and two dim candles.
     */
    private static void buildBedroom(TestServerContext server)
    {
        server.runCommand("fill -3 " + (F - 1) + " -2 3 " + (F + 3) + " 4 spruce_planks hollow");
        server.runCommand("fill -1 " + (F + 1) + " 4 1 " + (F + 2) + " 4 glass");
        server.runCommand("setblock 0 " + F + " 0 red_bed[facing=north,part=head]");
        server.runCommand("setblock 0 " + F + " 1 red_bed[facing=north,part=foot]");
        server.runCommand("setblock 2 " + F + " 3 candle[candles=2,lit=true]");
        server.runCommand("setblock -2 " + F + " -1 candle[candles=2,lit=true]");
    }

    private static void lieDown(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 1.5 " + F + " 0.5");
        context.waitTicks(2);
        server.runOnServer(minecraft -> useOn(player(minecraft), HEAD));
        waitFor(context, server, 10, "Expected the player to lie down in the bed", minecraft -> player(minecraft).isSleeping());
    }

    private static void getUp(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).stopSleepInBed(true, true));
        context.waitFor(minecraft -> !minecraft.player.isSleeping(), 20);
        context.waitTicks(15);
    }

    private void testDream(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("voidheart corruption set " + CurseKind.MATINS.grade() + " @a");
        float chance = server.computeOnServer(minecraft -> Math.min(CorruptionBalance.BED_CHANCE_CAP,
                Curses.strikeChance(player(minecraft)) * CurseGrades.weight(CurseKind.MATINS.grade(), CurseKind.MATINS.grade()) * CorruptionBalance.BED_ROLLS));
        expect(chance > 0, "Expected corruption at the curse's grade past what a new player bears");

        // Lying down is one roll; keep lying down until it strikes, which at this chance all but surely happens well within the tries
        int tries = (int) Math.ceil(Math.log(1e-4) / Math.log(1 - chance));
        boolean struck = false;
        for (int attempt = 0; attempt < tries && !struck; attempt++)
        {
            lieDown(context, server);
            context.waitTicks(2);
            struck = server.computeOnServer(minecraft -> Curses.running(player(minecraft)) == CurseKind.MATINS);
            if (!struck)
                getUp(context, server);
        }
        expect(struck, "Expected lying down to strike within " + tries + " tries at a chance of " + chance);

        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).isDreaming(), 200);
        context.waitTicks(2);
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen() == null), "Expected no bed screen, nor its leave button, in the dream");
        expect(server.computeOnServer(minecraft -> player(minecraft).isSleeping() && player(minecraft).getSleepTimer() >= 100
                && !player(minecraft).isSleepingLongEnough()), "Expected the server to hold the sleeper's night");
        expect(context.computeOnClient(minecraft -> CurseHooks.blackSky()), "Expected the sky blacked out");
        expect(context.computeOnClient(minecraft -> CurseHooks.heard(null, SoundSource.HOSTILE) == 0 && CurseHooks.heard(null, SoundSource.BLOCKS) == 0),
                "Expected the world unheard");
        var feet = context.computeOnClient(minecraft -> curse(minecraft).feet());
        expect(Math.abs(feet.z - 2.5) < 0.01 && Math.abs(feet.y - F) < 0.01, "Expected it to stand past the foot of the bed, it stands at " + feet);
        float ceiling = context.computeOnClient(minecraft -> curse(minecraft).ceiling());
        expect(Math.abs(ceiling - 3) < 0.01, "Expected the ceiling three blocks over it, found " + ceiling);

        stepTo(context, server, MatinsCurse.HOLD_TICKS + MatinsCurse.WAKE_TICKS + 5);
        context.takeScreenshot("matins-01-awake");
        CurseViews.view(context, server, -1.6, F + 1.6, -1.2, 0.5, F + 1.4, 2.4, "matins-02-standing-side");
        float basePitch = context.computeOnClient(minecraft -> minecraft.player.getXRot());
        float baseYaw = context.computeOnClient(minecraft -> minecraft.player.getYRot());
        float bedPitch = context.computeOnClient(minecraft -> minecraft.gameRenderer.mainCamera().xRot());
        turnHead(context, baseYaw, basePitch - 45);
        float lookPitch = context.computeOnClient(minecraft -> minecraft.gameRenderer.mainCamera().xRot());
        expect(lookPitch < bedPitch - 40, "Expected the view to look up with the head, it went from " + bedPitch + " to " + lookPitch);
        context.takeScreenshot("matins-03-look-up");
        turnHead(context, baseYaw + 60, basePitch);
        context.takeScreenshot("matins-04-turn");
        turnHead(context, baseYaw, basePitch);
        server.runCommand("tick unfreeze");

        // Turned too far, the view stops where a head stops
        turnHead(context, baseYaw + 150, basePitch);
        context.waitTicks(3);
        float yawAfter = context.computeOnClient(minecraft -> minecraft.player.getYRot());
        expect(Math.abs(yawAfter - (baseYaw + 70)) < 1, "Expected the head's turn held within its reach, it turned to " + (yawAfter - baseYaw));
        turnHead(context, baseYaw, basePitch);

        stepTo(context, server, MatinsCurse.LEAN_AT + MatinsCurse.LEAN_TICKS / 2);
        context.takeScreenshot("matins-05-leaning");
        CurseViews.view(context, server, -1.6, F + 1.6, -1.2, 0.5, F + 1.2, 1.5, "matins-06-leaning-side");
        server.runCommand("tick unfreeze");

        stepTo(context, server, MatinsCurse.CUT_AT - 3);
        context.takeScreenshot("matins-07-face");
        var eyes = context.computeOnClient(minecraft -> curse(minecraft).eyes());
        var head = context.computeOnClient(minecraft -> curse(minecraft).headWorld(0));
        expect(eyes.distanceTo(head) < 0.9, "Expected its face just before the sleeper's eyes, it is " + eyes.distanceTo(head) + " away");
        CurseViews.view(context, server, -1.6, F + 1.6, -1.2, 0.5, F + 1.0, 1.0, "matins-08-face-side");
        server.runCommand("tick unfreeze");

        stepTo(context, server, MatinsCurse.CUT_AT + 2);
        context.takeScreenshot("matins-09-black");
        expect(context.computeOnClient(minecraft -> curse(minecraft).breath() != null), "Expected one breath at the cut");
        server.runCommand("tick unfreeze");

        context.waitFor(minecraft -> curse(minecraft) == null, 200);
        waitFor(context, server, 40, "Expected the night to pass once the dream was over", minecraft -> !player(minecraft).isSleeping());
        expect(server.computeOnServer(minecraft -> Curses.running(player(minecraft)) == null), "Expected the curse over on the server");
        expect(server.computeOnServer(minecraft -> !minecraft.overworld().isDarkOutside()), "Expected the real morning after the dream");
        expect(context.computeOnClient(minecraft -> !(minecraft.gui.screen() instanceof InBedChatScreen)), "Expected the bed screen gone on waking");
        context.waitTicks(15);
        context.takeScreenshot("matins-10-morning");
    }

    private void testStandsOnTheBedAgainstAWall(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("time set midnight");
        server.runCommand("fill -2 " + F + " 2 2 " + (F + 2) + " 2 spruce_planks");
        lieDown(context, server);
        server.runCommand("voidheart curse trigger matins @a");
        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).isDreaming(), 200);
        var feet = context.computeOnClient(minecraft -> curse(minecraft).feet());
        expect(Math.abs(feet.z - 1.5) < 0.01 && feet.y > F + 0.5, "Expected it to stand on the foot of the bed against the wall, it stands at " + feet);

        stepTo(context, server, MatinsCurse.HOLD_TICKS + MatinsCurse.WAKE_TICKS + 5);
        context.takeScreenshot("matins-11-on-bed");
        CurseViews.view(context, server, -1.8, F + 1.5, -1.3, 0.5, F + 1.4, 1.5, "matins-12-on-bed-side");
        server.runCommand("tick unfreeze");
        stepTo(context, server, MatinsCurse.CUT_AT - 3);
        context.takeScreenshot("matins-13-on-bed-face");
        var eyes = context.computeOnClient(minecraft -> curse(minecraft).eyes());
        var head = context.computeOnClient(minecraft -> curse(minecraft).headWorld(0));
        expect(eyes.distanceTo(head) < 0.9, "Expected its face over the sleeper's eyes from the bed, it is " + eyes.distanceTo(head) + " away");
        CurseViews.view(context, server, -1.8, F + 1.5, -1.3, 0.5, F + 1.0, 0.8, "matins-14-on-bed-face-side");
        server.runCommand("tick unfreeze");

        server.runCommand("voidheart curse stop @a");
        context.waitFor(minecraft -> curse(minecraft) == null, 20);
        getUp(context, server);
        server.runCommand("fill -2 " + F + " 2 2 " + (F + 2) + " 2 air");
    }

    private void testLeavingTheBedEndsIt(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("time set midnight");
        lieDown(context, server);
        server.runCommand("voidheart curse trigger matins @a");
        context.waitFor(minecraft -> curse(minecraft) != null, 20);
        context.waitTicks(20);
        expect(context.computeOnClient(minecraft -> !curse(minecraft).isDreaming()), "Expected the dream not yet begun");
        getUp(context, server);
        context.waitFor(minecraft -> curse(minecraft) == null, 40);
        waitFor(context, server, 20, "Expected leaving the bed to end the curse on the server", minecraft -> Curses.running(player(minecraft)) == null);
    }

    /**
     * Runs the dream to the given tick past its start, then freezes it there.
     */
    private static void stepTo(ClientGameTestContext context, TestServerContext server, int since)
    {
        context.waitFor(minecraft -> curse(minecraft).sinceDream() >= since, since + 60);
        server.runCommand("tick freeze");
        context.waitTicks(2);
    }

    private static void turnHead(ClientGameTestContext context, float yaw, float pitch)
    {
        context.runOnClient(minecraft ->
        {
            var player = minecraft.player;
            player.setYRot(yaw);
            player.yRotO = yaw;
            player.setXRot(pitch);
            player.xRotO = pitch;
        });
        context.waitTicks(2);
    }

    private static @Nullable MatinsCurse curse(Minecraft minecraft)
    {
        return CurseViews.curse(minecraft, MatinsCurse.class);
    }
}
