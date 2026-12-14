package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.portal.DoorSurfaces;
import net.voxelindustry.voidheart.common.content.door.DoorSights;
import net.voxelindustry.voidheart.common.content.door.RiftKeys;
import net.voxelindustry.voidheart.common.content.door.VoidDoorLinks;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;

import java.util.function.Predicate;

/**
 * An oak door in the overworld linked to a void door of the pocket shows, once opened by hand, the pocket room it leads to: gold on one side of the void
 * door, lapis on the other, each seen from the matching side of the oak door. Shut, it drains away. A Rift Key's entry raised out of thin air plays its
 * opening, and the pocket door it holds open shows the overworld round the entry.
 */
public class DoorSightClientTest implements FabricClientGameTest
{
    private static final BlockPos PLATFORM = new BlockPos(0, 120, 0);
    /** The oak door, facing north, in the middle of the platform. */
    private static final BlockPos OAK = PLATFORM;
    private static final int SIGHT_WAIT = 200;

    private BlockPos voidDoor;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        var hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(camera);
                if (minecraft.gui.hud.isHidden() != hudHidden)
                    minecraft.gui.hud.toggle();
            });
        }
    }

    private void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule show_advancement_messages false");
            server.runCommand("gamemode survival @a");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getAbilities().invulnerable = true;
                VoidPocketState.getVoidPocketState(voidLevel(minecraft)).createPocket(voidLevel(minecraft), player.getUUID());
                heartData(minecraft).bonusFlexion(1 - VoidHeartData.ritesFlexion(VoidGrafts.attunementOf(player)));
                buildPlatform(minecraft.overworld());
            });

            // The pocket's terrain is laid once its chunks load, so the room is built after
            var heart = server.computeOnServer(minecraft -> heartData(minecraft).pocketPos());
            server.runCommand("execute in voidheart:void run tp @a " + (heart.getX() + 0.5) + " " + (heart.getY() + 8) + " " + (heart.getZ() + 0.5));
            context.waitTicks(40);
            world.getConnection().waitForChunksRender();
            server.runOnServer(this::buildPocketRoom);
            context.waitTicks(10);

            checkLinkedDoor(context, server);
            checkRiftEntry(context, server);
        }
    }

    private static ServerPlayer player(MinecraftServer minecraft)
    {
        return minecraft.getPlayerList().getPlayers().getFirst();
    }

    private static ServerLevel voidLevel(MinecraftServer minecraft)
    {
        return minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
    }

    private static VoidHeartData heartData(MinecraftServer minecraft)
    {
        return VoidPocketState.getVoidPocketState(voidLevel(minecraft)).getHeartData(player(minecraft).getUUID());
    }

    /**
     * An east-facing void door in a cleared room, gold blocks standing east of it and lapis west, lit by lamps.
     */
    private void buildPocketRoom(MinecraftServer minecraft)
    {
        var level = voidLevel(minecraft);
        var heart = heartData(minecraft).pocketPos();
        voidDoor = heart.offset(3, 3, -1);
        for (int x = -4; x <= 4; x++)
            for (int z = -3; z <= 3; z++)
            {
                level.setBlockAndUpdate(voidDoor.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++)
                    level.setBlockAndUpdate(voidDoor.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        placeDoor(level, voidDoor, VoidHeartBlocks.VOID_DOOR, Direction.EAST, false);
        for (int y = 0; y < 3; y++)
        {
            level.setBlockAndUpdate(voidDoor.offset(3, y, -1), Blocks.GOLD_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(voidDoor.offset(2, y, 1), Blocks.GOLD_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(voidDoor.offset(-3, y, 0), Blocks.LAPIS_BLOCK.defaultBlockState());
        }
        level.setBlockAndUpdate(voidDoor.offset(2, -1, 0), Blocks.SEA_LANTERN.defaultBlockState());
        level.setBlockAndUpdate(voidDoor.offset(-2, -1, 0), Blocks.SEA_LANTERN.defaultBlockState());
    }

    private static void placeDoor(ServerLevel level, BlockPos lower, Block block, Direction facing, boolean open)
    {
        var state = block.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.OPEN, open).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        level.setBlockAndUpdate(lower, state);
        level.setBlockAndUpdate(lower.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private static void buildPlatform(ServerLevel level)
    {
        for (int x = -7; x <= 7; x++)
            for (int z = -7; z <= 7; z++)
            {
                level.setBlockAndUpdate(PLATFORM.offset(x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
                for (int y = 0; y < 4; y++)
                    level.setBlockAndUpdate(PLATFORM.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        placeDoor(level, OAK, Blocks.OAK_DOOR, Direction.NORTH, false);
        // Something to see through the pocket door: an emerald column north of the oak door, a redstone one south
        for (int y = 0; y < 3; y++)
        {
            level.setBlockAndUpdate(OAK.offset(1, y, -3), Blocks.EMERALD_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(OAK.offset(-1, y, 3), Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
    }

    private static void tp(TestServerContext server, String dimension, double x, double y, double z, double lookX, double lookY, double lookZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + y + " " + z + " facing " + lookX + " " + lookY + " " + lookZ);
    }

    private static void waitForClient(ClientGameTestContext context, String message, Predicate<net.minecraft.client.Minecraft> condition)
    {
        try
        {
            context.waitFor(condition, SIGHT_WAIT);
        }
        catch (AssertionError | RuntimeException exception)
        {
            throw new AssertionError(message, exception);
        }
    }

    /**
     * The oak door, linked to the void door, shows nothing while shut. Opened by hand it plays its opening and shows the pocket room, from either side.
     */
    private void checkLinkedDoor(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> VoidDoorLinks.get(minecraft).link(GlobalPos.of(Level.OVERWORLD, OAK), voidDoor));
        server.runOnServer(minecraft -> DoorSights.scanSoon());

        // From the south, behind the north-facing door: walking in northward comes out of the void door eastward, toward the gold
        tp(server, "minecraft:overworld", OAK.getX() + 0.5, OAK.getY(), OAK.getZ() + 2.5, OAK.getX() + 0.5, OAK.getY() + 0.3, OAK.getZ() + 0.5);
        context.waitTicks(5);
        context.waitFor(minecraft -> minecraft.level != null && minecraft.player != null, SIGHT_WAIT);
        waitForClient(context, "The linked oak door should be sent its far side", minecraft -> DoorSurfaces.knows(OAK));
        if (context.computeOnClient(minecraft -> DoorSurfaces.drawn(OAK)))
            throw new AssertionError("A shut door should show no surface");

        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("door-sight-shut");
        context.getInput().pressKey(options -> options.keyUse);
        for (int frame : new int[] { 2, 4, 4, 6 })
        {
            context.waitTicks(frame);
            context.takeScreenshot("door-sight-opening-" + frame);
        }
        waitForClient(context, "The opened oak door should show the pocket room", minecraft -> DoorSurfaces.seesThrough(OAK));
        if (!server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(OAK).getValue(DoorBlock.OPEN)))
            throw new AssertionError("A plain use should have opened the oak door");
        context.waitTicks(5);
        context.takeScreenshot("door-sight-open-back");

        // Aslant from the south east, so the view must shift with the eye
        tp(server, "minecraft:overworld", OAK.getX() + 2.2, OAK.getY(), OAK.getZ() + 2.4, OAK.getX() + 0.5, OAK.getY() + 0.3, OAK.getZ() + 0.5);
        context.waitTicks(5);
        context.takeScreenshot("door-sight-open-aslant");

        // From the north, in front of it: walking in southward comes out of the void door westward, toward the lapis
        tp(server, "minecraft:overworld", OAK.getX() + 0.5, OAK.getY(), OAK.getZ() - 2.5, OAK.getX() + 0.5, OAK.getY() + 0.3, OAK.getZ() + 0.5);
        context.waitTicks(5);
        context.takeScreenshot("door-sight-open-front");

        // Shut, it drains and goes
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = level.getBlockState(OAK);
            ((DoorBlock) state.getBlock()).setOpen(null, level, state, OAK, false);
        });
        context.waitTicks(4);
        context.takeScreenshot("door-sight-draining");
        context.waitFor(minecraft -> !DoorSurfaces.drawn(OAK), SIGHT_WAIT);

        // Walked through while open, the player comes out by the gold
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = level.getBlockState(OAK);
            ((DoorBlock) state.getBlock()).setOpen(null, level, state, OAK, true);
        });
        server.runCommand("execute in minecraft:overworld run tp @a " + (OAK.getX() + 0.5) + " " + OAK.getY() + " " + (OAK.getZ() + 0.5) + " 180 0");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (player.level() != voidLevel(minecraft) || !player.blockPosition().equals(voidDoor.east()))
                throw new AssertionError("Walking north into the oak door should come out east of the void door, got " + player.level().dimension() + " " + player.blockPosition());
        });
        context.waitFor(minecraft -> minecraft.level != null && minecraft.player != null, SIGHT_WAIT);
        context.waitTicks(20);
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    /**
     * A Rift Key raises its entry out of thin air on the platform: it plays its opening there, and the void door it opens shows the platform round it.
     */
    private void checkRiftEntry(ClientGameTestContext context, TestServerContext server)
    {
        var entry = PLATFORM.offset(4, 0, -1);
        tp(server, "minecraft:overworld", entry.getX() + 0.5, entry.getY(), entry.getZ() + 3.5, entry.getX() + 0.5, entry.getY() + 0.3, entry.getZ() + 0.5);
        context.waitTicks(10);
        context.waitFor(minecraft -> minecraft.level != null && minecraft.player != null, SIGHT_WAIT);
        context.getInput().pressKey(InputConstants.KEY_F1);

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var key = new ItemStack(VoidHeartItems.RIFT_KEY);
            RiftKeys.bind(player, key, voidLevel(minecraft), voidDoor);
            // The key raises its entry one block ahead of the player, who faces north
            player.teleportTo(entry.getX() + 0.5, entry.getY(), entry.getZ() + 1.5);
            player.setYRot(180);
            if (!RiftKeys.open(player, key, key.get(VoidHeartDataComponents.RIFT_KEY_LINK), null))
                throw new AssertionError("The bound key should raise an entry");
        });
        tp(server, "minecraft:overworld", entry.getX() + 1.8, entry.getY(), entry.getZ() + 3.2, entry.getX() + 0.5, entry.getY() + 0.3, entry.getZ() + 0.5);
        for (int frame : new int[] { 3, 5, 8 })
        {
            context.waitTicks(frame);
            context.takeScreenshot("door-sight-rift-raising-" + frame);
        }
        waitForClient(context, "The raised entry should show the pocket room", minecraft -> DoorSurfaces.seesThrough(entry));
        context.waitTicks(5);
        context.takeScreenshot("door-sight-rift-open");

        // In the pocket, the void door the rift holds open looks out on the platform
        tp(server, "voidheart:void", voidDoor.getX() + 3.5, voidDoor.getY(), voidDoor.getZ() + 0.5, voidDoor.getX() + 0.5, voidDoor.getY() + 0.3, voidDoor.getZ() + 0.5);
        context.waitTicks(10);
        context.waitFor(minecraft -> minecraft.level != null && minecraft.player != null, SIGHT_WAIT);
        world(context);
        waitForClient(context, "The pocket door the rift holds open should show the platform", minecraft -> DoorSurfaces.seesThrough(voidDoor));
        context.waitTicks(5);
        context.takeScreenshot("door-sight-rift-pocket-side");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    private static void world(ClientGameTestContext context)
    {
        context.waitFor(minecraft -> minecraft.level != null && minecraft.player != null, SIGHT_WAIT);
    }
}
