package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.litany.FuriousSunMouthLitany;
import net.voxelindustry.voidheart.common.content.star.litany.SunMouth;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.FuriousSunMouthClientTest.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures how a Furious Sun Mouth is held, level in both hands, through its caster's eyes and from round them, and the light its beam leaves on a wall. */
public class FuriousSunMouthLookClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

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
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runOnServer(minecraft ->
                {
                    knowledge(minecraft).attune(4);
                    Stars.get(minecraft).seed(player(minecraft).getUUID());
                });
                server.runCommand("execute as @p run voidheart rune litany learn " + FuriousSunMouthLitany.ID);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                for (var time : new String[] {"noon", "midnight"})
                {
                    freezeTime(server, time);
                    moments(context, server, time);
                    if (time.equals("noon"))
                        stars(context, server);
                }
                freezeTime(server, "noon");
                held(context, server);
                for (var time : new String[] {"noon", "midnight"})
                {
                    freezeTime(server, time);
                    swept(context, server, time);
                }
            }
            finally
            {
                server.runCommand("tick unfreeze");
                restoreClient(context, server, saved);
            }
        }
    }

    /** From the first tear to the last of it, each held still and seen from all round. */
    private static void moments(ClientGameTestContext context, TestServerContext server, String time)
    {
        ready(context, server, 0);
        wall(server, 14);
        cast(context, server, 1.5, Y + 2.2, 14);
        opens(context, server);
        // A Sloth's opens slower than another's, in 70 ticks
        for (int held : new int[] {6, 20, 45, 64})
            moment(context, server, "tears-" + held + "-" + time, minecraft -> seen(minecraft).heldFor(0) >= held);
        for (int poured : new int[] {1, 4, 30})
            moment(context, server, "pours-" + poured + "-" + time, minecraft -> seen(minecraft).poursFor(0) >= poured);
        server.runOnServer(minecraft -> player(minecraft).getInventory().setSelectedSlot(3));
        for (int shut : new int[] {1, 6})
            moment(context, server, "shuts-" + shut + "-" + time, minecraft -> seen(minecraft).shutFor(0) >= shut);
    }

    /** What other stars make of it. */
    private static void stars(ClientGameTestContext context, TestServerContext server)
    {
        for (var star : new double[][] {{1, 1, -1}, {-1, -1, 1}})
        {
            ready(context, server, star[0]);
            server.runOnServer(minecraft ->
            {
                star(minecraft).setTrait(StarTrait.WEIGHT, star[1]);
                star(minecraft).setTrait(StarTrait.VOICE, star[2]);
            });
            wall(server, 14);
            cast(context, server, 1.5, Y + 2.2, 14);
            opens(context, server);
            String name = star[0] > 0 ? "hot-dense" : "cold-swollen";
            moment(context, server, "tears-" + name, minecraft -> seen(minecraft).heldFor(0) >= 55);
            moment(context, server, "pours-" + name, minecraft -> seen(minecraft).poursFor(0) >= 30);
        }
    }

    private static SunMouth seen(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof SunMouth mouth)
                return mouth;
        throw new AssertionError("Expected the mouth still there");
    }

    private static void moment(ClientGameTestContext context, TestServerContext server, String name, Predicate<Minecraft> until)
    {
        context.waitFor(until, 200);
        server.runCommand("tick freeze");
        context.waitTicks(2);
        hideGui(context, false);
        context.takeScreenshot("sun-" + name + "-eyes");
        hideGui(context, true);
        SideView.capture(context, new Vec3(4.2, 1.9, 2.6), new Vec3(0, 1.1, 2.6), "sun-" + name + "-side");
        SideView.capture(context, new Vec3(2.2, 1.9, 5.2), new Vec3(0.1, 1.1, 1.6), "sun-" + name + "-front");
        SideView.capture(context, new Vec3(-1.6, 2.4, -1.8), new Vec3(0.6, 1.2, 4), "sun-" + name + "-back");
        if (name.startsWith("pours"))
            SideView.capture(context, new Vec3(-3.5, 2.6, 8), new Vec3(1, 1.6, 13), "sun-" + name + "-lands");
        server.runCommand("tick unfreeze");
    }

    /** The staff level, aimed ahead, up and down, standing and sneaking. */
    private static void held(ClientGameTestContext context, TestServerContext server)
    {
        for (var aim : new double[][] {{Y + 1.6, 0}, {Y + 7, 1}, {Y - 2, 2}})
        {
            String name = new String[] {"ahead", "up", "down"}[(int) aim[1]];
            ready(context, server, 0);
            cast(context, server, 0.5, aim[0], 9.5);
            opens(context, server);
            context.waitTicks(20);
            hideGui(context, false);
            context.takeScreenshot("mouth-eyes-" + name);
            hideGui(context, true);
            aside(context, 2.4, 1.6, 1.4, "mouth-left-" + name);
            aside(context, -2.4, 1.6, 1.4, "mouth-right-" + name);
            aside(context, 1.2, 2.6, -1.4, "mouth-over-" + name);
            aside(context, 0.9, 1.7, 2.6, "mouth-before-" + name);
        }
        ready(context, server, 0);
        cast(context, server, 0.5, Y + 1.6, 9.5);
        opens(context, server);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(20);
        aside(context, 2.4, 1.6, 1.4, "mouth-left-sneaking");
        context.getInput().releaseKey(options -> options.keyShift);
    }

    private static void aside(ClientGameTestContext context, double x, double y, double z, String name)
    {
        SideView.capture(context, new Vec3(x, y, z), new Vec3(0, 1.1, 0.6), name);
    }

    /** Its light on a wall, as the beam is drawn across it and as it goes out behind. */
    private static void swept(ClientGameTestContext context, TestServerContext server, String time)
    {
        ready(context, server, 0);
        wall(server, 12);
        cast(context, server, -2.5, Y + 2.5, 12);
        pouring(context, server);
        hideGui(context, false);
        aimCamera(server, 0.5, Y, 0.5, 4.5, Y + 3.5, 12);
        context.waitTicks(40);
        context.takeScreenshot("mouth-sweeps-" + time);
        hideGui(context, true);
        SideView.capture(context, new Vec3(6.5, 3, 1.5), new Vec3(0, 2, 8.5), "mouth-sweeps-aside-" + time);
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(VoidHeartEntities.SUN_MOUTH, mouth -> true).forEach(Entity::discard));
        context.waitTicks(5);
        context.takeScreenshot("mouth-left-lit-" + time);
    }

    /** All is as in the other test, and its star idle, so that it stays open long enough to be walked round. */
    private static void ready(ClientGameTestContext context, TestServerContext server, double heat)
    {
        reset(context, server);
        server.runOnServer(minecraft ->
        {
            star(minecraft).setTrait(StarTrait.HEAT, heat);
            star(minecraft).feedSin(Sin.SLOTH, 64);
        });
        context.waitTicks(RuneBalance.CAST_WINDUP);
    }
}
