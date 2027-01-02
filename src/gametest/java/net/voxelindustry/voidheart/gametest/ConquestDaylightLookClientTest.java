package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.screen.WarLeanScreen;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures the daylight set in a drum, a perch, a core and a table, part way and whole, and leaning over a table with two wars and then three. */
public class ConquestDaylightLookClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    private static final BlockPos TABLE  = new BlockPos(0, Y, 0), ANCHOR = TABLE.offset(-1, 0, -1);
    private static final BlockPos PERCH  = new BlockPos(9, Y, 0);
    private static final int      WIDE   = 1280, HIGH = 720, WAIT = 1200;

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
                server.runCommand("fill -26 " + FLAT_GROUND + " -26 26 " + FLAT_GROUND + " 16 minecraft:polished_deepslate");
                resize(context, WIDE, HIGH, 2);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                drum(context, server);
                perch(context, server);
                core(context, server);
                table(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static BlockPos near(TestServerContext server, BlockPos about, Class<? extends Daylit> kind)
    {
        return server.computeOnServer(minecraft -> BlockPos.betweenClosedStream(about.offset(-26, -1, -14), about.offset(26, 6, 14)).filter(pos -> kind.isInstance(minecraft.overworld().getBlockEntity(pos)))
                .findFirst().map(BlockPos::immutable).orElseThrow());
    }

    private static void set(ClientGameTestContext context, TestServerContext server, BlockPos pos, int count)
    {
        server.runOnServer(minecraft -> ((Daylit) minecraft.overworld().getBlockEntity(pos)).setDaylight(count));
        context.waitTicks(34);
    }

    private static void drum(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 7.5, Y, -12.5);
        server.runCommand("execute as @a at @s rotated 180 0 run tp @s ~ ~ ~ 180 0");
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest line lay medium flesh claws+horns biped");
        context.waitTicks(10);
        var drum = near(server, new BlockPos(0, Y, -16), ScoreDrumTile.class);
        double x = drum.getX() + 0.5, z = drum.getZ() + 0.5;
        aimFrom(context, server, x + 1.2, Y, z + 4, x, Y + 0.7, z, 20);
        shot(context, "drum-0");
        for (int count : new int[] { 1, 3, 4 })
        {
            set(context, server, drum, count);
            shot(context, "drum-" + count);
        }
        aimFrom(context, server, x + 0.8, Y - 0.6, z + 2.6, x + 0.4, Y + 0.4, z + 1.2, 4);
        shot(context, "drum-near");
        aimFrom(context, server, x + 6, Y + 3, z + 9, x, Y + 0.7, z, 4);
        shot(context, "drum-far");
        freezeTime(server, "noon");
        context.waitTicks(4);
        shot(context, "drum-day");
        freezeTime(server, "midnight");
    }

    private static void perch(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, PERCH.getX() + 0.5, Y, 3.5, PERCH.getX() + 0.5, Y, 0.5, 4);
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setSelectedSlot(0);
            player(minecraft).getInventory().setItem(0, new ItemStack(MusterContent.PERCH));
            useOn(player(minecraft), PERCH.below());
            player(minecraft).getInventory().setItem(0, ItemStack.EMPTY);
        });
        context.waitTicks(4);
        double x = PERCH.getX() + 0.5, z = PERCH.getZ() + 0.5;
        aimFrom(context, server, x + 0.9, Y - 0.2, z + 2.2, x, Y + 0.6, z, 6);
        for (int count : new int[] { 0, 1, 2 })
        {
            set(context, server, PERCH, count);
            shot(context, "perch-" + count);
        }
        freezeTime(server, "noon");
        context.waitTicks(4);
        shot(context, "perch-day");
        freezeTime(server, "midnight");
    }

    private static void core(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a -12.5 " + Y + " 4.5 0 0");
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest portal build");
        context.waitTicks(4);
        var core = near(server, new BlockPos(-12, Y, 8), ConquestCoreTile.class);
        var inward = server.computeOnServer(minecraft -> ((ConquestCoreTile) minecraft.overworld().getBlockEntity(core)).shape().inward(core));
        double x = core.getX() + 0.5, y = core.getY() + 0.5, z = core.getZ() + 0.5;
        aimFrom(context, server, x + inward.getStepX() * 1.2 + 0.4, y - 1.6, z - 2.6, x, y, z, 6);
        for (int count : new int[] { 0, 2, 6 })
        {
            set(context, server, core, count);
            shot(context, "core-" + count);
        }
        var side = inward.getAxis() == Direction.Axis.Y ? Direction.EAST : inward.getOpposite();
        aimFrom(context, server, x + side.getStepX() * 2.2, y - 1.2, z - 2, x, y, z, 4);
        shot(context, "core-corner");
        aimFrom(context, server, x + 3, Y, z - 8, x + 2, Y + 2, z, 4);
        shot(context, "core-far");
        freezeTime(server, "noon");
        context.waitTicks(4);
        shot(context, "core-day");
        freezeTime(server, "midnight");
    }

    private static void table(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
        aimFrom(context, server, 0.5, Y, 3.6, 0.5, Y + 0.6, 0.5, 4);
        server.runOnServer(minecraft ->
        {
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player(minecraft).getUUID()));
            player(minecraft).getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
            useOn(player(minecraft), TABLE);
            player(minecraft).getInventory().setItem(0, ItemStack.EMPTY);
        });
        server.runCommand("execute as @a run voidheart conquest war start middling 1 verdant feudal strong");
        server.runCommand("execute as @a run voidheart conquest war skip 25");
        context.waitFor(minecraft -> WarTables.describe(ANCHOR).contains("land shown"), WAIT);
        context.waitTicks(60);
        for (int count : new int[] { 0, 3, 8, 16, 24 })
        {
            set(context, server, TABLE, count);
            shot(context, "table-" + count);
        }
        aimFrom(context, server, 2.6, Y - 0.9, 2.9, 0.9, Y + 0.4, 0.9, 4);
        shot(context, "table-corner");
        freezeTime(server, "noon");
        aimFrom(context, server, 0.5, Y, 3.6, 0.5, Y + 0.6, 0.5, 4);
        shot(context, "table-day");
        freezeTime(server, "midnight");
        lean(context, server);
    }

    private static void lean(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, false);
        set(context, server, TABLE, 8);
        leanOver(context, "one-room");
        server.runCommand("execute as @a run voidheart conquest war beside");
        leanOver(context, "two");
        set(context, server, TABLE, 24);
        leanOver(context, "two-room");
        server.runCommand("execute as @a run voidheart conquest war beside");
        leanOver(context, "three");
    }

    private static void leanOver(ClientGameTestContext context, String name)
    {
        context.waitTicks(30);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForClient(context, WAIT, "The view should come to rest over the table", minecraft -> minecraft.gui.screen() instanceof WarLeanScreen screen && screen.lean().over());
        context.getInput().setCursorPos(4, 4);
        context.waitTicks(50);
        shot(context, "lean-" + name);
        var globe = context.computeOnClient(minecraft -> ((WarLeanScreen) minecraft.gui.screen()).lean().fronts().stream().map(front ->
                ((WarLeanScreen) minecraft.gui.screen()).globe(front.war())).filter(at -> at != null).reduce((one, other) -> other).orElse(null));
        if (globe != null)
        {
            hover(context, globe);
            context.waitTicks(20);
            shot(context, "lean-" + name + "-pointed");
        }
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(25);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot(TestScreenshotOptions.of("daylight-" + name).withSize(WIDE, HIGH));
    }
}
