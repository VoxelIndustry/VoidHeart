package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.locale.Language;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.FruitTaste;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFruitItem;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeYields;
import net.voxelindustry.voidheart.common.curse.Corruption;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Nourishing strain's fruit: picked from a ripe cell it keeps its taste, where a plain strain's has none. Eaten, it halves how fast corruption climbs,
 * and fruit grown on seep also takes some off at once. Plain fruit does neither.
 */
public class GlebeFruitClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final BlockPos NOURISHING = new BlockPos(-40, CELL, 20);
    private static final BlockPos PLAIN      = new BlockPos(-36, CELL, 20);

    private static final Genome NOURISHING_STRAIN = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.NOURISHING, Allele.YIELDS, Allele.FIXED);
    private static final Genome PLAIN_STRAIN      = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    private static final Genome SEEP_STRAIN       = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.SEEP, Allele.FRUIT, Allele.NOURISHING, Allele.YIELDS, Allele.FIXED);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode survival @a");
                tpFlying(server, -37.5, CELL + 4, 15.5);
                context.waitTicks(10);
                server.runCommand("fill -44 " + GROUND + " 16 -32 " + GROUND + " 24 grass_block");
                server.runCommand("fill -44 " + CELL + " 16 -32 " + (CELL + 4) + " 24 air");
                server.runOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    var owner = player(minecraft).getUUID();
                    GlebeState.get(level).plant(level, NOURISHING_STRAIN, NOURISHING, owner);
                    GlebeState.get(level).plant(level, PLAIN_STRAIN, PLAIN, owner);
                });
                server.runCommand("voidheart glebe grow 30");
                context.waitTicks(10);

                hideGui(context, true);
                aimFrom(context, server, -37.5, CELL + 3, 16.5, -38.5, CELL, 20.5);
                context.takeScreenshot("glebe-fruit-ripe");
                hideGui(context, false);

                var picked = server.computeOnServer(minecraft -> GlebeYields.reapFruit(minecraft.overworld(), NOURISHING));
                var plain = server.computeOnServer(minecraft -> GlebeYields.reapFruit(minecraft.overworld(), PLAIN));
                expect(picked.size() == 1 && picked.getFirst().get(GlebeContent.FRUIT_TASTE) == FruitTaste.STILL,
                        "the Nourishing strain's fruit was picked as " + picked + " with taste " + (picked.isEmpty() ? null : picked.getFirst().get(GlebeContent.FRUIT_TASTE)));
                expect(plain.size() == 1 && plain.getFirst().get(GlebeContent.FRUIT_TASTE) == null, "a plain strain's fruit has a taste: " + plain);
                var drawn = GlebeFruitItem.of(SEEP_STRAIN);
                expect(drawn.get(GlebeContent.FRUIT_TASTE) == FruitTaste.DRAWN, "fruit of a Nourishing strain grown on seep isn't drawn");
                expect(context.computeOnClient(minecraft -> Language.getInstance().has("voidheart.glebe_fruit.still.lore") && Language.getInstance().has("voidheart.glebe_fruit.drawn.lore")),
                        "a fruit's lore line has no text");

                int bare = riseAfterEating(server, plain.getFirst(), 50);
                expect(bare == 60, "after plain fruit a rise of 10 from 50 should reach 60, it reached " + bare);
                int steadied = riseAfterEating(server, picked.getFirst(), 50);
                expect(steadied == 55, "after Nourishing fruit a rise of 10 from 50 should reach 55, it reached " + steadied);

                int left = server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    Corruption.set(player, 50);
                    drawn.copy().finishUsingItem(player.level(), player);
                    return Corruption.get(player);
                });
                expect(left < 50, "fruit grown on seep took no corruption off: " + left);
                System.out.println("[GlebeFruit] plain " + bare + ", steadied " + steadied + ", seep fruit left " + left);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    /** Eats the fruit with corruption at a level, then raises it by 10 as the void would, returning where it lands. */
    private static int riseAfterEating(TestServerContext server, ItemStack fruit, int from)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getFoodData().setFoodLevel(10);
            Corruption.set(player, from);
            fruit.copy().finishUsingItem(player.level(), player);
            Corruption.set(player, from);
            Corruption.raise(player, 10);
            return Corruption.get(player);
        });
    }
}
