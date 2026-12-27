package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.altar.ring.AccretionRingBlock;
import net.voxelindustry.voidheart.common.content.altar.ring.RingContent;
import net.voxelindustry.voidheart.common.content.altar.ring.RingLayout;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Accretion Ring forms over an altar from three to eight blocks up and serves the nearest altar under it alone. A rite under one waits without void
 * energy, and with it draws its ingredients and essence in about three times as fast. The rite is timed under a ring and bare, on the same stores.
 */
public class AccretionRingClientTest implements FabricClientGameTest
{
    private static final int      FEET  = -60;
    private static final BlockPos ALTAR = new BlockPos(0, FEET, 80);
    private static final BlockPos WELL  = ALTAR.offset(0, 0, 6);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));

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
                Knowledge.lockOf(minecraft.registryAccess(), id("altar/void_armor")).ifPresent(knowledge(minecraft)::grant);
                essenceForAltar(level, ALTAR, EssenceRegistry.FIERY);
            });
            context.waitTicks(50);

            int bare = checkBareRite(context, server);
            checkHints(context, server);
            checkFormsAndParts(context, server);
            checkNearestAltarOnly(context, server);
            checkWaitsForPower(context, server);
            checkFasterOnPower(context, server, bare);
            checkBreakingDropsAndParts(context, server);

            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static int checkBareRite(ClientGameTestContext context, TestServerContext server)
    {
        return timeRite(context, server, false);
    }

    /**
     * @return ticks from the end of the warming, which a ring leaves as it is, to the end of the rite
     */
    private static int timeRite(ClientGameTestContext context, TestServerContext server, boolean pictures)
    {
        server.runOnServer(AccretionRingClientTest::startFrame);
        waitFor(context, server, 400, "the altar never warmed", minecraft -> altar(minecraft).getWarmProgress() >= VoidAltarTile.WARMING_TIME);
        long from = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        if (pictures)
        {
            context.waitTicks(40);
            server.runCommand("tick freeze");
            look(context, server, "accretion-ring-working", 7, 2.5, 5, 3.2);
            look(context, server, "accretion-ring-working-opposite", -7, 5.5, -5, 3.2);
            look(context, server, "accretion-ring-working-under", 2.5, 0.2, 1.5, 4);
            look(context, server, "accretion-ring-working-over", 4, 8, 4, 3.5);
            server.runCommand("time set midnight");
            look(context, server, "accretion-ring-working-night", 7, 2.5, 5, 3.2);
            server.runCommand("time set noon");
            for (int step = 0; step < 4; step++)
                look(context, server, "accretion-ring-sweep-" + step, 5 + step * 0.08, 2.5, 4 + step * 0.05, 3.2);
            server.runCommand("tick unfreeze");
        }
        waitFor(context, server, 3000, "the frame never finished", minecraft -> !altar(minecraft).isCrafting());
        return server.computeOnServer(minecraft ->
        {
            expect(altar(minecraft).takeResult().is(VoidArmorContent.VOID_ARMOR), "the altar didn't make the frame");
            return (int) (minecraft.overworld().getGameTime() - from);
        });
    }

    private static void checkHints(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RingContent.ACCRETION_RING, 16));
            for (int piece = 1; piece < 6; piece++)
                place(minecraft, ALTAR, piece, 5);
        });
        context.waitTicks(10);
        look(context, server, "accretion-ring-hints", 7, 3, 6, 4);
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            clear(minecraft, 5);
        });
    }

    private static void checkFormsAndParts(ClientGameTestContext context, TestServerContext server)
    {
        for (int height : new int[]{ RingLayout.LOWEST - 1, RingLayout.HIGHEST + 1 })
        {
            server.runOnServer(minecraft -> build(minecraft, ALTAR, height));
            context.waitTicks(25);
            server.runOnServer(minecraft ->
            {
                expect(altar(minecraft).getRingHeight() == 0, "a ring formed " + height + " blocks up");
                clear(minecraft, height);
            });
        }
        for (int height : new int[]{ RingLayout.HIGHEST, RingLayout.LOWEST })
        {
            server.runOnServer(minecraft -> build(minecraft, ALTAR, height));
            waitFor(context, server, 40, "no ring formed " + height + " blocks up", minecraft -> altar(minecraft).getRingHeight() == height);
            server.runOnServer(minecraft ->
            {
                for (int piece = 1; piece <= RingLayout.PIECES; piece++)
                    expect(piece(minecraft, piece, height) == piece, "piece " + piece + " shows " + piece(minecraft, piece, height));
            });
            waitForClient(context, 40, "the client never saw the ring", minecraft ->
                    minecraft.level.getBlockEntity(ALTAR) instanceof VoidAltarTile altar && altar.getRingHeight() == height);
            look(context, server, "accretion-ring-formed-" + height, 7, height - 1, 6, height);
            server.runOnServer(minecraft ->
            {
                minecraft.overworld().removeBlock(ALTAR.offset(RingLayout.offset(1)).above(height), false);
                expect(altar(minecraft).getRingHeight() == 0, "the ring held with a block missing");
                for (int piece = 2; piece <= RingLayout.PIECES; piece++)
                    expect(piece(minecraft, piece, height) == 0, "piece " + piece + " stayed formed");
                clear(minecraft, height);
            });
        }
        look(context, server, "accretion-ring-gone", 7, 3, 6, 3);
    }

    /**
     * Of two altars under one ring, only the upper one takes it, and the lower gets it once the upper is gone.
     */
    private static void checkNearestAltarOnly(ClientGameTestContext context, TestServerContext server)
    {
        var upper = ALTAR.above(3);
        server.runOnServer(minecraft -> build(minecraft, ALTAR, 7));
        waitFor(context, server, 40, "the ring never formed 7 up", minecraft -> altar(minecraft).getRingHeight() == 7);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(upper, VoidHeartBlocks.VOID_ALTAR.defaultBlockState()));
        waitFor(context, server, 60, "the upper altar never took the ring", minecraft ->
                minecraft.overworld().getBlockEntity(upper) instanceof VoidAltarTile above && above.getRingHeight() == 4 && altar(minecraft).getRingHeight() == 0);
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).getRingHeight() == 0, "both altars work under one ring");
            minecraft.overworld().removeBlock(upper, false);
        });
        waitFor(context, server, 40, "the lower altar never got the ring back", minecraft -> altar(minecraft).getRingHeight() == 7);
        server.runOnServer(minecraft -> clear(minecraft, 7));
    }

    private static void checkWaitsForPower(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> build(minecraft, ALTAR, 4));
        waitFor(context, server, 40, "the ring never formed", minecraft -> altar(minecraft).getRingHeight() == 4);
        server.runOnServer(minecraft ->
        {
            var recipe = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/void_armor")).orElseThrow();
            expect(!altar(minecraft).canSupply(recipe), "a ring with no void energy claims it can run a rite");
            startFrame(minecraft);
        });
        context.waitTicks(100);
        // Its reason in Jade, and the block in hand and in the hotbar
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RingContent.ACCRETION_RING, 16)));
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, ALTAR.getX() + 2.5, FEET + 0.5, ALTAR.getZ() + 2, ALTAR.getX() + 0.5, FEET + 0.5, ALTAR.getZ() + 0.5, 40);
        context.takeScreenshot("accretion-ring-starved-jade");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).isRingStarved() && altar(minecraft).stall() == VoidAltarTile.Stall.POWER, "the rite doesn't say it waits on power");
            expect(altar(minecraft).getWarmProgress() == 0, "the rite went on with no void energy: " + altar(minecraft).getWarmProgress());
            expect(!lit(minecraft), "the ring is lit with no void energy");
            minecraft.overworld().removeBlock(ALTAR.offset(RingLayout.offset(1)).above(4), false);
            expect(!altar(minecraft).isRingStarved(), "the rite still waits on power with its ring gone");
            place(minecraft, ALTAR, 1, 4);
            altar(minecraft).setStack(player(minecraft), ItemStack.EMPTY);
            for (var offset : PILLARS)
                ((VoidPillarTile) minecraft.overworld().getBlockEntity(ALTAR.offset(offset))).setStack(ItemStack.EMPTY);
            minecraft.overworld().setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        });
        server.runCommand("kill @e[type=item]");
        context.waitTicks(20);
    }

    private static void checkFasterOnPower(ClientGameTestContext context, TestServerContext server, int bare)
    {
        server.runOnServer(minecraft ->
        {
            var recipe = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/void_armor")).orElseThrow();
            expect(altar(minecraft).canSupply(recipe), "a powered ring with full stores can't supply the frame");
        });
        int ringed = timeRite(context, server, true);
        System.out.println("ACCRETION RING: bare " + bare + " ticks, ringed " + ringed);
        // The waits between ingredients and routes don't shrink, so a little under three times
        expect(ringed * 2.4F < bare, "a ringed rite took " + ringed + " ticks against " + bare + " bare");
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(!lit(minecraft), "the ring stayed lit after its rite"));
    }

    private static void checkBreakingDropsAndParts(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.destroyBlock(ALTAR.offset(RingLayout.offset(3)).above(4), true, player(minecraft));
            expect(altar(minecraft).getRingHeight() == 0, "the ring held with a block broken");
            var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(ALTAR).inflate(8));
            expect(dropped.stream().anyMatch(item -> item.getItem().is(RingContent.ACCRETION_RING.asItem())), "a ring block dropped nothing");

            build(minecraft, ALTAR, 4);
        });
        waitFor(context, server, 40, "the mended ring never formed", minecraft -> altar(minecraft).getRingHeight() == 4);
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().removeBlock(ALTAR, false);
            for (int piece = 1; piece <= RingLayout.PIECES; piece++)
                expect(piece(minecraft, piece, 4) == 0, "piece " + piece + " stayed formed over no altar");
        });
        server.runCommand("kill @e[type=item]");
    }

    private static void look(ClientGameTestContext context, TestServerContext server, String name, double x, double y, double z, double at)
    {
        aimFrom(context, server, ALTAR.getX() + 0.5 + x, FEET + y, ALTAR.getZ() + 0.5 + z, ALTAR.getX() + 0.5, FEET + at, ALTAR.getZ() + 0.5, 4);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }

    private static void startFrame(MinecraftServer minecraft)
    {
        var items = new Item[]{ Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE };
        for (int index = 0; index < PILLARS.size(); index++)
            ((VoidPillarTile) minecraft.overworld().getBlockEntity(ALTAR.offset(PILLARS.get(index)))).setStack(new ItemStack(items[index]));
        altar(minecraft).setStack(player(minecraft), new ItemStack(VoidHeartItems.KERNACIAN_CORE));
        expect(altar(minecraft).isCrafting(), "the frame did not start");
    }

    private static void build(MinecraftServer minecraft, BlockPos altar, int height)
    {
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
            place(minecraft, altar, piece, height);
    }

    private static void place(MinecraftServer minecraft, BlockPos altar, int piece, int height)
    {
        minecraft.overworld().setBlockAndUpdate(altar.offset(RingLayout.offset(piece)).above(height), RingContent.ACCRETION_RING.defaultBlockState());
    }

    private static void clear(MinecraftServer minecraft, int height)
    {
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
            minecraft.overworld().removeBlock(ALTAR.offset(RingLayout.offset(piece)).above(height), false);
    }

    private static int piece(MinecraftServer minecraft, int piece, int height)
    {
        return minecraft.overworld().getBlockState(ALTAR.offset(RingLayout.offset(piece)).above(height)).getValue(AccretionRingBlock.PIECE);
    }

    private static boolean lit(MinecraftServer minecraft)
    {
        return minecraft.overworld().getBlockState(ALTAR.offset(RingLayout.offset(1)).above(4)).getValue(BlockStateProperties.LIT);
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }
}
