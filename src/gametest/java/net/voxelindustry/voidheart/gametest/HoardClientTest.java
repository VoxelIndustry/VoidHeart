package net.voxelindustry.voidheart.gametest;

import net.voxelindustry.voidheart.common.content.hoard.HoardPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.essence.GreatRavenousStorageTile;
import net.voxelindustry.voidheart.common.content.essence.GreatStorageLayout;
import net.voxelindustry.voidheart.common.content.hoard.AspectFoldTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.VoidNetworkProvider;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.screen.HoardScreen;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.hoard.FoldTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardBalance;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardLedger;
import net.voxelindustry.voidheart.common.content.hoard.HoardLogSession;
import net.voxelindustry.voidheart.common.content.hoard.HoardLogs;
import net.voxelindustry.voidheart.common.content.hoard.HoardMenu;
import net.voxelindustry.voidheart.common.content.hoard.HoardReach;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.works.WorksState;
import net.voxelindustry.voidheart.common.content.hoard.ReserveVessels;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Items kept in the pocket's hoard: a coffer gives room only inside the pocket, hoppers fill the hoard through a Fold in the overworld and an attuned
 * Fold gives its item back, an unpowered Fold refuses, a hoard over its room after a coffer breaks keeps everything, the hoard view lists it and gives
 * a stack, no Fold or view reaches it from the dungeons or the Daedalus, and the hoard outlives a save. A covenant's hoard, filled by command, stays
 * apart from the player's own through the save, and sneak-clicking a coffer, Fold, Aspect Fold, Ravenous Storage or Officiant widens it to the
 * covenant.
 */
public class HoardClientTest implements FabricClientGameTest
{
    private static final BlockPos FOLD         = new BlockPos(4, FLAT_FEET + 1, 8);
    private static final BlockPos HOPPER_IN    = FOLD.above();
    private static final BlockPos HOPPER_OUT   = FOLD.below();
    private static final BlockPos WELL         = FOLD.offset(4, 0, 0);
    private static final BlockPos OUTER_COFFER = FOLD.offset(-3, -1, 0);

