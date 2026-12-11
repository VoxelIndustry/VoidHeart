package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.curse.CreedCurse;
import net.voxelindustry.voidheart.common.curse.CreedSite;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.CurseTimings;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.atomic.AtomicInteger;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * In a shut stone hall at noon with spruce about, the view drifts toward a dark stretch of wall; given in to, a spruce door stands ajar there and
 * shuts as the player comes, then is gone. A second time, resisted, the edges of the screen darken toward the end.
 */
public class CreedClientTest implements FabricClientGameTest
{
    private static final int FLOOR = FLAT_FEET - 1;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            clearArea(server, 0);
            server.runCommand("fill -8 " + FLOOR + " -21 8 " + (FLAT_FEET + 5) + " 4 stone hollow");
            // Spruce here and there, so the door is made of it
            server.runCommand("fill -7 " + FLOOR + " -6 7 " + FLOOR + " 2 spruce_planks");
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);
            context.waitTicks(30);

            testGivenIn(context, server);
            testResisted(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private void testGivenIn(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("voidheart curse trigger creed @a");
        context.waitTicks(3);
        expectRunning(server, CurseKind.CREED, "the door curse");
        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).site() != null, 20);
        var site = context.computeOnClient(minecraft -> curse(minecraft).site());
        var doorway = new Vec3(site.doorX(), site.doorY(), site.doorZ());
        expect(context.computeOnClient(minecraft -> curse(minecraft).door().is(Blocks.SPRUCE_DOOR)), "Expected a door of the spruce about");
        // A little light by the doorway once it is chosen, so the captures show the door; still dark enough for the curse
        server.runCommand("setblock " + site.airX() + " " + (site.y() + 1) + " " + site.airZ() + " light[level=4]");

        // The view drifts toward it, a degree a tick at most
        double before = context.computeOnClient(minecraft -> off(minecraft, doorway));
        context.waitFor(minecraft -> curse(minecraft).age() >= CreedCurse.CREAK_AT + 40, 80);
        double after = context.computeOnClient(minecraft -> off(minecraft, doorway));
        expect(before - after > 15, "Expected the view pulled toward the wall, from " + before + " to " + after + " degrees off");
        expect(before - after < 40 * 1.5 + 2, "Expected the pull no faster than a degree a tick each way, it turned " + (before - after));

        // Given in to, a door stands ajar
        server.runCommand("execute anchored eyes run tp @a 0.5 " + FLAT_FEET + " 0.5 facing " + doorway.x + " " + doorway.y + " " + doorway.z);
        context.waitFor(minecraft -> curse(minecraft).givenIn(), CreedCurse.GIVE_IN_TICKS + 20);
        context.waitTicks(25);
        float ajar = context.computeOnClient(minecraft -> curse(minecraft).ajar());
        expect(ajar > CreedCurse.AJAR * 0.8F, "Expected the door ajar, it stands at " + ajar);
        context.takeScreenshot("creed-01-ajar");
        var face = new Vec3(site.faceX(), 0, site.faceZ());
        var right = new Vec3(site.faceZ(), 0, -site.faceX());
        var front = doorway.add(face.scale(3.2)).add(right.scale(1.4)).add(0, 0.6, 0);
        CurseViews.view(context, server, front.x, front.y, front.z, doorway.x, doorway.y, doorway.z, "creed-02-gap");
        var aside = doorway.add(face.scale(2.2)).add(right.scale(-2.6)).add(0, 0.4, 0);
        CurseViews.view(context, server, aside.x, aside.y, aside.z, doorway.x, doorway.y, doorway.z, "creed-03-aside");

        // It swings shut as the player comes, and latches a few steps off
        var near = doorway.add(face.scale(4.5));
        server.runCommand("execute anchored eyes run tp @a " + near.x + " " + FLAT_FEET + " " + near.z + " facing " + doorway.x + " " + doorway.y + " " + doorway.z);
        context.waitTicks(4);
        float closing = context.computeOnClient(minecraft -> curse(minecraft).ajar());
        expect(closing < ajar && closing > 0, "Expected the door swinging shut as the player comes, " + ajar + " then " + closing);
        context.takeScreenshot("creed-04-closing");
        var latch = doorway.add(face.scale(2.5));
        server.runCommand("execute anchored eyes run tp @a " + latch.x + " " + FLAT_FEET + " " + latch.z + " facing " + doorway.x + " " + doorway.y + " " + doorway.z);
        waitForClient(context, 10, "Expected the door to latch as the player comes", minecraft -> curse(minecraft) != null && curse(minecraft).latched());
        context.waitTicks(2);
        context.takeScreenshot("creed-05-wall-again");
        context.waitFor(minecraft -> curse(minecraft) == null, 40);
        waitFor(context, server, 20, "Expected the client's word to end the door curse on the server", minecraft -> Curses.running(player(minecraft)) == null);
        server.runCommand("setblock " + site.airX() + " " + (site.y() + 1) + " " + site.airZ() + " air");
    }

    private void testResisted(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        hideGui(context, false);
        context.waitTicks(5);
        var breaths = new AtomicInteger();
        SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) ->
        {
            if (sound.getIdentifier().equals(SoundEvents.PLAYER_BREATH.location()))
                breaths.incrementAndGet();
        };
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
        try
        {
            server.runCommand("voidheart curse trigger creed @a");
            context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).site() != null, 20);
            // Lit once the dark doorway is chosen, so the darkening edges show against the hall
            server.runCommand("fill -7 " + (FLAT_FEET + 5) + " -20 7 " + (FLAT_FEET + 5) + " 3 glowstone");
            int resistUntil = CurseTimings.CREED_TICKS - CreedCurse.RESIST_TICKS + 70;
            // Turned away again and again, never looking long enough to give in
            while (context.computeOnClient(minecraft -> curse(minecraft) != null && curse(minecraft).age() < resistUntil))
            {
                server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
                context.waitTicks(15);
            }
            expect(context.computeOnClient(minecraft -> curse(minecraft) != null && !curse(minecraft).givenIn()), "Expected the curse resisted to its end");
            expect(breaths.get() > 0, "Expected a breath out behind the player once resisted");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
        }
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 10");
        context.waitTicks(2);
        context.takeScreenshot("creed-06-resisted");
        context.waitFor(minecraft -> curse(minecraft) == null, CreedCurse.RESIST_TICKS);
        waitFor(context, server, 20, "Expected the server to let go of the door curse", minecraft -> Curses.running(player(minecraft)) == null);
        hideGui(context, true);
    }

    private static double off(Minecraft minecraft, Vec3 at)
    {
        var player = minecraft.player;
        var to = at.subtract(player.getEyePosition()).normalize();
        return Math.toDegrees(Math.acos(Mth.clamp(player.getLookAngle().dot(to), -1, 1)));
    }

    private static @Nullable CreedCurse curse(Minecraft minecraft)
    {
        return CurseViews.curse(minecraft, CreedCurse.class);
    }
}
