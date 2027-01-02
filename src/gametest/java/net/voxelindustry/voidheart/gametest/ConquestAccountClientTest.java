package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.screen.PerchScreen;
import net.voxelindustry.voidheart.client.screen.WarLeanScreen;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.CommandingSkull;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterState;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import net.voxelindustry.voidheart.common.content.conquest.war.Account;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A perch named by typing on its screen, its squad's skull and the war it marches into going by that name, and what a war comes down to once it is over: told on
 * the table leant over, whether it was lost with its portal or won, and kept on the globe of the world that won it, the world closed and opened again between.
 */
public class ConquestAccountClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET, WAIT = 1200, SENT = 60, WIDE = 1280, HIGH = 720, PANEL_W = 248, PANEL_H = 236;
    private static final int      ROUNDS = 9;
    private static final BlockPos TABLE  = new BlockPos(-10, Y, 20), ANCHOR = TABLE.offset(-1, 0, -1);
    private static final Vec3     STANDS = new Vec3(-9.5, Y, 23.1), AT_PORTAL = new Vec3(2.5, Y, 36.5);
    private static final String   NAME   = "The Ash Choir", OTHER = "Stone Wake";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        Account lost;
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                server.runCommand("fill -16 " + FLAT_GROUND + " -4 16 " + FLAT_GROUND + " 48 voidheart:voidstone_bricks");
                ready(context);

                var perch = named(context, server);
                skull(context, server, perch);
                marches(context, server);
                table(context, server);
                lost = lost(context, server);
                globe(context, server, lost, "globe");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                ready(context);
                globe(context, server, lost, "globe-again");
                won(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void ready(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        resize(context, WIDE, HIGH, 2);
        hideGui(context, false);
    }

    // Named -----------------------------------------------------------------------------------------------------------

    private static BlockPos named(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, new Vec3(2.5, Y, 6.5), 180);
        command(server, "muster raise 8 medium flesh claws+horns biped");
        context.waitTicks(4);
        var perch = server.computeOnServer(minecraft -> MusterState.of(minecraft.overworld()).roads().perches().iterator().next());
        open(context, server, perch);
        screenShot(context, "unnamed", 40, 11);
        press(context, 40, 11);
        context.getInput().pressKey(InputConstants.KEY_E);
        context.getInput().typeChars("  " + NAME);
        context.waitTicks(3);
        expectClient(context, "The inventory key should type into the name rather than close the screen", minecraft -> minecraft.gui.screen() instanceof PerchScreen);
        screenShot(context, "writing", 200, 200);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        waitFor(context, server, SENT, () -> "Enter should name its squads, not " + called(server, perch), minecraft -> tile(minecraft, perch).name().equals(NAME));
        press(context, 40, 11);
        context.getInput().typeChars(" and more");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(8);
        expectClient(context, "Escape should only leave the name", minecraft -> minecraft.gui.screen() instanceof PerchScreen);
        expect(called(server, perch).equals(NAME), "And leave it as it was, not " + called(server, perch));
        press(context, 40, 11);
        context.getInput().pressKey(InputConstants.KEY_END);
        context.getInput().typeChars("!");
        press(context, 200, 200);
        waitFor(context, server, SENT, "A click elsewhere should name them too", minecraft -> tile(minecraft, perch).name().equals(NAME + "!"));
        press(context, 40, 11);
        context.getInput().pressKey(InputConstants.KEY_END);
        context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        waitFor(context, server, SENT, "And taking a letter off it", minecraft -> tile(minecraft, perch).name().equals(NAME));
        context.getInput().pressKey(InputConstants.KEY_E);
        waitForClient(context, SENT, "With the name left, the inventory key should close the screen again", minecraft -> minecraft.gui.screen() == null);
        open(context, server, perch);
        context.waitTicks(8);
        screenShot(context, "named", 200, 200);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(4);
        return perch;
    }

    private static void skull(ClientGameTestContext context, TestServerContext server, BlockPos perch)
    {
        waitFor(context, server, WAIT, "Its squad's skull should go by its name", minecraft -> skulls(minecraft).stream()
                .anyMatch(skull -> skull.getCustomName() != null && skull.getCustomName().getString().equals(NAME)));
        context.waitTicks(40);
        var at = server.computeOnServer(minecraft -> skulls(minecraft).getFirst().getBoundingBox().getCenter());
        aimFrom(context, server, at.x + 2.2, Y + 0.4, at.z + 2.4, at.x, at.y, at.z, 6);
        shot(context, "skull");
        aimFrom(context, server, perch.getX() + 2.5, Y, perch.getZ() + 2.5, perch.getX() + 0.5, Y + 0.5, perch.getZ() + 0.5, 40);
        shot(context, "perch");
    }

    private static void marches(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, AT_PORTAL, 0);
        command(server, "portal build 4 5");
        context.waitTicks(10);
        command(server, "portal give verdant feudal");
        stand(context, server, new Vec3(2.5, Y, 5.5), 0);
        command(server, "muster road 30");
        waitFor(context, server, WAIT * 2, () -> "The squad should go through under its name, not " + server.computeOnServer(minecraft ->
                waged(minecraft) + " with " + waged(minecraft).names() + " while " + MusterState.of(minecraft.overworld()).squads()),
                minecraft -> waged(minecraft).names().equals(List.of(NAME)));
    }

    // Over ------------------------------------------------------------------------------------------------------------

    private static void table(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill %d %d %d %d %d %d voidheart:oculus_table".formatted(TABLE.getX() - 1, Y, TABLE.getZ() - 1, TABLE.getX() + 1, Y, TABLE.getZ() + 1));
        stand(context, server, STANDS, 180);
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
    }

    /** Two kinds of squads landing by turns for most of an hour. */
    private static void fight(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, AT_PORTAL, 0);
        for (int round = 0; round < ROUNDS && server.computeOnServer(minecraft -> waged(minecraft).fought()); round++)
        {
            command(server, "portal fill");
            command(server, "portal cross 8 medium flesh claws+horns+wings beast " + NAME);
            command(server, "portal cross 8 medium earth claws+spines+hooked_legs beast " + OTHER);
            command(server, "war skip 6");
            context.waitTicks(2);
        }
        var names = server.computeOnServer(minecraft -> waged(minecraft).names());
        expect(names.contains(NAME) && names.contains(OTHER), "Both kinds should be known by their names, not " + names);
    }

    private static Account lost(ClientGameTestContext context, TestServerContext server)
    {
        fight(context, server);
        overTable(context, server, War.Outcome.FOUGHT);
        expectClient(context, "A war still fought should have no account", minecraft -> screen(minecraft).lean().sight().account().isEmpty());
        shot(context, "fought");
        leave(context);
        stand(context, server, AT_PORTAL, 0);
        command(server, "portal lose");
        var account = server.computeOnServer(minecraft -> waged(minecraft).account().orElseThrow());
        VoidHeart.LOGGER.info("CONQUEST account of the war lost: " + account);
        expect(!account.empty(), "Most of an hour's war should leave something to tell");
        overTable(context, server, War.Outcome.LOST);
        expectClient(context, "Whoever leans over it should be told the same", minecraft -> screen(minecraft).lean().sight().account().equals(Optional.of(account)));
        shot(context, "lost");
        account.cut().ifPresent(cut ->
        {
            hover(context, context.computeOnClient(minecraft -> screen(minecraft).firstPlaced()));
            context.waitTicks(4);
            expect(context.computeOnClient(minecraft -> screen(minecraft).pointed()) == cut.territory(), "Its line of where the way back was cut should light that land");
            shot(context, "lost-cut");
        });
        leave(context);
        return account;
    }

    /** The world that won hangs over the table with what its war came down to beside it. */
    private static void globe(ClientGameTestContext context, TestServerContext server, Account account, String name)
    {
        if (server.computeOnServer(minecraft -> waged(minecraft) != null))
            command(server, "war skip 11");
        server.runOnServer(minecraft ->
        {
            var past = AdriftWorlds.of(minecraft, player(minecraft).getUUID()).worlds().getFirst().orElseThrow().past();
            expect(past.beaten() == 1 && past.account().equals(Optional.of(account)), "The world should keep how it went, not " + past);
        });
        stand(context, server, STANDS, 180);
        waitForClient(context, WAIT, "The worlds adrift should hang over the table", minecraft -> WarTables.describe(ANCHOR).contains("there"));
        context.waitTicks(100);
        var at = context.computeOnClient(minecraft -> WarTables.hanging(ANCHOR, 0, minecraft.player.getEyePosition()));
        aimFrom(context, server, STANDS.x, Y, STANDS.z, at.x, at.y, at.z, 30);
        shot(context, name);
        for (int scale : new int[] { 3, 1 })
        {
            resize(context, scale == 3 ? 1920 : 1024, scale == 3 ? 1080 : 768, scale);
            context.waitTicks(4);
            context.takeScreenshot("conquest-account-" + name + "-" + scale);
        }
        resize(context, WIDE, HIGH, 2);
    }

    private static void won(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, AT_PORTAL, 0);
        command(server, "portal give highland machines");
        context.waitTicks(4);
        fight(context, server);
        command(server, "portal steep 100");
        overTable(context, server, War.Outcome.WON);
        VoidHeart.LOGGER.info("CONQUEST account of the war won: " + server.computeOnServer(minecraft -> waged(minecraft).account().orElseThrow()));
        expectClient(context, "A war won should be told of too", minecraft -> screen(minecraft).lean().sight().account().filter(account -> !account.empty()).isPresent());
        shot(context, "won");
        leave(context);
    }

    // Working it ------------------------------------------------------------------------------------------------------

    private static void overTable(ClientGameTestContext context, TestServerContext server, War.Outcome outcome)
    {
        aimFrom(context, server, STANDS.x, STANDS.y, STANDS.z, STANDS.x, Y + 0.7, TABLE.getZ() + 0.8, 6);
        waitForClient(context, WAIT, "The war should be shown on the table", minecraft -> WarTables.describe(ANCHOR).contains("land shown"));
        context.waitTicks(40);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForClient(context, SENT, "Using it should lean over it", minecraft -> minecraft.gui.screen() instanceof WarLeanScreen screen && screen.lean().over());
        waitForClient(context, SENT, "And show that it is " + outcome, minecraft -> screen(minecraft).lean().sight() != null && screen(minecraft).lean().sight().outcome() == outcome);
        context.getInput().setCursorPos(4, 4);
        context.waitTicks(30);
    }

    private static void leave(ClientGameTestContext context)
    {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        waitForClient(context, SENT, "The view should go back", minecraft -> !WarLean.leaning() && minecraft.gui.screen() == null);
    }

    private static WarLeanScreen screen(Minecraft minecraft)
    {
        return (WarLeanScreen) minecraft.gui.screen();
    }

    private static Waged waged(MinecraftServer minecraft)
    {
        return Wars.of(player(minecraft).getUUID());
    }

    private static PerchTile tile(MinecraftServer minecraft, BlockPos perch)
    {
        return (PerchTile) minecraft.overworld().getBlockEntity(perch);
    }

    private static String called(TestServerContext server, BlockPos perch)
    {
        return server.computeOnServer(minecraft -> tile(minecraft, perch).name());
    }

    private static List<? extends CommandingSkull> skulls(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(MusterContent.COMMANDING_SKULL, skull -> !skull.isRemoved());
    }

    private static void command(TestServerContext server, String what)
    {
        server.runCommand("execute as @a at @s run voidheart conquest " + what);
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, Vec3 at, int yaw)
    {
        server.runCommand("tp @a " + at.x + " " + at.y + " " + at.z + " " + yaw + " 0");
        context.waitTicks(4);
    }

    private static void open(ClientGameTestContext context, TestServerContext server, BlockPos perch)
    {
        aimFrom(context, server, perch.getX() + 2.5, Y, perch.getZ() + 2.5, perch.getX() + 0.5, Y + 0.3, perch.getZ() + 0.6, 4);
        rightClick(context);
        waitForClient(context, SENT, "The perch's screen should open", minecraft -> minecraft.gui.screen() instanceof PerchScreen);
        context.waitTicks(4);
    }

    private static int[] at(ClientGameTestContext context, int x, int y)
    {
        return context.computeOnClient(minecraft -> new int[] { (minecraft.getWindow().getGuiScaledWidth() - PANEL_W) / 2 + x, (minecraft.getWindow().getGuiScaledHeight() - PANEL_H) / 2 + y });
    }

    private static void press(ClientGameTestContext context, int x, int y)
    {
        click(context, at(context, x, y));
        context.waitTicks(2);
    }

    private static void screenShot(ClientGameTestContext context, String name, int x, int y)
    {
        hover(context, at(context, x, y));
        shot(context, name);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot(TestScreenshotOptions.of("conquest-account-" + name).withSize(WIDE, HIGH));
    }
}
