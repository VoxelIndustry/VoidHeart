package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.render.DirectFeedRender;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An altar drinks a rite's essence straight from a collector or a store that sees it, with no relay between: a collector of Suffering beside the
 * altar pays for a Fissure Seed, a block between them stops it, and a store seeing the altar pays for the next and takes back what a stopped rite drank.
 */
public class DirectFeedClientTest implements FabricClientGameTest
{
    private static final int      FEET    = -60;
    private static final BlockPos ALTAR   = new BlockPos(0, FEET, 80);
    private static final BlockPos SOURCE  = ALTAR.offset(-5, 0, 0);
    private static final BlockPos BETWEEN = ALTAR.offset(-4, 0, 0);
    // Seen from here, the altar lies straight behind its pillar at (-3, 0, 1)
    private static final BlockPos BEHIND_PILLAR = ALTAR.offset(-6, 0, 2);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
    private static final int DRAUGHT = 3_000;
    private static final int SPARE   = 1_000;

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
            context.getInput().pressKey(InputConstants.KEY_F1);

            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
                for (var offset : PILLARS)
                    level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
                Knowledge.lockOf(minecraft.registryAccess(), id("altar/fissure_seed")).ifPresent(knowledge(minecraft)::grant);
                var recipe = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/fissure_seed")).orElseThrow();
                expect(recipe.getAspects().getOrDefault(EssenceRegistry.SUFFERING, 0) == DRAUGHT, "the seed drinks " + recipe.getAspects());

