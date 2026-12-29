package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.client.screen.GraftingBenchScreen;
import net.voxelindustry.voidheart.client.screen.HerbalScreen;
import net.voxelindustry.voidheart.common.content.essence.EssenceReceivers;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchMenu;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchTile;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A garden of five ripe strains slips Teeming into a sport of one, once its planter has studied Sport and never before. Cut, the
 * bench and the Herbal tell that it hides a gene they have no name for, and once two carriers grafted show it, its name. Grown, a strain showing it reaches
 * further, ripens in half the steps and pours twice the essence, and in a pocket it does none of that.
 */
public class GlebeTeemingClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final BlockPos SPORTING = new BlockPos(0, CELL, 0);
    private static final BlockPos BENCH    = new BlockPos(2, CELL, -8);
    private static final BlockPos PLAIN    = new BlockPos(40, CELL, 0);
    private static final BlockPos TEEMS    = new BlockPos(46, CELL, 0);

    /** Heavy enough that what Teeming weighs tells. */
    private static final Genome POURING = Genome.pure(CARPET, RUNNER, LIGHT, ESSENCE, NOURISHING, OVERGROWS, FIXED);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                context.waitTicks(5);
                var carrier = garden(context, server);
                told(context, server, carrier);
                bench(context, server, carrier);
                gift(context, server);
                pocket(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
                restoreClient(context, server, saved);
            }
        }
    }

    /** Sows the garden, a clump at a time, and gives the first strain sprung in it that hides Teeming, as the sickle cut it. */
    private static Genome garden(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 8.5, CELL + 6, -6.5);
        context.waitTicks(10);
        server.runCommand("fill -4 " + GROUND + " -4 24 " + GROUND + " 4 grass_block");
        for (int i = 0; i < GlebeBalance.GARDEN_STRAINS; i++)
            sow(server, i);
        expect(throwSports(server, 80) == null, "a garden whose planter never studied Sport slipped Teeming into a sport");
        server.runCommand("execute as @a run voidheart research grant voidheart:sport");
        context.waitTicks(5);
        var carrier = throwSports(server, 400);
        expect(carrier != null, "four hundred sports in a garden of five strains never hid Teeming");
        expect(carrier.expressed(Locus.STEADINESS) != TEEMING, "a sport of chance came to show Teeming: " + carrier);

        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
            useOn(player(minecraft), SPORTING);
        });
        context.waitTicks(2);
        var cut = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(SPORTING).inflate(3)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(GlebeContent.SCION)).map(ScionItem::genome).toList());
        expect(cut.equals(List.of(carrier)), "the odd plant gave " + cut + " rather than " + carrier);
        server.runCommand("kill @e[type=item]");
        return carrier;
    }

    /** One strain of the garden, a full ripe clump whatever would feed it. */
    private static void sow(TestServerContext server, int strain)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            // Told apart by how they meet rivals, all of them fed by the sun
            var rivalry = List.of(YIELDS, HOLDS, SYMBIONT, OVERGROWS, YIELDS).get(strain);
            state.plant(level, Genome.pure(CARPET, SESSILE, LIGHT, strain == 4 ? GLOW : NOTHING, rivalry, FIXED), new BlockPos(strain * 5, CELL, 0), player(minecraft).getUUID());
            state.grow(level, 200);
        });
    }

    /** Throws this many sports at one cell of the garden, stopping at the first that hides Teeming, or null. */
    private static Genome throwSports(TestServerContext server, int times)
    {
        for (int i = 0; i < times; i++)
        {
            server.runCommand("execute positioned " + SPORTING.getX() + " " + SPORTING.getY() + " " + SPORTING.getZ() + " run voidheart glebe sport");
            var sprung = server.computeOnServer(minecraft -> at(minecraft.overworld(), SPORTING).genome());
            if (sprung.hidden(Locus.STEADINESS) == TEEMING)
                return sprung;
        }
        return null;
    }

    /** What the Herbal tells of a carrier once it is planted: that it hides one gene more than it has names for. */
    private static void told(ClientGameTestContext context, TestServerContext server, Genome carrier)
    {
        server.runOnServer(minecraft -> Herbals.planted(player(minecraft), carrier, null));
        waitForClient(context, 40, "the planted carrier wasn't written", minecraft -> ClientHerbal.get().grown().containsKey(carrier));
        expectClient(context, "the Herbal doesn't tell that a carrier hides something", minecraft -> ClientHerbal.get().hidden(carrier, Locus.STEADINESS, false).sure());
        expectClient(context, "Teeming has a name before any strain showed it", minecraft -> !ClientHerbal.named(TEEMING) && !ClientHerbal.get().met().containsKey(TEEMING));
        expectClient(context, "the genes' page has no place for what a carrier hides", minecraft -> ClientHerbal.genes(Locus.STEADINESS).equals(List.of(DRIFTING, WILD, FIXED, TEEMING)));

        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
        click(context, herbal(context, screen -> screen.strainMiddle(carrier)));
        context.waitTicks(2);
        context.takeScreenshot("teeming-herbal-carrier");
        click(context, herbal(context, screen -> screen.tabMiddle(true)));
        click(context, herbal(context, screen -> screen.geneMiddle(TEEMING)));
        context.waitTicks(2);
        context.takeScreenshot("teeming-herbal-unnamed");
        click(context, herbal(context, screen -> screen.tabMiddle(false)));
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        context.waitTicks(3);
    }

    private static void bench(ClientGameTestContext context, TestServerContext server, Genome carrier)
    {
        server.runCommand("setblock " + BENCH.getX() + " " + BENCH.getY() + " " + BENCH.getZ() + " voidheart:grafting_bench");
        tp(server, BENCH.getX() + 0.5, CELL, BENCH.getZ() - 2.5);
        server.runOnServer(minecraft ->
        {
            tile(minecraft).setItem(GraftingBenchTile.MOTHER, ScionItem.of(carrier));
            tile(minecraft).setItem(GraftingBenchTile.FATHER, ScionItem.of(carrier));
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player(minecraft), BENCH);
        });
        waitForClient(context, 100, "the bench's screen never opened", minecraft -> minecraft.gui.screen() instanceof GraftingBenchScreen);
        context.waitTicks(5);
        context.takeScreenshot("teeming-bench-unnamed");
        // Over the mother's Steadiness, the last of her genes
        hover(context, context.computeOnClient(minecraft -> new int[] { (minecraft.getWindow().getGuiScaledWidth() - GraftingBenchMenu.PANEL_W) / 2 + GraftingBenchMenu.MOTHER_X + 10,
                (minecraft.getWindow().getGuiScaledHeight() - GraftingBenchMenu.PANEL_H) / 2 + 115 }));
        context.takeScreenshot("teeming-bench-told");
        press(context, "Graft");
        waitFor(context, server, 80 * GlebeBalance.GRAFT_TICKS, "eighty grafts of two carriers never showed Teeming", minecraft ->
        {
            var tile = tile(minecraft);
            tile.receive(EssenceRegistry.OFFERING, tile.spaceFor(EssenceRegistry.OFFERING));
            for (int slot = GraftingBenchTile.OUTPUT; slot < GraftingBenchTile.OUTPUT + GraftingBenchTile.OUTPUTS; slot++)
            {
                var child = tile.getItem(slot);
                if (child.isEmpty())
                    continue;
                if (ScionItem.genome(child).expressed(Locus.STEADINESS) == TEEMING)
                {
                    tile.setItem(GraftingBenchTile.FATHER, child.copyWithCount(1));
                    return true;
                }
                tile.setItem(slot, ItemStack.EMPTY);
            }
            return false;
        });
        waitForClient(context, 40, "a strain that shows it didn't name Teeming", minecraft -> ClientHerbal.named(TEEMING));
        context.waitTicks(3);
        context.takeScreenshot("teeming-bench-named");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
        click(context, herbal(context, screen -> screen.tabMiddle(true)));
        click(context, herbal(context, screen -> screen.geneMiddle(TEEMING)));
        context.waitTicks(2);
        context.takeScreenshot("teeming-herbal-named");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        context.waitTicks(3);
    }

    /** One cell each of a strain and of the same showing Teeming, hemmed in by stone, each with a storage to pour into. */
    private static void gift(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 43.5, CELL + 4, -5.5);
        context.waitTicks(10);
        server.runCommand("fill 34 " + GROUND + " -4 52 " + GROUND + " 4 stone");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var pos : List.of(PLAIN, TEEMS))
            {
                level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
                level.setBlockAndUpdate(pos.east(), net.voxelindustry.voidheart.common.setup.VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
                // No cell it spreads to comes to stand beside the storage and pour as well
                for (var beside : List.of(pos.east(2), pos.east().north(), pos.east().south(), pos.east().above()))
                    level.setBlockAndUpdate(beside, Blocks.GLASS.defaultBlockState());
            }
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            var plain = state.plant(level, POURING, PLAIN, player(minecraft).getUUID());
            var teems = state.plant(level, POURING.bent(TEEMING), TEEMS, player(minecraft).getUUID());
            int less = state.glebe().lineage(plain.lineage()).reach();
            int more = state.glebe().lineage(teems.lineage()).reach();
            expect(more >= 2 * less, "a strain showing Teeming reaches " + more + " cells and one that doesn't " + less);

            state.grow(level, GlebeBalance.RIPE_STEPS / 2);
            expect(stage(level, TEEMS) == Glebe.Stage.RIPE && stage(level, PLAIN) != Glebe.Stage.RIPE, "in half the steps the Teeming cell was "
                    + stage(level, TEEMS) + " and the plain one " + stage(level, PLAIN));
            state.grow(level, GlebeBalance.RIPE_STEPS);
            int plainBefore = fiery(level, PLAIN);
            int teemsBefore = fiery(level, TEEMS);
            state.grow(level, 20);
            int plainPoured = fiery(level, PLAIN) - plainBefore;
            int teemsPoured = fiery(level, TEEMS) - teemsBefore;
            expect(plainPoured == 20 * GlebeBalance.ESSENCE_PER_STEP && teemsPoured == 2 * plainPoured, "ripe for twenty steps the plain cell poured "
                    + plainPoured + " and the Teeming one " + teemsPoured);
        });
    }

    /** The same strain in a pocket, which reaches no further and ripens no sooner than it would without. */
    private static void pocket(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("voidheart pocket create @a");
        context.waitTicks(10);
        var heart = server.computeOnServer(minecraft -> VoidPocketState.getVoidPocketState(pocketLevel(minecraft)).getHeartData(player(minecraft).getUUID()).pocketPos());
        var cell = heart.offset(3, 2, 3);
        server.runCommand("execute in voidheart:void run tp @a " + (heart.getX() + 0.5) + " " + (heart.getY() + 3) + " " + (heart.getZ() + 0.5));
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var level = pocketLevel(minecraft);
            level.setBlockAndUpdate(cell.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            for (int up = 0; up < 3; up++)
                level.setBlockAndUpdate(cell.above(up), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(cell.east(), Blocks.GLOWSTONE.defaultBlockState());
        });
        waitFor(context, server, 200, "the pocket plot was never lit", minecraft -> pocketLevel(minecraft).getRawBrightness(cell, 0) >= 9);
        server.runOnServer(minecraft ->
        {
            var level = pocketLevel(minecraft);
            var state = GlebeState.get(level);
            var planting = state.plant(level, POURING.bent(TEEMING), cell, player(minecraft).getUUID());
            int reach = state.glebe().lineage(planting.lineage()).reach();
            expect(reach == POURING.bent(DRIFTING).reach(), "in a pocket a strain showing Teeming reaches " + reach + " cells");
            state.grow(level, GlebeBalance.RIPE_STEPS / 2);
            int age = state.glebe().cell(cell.asLong()).age();
            expect(age == GlebeBalance.RIPE_STEPS / 2, "in a pocket the Teeming cell came to age " + age + " in " + GlebeBalance.RIPE_STEPS / 2 + " steps");
        });
    }

    private static int fiery(ServerLevel level, BlockPos cell)
    {
        return EssenceReceivers.at(level, cell.east()).amountOf(EssenceRegistry.FIERY);
    }

    private static Glebe.Stage stage(ServerLevel level, BlockPos pos)
    {
        return GlebeState.get(level).glebe().cell(pos.asLong()).stage();
    }

    private static Glebe.Planting at(ServerLevel level, BlockPos pos)
    {
        var glebe = GlebeState.get(level).glebe();
        return glebe.planting(glebe.cell(pos.asLong()).planting());
    }

    private static ServerLevel pocketLevel(MinecraftServer minecraft)
    {
        return minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
    }

    private static GraftingBenchTile tile(MinecraftServer minecraft)
    {
        return (GraftingBenchTile) minecraft.overworld().getBlockEntity(BENCH);
    }

    private static int[] herbal(ClientGameTestContext context, Function<HerbalScreen, int[]> place)
    {
        return context.computeOnClient(minecraft -> place.apply((HerbalScreen) minecraft.gui.screen()));
    }

    private static void press(ClientGameTestContext context, String text)
    {
        click(context, context.computeOnClient(minecraft ->
        {
            var widget = minecraft.gui.screen().children().stream().filter(child -> child instanceof AbstractWidget button && button.getMessage().getString().equals(text))
                    .map(child -> (AbstractWidget) child).findFirst().orElseThrow(() -> new AssertionError("no plate reads " + text));
            return new int[] { widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2 };
        }));
    }
}
