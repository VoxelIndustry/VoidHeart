package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures the Verdure over a small farm: as it comes on, over the house, the field and the trees by day and at night, and of strains with other feeds. */
public class VerdureLookClientTest implements FabricClientGameTest
{
    private static final int      G      = FLAT_FEET, REACH = 48;
    /** The feed, yield and temper of each founder shown after the first. */
    private static final String[] OTHERS = { "ley glow thorned", "void essence soporific", "blood armed hungry", "dark shade nourishing", "seep spores inert" };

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
                server.runCommand("gamemode spectator @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                hideGui(context, true);
                farm(context, server);
                view(context, server, "bare", 0);
                run(server, "bud");
                run(server, "open");
                run(server, "monstrance at 100");
                founded(server, "light fruit snaring");
                for (int stage = 0; stage < 2; stage++)
                {
                    run(server, "verdure cover " + REACH + " " + stage);
                    view(context, server, "stage-" + stage, 0);
                }
                run(server, "verdure cover " + REACH);
                for (int from = 0; from < 5; from++)
                    view(context, server, "light", from);
                night(context, server, "light");
                sweep(context, server);
                run(server, "verdure clear");
                run(server, "monstrance stage orchard");
                run(server, "monstrance at 100");
                run(server, "verdure cover " + REACH);
                for (int from = 0; from < 5; from += 2)
                    view(context, server, "orchard", from);
                for (var strain : OTHERS)
                {
                    var name = strain.substring(0, strain.indexOf(' '));
                    founded(server, strain);
                    run(server, "verdure cover " + REACH);
                    view(context, server, name, 0);
                    view(context, server, name, 3);
                    if (strain.equals(OTHERS[0]))
                        night(context, server, name);
                }
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0 " + G + " 22 run voidheart invasion overgrowth " + command);
    }

    private static void founded(TestServerContext server, String strain)
    {
        run(server, "verdure strain " + strain);
    }

    private static void night(ClientGameTestContext context, TestServerContext server, String name)
    {
        freezeTime(server, "midnight");
        view(context, server, "night-" + name, 0);
        freezeTime(server, "noon");
    }

    /** Close over its leaves on a wall and the ground, all held still, for faces that fight. */
    private static void sweep(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, 3.5 + step * 0.06, G + 0.2, 5.5 + step * 0.05, 0.5, G + 1.2, 0, step == 0 ? 20 : 2);
            context.takeScreenshot("verdure-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
    }

    private static void farm(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, G + 10, 0.5);
        context.waitTicks(20);
        server.runCommand("place template minecraft:village/plains/houses/plains_small_house_1 -4 " + G + " -6");
        server.runCommand("place template minecraft:village/plains/houses/plains_small_farm_1 6 " + G + " -4");
        server.runCommand("place feature minecraft:oak -9 " + G + " 0");
        server.runCommand("place feature minecraft:fancy_oak -10 " + G + " -10");
        server.runCommand("place feature minecraft:birch 14 " + G + " -10");
        server.runCommand("fill -12 " + G + " 9 12 " + G + " 9 oak_fence");
        server.runCommand("fill -1 " + (G - 1) + " 3 1 " + (G - 1) + " 14 dirt_path");
        server.runCommand("fill -1 " + G + " 9 1 " + G + " 9 air");
        server.runCommand("setblock 5 " + G + " 3 chest");
        server.runCommand("fill -7 " + G + " 4 -5 " + (G + 1) + " 5 cobblestone_wall");
        context.waitTicks(20);
    }

    private static void view(ClientGameTestContext context, TestServerContext server, String name, int from)
    {
        switch (from)
        {
            case 0 -> aimFrom(context, server, 9.5, G + 5.5, 16.5, 0, G + 1.5, -1, 20);
            case 1 -> aimFrom(context, server, 0.5, G + 0.4, 9.5, 0, G + 1.8, -3, 20);
            case 2 -> aimFrom(context, server, 6.5, G + 0.4, 6.5, 8.5, G + 0.6, 0, 20);
            case 3 -> aimFrom(context, server, 3.5, G + 0.2, 5.5, 0.5, G + 1.4, 0, 20);
            default -> aimFrom(context, server, -16, G + 16, 18, 0, G, -2, 20);
        }
        context.waitTicks(10);
        context.takeScreenshot("verdure-" + name + (from == 0 ? "" : "-" + from));
    }
}