                level.setBlockAndUpdate(SOURCE, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
                collector(minecraft).storage().attune(EssenceRegistry.SUFFERING);
                collector(minecraft).storage().fill(EssenceRegistry.SUFFERING, DRAUGHT + SPARE);
            });
            context.waitTicks(20);

            checkCollectorFeedsAltar(context, server);
            checkBlockedSightWaits(context, server);
            checkStoreFeedsAndTakesBack(context, server);
            checkStoreBehindPillarFeeds(context, server);

            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /**
     * The reported case: a collector of Suffering a few blocks from the altar, no relay anywhere, pays the whole draught.
     */
    private static void checkCollectorFeedsAltar(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var recipe = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/fissure_seed")).orElseThrow();
            expect(altar(minecraft).canSupply(recipe), "the altar does not count the collector that sees it");
            startSeed(minecraft);
        });

        waitFor(context, server, 2000, "the altar never drank from the collector", minecraft -> altar(minecraft).drinkFill() > 0.2F);
        waitForClient(context, 100, "the client draws no beam from the collector", minecraft -> DirectFeedRender.strandCount() > 0);
        aimFrom(context, server, ALTAR.getX() - 2.5, FEET + 2.2, ALTAR.getZ() + 4.5, ALTAR.getX() - 2, FEET + 0.8, ALTAR.getZ() + 0.5, 3);
        context.takeScreenshot("direct-feed-collector");
        aimFrom(context, server, ALTAR.getX() - 2.5, FEET + 2.2, ALTAR.getZ() - 3.5, ALTAR.getX() - 2, FEET + 0.8, ALTAR.getZ() + 0.5, 3);
        context.takeScreenshot("direct-feed-collector-opposite");

        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, ALTAR.getX() - 3 + step * 0.05, FEET + 1.6, ALTAR.getZ() + 2.5 + step * 0.08,
                    ALTAR.getX() - 2, FEET + 0.8, ALTAR.getZ() + 0.5, 2);
            context.takeScreenshot(TestScreenshotOptions.of("direct-feed-sweep-" + step).withSize(1280, 720));
        }
        server.runCommand("tick unfreeze");

        waitFor(context, server, 2000, "the seed never finished on the collector's essence", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).getStack().is(VoidFissureContent.FISSURE_SEED), "the altar made " + altar(minecraft).getStack());
            var left = collector(minecraft).storage().amount();
            expect(left == SPARE, "the collector holds " + left + ", expected " + SPARE);
            altar(minecraft).takeResult();
        });
        // The beam retracts once nothing flows
        waitForClient(context, 200, "the beam stayed after the rite", minecraft -> DirectFeedRender.strandCount() == 0);
    }

    /**
     * A solid block between the collector and the altar hides one from the other, so the rite waits.
     */
    private static void checkBlockedSightWaits(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(BETWEEN, Blocks.STONE.defaultBlockState());
            collector(minecraft).storage().fill(EssenceRegistry.SUFFERING, DRAUGHT);
        });
        // Long enough for the collector to look again
        context.waitTicks(60);
        server.runOnServer(DirectFeedClientTest::startSeed);
        context.waitTicks(200);
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).isCrafting(), "the rite stopped while waiting");
            expect(altar(minecraft).getDrunk().isEmpty(), "the altar drank through a stone block: " + altar(minecraft).getDrunk());
            minecraft.overworld().removeBlock(BETWEEN, false);
        });
        waitFor(context, server, 2000, "the rite did not finish once the block was gone", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).getStack().is(VoidFissureContent.FISSURE_SEED), "the altar made " + altar(minecraft).getStack());
            altar(minecraft).takeResult();
        });
    }

    /**
     * A Ravenous Storage seeing the altar pays a rite, and a stopped rite gives what it drank back to it.
     */
    private static void checkStoreFeedsAndTakesBack(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.removeBlock(SOURCE, false);
            var stored = new EssenceStorage(EssenceRegistry.SUFFERING, RavenousStorageTile.CAPACITY);
            stored.fill(EssenceRegistry.SUFFERING, RavenousStorageTile.CAPACITY);
            var stack = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
            stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, stored);
            level.setBlockAndUpdate(SOURCE, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            VoidHeartBlocks.RAVENOUS_STORAGE.setPlacedBy(level, SOURCE, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState(), null, stack);
        });
        context.waitTicks(60);
        server.runOnServer(DirectFeedClientTest::startSeed);
        waitFor(context, server, 2000, "the seed never finished on the store's essence", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).getStack().is(VoidFissureContent.FISSURE_SEED), "the altar made " + altar(minecraft).getStack());
            var left = storage(minecraft).storage().amount();
            expect(left == RavenousStorageTile.CAPACITY - DRAUGHT, "the store holds " + left + ", expected " + (RavenousStorageTile.CAPACITY - DRAUGHT));
            altar(minecraft).takeResult();
            storage(minecraft).extract(EssenceRegistry.SUFFERING, storage(minecraft).storage().amount() - DRAUGHT / 2);
            startSeed(minecraft);
        });
        waitFor(context, server, 2000, "the altar never drank the store dry", minecraft -> storage(minecraft).storage().amount() == 0);
        waitFor(context, server, 60, "the altar never said it thirsts", minecraft -> altar(minecraft).getThirst().equals(List.of(EssenceRegistry.SUFFERING)));
        server.runOnServer(minecraft -> expect(altar(minecraft).stall() == VoidAltarTile.Stall.ESSENCE, "Jade is not told the rite lacks essence: " + altar(minecraft).stall()));
        waitForClient(context, 40, "the client never learned the rite thirsts",
                minecraft -> ((VoidAltarTile) minecraft.level.getBlockEntity(ALTAR)).getThirst().equals(List.of(EssenceRegistry.SUFFERING)));
        aimFrom(context, server, ALTAR.getX() + 3.5, FEET + 1.6, ALTAR.getZ() + 2.5, ALTAR.getX() + 0.5, FEET + 1.6, ALTAR.getZ() + 0.5, 3);
        context.takeScreenshot("altar-thirst");
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.waitTicks(2);
        context.takeScreenshot("altar-thirst-hud");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft ->
        {
            altar(minecraft).setStack(player(minecraft), ItemStack.EMPTY);
            expect(altar(minecraft).getThirst().isEmpty(), "a stopped rite still thirsts");
            var back = storage(minecraft).storage().amount();
            expect(back == DRAUGHT / 2, "the store got back " + back + ", expected " + DRAUGHT / 2);
        });
        server.runCommand("kill @e[type=item]");
    }

    /**
     * A store set where one of the altar's pillars stands between them still sees the altar, since the pillar belongs to it.
     */
    private static void checkStoreBehindPillarFeeds(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.removeBlock(SOURCE, false);
            var stored = new EssenceStorage(EssenceRegistry.SUFFERING, RavenousStorageTile.CAPACITY);
            stored.fill(EssenceRegistry.SUFFERING, RavenousStorageTile.CAPACITY);
            var stack = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
            stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, stored);
            level.setBlockAndUpdate(BEHIND_PILLAR, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            VoidHeartBlocks.RAVENOUS_STORAGE.setPlacedBy(level, BEHIND_PILLAR, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState(), null, stack);
        });
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            var recipe = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/fissure_seed")).orElseThrow();
            expect(altar(minecraft).canSupply(recipe), "the altar does not count the store behind its pillar");
            startSeed(minecraft);
        });
        waitFor(context, server, 2000, "the seed never finished on the essence of the store behind the pillar", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).getStack().is(VoidFissureContent.FISSURE_SEED), "the altar made " + altar(minecraft).getStack());
            var left = ((RavenousStorageTile) minecraft.overworld().getBlockEntity(BEHIND_PILLAR)).storage().amount();
            expect(left == RavenousStorageTile.CAPACITY - DRAUGHT, "the store behind the pillar holds " + left);
            altar(minecraft).takeResult();
        });
    }

    private static void startSeed(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var items = List.of(VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
        for (int index = 0; index < PILLARS.size(); index++)
            ((VoidPillarTile) level.getBlockEntity(ALTAR.offset(PILLARS.get(index)))).setStack(new ItemStack(items.get(index)));
        altar(minecraft).setStack(player(minecraft), new ItemStack(VoidHeartBlocks.ELDRITCH_VOIDSTONE));
        expect(altar(minecraft).isCrafting(), "the seed did not start");
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }

    private static RavenousCollectorTile collector(MinecraftServer minecraft)
    {
        return (RavenousCollectorTile) minecraft.overworld().getBlockEntity(SOURCE);
    }

    private static RavenousStorageTile storage(MinecraftServer minecraft)
    {
        return (RavenousStorageTile) minecraft.overworld().getBlockEntity(SOURCE);
    }
}
