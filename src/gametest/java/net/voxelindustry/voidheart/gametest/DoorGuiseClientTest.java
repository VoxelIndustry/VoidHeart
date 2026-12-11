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
import net.voxelindustry.voidheart.client.render.door.DoorGuise;
import net.voxelindustry.voidheart.common.content.door.VoidDoorLinks;
import net.voxelindustry.voidheart.common.content.door.VoidDoorTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

/**
 * A bound Void Key clicked on an oak door links it, and the door turns into a void door from where the key touched it, staying one, open or shut, even
 * after the player walks away and back. Linking the void door to a spruce door instead turns the oak door back and the spruce one into a void door. The
 * oak door is still an oak door throughout, and drops as one.
 */
public class DoorGuiseClientTest implements FabricClientGameTest
{
    private static final BlockPos PLATFORM = new BlockPos(0, 120, 0);
    private static final BlockPos OAK = PLATFORM;
    private static final BlockPos SPRUCE = PLATFORM.offset(3, 0, 0);
    private static final int WAIT = 200;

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
                var voidLevel = voidLevel(minecraft);
                VoidPocketState.getVoidPocketState(voidLevel).createPocket(voidLevel, player.getUUID());
                buildPlatform(minecraft.overworld());
            });
            var heart = server.computeOnServer(minecraft -> VoidPocketState.getVoidPocketState(voidLevel(minecraft)).getHeartData(player(minecraft).getUUID()).pocketPos());
            server.runCommand("execute in voidheart:void run tp @a " + (heart.getX() + 0.5) + " " + (heart.getY() + 8) + " " + (heart.getZ() + 0.5));
            context.waitTicks(40);
            world.getConnection().waitForChunksRender();
            server.runOnServer(minecraft ->
            {
                var level = voidLevel(minecraft);
                voidDoor = heart.offset(3, 3, -1);
                level.setBlockAndUpdate(voidDoor.below(), Blocks.STONE.defaultBlockState());
                placeDoor(level, voidDoor, VoidHeartBlocks.VOID_DOOR, Direction.EAST);
                var tile = (VoidDoorTile) level.getBlockEntity(voidDoor);
                var key = new ItemStack(VoidHeartItems.VOID_KEY);
                key.set(VoidHeartDataComponents.DOOR_LINK, new VoidHeartDataComponents.DoorLink(voidDoor, tile.getId()));
                player(minecraft).getInventory().setItem(0, key);
            });

            checkLinking(context, server);
            checkRelinking(context, server);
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

    private static void placeDoor(ServerLevel level, BlockPos lower, Block block, Direction facing)
    {
        var state = block.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        level.setBlockAndUpdate(lower, state);
        level.setBlockAndUpdate(lower.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private static void buildPlatform(ServerLevel level)
    {
        for (int x = -6; x <= 9; x++)
            for (int z = -6; z <= 6; z++)
            {
                level.setBlockAndUpdate(PLATFORM.offset(x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
                for (int y = 0; y < 4; y++)
                    level.setBlockAndUpdate(PLATFORM.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        placeDoor(level, OAK, Blocks.OAK_DOOR, Direction.NORTH);
        placeDoor(level, SPRUCE, Blocks.SPRUCE_DOOR, Direction.NORTH);
    }

    private static void world(ClientGameTestContext context)
    {
        context.waitFor(minecraft -> minecraft.level != null && minecraft.player != null, WAIT);
    }

    /**
     * Clicked low on the door's left, the key links it and the void door seeps out from there; then it stays one, open, shut and seen again.
     */
    private void checkLinking(ClientGameTestContext context, TestServerContext server)
    {
        // Feet-anchored aim: looking at the door's foot from three blocks south puts the eye's ray on its lower half, left of its middle
        server.runCommand("execute in minecraft:overworld run tp @a " + (OAK.getX() + 0.3) + " " + OAK.getY() + " " + (OAK.getZ() + 3.2)
                + " facing " + (OAK.getX() + 0.3) + " " + (OAK.getY() - 1.2) + " " + (OAK.getZ() + 0.5));
        context.waitTicks(10);
        world(context);
        world(context);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.getInput().pressKey(options -> options.keyHotbarSlots[0]);
        context.waitTicks(2);
        context.takeScreenshot("door-guise-before");

        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            if (!VoidDoorLinks.get(minecraft).getVoidDoor(GlobalPos.of(Level.OVERWORLD, OAK)).filter(voidDoor::equals).isPresent())
                throw new AssertionError("A plain use of the bound key should link the oak door");
            if (minecraft.overworld().getBlockState(OAK).getValue(DoorBlock.OPEN))
                throw new AssertionError("Linking should not open the door");
        });
        context.waitFor(minecraft -> DoorGuise.turning(OAK), WAIT);
        for (int frame : new int[] { 1, 6, 6, 6 })
        {
            context.waitTicks(frame);
            // Named by how long it has been turning, since waiting and capturing take ticks of their own
            int age = Math.round(context.computeOnClient(minecraft -> DoorGuise.turnAge(OAK)));
            context.takeScreenshot("door-guise-turning-" + age);
        }
        context.waitFor(minecraft -> DoorGuise.settled(OAK), WAIT);
        context.waitTicks(10);
        context.takeScreenshot("door-guise-settled");

        if (!server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(OAK).is(Blocks.OAK_DOOR)))
            throw new AssertionError("The linked door should still be an oak door");

        // Opened, it swings as a void door and shows the pocket
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = level.getBlockState(OAK);
            ((DoorBlock) state.getBlock()).setOpen(null, level, state, OAK, true);
        });
        context.waitTicks(30);
        context.takeScreenshot("door-guise-open");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = level.getBlockState(OAK);
            ((DoorBlock) state.getBlock()).setOpen(null, level, state, OAK, false);
        });

        // Gone into the pocket and back, it shows as a void door at once
        server.runCommand("execute in voidheart:void run tp @a " + (voidDoor.getX() + 2.5) + " " + voidDoor.getY() + " " + (voidDoor.getZ() + 0.5));
        context.waitTicks(20);
        world(context);
        server.runCommand("execute in minecraft:overworld run tp @a " + (OAK.getX() + 1.5) + " " + OAK.getY() + " " + (OAK.getZ() + 3.5)
                + " facing " + (OAK.getX() + 1.5) + " " + (OAK.getY() - 0.4) + " " + (OAK.getZ() + 0.5));
        context.waitTicks(20);
        world(context);
        context.waitFor(minecraft -> DoorGuise.settled(OAK), WAIT);
        if (context.computeOnClient(minecraft -> DoorGuise.turning(OAK)))
            throw new AssertionError("A door already linked should show as a void door at once when its level is seen again");
        context.waitTicks(20);
        context.takeScreenshot("door-guise-seen-again");
    }

    /**
     * The void door linked to the spruce door instead: the oak door turns back from its middle, the spruce one into a void door.
     */
    private void checkRelinking(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> VoidDoorLinks.get(minecraft).link(GlobalPos.of(Level.OVERWORLD, SPRUCE), voidDoor));
        context.waitFor(minecraft -> DoorGuise.turning(OAK) && DoorGuise.turning(SPRUCE), WAIT);
        for (int frame : new int[] { 5, 7 })
        {
            context.waitTicks(frame);
            int age = Math.round(context.computeOnClient(minecraft -> DoorGuise.turnAge(OAK)));
            context.takeScreenshot("door-guise-relinking-" + age);
        }
        context.waitFor(minecraft -> !DoorGuise.turning(OAK) && !DoorGuise.settled(OAK) && DoorGuise.settled(SPRUCE), WAIT);
        context.waitTicks(10);
        context.takeScreenshot("door-guise-relinked");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }
}
