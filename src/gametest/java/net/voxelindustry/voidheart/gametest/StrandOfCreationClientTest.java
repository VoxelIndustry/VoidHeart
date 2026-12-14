package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.creation.CreationContent;
import net.voxelindustry.voidheart.common.content.creation.CreationDecay;
import net.voxelindustry.voidheart.common.content.creation.StasisBalance;
import net.voxelindustry.voidheart.common.content.creation.StasisFieldTile;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardPayloads;
import net.voxelindustry.voidheart.client.screen.HoardScreen;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Strands of creation: holding one teaches both its designs and stamps it, a spent one turns inert in the inventory, on an altar's pillar and in the
 * hoard, and a Stasis Field under a well's field takes its Stillness from the hoard's reserve, draws the hoard's strands into itself, slows their time
 * to a quarter, lends them back to the hoard's view and withdrawals, and drops them when broken.
 */
public class StrandOfCreationClientTest implements FabricClientGameTest
{
    private static final BlockPos WELL   = new BlockPos(0, FLAT_FEET - 3, 0);
    private static final BlockPos FIELD  = new BlockPos(3, FLAT_FEET, -2);
    private static final BlockPos ALTAR  = new BlockPos(0, FLAT_FEET, 10);
    private static final BlockPos PILLAR = ALTAR.offset(-1, 0, 3);

