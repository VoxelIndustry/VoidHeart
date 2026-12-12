package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.oculus.OculusSight;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.window.TideWindows;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.Optional;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Tide-glass panes set by a survival player: a window of them in a voidstone wall joins its frame and its neighbours, and each is kept under whoever set
 * it until it is broken, when it drops itself. An Oculus Table takes a Tide Lens, refuses a Memoriam Lens beside it, then looks through its owner's
 * panes as well as round itself; sneaking with an empty hand takes the lens back, and breaking the table lets it fall. Takes pictures of the window
 * head on and from an angle, by day and by night, and of a free-standing corner of panes.
 */
public class TideWindowsClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;
    private static final int G = FLAT_GROUND;
    private static final int WALL_Z = -6, WIDTH = 2, ROWS = 2;
    private static final BlockPos CORNER = new BlockPos(8, Y, -6);
    private static final BlockPos TABLE = new BlockPos(0, Y, 60);
    private static final int DROP_WAIT_TICKS = 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runCommand("fill -12 " + G + " -12 12 " + G + " 64 stone");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                window(context, server);
                lens(server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void window(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill " + (-WIDTH - 1) + " " + Y + " " + WALL_Z + " " + (WIDTH + 1) + " " + (Y + ROWS) + " " + WALL_Z + " voidheart:voidstone_bricks");
        server.runCommand("fill " + -WIDTH + " " + Y + " " + WALL_Z + " " + WIDTH + " " + (Y + ROWS - 1) + " " + WALL_Z + " air");
        tp(server, 0.5, Y, WALL_Z + 3.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, new ItemStack(ShoresContent.TIDE_GLASS_PANE, 64));
            player.getInventory().setSelectedSlot(0);
            for (int row = 0; row < ROWS; row++)
                for (int x = -WIDTH; x <= WIDTH; x++)
                    useOn(player, new BlockPos(x, G + row, WALL_Z));
            useOn(player, CORNER.below());
            useOn(player, CORNER.below().east());
            useOn(player, CORNER.below().south());

            var level = minecraft.overworld();
            var middle = level.getBlockState(new BlockPos(0, Y, WALL_Z));
            expect(middle.is(ShoresContent.TIDE_GLASS_PANE), "The window should be set, found " + middle);
            expect(middle.getValue(IronBarsBlock.EAST) && middle.getValue(IronBarsBlock.WEST), "A pane should join its neighbours");
            var edge = level.getBlockState(new BlockPos(-WIDTH, Y, WALL_Z));
            expect(edge.getValue(IronBarsBlock.WEST), "A pane should join the wall framing it");
            var corner = level.getBlockState(CORNER);
            expect(corner.getValue(IronBarsBlock.EAST) && corner.getValue(IronBarsBlock.SOUTH), "The corner pane should turn");
            var mine = TideWindows.get(level).windowsOf(Set.of(Optional.of(player.getUUID())));
            expect(!mine.isEmpty(), "The panes should be kept under their setter");
        });

        aimFrom(context, server, 0.5, Y, WALL_Z + 3.5, 0.5, Y + 1, WALL_Z + 0.5, 10);
        context.takeScreenshot("tide-window-front-day");
        aimFrom(context, server, 3.5, Y, WALL_Z + 2.5, 0.5, Y + 1, WALL_Z + 0.5, 10);
        context.takeScreenshot("tide-window-angle-day");
        aimFrom(context, server, CORNER.getX() + 2.5, Y + 0.5, CORNER.getZ() + 3.5, CORNER.getX() + 0.5, Y + 0.5, CORNER.getZ() + 0.5, 10);
        context.takeScreenshot("tide-window-corner-day");
        freezeTime(server, "midnight");
        aimFrom(context, server, 3.5, Y, WALL_Z + 2.5, 0.5, Y + 1, WALL_Z + 0.5, 10);
        context.takeScreenshot("tide-window-angle-night");
        freezeTime(server, "noon");

        var broken = new BlockPos(WIDTH, Y + 1, WALL_Z);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(broken).is(ShoresContent.TIDE_GLASS_PANE), "The window's top row should be set, found " + level.getBlockState(broken));
            level.destroyBlock(broken, true, player(minecraft));
            expect(TideWindows.get(level).windowsOf(Set.of(Optional.of(player(minecraft).getUUID()))).stream().noneMatch(broken::equals),
                    "A broken pane should no longer be kept");
        });
        waitFor(context, server, DROP_WAIT_TICKS, "A broken pane should drop itself",
                minecraft -> dropped(minecraft, broken, ShoresContent.TIDE_GLASS_PANE.asItem()) == 1);
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypes.ITEM, item -> true).forEach(item -> item.discard()));
    }

    private static void lens(TestServerContext server)
    {
        server.runCommand("fill -2 " + TABLE.getY() + " " + (TABLE.getZ() - 2) + " 2 " + TABLE.getY() + " " + (TABLE.getZ() + 2) + " voidheart:oculus_table");
        tp(server, 0.5, Y, TABLE.getZ() + 4.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++)
                    OculusTableStructure.getTile(level, TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            expect(!looksThroughWindows(minecraft), "Without a lens the table should not look through the panes");

            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.TIDE_LENS));
            player.getInventory().setSelectedSlot(0);
            useOn(player, TABLE);
            expect(OculusTableStructure.getTile(level, TABLE).getView().windows(), "The lens should be set in the table");
            expect(player.getMainHandItem().isEmpty(), "Setting it should spend it");
            expect(looksThroughWindows(minecraft), "With the lens the table should look through its owner's panes");

            player.getInventory().setItem(0, new ItemStack(WorksContent.MEMORIAM_LENS));
            useOn(player, TABLE);
            expect(!OculusTableStructure.getTile(level, TABLE).getView().reckoning(), "A Memoriam Lens should be refused beside it");
            player.getInventory().setItem(0, ItemStack.EMPTY);

            player.setShiftKeyDown(true);
            useOn(player, TABLE);
            player.setShiftKeyDown(false);
            expect(!OculusTableStructure.getTile(level, TABLE).getView().windows(), "Sneaking with an empty hand should take the lens back");
            expect(player.getInventory().countItem(VoidHeartItems.TIDE_LENS) == 1, "The lens should come back");

            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.TIDE_LENS));
            player.getInventory().setItem(1, ItemStack.EMPTY);
            for (int slot = 1; slot < player.getInventory().getContainerSize(); slot++)
                if (player.getInventory().getItem(slot).is(VoidHeartItems.TIDE_LENS))
                    player.getInventory().setItem(slot, ItemStack.EMPTY);
            useOn(player, TABLE);
            level.destroyBlock(TABLE, false);
            expect(dropped(minecraft, TABLE, VoidHeartItems.TIDE_LENS) == 1, "Breaking the table should let the lens fall");
        });
    }

    private static boolean looksThroughWindows(MinecraftServer minecraft)
    {
        var sight = OculusSight.of(minecraft.overworld(), TABLE);
        return sight.sources().stream().anyMatch(source -> !source.beholder() && source.pos().getZ() == WALL_Z && source.lowRange() == TideWindows.SIGHT);
    }

    private static int dropped(MinecraftServer minecraft, BlockPos at, Item item)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3), entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }
}
