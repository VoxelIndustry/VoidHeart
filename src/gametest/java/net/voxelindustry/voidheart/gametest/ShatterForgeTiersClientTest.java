package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.shatterforge.ForgeOverclock;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeBlock;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The forges of the conduit columns beside those raised before them: an old forge on monoliths still crafts, a new one takes a recipe's two items from
 * two pillars joined at a focus, overclocked it waits for void energy and then runs faster, and a Stellar Corona crowns it, reaching one step further.
 * The grid turns old forges and monoliths into new ones and crowns a forge too.
 */
public class ShatterForgeTiersClientTest implements FabricClientGameTest
{
    private static final int FEET = FLAT_FEET;

    private static final BlockPos OLD_FORGE = new BlockPos(-40, FEET, 40);
    private static final BlockPos OLD_SOURCE = ShatterForgeLayout.endSlot(OLD_FORGE, Direction.NORTH, 2, ForgeFrame.OLD);

    private static final BlockPos FAST_FORGE = new BlockPos(0, FEET, 0);
    private static final BlockPos FAST_SOURCE = ShatterForgeLayout.endSlot(FAST_FORGE, Direction.NORTH, 2, ForgeFrame.GRAVEN);
    private static final BlockPos WELL = FAST_FORGE.east(6);

    // The forge's own track, one pair to a focus; a Stillness collector starts the east branch, the west carries the shell under a Stillness retuner,
    // and the shard lies right behind the focus
    private static final BlockPos PAIR_FORGE = new BlockPos(40, FEET, 0);
    private static final BlockPos FOCUS = ShatterForgeLayout.endSlot(PAIR_FORGE, Direction.NORTH, 1, ForgeFrame.GRAVEN);
    private static final BlockPos EAST_COLLECTOR = ShatterForgeLayout.endSlot(FOCUS, Direction.EAST, 2, ForgeFrame.GRAVEN).above();
    private static final BlockPos RETUNER = ShatterForgeLayout.optionalCollectors(FOCUS, Direction.WEST, 2, ForgeFrame.GRAVEN).getFirst();
    private static final BlockPos WEST_SOURCE = ShatterForgeLayout.endSlot(FOCUS, Direction.WEST, 2, ForgeFrame.GRAVEN);
    private static final BlockPos BEHIND_SOURCE = ShatterForgeLayout.endSlot(FOCUS, Direction.NORTH, 0, ForgeFrame.GRAVEN);

    private static final BlockPos CROWNED = new BlockPos(-40, FEET, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                tp(server, 0, FEET, 30);
                context.waitTicks(20);
                context.runOnClient(minecraft ->
                {
                    minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                    // The screenshots press F1 to hide the HUD and again to bring it back, so it must start shown
                    if (minecraft.gui.hud.isHidden())
                        minecraft.gui.hud.toggle();
                });

                gridConversions(server);
                oldForge(context, server);
                overclock(context, server);
                twoItems(context, server);
                crown(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /**
     * Uses the forge as a player does, standing south of it, with whatever is in hand, sneaking or not.
     */
    private static void use(ClientGameTestContext context, TestServerContext server, BlockPos forge, boolean sneak)
    {
        if (sneak)
            context.getInput().holdKey(options -> options.keyShift);
        try
        {
            if (sneak)
                waitFor(context, server, 40, "the server never saw the player sneaking", minecraft -> player(minecraft).isShiftKeyDown());
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            });
            aimCamera(server, forge.getX() + 0.5, FEET, forge.getZ() + 2.5, forge.getX() + 0.5, forge.getY() + 0.5 + (sneak ? 1.62 - 1.27 : 0), forge.getZ() + 0.5);
            context.waitTicks(5);
            rightClick(context);
        }
        finally
        {
            if (sneak)
                context.getInput().releaseKey(options -> options.keyShift);
        }
        context.waitTicks(3);
    }