    private static final ItemVariant COBBLE = ItemVariant.of(Items.COBBLESTONE);
    private static final ItemVariant DIRT   = ItemVariant.of(Items.DIRT);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        long kept;
        long ownDiamonds;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            server.runOnServer(minecraft -> VoidPocketState.getVoidPocketState(minecraft.overworld())
                    .createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player(minecraft).getUUID()));

            checkCofferRoom(server);
            checkCofferLimit(context, server);
            checkFilledStorageTaken(server);
            checkHoppersThroughFold(context, server);
            checkUnpoweredFoldRefuses(context, server);
            checkFoldsShareOnlyTheirField(context, server);
            checkInserterThroughFold(context, server);
            checkForbiddenDimensions(context, server);
            checkStrangersTurnedAway(context, server);
            checkOfflinePlayerHoard(context, server);
            context.getInput().pressKey(InputConstants.KEY_F1);
            aimFrom(context, server, FOLD.getX() + 3.5, FLAT_FEET + 1, FOLD.getZ() - 3.5, FOLD.getX() - 0.5, FLAT_FEET + 0.8, FOLD.getZ() + 0.5, 5);
            context.takeScreenshot("hoard-fold-and-coffer");
            context.getInput().pressKey(InputConstants.KEY_F1);
            checkHoardView(context, server);
            checkCofferPool(context, server);
            kept = server.computeOnServer(minecraft -> hoard(minecraft).count(COBBLE));
            checkOverCapacity(server);
            ownDiamonds = checkCovenantHoardApart(server);
            checkWidening(context, server);
            checkCovenantLog(context, server);
            checkCovenantVeiled(context, server);
            checkBothHoards(context, server);
            checkCovenantLooks(context, server);
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            server.runOnServer(minecraft ->
            {
                var hoard = hoard(minecraft);
                expect(hoard.count(COBBLE) == kept, "the hoard holds " + hoard.count(COBBLE) + " cobblestone after reopening, expected " + kept);
                expect(hoard.capacity() == 0, "the broken coffer's room came back after reopening: " + hoard.capacity());
                expect(hoard.count(DIAMOND) == ownDiamonds, "the player's own hoard holds " + hoard.count(DIAMOND) + " diamonds after reopening, expected "
                        + ownDiamonds);
                var covenant = covenantHoard(minecraft);
                expect(covenant.count(DIAMOND) == COVENANT_DIAMONDS,
                        "the covenant's hoard holds " + covenant.count(DIAMOND) + " diamonds after reopening, expected " + COVENANT_DIAMONDS);
                expect(covenant.capacity() == COVENANT_ROOM, "the covenant's hoard has " + covenant.capacity() + " room after reopening");
            });
            checkCovenantParting(server, ownDiamonds);
        }
    }

    private static final long MATE_ROOM    = 640;
    private static final long MATE_ESSENCE = 300;

    /**
     * A mate sent away stops lending room at once though their pocket stands unloaded, their storage's share waits for it, and their orders and kept
     * levels for the covenant go while the owner's stay. The owner leaving dissolves it: its hoard, items and essence, passes to theirs, what comes
     * back to it later goes there too, and its works and log are forgotten.
     */
    private static void checkCovenantParting(TestServerContext server, long ownDiamonds)
    {
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var id = covenantId(minecraft);
            var key = HoardKey.covenant(id);
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var pockets = VoidPocketState.getVoidPocketState(minecraft.overworld());
            pockets.createPocket(voidLevel, MATE);
            var mateCoffer = pockets.getHeartData(MATE).pocketPos().offset(3, 0, 3);
            expect(pockets.ownerAt(mateCoffer).filter(MATE::equals).isPresent(), "the mate's coffer spot lies outside their pocket");
            var mateSlot = ReserveVessels.slot(mateCoffer.above(), 0);
            var covenant = covenantHoard(minecraft);
            covenant.setCoffer(mateCoffer, MATE_ROOM);
            covenant.addVessel(mateSlot, EssenceRegistry.STILLNESS, MATE_ESSENCE, MATE_ESSENCE);

            var works = WorksState.get(minecraft);
            var pearl = ItemVariant.of(VoidHeartItems.VOID_PEARL);
            int matesJob = works.edit(key).order("voidheart:void_pearl", 1, List.of(), MATE, 1);
            int ownJob = works.edit(key).order("voidheart:void_pearl", 1, List.of(), self, 2);
            works.works(key).keeps().put(pearl, 4L);
            works.works(key).keepers().put(pearl, MATE);
            works.works(key).keeps().put(DIRT, 8L);
            works.works(key).keepers().put(DIRT, self);

            expect(Covenants.get(minecraft).change(book -> book.eject(self, MATE)).done(), "the owner could not send the mate away");
            expect(covenant.capacity() == COVENANT_ROOM, "the covenant's hoard kept " + (covenant.capacity() - COVENANT_ROOM) + " room of the mate sent away");
            expect(!covenant.reserve().slots().containsKey(mateSlot), "the covenant's reserve kept the storage of the mate sent away");
            expect(covenant.reserve().amountOf(EssenceRegistry.STILLNESS) == 0, "the covenant's reserve kept the essence of the mate's storage");
            var jobs = works.of(key).jobs().stream().map(job -> job.id()).toList();
            expect(!jobs.contains(matesJob) && jobs.contains(ownJob), "after the mate left, the covenant's orders were " + jobs);
            expect(!works.works(key).keeps().containsKey(pearl) && works.works(key).keeps().containsKey(DIRT),
                    "after the mate left, the covenant kept " + works.works(key).keeps());
            // The storage takes back its share once its pocket loads
            var share = covenant.removeVessel(mateSlot);
            expect(share.aspect() == EssenceRegistry.STILLNESS && share.amount() == MATE_ESSENCE, "the mate's storage was owed " + share);

            // The owner leaving dissolves the covenant
            covenant.restoreEssence(EssenceRegistry.FIERY, MATE_ESSENCE);
            long ownFiery = hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY);
            expect(Covenants.get(minecraft).change(book -> book.leave(self)).done(), "the owner could not leave");
            var own = hoard(minecraft);
            expect(own.count(DIAMOND) == ownDiamonds + COVENANT_DIAMONDS, "the dissolved covenant's diamonds did not pass to its owner: " + own.count(DIAMOND));
            expect(own.reserve().amountOf(EssenceRegistry.FIERY) == ownFiery + MATE_ESSENCE, "the dissolved covenant's essence did not pass to its owner");
            expect(PocketHoard.get(minecraft).findCovenant(id).isEmpty(), "the dissolved covenant still has a hoard");
            expect(PocketHoard.get(minecraft).of(key).key().equals(HoardKey.personal(self)), "what comes back to the dissolved covenant does not go to its owner");
            expect(!works.covenants().containsKey(id), "the dissolved covenant's works are still kept");
            expect(HoardLogs.get(minecraft).of(id).isEmpty(), "the dissolved covenant's log is still kept");
        });
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    /**
     * The pocket's coffer, its hoard half full, shows a pool of memoriam in its lid's socket.
     */
    private static void checkCofferPool(ClientGameTestContext context, TestServerContext server)
    {
        var added = server.computeOnServer(minecraft ->
        {
            var hoard = hoard(minecraft);
            return hoard.insert(DIRT, hoard.capacity() / 2 - hoard.total());
        });
        var coffer = server.computeOnServer(HoardClientTest::pocketCoffer);
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute in voidheart:void run tp @a " + (coffer.getX() + 0.5) + " " + (coffer.getY() + 1.6) + " " + (coffer.getZ() - 0.9)
                + " 0 60");
        context.waitTicks(30);
        var fill = context.computeOnClient(minecraft -> minecraft.level.getBlockEntity(coffer) instanceof net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile tile
                ? tile.getFill() : -1F);
        expect(fill > 0.4F && fill < 0.6F, "the coffer shows a fill of " + fill + " with its hoard half full");
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("hoard-coffer-pool");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft -> hoard(minecraft).extract(DIRT, added));
        server.runCommand("gamemode creative @a");
        server.runCommand("execute in minecraft:overworld run tp @a " + (FOLD.getX() + 0.5) + " " + FLAT_FEET + " " + (FOLD.getZ() - 2.5));
        context.waitTicks(20);
    }

    /**
     * A filled storage keeps its essence as a component, and the client names the kind it takes from what the server sent it: that kind, back
     * through the network, must still be the hoard's own.
     */
    private static void checkFilledStorageTaken(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var hoard = hoard(minecraft);
            var share = new EssenceStorage(EssenceRegistry.STILLNESS, 512_000);
            share.fill(EssenceRegistry.STILLNESS, 512_000);
            var stack = new ItemStack(VoidHeartBlocks.GREAT_RAVENOUS_STORAGE);
            stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, share);
            var variant = ItemVariant.of(stack);
            expect(hoard.insert(variant, 1) == 1, "the hoard refused a filled storage");

            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), minecraft.registryAccess());
            ItemVariant.PACKET_CODEC.encode(buffer, variant);
            var sentBack = ItemVariant.PACKET_CODEC.decode(buffer);
            var taken = hoard.extract(sentBack, 1);
            if (taken == 0)
                hoard.extract(variant, 1);
            expect(taken == 1, "a filled storage could not be taken back out of the hoard by the kind the client names");
        });
    }

    private static BlockPos pocketCoffer(MinecraftServer minecraft)
    {
        var pocket = VoidPocketState.getVoidPocketState(minecraft.overworld()).getHeartData(player(minecraft).getUUID()).pocketPos();
        return pocket.offset(3, 0, 3);
    }

    /**
     * Seventeen free spots in the player's pocket for test coffers, beside the pocket's first.
     */
    private static java.util.List<BlockPos> freeSpots(MinecraftServer minecraft)
    {
        var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
        var pockets = VoidPocketState.getVoidPocketState(minecraft.overworld());
        var owner = player(minecraft).getUUID();
        var pocket = pockets.getHeartData(owner).pocketPos();
        var spots = new java.util.ArrayList<BlockPos>();
        for (int z = -4; z <= 4 && spots.size() < 17; z++)
        {
            for (int x = -4; x <= 4 && spots.size() < 17; x++)
            {
                var spot = pocket.offset(x, 0, z);
                if (voidLevel.getBlockState(spot).isAir() && pockets.ownerAt(spot).filter(owner::equals).isPresent())
                    spots.add(spot);
            }
        }
        expect(spots.size() == 17, "the pocket has only " + spots.size() + " free spots for test coffers");
        return spots;
    }

    /**
     * Seventeen more coffers beside the pocket's first add room for only eight in all, sixteen once the research that follows entering the Underway is done,
     * and those past the limit give nothing until a slot frees.
     */
    private static void checkCofferLimit(ClientGameTestContext context, TestServerContext server)
    {
        var each = HoardBalance.cofferCapacity(BundleSize.LARGE);
        var spots = server.computeOnServer(HoardClientTest::freeSpots);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            for (var spot : spots)
            {
                voidLevel.setBlockAndUpdate(spot, HoardContent.HOARD_COFFER.defaultBlockState());
                ((HoardCofferTile) voidLevel.getBlockEntity(spot)).setBundle(largeMemoriam());
            }
            expect(hoard(minecraft).cofferCount() == HoardBalance.COFFERS, "a pocket counts " + hoard(minecraft).cofferCount() + " coffers, expected " + HoardBalance.COFFERS);
            expect(hoard(minecraft).capacity() == each * HoardBalance.COFFERS, "eight coffers gave " + hoard(minecraft).capacity() + " room");
        });
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(hoard(minecraft).cofferCount() == HoardBalance.COFFERS,
                "waiting changed how many coffers add room: " + hoard(minecraft).cofferCount()));

        server.runCommand("execute as @a run voidheart research grant voidheart:broad_hoard");
        for (int waited = 0; waited < 400 && server.computeOnServer(s -> hoard(s).cofferCount()) != HoardBalance.WIDE_COFFERS; waited += 10)
            context.waitTicks(10);
        server.runOnServer(minecraft -> expect(hoard(minecraft).capacity() == each * HoardBalance.WIDE_COFFERS,
                "sixteen coffers gave " + hoard(minecraft).capacity() + " room"));

        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            for (var spot : spots)
            {
                // Emptied first, so no bundle drops where the later checks stand
                ((HoardCofferTile) voidLevel.getBlockEntity(spot)).setBundle(ItemStack.EMPTY);
                voidLevel.removeBlock(spot, false);
            }
            expect(hoard(minecraft).cofferCount() == 1, "the pocket still counts " + hoard(minecraft).cofferCount() + " coffers after the extra ones went");
        });
    }

    private static ItemStack largeMemoriam()
    {
        return new ItemStack(CrystalBundles.bundle(CrystalKind.MEMORIAM, BundleSize.LARGE));
    }

    /**
     * A coffer refuses a rubrum bundle and takes a memoriam one; in the pocket it gives the hoard a large bundle's room, in the overworld none.
     */
    private static void checkCofferRoom(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var inPocket = pocketCoffer(minecraft);
            voidLevel.setBlockAndUpdate(inPocket, HoardContent.HOARD_COFFER.defaultBlockState());
            var player = player(minecraft);
            var hit = new BlockHitResult(Vec3.atCenterOf(inPocket), Direction.UP, inPocket, false);
            var rubrum = new ItemStack(CrystalBundles.bundle(CrystalKind.RUBRUM, BundleSize.LARGE));
            voidLevel.getBlockState(inPocket).useItemOn(rubrum, voidLevel, player, InteractionHand.MAIN_HAND, hit);
            expect(((HoardCofferTile) voidLevel.getBlockEntity(inPocket)).getBundle().isEmpty(), "a coffer took a rubrum bundle");
            voidLevel.getBlockState(inPocket).useItemOn(largeMemoriam(), voidLevel, player, InteractionHand.MAIN_HAND, hit);
            expect(!((HoardCofferTile) voidLevel.getBlockEntity(inPocket)).getBundle().isEmpty(), "a coffer refused a memoriam bundle");
            var room = HoardBalance.cofferCapacity(BundleSize.LARGE);
            expect(hoard(minecraft).capacity() == room, "a large bundle in the pocket gave " + hoard(minecraft).capacity() + " room, expected " + room);

            var overworld = minecraft.overworld();
            overworld.setBlockAndUpdate(OUTER_COFFER, HoardContent.HOARD_COFFER.defaultBlockState());
            var outer = (HoardCofferTile) overworld.getBlockEntity(OUTER_COFFER);
            outer.setBundle(largeMemoriam());
            expect(outer.pocketOwner().isEmpty(), "a coffer in the overworld claims a pocket");
            expect(hoard(minecraft).capacity() == room, "a coffer outside the pocket added room: " + hoard(minecraft).capacity());
        });
    }

    /**
     * A hopper fills the hoard through the Fold; shown cobblestone, the Fold lets the hopper under it draw cobblestone back.
     */
    private static void checkHoppersThroughFold(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(FOLD, HoardContent.FOLD.defaultBlockState());
            fold(level).setOwner(player(minecraft).getUUID());
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var storage = ItemStorage.SIDED.find(level, FOLD, Direction.UP);
            expect(storage != null, "the transfer API finds no storage on the Fold");
            try (var transaction = Transaction.openOuter())
            {
                var inserted = storage.insert(DIRT, 2, transaction);
                expect(inserted == 2, "the Fold took " + inserted + " dirt through the transfer API; owner " + fold(level).getOwner()
                        + ", hoard " + (fold(level).hoard() != null) + ", energy " + VoidEnergy.available(level, FOLD));
                transaction.abort();
            }
            expect(hoard(minecraft).count(DIRT) == 0, "an aborted insert left dirt in the hoard");

            level.setBlockAndUpdate(HOPPER_IN, Blocks.HOPPER.defaultBlockState());
            ((HopperBlockEntity) level.getBlockEntity(HOPPER_IN)).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        });

        waitFor(context, server, 300, "the hopper put no cobblestone into the hoard through the Fold", minecraft -> hoard(minecraft).count(COBBLE) >= 8);
        server.runOnServer(minecraft ->
        {
            expect(fold(minecraft.overworld()).getAttuned() == null, "a new Fold gives something back");
            var level = minecraft.overworld();
            level.setBlockAndUpdate(HOPPER_OUT, Blocks.HOPPER.defaultBlockState());
            fold(level).attune(COBBLE);
        });

        waitFor(context, server, 300, "the hopper under the attuned Fold drew no cobblestone", minecraft ->
                ((HopperBlockEntity) minecraft.overworld().getBlockEntity(HOPPER_OUT)).getItem(0).is(Items.COBBLESTONE));
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            removeHopper(level, HOPPER_OUT);
            removeHopper(level, HOPPER_IN);
            expect(hoard(minecraft).insert(DIRT, 5) == 5, "the hoard refused dirt with room left");
        });
    }

    /**
     * Without a field around it the Fold moves nothing, though the hoard has room.
     */
    private static void checkUnpoweredFoldRefuses(ClientGameTestContext context, TestServerContext server)
    {
        var before = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.removeBlock(WELL, false);
            level.setBlockAndUpdate(HOPPER_IN, Blocks.HOPPER.defaultBlockState());
            ((HopperBlockEntity) level.getBlockEntity(HOPPER_IN)).setItem(0, new ItemStack(Items.COBBLESTONE, 16));
            return hoard(minecraft).count(COBBLE);
        });
        context.waitTicks(80);
        server.runOnServer(minecraft ->
        {
            expect(hoard(minecraft).count(COBBLE) == before, "an unpowered Fold let " + (hoard(minecraft).count(COBBLE) - before) + " cobblestone in");
            var level = minecraft.overworld();
            var left = ((HopperBlockEntity) level.getBlockEntity(HOPPER_IN)).getItem(0).getCount();
            expect(left == 16, "the hopper above an unpowered Fold holds " + left + " cobblestone, expected 16");
            removeHopper(level, HOPPER_IN);

            // Nor does it open onto the hoard for free
            var player = player(minecraft);
            player.teleportTo(FOLD.getX() + 0.5, FLAT_FEET, FOLD.getZ() - 2.5);
            plainClick(player, level, FOLD);
            expect(!(player.containerMenu instanceof HoardMenu), "an unpowered Fold opened onto the hoard");
            hoard(minecraft).insert(COBBLE, 10);
            HoardMenu.open(player, player.getUUID(), FOLD);
        });
        // A screen already open through it moves nothing once its field is gone
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen, 40);
        var stocked = server.computeOnServer(minecraft -> hoard(minecraft).count(COBBLE));
        context.runOnClient(minecraft -> ClientPlayNetworking.send(new HoardPayloads.Take(minecraft.player.containerMenu.containerId, HoardPayloads.PERSONAL, COBBLE,
                HoardPayloads.Grab.STACK)));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).containerMenu.getCarried().isEmpty() && hoard(minecraft).count(COBBLE) == stocked,
                    "an unpowered Fold's screen gave " + player(minecraft).containerMenu.getCarried());
            hoard(minecraft).extract(COBBLE, 10);
        });
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    /**
     * In the dungeons and the Daedalus a powered Fold reaches no hoard, takes nothing from a hopper's side, and the hoard view won't open there.
     */
    private static void checkForbiddenDimensions(ClientGameTestContext context, TestServerContext server)
    {
        var at = new BlockPos(0, 100, 0);
        for (var key : List.of(VoidDungeons.WORLD_KEY, VoidDaedalus.WORLD_KEY))
        {
            server.runOnServer(minecraft ->
            {
                var level = minecraft.getLevel(key);
                expect(HoardReach.forbidden(level), key.identifier() + " isn't in the hoard_forbidden tag");
                level.setBlockAndUpdate(at.east(), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
                level.setBlockAndUpdate(at, HoardContent.FOLD.defaultBlockState());
                var fold = (FoldTile) level.getBlockEntity(at);
                fold.setOwner(player(minecraft).getUUID());
                expect(fold.hoard() == null, "a Fold in " + key.identifier() + " reaches the hoard");
                var storage = ItemStorage.SIDED.find(level, at, Direction.UP);
                try (var transaction = Transaction.openOuter())
                {
                    var taken = storage == null ? 0 : storage.insert(COBBLE, 8, transaction);
                    expect(taken == 0, "a Fold in " + key.identifier() + " took " + taken + " cobblestone");
                }
            });
            server.runCommand("execute in " + key.identifier() + " run tp @a 0.5 101 2.5");
            context.waitTicks(20);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                HoardMenu.open(player, player.getUUID(), at);
                expect(!(player.containerMenu instanceof HoardMenu), "the hoard view opened in " + key.identifier());
                var level = minecraft.getLevel(key);
                level.removeBlock(at, false);
                level.removeBlock(at.east(), false);
            });
        }
        expect(server.computeOnServer(minecraft -> !HoardReach.forbidden(minecraft.overworld())), "the overworld is in the hoard_forbidden tag");
        server.runCommand("execute in minecraft:overworld run tp @a " + (FOLD.getX() + 0.5) + " " + FLAT_FEET + " " + (FOLD.getZ() - 2.5));
        context.waitTicks(20);
    }

    /**
     * Pockets are kept apart: someone else's Fold, clicked for real, neither opens onto its placer's hoard nor takes an attunement, and a coffer in someone
     * else's pocket keeps its bundle.
     */
    private static void checkStrangersTurnedAway(ClientGameTestContext context, TestServerContext server)
    {
        var stranger = UUID.randomUUID();
        var attunedBefore = server.computeOnServer(minecraft ->
        {
            var fold = fold(minecraft.overworld());
            fold.setOwner(stranger);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            return fold.getAttuned();
        });
        aimFrom(context, server, FOLD.getX() + 0.5, FLAT_FEET, FOLD.getZ() - 2.5, FOLD.getX() + 0.5, FOLD.getY() + 0.5, FOLD.getZ() + 0.5, 5);
        rightClick(context);
        context.waitTicks(5);
        expect(!context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof HoardScreen), "someone else's Fold opened onto their hoard");
        expect(server.computeOnServer(minecraft -> !(player(minecraft).containerMenu instanceof HoardMenu)), "someone else's Fold opened a hoard menu");
        expect(overlay(context).contains("another's hoard"), "someone else's Fold should say whose hoard it opens onto, the action bar shows: " + overlay(context));

        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND)));
        context.waitTicks(2);
        rightClick(context);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> Objects.equals(fold(minecraft.overworld()).getAttuned(), attunedBefore)), "someone else's Fold took an attunement");

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            fold(minecraft.overworld()).setOwner(player.getUUID());

            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var pockets = VoidPocketState.getVoidPocketState(minecraft.overworld());
            pockets.createPocket(voidLevel, stranger);
            var coffer = pockets.getHeartData(stranger).pocketPos().offset(3, 0, 3);
            voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
            ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(largeMemoriam());

            // A plain click takes a bundle out; sneaking would widen the coffer instead
            voidLevel.getBlockState(coffer).useWithoutItem(voidLevel, player, new BlockHitResult(Vec3.atCenterOf(coffer), Direction.UP, coffer, false));
            expect(!((HoardCofferTile) voidLevel.getBlockEntity(coffer)).getBundle().isEmpty(), "a coffer in someone else's pocket gave its bundle up");
            expect(!player.getInventory().contains(stack -> stack.is(largeMemoriam().getItem())), "the bundle from someone else's coffer ended up with the player");
            voidLevel.removeBlock(coffer, false);
        });

        // A blank Void Key binds only to a door of the binder's own pocket
        var doors = server.computeOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var pockets = VoidPocketState.getVoidPocketState(minecraft.overworld());
            var theirs = pockets.getHeartData(stranger).pocketPos().offset(-3, 0, 3);
            var own = pockets.getHeartData(player(minecraft).getUUID()).pocketPos().offset(-3, 0, 3);
            for (var door : List.of(theirs, own))
            {
                voidLevel.setBlockAndUpdate(door, VoidHeartBlocks.VOID_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
                voidLevel.setBlockAndUpdate(door.above(), VoidHeartBlocks.VOID_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            }
            return List.of(theirs, own);
        });
        var own = doors.get(1);
        server.runCommand("execute in " + VoidHeart.VOID_WORLD_KEY.identifier() + " run tp @a " + (own.getX() + 0.5) + " " + own.getY() + " " + (own.getZ() - 1.5));
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.level().dimension().equals(VoidHeart.VOID_WORLD_KEY), "the player should stand in their pocket to bind a key");
            var bound = new java.util.ArrayList<Boolean>();
            for (var door : doors)
            {
                // A plain click, not sneaking, through the door's own use first, as a player's would
                player.setShiftKeyDown(false);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.VOID_KEY));
                player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(door), Direction.NORTH, door, false));
                bound.add(player.getMainHandItem().has(VoidHeartDataComponents.DOOR_LINK));
            }
            expect(!bound.get(0), "a blank Void Key bound to a door of someone else's pocket");
            expect(bound.get(1), "a blank Void Key should bind to a door of the player's own pocket on a plain click");
            expect(!minecraft.getLevel(VoidHeart.VOID_WORLD_KEY).getBlockState(doors.get(1)).getValue(DoorBlock.OPEN),
                    "the key's click opened the door instead of binding to it");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            for (var door : doors)
            {
                voidLevel.removeBlock(door.above(), false);
                voidLevel.removeBlock(door, false);
            }
        });
        server.runCommand("execute in minecraft:overworld run tp @a " + (FOLD.getX() + 0.5) + " " + FLAT_FEET + " " + (FOLD.getZ() - 2.5));
        context.waitTicks(20);
    }

    /**
     * An Inventory Inserter carries iron from a chest into the Fold, through the transfer API since a Fold is no inventory.
     */
    private static void checkInserterThroughFold(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(FOLD.west(2), Blocks.CHEST.defaultBlockState());
            ((Container) level.getBlockEntity(FOLD.west(2))).setItem(0, new ItemStack(Items.IRON_INGOT, 4));
            level.setBlockAndUpdate(FOLD.west(), VoidHeartBlocks.INVENTORY_INSERTER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        });
        waitFor(context, server, 200, "the inserter carried no iron into the Fold", minecraft -> hoard(minecraft).count(ItemVariant.of(Items.IRON_INGOT)) >= 2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.removeBlock(FOLD.west(), false);
            ((Container) level.getBlockEntity(FOLD.west(2))).clearContent();
            level.removeBlock(FOLD.west(2), false);
        });
    }

    /**
     * The hoard view lists what it holds, most first: a click on the first plate puts a stack of it on the cursor, and a click on an empty spot of the hole
     * puts the stack back.
     */
    private static void checkHoardView(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).teleportTo(FOLD.getX() + 0.5, FLAT_FEET, FOLD.getZ() - 2.5);
            hoard(minecraft).insert(ItemVariant.of(Items.DIAMOND), 3);
            hoard(minecraft).insert(COBBLE, 200);
            // A Fold in a field opens whatever is in hand
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
            player(minecraft).setShiftKeyDown(false);
            player(minecraft).gameMode.useItemOn(player(minecraft), minecraft.overworld(), player(minecraft).getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(FOLD), Direction.UP, FOLD, false));
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        context.waitTicks(10);
        var seen = context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof HoardScreen screen
                ? "hoard screen listing " + screen.getMenu().getEntries().size() + " kinds, " + screen.getMenu().getTotal() + " items"
                : "screen " + minecraft.gui.screen());
        expect(seen.startsWith("hoard screen listing 4 kinds"), "expected the hoard view listing 4 kinds, found " + seen);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("hoard-view");
        context.getInput().pressKey(InputConstants.KEY_F1);

        var held = server.computeOnServer(minecraft -> hoard(minecraft).count(COBBLE));
        var plate = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).plateCenter(0, 0));
        click(context, plate);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var carried = player(minecraft).containerMenu.getCarried();
            expect(carried.is(Items.COBBLESTONE) && carried.getCount() == 64, "the first plate gave " + carried + ", expected 64 cobblestone");
            expect(hoard(minecraft).count(COBBLE) == held - 64, "the hoard still holds " + hoard(minecraft).count(COBBLE) + " cobblestone");
        });
        checkPlatesHoldStill(context, server);
        checkSortPlate(context);

        click(context, context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).plateCenter(8, 3)));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).containerMenu.getCarried().isEmpty(), "the carried stack did not go back into the hoard");
            expect(hoard(minecraft).count(COBBLE) == held, "the hoard holds " + hoard(minecraft).count(COBBLE) + " cobblestone, expected " + held);
        });
        checkTakeAmounts(context, server, held);
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
        checkSearchRemembered(context, server);
    }

    /**
     * A right click on a plate takes half a stack, a control click one and another on top, and a click with space held as much as the inventory has
     * room for.
     */
    private static void checkTakeAmounts(ClientGameTestContext context, TestServerContext server, long held)
    {
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).releaseHold());
        context.waitTicks(2);
        var cobble = context.computeOnClient(minecraft ->
        {
            var screen = (HoardScreen) minecraft.gui.screen();
            var plates = screen.shownPlates();
            int index = 0;
            while (!plates.get(index).variant().equals(COBBLE))
                index++;
            int columns = screen.plateGrid()[0];
            return screen.plateCenter(index % columns, index / columns);
        });
        var empty = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).plateCenter(8, 3));

        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(cobble[0] * scale, cobble[1] * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var carried = player(minecraft).containerMenu.getCarried();
            expect(carried.is(Items.COBBLESTONE) && carried.getCount() == 32, "a right click gave " + carried + ", expected half a stack of 32 cobblestone");
            expect(hoard(minecraft).count(COBBLE) == held - 32, "after a right click the hoard holds " + hoard(minecraft).count(COBBLE) + " cobblestone");
        });
        click(context, empty);
        context.waitTicks(5);

        context.getInput().holdControl();
        click(context, cobble);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var carried = player(minecraft).containerMenu.getCarried();
            expect(carried.is(Items.COBBLESTONE) && carried.getCount() == 1, "a control click gave " + carried + ", expected one cobblestone");
        });
        click(context, cobble);
        context.waitTicks(5);
        context.getInput().releaseControl();
        server.runOnServer(minecraft ->
        {
            var carried = player(minecraft).containerMenu.getCarried();
            expect(carried.getCount() == 2, "a second control click left " + carried + " on the cursor, expected two cobblestone");
        });
        click(context, empty);
        context.waitTicks(5);
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).releaseHold());
        context.waitTicks(2);

        // Room for cobblestone as the inventory stands, every empty slot a stack and every part stack topped up
        var room = server.computeOnServer(minecraft ->
        {
            int free = 0;
            for (var stack : player(minecraft).getInventory().getNonEquipmentItems())
                free += stack.isEmpty() ? 64 : stack.is(Items.COBBLESTONE) ? 64 - stack.getCount() : 0;
            return free;
        });
        var before = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(Items.COBBLESTONE));
        var stocked = server.computeOnServer(minecraft -> hoard(minecraft).count(COBBLE));
        context.getInput().holdKey(InputConstants.KEY_SPACE);
        click(context, cobble);
        context.waitTicks(5);
        context.getInput().releaseKey(InputConstants.KEY_SPACE);
        long taken = Math.min(room, stocked);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            int gained = player.getInventory().countItem(Items.COBBLESTONE) - before;
            expect(player.containerMenu.getCarried().isEmpty(), "a space click put " + player.containerMenu.getCarried() + " on the cursor");
            expect(gained == taken && hoard(minecraft).count(COBBLE) == stocked - taken,
                    "a space click moved " + gained + " cobblestone into the inventory with room for " + room + ", expected " + taken);
            // Put it all back, so the hoard holds what it did
            player.getInventory().clearOrCountMatchingItems(stack -> stack.is(Items.COBBLESTONE), false, gained, player.inventoryMenu.getCraftSlots());
            hoard(minecraft).insert(COBBLE, gained);
        });
        context.waitTicks(5);
    }

    /**
     * What was typed in the search is still there when the hoard is closed and opened again, and still filters its plates.
     */
    private static void checkSearchRemembered(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> HoardMenu.open(player(minecraft), player(minecraft).getUUID(), FOLD));
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen, 40);
        context.waitTicks(5);
        click(context, context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).searchCenter()));
        context.getInput().typeChars("diam");
        context.waitTicks(2);
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);

        server.runOnServer(minecraft -> HoardMenu.open(player(minecraft), player(minecraft).getUUID(), FOLD));
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen, 40);
        context.waitTicks(5);
        var typed = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).searchText());
        expect(typed.equals("diam"), "reopened, the hoard's search holds '" + typed + "', expected 'diam'");
        var names = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).shownPlates().stream()
                .map(entry -> entry.variant().toStack().getHoverName().getString()).toList());
        expect(names.equals(List.of("Diamond")), "reopened with its search, the hoard shows " + names);

        // A right click on the search clears it, so later checks see every plate
        var center = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).searchCenter());
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(center[0] * scale, center[1] * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        typed = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).searchText());
        expect(typed.isEmpty(), "a right click on the search left '" + typed + "' in it");

        // Part of a name held is finished after the caret, and Tab takes it
        context.getInput().typeChars("cob");
        context.waitTicks(2);
        var suggested = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).searchSuggestion());
        expect(suggested.equals("blestone"), "typing 'cob', the hoard suggested '" + suggested + "'");
        context.takeScreenshot("hoard-search-hint");
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(2);
        typed = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).searchText());
        expect(typed.equals("cobblestone"), "Tab left '" + typed + "' in the search, expected 'cobblestone'");
        for (int i = 0; i < typed.length(); i++)
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.waitTicks(2);

        // A kind is found by what its tooltip says too, after those found by name however many are held
        var stand = ItemVariant.of(Items.ARMOR_STAND);
        var graft = ItemVariant.of(net.voxelindustry.voidheart.common.setup.VoidHeartItems.AVENGING_REACH[0]);
        server.runOnServer(minecraft ->
        {
            hoard(minecraft).insert(stand, 1);
            hoard(minecraft).insert(graft, 5);
        });
        context.getInput().typeChars("arm");
        context.waitFor(minecraft -> ((HoardScreen) minecraft.gui.screen()).shownPlates().size() == 2, 60);
        names = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).shownPlates().stream()
                .map(entry -> entry.variant().toStack().getHoverName().getString()).toList());
        expect(names.equals(List.of("Armor Stand", "Avenging Reach I")), "searching 'arm', the hoard shows " + names);
        context.takeScreenshot("hoard-search-tooltip");
        for (int i = 0; i < 3; i++)
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        server.runOnServer(minecraft ->
        {
            hoard(minecraft).extract(stand, 1);
            hoard(minecraft).extract(graft, 5);
        });
        context.waitTicks(5);
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    /**
     * Just after a take, the plates hold still: cobblestone, all but taken, keeps the first plate though it is no longer the most held, and only once the
     * hold runs out does it move. Every cobblestone taken here is given back.
     */
    private static void checkPlatesHoldStill(ClientGameTestContext context, TestServerContext server)
    {
        // The hold from the take above may run out before the listing arrives, so the test holds the plates itself
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).holdPlates());
        var drained = server.computeOnServer(minecraft ->
        {
            var hoard = hoard(minecraft);
            return hoard.extract(COBBLE, hoard.count(COBBLE) - 1);
        });
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen screen && screen.getMenu().getEntries().stream()
                .anyMatch(entry -> entry.variant().equals(COBBLE) && entry.count() == 1), 100);
        var first = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).shownPlates().getFirst());
        expect(first.variant().equals(COBBLE) && first.count() == 1, "while held, the first plate shows " + first + ", expected 1 cobblestone");

        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).releaseHold());
        context.waitTicks(2);
        first = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).shownPlates().getFirst());
        expect(!first.variant().equals(COBBLE), "once the hold ran out, cobblestone with 1 left still shows first");

        server.runOnServer(minecraft -> hoard(minecraft).insert(COBBLE, drained));
        context.waitTicks(5);
    }

    /**
     * The plate beside the search sorts the hoard by name once clicked, and the choice stays for the next hoard opened.
     */
    private static void checkSortPlate(ClientGameTestContext context)
    {
        click(context, context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).sortCenter()));
        context.waitTicks(2);
        var names = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).shownPlates().stream()
                .map(entry -> entry.variant().toStack().getHoverName().getString()).toList());
        var sorted = names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        expect(names.equals(sorted), "sorted by name, the plates read " + names);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("hoard-sorted-by-name");
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).sortBy(net.voxelindustry.voidheart.client.screen.HoardOrder.Sort.COUNT));
    }

    /**
     * Breaking the pocket's only coffer leaves the hoard with no room: it keeps everything and refuses more.
     */
    private static final UUID         MATE              = UUID.fromString("2b7d5e1a-8c4f-4f0e-b1a2-6d3c9e8f7a10");
    private static final ItemVariant  DIAMOND           = ItemVariant.of(Items.DIAMOND);
    private static final int          COVENANT_DIAMONDS = 5;
    private static final long         COVENANT_ROOM     = 64;

    private static PocketHoard.Hoard covenantHoard(MinecraftServer minecraft)
    {
        var covenant = Covenants.of(minecraft, player(minecraft).getUUID()).orElseThrow(() -> new AssertionError("the player is in no covenant"));
        return PocketHoard.get(minecraft).ofCovenant(covenant.id());
    }

    /**
     * The hoard command reaches a player who is not online, by a name the server remembers.
     */
    private static void checkOfflinePlayerHoard(ClientGameTestContext context, TestServerContext server)
    {
        var ghost = UUID.nameUUIDFromBytes("offline-hoard-owner".getBytes());
        server.runOnServer(minecraft -> {
            minecraft.services().nameToIdCache().add(new net.minecraft.server.players.NameAndId(ghost, "OfflineOwner"));
            PocketHoard.get(minecraft).of(ghost).setCoffer(new net.minecraft.core.BlockPos(0, 0, 0), 100);
        });
        server.runCommand("execute as @p run voidheart hoard of OfflineOwner fill minecraft:diamond 3");
        server.runOnServer(minecraft ->
        {
            expect(minecraft.getPlayerList().getPlayer(ghost) == null, "the offline owner is online");
            var held = PocketHoard.get(minecraft).of(ghost).count(DIAMOND);
            expect(held == 3, "an offline player's hoard holds " + held + " diamonds after the command, expected 3");
        });
        // The bare command opens the screen onto that hoard, and a take through it comes out of it
        server.runCommand("execute as @p run voidheart hoard of OfflineOwner");
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen, 40);
        context.runOnClient(minecraft -> ClientPlayNetworking.send(new HoardPayloads.Take(minecraft.player.containerMenu.containerId, HoardPayloads.PERSONAL,
                DIAMOND, HoardPayloads.Grab.STACK)));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var left = PocketHoard.get(minecraft).of(ghost).count(DIAMOND);
            expect(left == 0, "the admin's screen left " + left + " diamonds in the offline player's hoard");
            expect(player(minecraft).containerMenu.getCarried().is(DIAMOND.getItem()), "the admin did not take the diamonds");
            player(minecraft).containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
        });
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    /**
     * Without a covenant the covenant commands refuse. Once in one, its hoard is filled by command and the player's own hoard is untouched.
     */
    private static long checkCovenantHoardApart(TestServerContext server)
    {
        server.runOnServer(minecraft -> expect(Covenants.of(minecraft, player(minecraft).getUUID()).isEmpty(), "the player starts in a covenant"));
        // Earlier checks leave diamonds of their own in the player's hoard
        long own = server.computeOnServer(minecraft -> hoard(minecraft).count(DIAMOND));
        server.runCommand("execute as @p run voidheart hoard covenant fill minecraft:diamond " + COVENANT_DIAMONDS);
        server.runOnServer(minecraft ->
        {
            expect(hoard(minecraft).count(DIAMOND) == own, "the covenant command without a covenant filled the player's own hoard");

            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(),
                    "the player should found a covenant with a mate");
            // Room a member's coffer would lend, set straight on the covenant's hoard
            covenantHoard(minecraft).setCoffer(new BlockPos(0, -60, 0), COVENANT_ROOM);
        });
        server.runCommand("execute as @p run voidheart hoard covenant fill minecraft:diamond " + COVENANT_DIAMONDS);
        server.runOnServer(minecraft ->
        {
            var covenant = covenantHoard(minecraft);
            expect(covenant.count(DIAMOND) == COVENANT_DIAMONDS, "the covenant's hoard holds " + covenant.count(DIAMOND) + " diamonds");
            expect(covenant.key().isCovenant(), "the covenant's hoard is keyed as a player's own");
            expect(hoard(minecraft).count(DIAMOND) == own, "filling the covenant's hoard put diamonds in the player's own");
            expect(logged(minecraft, covenantId(minecraft), player(minecraft).getUUID(), HoardLedger.Kind.PUT, Items.DIAMOND) == COVENANT_DIAMONDS,
                    "the covenant's log does not count the diamonds the player put in");
        });
        return own;
    }

    private static final BlockPos WIDE_ASPECT_FOLD = FOLD.offset(6, 0, -4);

    /**
     * @return whether the block shows that look
     */
    private static boolean look(ServerLevel level, BlockPos pos, boolean covenant, boolean lit)
    {
        var state = level.getBlockState(pos);
        return state.getValue(CovenantLook.COVENANT) == covenant && state.getValue(CovenantLook.LIT) == lit;
    }

    /** The corner of a wall of every look, away from the rest. */
    private static final BlockPos LOOKS = new BlockPos(-12, FLAT_FEET, 22);

    /**
     * A wall of each hoard block in its four looks, kept unlit and lit then widened unlit and lit from west to east, the Officiant at the foot, then the
     * Fold, Aspect Fold and Coffer, and a Ravenous Storage and Matrix without and with the sigil. Ticking is frozen so nothing changes the looks set,
     * and it is seen by day and at night, when only the lit sigils glow.
     */
    private static void checkCovenantLooks(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tick freeze");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var rows = List.of(WorksContent.OFFICIANT, HoardContent.FOLD, HoardContent.ASPECT_FOLD, HoardContent.HOARD_COFFER);
            for (int row = 0; row < rows.size(); row++)
            {
                for (int look = 0; look < 4; look++)
                {
                    var state = rows.get(row).defaultBlockState().setValue(CovenantLook.COVENANT, look >= 2).setValue(CovenantLook.LIT, look % 2 == 1);
                    level.setBlock(LOOKS.offset(look, row, 0), state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                }
            }
            for (int widened = 0; widened < 2; widened++)
            {
                level.setBlock(LOOKS.offset(5 + widened, 0, 0), VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState().setValue(CovenantLook.COVENANT, widened == 1),
                        net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                level.setBlock(LOOKS.offset(5 + widened, 2, 0), VoidHeartBlocks.RAVENOUS_STORAGE_MATRIX.defaultBlockState().setValue(CovenantLook.COVENANT, widened == 1),
                        net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        });
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, LOOKS.getX() + 3.5, FLAT_FEET, LOOKS.getZ() - 4.5, LOOKS.getX() + 3.5, FLAT_FEET + 2, LOOKS.getZ() + 0.5, 10);
        context.takeScreenshot("hoard-covenant-looks-day");
        server.runCommand("time set midnight");
        context.waitTicks(10);
        context.takeScreenshot("hoard-covenant-looks-night");
        aimFrom(context, server, LOOKS.getX() + 1.5, FLAT_FEET + 5, LOOKS.getZ() - 2.5, LOOKS.getX() + 1.5, FLAT_FEET + 4, LOOKS.getZ() + 0.5, 10);
        context.takeScreenshot("hoard-covenant-looks-tops-night");
        server.runCommand("time set noon");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft ->
        {
            for (int x = 0; x < 7; x++)
                for (int y = 0; y < 4; y++)
                    minecraft.overworld().removeBlock(LOOKS.offset(x, y, 0), false);
        });
        server.runCommand("tick unfreeze");
        context.waitTicks(5);
    }
    private static final BlockPos WIDE_OFFICIANT   = FOLD.offset(7, 0, -4);
    private static final int      WIDE_ESSENCE     = 1_000;

    private static void sneakClick(ServerPlayer player, ServerLevel level, BlockPos pos)
    {
        player.setShiftKeyDown(true);
        level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        player.setShiftKeyDown(false);
    }

    private static void plainClick(ServerPlayer player, ServerLevel level, BlockPos pos)
    {
        player.setShiftKeyDown(false);
        level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static UUID covenantId(MinecraftServer minecraft)
    {
        return Covenants.of(minecraft, player(minecraft).getUUID()).orElseThrow().id();
    }

    /**
     * Sneak-clicking widens each kind of block to the player's covenant and back: a coffer's room and a storage's essence move between the hoards, a
     * Fold and an Aspect Fold open onto the covenant's hoard, a mate's widened Fold opens for the player but won't flip for them, and an Officiant
     * keeps its covenant.
     */
    private static void checkWidening(ClientGameTestContext context, TestServerContext server)
    {
        // Through the player's own hands first: sneaking, a right click with an empty hand on their Fold widens it, and another keeps it again
        aimFrom(context, server, FOLD.getX() + 0.5, FLAT_FEET, FOLD.getZ() - 2.5, FOLD.getX() + 0.5, FOLD.getY() + 0.5, FOLD.getZ() + 0.5, 5);
        var inHand = server.computeOnServer(minecraft ->
        {
            var held = player(minecraft).getMainHandItem().copy();
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            return held;
        });
        context.waitTicks(2);
        for (var widen : List.of(true, false))
        {
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(3);
            context.getInput().releaseKey(options -> options.keyShift);
            context.waitTicks(2);
            var widened = server.computeOnServer(minecraft -> fold(minecraft.overworld()).getWidenedTo() != null);
            expect(widened == widen, widen ? "a sneaking right click did not widen the player's Fold" : "a second sneaking right click did not keep the Fold again");
        }
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, inHand));

        var storagePos = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var pocket = VoidPocketState.getVoidPocketState(minecraft.overworld()).getHeartData(player.getUUID()).pocketPos();
            var own = hoard(minecraft);
            var covenant = covenantHoard(minecraft);
            long ownRoom = own.capacity();
            long covenantRoom = covenant.capacity();

            // A coffer's room
            var coffer = pocket.offset(-3, 0, 3);
            voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
            var cofferTile = (HoardCofferTile) voidLevel.getBlockEntity(coffer);
            cofferTile.setBundle(largeMemoriam());
            var room = cofferTile.capacity();
            expect(own.capacity() == ownRoom + room, "a kept coffer gave the player's own hoard " + (own.capacity() - ownRoom) + " room, expected " + room);
            expect(look(voidLevel, coffer, false, true), "a kept coffer adding room should show its lit teal glint: " + voidLevel.getBlockState(coffer));
            sneakClick(player, voidLevel, coffer);
            expect(cofferTile.getWidenedTo() != null, "sneak-clicking the player's coffer did not widen it");
            expect(look(voidLevel, coffer, true, true), "a widened coffer adding room should show its lit sigil: " + voidLevel.getBlockState(coffer));
            expect(own.capacity() == ownRoom, "a widened coffer still gives the player's own hoard room");
            expect(covenant.capacity() == covenantRoom + room, "a widened coffer gave the covenant's hoard " + (covenant.capacity() - covenantRoom) + " room");
            sneakClick(player, voidLevel, coffer);
            expect(own.capacity() == ownRoom + room && covenant.capacity() == covenantRoom, "a coffer kept again did not give its room back to the player");
            voidLevel.removeBlock(coffer, false);
            expect(own.capacity() == ownRoom && covenant.capacity() == covenantRoom, "a broken coffer left its room behind");

            // A Fold, the player's then a mate's
            var level = minecraft.overworld();
            var fold = fold(level);
            sneakClick(player, level, FOLD);
            expect(fold.getWidenedTo() != null && fold.hoard() != null && fold.hoard().key().isCovenant(), "a widened Fold should open onto the covenant's hoard");
            expect(level.getBlockState(FOLD).getValue(CovenantLook.COVENANT), "a widened Fold does not show the sigil");
            fold.setOwner(MATE);
            plainClick(player, level, FOLD);
            expect(player.containerMenu instanceof HoardMenu, "a mate's widened Fold should open for the player");
            player.closeContainer();
            sneakClick(player, level, FOLD);
            expect(fold.getWidenedTo() != null, "the player flipped a Fold their mate set down");

            // What moves through the mate's widened Fold counts as the mate's; what the player puts in by hand, as theirs; an aborted move, as no one's
            var covenantId = covenantId(minecraft);
            try (var transaction = Transaction.openOuter())
            {
                expect(fold.storage().insert(DIRT, 3, transaction) == 3, "the mate's widened Fold took no dirt");
                transaction.abort();
            }
            try (var transaction = Transaction.openOuter())
            {
                fold.storage().insert(DIRT, 3, transaction);
                transaction.commit();
            }
            expect(logged(minecraft, covenantId, MATE, HoardLedger.Kind.PUT, Items.DIRT) == 3,
                    "the covenant's log counts " + logged(minecraft, covenantId, MATE, HoardLedger.Kind.PUT, Items.DIRT) + " dirt through the mate's Fold, expected 3");
            expect(logged(minecraft, covenantId, player.getUUID(), HoardLedger.Kind.PUT, Items.DIRT) == 0, "the mate's Fold's dirt was counted as the player's");
            plainClick(player, level, FOLD);
            var menu = (HoardMenu) player.containerMenu;
            player.getInventory().setItem(9, new ItemStack(Items.COBBLESTONE, 5));
            var slot = java.util.stream.IntStream.range(0, menu.slots.size())
                    .filter(index -> menu.slots.get(index).container == player.getInventory() && menu.slots.get(index).getContainerSlot() == 9).findFirst().orElseThrow();
            menu.quickMoveStack(player, slot);
            player.closeContainer();
            expect(logged(minecraft, covenantId, player.getUUID(), HoardLedger.Kind.PUT, Items.COBBLESTONE) == 5,
                    "the covenant's log does not count the cobblestone the player put in by hand");
            int shown;
            try
            {
                shown = minecraft.getCommands().getDispatcher().execute("voidheart hoard covenant log", minecraft.createCommandSourceStack().withEntity(player));
            }
            catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception)
            {
                throw new AssertionError("the covenant log command failed", exception);
            }
            expect(shown >= 2, "the covenant log command shows " + shown + " event(s), expected the player's and the mate's");
            covenantHoard(minecraft).extract(DIRT, 3);
            covenantHoard(minecraft).extract(COBBLE, 5);
            fold.setOwner(player.getUUID());
            sneakClick(player, level, FOLD);
            expect(fold.getWidenedTo() == null && fold.hoard() != null && !fold.hoard().key().isCovenant(), "a Fold kept again should open onto the player's own hoard");

            // An Aspect Fold and an Officiant
            level.setBlockAndUpdate(WIDE_ASPECT_FOLD, HoardContent.ASPECT_FOLD.defaultBlockState());
            var aspectFold = (AspectFoldTile) level.getBlockEntity(WIDE_ASPECT_FOLD);
            aspectFold.setOwner(player.getUUID());
            sneakClick(player, level, WIDE_ASPECT_FOLD);
            expect(level.getBlockState(WIDE_ASPECT_FOLD).getValue(CovenantLook.COVENANT), "a widened Aspect Fold does not show the sigil");
            expect(aspectFold.hoard() != null && aspectFold.hoard().key().equals(HoardKey.covenant(covenantId(minecraft))),
                    "a widened Aspect Fold should open onto the covenant's reserve");
            level.removeBlock(WIDE_ASPECT_FOLD, false);
            level.setBlockAndUpdate(WIDE_OFFICIANT, WorksContent.OFFICIANT.defaultBlockState());
            var officiant = (OfficiantTile) level.getBlockEntity(WIDE_OFFICIANT);
            officiant.setOwner(player.getUUID());
            sneakClick(player, level, WIDE_OFFICIANT);
            expect(covenantId(minecraft).equals(officiant.getWidenedTo()) && officiant.servesCovenant(), "sneak-clicking an Officiant did not widen it");
            expect(look(level, WIDE_OFFICIANT, true, false), "a widened Officiant with no station should show its unlit sigil: " + level.getBlockState(WIDE_OFFICIANT));
            level.removeBlock(WIDE_OFFICIANT, false);

            // A storage, which pours into its pocket owner's reserve once a second
            var storage = pocket.offset(-3, 0, -3);
            voidLevel.setBlockAndUpdate(storage, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            var held = new EssenceStorage(EssenceRegistry.FIERY, RavenousStorageTile.CAPACITY);
            held.fill(EssenceRegistry.FIERY, WIDE_ESSENCE);
            ((RavenousStorageTile) voidLevel.getBlockEntity(storage)).restoreStorage(held);
            return storage;
        });
        // Standing in the pocket keeps the storage loaded while it joins
        server.runCommand("execute in " + VoidHeart.VOID_WORLD_KEY.identifier() + " run tp @a " + (storagePos.getX() + 0.5) + " " + (storagePos.getY() + 1) + " "
                + (storagePos.getZ() - 2.5));
        waitFor(context, server, 100, "the storage should pour into the player's own reserve",
                minecraft -> hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == WIDE_ESSENCE);

        // A second, empty storage joins; the first, set emptying, hands it the whole share and is broken away with nothing, nothing lost
        var swapPos = storagePos.offset(6, 0, 0);
        server.runOnServer(minecraft -> minecraft.getLevel(VoidHeart.VOID_WORLD_KEY).setBlockAndUpdate(swapPos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState()));
        waitFor(context, server, 100, "the second storage did not join the player's reserve", minecraft -> hoard(minecraft).reserve().slots().size() == 2);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            sneakClick(player(minecraft), voidLevel, storagePos);
            var emptied = (RavenousStorageTile) voidLevel.getBlockEntity(storagePos);
            expect(emptied.emptying() && emptied.widenedTo() == null, "a first sneak-click in a pocket did not set the storage emptying, kept for the player");
        });
        waitFor(context, server, 60, "an emptying storage in a pocket still shows essence on its pillars",
                minecraft -> ((RavenousStorageTile) minecraft.getLevel(VoidHeart.VOID_WORLD_KEY).getBlockEntity(storagePos)).storage().amount() == 0
                        && ((RavenousStorageTile) minecraft.getLevel(VoidHeart.VOID_WORLD_KEY).getBlockEntity(swapPos)).storage().amount() == WIDE_ESSENCE);
        server.runOnServer(minecraft ->
        {
            minecraft.getLevel(VoidHeart.VOID_WORLD_KEY).removeBlock(storagePos, false);
            var reserve = hoard(minecraft).reserve();
            expect(reserve.amountOf(EssenceRegistry.FIERY) == WIDE_ESSENCE && reserve.slots().size() == 1,
                    "breaking an emptied storage took " + (WIDE_ESSENCE - reserve.amountOf(EssenceRegistry.FIERY)) + " essence with it");
        });

        // The second steps on: emptying, then widened, carrying the whole share into the covenant's reserve
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            sneakClick(player(minecraft), voidLevel, swapPos);
            sneakClick(player(minecraft), voidLevel, swapPos);
            var widened = (RavenousStorageTile) voidLevel.getBlockEntity(swapPos);
            expect(!widened.emptying() && widened.widenedTo() != null, "a second sneak-click in a pocket did not widen the storage, storing");
        });
        waitFor(context, server, 100, "a widened storage should carry its essence into the covenant's reserve",
                minecraft -> covenantHoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == WIDE_ESSENCE
                        && hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == 0);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            sneakClick(player(minecraft), voidLevel, swapPos);
            var tile = (RavenousStorageTile) voidLevel.getBlockEntity(swapPos);
            expect(tile.emptying() && tile.widenedTo() != null, "a third sneak-click did not set the widened storage emptying");
            sneakClick(player(minecraft), voidLevel, swapPos);
            expect(!tile.emptying() && tile.widenedTo() == null, "a fourth sneak-click did not keep the storage for the player again, storing");
        });
        waitFor(context, server, 100, "a storage kept again should carry its essence back into the player's reserve",
                minecraft -> hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == WIDE_ESSENCE);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            sneakClick(player(minecraft), voidLevel, swapPos);
            sneakClick(player(minecraft), voidLevel, swapPos);
        });
        waitFor(context, server, 100, "a storage widened again should carry its essence into the covenant's reserve",
                minecraft -> covenantHoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == WIDE_ESSENCE);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            voidLevel.removeBlock(swapPos, false);
            expect(covenantHoard(minecraft).reserve().slots().isEmpty(), "a broken widened storage stayed a vessel of the covenant's reserve");
        });
        checkEmptiesIntoGreatStorage(context, server, storagePos, swapPos);
        server.runCommand("execute in minecraft:overworld run tp @a " + (FOLD.getX() + 0.5) + " " + FLAT_FEET + " " + (FOLD.getZ() - 2.5));
        context.waitTicks(20);
    }

    /**
     * A Great Ravenous Storage whole in the pocket joins the reserve as one vessel. A full storage set emptying hands it its whole share and is broken
     * away with nothing, nothing lost, so it is swapped for the larger one. Widened, the cube carries its share into the covenant's reserve and shows
     * the sigil on all eight blocks; a block broken out carries its eighth away and leaves the other seven theirs.
     */
    private static void checkEmptiesIntoGreatStorage(ClientGameTestContext context, TestServerContext server, BlockPos cubePos, BlockPos storagePos)
    {
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            voidLevel.setBlockAndUpdate(storagePos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            var held = new EssenceStorage(EssenceRegistry.FIERY, RavenousStorageTile.CAPACITY);
            held.fill(EssenceRegistry.FIERY, GREAT_ESSENCE);
            ((RavenousStorageTile) voidLevel.getBlockEntity(storagePos)).restoreStorage(held);
            // Clears the pocket's growth round the cube, so its band shows in the screenshot
            for (var x = -1; x <= 4; x++)
            {
                for (var z = -1; z <= 4; z++)
                {
                    for (var y = 0; y <= 2; y++)
                    {
                        var around = cubePos.offset(x, y, z);
                        if (!around.equals(storagePos) && !voidLevel.getBlockState(around).isAir() && !voidLevel.getBlockState(around).isCollisionShapeFullBlock(voidLevel, around))
                            voidLevel.removeBlock(around, false);
                    }
                }
            }
            var block = VoidHeartBlocks.GREAT_RAVENOUS_STORAGE;
            for (var part : GreatStorageLayout.Part.CORNERS)
            {
                var pos = cubePos.offset(part.dx(), part.dy(), part.dz());
                voidLevel.setBlockAndUpdate(pos, block.defaultBlockState());
                block.setPlacedBy(voidLevel, pos, block.defaultBlockState(), null, new ItemStack(block));
            }
            expect(voidLevel.getBlockEntity(cubePos) instanceof GreatRavenousStorageTile cube && cube.isStore(),
                    "the eight Great Ravenous Storage blocks did not join into a cube");
        });
        waitFor(context, server, 100, "the storage and the cube did not both join the player's reserve",
                minecraft -> hoard(minecraft).reserve().slots().size() == 2 && hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == GREAT_ESSENCE
                        && greatCube(minecraft, cubePos).isVessel());
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var cube = greatCube(minecraft, cubePos);
            expect(!cube.linkable() && cube.spaceFor(EssenceRegistry.FIERY) == 0, "a cube in the reserve still takes essence from relays");
            sneakClick(player(minecraft), voidLevel, storagePos);
            var storage = (RavenousStorageTile) voidLevel.getBlockEntity(storagePos);
            expect(storage.emptying() && storage.widenedTo() == null, "a sneak-click did not set the storage emptying, kept for the player");
        });
        waitFor(context, server, 60, "an emptying storage did not hand its share to the cube in the reserve",
                minecraft -> ((RavenousStorageTile) minecraft.getLevel(VoidHeart.VOID_WORLD_KEY).getBlockEntity(storagePos)).storage().amount() == 0
                        && greatCube(minecraft, cubePos).held().amount() == GREAT_ESSENCE);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            voidLevel.removeBlock(storagePos, false);
            var reserve = hoard(minecraft).reserve();
            expect(reserve.amountOf(EssenceRegistry.FIERY) == GREAT_ESSENCE && reserve.slots().size() == 1,
                    "breaking the emptied storage took " + (GREAT_ESSENCE - reserve.amountOf(EssenceRegistry.FIERY)) + " essence with it");

            // Two sneak-clicks on any block step the cube on to emptying, then widened, its share going to the covenant's reserve
            sneakClick(player(minecraft), voidLevel, cubePos.offset(1, 1, 0));
            expect(greatCube(minecraft, cubePos).cubeEmpties(), "a sneak-click did not set the cube emptying");
            sneakClick(player(minecraft), voidLevel, cubePos.offset(1, 1, 0));
            expect(!greatCube(minecraft, cubePos).cubeEmpties() && greatCube(minecraft, cubePos).widenedTo() != null, "a second sneak-click did not widen the cube");
        });
        waitFor(context, server, 100, "the widened cube did not carry its share into the covenant's reserve",
                minecraft -> covenantHoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == GREAT_ESSENCE
                        && hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == 0);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            for (var part : GreatStorageLayout.Part.CORNERS)
            {
                var pos = cubePos.offset(part.dx(), part.dy(), part.dz());
                expect(voidLevel.getBlockState(pos).getValue(CovenantLook.COVENANT), "the widened cube's " + part + " block does not show the sigil");
            }
        });
        // From the south-east, inside the pocket, the sigil turned onto the cube's east and south sides
        server.runCommand("execute in " + VoidHeart.VOID_WORLD_KEY.identifier() + " run tp @a "
                + aimedPose(cubePos.getX() + 3.6, cubePos.getY() - 0.4, cubePos.getZ() + 3.6, cubePos.getX() + 2, cubePos.getY() + 0.1, cubePos.getZ() + 2));
        server.runOnServer(minecraft ->
        {
            player(minecraft).getAbilities().flying = true;
            player(minecraft).onUpdateAbilities();
        });
        context.waitTicks(10);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("great-storage-covenant-sigil");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft ->
        {
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            var reserve = covenantHoard(minecraft).reserve();

            // A block broken out carries its eighth, the other seven keep theirs loose, and the reserve lets the cube go
            var upper = cubePos.offset(1, 1, 1);
            var broken = (GreatRavenousStorageTile) voidLevel.getBlockEntity(upper);
            voidLevel.removeBlock(upper, false);
            expect(broken.share().amount() == GREAT_ESSENCE / 8, "the broken block carries " + broken.share().amount() + ", expected an eighth");
            long left = 0;
            for (var part : GreatStorageLayout.Part.CORNERS)
            {
                if (voidLevel.getBlockEntity(cubePos.offset(part.dx(), part.dy(), part.dz())) instanceof GreatRavenousStorageTile tile)
                    left += tile.share().amount();
            }
            expect(left == GREAT_ESSENCE - GREAT_ESSENCE / 8, "the seven blocks left keep " + left + " essence");
            expect(reserve.slots().isEmpty() && reserve.amountOf(EssenceRegistry.FIERY) == 0, "the broken cube stayed in the covenant's reserve");
            expect(!voidLevel.getBlockState(cubePos).getValue(CovenantLook.COVENANT), "a block left loose by the broken cube still shows the sigil");
            for (var part : GreatStorageLayout.Part.CORNERS)
                voidLevel.removeBlock(cubePos.offset(part.dx(), part.dy(), part.dz()), false);
        });
    }

    private static GreatRavenousStorageTile greatCube(MinecraftServer minecraft, BlockPos cubePos)
    {
        return (GreatRavenousStorageTile) minecraft.getLevel(VoidHeart.VOID_WORLD_KEY).getBlockEntity(cubePos);
    }

    /** Fiery the storage swapped for a Great Ravenous Storage holds, an even number of eighths. */
    private static final int GREAT_ESSENCE = 24_000;

    /** Periods of a mate's moves laid in the covenant's log, more than a page. */
    private static final int LOG_PERIODS = 40;

    /**
     * The covenant's hoard seen from a Fold has a log tab. It holds the newest page first and asks for older ones as the reader scrolls, shows the
     * Void Pearl the player never researched as a veiled plate the server never names, and takes in a move made while it is open.
     */
    private static void checkCovenantLog(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var key = HoardKey.covenant(covenantId(minecraft));
            long now = System.currentTimeMillis();
            for (int period = 1; period <= LOG_PERIODS; period++)
            {
                long at = now - period * HoardLedger.PERIOD;
                HoardLogs.clock = () -> at;
                HoardLogs.item(minecraft, key, MATE, HoardLedger.Kind.PUT, DIRT, period);
            }
            HoardLogs.clock = () -> now - (LOG_PERIODS + 1) * HoardLedger.PERIOD;
            HoardLogs.item(minecraft, key, MATE, HoardLedger.Kind.CRAFTED, ItemVariant.of(VoidHeartItems.VOID_PEARL), 2);
            HoardLogs.clock = System::currentTimeMillis;
            player(minecraft).teleportTo(FOLD.getX() + 0.5, FLAT_FEET, FOLD.getZ() - 2.5);
            // Widened, the Fold opens onto the covenant's hoard; it is kept again once the veiled plate is checked
            sneakClick(player(minecraft), minecraft.overworld(), FOLD);
            HoardMenu.open(player(minecraft), key, FOLD);
        });
        waitForClient(context, 40, "the covenant's hoard screen shows no log tab",
                minecraft -> minecraft.gui.screen() instanceof HoardScreen screen && screen.logTabShown());
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).showLog());
        waitForClient(context, 40, "the log holds no page", minecraft -> ((HoardScreen) minecraft.gui.screen()).logHeld() >= HoardLogSession.PAGE);
        expectClient(context, "the log held more than its first page before the reader scrolled",
                minecraft -> ((HoardScreen) minecraft.gui.screen()).logHeld() == HoardLogSession.PAGE);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("hoard-covenant-log");
        context.getInput().pressKey(InputConstants.KEY_F1);

        // Scrolled down, it asks for older events until it holds them all, the veiled pearl last
        for (int page = 0; page < LOG_PERIODS / HoardLogSession.PAGE + 2; page++)
        {
            context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).scrollLogToEnd());
            context.waitTicks(4);
        }
        // Earlier checks left moves of their own in it too
        expectClient(context, "scrolling down did not bring every older event",
                minecraft -> ((HoardScreen) minecraft.gui.screen()).logHeld() > LOG_PERIODS && !((HoardScreen) minecraft.gui.screen()).getMenu().isLogMore());
        var pearl = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).getMenu().getLogEvents().getLast().lines().getFirst());
        expect(pearl.veiled() && pearl.count() == 2 && pearl.kind() == HoardLedger.Kind.CRAFTED,
                "the Void Pearl the player never researched should come veiled, came " + pearl);
        context.takeScreenshot("hoard-covenant-log-end");

        // A move while it is open shows at the top
        server.runOnServer(minecraft -> HoardLogs.item(minecraft, HoardKey.covenant(covenantId(minecraft)), player(minecraft).getUUID(), HoardLedger.Kind.TOOK,
                COBBLE, 7));
        waitForClient(context, 40, "a move made while the log was open did not show", minecraft ->
        {
            var events = ((HoardScreen) minecraft.gui.screen()).getMenu().getLogEvents();
            return !events.isEmpty() && events.getFirst().lines().stream().anyMatch(line -> line.kind() == HoardLedger.Kind.TOOK && line.count() == 7);
        });
        // Back on the hoard, so the next Fold opened does not open on its log
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).showWorks(false));
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    /**
     * A Fold kept for its placer shows the covenant's hoard under the player's own, each band under its eyebrow: a plate of the covenant's band gives
     * from the covenant's hoard alone, and what the cursor carries goes back into the band it is clicked over. The tab last shown opens the next Fold.
     */
    private static void checkBothHoards(ClientGameTestContext context, TestServerContext server)
    {
        long ownBefore = server.computeOnServer(minecraft -> hoard(minecraft).count(DIAMOND));
        server.runOnServer(minecraft -> HoardMenu.open(player(minecraft), player(minecraft).getUUID(), FOLD));
        waitForClient(context, 40, "a Fold onto the player's own hoard did not show the covenant's below it", minecraft -> minecraft.gui.screen() instanceof HoardScreen screen
                && screen.getMenu().section(HoardPayloads.PERSONAL).isShown() && screen.getMenu().section(HoardPayloads.COVENANT).isShown()
                && screen.shownPlates(HoardPayloads.COVENANT).stream().anyMatch(entry -> entry.variant().equals(DIAMOND)));
        expectClient(context, "the Fold onto the player's own hoard did not open onto it",
                minecraft -> ((HoardScreen) minecraft.gui.screen()).getMenu().openedSection() == HoardPayloads.PERSONAL);
        waitForClient(context, 40, "the covenant's log tab did not show on a Fold onto the player's own hoard",
                minecraft -> ((HoardScreen) minecraft.gui.screen()).logTabShown());
        context.getInput().setCursorPos(2, 2);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("hoard-both-hoards");
        context.getInput().pressKey(InputConstants.KEY_F1);

        var plate = context.computeOnClient(minecraft ->
        {
            var screen = (HoardScreen) minecraft.gui.screen();
            var plates = screen.shownPlates(HoardPayloads.COVENANT);
            int index = 0;
            while (!plates.get(index).variant().equals(DIAMOND))
                index++;
            int columns = screen.plateGrid()[0];
            return screen.plateCenter(HoardPayloads.COVENANT, index % columns, index / columns);
        });
        click(context, plate);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var carried = player(minecraft).containerMenu.getCarried();
            expect(carried.is(Items.DIAMOND) && carried.getCount() == COVENANT_DIAMONDS, "the covenant's diamond plate gave " + carried);
            expect(covenantHoard(minecraft).count(DIAMOND) == 0, "the covenant's hoard still holds " + covenantHoard(minecraft).count(DIAMOND) + " diamonds");
            expect(hoard(minecraft).count(DIAMOND) == ownBefore, "taking from the covenant's band drew on the player's own hoard");
        });
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).releaseHold());
        waitForClient(context, 20, "the covenant's band never showed its eyebrow",
                minecraft -> ((HoardScreen) minecraft.gui.screen()).getMenu().section(HoardPayloads.COVENANT).isShown());
        click(context, context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).eyebrowCenter(HoardPayloads.COVENANT)));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).containerMenu.getCarried().isEmpty(), "the diamonds did not leave the cursor");
            expect(covenantHoard(minecraft).count(DIAMOND) == COVENANT_DIAMONDS, "the covenant's eyebrow put back " + covenantHoard(minecraft).count(DIAMOND));
            expect(hoard(minecraft).count(DIAMOND) == ownBefore, "putting over the covenant's band went into the player's own hoard");
        });

        // The log, chosen, opens the next Fold; the hoard, chosen again, does too
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).showLog());
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
        server.runOnServer(minecraft -> HoardMenu.open(player(minecraft), player(minecraft).getUUID(), FOLD));
        waitForClient(context, 40, "the Fold did not open on the log last shown", minecraft -> minecraft.gui.screen() instanceof HoardScreen screen && screen.logShown());
        context.runOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).showWorks(false));
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
        server.runOnServer(minecraft -> HoardMenu.open(player(minecraft), player(minecraft).getUUID(), FOLD));
        waitForClient(context, 40, "the Fold did not open", minecraft -> minecraft.gui.screen() instanceof HoardScreen screen && screen.logTabShown());
        expectClient(context, "the Fold opened on the log though the hoard was last shown", minecraft -> !((HoardScreen) minecraft.gui.screen()).logShown());
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    /** Void Pearls the player never researched, laid in the covenant's hoard. */
    private static final int VEILED_PEARLS = 3;

    /**
     * In the covenant's hoard, what no recipe the player researched makes is gathered into one blank plate that never names it, and a take asked
     * for it by name is refused.
     */
    private static void checkCovenantVeiled(ClientGameTestContext context, TestServerContext server)
    {
        var pearl = ItemVariant.of(VoidHeartItems.VOID_PEARL);
        server.runOnServer(minecraft ->
        {
            covenantHoard(minecraft).insert(pearl, VEILED_PEARLS);
            HoardMenu.open(player(minecraft), HoardKey.covenant(covenantId(minecraft)), FOLD);
        });
        waitForClient(context, 40, "the covenant's hoard showed no veiled plate", minecraft -> minecraft.gui.screen() instanceof HoardScreen screen
                && screen.getMenu().getEntries().stream().anyMatch(entry -> entry.variant().isBlank() && entry.count() >= VEILED_PEARLS));
        expectClient(context, "the covenant's hoard named the Void Pearl the player never researched",
                minecraft -> ((HoardScreen) minecraft.gui.screen()).getMenu().getEntries().stream().noneMatch(entry -> entry.variant().equals(pearl)));
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("hoard-covenant-veiled");
        context.getInput().pressKey(InputConstants.KEY_F1);

        // A take asked by name, as a client that guessed it would, is refused
        context.runOnClient(minecraft -> ClientPlayNetworking.send(new HoardPayloads.Take(minecraft.player.containerMenu.containerId, HoardPayloads.COVENANT, pearl, HoardPayloads.Grab.BAG)));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(covenantHoard(minecraft).count(pearl) == VEILED_PEARLS, "a take by name drew a Void Pearl the player never researched");
            expect(player(minecraft).getInventory().countItem(VoidHeartItems.VOID_PEARL) == 0, "the player was handed a Void Pearl they never researched");
            covenantHoard(minecraft).extract(pearl, VEILED_PEARLS);
        });

        // Kept for its placer again, the Fold no longer opens onto the covenant's hoard, and the screen open on it closes
        server.runOnServer(minecraft -> sneakClick(player(minecraft), minecraft.overworld(), FOLD));
        waitForClient(context, 40, "the covenant's hoard stayed open on a Fold kept for its placer again", minecraft -> !(minecraft.gui.screen() instanceof HoardScreen));
        context.waitTicks(3);
    }

    private static void checkOverCapacity(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var before = hoard(minecraft).total();
            minecraft.getLevel(VoidHeart.VOID_WORLD_KEY).removeBlock(pocketCoffer(minecraft), false);
            var hoard = hoard(minecraft);
            expect(hoard.capacity() == 0, "a broken coffer left " + hoard.capacity() + " room");
            expect(hoard.total() == before, "breaking the coffer lost " + (before - hoard.total()) + " items");
            expect(hoard.insert(DIRT, 1) == 0, "a hoard over its room took more");
        });
    }

    private static final BlockPos WEST_FOLD  = FOLD.offset(-8, 0, 4);
    private static final BlockPos WEST_FOLD2 = FOLD.offset(-8, 0, 6);
    private static final BlockPos EAST_FOLD  = FOLD.offset(8, 0, 4);

    /**
     * In one transaction, a Fold can't take what another Fold on the same field already promised, while a Fold on a field of its own still moves. Energy
     * delivered ahead to one Fold alone is never reserved by another: two Folds on one field, each with its own, both move.
     */
    private static void checkFoldsShareOnlyTheirField(ClientGameTestContext context, TestServerContext server)
    {
        var folds = List.of(WEST_FOLD, WEST_FOLD2, EAST_FOLD);
        server.runOnServer(minecraft ->
        {
            for (var pos : folds)
            {
                minecraft.overworld().setBlockAndUpdate(pos, HoardContent.FOLD.defaultBlockState());
                ((FoldTile) minecraft.overworld().getBlockEntity(pos)).setOwner(player(minecraft).getUUID());
            }
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var before = hoard(minecraft).count(DIRT);
            var original = VoidEnergy.provider();
            // Two fields, each paying for a single item, and energy waiting for each west Fold alone
            long[] fields = { HoardBalance.FOLD_COST_PER_ITEM, HoardBalance.FOLD_COST_PER_ITEM };
            long[] ready = { 0, 0 };
            VoidEnergy.install(new VoidNetworkProvider()
            {
                private int field(BlockPos pos)
                {
                    return pos.equals(WEST_FOLD) || pos.equals(WEST_FOLD2) ? 0 : pos.equals(EAST_FOLD) ? 1 : -1;
                }

                private int own(BlockPos pos)
                {
                    return pos.equals(WEST_FOLD) ? 0 : pos.equals(WEST_FOLD2) ? 1 : -1;
                }

                @Override
                public long available(ServerLevel at, BlockPos pos)
                {
                    return field(pos) < 0 ? original.available(at, pos) : exclusive(at, pos) + fields[field(pos)];
                }

                @Override
                public long exclusive(ServerLevel at, BlockPos pos)
                {
                    return field(pos) < 0 ? original.exclusive(at, pos) : own(pos) < 0 ? 0 : ready[own(pos)];
                }

                @Override
                public long draw(ServerLevel at, BlockPos pos, long amount)
                {
                    if (field(pos) < 0)
                        return original.draw(at, pos, amount);
                    var taken = 0L;
                    if (own(pos) >= 0)
                    {
                        taken = Math.min(amount, ready[own(pos)]);
                        ready[own(pos)] -= taken;
                    }
                    var shared = Math.min(amount - taken, fields[field(pos)]);
                    fields[field(pos)] -= shared;
                    return taken + shared;
                }

                @Override
                public long offer(ServerLevel at, BlockPos pos, long amount)
                {
                    return original.offer(at, pos, amount);
                }

                @Override
                public Set<Object> drawsFrom(ServerLevel at, BlockPos pos)
                {
                    return field(pos) < 0 ? original.drawsFrom(at, pos) : Set.of("field " + field(pos));
                }
            });
            try
            {
                try (var transaction = Transaction.openOuter())
                {
                    var west = ItemStorage.SIDED.find(level, WEST_FOLD, Direction.UP).insert(DIRT, 1, transaction);
                    var west2 = ItemStorage.SIDED.find(level, WEST_FOLD2, Direction.UP).insert(DIRT, 1, transaction);
                    var east = ItemStorage.SIDED.find(level, EAST_FOLD, Direction.UP).insert(DIRT, 1, transaction);
                    expect(west == 1, "the first Fold on the west field took " + west + " dirt");
                    expect(west2 == 0, "a second Fold on the west field took " + west2 + " dirt its field had already promised");
                    expect(east == 1, "the Fold on the east field took " + east + " dirt, refused for what the west field promised");
                    transaction.commit();
                }
                expect(fields[0] == 0 && fields[1] == 0, "the fields were left with " + fields[0] + " and " + fields[1] + " after paying one item each");
                expect(hoard(minecraft).count(DIRT) == before + 2, "the hoard gained " + (hoard(minecraft).count(DIRT) - before) + " dirt, expected 2");

                // Nothing left to route on the west field, but a toll waiting for each west Fold alone
                ready[0] = HoardBalance.FOLD_COST_PER_ITEM;
                ready[1] = HoardBalance.FOLD_COST_PER_ITEM;
                try (var transaction = Transaction.openOuter())
                {
                    var west = ItemStorage.SIDED.find(level, WEST_FOLD, Direction.UP).insert(DIRT, 1, transaction);
                    var west2 = ItemStorage.SIDED.find(level, WEST_FOLD2, Direction.UP).insert(DIRT, 1, transaction);
                    expect(west == 1 && west2 == 1, "with a toll waiting for each, the west Folds took " + west + " and " + west2 + " dirt");
                    transaction.commit();
                }
                expect(ready[0] == 0 && ready[1] == 0, "the west Folds left " + ready[0] + " and " + ready[1] + " of their own tolls");
                expect(hoard(minecraft).count(DIRT) == before + 4, "the hoard gained " + (hoard(minecraft).count(DIRT) - before) + " dirt, expected 4");
            }
            finally
            {
                VoidEnergy.install(original);
            }
            for (var pos : folds)
                level.removeBlock(pos, false);
        });
    }

    /**
     * Empties a hopper before taking it away, so it drops nothing a later hopper would pick up.
     */
    private static void removeHopper(ServerLevel level, BlockPos pos)
    {
        ((HopperBlockEntity) level.getBlockEntity(pos)).clearContent();
        level.removeBlock(pos, false);
    }

    private static FoldTile fold(ServerLevel level)
    {
        return (FoldTile) level.getBlockEntity(FOLD);
    }
}
