package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Espalier;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierBoughs;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Bearing;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures an Espalier rising between three Changelings, standing from every side, walking, drawing back and striking, losing an arm and coming down. */
public class EspalierLookClientTest implements FabricClientGameTest
{
    private static final int    G   = FLAT_FEET;
    private static final AABB   ALL = new AABB(-80, G - 5, -80, 80, G + 40, 80);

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
                rises(context, server);
                stands(context, server);
                strikes(context, server);
                comesDown(context, server);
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

    private static Espalier tree(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Espalier.class, ALL).getFirst();
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0.5 " + G + " 0.5 rotated 0 0 run voidheart invasion overgrowth " + command);
    }

    /** From so far off, so many degrees round from the way its flat side faces and so high over its foot, all held still meanwhile. */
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
            var tree = tree(minecraft);
            return new double[] { tree.getX(), tree.getY(), tree.getZ(), Math.toRadians(tree.getYRot() + around) };
        });
        aimFrom(context, server, view[0] - Math.sin(view[3]) * away, view[1] + up, view[2] + Math.cos(view[3]) * away, view[0], view[1] + at, view[2], 6);
        context.takeScreenshot("espalier-" + name);
    }

    private static void until(ClientGameTestContext context, TestServerContext server, String what, Bearing bearing)
    {
        waitFor(context, server, 200, () -> "no arm ever " + what, minecraft -> tree(minecraft).boughs().arms().stream().anyMatch(arm -> arm.bearing() == bearing));
    }

    private static void rises(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "espalier grow");
        int[] moments = { 25, 110, 190, 270, 350 };
        int gone = 0;
        for (int moment : moments)
        {
            context.waitTicks(moment - gone);
            portrait(context, server, "rises-" + moment, 9.5, 20, 2.6, 2.9);
            gone = moment;
        }
        waitFor(context, server, 200, () -> "it never stood", minecraft -> tree(minecraft).boughs().stage() == EspalierBoughs.Stage.STANDING);
    }

    private static void stands(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(40);
        portrait(context, server, "front", 9.5, 0, 3, 3.5);
        portrait(context, server, "quarter", 9.5, 40, 2, 3.6);
        portrait(context, server, "side", 9.5, 90, 2.4, 3.6);
        portrait(context, server, "behind", 9.5, 180, 3.4, 3.5);
        portrait(context, server, "under", 5, 25, 0.4, 3.4);
        portrait(context, server, "eye", 2.6, 15, 5.3, 5.5);
        portrait(context, server, "crown", 3.2, 25, 4.8, 4.3);
        int side = server.computeOnServer(minecraft -> EspalierShape.side(tree(minecraft).boughs().seed(), EspalierShape.LOW));
        portrait(context, server, "low-arm", 4.2, side > 0 ? -38 : 38, 2.2, 1.7);
        portrait(context, server, "high-arm", 4.6, side > 0 ? 38 : -38, 3.4, 2.9);
        freezeTime(server, "midnight");
        portrait(context, server, "night", 9, 25, 2, 3.6);
        freezeTime(server, "noon");
    }

    private static void strikes(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(40);
        server.runCommand("kill @e[type=item]");
        for (var temper : new String[] { "inert", "thorned" })
        {
            server.runOnServer(minecraft ->
            {
                Wolf wolf = spawn(minecraft, EntityTypes.WOLF, 0.5, G, 3.2);
                wolf.setNoAi(true);
                wolf.tame(player(minecraft));
                wolf.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
                wolf.setHealth(1000);
            });
            run(server, "espalier raise " + temper);
            until(context, server, "drew back", Bearing.DRAWN);
            context.waitTicks(6);
            portrait(context, server, temper + "-draws", 10, 50, 2.4, 3.2);
            until(context, server, "struck", Bearing.STRUCK);
            context.waitTicks(3);
            portrait(context, server, temper + "-strikes", 10, 50, 2.4, 3.2);
            context.waitTicks(4);
            portrait(context, server, temper + "-lies", 10, 50, 2.4, 3.2);
            server.runCommand("kill @e[type=!player]");
            context.waitTicks(40);
            server.runCommand("kill @e[type=item]");
        }
    }

    private static void comesDown(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "espalier raise");
        context.waitTicks(40);
        run(server, "espalier droop low");
        context.waitTicks(25);
        portrait(context, server, "droops", 9, 25, 2, 3);
        run(server, "espalier cut low");
        context.waitTicks(16);
        portrait(context, server, "cut", 9, 25, 2, 3);
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(tree(minecraft).boughs().arms().get(EspalierShape.LOW).bearing() == Bearing.BARE, "the arm cut isn't bare"));
        portrait(context, server, "one-bare", 9.5, 20, 2.4, 3.3);
        run(server, "espalier droop crown");
        context.waitTicks(25);
        portrait(context, server, "crown-droops", 9, 40, 2, 3);
        run(server, "espalier cut high");
        run(server, "espalier cut crown");
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(tree(minecraft).boughs().stage() == EspalierBoughs.Stage.FALLING, "it stands with its last arm cut"));
        portrait(context, server, "topples", 10, 60, 2.6, 2);
        context.waitTicks(24);
        portrait(context, server, "toppled", 10, 60, 3, 1);
        context.waitTicks(36);
        portrait(context, server, "withers", 10, 60, 3, 1);
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(30);
    }

    /** Where one belongs: before its Monstrance, on its Verdure, with a player's height to tell it by. */
    private static void inTheVerdure(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "bud mixed");
        run(server, "open");
        run(server, "monstrance at 100");
        run(server, "monstrance free");
        run(server, "monstrance stage orchard");
        run(server, "verdure cover 20");
        context.waitTicks(20);
        server.runCommand("execute positioned 9.5 " + G + " 6.5 rotated 20 0 run voidheart invasion overgrowth espalier raise");
        server.runCommand("summon armor_stand 6 " + G + " 9 {ShowArms:1b,Rotation:[180f,0f]}");
        context.waitTicks(60);
        portrait(context, server, "garden", 11, -15, 2.2, 2.8);
        portrait(context, server, "garden-far", 20, 10, 3.5, 3);
        freezeTime(server, "midnight");
        portrait(context, server, "garden-night", 11, 15, 2.2, 2.8);
        freezeTime(server, "noon");
        server.runCommand("summon villager 9.5 " + G + " 26 {NoAI:1b}");
        context.waitTicks(5);
        // Held still from the first to the last
        server.runCommand("tick freeze");
        for (int step = 0; step < 4; step++)
            pictured(context, server, "garden-sweep-" + step, 7 + step * 0.08, 30 + step, 2.2, 2.8);
        server.runCommand("tick unfreeze");
    }
}
