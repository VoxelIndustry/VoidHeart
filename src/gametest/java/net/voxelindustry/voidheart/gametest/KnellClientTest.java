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
import net.voxelindustry.voidheart.client.curse.KnellCurse;
import net.voxelindustry.voidheart.client.curse.KnellLayout;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.CurseTimings;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;

import static net.voxelindustry.voidheart.gametest.CurseViews.view;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * One step more behind the player each time they stop, then prints beside theirs that leave them and walk into a wall, then nothing.
 */
public class KnellClientTest implements FabricClientGameTest
{
    private static final int WALL_Z = -16;
    private static final double START_Z = 6.5;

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
            server.runCommand("weather clear");
            server.runCommand("gamemode creative @a");
            clearArea(server, 0);
            server.runCommand("fill -10 " + FLAT_FEET + " " + WALL_Z + " 10 " + (FLAT_FEET + 3) + " " + WALL_Z + " stone_bricks");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);

            testPlaysOut(context, server);
        }
        finally
        {
            context.getInput().releaseKey(options -> options.keyUp);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private void testPlaysOut(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " " + START_Z + " 180 10");
        context.waitTicks(5);

        var heard = Collections.synchronizedList(new ArrayList<String>());
        SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> heard.add(sound.getIdentifier().toString());
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));

        server.runCommand("voidheart curse trigger knell @a");
        context.waitTicks(3);
        expectRunning(server, CurseKind.KNELL, "the step curse");

        // Walking, then stopping, is answered by a step behind
        walk(context, 20);
        heard.clear();
        context.waitTicks(25);
        expectClient(context, "Expected one step more behind the player once they stopped", minecraft -> curse(minecraft).steps() == 1);
        String grassStep = SoundEvents.GRASS_STEP.location().toString();
        expect(heard.contains(grassStep), "Expected the ground's own step heard, got " + heard);
        expectClient(context, "Expected nothing seen yet", minecraft -> curse(minecraft).prints().isEmpty());

        context.waitTicks(30);
        expectClient(context, "Expected no step while the player keeps still", minecraft -> curse(minecraft).steps() == 1);

        server.runCommand("tp @a 0.5 " + FLAT_FEET + " " + START_Z + " 180 10");
        context.waitFor(minecraft -> curse(minecraft).age() >= KnellCurse.PRINTS_AT, KnellCurse.PRINTS_AT + 20);

        // In step beside them, then away
        context.getInput().holdKey(options -> options.keyUp);
        context.waitFor(minecraft -> curse(minecraft).prints().size() >= 4, 60);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(2);
        var beside = context.computeOnClient(minecraft -> curse(minecraft).prints());
        var player = context.computeOnClient(minecraft -> minecraft.player.position());
        for (var print : beside)
        {
            expect(!print.onWall(), "Expected the prints beside the player on the floor, got " + print);
            expect(print.x() < player.x - 0.3, "Expected the prints on the player's left, toward -X facing -Z, got " + print + " beside " + player);
        }
        view(context, server, player.x - 1.6, FLAT_FEET + 2.6, player.z + 2.4, player.x + 0.6, FLAT_FEET, player.z - 0.6, "knell-01-beside");

        walk(context, 40);
        context.waitFor(minecraft -> curse(minecraft).leftPlayer(), KnellCurse.BESIDE_TICKS + 20);
        context.waitFor(minecraft -> curse(minecraft).prints().stream().anyMatch(KnellLayout.Print::onWall), 120);
        var trail = context.computeOnClient(minecraft -> curse(minecraft).prints());
        var wall = trail.stream().filter(KnellLayout.Print::onWall).findFirst().orElseThrow();
        expect(wall.z() == WALL_Z + 1 && wall.wallZ() == 1, "Expected the last print on the wall's face toward the player, got " + wall);

        server.runCommand("tick freeze");
        context.waitTicks(2);
        view(context, server, wall.x() + 5, FLAT_FEET + 4.5, wall.z() + 8, wall.x(), FLAT_FEET, wall.z() + 3, "knell-02-trail");
        view(context, server, wall.x() - 0.3, FLAT_FEET + 1.3, wall.z() + 1.8, wall.x(), FLAT_FEET + 0.4, wall.z(), "knell-03-wall");
        view(context, server, wall.x() + 0.2, FLAT_FEET + 1.8, wall.z() + 3.2, wall.x(), FLAT_FEET, wall.z() + 1.2, "knell-04-last-steps");
        server.runCommand("tick unfreeze");

        context.waitFor(minecraft -> curse(minecraft) == null, CurseTimings.KNELL_TICKS);
        context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
        view(context, server, wall.x() + 5, FLAT_FEET + 4.5, wall.z() + 8, wall.x(), FLAT_FEET, wall.z() + 3, "knell-05-gone");
        waitFor(context, server, 40, "Expected the server to let go of the step curse", minecraft -> Curses.running(player(minecraft)) == null);
    }

    private static void walk(ClientGameTestContext context, int ticks)
    {
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(ticks);
        context.getInput().releaseKey(options -> options.keyUp);
    }

    private static @Nullable KnellCurse curse(Minecraft minecraft)
    {
        return CurseViews.curse(minecraft, KnellCurse.class);
    }
}
