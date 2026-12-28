package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Two strains of one planter growing side by side raise a hedge cross on their border, one at a time, which nothing grows over and which outlasts a reload
 * with the cross it carries. The sickle cuts it for a scion of that cross and its ground grows over again; broken by hand it is lost. A stalk gives way
 * only at its foot with nothing of it standing over it, and two planters' strains raise none. A Trellis set where two strains meet has their crosses come up
 * beside it, and Jade says so.
 */
public class GlebeHedgeClientTest implements FabricClientGameTest
{
    private static final int CELL = FLAT_FEET;

    private static final Genome LIT     = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.THORNED, Allele.YIELDS, Allele.FIXED);
    private static final Genome WATERED = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.WATER, Allele.GLOW, Allele.SNARING, Allele.HOLDS, Allele.FIXED);
    private static final Genome STALKS  = Genome.pure(Allele.STALK, Allele.RUNNER, Allele.LIGHT, Allele.SAP, Allele.INERT, Allele.YIELDS, Allele.FIXED);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        Glebe.Hedge standing;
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

                bed(context, server, WATERED, true);
                server.runCommand("execute as @p run voidheart glebe hedge");
                context.waitTicks(2);
                standing = only(server);
                var at = BlockPos.of(standing.position());
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(at).is(GlebeContent.HEDGE_CROSS)), "no hedge cross stands at " + at);
                for (var locus : Locus.values())
                {
                    var genes = List.of(standing.genome().expressed(locus), standing.genome().hidden(locus));
                    expect(genes.contains(LIT.expressed(locus)) && genes.contains(WATERED.expressed(locus)), "it isn't a cross of both at " + locus + ": " + genes);
                }

                // A second waits on the first, and the glebes grow round it
                server.runCommand("execute as @p run voidheart glebe hedge");
                server.runCommand("execute as @p run voidheart glebe grow 60");
                context.waitTicks(2);
                expect(only(server).equals(standing), "another hedge cross came up beside a standing one, or it went");
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(at).is(GlebeContent.HEDGE_CROSS)), "a glebe grew over the hedge cross");

                hideGui(context, true);
                waitForClient(context, 100, "the hedge cross to reach the client", minecraft -> minecraft.level.getBlockState(at).is(GlebeContent.HEDGE_CROSS));
                world.getConnection().waitForChunksRender();
                resize(context, 1280, 720, 2);
                aimFrom(context, server, at.getX() - 0.6, CELL, at.getZ() - 1.4, at.getX() + 0.5, CELL + 0.5, at.getZ() + 0.5);
                context.takeScreenshot("glebe-hedge-near");
                server.runCommand("gamemode spectator @a");
                aimFrom(context, server, at.getX() - 0.5, CELL - 0.8, at.getZ() - 0.7, at.getX() + 0.5, CELL + 0.5, at.getZ() + 0.5);
                context.takeScreenshot("glebe-hedge-side");
                server.runCommand("gamemode creative @a");
                aimFrom(context, server, at.getX() + 0.5, CELL + 1.5, at.getZ() - 4.5, at.getX() + 0.5, CELL, at.getZ() + 0.5);
                context.takeScreenshot("glebe-hedge-border");
                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                expect(only(server).equals(standing), "the hedge cross came back as " + only(server) + " rather than " + standing);
                var at = BlockPos.of(standing.position());

                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
                    useOn(player, at);
                });
                context.waitTicks(2);
                var cut = server.computeOnServer(GlebeHedgeClientTest::scions);
                expect(cut.equals(List.of(standing.genome())), "the sickle cut " + cut + " from a cross of " + standing.genome());
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(at).isAir() && hedges(minecraft).isEmpty()), "the cut hedge cross stayed");
                server.runCommand("kill @e[type=item]");
                server.runCommand("execute as @p run voidheart glebe grow 300");
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> GlebeContent.isCell(minecraft.overworld().getBlockState(at))), "nothing grew back where it was cut");

                // Broken by hand it is lost, and another may come up
                server.runCommand("execute as @p run voidheart glebe hedge");
                var broken = BlockPos.of(only(server).position());
                server.runCommand("execute as @p run gamemode survival");
                server.runOnServer(minecraft ->
                {
                    player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player(minecraft).gameMode.destroyBlock(broken);
                });
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> hedges(minecraft).isEmpty() && scions(minecraft).isEmpty()), "a hedge cross broken by hand was kept or gave a scion");
                server.runCommand("execute as @p run gamemode creative");

                // A stalk gives way only where nothing of it stands over the place
                bed(context, server, STALKS, true);
                expect(server.computeOnServer(minecraft -> BlockPos.betweenClosedStream(-6, CELL + 1, -3, 6, CELL + 1, 3)
                        .anyMatch(pos -> minecraft.overworld().getBlockState(pos).getBlock() instanceof GlebeStalkBlock)), "no stalk rose over its foot");
                for (int i = 0; i < 12; i++)
                {
                    server.runCommand("execute as @p run voidheart glebe hedge");
                    var up = BlockPos.of(only(server).position());
                    expect(server.computeOnServer(minecraft -> up.getY() == CELL && minecraft.overworld().getBlockState(up).is(GlebeContent.HEDGE_CROSS)
                            && minecraft.overworld().getBlockState(up.above()).isAir()), "a hedge cross stands under a stalk or off the ground at " + up);
                    server.runCommand("setblock " + up.getX() + " " + up.getY() + " " + up.getZ() + " air");
                    expect(server.computeOnServer(minecraft -> hedges(minecraft).isEmpty()), "one taken by a command is still remembered");
                    server.runCommand("execute as @p run voidheart glebe grow 180");
                }

                bed(context, server, WATERED, false);
                server.runCommand("execute as @p run voidheart glebe hedge");
                expect(server.computeOnServer(minecraft -> hedges(minecraft).isEmpty()), "two planters' strains raised a hedge cross");
                trained(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** A Trellis set on the border of two strains: each cross raised comes up within a block of it, wherever else they border. */
    private static void trained(ClientGameTestContext context, TestServerContext server)
    {
        bed(context, server, WATERED, true);
        var trellis = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var glebe = GlebeState.get(level).glebe();
            // The middle row's border, whose other rows would each do for a cross left to itself
            for (int x = -4; x < 4; x++)
            {
                var pos = new BlockPos(x, CELL, 0);
                int here = glebe.lineageAt(pos.asLong()), beside = glebe.lineageAt(pos.east().asLong());
                if (glebe.cell(pos.asLong()) == null || glebe.cell(pos.east().asLong()) == null || here == beside)
                    continue;
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.TRELLIS));
                useOn(player(minecraft), pos.below());
                expect(level.getBlockState(pos).is(GlebeContent.TRELLIS), "no Trellis was set at " + pos);
                return pos;
            }
            throw new AssertionError("the strains never met in the middle row");
        });
        server.runCommand("execute as @p run voidheart glebe grow 60");
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).trainsAt(minecraft.overworld(), trellis)), "a Trellis both strains stand beside trains nothing");

        JadeSeen.cellData = null;
        aimFrom(context, server, trellis.getX() + 0.5, CELL, trellis.getZ() - 1.8, trellis.getX() + 0.5, CELL + 0.95, trellis.getZ() + 0.5, 5);
        context.waitFor(minecraft -> JadeSeen.cellData != null && JadeSeen.cellData.getBooleanOr("trains", false), 400);
        context.waitTicks(5);
        context.takeScreenshot("glebe-hedge-trellis-jade");

        for (int i = 0; i < 8; i++)
        {
            server.runCommand("execute as @p run voidheart glebe hedge");
            var up = BlockPos.of(only(server).position());
            expect(up.getY() == CELL && Math.abs(up.getX() - trellis.getX()) <= 1 && Math.abs(up.getZ() - trellis.getZ()) <= 1, "a cross trained to " + trellis + " came up at " + up);
            if (i == 0)
            {
                waitForClient(context, 100, "the trained cross to reach the client", minecraft -> minecraft.level.getBlockState(up).is(GlebeContent.HEDGE_CROSS));
                hideGui(context, true);
                aimFrom(context, server, trellis.getX() + 0.5, CELL + 1, trellis.getZ() - 2.6, trellis.getX() + 0.5, CELL + 0.2, trellis.getZ() + 0.5);
                context.takeScreenshot("glebe-hedge-trellis");
                hideGui(context, false);
            }
            server.runCommand("setblock " + up.getX() + " " + up.getY() + " " + up.getZ() + " air");
            server.runCommand("execute as @p run voidheart glebe grow 180");
        }
    }

    /** A soil bed between planks with a trough of water along its far end, a lit strain planted at one end and the other at the other, grown until they meet ripe. */
    private static void bed(ClientGameTestContext context, TestServerContext server, Genome other, boolean onePlanter)
    {
        tpFlying(server, 0.5, CELL + 6, -8.5);
        context.waitTicks(5);
        server.runCommand("fill -10 " + CELL + " -8 10 " + (CELL + 6) + " 8 air");
        server.runCommand("fill -10 " + (CELL - 1) + " -8 10 " + (CELL - 1) + " 8 oak_planks");
        server.runCommand("fill -5 " + (CELL - 1) + " -2 5 " + (CELL - 1) + " 2 grass_block");
        server.runCommand("fill 6 " + (CELL - 1) + " -2 6 " + (CELL - 1) + " 2 water");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            expect(state.glebe().isEmpty(), "the last bed left a glebe behind");
            var planter = player(minecraft).getUUID();
            state.plant(level, LIT, new BlockPos(-4, CELL, 0), planter);
            state.plant(level, other, new BlockPos(4, CELL, 0), onePlanter ? planter : new java.util.UUID(1, 2));
        });
        server.runCommand("execute as @p run voidheart glebe grow 1200");
        context.waitTicks(2);
    }

    private static Glebe.Hedge only(TestServerContext server)
    {
        var hedges = server.computeOnServer(GlebeHedgeClientTest::hedges);
        expect(hedges.size() == 1, "expected one hedge cross, found " + hedges);
        return hedges.getFirst();
    }

    private static List<Glebe.Hedge> hedges(MinecraftServer minecraft)
    {
        return GlebeState.get(minecraft.overworld()).glebe().hedges();
    }

    private static List<Genome> scions(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(-12, CELL - 2, -12, 12, CELL + 8, 12), item -> item.getItem().is(GlebeContent.SCION))
                .stream().map(item -> ScionItem.genome(item.getItem())).toList();
    }
}
