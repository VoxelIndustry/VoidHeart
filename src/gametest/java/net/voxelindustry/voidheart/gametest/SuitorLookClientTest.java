package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SleeperPod;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Suitor;

import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures a Suitor pale and taking its catch's looks, dusting and leading it, a pod shutting on it, and pods and wings of other creatures. */
public class SuitorLookClientTest implements FabricClientGameTest
{
    private static final int      G     = FLAT_FEET;
    private static final AABB     ALL   = new AABB(-70, G - 5, -70, 70, G + 40, 70);
    private static final String[] KINDS = { "chicken", "pig", "sheep", "villager", "zombie", "horse", "fox", "enderman" };

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                hideGui(context, true);
                tpFlying(server, 0.5, G + 12, 0.5);
                context.waitTicks(20);
                run(server, "bud");
                run(server, "open");
                run(server, "monstrance at 100");
                run(server, "monstrance free");
                run(server, "monstrance stage nursery");
                run(server, "verdure cover 20");
                run(server, "verdure reach 24");
                fetches(context, server);
                pods(context, server);
                wings(context, server);
            }
            finally
            {
                server.runCommand("tick unfreeze");
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0 " + G + " 0 run voidheart invasion overgrowth " + command);
    }

    private static <T extends Entity> Vec3 where(TestServerContext server, Class<T> kind)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(kind, ALL).getFirst().position());
    }

    private static void until(ClientGameTestContext context, TestServerContext server, String what, int ticks, Predicate<Suitor> which)
    {
        waitFor(context, server, ticks, () -> "no Suitor ever " + what, minecraft -> minecraft.overworld().getEntitiesOfClass(Suitor.class, ALL).stream().anyMatch(which));
    }

    /** From so far off at an angle round it, 0 being the way it faces, its ground held still meanwhile. */
    private static void portrait(ClientGameTestContext context, TestServerContext server, String name, double away, double around, double up)
    {
        server.runCommand("tick freeze");
        var view = server.computeOnServer(minecraft ->
        {
            var suitor = minecraft.overworld().getEntitiesOfClass(Suitor.class, ALL).getFirst();
            return new double[] { suitor.getX(), suitor.getY() + 0.5, suitor.getZ(), Math.toRadians(suitor.getYRot() + around) };
        });
        aimFrom(context, server, view[0] - Math.sin(view[3]) * away, view[1] + up, view[2] + Math.cos(view[3]) * away, view[0], view[1], view[2], 6);
        context.takeScreenshot("suitor-" + name);
        server.runCommand("tick unfreeze");
    }

    private static void fetches(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=cow]");
        server.runCommand("summon goat 30 " + G + " 24 {Rotation:[90f,0f]}");
        context.waitTicks(10);
        tpFlying(server, 26, G + 6, 10);
        run(server, "suitor kind");
        context.waitTicks(40);
        portrait(context, server, "pale-front", 2.6, 12, 0.1);
        portrait(context, server, "pale-side", 2.6, 80, 0.3);
        portrait(context, server, "pale-behind", 3, 160, 0.8);
        until(context, server, "came near", 400, suitor -> suitor.position().distanceTo(new Vec3(30, G, 24)) < 13);
        for (int moment = 0; moment < 4; moment++)
        {
            context.waitTicks(9);
            portrait(context, server, "coat-" + moment, 3, 25, 0.2);
        }
        until(context, server, "dusted the goat", 400, suitor -> suitor.errand() == Suitor.Errand.DUSTS);
        context.waitTicks(30);
        portrait(context, server, "dusts", 4.2, 60, 0.4);
        until(context, server, "led the goat", 400, suitor -> suitor.errand() == Suitor.Errand.LEADS);
        context.waitTicks(60);
        portrait(context, server, "leads", 5, 55, 0.6);
        waitFor(context, server, 1500, () -> "no pod opened", minecraft -> !minecraft.overworld().getEntitiesOfClass(SleeperPod.class, ALL).isEmpty());
        context.waitTicks(30);
        pod(context, server, "suitor-pod-opens", 4.5, 20, 2);
        waitFor(context, server, 600, () -> "the pod never shut", minecraft -> minecraft.overworld().getEntitiesOfClass(SleeperPod.class, ALL).getFirst().phase() == SleeperPod.Phase.SHUTTING);
        for (int moment = 0; moment < 5; moment++)
        {
            pod(context, server, "suitor-pod-shuts-" + moment, 3.6, 15, 0.9);
            context.waitTicks(48);
        }
        context.waitTicks(80);
        pod(context, server, "suitor-pod-shut", 3.2, 10, 0.9);
        pod(context, server, "suitor-pod-side", 3.6, 85, 1.3);
        pod(context, server, "suitor-pod-behind", 3.6, 170, 1.5);
        freezeTime(server, "midnight");
        pod(context, server, "suitor-pod-night", 3.4, 20, 1.2);
        freezeTime(server, "noon");
        clear(context, server);
    }

    private static void pod(ClientGameTestContext context, TestServerContext server, String name, double away, double around, double up)
    {
        server.runCommand("tick freeze");
        var view = server.computeOnServer(minecraft ->
        {
            var pod = minecraft.overworld().getEntitiesOfClass(SleeperPod.class, ALL).getFirst();
            return new double[] { pod.getX(), pod.getY(), pod.getZ(), Math.toRadians(pod.getYRot() + around) };
        });
        aimFrom(context, server, view[0] - Math.sin(view[3]) * away, view[1] + up, view[2] + Math.cos(view[3]) * away, view[0], view[1] + 0.5, view[2], 6);
        context.takeScreenshot(name);
        server.runCommand("tick unfreeze");
    }

    private static void clear(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player,type=!voidheart:monstrance,type=!voidheart:garden_bud_head]");
        context.waitTicks(30);
        server.runCommand("kill @e[type=item]");
    }

    /** One of each lies shut side by side, then as they part. */
    private static void pods(ClientGameTestContext context, TestServerContext server)
    {
        for (int i = 0; i < KINDS.length; i++)
        {
            double x = 5.5 + i % 4 * 4, z = i < 4 ? 11.5 : 7.5;
            server.runCommand("summon " + KINDS[i] + " " + x + " " + G + " " + z + shaded(KINDS[i]));
            context.waitTicks(2);
            server.runCommand("execute positioned " + x + " " + G + " " + z + " run voidheart invasion overgrowth pod lay");
        }
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            var pods = minecraft.overworld().getEntitiesOfClass(SleeperPod.class, ALL);
            expect(pods.size() == KINDS.length && pods.stream().allMatch(pod -> pod.sleeper() != null), "of " + KINDS.length + " pods there are " + pods.size()
                    + ", " + pods.stream().filter(pod -> pod.sleeper() != null).count() + " with a sleeper");
        });
        aimFrom(context, server, 11.5, G + 5, 19, 11.5, G, 9.5, 4);
        context.takeScreenshot("suitor-pods-lying");
        context.waitTicks(210);
        all(context, server, SleeperPod.Phase.SHUT);
        context.takeScreenshot("suitor-pods-shut");
        for (int i = 0; i < 4; i++)
        {
            double x = 5.5 + i * 4;
            aimFrom(context, server, x + 0.5, G + 1.2, 14.6, x, G + 0.4, 11.5, 4);
            context.takeScreenshot("suitor-pod-" + KINDS[i]);
        }
        for (int i = 0; i < KINDS.length; i++)
            server.runCommand("execute positioned " + (5.5 + i % 4 * 4) + " " + G + " " + (i < 4 ? 11.5 : 7.5) + " run voidheart invasion overgrowth pod part");
        all(context, server, SleeperPod.Phase.PARTING);
        aimFrom(context, server, 11.5, G + 5, 19, 11.5, G, 9.5, 8);
        context.takeScreenshot("suitor-pods-part");
        context.waitTicks(40);
        context.takeScreenshot("suitor-pods-wither");
        clear(context, server);
    }

    private static void all(ClientGameTestContext context, TestServerContext server, SleeperPod.Phase phase)
    {
        waitFor(context, server, 60, () -> "not every pod is " + phase, minecraft ->
        {
            var pods = minecraft.overworld().getEntitiesOfClass(SleeperPod.class, ALL);
            return pods.size() == KINDS.length && pods.stream().allMatch(pod -> pod.phase() == phase);
        });
    }

    /** Something on its head for what the sun burns. */
    private static String shaded(String kind)
    {
        return kind.equals("zombie") ? " {equipment:{head:{id:\"minecraft:stone_button\",count:1}}}" : "";
    }

    private static void wings(ClientGameTestContext context, TestServerContext server)
    {
        for (var kind : new String[] { "zombie", "pig", "fox", "villager" })
        {
            server.runCommand("summon " + kind + " 26.5 " + G + " 0.5" + shaded(kind));
            context.waitTicks(10);
            server.runCommand("execute positioned 26 " + G + " 0 run voidheart invasion overgrowth suitor here");
            until(context, server, "dusted the " + kind, 600, suitor -> suitor.errand() == Suitor.Errand.DUSTS);
            tpFlying(server, 26, G + 3, 6);
            context.waitTicks(45);
            portrait(context, server, "wings-" + kind, 2.4, 10, 0.1);
            clear(context, server);
        }
        freezeTime(server, "midnight");
        server.runCommand("summon cow 26.5 " + G + " 0.5");
        context.waitTicks(10);
        server.runCommand("execute positioned 26 " + G + " 0 run voidheart invasion overgrowth suitor here");
        until(context, server, "dusted the cow", 600, suitor -> suitor.errand() == Suitor.Errand.DUSTS);
        context.waitTicks(40);
        portrait(context, server, "night", 3.2, 25, 0.2);
    }
}
