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
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.Locale;
import java.util.Optional;
import java.util.function.BiPredicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Takes pictures of a world's champion on the table: morning breaking round it, the march, the land it washes, a fight, its fall, and every people's own. */
public class ConquestChampionLookClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final BlockPos TABLE      = new BlockPos(0, Y, 0);
    private static final BlockPos ANCHOR     = TABLE.offset(-1, 0, -1);
    private static final double   TOP        = Y + 0.6;
    private static final int      SHOWN_WAIT = 1200;
    private static final int      WIDE       = 1280;
    private static final int      HIGH       = 720;
    private static final int      TIMED      = 100;
    private static final int      SEED       = 20;
    private static final int      FOUGHT_FOR = 40 * 60;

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
                march(context, server);
                for (var people : People.values())
                    people(context, server, people);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void march(ClientGameTestContext context, TestServerContext server)
    {
        steeped(context, server, People.FEUDAL);
        server.runCommand("execute as @a run voidheart conquest war champion near");
        waitForClient(context, SHOWN_WAIT, "Morning should break on the table", minecraft -> WarTables.morning(ANCHOR) > 0);
        near(context, server);
        shot(context, "0-breaks");
        context.waitTicks(16);
        shot(context, "1-breaking");
        context.waitTicks(50);
        near(context, server);
        shot(context, "2-whole");

        // Out of its capital, it has further to go than the land beside the portal
        steeped(context, server, People.FEUDAL);
        server.runCommand("execute as @a run voidheart conquest war champion");
        runUntil(server, "It should set out over steeped land", (war, champion) -> champion.marching() && inland(war, champion.bound()));
        context.waitTicks(60);
        near(context, server);
        shot(context, "3-marches");
        runUntil(server, "And come to it", (war, champion) -> !champion.marching() && inland(war, champion.at()));
        context.waitTicks(60);
        near(context, server);
        shot(context, "4-stands");
        aimFrom(context, server, 0.5, Y + 0.2, 2.8, 0.5, TOP, 0.5, 6);
        shot(context, "5-beside");
        aimFrom(context, server, 0.5, Y, 5.5, 0.5, TOP, 0.5, 6);
        shot(context, "6-across");

        server.runCommand("tick freeze");
        var at = champion(context);
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, at.x + 0.3 + step * 0.03, at.y + 0.4 - 1.62, at.z + 0.6 - step * 0.02, at.x, at.y, at.z, 3);
            shot(context, "sweep-" + step);
        }
        server.runCommand("tick unfreeze");
        freezeTime(server, "noon");
        near(context, server);
        shot(context, "7-day");
        freezeTime(server, "midnight");

        runUntil(server, "Then go on", (war, champion) -> champion.marching() && inland(war, champion.bound()) && champion.along() > 0.4F);
        context.waitTicks(50);
        near(context, server);
        shot(context, "7-goes-on");
        aimFrom(context, server, 0.5, Y + 0.75, 2.2, 0.5, TOP, 0.6, 6);
        shot(context, "7-behind-it");
        timed(context);
        long with = timed(context);

        near(context, server);
        server.runCommand("execute as @a run voidheart conquest war champion fell");
        waitForClient(context, SHOWN_WAIT, "The table should see it fall", minecraft -> WarTables.morning(ANCHOR) < 1);
        shot(context, "8-falls");
        context.waitTicks(18);
        shot(context, "9-gutters");
        context.waitTicks(60);
        shot(context, "9-out");
        aimFrom(context, server, 0.5, Y + 0.75, 2.2, 0.5, TOP, 0.6, 6);
        timed(context);
        VoidHeart.LOGGER.info("CONQUEST a frame with a champion took " + with + " us, one once it fell " + timed(context) + " us");
    }

    private static void people(ClientGameTestContext context, TestServerContext server, People people)
    {
        steeped(context, server, people);
        server.runCommand("execute as @a run voidheart conquest war champion");
        runUntil(server, "The champion of the " + people + " should come to steeped land", (war, champion) -> !champion.marching() && inland(war, champion.at()));
        waitForClient(context, SHOWN_WAIT, "And be shown", minecraft -> WarTables.morning(ANCHOR) >= 0.99F);
        context.waitTicks(40);
        near(context, server);
        shot(context, "people-" + people.name().toLowerCase(Locale.ROOT));
    }

    /** A war some way in, with what is held of its world steeped to the dregs. */
    private static void steeped(ClientGameTestContext context, TestServerContext server, People people)
    {
        server.runCommand("execute as @a run voidheart conquest war start middling " + SEED + " verdant " + people.name().toLowerCase(Locale.ROOT) + " strong");
        server.runOnServer(minecraft -> Wars.run(minecraft, Wars.of(player(minecraft).getUUID()), FOUGHT_FOR));
        waitForClient(context, SHOWN_WAIT, "The war should be shown", minecraft -> WarTables.describe(ANCHOR).contains("land shown") && WarTables.second(ANCHOR) >= FOUGHT_FOR);
        context.waitTicks(80);
        VoidHeart.LOGGER.info("CONQUEST " + people + " " + server.computeOnServer(ConquestChampionLookClientTest::told));
    }

    private static String told(MinecraftServer minecraft)
    {
        var war = Wars.of(player(minecraft).getUUID()).war();
        return "%s, held %.2f, steeped %.2f, %d hosts seen".formatted(war.outcome(), war.heldShare(), war.steepedShare(), WarSight.of(war).hosts().size());
    }

    private static void runUntil(TestServerContext server, String told, BiPredicate<War, WarSight.Host> there)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft).getUUID();
            var waged = Wars.of(player);
            for (int second = 0; second < 1800 && waged.war().championOut(); second++)
            {
                var champion = WarSight.of(waged.war()).hosts().stream().filter(WarSight.Host::champion).findFirst();
                if (champion.isPresent() && there.test(waged.war(), champion.get()))
                    return;
                Wars.run(minecraft, waged, 1);
            }
            throw new AssertionError(told + ", but " + told(minecraft));
        });
    }

    /** Whether a land drank most of what it could, and isn't the one the portal stands on, which would hide who comes there. */
    private static boolean inland(War war, int territory)
    {
        return war.steeped(territory) > 0.3 && territory != war.plan().landing();
    }

    private static Vec3 champion(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> WarTables.champion(ANCHOR));
    }

    private static void near(ClientGameTestContext context, TestServerContext server)
    {
        var at = champion(context);
        aimFrom(context, server, at.x + (at.x > 0.5 ? 0.2 : -0.2), at.y + 0.5 - 1.62, at.z + 0.42, at.x, at.y + 0.04, at.z, 6);
    }

    private static long timed(ClientGameTestContext context)
    {
        long from = System.nanoTime();
        context.waitTicks(TIMED);
        return (System.nanoTime() - from) / 1000 / TIMED;
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("conquest-champion-" + name).withSize(WIDE, HIGH));
    }
}
