package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.door.VoidDoorLinks;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorTile;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorEssence;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScar;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;
import net.voxelindustry.voidheart.common.energy.storage.RubrumCellItem;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;

import com.mojang.blaze3d.platform.InputConstants;
import net.voxelindustry.voidheart.client.render.energy.reactor.PulseArcsRender;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A failed reactor's blast goes out through the open ways in its reach, once. From the overworld, a Nether portal in its dead zone carries it to the
 * Nether's portal, whose chest of charged cells the exit's pulse empties though nobody stands there. From a pocket, the dead zone covers the whole
 * pocket: an open void door at the far wall carries it out to the overworld door it is linked to, and a shut one carries nothing.
 */
public class ReactorExitsClientTest implements FabricClientGameTest
{
    private static final int F = FLAT_FEET;

    private static final BlockPos OVERWORLD_CORE   = new BlockPos(0, F + 1, 0);
    // Its portal blocks at x 9 and 10, z 0, in the dead zone of a reactor half full of Contravoid
    private static final BlockPos OVERWORLD_PORTAL = new BlockPos(9, F, 0);
    private static final BlockPos NETHER_PORTAL    = new BlockPos(1, 64, 0);
    private static final BlockPos NETHER_CHEST     = NETHER_PORTAL.offset(2, 0, 3);

