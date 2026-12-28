package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.VoidWeedBlock;
import net.voxelindustry.voidheart.common.content.glebe.WeedSprouting;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a glebe owes its planter's covenant, and the weed a pylon's field raises. Two mates' strains share their border and raise a hedge cross on it, and
 * contest it once one leaves. A Trellis serves its setter alone until they widen it by sneaking with an empty hand, then their mates' glebes too, and stays
 * widened through a reload. A pylon with nothing to give raises no charged weed; supplied, it raises one at a time, which the sickle cuts for a strain
 * feeding on void energy, and another comes up with time.
 */
public class GlebeSidesClientTest implements FabricClientGameTest
{
    private static final int  CELL = FLAT_FEET;
    private static final UUID MATE = new UUID(3, 4);

    private static final Genome WEAK   = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    private static final Genome STRONG = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.GLOW, Allele.INERT, Allele.OVERGROWS, Allele.FIXED);

    private static final BlockPos TRELLIS = new BlockPos(0, CELL, 0);

    private static final BlockPos WELL  = new BlockPos(40, CELL, 40);
    private static final BlockPos PYLON = new BlockPos(52, CELL, 40);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                context.waitTicks(5);
                chargedWeeds(context, world);
                mates(context, server);
                trellis(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            expect(server.computeOnServer(minecraft -> covenant(minecraft).equals(GlebeState.get(minecraft.overworld()).trellisWidenedTo(TRELLIS))
                    && minecraft.overworld().getBlockState(TRELLIS).getValue(CovenantLook.COVENANT)), "the Trellis was no longer widened after reopening");
        }
    }

    private static void chargedWeeds(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        tpFlying(server, PYLON.getX() + 0.5, CELL + 8, PYLON.getZ() - 10.5);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(PYLON, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
            level.setBlockAndUpdate(PYLON.above(), VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        });
        waitFor(context, server, 200, "the pylon never had a field", minecraft -> !VoidGrid.pylonsCovering(minecraft.overworld(), PYLON.offset(3, 0, 0)).isEmpty());
        context.waitTicks(40);
        sprout(server);
        expect(weeds(server).isEmpty(), "a pylon with nothing to give raised a weed at " + weeds(server));

        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState()));
        waitFor(context, server, 200, "no charged weed came up under a supplied pylon", minecraft -> WeedSprouting.sproutCharged(minecraft.overworld(), PYLON));
        sprout(server);
        var weeds = weeds(server);
        expect(weeds.size() == 1, "one pylon raised " + weeds.size() + " charged weeds");
        var weed = weeds.getFirst();
        expect(server.computeOnServer(minecraft -> !VoidGrid.pylonsCovering(minecraft.overworld(), weed).isEmpty()), "the charged weed stands out of the field, at " + weed);

        // A plain weed beside it, to tell them apart by
        server.runCommand("setblock " + (weed.getX() + 1) + " " + weed.getY() + " " + weed.getZ() + " voidheart:void_weed");
        hideGui(context, true);
        aimFrom(context, server, weed.getX() + 1, CELL, weed.getZ() - 1.6, weed.getX() + 1, CELL + 0.4, weed.getZ() + 0.5);
        waitForClient(context, 100, "the weeds to reach the client", minecraft -> minecraft.level.getBlockState(weed).is(GlebeContent.VOID_WEED)
                && minecraft.level.getBlockState(weed.east()).is(GlebeContent.VOID_WEED));
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
        context.takeScreenshot("glebe-charged-weed");
        hideGui(context, false);

        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
            useOn(player(minecraft), weed);
        });
        context.waitTicks(2);
        var cut = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(weed).inflate(4),
                item -> item.getItem().is(GlebeContent.SCION)).stream().map(item -> ScionItem.genome(item.getItem())).toList());
        expect(cut.size() == 1 && cut.getFirst().expressed(Locus.FEED) == Allele.VOID && cut.getFirst().hidden(Locus.FEED) == Allele.VOID,
                "the charged weed gave " + cut + " rather than a strain feeding on void energy");

        // With nobody calling for it, another comes up
        tpFlying(server, PYLON.getX() + 0.5, CELL + 8, PYLON.getZ() - 10.5);
        waitFor(context, server, 8 * 1200, "no charged weed came up on the server's clock", minecraft -> !weeds(minecraft).isEmpty());
        server.runCommand("setblock " + WELL.getX() + " " + WELL.getY() + " " + WELL.getZ() + " air");
        server.runCommand("kill @e[type=item]");
    }

    private static void mates(ClientGameTestContext context, TestServerContext server)
    {
        // Strangers first: the stronger strain takes from the weaker
        int alone = bed(context, server, false);
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(), "no covenant was founded");
        });
        int shared = bed(context, server, true);
        expect(shared > alone + 5, "a mate's stronger strain left " + shared + " cells, a stranger's " + alone);
        server.runCommand("execute as @p run voidheart glebe hedge");
        expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().hedges().size()) == 1, "two mates' strains raised no hedge cross");

        // Parted, they contest the border they rested along
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            expect(Covenants.get(minecraft).change(book -> book.eject(self, MATE)).done(), "the mate could not be sent away");
        });
        server.runCommand("execute as @p run voidheart glebe grow 1800");
        context.waitTicks(2);
        int parted = held(server);
        expect(parted < shared - 5, "after parting the weaker strain still held " + parted + " cells of " + shared);
        System.out.println("[GlebeSides] the weaker strain held " + alone + " beside a stranger's, " + shared + " beside a mate's, " + parted + " after parting");
    }

    /** A bed of soil between planks, a weak strain of the player's at one end and a strong one of the mate's at the other, grown 600 steps. Returns what the weak one holds. */
    private static int bed(ClientGameTestContext context, TestServerContext server, boolean allied)
    {
        floor(context, server);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            expect(state.glebe().isEmpty(), "the last bed left a glebe behind");
            expect(Covenants.allied(minecraft, player(minecraft).getUUID(), MATE) == allied, "the two are allied: " + !allied);
            state.plant(level, WEAK, new BlockPos(-4, CELL, 0), player(minecraft).getUUID());
            state.plant(level, STRONG, new BlockPos(4, CELL, 0), MATE);
        });
        server.runCommand("execute as @p run voidheart glebe grow 1800");
        context.waitTicks(2);
        return held(server);
    }

    private static void floor(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, CELL + 6, -8.5);
        context.waitTicks(5);
        server.runCommand("fill -10 " + CELL + " -8 10 " + (CELL + 6) + " 8 air");
        server.runCommand("fill -10 " + (CELL - 1) + " -8 10 " + (CELL - 1) + " 8 oak_planks");
        server.runCommand("fill -5 " + (CELL - 1) + " -2 5 " + (CELL - 1) + " 2 grass_block");
        context.waitTicks(2);
    }

    /** How many cells of the bed the player's strains hold. */
    private static int held(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> cells(minecraft, player(minecraft).getUUID(), false));
    }

    private static int cells(MinecraftServer minecraft, UUID owner, boolean onPlanks)
    {
        var level = minecraft.overworld();
        var state = GlebeState.get(level);
        int cells = 0;
        for (var pos : BlockPos.betweenClosed(-10, CELL, -8, 10, CELL, 8))
        {
            int lineage = state.glebe().lineageAt(pos.asLong());
            if (state.glebe().cell(pos.asLong()) != null && owner.equals(state.ownerOf(lineage)) && (!onPlanks || level.getBlockState(pos.below()).is(Blocks.OAK_PLANKS)))
                cells++;
        }
        return cells;
    }

    private static void trellis(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(), "the covenant was not founded again");
        });
        floor(context, server);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.TRELLIS));
            useOn(player, TRELLIS.below());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            expect(minecraft.overworld().getBlockState(TRELLIS).is(GlebeContent.TRELLIS), "no Trellis was set");
            GlebeState.get(minecraft.overworld()).plant(minecraft.overworld(), WEAK, new BlockPos(3, CELL, 0), MATE);
        });
        server.runCommand("execute as @p run voidheart glebe grow 600");
        context.waitTicks(2);
        int before = server.computeOnServer(minecraft -> cells(minecraft, MATE, true));
        expect(before == 0, "a mate's glebe took " + before + " planks by a Trellis kept for its setter");

        // Through the player's own hands: sneaking, a right click with an empty hand widens it, another keeps it again, and a third widens it for good
        for (var widen : List.of(true, false, true))
        {
            // Aimed high, since sneaking lowers the eyes, and the carpet round it is hit before its foot
            aimFrom(context, server, TRELLIS.getX() + 0.5, CELL, TRELLIS.getZ() - 1.8, TRELLIS.getX() + 0.5, CELL + 0.95, TRELLIS.getZ() + 0.5, 5);
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(3);
            context.getInput().releaseKey(options -> options.keyShift);
            context.waitTicks(2);
            var widened = server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).trellisWidenedTo(TRELLIS) != null
                    && minecraft.overworld().getBlockState(TRELLIS).getValue(CovenantLook.COVENANT));
            expect(widened == widen, widen ? "a sneaking right click did not widen the Trellis: " + overlay(context) : "a second one did not keep it for its setter again");
        }

        resize(context, 1280, 720, 2);
        aimFrom(context, server, TRELLIS.getX() + 1.2, CELL, TRELLIS.getZ() - 1.3, TRELLIS.getX() + 0.5, CELL + 0.5, TRELLIS.getZ() + 0.5);
        context.waitFor(minecraft -> TRELLIS.equals(JadeSeen.shown), 400);
        context.waitTicks(5);
        context.takeScreenshot("glebe-trellis-widened");

        server.runCommand("execute as @p run voidheart glebe grow 600");
        context.waitTicks(2);
        int after = server.computeOnServer(minecraft -> cells(minecraft, MATE, true));
        expect(after > 0, "a mate's glebe took no planks by a widened Trellis");
        System.out.println("[GlebeSides] a mate's glebe took " + after + " planks by the widened Trellis");
    }

    private static UUID covenant(MinecraftServer minecraft)
    {
        return Covenants.of(minecraft, player(minecraft).getUUID()).orElseThrow().id();
    }

    /** Asks for a charged weed often enough to try every pylon near. */
    private static void sprout(TestServerContext server)
    {
        for (int i = 0; i < 10; i++)
            server.runCommand("execute as @p at @s run voidheart glebe weed charged");
    }

    private static List<BlockPos> weeds(TestServerContext server)
    {
        return server.computeOnServer(GlebeSidesClientTest::weeds);
    }

    /** Every charged weed standing near the pylon. */
    private static List<BlockPos> weeds(MinecraftServer minecraft)
    {
        ServerLevel level = minecraft.overworld();
        return BlockPos.betweenClosedStream(PYLON.offset(-24, 0, -24), PYLON.offset(24, 1, 24)).filter(pos ->
        {
            var state = level.getBlockState(pos);
            return state.is(GlebeContent.VOID_WEED) && state.getValue(VoidWeedBlock.CHARGED);
        }).map(BlockPos::immutable).toList();
    }
}
