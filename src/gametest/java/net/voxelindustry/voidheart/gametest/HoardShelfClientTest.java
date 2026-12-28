package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.screen.ShelfScreen;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfBlock;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfTile;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfCategory;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfLayout;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Hoard Shelf worked by real clicks: a flask set on it goes in the hoard and keeps its place, plainly or sneaking, one taken comes out of it without
 * landing in the hand, it refuses without void energy, on a place kept for something else, to a stranger and with the hoard full, its screen keeps
 * places and picks a category, it follows the hoard as it changes, turns to a covenant's hoard, outlives a save and drops nothing of what it showed.
 * Captured on each side, in each look and with its screen at two sizes.
 */
public class HoardShelfClientTest implements FabricClientGameTest
{
    private static final BlockPos SHELF = new BlockPos(4, FLAT_FEET + 1, 8);
    private static final BlockPos WELL  = SHELF.offset(6, 0, 3);
    private static final UUID     MATE  = UUID.fromString("5f0c7f52-6f0b-4c39-9a51-0d2f5d1f7c11");
    private static final int      ROOM  = 500;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runOnServer(HoardShelfClientTest::build);
            context.waitTicks(20);

            checkSetDown(context, server);
            checkTaken(context, server);
            checkRefusals(context, server);
            checkScreen(context, server);
            checkFollows(context, server);
            checkShared(context, server);
            checkCovenant(context, server);
            capture(context, server);
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(20);
            server.runOnServer(minecraft ->
            {
                var shelf = shelf(minecraft);
                expect(shelf.getCategory() == ShelfCategory.OILS, "after reopening, the shelf follows " + shelf.getCategory());
                expect(of(VoidHeartItems.STILLWATER).equals(shelf.kept(0)), "after reopening, its first place is kept for " + shelf.kept(0));
                expect(of(VoidHeartItems.STILLWATER).equals(shelf.shown(0)), "after reopening, its first place shows " + shelf.shown(0));
            });
            expectClient(context, "the client was not told what the reopened shelf shows",
                    minecraft -> minecraft.level.getBlockEntity(SHELF) instanceof HoardShelfTile tile && of(VoidHeartItems.STILLWATER).equals(tile.shown(0)));
            checkBroken(context, server);
        }
    }

    private static void build(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var player = player(minecraft);
        VoidPocketState.getVoidPocketState(level).createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player.getUUID());
        hoard(minecraft).setCoffer(BlockPos.ZERO, ROOM);
        level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        for (int x = -2; x <= 2; x++)
            for (int y = -1; y <= 2; y++)
                level.setBlockAndUpdate(SHELF.offset(x, y, 1), Blocks.STONE_BRICKS.defaultBlockState());
        place(minecraft, SHELF, Direction.NORTH);
    }

    private static HoardShelfTile place(MinecraftServer minecraft, BlockPos pos, Direction facing)
    {
        minecraft.overworld().setBlockAndUpdate(pos, HoardContent.HOARD_SHELF.defaultBlockState().setValue(HoardShelfBlock.FACING, facing));
        var tile = (HoardShelfTile) minecraft.overworld().getBlockEntity(pos);
        tile.setOwner(player(minecraft).getUUID());
        return tile;
    }

    private static ItemVariant of(Item item)
    {
        return ItemVariant.of(item);
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    private static HoardShelfTile shelf(MinecraftServer minecraft)
    {
        return (HoardShelfTile) minecraft.overworld().getBlockEntity(SHELF);
    }

    private static HoardShelfTile shelf(MinecraftServer minecraft, BlockPos pos)
    {
        return (HoardShelfTile) minecraft.overworld().getBlockEntity(pos);
    }

    private static void aim(ClientGameTestContext context, TestServerContext server, int place)
    {
        aim(context, server, place, 0);
    }

    private static void aim(ClientGameTestContext context, TestServerContext server, int place, double raised)
    {
        aimFrom(context, server, SHELF.getX() + 0.5, FLAT_FEET, SHELF.getZ() - 1.5, SHELF.getX() + 1 - ShelfLayout.across(place),
                SHELF.getY() + ShelfLayout.floor(place) + 0.2 + raised, SHELF.getZ() + 0.5, 5);
    }

    private static void hold(ClientGameTestContext context, TestServerContext server, ItemStack stack)
    {
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.clearContent();
            inventory.setItem(inventory.getSelectedSlot(), stack.copy());
        });
        context.waitTicks(3);
    }

    private static int held(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount());
    }

    private static long count(TestServerContext server, Item item)
    {
        return server.computeOnServer(minecraft -> hoard(minecraft).count(of(item)));
    }

    private static ItemVariant shown(TestServerContext server, int place)
    {
        return server.computeOnServer(minecraft -> shelf(minecraft).shown(place));
    }

    /** Aimed higher by as much as sneaking lowers the eyes, so that it lands on the same spot. */
    private static void sneakClick(ClientGameTestContext context, TestServerContext server, int place)
    {
        aim(context, server, place, 0.35);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
    }

    /** Four flasks set at the four places, each going in the hoard and keeping its place, the last one sneaking. */
    private static void checkSetDown(ClientGameTestContext context, TestServerContext server)
    {
        Item[] flasks = { VoidHeartItems.STILLWATER, VoidHeartItems.SEARING_OIL, Items.GLASS_BOTTLE, GlebeContent.SOUR_SAP };
        for (int place = 0; place < flasks.length; place++)
        {
            aim(context, server, place);
            hold(context, server, new ItemStack(flasks[place], 3));
            if (place == 3)
                sneakClick(context, server, place);
            else
                rightClick(context);
            expect(count(server, flasks[place]) == 1, "setting " + flasks[place] + " down left " + count(server, flasks[place]) + " in the hoard");
            expect(held(server) == 2, "setting one of three down left " + held(server) + " in hand");
            expect(of(flasks[place]).equals(shown(server, place)), "place " + place + " shows " + shown(server, place) + " after " + flasks[place] + " was set there");
        }
        // The same kind again goes in beside the first
        aim(context, server, 0);
        hold(context, server, new ItemStack(VoidHeartItems.STILLWATER, 3));
        rightClick(context);
        rightClick(context);
        expect(count(server, VoidHeartItems.STILLWATER) == 3, "two more set down made " + count(server, VoidHeartItems.STILLWATER));
        context.takeScreenshot("hoard-shelf-first-person");
    }

    /** Taken one a click with an empty hand, which stays empty; the last of a kind leaves its place kept. */
    private static void checkTaken(ClientGameTestContext context, TestServerContext server)
    {
        hold(context, server, ItemStack.EMPTY);
        aim(context, server, 0);
        for (int taken = 1; taken <= 3; taken++)
        {
            rightClick(context);
            int had = taken;
            server.runOnServer(minecraft ->
            {
                var inventory = player(minecraft).getInventory();
                expect(inventory.countItem(VoidHeartItems.STILLWATER) == had, "after " + had + " clicks the player has " + inventory.countItem(VoidHeartItems.STILLWATER));
                expect(player(minecraft).getMainHandItem().isEmpty(), "a flask taken landed in the hand");
                expect(hoard(minecraft).count(of(VoidHeartItems.STILLWATER)) == 3 - had, "taking did not come out of the hoard");
            });
        }
        expect(shown(server, 0) == null, "a kind run out still stands on the shelf");
        // Hoarded any other way, it stands there again on its own
        server.runOnServer(minecraft -> hoard(minecraft).insert(of(VoidHeartItems.STILLWATER), 5));
        waitFor(context, server, 40, "a kind hoarded again did not come back to its place", minecraft -> of(VoidHeartItems.STILLWATER).equals(shelf(minecraft).shown(0)));
    }

    private static void checkRefusals(ClientGameTestContext context, TestServerContext server)
    {
        aim(context, server, 0);
        hold(context, server, new ItemStack(VoidHeartItems.ARCANE_OIL, 2));
        rightClick(context);
        expect(held(server) == 2 && count(server, VoidHeartItems.ARCANE_OIL) == 0, "a place kept for something else took an oil");
        expect(overlay(context).contains("Something else"), "nothing was said of the place being taken: " + overlay(context));

        hold(context, server, new ItemStack(VoidHeartItems.STILLWATER, 2));
        server.runOnServer(minecraft -> hoard(minecraft).setCoffer(BlockPos.ZERO, 1));
        rightClick(context);
        expect(held(server) == 2, "a full hoard took a flask");
        expect(overlay(context).contains("no room"), "nothing was said of the full hoard: " + overlay(context));
        server.runOnServer(minecraft -> hoard(minecraft).setCoffer(BlockPos.ZERO, ROOM));

        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, Blocks.AIR.defaultBlockState()));
        context.waitTicks(30);
        long before = count(server, VoidHeartItems.STILLWATER);
        rightClick(context);
        hold(context, server, ItemStack.EMPTY);
        rightClick(context);
        expect(count(server, VoidHeartItems.STILLWATER) == before, "the shelf moved a flask without void energy");
        expect(overlay(context).contains("void energy"), "nothing was said of the lack of energy: " + overlay(context));
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState()));
        context.waitTicks(30);

        server.runOnServer(minecraft ->
        {
            shelf(minecraft).setOwner(MATE);
            VoidPocketState.getVoidPocketState(minecraft.overworld()).createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), MATE);
            PocketHoard.get(minecraft).of(MATE).setCoffer(BlockPos.ZERO, ROOM);
            PocketHoard.get(minecraft).of(MATE).insert(of(VoidHeartItems.STILLWATER), 4);
        });
        context.waitTicks(25);
        rightClick(context);
        expect(server.computeOnServer(minecraft -> PocketHoard.get(minecraft).of(MATE).count(of(VoidHeartItems.STILLWATER))) == 4, "a stranger took from the shelf");
        sneakClick(context, server, 0);
        expectClient(context, "a stranger opened the shelf's screen", minecraft -> minecraft.gui.screen() == null);
        server.runOnServer(minecraft -> shelf(minecraft).setOwner(player(minecraft).getUUID()));
        context.waitTicks(25);
    }

    private static void openScreen(ClientGameTestContext context, TestServerContext server)
    {
        sneakClick(context, server, 0);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof ShelfScreen, 40);
        context.waitTicks(5);
    }

    private static int[] at(ClientGameTestContext context, java.util.function.Function<ShelfScreen, int[]> where)
    {
        return context.computeOnClient(minecraft -> where.apply((ShelfScreen) minecraft.gui.screen()));
    }

    /** Its places kept, freed and filled with a category through the screen. */
    private static void checkScreen(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            Item[] more = { VoidHeartItems.EMBER_DRAUGHT, VoidHeartItems.BULWARK_ELIXIR, VoidHeartItems.ARCANE_OIL, VoidHeartItems.ROOTING_OIL, VoidHeartItems.CONCUSSIVE_OIL,
                    VoidHeartItems.RAVENOUS_GOLD_FLASK, VoidHeartItems.BLACK_BLOOD };
            for (int index = 0; index < more.length; index++)
                hoard(minecraft).insert(of(more[index]), 10 - index);
            hoard(minecraft).insert(of(Items.COBBLESTONE), 20);
        });
        hold(context, server, ItemStack.EMPTY);
        aim(context, server, 0);
        openScreen(context, server);
        expect(context.computeOnClient(minecraft -> ((ShelfScreen) minecraft.gui.screen()).kindPosition(of(Items.COBBLESTONE))) == null, "the shelf offers cobblestone");
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-screen").withSize(1280, 720));

        // The fourth place kept for a draught instead of the sap
        click(context, at(context, screen -> screen.placePosition(3)));
        click(context, at(context, screen -> screen.kindPosition(of(VoidHeartItems.EMBER_DRAUGHT))));
        waitFor(context, server, 20, "the place picked was not kept for the kind picked", minecraft -> of(VoidHeartItems.EMBER_DRAUGHT).equals(shelf(minecraft).shown(3)));

        // The second and third freed, then filled with oils, those most held first
        for (int place = 1; place <= 2; place++)
        {
            click(context, at(context, screen -> screen.placePosition(0)));
            int freed = place;
            click(context, at(context, screen -> screen.placePosition(freed)));
            click(context, at(context, ShelfScreen::freePosition));
            waitFor(context, server, 20, "place " + place + " was not freed", minecraft -> shelf(minecraft).kept(freed) == null && shelf(minecraft).shown(freed) == null);
        }
        click(context, at(context, screen -> screen.categoryPosition(ShelfCategory.OILS)));
        waitFor(context, server, 20, "the free places were not filled with oils", minecraft ->
                of(VoidHeartItems.ARCANE_OIL).equals(shelf(minecraft).shown(1)) && of(VoidHeartItems.ROOTING_OIL).equals(shelf(minecraft).shown(2)));
        context.waitTicks(15);
        hover(context, at(context, screen -> screen.kindPosition(of(VoidHeartItems.ROOTING_OIL))));
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-screen-oils").withSize(1280, 720));
        var saved = saveClient(context);
        resize(context, 640, 480, 2);
        context.takeScreenshot("hoard-shelf-screen-small");
        restoreClient(context, server, saved);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        context.waitTicks(5);
    }

    /** What the category fills stays where it stands as counts move, and gives way once it runs out. */
    private static void checkFollows(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> hoard(minecraft).insert(of(VoidHeartItems.CONCUSSIVE_OIL), 60));
        context.waitTicks(25);
        expect(of(VoidHeartItems.ARCANE_OIL).equals(shown(server, 1)), "a count that moved shuffled the shelf");
        server.runOnServer(minecraft -> hoard(minecraft).extract(of(VoidHeartItems.ARCANE_OIL), 100));
        waitFor(context, server, 40, "an oil run out was not replaced by the most held", minecraft -> of(VoidHeartItems.CONCUSSIVE_OIL).equals(shelf(minecraft).shown(1)));

        // An oil it follows goes in wherever it is set down, keeping nothing
        aim(context, server, 2);
        hold(context, server, new ItemStack(VoidHeartItems.SEARING_OIL, 2));
        long before = count(server, VoidHeartItems.SEARING_OIL);
        rightClick(context);
        expect(count(server, VoidHeartItems.SEARING_OIL) == before + 1, "an oil the category takes was refused");
        expect(server.computeOnServer(minecraft -> shelf(minecraft).kept(2)) == null, "an oil the category takes was kept a place");
    }

    /** At how many places a kind stands on some shelves. */
    private static long standing(MinecraftServer minecraft, List<BlockPos> shelves, Item item)
    {
        long standing = 0;
        for (var pos : shelves)
            for (int place = 0; place < ShelfLayout.PLACES; place++)
                if (of(item).equals(shelf(minecraft, pos).shown(place)))
                    standing++;
        return standing;
    }

    /**
     * Shelves following one category show each item on its own, but none twice between them: a kind stands as often as it is held at most, one a removed
     * shelf left goes to the next, the one taken goes from where it was taken, and those set down by hand stand side by side.
     */
    private static void checkShared(ClientGameTestContext context, TestServerContext server)
    {
        var second = SHELF.above();
        var third = SHELF.above(2);
        var all = List.of(SHELF, second, third);
        server.runOnServer(minecraft ->
        {
            hoard(minecraft).extract(of(VoidHeartItems.SEARING_OIL), 100);
            hoard(minecraft).insert(of(VoidHeartItems.SEARING_OIL), 1);
            place(minecraft, second, Direction.NORTH).follow(ShelfCategory.OILS);
        });
        context.waitTicks(25);
        server.runOnServer(minecraft -> place(minecraft, third, Direction.NORTH).follow(ShelfCategory.OILS));
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            for (var pos : List.of(second, third))
                for (int place = 0; place < ShelfLayout.PLACES; place++)
                    expect(shelf(minecraft, pos).shown(place) != null, "place " + place + " at " + pos + " is empty with oils left to show");
            expect(standing(minecraft, all, VoidHeartItems.CONCUSSIVE_OIL) > 1, "an oil held many times stands once");
            expect(standing(minecraft, all, VoidHeartItems.SEARING_OIL) == 1, "the only searing oil stands " + standing(minecraft, all, VoidHeartItems.SEARING_OIL) + " times");
            expect(standing(minecraft, List.of(second), VoidHeartItems.SEARING_OIL) == 1, "the only searing oil is not on the second shelf");
        });
        context.takeScreenshot("hoard-shelf-shared");

        server.runOnServer(minecraft -> minecraft.overworld().removeBlock(second, false));
        var left = List.of(SHELF, third);
        waitFor(context, server, 25, "an oil a removed shelf left was not taken up by the next", minecraft -> standing(minecraft, left, VoidHeartItems.SEARING_OIL) == 1);

        // With two left, two stand, and the one taken goes from where it stood
        server.runOnServer(minecraft ->
        {
            var hoard = hoard(minecraft);
            hoard.extract(of(VoidHeartItems.CONCUSSIVE_OIL), hoard.count(of(VoidHeartItems.CONCUSSIVE_OIL)) - 2);
        });
        waitFor(context, server, 40, "two oils left do not stand twice", minecraft -> standing(minecraft, left, VoidHeartItems.CONCUSSIVE_OIL) == 2);
        server.runOnServer(minecraft ->
        {
            expect(of(VoidHeartItems.CONCUSSIVE_OIL).equals(shelf(minecraft).shown(1)), "the first shelf shows " + shelf(minecraft).shown(1));
            shelf(minecraft).take(player(minecraft), 1);
            expect(!of(VoidHeartItems.CONCUSSIVE_OIL).equals(shelf(minecraft).shown(1)), "the oil taken still stands where it was");
            expect(standing(minecraft, List.of(third), VoidHeartItems.CONCUSSIVE_OIL) == 1, "taking an oil took the other away");
        });

        // By hand, each set down stands where it was put
        server.runOnServer(minecraft ->
        {
            var shelf = shelf(minecraft, third);
            shelf.follow(ShelfCategory.BY_HAND);
            for (int place = 1; place <= 3; place++)
                shelf.put(player(minecraft), new ItemStack(VoidHeartItems.BLACK_BLOOD), place);
            for (int place = 1; place <= 3; place++)
                expect(of(VoidHeartItems.BLACK_BLOOD).equals(shelf.shown(place)), "the bottle set at " + place + " does not stand there: " + shelf.shown(place));
            expect(shelf.shown(0) == null, "a bottle nobody set down stands on the shelf");

            // Kept on both shelves, the one taken goes from the first rather than the other's
            hoard(minecraft).extract(of(VoidHeartItems.STILLWATER), 100);
            shelf(minecraft).put(player(minecraft), new ItemStack(VoidHeartItems.STILLWATER), 0);
            shelf.put(player(minecraft), new ItemStack(VoidHeartItems.STILLWATER), 0);
            shelf(minecraft).take(player(minecraft), 0);
        });
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            expect(shelf(minecraft).shown(0) == null, "the flask taken still stands where it was");
            expect(of(VoidHeartItems.STILLWATER).equals(shelf(minecraft, third).shown(0)), "taking a flask took the other shelf's away");
            hoard(minecraft).insert(of(VoidHeartItems.STILLWATER), 5);
            minecraft.overworld().removeBlock(third, false);
        });
        context.waitTicks(25);
    }

    /** Widened, it shows the covenant's hoard, but only what its placer knows of. */
    private static void checkCovenant(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(), "no covenant was made");
            var id = Covenants.of(minecraft, self).orElseThrow().id();
            var common = PocketHoard.get(minecraft).ofCovenant(id);
            common.setCoffer(BlockPos.ZERO, ROOM);
            common.insert(of(Items.GLASS_BOTTLE), 7);
            common.insert(of(VoidHeartItems.ARCANE_OIL), 7);
            var shelf = place(minecraft, SHELF.east(), Direction.NORTH);
            shelf.follow(ShelfCategory.EVERYTHING);
        });
        context.waitTicks(20);

        // Through its screen's plate, then back and again
        hold(context, server, ItemStack.EMPTY);
        context.getInput().holdKey(options -> options.keyShift);
        aimFrom(context, server, SHELF.getX() + 1.5, FLAT_FEET, SHELF.getZ() - 1.5, SHELF.getX() + 1.5, SHELF.getY() + 0.6, SHELF.getZ() + 0.5, 5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof ShelfScreen, 40);
        context.waitTicks(5);
        for (boolean widened : new boolean[] { true, false, true })
        {
            click(context, at(context, ShelfScreen::widenPosition));
            waitFor(context, server, 20, "the widening plate did not leave the shelf widened: " + widened, minecraft ->
                    (((HoardShelfTile) minecraft.overworld().getBlockEntity(SHELF.east())).getWidenedTo() != null) == widened);
        }
        context.waitTicks(15);
        context.takeScreenshot("hoard-shelf-screen-covenant");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        context.waitTicks(3);

        server.runOnServer(minecraft ->
        {
            var common = PocketHoard.get(minecraft).ofCovenant(Covenants.of(minecraft, player(minecraft).getUUID()).orElseThrow().id());
            var shelf = (HoardShelfTile) minecraft.overworld().getBlockEntity(SHELF.east());
            expect(of(Items.GLASS_BOTTLE).equals(shelf.shown(0)), "the widened shelf shows " + shelf.shown(0));
            for (int place = 0; place < ShelfLayout.PLACES; place++)
                expect(of(Items.GLASS_BOTTLE).equals(shelf.shown(place)), "with seven bottles and an oil its placer never learnt of, the widened shelf shows " + shelf.shown(place));
            shelf.take(player(minecraft), 0);
            expect(common.count(of(Items.GLASS_BOTTLE)) == 6, "taking did not come out of the covenant's hoard");
            common.insert(of(VoidHeartItems.BLACK_BLOOD), 2);
        });
        // It takes the place of one of the bottles
        waitFor(context, server, 40, "the widened shelf did not show what the covenant hoarded", minecraft -> standing(minecraft, List.of(SHELF.east()), VoidHeartItems.BLACK_BLOOD) == 1);
        context.waitTicks(20);
    }

    private static void capture(ClientGameTestContext context, TestServerContext server)
    {
        hold(context, server, ItemStack.EMPTY);
        // One more unpowered by having no owner, one stacked over the first, and four back to back on a pillar
        server.runOnServer(minecraft ->
        {
            // Items enough for all of them
            BuiltInRegistries.ITEM.stream().filter(item -> ShelfCategory.holds(of(item))).limit(40).forEach(item -> hoard(minecraft).insert(of(item), 1));
            place(minecraft, SHELF.above(), Direction.NORTH).follow(ShelfCategory.EVERYTHING);
            minecraft.overworld().setBlockAndUpdate(SHELF.west(), HoardContent.HOARD_SHELF.defaultBlockState());
            var pillar = SHELF.offset(-8, 0, 0);
            minecraft.overworld().setBlockAndUpdate(pillar, Blocks.STONE_BRICKS.defaultBlockState());
            for (var side : Direction.Plane.HORIZONTAL)
                place(minecraft, pillar.relative(side), side).follow(ShelfCategory.EVERYTHING);
        });
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var seen = new HashMap<ItemVariant, Long>();
            for (var shelf : List.of(shelf(minecraft), shelf(minecraft, SHELF.above())))
                for (int place = 0; place < ShelfLayout.PLACES; place++)
                    if (shelf.shown(place) != null)
                        expect(seen.merge(shelf.shown(place), 1L, Long::sum) <= hoard(minecraft).count(shelf.shown(place)), shelf.shown(place) + " stands more often than it is held");
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var tile = (HoardShelfTile) minecraft.overworld().getBlockEntity(SHELF.offset(-8, 0, 0).relative(side));
                for (int place = 0; place < ShelfLayout.PLACES; place++)
                {
                    expect(tile.shown(place) != null, "the shelf facing " + side + " shows nothing at " + place);
                    expect(seen.merge(tile.shown(place), 1L, Long::sum) <= hoard(minecraft).count(tile.shown(place)), tile.shown(place) + " stands more often than it is held, again on the shelf facing " + side);
                }
            }
        });
        hideGui(context, true);
        aimFrom(context, server, SHELF.getX() + 1.5, FLAT_FEET, SHELF.getZ() - 1.2, SHELF.getX() + 1.5, SHELF.getY() + 0.6, SHELF.getZ() + 0.5, 5);
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-covenant").withSize(1280, 720));
        aimFrom(context, server, SHELF.getX() + 0.5, FLAT_FEET, SHELF.getZ() - 1.9, SHELF.getX() + 0.5, SHELF.getY() + 0.8, SHELF.getZ() + 0.5, 5);
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-wall").withSize(1280, 720));
        aimFrom(context, server, SHELF.getX() - 1.6, FLAT_FEET, SHELF.getZ() - 1.2, SHELF.getX() + 0.6, SHELF.getY() + 0.6, SHELF.getZ() + 0.5, 5);
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-side").withSize(1280, 720));
        aimFrom(context, server, SHELF.getX() - 9.8, FLAT_FEET + 0.0, SHELF.getZ() - 1.8, SHELF.getX() - 7.5, SHELF.getY() + 0.5, SHELF.getZ() + 0.5, 5);
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-pillar").withSize(1280, 720));
        aimFrom(context, server, SHELF.getX() - 5.2, FLAT_FEET + 0.0, SHELF.getZ() + 2.8, SHELF.getX() - 7.5, SHELF.getY() + 0.5, SHELF.getZ() + 0.5, 5);
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-pillar-back").withSize(1280, 720));
        server.runCommand("time set midnight");
        aimFrom(context, server, SHELF.getX() + 0.5, FLAT_FEET, SHELF.getZ() - 1.9, SHELF.getX() + 0.5, SHELF.getY() + 0.8, SHELF.getZ() + 0.5, 5);
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-night").withSize(1280, 720));
        server.runCommand("time set noon");
        hideGui(context, false);
        hold(context, server, new ItemStack(HoardContent.HOARD_SHELF));
        aim(context, server, 1);
        context.waitTicks(40);
        context.takeScreenshot(TestScreenshotOptions.of("hoard-shelf-item-and-jade").withSize(1280, 720));
    }

    /** Broken, it drops itself alone, and the hoard keeps what stood on it. */
    private static void checkBroken(ClientGameTestContext context, TestServerContext server)
    {
        long before = count(server, VoidHeartItems.STILLWATER);
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(SHELF, true, player(minecraft)));
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var drops = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(SHELF).inflate(3)).stream().map(ItemEntity::getItem).toList();
            expect(drops.size() == 1 && drops.getFirst().is(HoardContent.HOARD_SHELF.asItem()), "the broken shelf dropped " + drops);
        });
        expect(count(server, VoidHeartItems.STILLWATER) == before, "breaking the shelf changed the hoard");
    }
}
