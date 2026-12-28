package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.PlacementPrediction;
import net.voxelindustry.voidheart.client.render.stainedglass.StainedGlassGhost;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassBlock;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Sets windows into openings by hand, checks they fill them whole, refuse one too small and come out as one item however they are broken, and that leaded
 * glass cuts into every one. Captures all of them by day and at night from both sides, the light they throw across a hall's floor through the day, and how
 * they look in hand and in the inventory.
 */
public class StainedGlassClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;
    /** The hall whose walls the light is watched from, its floor a block over the ground's. */
    private static final int HALL_WIDTH = 24, HALL_LENGTH = 24, HALL_HEIGHT = 12;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);
            try
            {
                setIn(context, server);
                joined(context, server);
                previewed(context, server);
                gallery(context, server);
                light(context, server);
                inHand(context, server);
            } finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void setIn(ClientGameTestContext context, TestServerContext server)
    {
        var glass = StainedGlass.HEART;
        // An opening of its size in a wall facing south, clicked in a corner of it
        server.runCommand("fill -4 " + Y + " 0 4 " + (Y + 8) + " 0 voidheart:voidstone_polished");
        server.runCommand("fill -2 " + (Y + 1) + " 0 2 " + (Y + 5) + " 0 air");
        aimFrom(context, server, 0.5, Y, 5.5, 0.5, Y + 3, 0.5);
        server.runOnServer(minecraft -> place(minecraft, glass, new BlockPos(-2, Y, 0), Direction.UP));
        server.runOnServer(minecraft -> expect(whole(minecraft, glass, new BlockPos(-2, Y + 1, 0), Direction.SOUTH), "The window should fill its opening"));
        context.waitTicks(5);
        shot(context, "set-in");

        // Mined in survival by a block in its middle, it goes whole and leaves one item
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.gameMode.destroyBlock(new BlockPos(1, Y + 3, 0));
            expect(count(minecraft, glass) == 0, "Every block of the window should go with one, " + count(minecraft, glass) + " are left");
        });
        context.waitTicks(3);
        shot(context, "breaking");
        server.runOnServer(minecraft -> expectDrops(minecraft, glass, 1, "mined in its middle"));
        clearScene(server);

        // By its first block, in creative, by an explosion's way and by a command
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            place(minecraft, glass, new BlockPos(0, Y, 0), Direction.UP);
            expect(whole(minecraft, glass, new BlockPos(-2, Y + 1, 0), Direction.SOUTH), "Survival should set it as creative does");
            player.gameMode.destroyBlock(new BlockPos(-2, Y + 1, 0));
            expect(count(minecraft, glass) == 0, "Every block should go with the first");
            expectDrops(minecraft, glass, 1, "mined by its first block");
            level.getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(0, Y, 0)).inflate(20)).forEach(ItemEntity::discard);

            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            for (var broken : new BlockPos[] { new BlockPos(-2, Y + 1, 0), new BlockPos(2, Y + 5, 0) })
            {
                place(minecraft, glass, new BlockPos(0, Y, 0), Direction.UP);
                player.gameMode.destroyBlock(broken);
                expect(count(minecraft, glass) == 0, "Creative should take it whole");
                expectDrops(minecraft, glass, 0, "broken in creative by " + broken);
            }
            place(minecraft, glass, new BlockPos(0, Y, 0), Direction.UP);
            level.destroyBlock(new BlockPos(0, Y + 2, 0), true);
            expect(count(minecraft, glass) == 0, "Losing a block to anything should take the rest");
            expectDrops(minecraft, glass, 1, "broken by nobody");

            // A structure's mirror and turn keep the picture whole
            var block = StainedGlassContent.window(glass);
            var state = block.state(Direction.SOUTH, glass.tile(0, 0));
            expect(state.mirror(Mirror.FRONT_BACK) == block.state(Direction.SOUTH, glass.tile(4, 0)), "Mirrored, its columns should change sides");
            expect(state.rotate(Rotation.CLOCKWISE_90) == block.state(Direction.WEST, glass.tile(0, 0)), "Turned, it should face the other way");
        });
        clearScene(server);

        // Set into tall grass, whose tops go as their feet do, it still stands whole
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var grass = net.minecraft.world.level.block.Blocks.TALL_GRASS.defaultBlockState();
            for (int x = -2; x <= 2; x++)
            {
                level.setBlock(new BlockPos(x, Y, 0), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                net.minecraft.world.level.block.DoublePlantBlock.placeAt(level, grass, new BlockPos(x, Y + 1, 0), 2);
            }
            expect(level.getBlockState(new BlockPos(0, Y + 2, 0)).is(net.minecraft.world.level.block.Blocks.TALL_GRASS), "Tall grass should fill the opening's foot");
            place(minecraft, glass, new BlockPos(0, Y, 0), Direction.UP);
            expect(whole(minecraft, glass, new BlockPos(-2, Y + 1, 0), Direction.SOUTH), "The window should stand whole where tall grass grew");
            player(minecraft).gameMode.destroyBlock(new BlockPos(0, Y + 2, 0));
        });
        clearScene(server);

        // No room for it, which it says over the hotbar
        server.runCommand("fill -2 " + (Y + 5) + " 0 2 " + (Y + 5) + " 0 voidheart:voidstone_polished");
        hideGui(context, false);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StainedGlassContent.window(glass))));
        aimFrom(context, server, 0.5, Y, 4.5, 0.5, Y + 1, 0.5, 10);
        rightClick(context);
        server.runOnServer(minecraft -> expect(count(minecraft, glass) == 0, "It should not go into an opening too small for it"));
        expect(overlay(context).equals("It needs an opening 5 wide and 5 tall"), "It should say what it needs, not: " + overlay(context));
        hideGui(context, true);

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var leaded = new SingleRecipeInput(new ItemStack(StainedGlassContent.LEADED_GLASS));
            var cut = level.recipeAccess().stonecutterRecipes().selectByInput(leaded.item()).entries().size();
            expect(cut == StainedGlass.ALL.size(), "Leaded glass should cut into every window, not " + cut);
        });
    }

    /** Walls join a window's left and right edges whichever is set first, never its front, and let go as it is taken out. */
    private static void joined(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 0);
        var glass = StainedGlass.WATCHER;
        var walls = new BlockPos[] { new BlockPos(-2, Y + 1, 0), new BlockPos(2, Y + 1, 0) };
        // Walls to the left first, those to the right once it stands
        server.runCommand("fill -4 " + Y + " 0 -2 " + (Y + 2) + " 0 cobblestone_wall");
        aimFrom(context, server, 0.5, Y, 5.5, 0.5, Y + 1.5, 0.5);
        server.runOnServer(minecraft ->
        {
            place(minecraft, glass, new BlockPos(0, Y - 1, 0), Direction.UP);
            expect(whole(minecraft, glass, new BlockPos(-1, Y, 0), Direction.SOUTH), "The window should stand beside the walls");
        });
        server.runCommand("fill 2 " + Y + " 0 4 " + (Y + 2) + " 0 voidheart:rime_stone_bricks_wall");
        server.runCommand("setblock 0 " + Y + " 1 cobblestone_wall");
        server.runOnServer(minecraft ->
        {
            expect(joins(minecraft, walls[0], Direction.EAST), "A wall set before the window should join its left edge");
            expect(joins(minecraft, walls[1], Direction.WEST), "A wall set after the window should join its right edge");
            expect(!joins(minecraft, new BlockPos(0, Y, 1), Direction.NORTH), "A wall should not join the window's front");
        });
        server.runCommand("setblock 0 " + Y + " 1 air");
        context.waitTicks(5);
        shot(context, "walls-joined");
        aimFrom(context, server, -3.5, Y + 1, 3.5, -1, Y + 1.5, 0.5);
        shot(context, "walls-joined-close");
        server.runOnServer(minecraft ->
        {
            player(minecraft).gameMode.destroyBlock(new BlockPos(0, Y + 1, 0));
            expect(!joins(minecraft, walls[0], Direction.EAST) && !joins(minecraft, walls[1], Direction.WEST), "The walls should let go of a window taken out");
        });
        clearArea(server, 0);
    }

    private static boolean joins(MinecraftServer minecraft, BlockPos pos, Direction side)
    {
        var state = minecraft.overworld().getBlockState(pos);
        expect(state.getBlock() instanceof WallBlock, "A wall should stand at " + pos + ", not " + state);
        return state.getValue(WallBlock.PROPERTY_BY_DIRECTION.get(side)) != WallSide.NONE;
    }

    /** The ghost of a held window stands where a click then sets it, and nowhere if it has no room. */
    private static void previewed(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 0);
        var glass = StainedGlass.HEART;
        server.runCommand("fill -4 " + Y + " 0 4 " + (Y + 7) + " 0 voidheart:voidstone_polished");
        server.runCommand("fill -2 " + (Y + 1) + " 0 2 " + (Y + 5) + " 0 air");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StainedGlassContent.window(glass))));
        aimFrom(context, server, 0.5, Y + 1, 4, 1.5, Y + 0.95, 0.5, 10);
        shot(context, "preview");
        var predicted = predicted(context);
        expect(predicted != null, "A window aimed at its opening should be previewed");
        rightClick(context);
        server.runOnServer(minecraft ->
        {
            expect(minecraft.overworld().getBlockState(predicted.pos()) == predicted.state(), "The click should set the window where it was previewed");
            expect(whole(minecraft, glass, new BlockPos(-2, Y + 1, 0), Direction.SOUTH), "The window should fill the opening it was previewed in");
        });
        shot(context, "preview-placed");

        // In the open
        clearArea(server, 0);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StainedGlassContent.window(StainedGlass.WORLD_TREE))));
        aimFrom(context, server, 0.5, Y + 1, 5, 0.5, Y, 0.9, 10);
        expect(predicted(context) != null, "A window should be previewed in the open");
        shot(context, "preview-open");

        // Too low a roof
        server.runCommand("fill -6 " + (Y + 4) + " -3 6 " + (Y + 4) + " 1 voidheart:voidstone_polished");
        context.waitTicks(5);
        expect(predicted(context) == null, "A window with no room should not be previewed");
        shot(context, "preview-no-room");
        clearArea(server, 0);
    }

    private static PlacementPrediction.Placed predicted(ClientGameTestContext context)
    {
        return context.computeOnClient(client -> client.hitResult instanceof BlockHitResult hit
                ? StainedGlassGhost.predict(client.player, client.level, InteractionHand.MAIN_HAND, hit) : null);
    }

    /** Every window in one long wall, seen from its front and from behind by day, at dusk and at night with lamps behind it. */
    private static void gallery(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 0);
        server.runCommand("fill -2 " + (Y - 1) + " -30 60 " + (Y + 9) + " -30 voidheart:voidstone_polished");
        server.runOnServer(minecraft ->
        {
            int x = 0;
            for (var glass : StainedGlass.ALL)
            {
                hang(minecraft, glass, new BlockPos(x, Y + 1, -30), Direction.SOUTH);
                x += glass.width() + 1;
            }
        });
        for (var time : new String[] { "noon", "13000", "midnight" })
        {
            freezeTime(server, time);
            if (time.equals("midnight"))
                server.runCommand("fill -2 " + Y + " -33 60 " + Y + " -33 sea_lantern");
            for (int part = 0; part < 4; part++)
            {
                double x = 8 + part * 16;
                aimFrom(context, server, x, Y + 2, -19.5, x, Y + 4, -30, 10);
                shot(context, "wall-" + time + "-" + part);
            }
        }
        freezeTime(server, "noon");
        aimFrom(context, server, 8, Y + 2, -40.5, 8, Y + 4, -30, 10);
        shot(context, "wall-behind");
        aimFrom(context, server, 29, Y + 2, -25.5, 31.5, Y + 4, -30, 6);
        shot(context, "tree-close");
        aimFrom(context, server, 34, Y + 2, -24.5, 34, Y + 4, -30, 6);
        shot(context, "alchemy-close");
        aimFrom(context, server, -1, Y + 1, -28, 6, Y + 3, -30, 6);
        shot(context, "slanting");
        server.runCommand("fill 0 " + Y + " -24 4 " + (Y + 3) + " -24 voidheart:leaded_glass");
        server.runCommand("fill 6 " + Y + " -24 10 " + (Y + 3) + " -24 voidheart:leaded_glass_pane[east=true,west=true]");
        aimFrom(context, server, 5.5, Y, -18, 5.5, Y + 2, -24, 6);
        shot(context, "leaded");
    }

    /** A closed hall with a window in each wall, its light watched through the day. */
    private static void light(ClientGameTestContext context, TestServerContext server)
    {
        int x0 = 100, z0 = 0, x1 = x0 + HALL_WIDTH, z1 = z0 + HALL_LENGTH;
        tpFlying(server, x0 + 12, Y + 3, z0 + 12);
        context.waitTicks(40);
        server.runCommand("fill " + x0 + " " + (Y - 1) + " " + z0 + " " + x1 + " " + (Y + HALL_HEIGHT) + " " + z1 + " voidheart:voidstone_bricks hollow");
        server.runCommand("fill " + (x0 + 1) + " " + (Y - 1) + " " + (z0 + 1) + " " + (x1 - 1) + " " + (Y - 1) + " " + (z1 - 1) + " quartz_block");
        // Something for it to climb and something to stop it
        server.runCommand("fill " + (x0 + 6) + " " + Y + " " + (z0 + 8) + " " + (x0 + 7) + " " + Y + " " + (z0 + 9) + " quartz_block");
        server.runCommand("setblock " + (x0 + 5) + " " + Y + " " + (z0 + 14) + " quartz_slab");
        server.runCommand("fill " + (x0 + 3) + " " + Y + " " + (z0 + 12) + " " + (x0 + 3) + " " + (Y + 6) + " " + (z0 + 12) + " voidheart:voidstone_pillar");
        server.runOnServer(minecraft ->
        {
            hang(minecraft, StainedGlass.WORLD_TREE, new BlockPos(x0, Y + 2, z0 + 14), Direction.EAST);
            hang(minecraft, StainedGlass.HEART, new BlockPos(x1, Y + 2, z0 + 10), Direction.WEST);
            hang(minecraft, StainedGlass.PALE_RIDER, new BlockPos(x0 + 10, Y + 2, z0), Direction.SOUTH);
        });
        for (var time : new String[] { "1000", "3000", "noon", "8000", "9500", "11000", "midnight" })
        {
            freezeTime(server, time);
            aimFrom(context, server, x0 + 21, Y + 6, z0 + 21, x0 + 7, Y, z0 + 10, 60);
            shot(context, "light-" + time);
            // Toward the east wall's window
            aimFrom(context, server, x0 + 4, Y + 6, z0 + 21, x0 + 18, Y, z0 + 11, 10);
            shot(context, "light-east-" + time);
        }
        freezeTime(server, "9500");
        aimFrom(context, server, x0 + 11, Y + 1, z0 + 16, x0 + 5, Y, z0 + 10, 60);
        shot(context, "light-close");
        for (int step = 0; step < 4; step++)
        {
            aimFrom(context, server, x0 + 11 + step * 0.4, Y + 2, z0 + 16 - step, x0 + 5, Y, z0 + 10, 3);
            shot(context, "light-sweep-" + step);
        }
        // Straight down on it, then across the hall and past where it softens
        aimFrom(context, server, x0 + 8, Y + 5, z0 + 13, x0 + 5, Y, z0 + 12, 6);
        shot(context, "light-above");
        freezeTime(server, "1000");
        for (int away : new int[] { 10, 18, 30, 44 })
        {
            // From outside, through a wall taken down for it
            server.runCommand("fill " + (x0 + 1) + " " + Y + " " + z1 + " " + (x1 - 1) + " " + (Y + 8) + " " + z1 + " air");
            aimFrom(context, server, x0 + 14, Y + 6, z0 + 12 + away, x0 + 16, Y, z0 + 12, away == 10 ? 60 : 10);
            shot(context, "light-away-" + away);
        }
        freezeTime(server, "9500");
        aimFrom(context, server, x0 + 11, Y + 1, z0 + 16, x0 + 5, Y, z0 + 10, 60);
        server.runCommand("weather rain");
        context.waitTicks(200);
        shot(context, "light-rain");
        server.runCommand("weather clear");
        context.waitTicks(200);
        // Taken out, its light goes with it
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(new BlockPos(x0, Y + 4, z0 + 12), false));
        context.waitTicks(10);
        shot(context, "light-gone");
    }

    private static void inHand(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 0);
        freezeTime(server, "noon");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var inventory = player.getInventory();
            inventory.clearContent();
            int slot = 0;
            for (var glass : StainedGlass.ALL)
                inventory.setItem(slot++, new ItemStack(StainedGlassContent.window(glass)));
            inventory.setItem(slot++, new ItemStack(StainedGlassContent.LEADED_GLASS));
            inventory.setItem(slot, new ItemStack(StainedGlassContent.LEADED_GLASS_PANE));
            var level = minecraft.overworld();
            for (int i = 0; i < 3; i++)
            {
                var item = new ItemEntity(level, i * 1.2 - 1, Y, 3.5, new ItemStack(StainedGlassContent.window(StainedGlass.ALL.get(i))), 0, 0, 0);
                item.setNeverPickUp();
                level.addFreshEntity(item);
            }
        });
        hideGui(context, false);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 0.5, 4, 10);
        shot(context, "first-person");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(5);
        shot(context, "third-person");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.runOnClient(minecraft ->
        {
            var lines = new ItemStack(StainedGlassContent.window(StainedGlass.PALE_RIDER)).getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL);
            expect(lines.stream().anyMatch(line -> line.getString().equals("4x5")), "The tooltip should give the size as 4x5, not " + lines);
        });
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player)));
        context.waitTicks(5);
        shot(context, "inventory");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
    }

    // Helpers

    /** Uses the window's item on a face of a block, as the player stands. */
    private static void place(MinecraftServer minecraft, StainedGlass glass, BlockPos on, Direction face)
    {
        var player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StainedGlassContent.window(glass)));
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false));
    }

    /** Sets a window in block by block, as a rebuild does, its lower left block at a place. */
    private static void hang(MinecraftServer minecraft, StainedGlass glass, BlockPos corner, Direction facing)
    {
        var block = StainedGlassContent.window(glass);
        var right = StainedGlassBlock.right(facing);
        for (int tile = 0; tile < glass.tiles(); tile++)
            minecraft.overworld().setBlockAndUpdate(corner.relative(right, glass.column(tile)).above(glass.row(tile)), block.state(facing, tile));
        expect(whole(minecraft, glass, corner, facing), glass + " set block by block should stand whole");
    }

    private static boolean whole(MinecraftServer minecraft, StainedGlass glass, BlockPos corner, Direction facing)
    {
        var block = StainedGlassContent.window(glass);
        var right = StainedGlassBlock.right(facing);
        for (int tile = 0; tile < glass.tiles(); tile++)
            if (minecraft.overworld().getBlockState(corner.relative(right, glass.column(tile)).above(glass.row(tile))) != block.state(facing, tile))
                return false;
        return true;
    }

    private static int count(MinecraftServer minecraft, StainedGlass glass)
    {
        int count = 0;
        for (var pos : BlockPos.betweenClosed(-8, Y - 1, -4, 8, Y + 9, 4))
            if (minecraft.overworld().getBlockState(pos).is(StainedGlassContent.window(glass)))
                count++;
        return count;
    }

    private static void expectDrops(MinecraftServer minecraft, StainedGlass glass, int expected, String how)
    {
        int found = 0;
        for (var item : minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(0, Y, 0)).inflate(20)))
            if (item.getItem().is(StainedGlassContent.window(glass).asItem()))
                found += item.getItem().getCount();
        expect(found == expected, "A window " + how + " should drop " + expected + ", not " + found);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("stained-glass-" + name).withSize(1280, 720));
    }
}
