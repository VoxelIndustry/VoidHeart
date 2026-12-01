package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.voxelindustry.voidheart.client.curse.TitheBearer;
import net.voxelindustry.voidheart.client.curse.TitheBearers;
import net.voxelindustry.voidheart.client.curse.TitheMarks;
import net.voxelindustry.voidheart.client.curse.TitheTimeline;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The tithe from start to end in the morning sun, then in a lamplit stone room where it climbs the wall: what it covers at each stage, whom it reaches for,
 * and that it lets go.
 */
public class TitheClientTest implements FabricClientGameTest
{
    private static final int    GROUND = -61;
    private static final double FEET   = GROUND + 1;

    private static final int OUTLINE_AGE   = 60;
    private static final int STRETCHED_AGE = TitheTimeline.STRETCH_END + 10;
    private static final int GROWN_AGE     = TitheTimeline.GROWTH_END + 10;
    private static final int FACE_AGE      = TitheTimeline.GRIN_END + 20;
    private static final int REACHED_AGE   = TitheTimeline.REACH_START + 110;
    private static final int SNAPPED_AGE   = TitheTimeline.SNAP + 10;

    // Above the player, looking down over the shadow at them
    private static final float FRONT_PITCH = -40;

    // Off to the side of the shadow, so the arm crosses the view
    private static final double PIG_X = -3.5;
    private static final double PIG_Z = 5.5;

