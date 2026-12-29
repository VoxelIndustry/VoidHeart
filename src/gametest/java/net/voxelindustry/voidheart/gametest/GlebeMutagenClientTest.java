package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.client.screen.GraftingBenchScreen;
import net.voxelindustry.voidheart.common.content.creation.CreationContent;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Alleles;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchMenu;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchTile;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceBlock;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceContent;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceTile;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Mutagens at the Grafting Bench: before Sport its slot is shut, after it an ink sac forces Dark on a child, both genes, and is spent; a Strand of
 * Creation forces the gene chosen by real clicks on a parent's gene list. A scion burnt in a Void Furnace leaves Rogation Ash, and Sour Sap's brew is
 * loaded.
 */
public class GlebeMutagenClientTest implements FabricClientGameTest
{
    // Light parents, so nothing misses
    private static final Genome MOTHER = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, DRIFTING);
    private static final Genome FATHER = Genome.pure(CARPET, RUNNER, WATER, NOTHING, INERT, YIELDS, FIXED);

    // Too heavy for any other mutagen to be sure of it
    private static final Genome HEAVY  = Genome.pure(CANOPY, SPORE, CARRION, SAP, THORNED, OVERGROWS, WILD);

    private static final BlockPos BENCH   = new BlockPos(0, FLAT_FEET, 3);
    private static final BlockPos WELL    = new BlockPos(4, FLAT_FEET - 3, 8);
    private static final BlockPos FURNACE = new BlockPos(4, FLAT_FEET, 8);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("setblock 0 " + FLAT_FEET + " 3 voidheart:grafting_bench");
            tp(server, 0.5, FLAT_FEET, 0.5);
            server.runOnServer(minecraft ->
            {
                var tile = tile(minecraft);
                tile.setItem(GraftingBenchTile.MOTHER, ScionItem.of(MOTHER));
                tile.setItem(GraftingBenchTile.FATHER, ScionItem.of(FATHER));
            });

            // Before Sport, the menu takes no mutagen
            open(context, server);
            expect(!server.computeOnServer(minecraft -> mutagenSlotTakes(minecraft, new ItemStack(Items.INK_SAC))), "the mutagen slot took an ink sac before Sport");
            context.takeScreenshot("glebe-mutagen-unstudied");
            context.runOnClient(minecraft -> minecraft.gui.setScreen(null));

            server.runCommand("execute as @a run voidheart research grant voidheart:sport");
            waitForClient(context, 100, "the client never learned Sport", minecraft -> ResearchUnlocks.knows(GlebeContent.SPORT));
            open(context, server);
            expect(server.computeOnServer(minecraft -> mutagenSlotTakes(minecraft, new ItemStack(Items.INK_SAC))), "the mutagen slot refused an ink sac after Sport");
            expect(!server.computeOnServer(minecraft -> mutagenSlotTakes(minecraft, new ItemStack(Items.STICK))), "the mutagen slot took a stick");

            // An ink sac forces Dark, both genes, and is spent
            server.runOnServer(minecraft ->
            {
                var tile = tile(minecraft);
                tile.setItem(GraftingBenchTile.MUTAGEN, new ItemStack(Items.INK_SAC, 2));
                tile.press(player(minecraft), GraftingBenchTile.BUTTON_GRAFT);
                tile.receive(EssenceRegistry.OFFERING, GlebeBalance.GRAFT_OFFERING);
            });
            waitFor(context, server, GlebeBalance.GRAFT_TICKS + 40, "no graft came out with the ink sac", minecraft ->
                    !tile(minecraft).getItem(GraftingBenchTile.OUTPUT).isEmpty());
            server.runOnServer(minecraft ->
            {
                var tile = tile(minecraft);
                var child = ScionItem.genome(tile.getItem(GraftingBenchTile.OUTPUT));
                expect(child.expressed(Locus.FEED) == DARK && child.hidden(Locus.FEED) == DARK, "the ink sac didn't force Dark: " + child);
                expect(child.expressed(Locus.HABIT) == CARPET, "the ink sac changed more than the feed: " + child);
                expect(tile.getItem(GraftingBenchTile.MUTAGEN).getCount() == 1, "the graft didn't spend one ink sac");
                tile.press(player(minecraft), GraftingBenchTile.BUTTON_GRAFT);
                tile.setItem(GraftingBenchTile.OUTPUT, ItemStack.EMPTY);
                tile.setItem(GraftingBenchTile.MUTAGEN, new ItemStack(CreationContent.STRAND_OF_CREATION));
            });
            context.waitTicks(3);
            context.takeScreenshot("glebe-mutagen-strand-unchosen");

            // A strand forces what is chosen: a real click on the mother's Rivalry picks its first bred gene, a second steps to the next
            float[] rivalry = context.computeOnClient(minecraft ->
            {
                var screen = minecraft.gui.screen();
                float left = (screen.width - GraftingBenchMenu.PANEL_W) / 2F;
                float top = (screen.height - GraftingBenchMenu.PANEL_H) / 2F;
                return new float[] { left + GraftingBenchMenu.MOTHER_X + 8, top + 58 + Locus.RIVALRY.ordinal() * 9 + 3 };
            });
            click(context, rivalry[0], rivalry[1], 5);
            expect(choice(server) == YIELDS, "the first click chose " + choice(server) + ", not Yields");
            click(context, rivalry[0], rivalry[1], 5);
            expect(choice(server) == HOLDS, "the second click chose " + choice(server) + ", not Holds");
            int[] slot = context.computeOnClient(minecraft ->
            {
                var screen = minecraft.gui.screen();
                int left = (screen.width - GraftingBenchMenu.PANEL_W) / 2;
                int top = (screen.height - GraftingBenchMenu.PANEL_H) / 2;
                return new int[] { left + GraftingBenchMenu.MUTAGEN_X + 8, top + GraftingBenchMenu.MUTAGEN_Y + 8 };
            });
            hover(context, slot);
            context.takeScreenshot("glebe-mutagen-strand-chosen");

            server.runOnServer(minecraft ->
            {
                var tile = tile(minecraft);
                tile.press(player(minecraft), GraftingBenchTile.BUTTON_GRAFT);
                tile.receive(EssenceRegistry.OFFERING, GlebeBalance.GRAFT_OFFERING);
            });
            waitFor(context, server, GlebeBalance.GRAFT_TICKS + 40, "no graft came out with the strand", minecraft ->
                    !tile(minecraft).getItem(GraftingBenchTile.OUTPUT).isEmpty());
            server.runOnServer(minecraft ->
            {
                var tile = tile(minecraft);
                var child = ScionItem.genome(tile.getItem(GraftingBenchTile.OUTPUT));
                expect(child.expressed(Locus.RIVALRY) == HOLDS && child.hidden(Locus.RIVALRY) == HOLDS, "the strand didn't force Holds: " + child);
                expect(tile.getItem(GraftingBenchTile.MUTAGEN).isEmpty(), "the graft didn't spend the strand");
            });
            context.takeScreenshot("glebe-mutagen-strand-grafted");

            // Fallow Salt leaves a child Barren however heavy its parents, and the bench takes no such child for a parent
            for (int round = 0; round < 4; round++)
            {
                server.runOnServer(minecraft ->
                {
                    var tile = tile(minecraft);
                    tile.setItem(GraftingBenchTile.MOTHER, ScionItem.of(HEAVY));
                    tile.setItem(GraftingBenchTile.FATHER, ScionItem.of(HEAVY));
                    tile.setItem(GraftingBenchTile.OUTPUT, ItemStack.EMPTY);
                    tile.setItem(GraftingBenchTile.MUTAGEN, new ItemStack(GlebeContent.FALLOW_SALT));
                    tile.receive(EssenceRegistry.OFFERING, GlebeBalance.GRAFT_OFFERING);
                });
                waitFor(context, server, GlebeBalance.GRAFT_TICKS + 40, "no graft came out with the Fallow Salt", minecraft ->
                        !tile(minecraft).getItem(GraftingBenchTile.OUTPUT).isEmpty());
                server.runOnServer(minecraft ->
                {
                    var tile = tile(minecraft);
                    var output = tile.getItem(GraftingBenchTile.OUTPUT);
                    var child = ScionItem.genome(output);
                    expect(child.equals(HEAVY.bent(BARREN)), "the Fallow Salt missed or changed more than the Steadiness: " + child);
                    expect(tile.getItem(GraftingBenchTile.MUTAGEN).isEmpty(), "the graft didn't spend the Fallow Salt");
                    expect(!tile.canPlaceItem(GraftingBenchTile.MOTHER, output), "a hopper may lay a Barren scion as a parent");
                    var menu = (GraftingBenchMenu) player(minecraft).containerMenu;
                    expect(!menu.slots.get(GraftingBenchTile.FATHER).mayPlace(output), "the screen takes a Barren scion as a parent");
                });
            }
            context.waitTicks(3);
            context.takeScreenshot("glebe-mutagen-fallow-salt");
            context.runOnClient(minecraft -> minecraft.gui.setScreen(null));

            // A scion burnt on void energy leaves Rogation Ash
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
                level.setBlockAndUpdate(FURNACE, VoidFurnaceContent.VOID_FURNACE.defaultBlockState().setValue(VoidFurnaceBlock.FACING, Direction.SOUTH));
                var furnace = (VoidFurnaceTile) level.getBlockEntity(FURNACE);
                expect(furnace.canPlaceItem(VoidFurnaceTile.INPUT, ScionItem.of(MOTHER)), "the Void Furnace won't take a scion");
                furnace.setItem(VoidFurnaceTile.INPUT, ScionItem.of(MOTHER));
            });
            waitFor(context, server, 400, "the Void Furnace never burnt the scion to ash", minecraft ->
                    ((VoidFurnaceTile) minecraft.overworld().getBlockEntity(FURNACE)).getItem(VoidFurnaceTile.OUTPUT).is(GlebeContent.ROGATION_ASH));

            expect(server.computeOnServer(minecraft -> minecraft.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                    Identifier.fromNamespaceAndPath(MODID, "athanor/sour_sap"))).isPresent()), "the Sour Sap brew isn't loaded");
            expect(server.computeOnServer(minecraft -> minecraft.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                    Identifier.fromNamespaceAndPath(MODID, "shatterforge/fallow_salt_from_salt"))).isPresent()), "the Fallow Salt recipe isn't loaded");
        }
    }

    private static void open(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player, BENCH);
        });
        waitForClient(context, 100, "the bench's screen never opened", minecraft -> minecraft.gui.screen() instanceof GraftingBenchScreen);
        context.waitTicks(5);
    }

    private static boolean mutagenSlotTakes(MinecraftServer minecraft, ItemStack stack)
    {
        var menu = (GraftingBenchMenu) player(minecraft).containerMenu;
        return menu.slots.get(GraftingBenchTile.MUTAGEN).mayPlace(stack);
    }

    private static Allele choice(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server)
    {
        int choice = server.computeOnServer(minecraft -> tile(minecraft).data().get(GraftingBenchTile.DATA_CHOICE));
        return choice == 0 ? null : Alleles.byRawId(choice - 1);
    }

    private static GraftingBenchTile tile(MinecraftServer minecraft)
    {
        return (GraftingBenchTile) minecraft.overworld().getBlockEntity(BENCH);
    }
}
