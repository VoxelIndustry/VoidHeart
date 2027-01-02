package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * With no war on, an Oculus Table with a Dominion Lens shows five worlds adrift. One looked at comes nearer and tells what it is, a blow sends it off, and the
 * next to come is of the land the essence poured in calls. Takes pictures of the globes from beside, near and while one leaves and one comes.
 */
public class ConquestAdriftClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final BlockPos TABLE      = new BlockPos(0, Y, 0);
    private static final double   MIDDLE     = 0.5;
    private static final double   HANGING    = Y + 1.1;
    private static final double   EYES       = 1.62;
    private static final int      SHOWN_WAIT = 1200;
    private static final int      WIDE       = 1280;
    private static final int      HIGH       = 720;
    private static final int      TIMED      = 200;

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
                server.runCommand("fill -9 " + FLAT_GROUND + " -9 9 " + FLAT_GROUND + " 9 voidheart:voidstone_bricks");
                server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                aimFrom(context, server, MIDDLE, Y, 2.85, MIDDLE, HANGING - 0.2, MIDDLE, 6);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    for (int x = -1; x <= 1; x++)
                        for (int z = -1; z <= 1; z++)
                            OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
                    OculusTableStructure.updateView(minecraft.overworld(), TABLE, view -> view.withDominion(true));
                });
                context.waitTicks(25);
                shot(context, "waking");
                hangs(context, server);
                long shown = timed(context);
                looks(context, server);
                try (var heard = HeardSounds.listen(context, List.of(VoidHeartSounds.ADRIFT_COMES, VoidHeartSounds.ADRIFT_LEAVES, VoidHeartSounds.ADRIFT_GIVEN)))
                {
                    leaves(context, server);
                    heard.waitFor(VoidHeartSounds.ADRIFT_LEAVES, 1, "A world was sent off unheard");
                    given(context, server);
                    heard.waitFor(VoidHeartSounds.ADRIFT_GIVEN, 1, "A world was given to a portal unheard");
                    heard.forget();
                    called(context, server);
                    heard.waitFor(VoidHeartSounds.ADRIFT_COMES, 1, "The world called came unheard");
                }

                server.runOnServer(minecraft ->
                {
                    Wars.clear();
                    OculusTableStructure.updateView(minecraft.overworld(), TABLE, view -> view.withDominion(false));
                });
                context.waitTicks(100);
                VoidHeart.LOGGER.info("CONQUEST a frame of five worlds adrift took " + shown + " us, one without them " + timed(context) + " us");
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void hangs(ClientGameTestContext context, TestServerContext server)
    {
        there(context);
        shot(context, "first");
        put(server, "1 middling 41 verdant feudal", "2 small 42 frozen holy", "3 grand 43 arid giants", "4 small 44 volcanic machines",
                "5 middling 45 drowned wilds");
        context.waitTicks(200);
        there(context);
        shot(context, "beside");
        from(context, server, "corner", 2.9, 0.1, 2.7, HANGING - 0.2);
        from(context, server, "over", MIDDLE, 0.9, 2.4, HANGING - 0.5);
        from(context, server, "low", MIDDLE, -0.9, 2.9, HANGING);
        from(context, server, "behind", MIDDLE, 0, -2, HANGING - 0.2);
        freezeTime(server, "noon");
        from(context, server, "day", MIDDLE, 0, 2.85, HANGING - 0.2);
        freezeTime(server, "midnight");
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
            from(context, server, "sweep-" + step, 0.7 + step * 0.03, -0.1, 2.5 - step * 0.02, HANGING - 0.1);
        server.runCommand("tick unfreeze");
        for (int place = 0; place < Adrift.WORLDS; place++)
            near(context, server, "near-" + (place + 1), place, 0.75);
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        for (int place : new int[] { 4, 2, 0 })
        {
            aimFrom(context, server, MIDDLE, Y, 2.85, MIDDLE, Y + 4, MIDDLE, 20);
            double before = distance(context, place);
            look(context, server, place);
            shot(context, "looked-" + (place + 1));
            expect(distance(context, place) < before - 0.2, "The world looked at should come nearer, from " + before + " to " + distance(context, place));
        }
    }

    private static void leaves(ClientGameTestContext context, TestServerContext server)
    {
        look(context, server, 4);
        int gone = number(server, 4);
        shot(context, "told");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        expect(number(server, 4) == gone && overlay(context).equals("No portal of yours near here waits for a world"), "A blow should offer it to a portal, and with none say so, not "
                + overlay(context));
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(10);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.getInput().releaseKey(options -> options.keyShift);
        for (int tick : new int[] { 15, 20, 15 })
        {
            context.waitTicks(tick);
            shot(context, "leaving-" + tick);
        }
        expect(number(server, 4) == 0, "The world struck should be gone, found " + number(server, 4) + " where " + gone + " was");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(TABLE).is(VoidHeartBlocks.OCULUS_TABLE)),
                "The blow should not reach the table behind");
        context.waitTicks(40);
        shot(context, "gone");
    }

    /** With a portal waiting near the table, a blow on a world opens it onto that one. */
    private static void given(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + Y + " 6.5 0 0");
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest portal build");
        look(context, server, 2);
        int given = number(server, 2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, SHOWN_WAIT, "The world struck should lie beyond the portal", minecraft -> Wars.of(player(minecraft).getUUID()) != null
                && Wars.of(player(minecraft).getUUID()).number() == given);
        waitForClient(context, SHOWN_WAIT, "And its owner be told", minecraft -> overlay(minecraft).equals("The portal opens onto it"));
        waitForClient(context, SHOWN_WAIT, "The table should turn to its war", minecraft -> WarTables.describe(anchor()).contains("land shown"));
        context.waitTicks(80);
        shot(context, "given");
        server.runCommand("execute as @a at @s run voidheart conquest portal lose");
        server.runOnServer(minecraft -> Wars.clear());
        server.runCommand("fill -4 " + (Y - 1) + " 12 5 " + (Y + 6) + " 13 air");
        waitForClient(context, SHOWN_WAIT, "The worlds should come back over the table", minecraft -> WarTables.describe(anchor()).contains("there"));
    }

    private static void called(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var tile = OculusTableStructure.getTile(minecraft.overworld(), TABLE);
            expect(tile.receive(EssenceRegistry.VOID, 100) == 0, "Void calls no land");
            expect(tile.receive(EssenceRegistry.FIERY, Adrift.CALL / 3) == Adrift.CALL / 3, "The lens should take what calls a burning land");
            expect(tile.receive(EssenceRegistry.STILLNESS, 100) == 0, "Another essence should wait while one is being poured");
            var adrift = AdriftWorlds.of(minecraft, player(minecraft).getUUID());
            var loaded = Adrift.CODEC.parse(JsonOps.INSTANCE, Adrift.CODEC.encodeStart(JsonOps.INSTANCE, adrift).getOrThrow()).getOrThrow();
            expect(loaded.calling().equals(adrift.calling()) && loaded.called() == adrift.called() && loaded.worlds().equals(adrift.worlds()),
                    "What is poured and what hangs there should come back from a save");
        });
        context.waitTicks(80);
        shot(context, "called-third");
        server.runOnServer(minecraft ->
        {
            var tile = OculusTableStructure.getTile(minecraft.overworld(), TABLE);
            tile.receive(EssenceRegistry.FIERY, Adrift.CALL);
            expect(tile.spaceFor(EssenceRegistry.FIERY) == 0, "The lens should take no more than one call");
        });
        context.waitTicks(80);
        shot(context, "called-whole");
        server.runCommand("execute as @a run voidheart conquest adrift hurry");
        waitForClient(context, SHOWN_WAIT, "The world called should come", minecraft -> WarTables.describe(anchor()).contains("coming"));
        for (int tick : new int[] { 12, 18, 40 })
        {
            context.waitTicks(tick);
            shot(context, "coming-" + tick);
        }
        there(context);
        expect(server.computeOnServer(minecraft -> drifting(minecraft, 4).orElseThrow().world().land()) == Land.VOLCANIC,
                "Fiery essence should draw a burning land");
        server.runCommand("execute as @a run voidheart conquest war start small 6 frozen wilds");
        waitForClient(context, SHOWN_WAIT, "A war should take the table over", minecraft -> WarTables.describe(anchor()).contains("land shown"));
        context.waitTicks(80);
        shot(context, "war-instead");
    }

    private static void put(TestServerContext server, String... worlds)
    {
        for (var world : List.of(worlds))
            server.runCommand("execute as @a run voidheart conquest adrift put " + world);
    }

    private static void there(ClientGameTestContext context)
    {
        waitForClient(context, SHOWN_WAIT, "Five worlds should hang over the table", minecraft ->
                WarTables.describe(anchor()).split("there").length - 1 == Adrift.WORLDS && !WarTables.describe(anchor()).contains("leaving"));
    }

    private static int number(TestServerContext server, int place)
    {
        return server.computeOnServer(minecraft -> drifting(minecraft, place).map(Adrift.Drifting::number).orElse(0));
    }

    private static Optional<Adrift.Drifting> drifting(MinecraftServer minecraft, int place)
    {
        return AdriftWorlds.of(minecraft, player(minecraft).getUUID()).worlds().get(place);
    }

    private static Vec3 hanging(ClientGameTestContext context, int place)
    {
        return context.computeOnClient(minecraft -> WarTables.hanging(anchor(), place, minecraft.player.getEyePosition()));
    }

    private static double distance(ClientGameTestContext context, int place)
    {
        return hanging(context, place).distanceTo(context.computeOnClient(minecraft -> minecraft.player.getEyePosition()));
    }

    private static void look(ClientGameTestContext context, TestServerContext server, int place)
    {
        var at = hanging(context, place);
        aimFrom(context, server, MIDDLE, Y, 2.85, at.x, at.y, at.z, 30);
    }

    private static void near(ClientGameTestContext context, TestServerContext server, String name, int place, double away)
    {
        var at = hanging(context, place);
        aimFrom(context, server, at.x + away * 0.3, at.y + 0.18 - EYES, at.z + away, at.x, at.y, at.z, 2);
        shot(context, name);
    }

    private static void from(ClientGameTestContext context, TestServerContext server, String name, double x, double up, double z, double atY)
    {
        aimFrom(context, server, x, Y + up, z, MIDDLE, atY, MIDDLE, 6);
        shot(context, name);
    }

    private static long timed(ClientGameTestContext context)
    {
        long from = System.nanoTime();
        context.waitTicks(TIMED);
        return (System.nanoTime() - from) / 1000 / TIMED;
    }

    private static BlockPos anchor()
    {
        return TABLE.offset(-1, 0, -1);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("adrift-" + name).withSize(WIDE, HIGH));
    }
}
