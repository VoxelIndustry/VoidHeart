package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.CradleResearch;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CradleBalance;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.storage.CellSocketTile;
import net.voxelindustry.voidheart.common.energy.storage.RubrumCellItem;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Verdant habit: a cradle on the ley with a ripe glebe round its bed grows its crystal Verdant for an owner who studied it; a Verdant pylon's field
 * feeds a Ley-fed glebe far from any line, where the same strain outside it waits; and a Verdant Rubrum Cell in a socket beside a ripe glebe fills.
 */
public class GlebeVerdantClientTest implements FabricClientGameTest
{
    private static final int      CELL       = FLAT_FEET;
    private static final BlockPos LEY_STONE  = new BlockPos(0, CELL, 0);
    private static final BlockPos CRADLE     = new BlockPos(2, CELL, 0);
    private static final BlockPos BESIDE     = CRADLE.south();
    private static final BlockPos SOCKET     = CRADLE.north();
    private static final BlockPos PYLON      = new BlockPos(60, CELL, 0);
    private static final BlockPos IN_FIELD   = PYLON.offset(3, 0, 0);
    private static final BlockPos OUTSIDE    = PYLON.offset(30, 0, 0);

    private static final Genome FRUIT_STRAIN = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    private static final Genome LEY_STRAIN   = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LEY, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule random_tick_speed 0");
                tpFlying(server, 2.5, CELL + 4, -5.5);
                context.waitTicks(10);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runOnServer(minecraft ->
                {
                    var knowledge = Knowledge.of(minecraft, player(minecraft).getUUID());
                    knowledge.grant(CradleResearch.CRYSTAL_CRADLE);
                    knowledge.grant(id("fed_growth"));
                    knowledge.grant(id("verdant_growth"));
                });
                cradleTeaches(context, server);
                seepFouls(context, server);
                pylonFeedsLey(context, server);
                cellFills(context, server);
                bundles(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void cradleTeaches(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + at(LEY_STONE) + " voidheart:creative_ley_stone");
        server.runCommand("setblock " + at(CRADLE) + " voidheart:crystal_cradle");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            GlebeState.get(level).plant(level, FRUIT_STRAIN, BESIDE, player(minecraft).getUUID());
        });
        server.runCommand("voidheart glebe grow " + (GlebeBalance.RIPE_STEPS + 2));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.AZURIUM_SHARD, 4));
            useOn(player, CRADLE);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        waitFor(context, server, 200, () -> "a cradle among a ripe glebe never grew Verdant, feed " + cradle(server).feed() + ", preview "
                                            + cradle(server).preview(), minecraft -> cradle(minecraft).feed() == CrystalHabit.VERDANT
                                                                                     && cradle(minecraft).preview() == CrystalHabit.VERDANT);
        hideGui(context, true);
        aimFrom(context, server, CRADLE.getX() + 0.5, CELL + 2.5, CRADLE.getZ() - 3.5, CRADLE.getX() + 0.5, CELL + 0.5, CRADLE.getZ() + 0.5);
        context.takeScreenshot("glebe-verdant-cradle");
        hideGui(context, false);
    }

    /**
     * A ripe Seep-fed glebe beside a growing cradle fouls its crystal instead of teaching Verdant, though the seep round the cradle is too weak to foul it
     * by itself: a faint leak over the ground feeds the strain and nothing more.
     */
    private static void seepFouls(ClientGameTestContext context, TestServerContext server)
    {
        var stone = new BlockPos(-40, CELL, 0);
        var cradle = stone.east(2);
        var beside = cradle.south();
        var leak = new net.voxelindustry.voidheart.common.energy.VoidSeep.Leak()
        {
            @Override
            public float leakAt(double x, double y, double z)
            {
                return Math.abs(x - cradle.getX()) < 6 && Math.abs(z - cradle.getZ()) < 6 ? 0.1F : 0;
            }

            @Override
            public boolean isRemoved()
            {
                return false;
            }
        };
        server.runCommand("setblock " + at(stone) + " voidheart:creative_ley_stone");
        server.runCommand("setblock " + at(cradle) + " voidheart:crystal_cradle");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            net.voxelindustry.voidheart.common.energy.VoidSeep.addLeak(level, leak);
            GlebeState.get(level).plant(level, Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.SEEP, Allele.NOTHING, Allele.INERT, Allele.YIELDS,
                    Allele.FIXED), beside, player(minecraft).getUUID());
        });
        server.runCommand("voidheart glebe grow " + (GlebeBalance.RIPE_STEPS + 2));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(net.voxelindustry.voidheart.common.energy.VoidSeep.strengthAt(minecraft.overworld(), cradle) < CradleBalance.FOUL_SEEP,
                    "the leak alone is strong enough to foul the cradle");
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.AZURIUM_SHARD, 4));
            useOn(player, cradle);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        waitFor(context, server, 200, () -> "a cradle beside a ripe Seep-fed glebe wasn't fouled, feed "
                                            + server.computeOnServer(minecraft -> ((CrystalCradleTile) minecraft.overworld().getBlockEntity(cradle)).feed()),
                minecraft -> ((CrystalCradleTile) minecraft.overworld().getBlockEntity(cradle)).feed() == CrystalHabit.FOULED);
        server.runOnServer(minecraft -> net.voxelindustry.voidheart.common.energy.VoidSeep.removeLeak(minecraft.overworld(), leak));
    }

    private static void pylonFeedsLey(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + at(PYLON) + " voidheart:azurium_pylon");
        server.runCommand("setblock " + at(PYLON.above()) + " voidheart:small_azurium_bundle[facing=up,habit=verdant]");
        tpFlying(server, PYLON.getX() + 0.5, CELL + 4, PYLON.getZ() - 5.5);
        waitFor(context, server, 200, "the Verdant pylon's field never came up", minecraft -> VoidGrid.inVerdantField(minecraft.overworld(), IN_FIELD));
        expect(!server.computeOnServer(minecraft -> VoidGrid.inVerdantField(minecraft.overworld(), OUTSIDE)), "the Verdant field reached 30 blocks out");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            GlebeState.get(level).plant(level, LEY_STRAIN, IN_FIELD, owner);
            GlebeState.get(level).plant(level, LEY_STRAIN, OUTSIDE, owner);
        });
        server.runCommand("voidheart glebe grow 6");
        context.waitTicks(5);
        int inField = server.computeOnServer(minecraft -> age(minecraft, IN_FIELD));
        int outside = server.computeOnServer(minecraft -> age(minecraft, OUTSIDE));
        expect(inField > 0, "a Ley-fed cell in the Verdant field never grew");
        expect(outside == 0, "a Ley-fed cell far from any line and field grew to age " + outside);
    }

    private static void cellFills(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 2.5, CELL + 4, -5.5);
        server.runCommand("setblock " + at(SOCKET) + " voidheart:cell_socket");
        context.waitTicks(5);
        server.runOnServer(minecraft -> socket(minecraft).setCell(CrystalBundles.withHabit(new ItemStack(RubrumContent.RUBRUM_CELL), CrystalHabit.VERDANT)));
        waitFor(context, server, 400, () -> "a Verdant cell beside a ripe glebe never filled, charge "
                                            + server.computeOnServer(minecraft -> RubrumCellItem.charge(socket(minecraft).getCell())),
                minecraft -> RubrumCellItem.charge(socket(minecraft).getCell()) > 0);
    }

    /** Verdant bundles of each size and kind beside plain ones, for a look at the habit in the world. */
    private static void bundles(ClientGameTestContext context, TestServerContext server)
    {
        var row = new BlockPos(-20, CELL, 10);
        String[] sizes = { "small", "medium", "large" };
        for (int i = 0; i < sizes.length; i++)
        {
            for (var kind : new String[] { "azurium", "rubrum" })
            {
                int z = kind.equals("azurium") ? 0 : 2;
                server.runCommand("setblock " + at(row.offset(i * 2, 0, z)) + " voidheart:" + sizes[i] + "_" + kind + "_bundle[facing=up,habit=plain]");
                server.runCommand("setblock " + at(row.offset(i * 2 + 7, 0, z)) + " voidheart:" + sizes[i] + "_" + kind + "_bundle[facing=up,habit=verdant]");
            }
        }
        tpFlying(server, row.getX() + 6.5, CELL + 3, row.getZ() - 3.5);
        context.waitTicks(10);
        hideGui(context, true);
        aimFrom(context, server, row.getX() + 6.5, CELL + 2.5, row.getZ() - 3.5, row.getX() + 6.5, CELL + 0.3, row.getZ() + 1.5);
        context.takeScreenshot("glebe-verdant-bundles");
        hideGui(context, false);
    }

    private static CrystalCradleTile cradle(MinecraftServer minecraft)
    {
        return (CrystalCradleTile) minecraft.overworld().getBlockEntity(CRADLE);
    }

    private static CrystalCradleTile cradle(TestServerContext server)
    {
        return server.computeOnServer(GlebeVerdantClientTest::cradle);
    }

    private static CellSocketTile socket(MinecraftServer minecraft)
    {
        return (CellSocketTile) minecraft.overworld().getBlockEntity(SOCKET);
    }

    private static int age(MinecraftServer minecraft, BlockPos pos)
    {
        var cell = GlebeState.get(minecraft.overworld()).glebe().cell(pos.asLong());
        return cell == null ? -1 : cell.age();
    }

    private static String at(BlockPos pos)
    {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
