package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.energy.distil.DistilContent;
import net.voxelindustry.voidheart.common.energy.distil.PitHeadTile;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Essence strains lining a Distilling Pit's shaft feed the band they grow in with its input, never its output: a Light-fed creeper, which makes Fiery,
 * on the Suffering band's wall fills that band's input, and the same strain on the Fiery band's wall, which distils from Stillness, gives it nothing.
 */
public class GlebePitLiningClientTest implements FabricClientGameTest
{
    /** The shaft's centre at the curb's height, the pit standing as a tower of stone three bands deep. */
    private static final BlockPos CENTRE   = new BlockPos(8, FLAT_FEET + 8, 20);
    private static final BlockPos HEAD     = CENTRE.west(2);
    /** In the shaft against the east wall: the Fiery band's upper layer, then the Suffering band's. */
    private static final BlockPos IN_FIERY     = CENTRE.offset(1, -3, 0);
    private static final BlockPos IN_SUFFERING = CENTRE.offset(1, -5, 0);

    private static final Genome FIERY_CREEPER = Genome.pure(Allele.CREEPER, Allele.SESSILE, Allele.LIGHT, Allele.ESSENCE, Allele.INERT, Allele.YIELDS, Allele.FIXED);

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
                tpFlying(server, CENTRE.getX() + 0.5, CENTRE.getY() + 3, CENTRE.getZ() - 4.5);
                context.waitTicks(10);
                server.runOnServer(GlebePitLiningClientTest::build);
                waitFor(context, server, 200, "the pit never formed three bands deep", minecraft -> head(minecraft).formed() && head(minecraft).depth() == 3);

                server.runOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    var owner = player(minecraft).getUUID();
                    GlebeState.get(level).plant(level, FIERY_CREEPER, IN_FIERY, owner);
                    GlebeState.get(level).plant(level, FIERY_CREEPER, IN_SUFFERING, owner);
                });
                context.waitTicks(5);
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().size()) == 2,
                        "the creepers didn't take on the shaft's walls");
                server.runCommand("voidheart glebe grow " + (GlebeBalance.RIPE_STEPS + 10));
                context.waitTicks(10);

                int suffering = server.computeOnServer(minecraft -> head(minecraft).input(2));
                int fiery = server.computeOnServer(minecraft -> head(minecraft).input(1));
                System.out.println("[GlebePitLining] Suffering band input " + suffering + ", Fiery band input " + fiery);
                expect(suffering > 0, "the Fiery strain lining the Suffering band fed it nothing");
                expect(fiery == 0, "the Fiery band, which distils from Stillness, took " + fiery + " from a Fiery strain");

                hideGui(context, true);
                aimFrom(context, server, CENTRE.getX() + 0.5, CENTRE.getY() + 2, CENTRE.getZ() - 0.5, IN_SUFFERING.getX() + 0.5, IN_SUFFERING.getY() + 0.5,
                        IN_SUFFERING.getZ() + 0.5);
                context.takeScreenshot("glebe-pit-lining");
                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static PitHeadTile head(MinecraftServer minecraft)
    {
        return (PitHeadTile) minecraft.overworld().getBlockEntity(HEAD);
    }

    private static void build(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var stone = Blocks.STONE.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
            {
                boolean ring = Math.max(Math.abs(dx), Math.abs(dz)) == 2;
                level.setBlockAndUpdate(CENTRE.offset(dx, 0, dz), ring ? DistilContent.PIT_CURB.defaultBlockState() : Blocks.AIR.defaultBlockState());
                for (int dy = -1; dy >= -6; dy--)
                    level.setBlockAndUpdate(CENTRE.offset(dx, dy, dz), ring ? stone : Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(CENTRE.offset(dx, -7, dz), stone);
            }
        level.setBlockAndUpdate(HEAD, DistilContent.PIT_HEAD.defaultBlockState());
        ((PitHeadTile) level.getBlockEntity(HEAD)).setOwner(player(minecraft).getUUID());
    }
}
