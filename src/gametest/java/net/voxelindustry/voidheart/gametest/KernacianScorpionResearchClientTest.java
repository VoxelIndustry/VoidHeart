package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.content.scorpion.Scorpions;
import net.voxelindustry.voidheart.common.content.works.StationKind;
import net.voxelindustry.voidheart.common.content.works.WorksCatalogue;
import net.voxelindustry.voidheart.common.content.works.WorksRecipe;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.energy.superfluid.TesseractItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.CAPACITY;
import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.UNFOLD_TICKS;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How a player comes by a Kernacian Scorpion: its blueprint is learned on entering the halls, or later by whoever had already been there, its research
 * shows on the star's face once what it is made of is studied, the forge makes its chassis, and the altar raises that into a folded scorpion around a made
 * core as well as a taken one, which is whoever's first unfolds it. Ridden in the halls it earns its advancement.
 */
public class KernacianScorpionResearchClientTest implements FabricClientGameTest
{
    private static final Identifier RESEARCH = id("kernacian_scorpion");
    private static final BlockPos LECTERN = new BlockPos(0, FLAT_FEET, 2);
    private static final BlockPos ALTAR   = new BlockPos(0, FLAT_FEET, 30);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));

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
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, false);

                blueprint(context, world, server);
                research(context, server);
                recipes(server);
                rite(context, server);
                unfolds(context, server);
                advancement(context, world, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    // The scenes ------------------------------------------------------------------------------------------------------

    private static void blueprint(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        context.waitTicks(40);
        expect(!learned(server), "Nobody should know of it before the halls");
        server.runCommand("execute as @a run voidheart palatine enter");
        waitFor(context, server, 200, "Entering the halls should teach its blueprint", KernacianScorpionResearchClientTest::learned);
        world.getConnection().waitForChunksRender(false, 2400);
        context.takeScreenshot("scorpion-research-blueprint");
        server.runCommand("execute as @a at @s run voidheart palatine leave");
        context.waitTicks(20);
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + FLAT_FEET + " 0.5 0 10");
        world.getConnection().waitForChunksRender();

        // As for whoever entered before there was a scorpion to learn of
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).level().dimension() != VoidPalatine.WORLD_KEY, "The player should be out of the halls");
            expect(knowledge(minecraft).forgetBlueprint(Blueprints.KERNACIAN_SCORPION), "The blueprint should be forgotten");
        });
        waitFor(context, server, 200, "Whoever had been in the halls should learn it outside", KernacianScorpionResearchClientTest::learned);
    }

    private static void research(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("clear @a");
        server.runCommand("execute as @a run voidheart research grant voidheart:rubicon");
        server.runCommand("execute as @a run voidheart research grant voidheart:orichalcum");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            minecraft.overworld().setBlockAndUpdate(LECTERN, Blocks.LECTERN.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
            useOn(player, LECTERN);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        openStar(context, server);
        expectClient(context, "It should stay hidden before superfluid azurium is studied", client -> !((ResearchScreen) client.gui.screen()).isShown(RESEARCH));
        server.runCommand("execute as @a run voidheart research grant voidheart:superfluid_azurium");
        context.waitFor(client -> ((ResearchScreen) client.gui.screen()).isShown(RESEARCH), 100);
        closeResearch(context);
        openStar(context, server);
        context.takeScreenshot("scorpion-research-star-face");
        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).nodePosition(RESEARCH)));
        context.waitTicks(20);
        context.takeScreenshot("scorpion-research-open");
        closeResearch(context);

        server.runCommand("execute as @a run voidheart research grant " + RESEARCH);
        context.waitTicks(10);
        openStar(context, server);
        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).nodePosition(RESEARCH)));
        context.waitTicks(20);
        context.takeScreenshot("scorpion-research-studied");
        for (var page : List.of("scorpion_chassis", "folded_scorpion", "scorpion_dock"))
        {
            var at = context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).unlockPosition(id(page)));
            expect(at != null, "The research should give " + page);
            click(context, at);
            context.waitTicks(15);
            context.takeScreenshot("scorpion-research-page-" + page);
            click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).pageClosePosition()));
            context.waitTicks(10);
        }
        closeResearch(context);
    }

    private static void recipes(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var forged = VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getRecipe(id("shatterforge/scorpion_chassis")).orElseThrow(
                    () -> new AssertionError("No forge recipe makes the chassis"));
            var inputs = forged.ingredients().stream().map(ItemStack::getItem).toList();
            expect(inputs.stream().filter(item -> item == VoidHeartItems.ASCENDED_ORICHALCUM_INGOT).count() == 2
                   && inputs.stream().filter(item -> item == VoidHeartItems.VOID_HARDENED_PLATE).count() == 4 && inputs.size() == 6,
                    "The chassis should take two Ascended Orichalcum and four plates, takes " + inputs);

            var catalogue = WorksCatalogue.of(minecraft, player(minecraft).getUUID(), Set.of(StationKind.ALTAR), Set.of(),
                    Map.of(renamed(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE), 1L, renamed(VoidHeartItems.KERNACIAN_CORE), 1L));
            var works = catalogue.recipesFor(ItemVariant.of(ScorpionContent.FOLDED_SCORPION));
            expect(works.size() == 1, "The works should know one way to make it, know " + works.size());
            for (var core : List.of(VoidHeartItems.KERNACIAN_CORE, VoidHeartItems.SYNTHETIC_KERNACIAN_CORE))
                expect(takes(works.getFirst(), ItemVariant.of(core)),
                        "The works should take " + core + " for it");
            // As the altar does, whose pillars take a made core whatever it is named
            expect(takes(works.getFirst(), renamed(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE)), "The works should take a renamed made core that is held");
            expect(!takes(works.getFirst(), renamed(VoidHeartItems.KERNACIAN_CORE)), "The works should leave a renamed taken core, as the altar does");
        });
    }

    private static boolean takes(WorksRecipe<ItemVariant> recipe, ItemVariant item)
    {
        return recipe.inputs().stream().anyMatch(ingredient -> ingredient.options().contains(item));
    }

    private static ItemVariant renamed(Item item)
    {
        var stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Heart"));
        return ItemVariant.of(stack);
    }

    private static void rite(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a " + ALTAR.getX() + ".5 " + FLAT_FEET + " " + (ALTAR.getZ() - 6) + ".5");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
            for (var offset : PILLARS)
                level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            essenceForAltar(level, ALTAR, EssenceRegistry.FIERY);
        });
        // Relays look for what to link every two seconds
        context.waitTicks(50);
        make(context, server, "folded scorpion", ScorpionContent.SCORPION_CHASSIS.getDefaultInstance(), List.of(
                TesseractItem.full(), new ItemStack(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE), new ItemStack(RubrumContent.LARGE_RUBRUM_CELL),
                new ItemStack(AlliciumContent.ALLICIUM_SHARD), new ItemStack(AlliciumContent.ALLICIUM_SHARD), new ItemStack(Items.PISTON),
                new ItemStack(Items.PISTON), new ItemStack(Items.SADDLE)));
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).getStack().is(ScorpionContent.FOLDED_SCORPION), "The altar made " + altar(minecraft).getStack());
            altar(minecraft).setStack(player(minecraft), ItemStack.EMPTY);
        });
        make(context, server, "dock", new ItemStack(Items.HEAVY_WEIGHTED_PRESSURE_PLATE), List.of(
                new ItemStack(VoidHeartBlocks.VOIDSTONE_POLISHED), new ItemStack(VoidHeartBlocks.VOIDSTONE_POLISHED),
                new ItemStack(VoidHeartBlocks.VOIDSTONE_POLISHED), new ItemStack(VoidHeartBlocks.VOIDSTONE_POLISHED),
                new ItemStack(VoidHeartItems.VOID_HARDENED_PLATE), new ItemStack(VoidHeartItems.VOID_HARDENED_PLATE),
                new ItemStack(VoidHeartItems.AZURIUM_SHARD), new ItemStack(VoidHeartItems.AZURIUM_SHARD)));
        server.runOnServer(minecraft -> expect(altar(minecraft).getStack().is(ScorpionContent.DOCK.asItem()), "The altar made " + altar(minecraft).getStack()));
    }

    /** The altar's folded scorpion is nobody's until it is first unfolded, and its core is dark. */
    private static void unfolds(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("clear @a");
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.setItem(0, new ItemStack(ScorpionContent.FOLDED_SCORPION));
            inventory.setItem(1, new ItemStack(ScorpionContent.SCORPION_CHASSIS));
            inventory.setItem(2, new ItemStack(ScorpionContent.DOCK));
        });
        server.runCommand("gamemode survival @a");
        aimCamera(server, 0, FLAT_FEET, -13, 0, FLAT_FEET, -10);
        var held = List.of("folded", "chassis", "dock");
        for (int slot = held.size() - 1; slot >= 0; slot--)
        {
            int selected = slot;
            context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(selected));
            context.waitTicks(10);
            context.takeScreenshot("scorpion-research-in-hand-" + held.get(slot));
        }
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(3);
        context.takeScreenshot("scorpion-research-inventory");
        context.setScreen(() -> null);
        context.waitTicks(3);
        rightClick(context);
        waitFor(context, server, 10, "It should unfold", minecraft -> standing(minecraft) != null);
        server.runOnServer(minecraft ->
        {
            var one = Scorpions.get(minecraft).book().of(player(minecraft).getUUID());
            expect(one != null && one.body().equals(standing(minecraft).getUUID()), "Unfolded, it should be theirs who unfolded it");
            expect(standing(minecraft).charge() == 0, "New, its core should be dark, it has " + standing(minecraft).charge());
            expect(player(minecraft).getInventory().getItem(0).isEmpty(), "It should be out of the hand");
        });
        context.waitTicks(UNFOLD_TICKS + 5);
        aimFrom(context, server, 5.5, FLAT_FEET + 2.5, -5.5, 0, FLAT_FEET + 1, -10, 5);
        context.takeScreenshot("scorpion-research-unfolded");
        server.runCommand("gamemode creative @a");
    }

    private static void advancement(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        // Ridden outside it earns nothing
        server.runOnServer(minecraft ->
        {
            expect(!player(minecraft).startRiding(standing(minecraft)), "With its core dark it shouldn't be ridden");
            standing(minecraft).setCharge(CAPACITY);
            expect(player(minecraft).startRiding(standing(minecraft)), "Charged it should be ridden");
        });
        context.waitTicks(60);
        expect(!server.computeOnServer(KernacianScorpionResearchClientTest::earned), "Ridden outside the halls it should earn nothing");
        server.runOnServer(minecraft -> player(minecraft).stopRiding());
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, 2400);
        server.runCommand("execute as @a at @s run voidheart scorpion spawn");
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(player(minecraft).startRiding(standing(minecraft)), "It should be ridden in the halls"));
        waitFor(context, server, 100, "Ridden in the halls it should earn its advancement", KernacianScorpionResearchClientTest::earned);
    }

    // What they stand on ----------------------------------------------------------------------------------------------

    private static void make(ClientGameTestContext context, TestServerContext server, String what, ItemStack catalyst, List<ItemStack> around)
    {
        server.runOnServer(minecraft ->
        {
            for (int index = 0; index < around.size(); index++)
                ((VoidPillarTile) minecraft.overworld().getBlockEntity(ALTAR.offset(PILLARS.get(index)))).setStack(around.get(index));
            altar(minecraft).setStack(player(minecraft), catalyst);
            expect(altar(minecraft).isCrafting(), "The altar did not start the " + what);
        });
        waitFor(context, server, 3000, "The rite of the " + what + " never finished", minecraft -> !altar(minecraft).isCrafting());
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }

    private static KernacianScorpion standing(MinecraftServer minecraft)
    {
        var level = player(minecraft).level();
        var all = level.getEntitiesOfClass(KernacianScorpion.class, new AABB(player(minecraft).blockPosition()).inflate(64));
        return all.isEmpty() ? null : all.getFirst();
    }

    private static boolean learned(TestServerContext server)
    {
        return server.computeOnServer(KernacianScorpionResearchClientTest::learned);
    }

    private static boolean learned(MinecraftServer minecraft)
    {
        return knowledge(minecraft).knowsBlueprint(Blueprints.KERNACIAN_SCORPION);
    }

    private static boolean earned(MinecraftServer minecraft)
    {
        var advancement = minecraft.getAdvancements().get(id("palatine_scorpion"));
        expect(advancement != null, "There should be an advancement for riding it in the halls");
        return player(minecraft).getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void openStar(ClientGameTestContext context, TestServerContext server)
    {
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
        server.runOnServer(minecraft -> useOn(player(minecraft), LECTERN));
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(20);
        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).eyePosition()));
        context.waitTicks(35);
    }

    private static void closeResearch(ClientGameTestContext context)
    {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
    }
}
