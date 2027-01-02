package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterTelling;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** What Jade says of a table with a Dominion Lens in it, empty, with worlds adrift, gone dark and with a war on, and of a soldier waiting in the ranks or called to a squad. */
public class ConquestTellingClientTest implements FabricClientGameTest
{
    private static final int      Y     = FLAT_FEET;
    private static final BlockPos TABLE = new BlockPos(40, Y, 0);
    private static final int      WIDE  = 1280, HIGH = 720;
    private static final int      WAIT  = 1200, JADE_WAIT = 30;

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
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, false);
                table(context, server);
                waiting(context, server);
                called(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void table(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 40.5, Y, 4.5);
        context.waitTicks(10);
        server.runCommand("fill 39 " + Y + " -1 41 " + Y + " 1 voidheart:oculus_table");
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
        aimFrom(context, server, 40.5, Y, 3.2, 40.5, Y + 0.5, 1.9, 6);
        told(context, "jade-adrift", "Shows the worlds adrift nearby");
        server.runCommand("execute as @a run voidheart conquest last call");
        told(context, "jade-dark", "Its lights have gone out, and something gold lies far under it");
        server.runCommand("execute as @a run voidheart conquest last forget");
        told(context, "jade-adrift-again", "Shows the worlds adrift nearby");
        server.runCommand("execute as @a run voidheart conquest war start middling 1 verdant feudal strong");
        server.runCommand("execute as @a run voidheart conquest war skip 12");
        server.runCommand("execute as @a run voidheart conquest war pace 0");
        waitForClient(context, WAIT, "The table should come to tell of the war", minecraft -> !lines().isEmpty() && !lines().getFirst().equals("Shows the worlds adrift nearby"));
        told(context, "jade-war", lines().getFirst());
    }

    private static List<String> lines()
    {
        return WarTables.told(TABLE).stream().map(line -> line.text().getString()).toList();
    }

    private static void told(ClientGameTestContext context, String name, String first)
    {
        waitForClient(context, WAIT, "The table should tell " + first, minecraft -> !lines().isEmpty() && lines().getFirst().equals(first));
        context.waitTicks(JADE_WAIT);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDE, HIGH));
    }

    private static void waiting(ClientGameTestContext context, TestServerContext server)
    {
        aimCamera(server, 0.5, Y, 6.5, 0.5, Y + 1.6, 0);
        context.waitTicks(10);
        server.runCommand("execute as @a at @s run voidheart conquest line lay medium flesh claws+horns biped");
        server.runCommand("execute as @a at @s run voidheart conquest line beats 200");
        jade(context, server, "jade-waiting", "Waits for a Skull Perch to call it", soldier -> soldier.phase() == Soldier.Phase.RANKED && !soldier.enlisted());
    }

    private static void called(ClientGameTestContext context, TestServerContext server)
    {
        aimCamera(server, 0.5, Y, 70.5, 0.5, Y + 1.6, 64);
        context.waitTicks(20);
        server.runCommand("execute as @a at @s run voidheart conquest muster raise 8 medium flesh claws+horns+legs beast");
        jade(context, server, "jade-called", "Called to ", Soldier::enlisted);
    }

    private static void jade(ClientGameTestContext context, TestServerContext server, String name, String told, Predicate<Soldier> which)
    {
        waitFor(context, server, WAIT * 2, "A soldier should stand in its place", minecraft -> standing(minecraft, which).isPresent());
        var at = server.computeOnServer(minecraft ->
        {
            var soldier = standing(minecraft, which).orElseThrow();
            var said = MusterTelling.told(minecraft.overworld(), soldier).getString();
            expect(said.startsWith(told), "It should say \"" + told + "\", not \"" + said + "\"");
            player(minecraft).setGameMode(GameType.SPECTATOR);
            return soldier.getBoundingBox().getCenter();
        });
        aimFrom(context, server, at.x + 1.6, at.y - 0.6, at.z + 2.2, at.x, at.y, at.z, 6);
        context.waitTicks(JADE_WAIT);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDE, HIGH));
        server.runCommand("gamemode creative @a");
    }

    private static Optional<? extends Soldier> standing(MinecraftServer minecraft, Predicate<Soldier> which)
    {
        return minecraft.overworld().getEntities(FactoryContent.SOLDIER, soldier -> which.test(soldier) && soldier.phase() == Soldier.Phase.RANKED
                && soldier.position().distanceTo(soldier.post()) < 0.5).stream().findFirst();
    }
}