    private static final BlockPos OPEN_OAK = new BlockPos(30, F, 30);
    private static final BlockPos SHUT_OAK = new BlockPos(36, F, 30);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);

            throughNetherPortal(context, server);
            outOfAPocket(context, server);
        }
    }

    private static void throughNetherPortal(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            buildPortal(minecraft.overworld(), OVERWORLD_PORTAL);
            var nether = minecraft.getLevel(Level.NETHER);
            for (int x = -3; x <= 6; x++)
                for (int z = -4; z <= 5; z++)
                {
                    nether.setBlock(NETHER_PORTAL.offset(x, -1, z), Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    for (int y = 0; y < 5; y++)
                        nether.setBlock(NETHER_PORTAL.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            buildPortal(nether, NETHER_PORTAL);
            nether.setBlockAndUpdate(NETHER_CHEST, Blocks.CHEST.defaultBlockState());
            var cell = new ItemStack(RubrumContent.RUBRUM_CELL);
            RubrumCellItem.setCharge(cell, 10_000);
            ((Container) nether.getBlockEntity(NETHER_CHEST)).setItem(0, cell);

            minecraft.overworld().setBlockAndUpdate(OVERWORLD_CORE, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState());
        });
        aimFrom(context, server, OVERWORLD_PORTAL.getX() + 1, F, 6.5, OVERWORLD_PORTAL.getX() + 1, F + 1.5, 0.5, 3);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.waitTicks(5);
        server.runCommand("voidheart energy reactor fail " + OVERWORLD_CORE.getX() + " " + OVERWORLD_CORE.getY() + " " + OVERWORLD_CORE.getZ() + " 50 50 fiery");
        waitForClient(context, 20, "The portal's frame should arc as the blast goes through it",
                minecraft -> PulseArcsRender.arcing(false) > 0 && minecraft.level.getGameTime() > 0);
        for (var moment : List.of(1, 15, 30, 55))
        {
            context.waitTicks(moment == 1 ? 1 : 14);
            context.takeScreenshot("reactor-exit-portal-" + moment);
        }
        context.getInput().pressKey(InputConstants.KEY_F1);

        server.runOnServer(minecraft ->
        {
            var home = List.copyOf(ReactorScars.get(minecraft.overworld()).all());
            expect(home.size() == 1 && !home.getFirst().exit(), "The overworld should hold the reactor's own scar, found " + home);
            var nether = minecraft.getLevel(Level.NETHER);
            var exits = List.copyOf(ReactorScars.get(nether).all());
            expect(exits.size() == 1 && exits.getFirst().exit(), "The blast should come out once in the Nether, found " + exits);
            var exit = exits.getFirst();
            expect(new BlockPos(exit.x(), exit.y(), exit.z()).distManhattan(NETHER_PORTAL) <= 4,
                    "The exit scar should stand at the Nether's portal " + NETHER_PORTAL.toShortString() + ", found " + exit);
            expect(exit.radius() == ReactorScar.deadRadius(0.5F) && exit.aftermath() == ReactorEssence.FIERY && exit.start() == home.getFirst().start(),
                    "The exit scar should be as large and on the same clock as the reactor's, found " + exit);
            expect(RubrumCellItem.charge(((Container) nether.getBlockEntity(NETHER_CHEST)).getItem(0)) == 0,
                    "The exit's pulse should empty the cell in the Nether's chest");
            expect(ReactorScars.get(minecraft.overworld()).all().size() == 1, "The exit scar should never send the blast back on");
        });
    }

    private static void outOfAPocket(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("voidheart pocket create @a");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var pocket = pocket(minecraft);
            expect(pocket != null, "The pocket should be made");
            var centre = pocket.pocketPos().above(VoidHeartData.CENTER_ABOVE_HEART - pocket.heartRise());
            var core = centre.offset(-5, 0, -5);
            var openDoor = centre.offset(5, -2, 5);
            var shutDoor = centre.offset(5, -2, -5);
            voidLevel.setBlockAndUpdate(core, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState());
            placeDoor(voidLevel, openDoor, VoidHeartBlocks.VOID_DOOR, true);
            placeDoor(voidLevel, shutDoor, VoidHeartBlocks.VOID_DOOR, false);
            placeDoor(minecraft.overworld(), OPEN_OAK, Blocks.OAK_DOOR, true);
            placeDoor(minecraft.overworld(), SHUT_OAK, Blocks.OAK_DOOR, true);
            VoidDoorLinks.get(minecraft).link(GlobalPos.of(Level.OVERWORLD, OPEN_OAK), openDoor);
            VoidDoorLinks.get(minecraft).link(GlobalPos.of(Level.OVERWORLD, SHUT_OAK), shutDoor);
            ReactorScars.get(minecraft.overworld()).clear(minecraft.overworld());

            // A dry reactor's dead zone of 8 blocks would never reach the door 14 blocks off: only the pocket's cover does
            expect(Math.sqrt(core.distSqr(openDoor)) > ReactorScar.deadRadius(0), "The open door should stand past a dry reactor's own reach");
            var tile = (ContravoidReactorTile) voidLevel.getBlockEntity(core);
            var scar = tile.failNow(voidLevel, 0F, 0F, ReactorEssence.SUFFERING);
            var own = List.copyOf(ReactorScars.get(voidLevel).all());
            expect(own.size() == 1 && own.getFirst().deadCovers(openDoor.getX(), openDoor.getY(), openDoor.getZ(), voidLevel.getGameTime()),
                    "The pocket's scar should cover the whole pocket, found " + own + " from " + scar);

            var out = List.copyOf(ReactorScars.get(minecraft.overworld()).all());
            expect(out.size() == 1, "Only the open door should carry the blast out, found " + out);
            var exit = out.getFirst();
            expect(exit.exit() && exit.x() == OPEN_OAK.getX() && exit.z() == OPEN_OAK.getZ(), "The exit scar should stand at the open door's partner, found " + exit);
            expect(exit.radius() == ReactorScar.deadRadius(0), "The exit scar should keep the reactor's own size, not the pocket's, found " + exit);
        });
        aimFrom(context, server, OPEN_OAK.getX() + 0.5, F, OPEN_OAK.getZ() + 5.5, OPEN_OAK.getX() + 0.5, F + 1, OPEN_OAK.getZ() + 0.5, 3);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("reactor-exit-door");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    private static VoidHeartData pocket(MinecraftServer minecraft)
    {
        var player = minecraft.getPlayerList().getPlayers().getFirst();
        return VoidPocketState.getVoidPocketState(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY)).getHeartData(player.getUUID());
    }

    /**
     * An obsidian frame two wide and three tall inside, along X, its lower inner corner at pos, filled with portal blocks.
     */
    private static void buildPortal(ServerLevel level, BlockPos pos)
    {
        for (int x = -1; x <= 2; x++)
            for (int y = -1; y <= 3; y++)
                if (x == -1 || x == 2 || y == -1 || y == 3)
                    level.setBlock(pos.offset(x, y, 0), Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int x = 0; x <= 1; x++)
            for (int y = 0; y <= 2; y++)
                level.setBlock(pos.offset(x, y, 0), Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X),
                        Block.UPDATE_CLIENTS);
    }

    private static void placeDoor(ServerLevel level, BlockPos lower, Block block, boolean open)
    {
        level.setBlockAndUpdate(lower.below(), Blocks.STONE.defaultBlockState());
        var state = block.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.OPEN, open)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        level.setBlock(lower, state, Block.UPDATE_CLIENTS);
        level.setBlock(lower.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }
}
