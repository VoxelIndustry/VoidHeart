package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.render.conquest.portal.GateDoors;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.Storming;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** How a storm on a landing looks: its edge gone rose on the table, each people seen at full size through the portal, and the portal's light guttering. */
public class ConquestStormLookClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    private static final int      WIDE   = 1280, HIGH = 720, WAIT = 1200;
    private static final Vec3     MIDDLE = new Vec3(1, Y + 2.3, 6.5);
    private static final BlockPos CORE   = new BlockPos(3, Y + 2, 6);
    private static final BlockPos TABLE  = new BlockPos(0, Y, -6);
    private static final BlockPos ANCHOR = TABLE.offset(-1, 0, -1);
    private static final int      CLOSE  = 42, USUAL = 70;
    private static final Vec3     FAR    = new Vec3(0.6, 0, -6), NEAR = new Vec3(1, -0.2, -1.6);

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
                server.runCommand("gamemode creative @a");
                server.runCommand("fill -1 " + Y + " -7 1 " + Y + " -5 voidheart:oculus_table");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, true);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    for (int x = -1; x <= 1; x++)
                        for (int z = -1; z <= 1; z++)
                            OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
                    player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
                    player.getInventory().setSelectedSlot(0);
                    useOn(player, TABLE);
                    player.getInventory().setItem(0, ItemStack.EMPTY);
                });
                portal(context, server, "build");
                context.waitTicks(10);
                lineUps(context, server);
                cost(context, server);
                storm(context, server, "verdant feudal", "feudal");
                storm(context, server, "frozen giants", "giants");
            }
            finally
            {
                zoom(context, USUAL);
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    /** Each kind standing where they gather, then at the fight, with nobody truly coming. */
    private static void lineUps(ClientGameTestContext context, TestServerContext server)
    {
        land(context, server, "verdant feudal");
        lineUp(context, server, "feudal", "levy", 4, "knight", 2, "bowman", 2);
        lineUp(context, server, "king", "king", 1, "knight", 3);
        lineUp(context, server, "gifted", "firebrand", 2, "sorcerer", 2, "healer", 2, "flier", 3);
        land(context, server, "highland wilds");
        lineUp(context, server, "wilds", "packbeast", 5, "brute", 2);
        lineUp(context, server, "eldest", "eldest", 1, "brute", 2);
        land(context, server, "volcanic machines");
        lineUp(context, server, "machines", "automaton", 4, "gun", 2);
        lineUp(context, server, "engine", "engine", 1, "automaton", 3);
        land(context, server, "drowned holy");
        lineUp(context, server, "holy", "acolyte", 4, "templar", 3);
        lineUp(context, server, "saint", "saint", 1, "templar", 4);
        land(context, server, "frozen giants");
        lineUp(context, server, "giants", "giant", 3);
        lineUp(context, server, "oldest", "oldest", 1, "giant", 1);
    }

    private static void lineUp(ClientGameTestContext context, TestServerContext server, String name, Object... foes)
    {
        stage(context, false, foes);
        context.waitTicks(260);
        zoom(context, CLOSE);
        look(context, server, NEAR, MIDDLE.add(0, -0.45, 4), "storm-" + name + "-gathers");
        stage(context, true, foes);
        for (int moment = 0; moment < 3; moment++)
        {
            context.waitTicks(moment == 0 ? 45 : 30);
            context.takeScreenshot(TestScreenshotOptions.of("storm-" + name + "-fights-" + moment).withSize(WIDE, HIGH));
        }
        zoom(context, USUAL);
        look(context, server, FAR, MIDDLE, "storm-" + name + "-afar");
        context.runOnClient(minecraft -> GateDoors.stage(CORE, Storming.NONE));
        context.waitTicks(200);
    }

    /** What a frame costs before a portal with nobody against ours, and with as many as are ever seen. */
    private static void cost(ClientGameTestContext context, TestServerContext server)
    {
        land(context, server, "verdant feudal");
        look(context, server, FAR, MIDDLE, "storm-cost-quiet");
        double quiet = frame(context);
        for (boolean here : new boolean[] { false, true })
        {
            stage(context, here, "levy", 5, "knight", 4, "bowman", 2, "king", 1);
            context.waitTicks(here ? 40 : 260);
        }
        double fought = frame(context);
        context.takeScreenshot(TestScreenshotOptions.of("storm-cost-fought").withSize(WIDE, HIGH));
        VoidHeart.LOGGER.info("COST of a storm of twelve through a portal: " + fought + " ms a frame, " + quiet + " without");
        context.runOnClient(minecraft -> GateDoors.stage(CORE, Storming.NONE));
        context.waitTicks(200);
    }

    private static double frame(ClientGameTestContext context)
    {
        context.waitTicks(20);
        long start = System.nanoTime();
        context.waitTicks(200);
        return Math.round((System.nanoTime() - start) / 2e6) / 100D;
    }

    private static void zoom(ClientGameTestContext context, int degrees)
    {
        context.runOnClient(minecraft -> minecraft.options.fov().set(degrees));
    }

    private static void stage(ClientGameTestContext context, boolean here, Object... foes)
    {
        var coming = new ArrayList<Storming.Foe>();
        for (int i = 0; i < foes.length; i += 2)
            coming.add(new Storming.Foe((String) foes[i], 1, (int) foes[i + 1]));
        context.runOnClient(minecraft -> GateDoors.stage(CORE, new Storming(true, here, List.copyOf(coming))));
    }

    private static void land(ClientGameTestContext context, TestServerContext server, String land)
    {
        if (server.computeOnServer(minecraft -> waged(minecraft) != null))
        {
            portal(context, server, "lose");
            context.waitTicks(100);
        }
        portal(context, server, "give " + land);
        portal(context, server, "fill");
        portal(context, server, "landing 40");
        waitForClient(context, WAIT, "The land beyond should be raised", minecraft -> GateDoors.describe(CORE).contains("quads"));
        portal(context, server, "cross 3 medium flesh claws biped");
        portal(context, server, "cross 2 medium flesh claws+horns beast");
        context.waitTicks(260);
    }

    /** One truly fought, from the horn to whatever comes of it. */
    private static void storm(ClientGameTestContext context, TestServerContext server, String land, String name)
    {
        land(context, server, land);
        context.runOnClient(minecraft -> GateDoors.stage(CORE, null));
        server.runCommand("execute as @a at @s run voidheart conquest war storm");
        context.waitTicks(120);
        zoom(context, CLOSE);
        aimFrom(context, server, 0.5, Y + 0.9, -8.9, 0.5, Y + 1, -5.5, 4);
        context.takeScreenshot(TestScreenshotOptions.of("storm-real-" + name + "-table").withSize(WIDE, HIGH));
        zoom(context, USUAL);
        expectClient(context, "The war should be shown", minecraft -> WarTables.describe(ANCHOR).contains("land shown"));
        look(context, server, FAR, MIDDLE, "storm-real-" + name + "-comes");
        server.runOnServer(minecraft ->
        {
            for (int second = 0; second < 200 && waged(minecraft).war().storm() == Storm.COMES; second++)
                Wars.run(minecraft, waged(minecraft), 1);
        });
        for (int moment = 0; moment < 14; moment++)
        {
            context.waitTicks(60);
            context.takeScreenshot(TestScreenshotOptions.of("storm-real-" + name + "-" + (moment < 10 ? "0" : "") + moment).withSize(WIDE, HIGH));
            VoidHeart.LOGGER.info("CONQUEST " + name + " " + moment + ": " + context.computeOnClient(minecraft -> GateDoors.describe(CORE)) + ", "
                    + server.computeOnServer(minecraft -> waged(minecraft) == null ? "no war" : waged(minecraft).war().storm() + " " + core(minecraft).look().storming().foes()));
        }
    }

    private static ConquestCoreTile core(MinecraftServer minecraft)
    {
        return (ConquestCoreTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static Waged waged(MinecraftServer minecraft)
    {
        return core(minecraft).waged();
    }

    private static void portal(ClientGameTestContext context, TestServerContext server, String what)
    {
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1.6, 10);
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest portal " + what);
        context.waitTicks(2);
    }

    private static void look(ClientGameTestContext context, TestServerContext server, Vec3 off, Vec3 at, String name)
    {
        var eye = MIDDLE.add(off);
        aimFrom(context, server, eye.x, eye.y - 1.62, eye.z, at.x, at.y, at.z, 4);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDE, HIGH));
    }
}