    private static final long STILLNESS_HELD = 20_000;
    private static final long FIERY_HELD     = 12_500;
    private static final BlockPos FOLD       = new BlockPos(-3, FLAT_FEET, -2);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            checkHolding(context, server);
            checkSpentInHand(context, server);
            server.runOnServer(StrandOfCreationClientTest::buildPocket);
            context.waitTicks(40);
            checkField(context, server);
            checkReserveStrip(context, server);
            checkHoardSweep(context, server);
            checkPillar(context, server);
            checkBreaking(context, server);
        }
    }

    private static long now(MinecraftServer minecraft)
    {
        return minecraft.overworld().getGameTime();
    }

    private static ItemStack strand(long decaysAt, int count)
    {
        var stack = new ItemStack(CreationContent.STRAND_OF_CREATION, count);
        stack.set(CreationContent.DECAYS_AT, decaysAt);
        return stack;
    }

    private static int carried(MinecraftServer minecraft, Item item)
    {
        var inventory = player(minecraft).getInventory();
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if (inventory.getItem(i).is(item))
                count += inventory.getItem(i).getCount();
        return count;
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    private static StasisFieldTile field(MinecraftServer minecraft)
    {
        return (StasisFieldTile) minecraft.overworld().getBlockEntity(FIELD);
    }

    private static long held(PocketHoard.Hoard hoard, Item item, boolean kept)
    {
        return (kept ? hoard.kept() : hoard.view()).entrySet().stream().filter(entry -> entry.getKey().getItem() == item)
                .mapToLong(java.util.Map.Entry::getValue).sum();
    }

    /**
     * A strand given unstamped is stamped about an hour on, and teaches both designs.
     */
    private static void checkHolding(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("clear @a");
        server.runCommand("give @a voidheart:strand_of_creation 3");
        waitFor(context, server, 60, "holding a strand taught nothing",
                minecraft -> Knowledge.of(minecraft, player(minecraft).getUUID()).knowsBlueprint(Blueprints.SIC_MUNDUS)
                        && Knowledge.of(minecraft, player(minecraft).getUUID()).knowsBlueprint(Blueprints.STASIS_FIELD));
        waitFor(context, server, 40, "the strand was never stamped", minecraft ->
        {
            var stack = player(minecraft).getInventory().getItem(0);
            var decaysAt = stack.get(CreationContent.DECAYS_AT);
            return decaysAt != null && Math.abs(decaysAt - now(minecraft) - CreationDecay.STRAND_TICKS) <= CreationDecay.STAMP_STEP + 40;
        });
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitTicks(5);
        context.takeScreenshot("strand-inventory");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
    }

    /**
     * A strand whose time ran out turns inert in the inventory.
     */
    private static void checkSpentInHand(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(1, strand(now(minecraft) - 1, 2)));
        waitFor(context, server, 60, "a spent strand stayed a strand in the inventory",
                minecraft -> carried(minecraft, CreationContent.INERT_STRAND) == 2 && carried(minecraft, CreationContent.STRAND_OF_CREATION) == 3);
    }

    /**
     * A pocket with a coffer and a Stillness storage, and a well with a Stasis Field in its field and an altar beyond it.
     */
    private static void buildPocket(MinecraftServer minecraft)
    {
        var owner = player(minecraft).getUUID();
        var pockets = VoidPocketState.getVoidPocketState(minecraft.overworld());
        ServerLevel voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
        pockets.createPocket(voidLevel, owner);
        var center = pockets.getHeartData(owner).pocketPos();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                voidLevel.setChunkForced((center.getX() >> 4) + dx, (center.getZ() >> 4) + dz, true);

        var coffer = center.offset(3, 0, -3);
        voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
        ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.MEMORIAM, BundleSize.LARGE)));

        storage(voidLevel, center.offset(-2, 0, 2), EssenceRegistry.STILLNESS, STILLNESS_HELD);
        // A Fiery storage and an empty one, so the hoard screen's reserve strip shows another essence and room attuned to none
        storage(voidLevel, center.offset(2, 0, 2), EssenceRegistry.FIERY, FIERY_HELD);
        storage(voidLevel, center.offset(0, 0, -3), EssenceRegistry.EMPTY, 0);

        var level = minecraft.overworld();
        level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(FIELD, CreationContent.STASIS_FIELD.defaultBlockState());
        field(minecraft).setOwner(owner);
        level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
        level.setBlockAndUpdate(PILLAR, VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
    }

    private static void storage(ServerLevel level, BlockPos pos, net.voxelindustry.voidheart.common.content.essence.EssenceType aspect, long amount)
    {
        var stack = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
        if (aspect != EssenceRegistry.EMPTY)
        {
            var stored = new EssenceStorage(aspect, RavenousStorageTile.CAPACITY);
            stored.fill(aspect, (int) amount);
            stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, stored);
        }
        level.setBlockAndUpdate(pos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
        VoidHeartBlocks.RAVENOUS_STORAGE.setPlacedBy(level, pos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState(), null, stack);
    }

    /**
     * Opened through a Fold, the hoard screen shows the reserve as a strip of chips under the eyebrow, one per essence and one for the room no essence
     * took, and a chip hovered names its essence and how much is held.
     */
    private static void checkReserveStrip(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(FOLD, HoardContent.FOLD.defaultBlockState());
            ((net.voxelindustry.voidheart.common.content.hoard.FoldTile) minecraft.overworld().getBlockEntity(FOLD)).setOwner(player(minecraft).getUUID());
            player(minecraft).teleportTo(FOLD.getX() + 0.5, FLAT_FEET, FOLD.getZ() + 2.5);
            net.voxelindustry.voidheart.common.content.hoard.HoardMenu.open(player(minecraft), player(minecraft).getUUID(), FOLD);
        });
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen, 60);
        context.waitTicks(10);
        int chips = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).chipCount(HoardPayloads.PERSONAL));
        var reserve = server.computeOnServer(minecraft -> hoard(minecraft).reserve().amounts() + " free " + hoard(minecraft).reserve().freeCapacity());
        expect(chips == 3, "the reserve strip shows " + chips + " chips for " + reserve);
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(2 * scale, 2 * scale);
        context.waitTicks(4);
        context.takeScreenshot("hoard-reserve-strip");
        var chip = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).chipCenter(HoardPayloads.PERSONAL, 0));
        context.getInput().setCursorPos(chip[0] * scale, chip[1] * scale);
        context.waitTicks(4);
        context.takeScreenshot("hoard-reserve-chip-tooltip");
        var free = context.computeOnClient(minecraft -> ((HoardScreen) minecraft.gui.screen()).chipCenter(HoardPayloads.PERSONAL, 2));
        context.getInput().setCursorPos(free[0] * scale, free[1] * scale);
        context.waitTicks(4);
        context.takeScreenshot("hoard-reserve-free-tooltip");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
    }

    /**
     * Five strands put in the hoard move into the field once it works, paid from the hoard's Stillness; the hoard still shows them and gives them
     * back from the field; and in the field a strand's stamp moves on by three quarters of the time that passes.
     */
    private static void checkField(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 80, "the hoard's reserve never took the storage's Stillness",
                minecraft -> hoard(minecraft).reserve().amountOf(EssenceRegistry.STILLNESS) == STILLNESS_HELD);
        long[] stamp = new long[1];
        server.runOnServer(minecraft ->
        {
            stamp[0] = CreationDecay.stamp(now(minecraft), CreationDecay.STRAND_TICKS);
            var inserted = hoard(minecraft).insert(ItemVariant.of(strand(stamp[0], 1)), 5);
            expect(inserted == 5, "the hoard took " + inserted + " strands");
        });
        waitFor(context, server, 80, () -> "the field never drew the hoard's strands: it holds "
                        + server.computeOnServer(minecraft -> field(minecraft).count()),
                minecraft -> field(minecraft).count() == 5 && field(minecraft).isWorking());
        server.runOnServer(minecraft ->
        {
            var hoard = hoard(minecraft);
            expect(held(hoard, CreationContent.STRAND_OF_CREATION, true) == 0, "the hoard still keeps strands itself");
            expect(held(hoard, CreationContent.STRAND_OF_CREATION, false) == 5, "the hoard shows " + held(hoard, CreationContent.STRAND_OF_CREATION, false));
            expect(hoard.reserve().amountOf(EssenceRegistry.STILLNESS) < STILLNESS_HELD, "the field paid no Stillness from the reserve");
            var variant = hoard.view().keySet().stream().filter(key -> key.getItem() == CreationContent.STRAND_OF_CREATION).findFirst().orElseThrow();
            long taken = hoard.extract(variant, 2);
            expect(taken == 2, "the hoard gave " + taken + " of the field's strands");
            expect(field(minecraft).count() == 3, "the field holds " + field(minecraft).count() + " after the hoard gave two");
        });

        long[] before = new long[2];
        server.runOnServer(minecraft ->
        {
            before[0] = now(minecraft);
            before[1] = field(minecraft).held().getFirst().get(CreationContent.DECAYS_AT);
        });
        context.waitTicks(StasisBalance.PERIOD * 10);
        server.runOnServer(minecraft ->
        {
            long passed = now(minecraft) - before[0];
            long moved = field(minecraft).held().getFirst().get(CreationContent.DECAYS_AT) - before[1];
            long periods = moved / (StasisBalance.PERIOD - StasisBalance.PERIOD / CreationDecay.STASIS_SLOWING);
            expect(moved > 0 && moved % (StasisBalance.PERIOD - StasisBalance.PERIOD / CreationDecay.STASIS_SLOWING) == 0,
                    "the stamp moved by " + moved);
            expect(Math.abs(periods * StasisBalance.PERIOD - passed) <= StasisBalance.PERIOD, "the stamp moved " + periods + " periods in " + passed + " ticks");
        });

        server.runCommand("gamemode spectator @a");
        aimFrom(context, server, FIELD.getX() + 2.5, FLAT_FEET + 1.6, FIELD.getZ() + 2.5, FIELD.getX() + 0.5, FLAT_FEET + 0.5, FIELD.getZ() + 0.5, 20);
        context.takeScreenshot("stasis-field-working");
        server.runCommand("gamemode creative @a");
    }

    /**
     * Strands put in the hoard just before their time runs out end up inert in the hoard: turned there by the sweep, or drawn into the field first,
     * slowed, and given back to the hoard once spent.
     */
    private static void checkHoardSweep(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var hoard = hoard(minecraft);
            hoard.insert(ItemVariant.of(strand(now(minecraft) + 30, 1)), 4);
        });
        waitFor(context, server, 260, () -> "a spent strand stayed a strand in the hoard: "
                        + server.computeOnServer(minecraft -> held(hoard(minecraft), CreationContent.INERT_STRAND, true)),
                minecraft -> held(hoard(minecraft), CreationContent.INERT_STRAND, true) == 4);
    }

    /**
     * A spent strand laid on an idle altar's pillar turns inert there.
     */
    private static void checkPillar(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> ((VoidPillarTile) minecraft.overworld().getBlockEntity(PILLAR)).setStack(strand(now(minecraft) - 1, 1)));
        waitFor(context, server, 60, "a spent strand stayed a strand on the pillar",
                minecraft -> ((VoidPillarTile) minecraft.overworld().getBlockEntity(PILLAR)).getStack().is(CreationContent.INERT_STRAND));
    }

    /**
     * Broken, the field drops what it holds and lends nothing to the hoard any more.
     */
    private static void checkBreaking(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(FIELD, true));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(FIELD).inflate(2)).stream()
                    .filter(item -> item.getItem().is(CreationContent.STRAND_OF_CREATION)).mapToInt(item -> item.getItem().getCount()).sum();
            expect(dropped == 3, "the broken field dropped " + dropped + " strands");
            var block = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(FIELD).inflate(2)).stream()
                    .anyMatch(item -> item.getItem().is(CreationContent.STASIS_FIELD.asItem()));
            expect(block, "the broken field dropped no block");
            expect(held(hoard(minecraft), CreationContent.STRAND_OF_CREATION, false) == 0, "the hoard still shows the broken field's strands");
        });
    }
}