    private static int overclockOf(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> forge(minecraft, pos).getOverclock());
    }

    private static void gridConversions(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(craft(level, 1, List.of(new ItemStack(VoidHeartBlocks.OLD_SHATTER_FORGE))).is(VoidHeartBlocks.SHATTER_FORGE.asItem()),
                    "an old forge in the grid should become a new one");
            expect(craft(level, 1, List.of(new ItemStack(VoidHeartBlocks.VOID_MONOLITH))).is(VoidHeartBlocks.VOID_CONDUIT.asItem()),
                    "a monolith in the grid should become a conduit");
            expect(craft(level, 2, List.of(new ItemStack(VoidHeartBlocks.SHATTER_FORGE), new ItemStack(VoidHeartItems.STELLAR_CORONA)))
                            .is(VoidHeartBlocks.STELLAR_SHATTER_FORGE.asItem()),
                    "a forge and a corona in the grid should make a Stellar forge");
            var heavy = VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getRecipe(id("shatterforge/heavy_core_from_diamond_block")).orElseThrow();
            expect(heavy.getPower() == ForgeOverclock.POWERED_DRAW, "a seven-pair recipe should draw power, draws " + heavy.getPower());
            var gold = VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getRecipe(id("shatterforge/ravenous_gold_ingot_from_gold_ingot")).orElseThrow();
            expect(gold.getPower() == 0, "a small recipe should draw no power, draws " + gold.getPower());
        });
    }

    private static ItemStack craft(ServerLevel level, int width, List<ItemStack> items)
    {
        var input = CraftingInput.of(width, 1, items);
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    /**
     * An old forge stays on its monoliths, three blocks between pairs, and still crafts; sneaking on it never overclocks it.
     */
    private static void oldForge(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(OLD_FORGE, VoidHeartBlocks.OLD_SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
            for (var expected : ShatterForgeLayout.expected(OLD_FORGE, Direction.NORTH, 2, ForgeFrame.OLD))
                level.setBlockAndUpdate(expected.pos(), switch (expected.part())
                {
                    case CONDUIT -> VoidHeartBlocks.VOID_CONDUIT.defaultBlockState();
                    case PILLAR -> VoidHeartBlocks.VOID_PILLAR.defaultBlockState();
                    default -> VoidHeartBlocks.VOID_MONOLITH.defaultBlockState();
                });
        });
        use(context, server, OLD_FORGE, true);
        expect(overclockOf(server, OLD_FORGE) == 0, "an old forge should not overclock");
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(forge(minecraft, OLD_FORGE).placeInput(new ItemStack(Items.GOLD_INGOT), player(minecraft).getUUID()),
                "the old forge refused gold on its pillar"));
        waitFor(context, server, 900, () -> "the old forge never made ravenous gold, it shows " + server.computeOnServer(minecraft ->
                        forge(minecraft, OLD_FORGE).getFormationError()),
                minecraft -> forge(minecraft, OLD_FORGE).getStack().is(VoidHeartItems.RAVENOUS_GOLD_INGOT));
    }

    /**
     * Overclocked with no void energy in reach, a craft waits; a well in reach lets it run, and faster than at the forge's own pace.
     */
    private static void overclock(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(FAST_FORGE, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
            for (var expected : ShatterForgeLayout.expected(FAST_FORGE, Direction.NORTH, 2, ForgeFrame.GRAVEN))
                level.setBlockAndUpdate(expected.pos(), (expected.part() == ShatterForgeLayout.Part.PILLAR ? VoidHeartBlocks.VOID_PILLAR
                                                                                                           : VoidHeartBlocks.VOID_CONDUIT).defaultBlockState());
        });
        use(context, server, FAST_FORGE, true);
        use(context, server, FAST_FORGE, true);
        expect(overclockOf(server, FAST_FORGE) == 2, "two sneaking uses should overclock the forge twice, it is at " + overclockOf(server, FAST_FORGE));
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(forge(minecraft, FAST_FORGE).placeInput(new ItemStack(Items.GOLD_INGOT), player(minecraft).getUUID()),
                "the forge refused gold on its pillar"));
        waitFor(context, server, 100, "an overclocked forge with no void energy in reach never told it was starved",
                minecraft -> forge(minecraft, FAST_FORGE).isPowerStarved());
        // A craft under way keeps the step it started on
        use(context, server, FAST_FORGE, true);
        expect(overclockOf(server, FAST_FORGE) == 2, "sneaking on a working forge changed its overclock to " + overclockOf(server, FAST_FORGE));
        context.waitTicks(100);
        server.runOnServer(minecraft -> expect(forge(minecraft, FAST_FORGE).getStack().isEmpty(), "a starved forge finished its craft anyway"));

        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState()));
        var fast = timeCraft(context, server, false);
        server.runOnServer(minecraft ->
        {
            var forge = forge(minecraft, FAST_FORGE);
            expect(!forge.isPowerStarved(), "a forge fed by a well still shows starved");
            forge.takeOutput();
        });
        // A third step wraps a new forge back to its own pace
        use(context, server, FAST_FORGE, true);
        expect(overclockOf(server, FAST_FORGE) == 0, "a new forge's overclock should wrap after twice, it is at " + overclockOf(server, FAST_FORGE));
        var slow = timeCraft(context, server, true);
        System.out.println("[ShatterForgeTiers] overclocked twice " + fast + " ticks, own pace " + slow + " ticks");
        expect(fast < slow * 0.75, "twice overclocked the craft took " + fast + " ticks against " + slow + " at the forge's own pace");
    }

    /**
     * @return the ticks from the gold laid, or from now when it already lies there, to the ravenous gold made
     */
    private static int timeCraft(ClientGameTestContext context, TestServerContext server, boolean lay)
    {
        if (lay)
            server.runOnServer(minecraft -> expect(forge(minecraft, FAST_FORGE).placeInput(new ItemStack(Items.GOLD_INGOT), player(minecraft).getUUID()),
                    "the forge refused gold on its pillar"));
        for (var tick = 0; tick < 1200; tick++)
        {
            context.waitTick();
            if (server.computeOnServer(minecraft -> forge(minecraft, FAST_FORGE).getStack().is(VoidHeartItems.RAVENOUS_GOLD_INGOT)))
                return tick;
        }
        throw new AssertionError("the forge never finished its gold, it shows " + server.computeOnServer(minecraft -> forge(minecraft, FAST_FORGE).getFormationError()));
    }

    /**
     * A recipe of two items takes one from each of two pillars, both ending branches joined at a focus.
     */
    private static void twoItems(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            Knowledge.lockOf(minecraft.registryAccess(), id("shatterforge/heart_of_the_sea_from_nautilus_shell_and_echo_shard")).ifPresent(knowledge(minecraft)::grant);
            level.setBlockAndUpdate(PAIR_FORGE, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
            for (var expected : ShatterForgeLayout.expected(PAIR_FORGE, Direction.NORTH, 1, ForgeFrame.GRAVEN))
            {
                if (expected.part() != ShatterForgeLayout.Part.PILLAR)
                    level.setBlockAndUpdate(expected.pos(), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
            }
            level.setBlockAndUpdate(FOCUS, VoidHeartBlocks.BEAM_FOCUS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
            branch(level, Direction.EAST);
            branch(level, Direction.WEST);
            collector(level, EAST_COLLECTOR, EssenceRegistry.STILLNESS);
            collector(level, RETUNER, EssenceRegistry.STILLNESS);
            level.setBlockAndUpdate(WEST_SOURCE, VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            level.setBlockAndUpdate(BEHIND_SOURCE.below(), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
            level.setBlockAndUpdate(BEHIND_SOURCE, VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var forge = forge(minecraft, PAIR_FORGE);
            expect(forge.getSourcePillars().size() == 2, "the forge should take from both pillars, takes from " + forge.getSourcePillars()
                                                          + " and shows " + forge.getFormationError());
            laidOnlyTakenBack(minecraft, forge);
            expect(forge.placeInputs(List.of(new ItemStack(Items.ECHO_SHARD), new ItemStack(Items.NAUTILUS_SHELL)), player(minecraft).getUUID()),
                    "the forge refused a shell and a shard on its pillars");
        });
        waitFor(context, server, 200, () -> "the forge never started on the shell and the shard, it shows " + server.computeOnServer(minecraft ->
                        forge(minecraft, PAIR_FORGE).getFormationError()),
                minecraft -> forge(minecraft, PAIR_FORGE).isCrafting());

        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, FOCUS.getX() + 0.5, FEET + 9, FOCUS.getZ() + 9.5, FOCUS.getX() + 0.5, FEET + 1, FOCUS.getZ() - 0.5, 20);
        waitFor(context, server, 120, "the beam never formed", minecraft -> forge(minecraft, PAIR_FORGE).isCrafting());
        context.waitFor(minecraft -> ((ShatterForgeTile) minecraft.level.getBlockEntity(PAIR_FORGE)).getBeamFormation(1) >= 1F, 120);
        context.takeScreenshot("forge-tiers-two-items");
        // Seen from past the east branch's end and down along it, since the runes face the way their track runs
        aimFrom(context, server, FOCUS.getX() + 13.5, FEET + 1, FOCUS.getZ() + 3.5, FOCUS.getX() + 6.5, FEET + 1, FOCUS.getZ() + 0.5, 20);
        context.waitFor(minecraft ->
        {
            var forge = (ShatterForgeTile) minecraft.level.getBlockEntity(PAIR_FORGE);
            return !forge.getPairs().isEmpty() && forge.isRuneLit(forge.getPairs().size() - 1, forge.getPairs().getLast().centre());
        }, 200);
        context.waitTicks(3);
        context.takeScreenshot("forge-tiers-branch-runes");
        context.runOnClient(minecraft ->
        {
            var pairs = ((ShatterForgeTile) minecraft.level.getBlockEntity(PAIR_FORGE)).getPairs();
            expect(pairs.size() == 6, "the forge's own pair, its track's and two on each branch should light, found " + pairs);
            for (var pair : pairs)
            {
                var side = Direction.fromAxisAndDirection(pair.axis(), Direction.AxisDirection.POSITIVE).getClockWise();
                for (var end : List.of(pair.centre().relative(side, 2), pair.centre().relative(side, -2)))
                    expect(minecraft.level.getBlockState(end).is(VoidHeartBlocks.VOID_CONDUIT), "runes light at " + pair + " with no column at " + end);
            }
        });
        context.getInput().pressKey(InputConstants.KEY_F1);

        waitFor(context, server, 900, () -> "the forge never made the Heart of the Sea, it shows " + server.computeOnServer(minecraft ->
                        forge(minecraft, PAIR_FORGE).getFormationError()),
                minecraft -> forge(minecraft, PAIR_FORGE).getStack().is(Items.HEART_OF_THE_SEA));
        server.runOnServer(minecraft ->
        {
            for (var pos : List.of(WEST_SOURCE, BEHIND_SOURCE))
                expect(((net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile) minecraft.overworld().getBlockEntity(pos)).getStack().isEmpty(),
                        "the craft left something on the pillar at " + pos);
        });
    }

    /**
     * What an Officiant laid is all it takes back once its craft never starts: an apple laid on one pillar comes off, and the same player's dirt set on
     * the other pillar afterwards stays.
     */
    private static void laidOnlyTakenBack(MinecraftServer minecraft, ShatterForgeTile forge)
    {
        var owner = player(minecraft).getUUID();
        expect(forge.placeInputs(List.of(new ItemStack(Items.APPLE)), owner), "the forge refused an apple on its pillars");
        expect(forge.getLaidPillars().size() == 1, "the forge counts " + forge.getLaidPillars() + " as laid for one apple");
        var laid = forge.getLaidPillars().getFirst();
        var other = forge.getSourcePillars().stream().filter(pos -> !pos.equals(laid)).findFirst().orElseThrow();
        var otherPillar = (net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile) minecraft.overworld().getBlockEntity(other);
        otherPillar.setStack(new ItemStack(Items.DIRT), owner);

        var taken = forge.takeLaid(owner);
        expect(taken.size() == 1 && taken.getFirst().is(Items.APPLE), "the forge gave back " + taken + " rather than the apple alone");
        expect(otherPillar.getStack().is(Items.DIRT), "the dirt set beside the apple became " + otherPillar.getStack());
        expect(((net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile) minecraft.overworld().getBlockEntity(laid)).getStack().isEmpty(),
                "the apple's pillar still holds something");
        otherPillar.setStack(ItemStack.EMPTY);
    }

    private static void branch(ServerLevel level, Direction d)
    {
        var forgePair = new java.util.HashSet<>(ShatterForgeLayout.expected(FOCUS, d, 0, ForgeFrame.GRAVEN));
        for (var expected : ShatterForgeLayout.expected(FOCUS, d, 2, ForgeFrame.GRAVEN))
        {
            if (!forgePair.contains(expected) && expected.part() != ShatterForgeLayout.Part.PILLAR)
                level.setBlockAndUpdate(expected.pos(), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
        }
    }

    private static void collector(ServerLevel level, BlockPos pos, EssenceType aspect)
    {
        level.setBlockAndUpdate(pos, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
        var collector = (RavenousCollectorTile) level.getBlockEntity(pos);
        collector.storage().attune(aspect);
        collector.storage().fill(aspect, RavenousCollectorTile.CAPACITY);
    }

    /**
     * The corona refuses an old forge and crowns a new one, which keeps its overclock and reaches a third step.
     */
    private static void crown(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(CROWNED, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // The old forge still holds its ravenous gold; take it so only its age refuses the corona
            forge(minecraft, OLD_FORGE).takeOutput();
        });
        use(context, server, CROWNED, true);
        expect(overclockOf(server, CROWNED) == 1, "a sneaking use should overclock the forge, it is at " + overclockOf(server, CROWNED));

        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.STELLAR_CORONA, 2)));
        use(context, server, OLD_FORGE, false);
        server.runOnServer(minecraft ->
        {
            expect(minecraft.overworld().getBlockState(OLD_FORGE).is(VoidHeartBlocks.OLD_SHATTER_FORGE), "the corona changed an old forge");
            expect(player(minecraft).getMainHandItem().getCount() == 2, "the corona was spent on an old forge");
        });

        use(context, server, CROWNED, false);
        server.runOnServer(minecraft ->
        {
            var state = minecraft.overworld().getBlockState(CROWNED);
            expect(state.is(VoidHeartBlocks.STELLAR_SHATTER_FORGE), "the corona should crown the forge, found " + state);
            expect(state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.Z, "the crowned forge turned");
            expect(player(minecraft).getMainHandItem().getCount() == 1, "crowning a forge should spend one corona");
            expect(((ShatterForgeBlock) state.getBlock()).tier().maxOverclock() == 3, "a Stellar forge should reach three steps");
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        expect(overclockOf(server, CROWNED) == 1, "the crowned forge forgot its overclock, it is at " + overclockOf(server, CROWNED));
        use(context, server, CROWNED, true);
        use(context, server, CROWNED, true);
        expect(overclockOf(server, CROWNED) == 3, "a Stellar forge should reach its third step, it is at " + overclockOf(server, CROWNED));
        server.runCommand("gamemode creative @a");

        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, CROWNED.getX() + 2.5, FEET + 1, CROWNED.getZ() + 2.5, CROWNED.getX() + 0.5, FEET + 0.8, CROWNED.getZ() + 0.5, 20);
        context.takeScreenshot("forge-tiers-stellar");
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(CROWNED,
                minecraft.overworld().getBlockState(CROWNED).setValue(BlockStateProperties.LIT, true)));
        context.waitTicks(10);
        context.takeScreenshot("forge-tiers-stellar-lit");
        aimFrom(context, server, OLD_FORGE.getX() + 4.5, FEET + 2, OLD_FORGE.getZ() + 2.5, OLD_FORGE.getX() + 0.5, FEET + 1, OLD_FORGE.getZ() - 3.5, 20);
        context.takeScreenshot("forge-tiers-old");
        aimFrom(context, server, FAST_FORGE.getX() + 5.5, FEET + 2, FAST_FORGE.getZ() + 1.5, FAST_FORGE.getX() + 0.5, FEET + 1, FAST_FORGE.getZ() - 4.5, 20);
        context.takeScreenshot("forge-tiers-conduit-columns");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    private static ShatterForgeTile forge(MinecraftServer minecraft, BlockPos pos)
    {
        return (ShatterForgeTile) minecraft.overworld().getBlockEntity(pos);
    }
}