    // A close frozen sweep over the face, from between the player and it
    private static final double SWEEP_X      = -0.6;
    private static final double SWEEP_Z      = 0.5;
    private static final double SWEEP_HEIGHT = 2.2;
    private static final float  SWEEP_PITCH  = 50;
    private static final int    SWEEP_STEPS  = 8;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            // Morning, the sun low in the east, so the shadow falls west
            freezeTime(server, "2000");
            server.runCommand("weather clear");
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);
            hideGui(context, true);

            testInTheSun(context, server);
            testInTheDark(context, server);
            testOnTheWall(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private void testInTheSun(ClientGameTestContext context, TestServerContext server)
    {
        lookAhead(context, server, 0.5, 0.5);
        server.runCommand("voidheart curse trigger tithe @a");
        expectRunning(server, CurseKind.TITHE, "the tithe in daylight");

        waitForAge(context, OUTLINE_AGE);
        int outline = filled(context);
        expect(outline > 300, "Expected the player's own outline on the ground, covering " + outline + " pixels");
        expect(faces(context) > 0, "Expected faces to lay the outline on");
        expectClient(context, "Expected the round shadow dropped while the tithe shows", minecraft -> TitheBearers.replacesShadowOf(minecraft.player));
        expectClient(context, "Expected the shadow to fall west in the morning", minecraft -> bearer(minecraft).ground().alongX() < -0.8);
        shots(context, "tithe-sun-01-outline");

        waitForAge(context, STRETCHED_AGE);
        int stretched = filled(context);
        expect(stretched > outline * 1.25, "Expected the outline to stretch, from " + outline + " to " + stretched + " pixels");
        shots(context, "tithe-sun-02-stretched");

        waitForAge(context, GROWN_AGE);
        expect(filled(context) > stretched, "Expected horns and claws to add to the outline");
        shots(context, "tithe-sun-03-horns-claws");

        server.runOnServer(minecraft -> spawn(minecraft, EntityTypes.PIG, PIG_X, FEET, PIG_Z).setNoAi(true));
        waitForAge(context, FACE_AGE);
        int teeth = context.computeOnClient(minecraft -> bearer(minecraft).canvas().markCount(TitheMarks.TOOTH) + bearer(minecraft).canvas().markCount(TitheMarks.TOOTH_SHADE));
        expect(teeth > 20, "Expected the grin's teeth lit across the head, " + teeth + " pixels of them");
        waitForEyesOpen(context);
        expect(context.computeOnClient(minecraft -> bearer(minecraft).canvas().markCount(TitheMarks.EYE)) >= 4, "Expected two lit eyes");
        shots(context, "tithe-sun-04-face");
        context.takeScreenshot(TestScreenshotOptions.of("tithe-sun-04-face-large").withSize(1280, 720));
        overhead(context, server, -3.2, 0.5, 4.5, 70, "tithe-sun-04-face-overhead");
        sweep(context, server, "tithe-sun-04-face");

        var heard = Collections.synchronizedList(new ArrayList<SoundInstance>());
        SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> heard.add(sound);
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
        try
        {
            reachForThePig(context, server, heard);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
        }
        double after = context.computeOnClient(minecraft -> bearer(minecraft).reach().length());
        expect(after < 1.0E-3, "Expected the arm drawn back once the pig is gone, still " + after + " blocks long");

        lookAhead(context, server, 0.5, 0.5);
        waitForAge(context, SNAPPED_AGE);
        int snapped = filled(context);
        expect(snapped < stretched, "Expected the outline snapped back to the player's own size, " + snapped + " pixels against " + stretched);
        shots(context, "tithe-sun-06-snapped");

        context.waitFor(minecraft -> bearer(minecraft) == null, TitheTimeline.DURATION);
        waitFor(context, server, 40, "Expected the server to let go of the tithe once it ends", minecraft -> Curses.running(player(minecraft)) == null);
        context.takeScreenshot("tithe-sun-07-gone");
    }

    private void reachForThePig(ClientGameTestContext context, TestServerContext server, List<SoundInstance> heard)
    {
        waitForAge(context, REACHED_AGE);
        expectClient(context, "Expected it to reach for the pig, the only creature near", minecraft ->
                bearer(minecraft).target() != null && bearer(minecraft).target().getType() == EntityTypes.PIG);
        double length = context.computeOnClient(minecraft -> bearer(minecraft).reach().length());
        expect(length > 3, "Expected the arm well on its way to the pig, it is " + length + " blocks long");
        aimFrom(context, server, 0.5, FEET, 0.5, (PIG_X - 2) / 2, FEET, PIG_Z / 2);
        shots(context, "tithe-sun-05-reaching");
        context.takeScreenshot(TestScreenshotOptions.of("tithe-sun-05-reaching-large").withSize(1280, 720));
        overhead(context, server, -2.5, 3, 6, 88, "tithe-sun-05-reaching-overhead");
        expectClient(context, "Expected the hand on the pig", minecraft -> bearer(minecraft).reach().touching());
        context.waitFor(minecraft -> bites(heard, true) >= 6, 120);
        expect(bites(heard, false) == 0, "Expected every bite heard at the pig");
        expect(swallows(heard) > 0, "Expected a swallow between bursts of bites");

        server.runOnServer(minecraft -> first(minecraft, EntityTypes.PIG).discard());
        context.waitTicks(10);
        heard.clear();
        context.waitTicks(30);
        expect(bites(heard, true) + bites(heard, false) == 0, "Expected the chewing to stop once the pig is gone");
    }

    private void testInTheDark(ClientGameTestContext context, TestServerContext server)
    {
        buildRoom(server, false);
        context.waitTicks(5);
        lookAhead(context, server, -0.5, 0.5);
        server.runCommand("voidheart curse trigger tithe @a");
        expectRunning(server, null, "no tithe with no light to cast it");
    }

    private void testOnTheWall(ClientGameTestContext context, TestServerContext server)
    {
        buildRoom(server, true);
        context.waitTicks(5);
        lookAhead(context, server, -0.5, 0.5);
        server.runCommand("voidheart curse trigger tithe @a");
        expectRunning(server, CurseKind.TITHE, "the tithe in a lit room");

        waitForAge(context, FACE_AGE);
        waitForEyesOpen(context);
        int walls = context.computeOnClient(minecraft -> bearer(minecraft).wallFaceCount());
        expect(walls > 0, "Expected the shadow to climb the wall ahead");
        expectClient(context, "Expected the lamp behind to cast it west", minecraft -> bearer(minecraft).ground().alongX() < -0.8);
        shots(context, "tithe-wall-01-face");

        server.runCommand("voidheart curse stop @a");
        context.waitTicks(2);
        expectClient(context, "Expected the tithe gone at once when stopped", minecraft -> bearer(minecraft) == null);
        server.runCommand("fill -5 " + GROUND + " -5 5 " + (GROUND + 6) + " 5 air");
        server.runCommand("fill -5 " + GROUND + " -5 5 " + GROUND + " 5 grass_block");
    }

    /**
     * A closed stone room, lit only by glowstone in its east wall when {@code lit}.
     */
    private static void buildRoom(TestServerContext server, boolean lit)
    {
        server.runCommand("fill -4 " + GROUND + " -4 4 " + (GROUND + 5) + " 4 stone hollow");
        server.runCommand("setblock 4 " + (GROUND + 2) + " 0 " + (lit ? "glowstone" : "stone"));
    }

    /**
     * A view from a hidden stand above the ground, as a witness would see the shadow, without moving the player and so the shadow.
     */
    private static void overhead(ClientGameTestContext context, TestServerContext server, double x, double z, double height, float pitch, String name)
    {
        server.runOnServer(minecraft ->
        {
            var stand = EntityTypes.ARMOR_STAND.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            stand.snapTo(x, FEET + height, z, 90, pitch);
            stand.setNoGravity(true);
            stand.setInvisible(true);
            minecraft.overworld().addFreshEntity(stand);
        });
        context.waitFor(minecraft -> stand(minecraft) != null, 20);
        context.runOnClient(minecraft -> minecraft.setCameraEntity(stand(minecraft)));
        context.waitTicks(2);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
        server.runOnServer(minecraft -> first(minecraft, EntityTypes.ARMOR_STAND).discard());
        context.waitTicks(2);
    }

    /**
     * The layered shade and glow held still while a hidden stand steps the camera past them, to show any flicker between frames.
     */
    private static void sweep(ClientGameTestContext context, TestServerContext server, String name)
    {
        server.runCommand("tick freeze");
        server.runOnServer(minecraft ->
        {
            var stand = EntityTypes.ARMOR_STAND.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            stand.snapTo(SWEEP_X, FEET + SWEEP_HEIGHT, SWEEP_Z, 90, SWEEP_PITCH);
            stand.setNoGravity(true);
            stand.setInvisible(true);
            minecraft.overworld().addFreshEntity(stand);
        });
        try
        {
            context.waitFor(minecraft -> stand(minecraft) != null, 20);
            context.runOnClient(minecraft -> minecraft.setCameraEntity(stand(minecraft)));
            for (int step = 0; step < SWEEP_STEPS; step++)
            {
                int at = step;
                context.runOnClient(minecraft ->
                {
                    var stand = stand(minecraft);
                    stand.snapTo(SWEEP_X + at * 0.05, FEET + SWEEP_HEIGHT, SWEEP_Z + at * 0.08, 90, SWEEP_PITCH);
                    // A stand's view follows its head, which snapTo leaves alone
                    stand.setYHeadRot(90);
                    stand.yHeadRotO = 90;
                });
                context.waitTicks(1);
                context.takeScreenshot(TestScreenshotOptions.of(name + "-sweep-" + step).withSize(1280, 720));
            }
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
            server.runOnServer(minecraft -> first(minecraft, EntityTypes.ARMOR_STAND).discard());
            server.runCommand("tick unfreeze");
        }
        context.waitTicks(2);
    }

    private static @Nullable ArmorStand stand(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof ArmorStand stand)
                return stand;
        return null;
    }

    private static void lookAhead(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("tp @a " + x + " " + FEET + " " + z + " 90 55");
        context.waitTicks(3);
    }

    /**
     * The view from the player's eyes, then from in front of them, looking back over their shadow at them.
     */
    private static void shots(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(name + "-eyes");
        float pitch = context.computeOnClient(minecraft -> minecraft.player.getXRot());
        context.runOnClient(minecraft ->
        {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            minecraft.player.setXRot(FRONT_PITCH);
        });
        context.waitTicks(2);
        context.takeScreenshot(name + "-front");
        context.runOnClient(minecraft ->
        {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.player.setXRot(pitch);
        });
        context.waitTicks(1);
    }

    /**
     * Bites heard so far, those at the pig or those anywhere else.
     */
    private static int bites(List<SoundInstance> heard, boolean atPig)
    {
        synchronized (heard)
        {
            return (int) heard.stream()
                    .filter(sound -> sound.getIdentifier().equals(SoundEvents.GENERIC_EAT.value().location()))
                    .filter(sound -> Math.hypot(sound.getX() - PIG_X, sound.getZ() - PIG_Z) < 1 == atPig)
                    .count();
        }
    }

    private static int swallows(List<SoundInstance> heard)
    {
        synchronized (heard)
        {
            return (int) heard.stream().filter(sound -> sound.getIdentifier().equals(SoundEvents.GENERIC_DRINK.value().location())).count();
        }
    }

    private static void waitForAge(ClientGameTestContext context, int age)
    {
        context.waitFor(minecraft -> bearer(minecraft) != null && bearer(minecraft).age() >= age, age + 100);
    }

    private static void waitForEyesOpen(ClientGameTestContext context)
    {
        context.waitFor(minecraft -> bearer(minecraft) != null && bearer(minecraft).canvas().markCount(TitheMarks.EYE) > 0, TitheTimeline.BLINK_EVERY);
    }

    private static int filled(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> bearer(minecraft).canvas().filledCount());
    }

    private static int faces(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> bearer(minecraft).faceCount());
    }

    private static @Nullable TitheBearer bearer(Minecraft minecraft)
    {
        return minecraft.player == null ? null : TitheBearers.of(minecraft.player);
    }
}
