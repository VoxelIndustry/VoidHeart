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
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.inventorymover.InventoryInserterTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The altar and the Shatter Forge can be worked with no hand involved: an altar rite runs in the name of an owner who isn't online, a pinned altar
 * rite never becomes a larger recipe sharing its catalyst, a pinned forge waits for essence rather than making something else, and both items of a
 * double forge output reach a chest through an Inventory Inserter.
 */
public class StationFoundationsClientTest implements FabricClientGameTest
{
    private static final int FEET = -60;
    private static final UUID ABSENT_OWNER = UUID.fromString("5a1d0c3e-0000-4000-8000-000000000001");

    private static final BlockPos ALTAR = new BlockPos(0, FEET, 40);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));

    private static final BlockPos FORGE = new BlockPos(0, FEET, 0);
    private static final Direction TRACK = Direction.NORTH;
    private static final int TRACK_PAIRS = 2;
    private static final BlockPos SOURCE = ShatterForgeLayout.endSlot(FORGE, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN);
    private static final BlockPos INSERTER = FORGE.south();
    private static final BlockPos CHEST = FORGE.south(2);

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

            checkAbsentOwner(context, server);
            checkPinnedAltar(context, server);
            checkPinnedForge(context, server);
            checkDoubleOutput(context, server);
            checkLockedForge(context, server);

            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /**
     * A Void Pearl, locked behind research, waits while its owner lacks it and starts once they have it, with nobody online in their name.
     */
    private static void checkAbsentOwner(ClientGameTestContext context, TestServerContext server)
    {
        var pearl = id("altar/void_pearl");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
            for (var offset : PILLARS)
                level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());

            expect(minecraft.getPlayerList().getPlayer(ABSENT_OWNER) == null, "the absent owner is online");
            expect(Knowledge.lockOf(minecraft.registryAccess(), pearl).isPresent(), "the Void Pearl is not locked behind research");
            expect(!Knowledge.canUse(minecraft, ABSENT_OWNER, pearl), "the absent owner already knows the Void Pearl");

            layIngredients(level, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            expect(altar(minecraft).layCatalyst(ABSENT_OWNER, new ItemStack(VoidHeartItems.ENDER_SHARD), pearl), "the vacant altar refused the catalyst");
            expect(!altar(minecraft).isCrafting(), "the altar started a recipe its owner has not researched");
        });

        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(!altar(minecraft).isCrafting(), "the altar started a locked recipe while waiting");
            expect(!altar(minecraft).layCatalyst(ABSENT_OWNER, new ItemStack(VoidHeartItems.ENDER_SHARD), pearl), "the altar took a second catalyst");
            Knowledge.lockOf(minecraft.registryAccess(), pearl).ifPresent(Knowledge.of(minecraft, ABSENT_OWNER)::grant);
        });

        waitFor(context, server, 40, "the altar did not start once its absent owner had the research", minecraft -> altar(minecraft).isCrafting());
        waitFor(context, server, 2000, "the altar did not finish the Void Pearl", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).getStack().is(VoidHeartItems.VOID_PEARL), "the altar made " + altar(minecraft).getStack() + ", expected a Void Pearl");
            var taken = altar(minecraft).takeResult();
            expect(taken.is(VoidHeartItems.VOID_PEARL), "took " + taken + " off the altar");
            expect(altar(minecraft).isVacant(), "the altar still holds something after its result was taken");
        });
    }

    /**
     * Three ravenous gold and two ender shards are a Beam Focus, and also hold a Ravenous Relay's two of each. Pinned to the relay, the altar makes the relay
     * and leaves the third ingot.
     */
    private static void checkPinnedAltar(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            // Both rites these ingredients could make are taught by the Shatter Forge's research
            Knowledge.lockOf(minecraft.registryAccess(), id("altar/ravenous_relay")).ifPresent(Knowledge.of(minecraft, ABSENT_OWNER)::grant);
            layIngredients(minecraft.overworld(), VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
            expect(altar(minecraft).layCatalyst(ABSENT_OWNER, new ItemStack(VoidHeartBlocks.VOID_CONDUIT), id("altar/ravenous_relay")), "the altar refused the conduit");
            expect(altar(minecraft).isCrafting(), "the pinned relay did not start");
        });

        waitFor(context, server, 2000, "the altar did not finish the relay", minecraft -> !altar(minecraft).isCrafting());
        aimFrom(context, server, ALTAR.getX() + 0.5, FEET + 2, ALTAR.getZ() - 5.5, ALTAR.getX() + 0.5, FEET + 0.5, ALTAR.getZ() + 0.5, 5);
        context.takeScreenshot("station-altar-pinned-relay");

        server.runOnServer(minecraft ->
        {
            var made = altar(minecraft).takeResult();
            expect(made.is(VoidHeartBlocks.RAVENOUS_RELAY.asItem()) && made.getCount() == 2, "the pinned altar made " + made + ", expected 2 Ravenous Relays");
            var left = PILLARS.stream().map(offset -> pillar(minecraft, ALTAR.offset(offset)).getStack()).filter(stack -> !stack.isEmpty()).toList();
            expect(left.size() == 1 && left.getFirst().is(VoidHeartItems.RAVENOUS_GOLD_INGOT), "expected the third ingot left on a pillar, found " + left);
            layIngredients(minecraft.overworld());
        });
    }

    /**
     * Arrogant Iron on a fiery build makes Seething Steel. Pinned to the steel, the forge waits for essence and holds its iron.
     */
    private static void checkPinnedForge(ClientGameTestContext context, TestServerContext server)
    {
        var steel = id("shatterforge/seething_steel_ingot_from_arrogant_iron_ingot");
        server.runOnServer(minecraft ->
        {
            buildForge(minecraft.overworld());
            forge(minecraft).pin(steel);
        });
        context.waitTicks(25);

        server.runOnServer(minecraft ->
        {
            var runnable = forge(minecraft).runnableRecipes().stream().map(recipe -> recipe.getId()).toList();
            expect(runnable.contains(steel), "a fiery build should be able to run Seething Steel, runs " + runnable);
            var steelRecipe = VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getRecipe(steel).orElseThrow();
            expect(!forge(minecraft).canSupply(steelRecipe), "empty collectors claim to supply Seething Steel");
            expect(forge(minecraft).placeInput(new ItemStack(VoidHeartItems.ARROGANT_IRON_INGOT), player(minecraft).getUUID()), "the forge refused Arrogant Iron on its source pillar");
            expect(!forge(minecraft).placeInput(new ItemStack(VoidHeartItems.ARROGANT_IRON_INGOT), player(minecraft).getUUID()), "the forge put a second input on an occupied pillar");
        });

        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            expect(!forge(minecraft).isCrafting(), "the pinned forge started without the essence for Seething Steel");
            expect(forge(minecraft).getFormationError() == FormationError.NOT_ENOUGH_ESSENCE, "the forge shows " + forge(minecraft).getFormationError());
            expect(pillar(minecraft, SOURCE).getStack().is(VoidHeartItems.ARROGANT_IRON_INGOT), "the pinned forge let go of its iron");
        });
        aimFrom(context, server, 6.5, FEET + 2, FORGE.getZ() - 4, 0.5, FEET + 1.5, SOURCE.getZ() + 3.5, 5);
        context.takeScreenshot("station-forge-pinned-waiting");

        server.runOnServer(minecraft -> fillCollectors(minecraft.overworld()));
        waitFor(context, server, 60, "the pinned forge did not start once its collectors were full", minecraft -> forge(minecraft).isCrafting());
        waitFor(context, server, 600, "the pinned forge did not finish", minecraft -> !forge(minecraft).getStack().isEmpty());
        server.runOnServer(minecraft ->
        {
            var made = forge(minecraft).takeOutput();
            expect(made.is(VoidHeartItems.SEETHING_STEEL_INGOT), "the pinned forge made " + made + ", expected Seething Steel");
            expect(forge(minecraft).getStack().isEmpty(), "the output stayed on the forge after it was taken");
        });
    }

    /**
     * Raw iron comes out as two iron ingots, and the inserter carries both to the chest.
     */
    private static void checkDoubleOutput(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            fillCollectors(level);
            level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(INSERTER, VoidHeartBlocks.INVENTORY_INSERTER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
            forge(minecraft).pin(id("shatterforge/iron_ingot_from_raw_iron"));
            expect(forge(minecraft).placeInput(new ItemStack(Items.RAW_IRON), player(minecraft).getUUID()), "the forge refused raw iron");
        });

        waitFor(context, server, 900, "the chest never held both iron ingots", minecraft -> ironInChest(minecraft) >= 2);
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(ironInChest(minecraft) == 2, "the chest holds " + ironInChest(minecraft) + " iron ingots, expected 2");
            expect(forge(minecraft).getStack().isEmpty(), "the inserter left " + forge(minecraft).getStack() + " on the forge");
        });
    }

    /**
     * The forge only forges what whoever set its item knows, as an altar asks of whoever lays its catalyst: a Fractal Rubrum Seed set by a player without
     * Collapsing Pearls is refused and they are told the research; once they know it, the lock lifts. An inserter sets what it brings in the name of
     * whoever placed it, so its seeds forge for that player's research and not for someone else's.
     */
    private static void checkLockedForge(ClientGameTestContext context, TestServerContext server)
    {
        var pearls = id("rubrum_pearls");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(Knowledge.lockOf(minecraft.registryAccess(), id("shatterforge/kindled_fractal_seed_from_fractal_rubrum_seed")).isPresent(),
                    "kindling a Fractal Rubrum Seed should wait for research");
            expect(!Knowledge.hasCompleted(minecraft, player.getUUID(), pearls), "the player should not know Collapsing Pearls yet");
            forge(minecraft).pin(null);
            expect(forge(minecraft).placeInput(new ItemStack(PearlContent.FRACTAL_RUBRUM_SEED), player.getUUID()), "the forge refused the seed on its pillar");
        });
        waitFor(context, server, 60, "the forge should refuse a seed set by a player who can't forge it",
                minecraft -> forge(minecraft).getFormationError() == FormationError.RESEARCH_LOCKED);
        context.waitTicks(3);
        expect(overlay(context).contains("Collapsing Pearls"), "the player should be told the research they lack, the action bar shows: " + overlay(context));
        expect(server.computeOnServer(minecraft -> !forge(minecraft).isCrafting()), "the forge started on a locked seed");

        server.runCommand("execute as @a run voidheart research grant voidheart:rubrum_pearls");
        waitFor(context, server, 60, "once the player knows Collapsing Pearls their seed should no longer be locked",
                minecraft -> forge(minecraft).getFormationError() != FormationError.RESEARCH_LOCKED);

        // Brought by an inserter, the seed is set in the name of whoever placed the inserter
        var feeder = SOURCE.north();
        var crate = SOURCE.north(2);
        var stranger = UUID.randomUUID();
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pillar(minecraft, SOURCE).setStack(ItemStack.EMPTY);
            var state = VoidHeartBlocks.INVENTORY_INSERTER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH);
            level.setBlockAndUpdate(feeder, state);
            state.getBlock().setPlacedBy(level, feeder, state, player(minecraft), new ItemStack(VoidHeartBlocks.INVENTORY_INSERTER));
            expect(player(minecraft).getUUID().equals(((InventoryInserterTile) level.getBlockEntity(feeder)).getPlacer()), "the inserter should remember who placed it");
            level.setBlockAndUpdate(crate, Blocks.CHEST.defaultBlockState());
            ((Container) level.getBlockEntity(crate)).setItem(0, new ItemStack(PearlContent.FRACTAL_RUBRUM_SEED));
        });
        waitFor(context, server, 60, "the inserter should set the seed on the pillar in its placer's name",
                minecraft -> pillar(minecraft, SOURCE).getStack().is(PearlContent.FRACTAL_RUBRUM_SEED)
                             && player(minecraft).getUUID().equals(pillar(minecraft, SOURCE).getPlacer()));
        context.waitTicks(45);
        expect(server.computeOnServer(minecraft -> forge(minecraft).getFormationError() != FormationError.RESEARCH_LOCKED),
                "a seed brought by the inserter of a player who knows Collapsing Pearls should not be locked");

        // Placed by someone who doesn't know it, the same inserter's seed stays locked
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pillar(minecraft, SOURCE).setStack(ItemStack.EMPTY);
            ((InventoryInserterTile) level.getBlockEntity(feeder)).setPlacer(stranger);
            ((Container) level.getBlockEntity(crate)).setItem(0, new ItemStack(PearlContent.FRACTAL_RUBRUM_SEED));
        });
        waitFor(context, server, 60, "a seed brought by the inserter of someone who can't forge it should be locked",
                minecraft -> stranger.equals(pillar(minecraft, SOURCE).getPlacer()) && forge(minecraft).getFormationError() == FormationError.RESEARCH_LOCKED);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.removeBlock(feeder, false);
            ((Container) level.getBlockEntity(crate)).clearContent();
            level.removeBlock(crate, false);
            pillar(minecraft, SOURCE).setStack(ItemStack.EMPTY);
        });
    }

    private static void layIngredients(ServerLevel level, ItemLike... ingredients)
    {
        for (int index = 0; index < PILLARS.size(); index++)
        {
            var pillar = (VoidPillarTile) level.getBlockEntity(ALTAR.offset(PILLARS.get(index)));
            pillar.setStack(index < ingredients.length ? new ItemStack(ingredients[index]) : ItemStack.EMPTY);
        }
    }

    private static void buildForge(ServerLevel level)
    {
        level.setBlockAndUpdate(FORGE, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
        for (var expected : ShatterForgeLayout.expected(FORGE, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN))
        {
            var block = switch (expected.part())
            {
                case CONDUIT -> VoidHeartBlocks.VOID_CONDUIT;
                case PILLAR -> VoidHeartBlocks.VOID_PILLAR;
                default -> VoidHeartBlocks.VOID_CONDUIT;
            };
            level.setBlockAndUpdate(expected.pos(), block.defaultBlockState());
        }
        for (var spot : ShatterForgeLayout.optionalCollectors(FORGE, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN))
        {
            level.setBlockAndUpdate(spot, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            ((RavenousCollectorTile) level.getBlockEntity(spot)).storage().attune(EssenceRegistry.FIERY);
        }
    }

    private static void fillCollectors(ServerLevel level)
    {
        for (var spot : ShatterForgeLayout.optionalCollectors(FORGE, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN))
        {
            var collector = (RavenousCollectorTile) level.getBlockEntity(spot);
            collector.storage().fill(EssenceRegistry.FIERY, RavenousCollectorTile.CAPACITY);
            collector.setChanged();
        }
    }

    private static int ironInChest(MinecraftServer minecraft)
    {
        var chest = (Container) minecraft.overworld().getBlockEntity(CHEST);
        var count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++)
        {
            if (chest.getItem(slot).is(Items.IRON_INGOT))
                count += chest.getItem(slot).getCount();
        }
        return count;
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }

    private static ShatterForgeTile forge(MinecraftServer minecraft)
    {
        return (ShatterForgeTile) minecraft.overworld().getBlockEntity(FORGE);
    }

    private static VoidPillarTile pillar(MinecraftServer minecraft, BlockPos pos)
    {
        return (VoidPillarTile) minecraft.overworld().getBlockEntity(pos);
    }
}
