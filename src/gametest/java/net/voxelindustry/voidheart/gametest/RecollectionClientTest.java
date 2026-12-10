package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.recollection.BuildProjectorTile;
import net.voxelindustry.voidheart.common.content.recollection.BuildRecordings;
import net.voxelindustry.voidheart.common.content.recollection.RecollectionContent;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.WorksCatalogues;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.works.WorksState;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearArea;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearScene;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * Recollection. A Boundless Memoriam refuses to remember before its holder knows Recollection; then, its corners marked sneaking, it remembers a small
 * building in the air, as its holder faced, and only one memoriam of the stack does. Set down on an Officiant facing another way, it shows the building in
 * front of it turned, standing on the Officiant's ground, with a spot a stray block holds outlined. The Officiant rebuilds the rest from its owner's hoard,
 * stairs turned with it, never touching the stray block; the voidstone bricks and the stair the hoard lacks it orders crafted from the polished voidstone there,
 * which a table's Officiant makes, while a Ravenous Gold block, whose recipe the table knows but whose ingots the hoard lacks, is never ordered and waits until one is brought. Broken, the projector
 * gives back its memoriam still remembering. Captures show the corners' box, the ghost from two sides, by night, and the building rebuilt.
 */
public class RecollectionClientTest implements FabricClientGameTest
{
    // The building: a 3x3 floor of voidstone bricks with a stair on it facing north, a glass block and a Ravenous Gold block on the glass
    private static final BlockPos FROM = new BlockPos(6, FLAT_FEET, 6);
    private static final BlockPos TO   = new BlockPos(8, FLAT_FEET + 2, 8);
    // The projector, on its Officiant, facing east, with a creative well beside them
    private static final BlockPos OFFICIANT = new BlockPos(-6, FLAT_FEET, -6);
    private static final BlockPos PROJECTOR = OFFICIANT.above();
    private static final BlockPos WELL      = OFFICIANT.offset(0, 0, 2);
    // A crafting table worked by an Officiant of the same owner, for what the rebuild orders
    private static final BlockPos TABLE     = OFFICIANT.offset(0, 1, 4);
    // How much lower a crouching player's eyes are than a standing one's
    private static final double CROUCH_DROP = 1.62 - 1.27;
    // How often idle orders are worked out again, WorksContent.KEEP_TICKS
    private static final int    REPLAN_TICKS = 100;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        TestWorldSave save;
        // Both worlds inside one try, so the client's settings come back whichever fails
        try
        {
            try (var world = context.worldBuilder().create())
            {
                save = world.getWorldSave();
                var server = world.getServer();
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                clearArea(server, 0);
                clearScene(server);
                build(server);
                server.runCommand("tp @a 7.5 " + FLAT_FEET + " 12.5 180 30");
                context.waitTicks(5);

                refusedBeforeRecollection(context, server);
                server.runCommand("execute as @a run voidheart research grant voidheart:recollection");
                server.runCommand("execute as @a run voidheart research grant voidheart:officiants");
                // The Ley Divining Rod, a VoidHeart item made through sticks, stands for an order whose ingredients come from planks
                server.runCommand("execute as @a run voidheart research grant voidheart:altar_rite");
                recordsTheBuilding(context, server);
                projectsTheBuilding(context, server);
                rebuildsTheBuilding(context, server);
                breaksBack(context, server);
                holdsForABuilding(context, server);
            }
            try (var world = save.open())
            {
                var server = world.getServer();
                world.getConnection().waitForChunksRender();
                heldAfterReload(context, server);
                replansWhenOnlyAHoldChanges(context, server);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                clearScene(server);
            }
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
        }
    }

    private static void build(TestServerContext server)
    {
        server.runCommand("fill " + FROM.getX() + " " + FROM.getY() + " " + FROM.getZ() + " " + TO.getX() + " " + FROM.getY() + " " + TO.getZ() + " voidheart:voidstone_bricks");
        server.runCommand("setblock 6 " + (FLAT_FEET + 1) + " 6 voidheart:voidstone_polished_stairs[facing=north]");
        server.runCommand("setblock 8 " + (FLAT_FEET + 1) + " 8 glass");
        server.runCommand("setblock 8 " + (FLAT_FEET + 2) + " 8 voidheart:ravenous_gold_block");
    }

    /** Right-clicks the point from feet standing there, through the client's own input, holding sneak if asked. */
    private static void click(ClientGameTestContext context, TestServerContext server, double feetX, double feetZ, double x, double y, double z,
                              boolean sneaking)
    {
        // Aimed as from a standing eye, raised by what a crouch lowers it, so the crouching eye looks along the same line at the point
        aimFrom(context, server, feetX, FLAT_FEET, feetZ, x, y + (sneaking ? CROUCH_DROP : 0), z, 3);
        server.runOnServer(minecraft ->
        {
            player(minecraft).getAbilities().flying = false;
            player(minecraft).onUpdateAbilities();
        });
        if (sneaking)
            context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        if (sneaking)
            context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(2);
    }

    /** Sneaking, clicks the west face of the building's first corner, the voidstone bricks under the stair. */
    private static void clickFirstCorner(ClientGameTestContext context, TestServerContext server)
    {
        click(context, server, FROM.getX() - 2.5, FROM.getZ() + 0.5, FROM.getX(), FROM.getY() + 0.5, FROM.getZ() + 0.5, true);
    }

    private static void refusedBeforeRecollection(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BoundlessContent.BOUNDLESS_MEMORIAM, 3)));
        context.waitTicks(3);
        clickFirstCorner(context, server);
        expect(!server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().has(RecollectionContent.RECORD_CORNERS)),
                "A memoriam should mark no corner before Recollection is known");
    }

    private static void recordsTheBuilding(ClientGameTestContext context, TestServerContext server)
    {
        clickFirstCorner(context, server);
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().has(RecollectionContent.RECORD_CORNERS)),
                "Sneaking, a click on a block should mark the first corner");
        hideGui(context, true);
        aimFrom(context, server, 7.5, FLAT_FEET, 12.5, TO.getX() + 0.5, TO.getY() + 0.5, TO.getZ() + 0.5, 5);
        context.takeScreenshot("recollection-corners");
        hideGui(context, false);

        // The second corner on the Ravenous Gold block, then a click in the air facing north records the box
        click(context, server, TO.getX() + 3.5, TO.getZ() + 0.5, TO.getX() + 0.5, TO.getY() + 0.25, TO.getZ() + 0.5, true);
        server.runCommand("tp @a 7.5 " + FLAT_FEET + " 12.5 180 -60");
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var remembering = player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.has(RecollectionContent.BUILD_RECORDING)).findFirst();
            expect(remembering.isPresent() && remembering.get().getCount() == 1, "One memoriam should remember the building");
            expect(player.getMainHandItem().getCount() == 2 && !player.getMainHandItem().has(RecollectionContent.BUILD_RECORDING),
                    "The rest of the stack should stay as it was");
            var recording = BuildRecordings.find(minecraft, remembering.get().get(RecollectionContent.BUILD_RECORDING));
            expect(recording != null && recording.sizeX() == 3 && recording.sizeY() == 3 && recording.sizeZ() == 3 && recording.blocks() == 12
                    && recording.facing() == Direction.NORTH, "The memoriam should remember the 3x3x3 building as seen facing north, remembers " + recording);
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                if (inventory.getItem(slot) == remembering.get())
                    inventory.setItem(slot, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, remembering.get());
        });
    }

    private static void projectsTheBuilding(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            var pockets = VoidPocketState.getVoidPocketState(level);
            pockets.createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), owner);
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
            voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
            ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.MEMORIAM, BundleSize.LARGE)));

            level.setBlockAndUpdate(OFFICIANT, WorksContent.OFFICIANT.defaultBlockState());
            ((OfficiantTile) level.getBlockEntity(OFFICIANT)).setOwner(owner);
            // A stray block where the projected glass goes, which must be outlined and left alone
            level.setBlockAndUpdate(stray(), Blocks.DIRT.defaultBlockState());
        });
        context.waitTicks(3);
        // Clicked on the top of the Officiant, looking east
        click(context, server, OFFICIANT.getX() - 1.5, OFFICIANT.getZ() + 0.5, OFFICIANT.getX() + 0.5, OFFICIANT.getY() + 1, OFFICIANT.getZ() + 0.5, false);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockEntity(PROJECTOR) instanceof BuildProjectorTile projector && projector.recording() != null,
                    "The memoriam should be set down as a projector of its building");
            expect(level.getBlockState(PROJECTOR).getValue(net.voxelindustry.voidheart.common.content.recollection.BuildProjectorBlock.FACING) == Direction.EAST,
                    "The projector should face the way its holder looked");
        });
        waitForClient(context, 60, "The client should see the projector's missing blocks and the stray one",
                minecraft -> minecraft.level.getBlockEntity(PROJECTOR) instanceof BuildProjectorTile projector && projector.missing().size() == 11
                        && projector.conflicts().contains(stray()));
        context.waitTicks(15);

        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        aimFrom(context, server, PROJECTOR.getX() - 2.5, FLAT_FEET + 1, PROJECTOR.getZ() + 4.5, PROJECTOR.getX() + 2.5, FLAT_FEET + 0.5, PROJECTOR.getZ() + 0.5, 5);
        context.takeScreenshot("recollection-ghost");
        aimFrom(context, server, PROJECTOR.getX() + 7.5, FLAT_FEET + 2, PROJECTOR.getZ() + 3.5, PROJECTOR.getX() + 2.5, FLAT_FEET + 0.5, PROJECTOR.getZ() + 0.5, 3);
        context.takeScreenshot("recollection-ghost-far-side");
        freezeTime(server, "midnight");
        context.waitTicks(3);
        context.takeScreenshot("recollection-ghost-midnight");
        freezeTime(server, "noon");

        // Frozen, a close sweep along the ghost's front for flicker between its faces
        server.runCommand("tick freeze");
        for (int step = 0; step < 8; step++)
        {
            aimFrom(context, server, PROJECTOR.getX() + 1.2 + step * 0.06, FLAT_FEET + 1, PROJECTOR.getZ() + 3.2 - step * 0.1, PROJECTOR.getX() + 2.5,
                    FLAT_FEET + 1, PROJECTOR.getZ() + 0.5, 2);
            context.takeScreenshot("recollection-ghost-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
        hideGui(context, false);
    }

    /**
     * Where the projected glass goes: the recorded glass stood near and to the right as seen facing north, so facing east it stands one ahead, to the
     * south, a block over the Officiant's ground, where the building's floor lies.
     */
    private static BlockPos stray()
    {
        return OFFICIANT.offset(1, 1, 1);
    }

    private static void rebuildsTheBuilding(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            // Five of the nine voidstone bricks, and what makes the other four and the stair, but no Ravenous Gold ingots to make its block: four polished
            // voidstone make the four bricks, six more the stair
            var hoard = PocketHoard.get(minecraft).of(owner);
            hoard.insert(ItemVariant.of(VoidHeartBlocks.VOIDSTONE_BRICKS), 5);
            hoard.insert(ItemVariant.of(VoidHeartBlocks.VOIDSTONE_POLISHED), 10);
            hoard.insert(ItemVariant.of(Items.GLASS), 1);
            level.setBlockAndUpdate(TABLE, Blocks.CRAFTING_TABLE.defaultBlockState());
            level.setBlockAndUpdate(TABLE.below(), WorksContent.OFFICIANT.defaultBlockState());
            ((OfficiantTile) level.getBlockEntity(TABLE.below())).setOwner(owner);
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            // Set down by the player's own click, the projector serves their Officiants and nobody else's
            var projector = (BuildProjectorTile) level.getBlockEntity(PROJECTOR);
            expect(projector.setFor(owner), "The projector the player set down should serve their Officiants");
            expect(!projector.setFor(UUID.randomUUID()), "The projector the player set down should not serve someone else's Officiants");
            // Set down by someone else, the projector spends nothing of the Officiant owner's hoard
            projector.setSetBy(UUID.randomUUID());
        });
        context.waitTicks(100);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int across = -1; across <= 1; across++)
                for (int ahead = 1; ahead <= 3; ahead++)
                    expect(!level.getBlockState(OFFICIANT.offset(ahead, 0, across)).is(VoidHeartBlocks.VOIDSTONE_BRICKS), "The Officiant rebuilt for someone else's projector");
            var bricks = PocketHoard.get(minecraft).of(player(minecraft).getUUID()).count(ItemVariant.of(VoidHeartBlocks.VOIDSTONE_BRICKS));
            expect(bricks == 5, "Someone else's projector spent the owner's voidstone bricks, " + bricks + " left");
            ((BuildProjectorTile) level.getBlockEntity(PROJECTOR)).setSetBy(player(minecraft).getUUID());
        });
        // The floor and the stair go down once crafted; the Ravenous Gold block waits, never ordered, and the glass waits for its spot
        waitFor(context, server, 1200, "The Officiant should rebuild the floor and the stair, crafting what the hoard lacked", minecraft ->
        {
            var level = minecraft.overworld();
            for (int across = -1; across <= 1; across++)
                for (int ahead = 1; ahead <= 3; ahead++)
                    if (!level.getBlockState(OFFICIANT.offset(ahead, 0, across)).is(VoidHeartBlocks.VOIDSTONE_BRICKS))
                        return false;
            return level.getBlockState(OFFICIANT.offset(3, 1, -1)).is(VoidHeartBlocks.VOIDSTONE_POLISHED_STAIRS);
        });
        // The orders go once their crafts are taken back to the hoard
        waitFor(context, server, 200, "The rebuild's orders should finish", minecraft -> WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs().isEmpty());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var stair = level.getBlockState(OFFICIANT.offset(3, 1, -1));
            expect(stair.getValue(StairBlock.FACING) == Direction.EAST, "The stair should be turned with the building, faces " + stair.getValue(StairBlock.FACING));
            expect(level.getBlockState(stray()).is(Blocks.DIRT), "The stray block should be left alone");
            expect(level.getBlockState(stray().above()).isAir(), "With nothing in the hoard to make one, the Ravenous Gold block should wait");
            var hoard = PocketHoard.get(minecraft).of(player(minecraft).getUUID());
            expect(hoard.count(ItemVariant.of(VoidHeartBlocks.VOIDSTONE_POLISHED)) == 0,
                    "The polished voidstone should have been crafted into what the building lacked");
            expect(hoard.count(ItemVariant.of(VoidHeartBlocks.VOIDSTONE_POLISHED_STAIRS)) == 3, "The three stairs a craft makes past the one needed should stay in the hoard, holds " + hoard.count(ItemVariant.of(VoidHeartBlocks.VOIDSTONE_POLISHED_STAIRS)) + ", orders " + WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs());
            var jobs = WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs();
            var gold = ItemVariant.of(VoidHeartBlocks.RAVENOUS_GOLD_BLOCK);
            // The block is one the works may make and know a recipe for, so only the missing ingots keep it from being ordered
            var catalogue = WorksCatalogues.of(minecraft, player(minecraft).getUUID(), hoard);
            expect(catalogue.canOrder(gold) && !catalogue.recipesFor(gold).isEmpty(), "The works should know how to make a Ravenous Gold block");
            var name = gold.toStack().getHoverName().getString();
            expect(jobs.stream().noneMatch(job -> job.what().equals(name)), "A Ravenous Gold block the hoard can't make should never be ordered, orders " + jobs);
            hoard.insert(gold, 1);
        });
        waitFor(context, server, 100, "Brought, the Ravenous Gold block should go on the stray block",
                minecraft -> minecraft.overworld().getBlockState(stray().above()).is(VoidHeartBlocks.RAVENOUS_GOLD_BLOCK));
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            var hoard = PocketHoard.get(minecraft).of(player(minecraft).getUUID());
            expect(hoard.count(ItemVariant.of(VoidHeartBlocks.VOIDSTONE_BRICKS)) == 0 && hoard.count(ItemVariant.of(VoidHeartBlocks.RAVENOUS_GOLD_BLOCK)) == 0,
                    "The floor and the Ravenous Gold block should come out of the hoard");
            expect(hoard.count(ItemVariant.of(Items.GLASS)) == 1, "The glass should wait in the hoard while the stray block holds its spot");
        });

        hideGui(context, true);
        aimFrom(context, server, PROJECTOR.getX() - 2.5, FLAT_FEET + 1, PROJECTOR.getZ() + 4.5, PROJECTOR.getX() + 2.5, FLAT_FEET + 0.5, PROJECTOR.getZ() + 0.5, 25);
        context.takeScreenshot("recollection-rebuilt");
        hideGui(context, false);
    }

    /**
     * A building's hold in the owner's works, as a rebuilding Officiant left it, with no such Officiant standing: oak planks held, birch spare. The
     * table's Officiant stays, its well gone so it can't work before the reload.
     */
    private static void holdsForABuilding(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(OFFICIANT, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(WELL, Blocks.AIR.defaultBlockState());
            var owner = player(minecraft).getUUID();
            var hoard = PocketHoard.get(minecraft).of(owner);
            hoard.insert(ItemVariant.of(Items.OAK_PLANKS), 6);
            hoard.insert(ItemVariant.of(Items.BIRCH_PLANKS), 6);
            var works = WorksState.get(minecraft);
            works.owner(owner).hold("minecraft:overworld@" + OFFICIANT.offset(-20, 0, 0).asLong(), java.util.Map.of(ItemVariant.of(Items.OAK_PLANKS), 6L));
            works.setDirty();
        });
        context.waitTicks(5);
    }

    /**
     * Reopened, before any rebuilding Officiant works, the table's Officiant crafts a Ley Divining Rod, its sticks from the planks the building doesn't hold.
     */
    private static void heldAfterReload(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var owner = player(minecraft).getUUID();
            expect(WorksState.get(minecraft).owner(owner).held().getOrDefault(ItemVariant.of(Items.OAK_PLANKS), 0L) == 6,
                    "The building's hold should be read back from the save");
            minecraft.overworld().setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            PocketHoard.get(minecraft).of(owner).insert(ItemVariant.of(Items.AMETHYST_SHARD), 2);
            WorksContent.order(minecraft, owner, rod(), 1);
        });
        waitFor(context, server, 600, "The rod should be crafted",
                minecraft -> PocketHoard.get(minecraft).of(player(minecraft).getUUID()).count(rod()) >= 1);
        server.runOnServer(minecraft ->
        {
            var hoard = PocketHoard.get(minecraft).of(player(minecraft).getUUID());
            expect(hoard.count(ItemVariant.of(Items.OAK_PLANKS)) == 6 && hoard.count(ItemVariant.of(Items.BIRCH_PLANKS)) == 4,
                    "The rod's sticks should take the birch planks and leave the held oak, holds oak " + hoard.count(ItemVariant.of(Items.OAK_PLANKS))
                            + " birch " + hoard.count(ItemVariant.of(Items.BIRCH_PLANKS)));
        });
    }

    /**
     * An idle order for a rod whose sticks are planned from spare planks is worked out again when only the building's hold grows over those planks: it then makes planks
     * from a log, though neither the hoard nor the queue changed.
     */
    private static void replansWhenOnlyAHoldChanges(ClientGameTestContext context, TestServerContext server)
    {
        var job = server.computeOnServer(minecraft ->
        {
            var owner = player(minecraft).getUUID();
            // No table, so the order waits idle
            minecraft.overworld().setBlockAndUpdate(TABLE, Blocks.AIR.defaultBlockState());
            PocketHoard.get(minecraft).of(owner).insert(ItemVariant.of(Items.OAK_LOG), 1);
            return WorksContent.order(minecraft, owner, rod(), 1).job();
        });
        expect(job > 0, "The rod should be ordered");
        // Settled once against the hoard as it now stands
        context.waitTicks(200);
        expect(!server.computeOnServer(minecraft -> makesPlanks(minecraft, job)), "With planks spare, the rod's sticks should need no planks made");

        // Held just after a pass built the owner's catalogue afresh, so the next pass reuses it and nothing but the hold has changed by then
        waitFor(context, server, 450, "A pass should build the catalogue afresh", minecraft ->
        {
            if (minecraft.getTickCount() % REPLAN_TICKS != 0 || catalogueBuiltAt(minecraft) != minecraft.overworld().getGameTime())
                return false;
            var owner = player(minecraft).getUUID();
            var hoard = PocketHoard.get(minecraft).of(owner);
            var works = WorksState.get(minecraft);
            works.owner(owner).hold("minecraft:overworld@" + OFFICIANT.offset(-20, 0, 0).asLong(), java.util.Map.of(
                    ItemVariant.of(Items.OAK_PLANKS), hoard.count(ItemVariant.of(Items.OAK_PLANKS)),
                    ItemVariant.of(Items.BIRCH_PLANKS), hoard.count(ItemVariant.of(Items.BIRCH_PLANKS))));
            works.setDirty();
            return true;
        });
        waitFor(context, server, REPLAN_TICKS + 10, () -> "With every plank held, the next pass should work the idle order out again to make planks from the log, orders "
                + server.computeOnServer(minecraft -> WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs()),
                minecraft -> makesPlanks(minecraft, job));
        server.runOnServer(minecraft ->
        {
            var owner = player(minecraft).getUUID();
            WorksState.get(minecraft).edit(owner).cancel(job);
            WorksState.get(minecraft).owner(owner).hold("minecraft:overworld@" + OFFICIANT.offset(-20, 0, 0).asLong(), java.util.Map.of());
        });
    }

    /** When the owner's catalogue of what their Officiants can make was last built, read from its cache. */
    private static long catalogueBuiltAt(net.minecraft.server.MinecraftServer minecraft)
    {
        try
        {
            var field = net.voxelindustry.voidheart.common.content.works.WorksCatalogues.class.getDeclaredField("CACHE");
            field.setAccessible(true);
            var cached = ((java.util.Map<?, ?>) field.get(null)).get(player(minecraft).getUUID());
            if (cached == null)
                return Long.MIN_VALUE;
            var builtAt = cached.getClass().getDeclaredMethod("builtAt");
            builtAt.setAccessible(true);
            return (long) builtAt.invoke(cached);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError("The works catalogue cache should be readable", e);
        }
    }

    private static ItemVariant rod()
    {
        return ItemVariant.of(net.voxelindustry.voidheart.common.setup.VoidHeartItems.LEY_DIVINING_ROD);
    }

    private static boolean makesPlanks(net.minecraft.server.MinecraftServer minecraft, int job)
    {
        return WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs().stream().filter(queued -> queued.id() == job)
                .anyMatch(queued -> queued.tasks().stream().anyMatch(task -> task.recipe().contains("planks") && task.remaining() > 0));
    }

    private static void breaksBack(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + PROJECTOR.getX() + " " + PROJECTOR.getY() + " " + PROJECTOR.getZ() + " air destroy");
        context.waitTicks(5);
        var remembers = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(PROJECTOR).inflate(2)).stream()
                .anyMatch(item -> item.getItem().is(BoundlessContent.BOUNDLESS_MEMORIAM) && item.getItem().has(RecollectionContent.BUILD_RECORDING)));
        expect(remembers, "Broken, the projector should give back its memoriam still remembering");
        server.runCommand("kill @e[type=item]");
    }
}
