package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Nuncio;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures a Nuncio from every side, its halo filling, each move at its height, its eggs lying, its brood, its fall, and it before its Monstrance. */
public class NuncioLookClientTest implements FabricClientGameTest
{
    private static final int  G   = FLAT_FEET;
    private static final AABB ALL = new AABB(-80, G - 5, -80, 80, G + 40, 80);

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
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                hideGui(context, true);
                clearArea(server, 0);
                tpFlying(server, 0.5, G + 6, -14);
                context.waitTicks(20);
                stands(context, server);
                moves(context, server);
                falls(context, server);
                inTheVerdure(context, server);
            }
            finally
            {
                server.runCommand("tick unfreeze");
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static Nuncio nuncio(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Nuncio.class, ALL).getFirst();
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0.5 " + G + " 0.5 rotated 0 0 run voidheart invasion overgrowth " + command);
    }

    /** From so far off, so many degrees round from the way it faces and so high over its foot, all held still meanwhile. */
    private static void portrait(ClientGameTestContext context, TestServerContext server, String name, double away, double around, double up, double at)
    {
        server.runCommand("tick freeze");
        pictured(context, server, name, away, around, up, at);
        server.runCommand("tick unfreeze");
    }

    private static void pictured(ClientGameTestContext context, TestServerContext server, String name, double away, double around, double up, double at)
    {
        var view = server.computeOnServer(minecraft ->
        {
            var one = nuncio(minecraft);
            return new double[] { one.getX(), one.getY(), one.getZ(), Math.toRadians(one.getYRot() + around) };
        });
        aimFrom(context, server, view[0] - Math.sin(view[3]) * away, view[1] + up, view[2] + Math.cos(view[3]) * away, view[0], view[1] + at, view[2], 6);
        context.takeScreenshot("nuncio-" + name);
    }

    private static void stands(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "nuncio stand");
        run(server, "nuncio still");
        run(server, "nuncio eggs 7");
        server.runCommand("summon armor_stand 3 " + G + " 0.5 {ShowArms:1b,Rotation:[0f,0f]}");
        context.waitTicks(60);
        portrait(context, server, "front", 5.6, 0, 1.8, 1.9);
        portrait(context, server, "quarter", 5.2, 35, 1.5, 1.9);
        portrait(context, server, "side", 5.2, 90, 1.7, 1.9);
        portrait(context, server, "behind", 5.6, 180, 2.4, 1.9);
        portrait(context, server, "above", 4, 30, 5.2, 2.4);
        portrait(context, server, "halo", 2.6, 20, 3.4, 3.2);
        portrait(context, server, "hand", 1.9, 40, 1.8, 1.6);
        portrait(context, server, "hem", 2.4, 20, 0.8, 0.5);
        run(server, "nuncio eggs 3");
        context.waitTicks(50);
        portrait(context, server, "three", 5.2, 20, 1.8, 2);
        run(server, "nuncio eggs 12");
        context.waitTicks(50);
        portrait(context, server, "full", 5.2, 20, 1.8, 2);
        freezeTime(server, "midnight");
        portrait(context, server, "night", 5.2, 20, 1.8, 2);
        freezeTime(server, "noon");
        // Held still from the first to the last
        server.runCommand("tick freeze");
        for (int step = 0; step < 4; step++)
            pictured(context, server, "sweep-" + step, 4 + step * 0.06, 25 + step, 1.8, 2);
        server.runCommand("tick unfreeze");
        server.runCommand("kill @e[type=armor_stand]");
        server.runCommand("kill @e[type=item]");
    }

    /** Set on at one of its moves, then held so far through it. */
    private static void held(ClientGameTestContext context, TestServerContext server, String move, int percent)
    {
        run(server, "nuncio free");
        run(server, "nuncio " + move);
        var doing = switch (move)
        {
            case "lay" -> Move.LAYS;
            case "give" -> Move.GIVES;
            case "bless" -> Move.BLESSES;
            case "clap" -> Move.CLAPS;
            default -> Move.LOBS;
        };
        waitFor(context, server, 200, () -> "it never came to " + move, minecraft -> nuncio(minecraft).move() == doing);
        run(server, "nuncio at " + percent);
        context.waitTicks(8);
    }

    private static void moves(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("summon cow 0.5 " + G + " 2.6 {NoAI:1b,Rotation:[90f,0f]}");
        // A full one would be given at once
        run(server, "nuncio eggs 8");
        context.waitTicks(50);
        for (var move : new String[] { "lay 55", "give 60", "bless 60", "clap 35", "clap 52", "lob 30", "lob 52" })
        {
            var parts = move.split(" ");
            held(context, server, parts[0], Integer.parseInt(parts[1]));
            portrait(context, server, parts[0] + "-" + parts[1], 5.6, 35, 1.8, 2);
            if (parts[0].equals("lay"))
                portrait(context, server, "lay-side", 5, 90, 1.6, 1.4);
            if (parts[0].equals("bless"))
                portrait(context, server, "bless-near", 2.6, 0, 2.6, 2.6);
        }
        server.runCommand("kill @e[type=cow]");
        server.runCommand("kill @e[type=item]");
        run(server, "nuncio eggs 12");
        run(server, "nuncio free");
        run(server, "nuncio give");
        context.waitTicks(74);
        portrait(context, server, "eggs-fall", 6, 30, 1.8, 1.4);
        context.waitTicks(12);
        portrait(context, server, "eggs-lie", 4.5, 30, 1.6, 0.6);
        context.waitTicks(40);
        portrait(context, server, "brood", 6, 20, 2.2, 0.8);
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(110);
        server.runCommand("kill @e[type=item]");
    }

    private static void falls(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "nuncio stand");
        run(server, "nuncio eggs 6");
        context.waitTicks(20);
        run(server, "nuncio fall");
        int gone = 0;
        for (int moment : new int[] { 8, 22, 38, 47, 70, 88 })
        {
            context.waitTicks(moment - gone);
            portrait(context, server, "falls-" + moment, 5, 25, 1.8, 1.2);
            gone = moment;
        }
        context.waitTicks(30);
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(30);
    }

    /** Where one belongs: out from behind its Monstrance, on its Verdure, with a player's height to tell it by. */
    private static void inTheVerdure(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "bud mixed");
        run(server, "open");
        run(server, "monstrance at 100");
        run(server, "monstrance free");
        run(server, "monstrance stage choir");
        run(server, "verdure cover 24");
        context.waitTicks(20);
        run(server, "nuncio come");
        context.waitTicks(30);
        portrait(context, server, "comes", 8, 60, 2.4, 1.8);
        run(server, "nuncio rest");
        server.runCommand("execute positioned 6.5 " + G + " 8.5 rotated 10 0 run voidheart invasion overgrowth nuncio stand");
        server.runCommand("execute positioned 6.5 " + G + " 8.5 run voidheart invasion overgrowth nuncio eggs 8");
        server.runCommand("execute positioned 6.5 " + G + " 8.5 run voidheart invasion overgrowth nuncio still");
        server.runCommand("summon armor_stand 9 " + G + " 9 {ShowArms:1b,Rotation:[0f,0f]}");
        context.waitTicks(60);
        portrait(context, server, "garden", 7, -10, 1.9, 2.2);
        portrait(context, server, "garden-far", 17, 5, 3, 3.4);
        freezeTime(server, "midnight");
        portrait(context, server, "garden-night", 8, 10, 1.9, 2.2);
        freezeTime(server, "noon");
    }
}
