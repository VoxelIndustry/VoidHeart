package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.client.screen.StarScreen;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarBalance;
import net.voxelindustry.voidheart.common.content.star.StarIgnition;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.nursery.KindlingLanceTile;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryMouthBlock;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryPartBlock;
import net.voxelindustry.voidheart.common.content.star.nursery.NurserySluiceTile;
import net.voxelindustry.voidheart.common.content.star.nursery.StarPayloads;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A star's nursery from its blocks to a star that is fed: an unfinished one shows what is missing, a whole one opens its mouth and one losing a block
 * shuts it; a seed let fall into it kindles while its lance has all it takes and cools when it hasn't, never lost; the star lit from it takes essence
 * through its sluices only so fast, sins and salt, all once its owner learned to breed it, is shown and shared from its
 * screen, flares when choked, and is there still when the world is opened again.
 */
public class NurseryClientTest implements FabricClientGameTest
{
    /** Its mouth lies in the ground. */
    private static final BlockPos LANCE   = new BlockPos(0, FLAT_GROUND + NurseryLayout.HEIGHT, 0);
    private static final BlockPos SLUICE  = LANCE.offset(NurseryLayout.part(NurseryLayout.Kind.SLUICE, 1).offset());
    private static final BlockPos SOURCE  = new BlockPos(6, FLAT_FEET, 0);
    private static final BlockPos RELAY   = SLUICE.above(2);
    private static final BlockPos STORAGE = RELAY.west(3);
    private static final UUID     MATE    = new UUID(3, 3);
    private static final BlockPos LECTERN = new BlockPos(0, FLAT_FEET, 12);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            save = world.getWorldSave();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                checkPreview(context, server);
                hideGui(context, true);
                checkForming(context, server);
                checkSeeding(context, server);
                checkKindling(context, server);
                checkLighting(context, server);
                checkUnlearned(context, server);
                checkSluices(context, server);
                checkRelay(context, server);
                checkSins(context, server);
                checkScreen(context, server);
                checkMates(context, server);
                checkFlare(context, server);
                checkBlueprint(context, server);
                checkResearch(context, server);
                server.runOnServer(minecraft ->
                {
                    star(minecraft).setTrait(StarTrait.WEIGHT, -0.8);
                    Stars.get(minecraft).setDirty();
                });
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
                world.getConnection().waitForChunksRender();
                checkReload(context, server);
                checkDrops(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static KindlingLanceTile lance(MinecraftServer minecraft)
    {
        return (KindlingLanceTile) minecraft.overworld().getBlockEntity(LANCE);
    }

    private static NurserySluiceTile sluice(MinecraftServer minecraft, Direction side)
    {
        return (NurserySluiceTile) minecraft.overworld().getBlockEntity(LANCE.offset(NurseryLayout.part(NurseryLayout.Kind.SLUICE, 1).offset(side)));
    }

    private static Star star(MinecraftServer minecraft)
    {
        return Stars.get(minecraft).of(player(minecraft).getUUID());
    }

    private static String told(MinecraftServer minecraft)
    {
        return String.join(" / ", lance(minecraft).tell(minecraft.overworld()).stream().map(line -> line.getString()).toList());
    }

    /** From a few blocks off at a height, looking down into the mouth. */
    private static void view(ClientGameTestContext context, TestServerContext server, double x, double up, double z, String name)
    {
        aimFrom(context, server, x, FLAT_FEET + up, z, 0.5, FLAT_FEET + 1, 0.5, 8);
        context.takeScreenshot(name);
    }

    private static void placeLoose(MinecraftServer minecraft)
    {
        for (var placed : NurseryLayout.parts())
            minecraft.overworld().setBlockAndUpdate(LANCE.offset(placed.offset()), NurseryContent.block(placed.part().kind()).defaultBlockState());
    }

    /** Lets a stack fall on the mouth as a player would throw it, or as nobody would. */
    private static void letFall(MinecraftServer minecraft, ItemStack stack, boolean thrown)
    {
        var level = minecraft.overworld();
        var drop = new ItemEntity(level, 1.5, FLAT_FEET + 1, 1.5, stack, 0, 0, 0);
        if (thrown)
            drop.setThrower(player(minecraft));
        drop.setPickUpDelay(200);
        level.addFreshEntity(drop);
    }

    private static int lying(MinecraftServer minecraft, net.minecraft.world.item.Item item)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(LANCE).inflate(12)).stream().filter(drop -> drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    private static void sweep(MinecraftServer minecraft)
    {
        minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(LANCE).inflate(16)).forEach(ItemEntity::discard);
    }

    private static void checkPreview(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(LANCE, NurseryContent.KINDLING_LANCE.defaultBlockState());
            lance(minecraft).setStarOwner(player(minecraft).getUUID());
            // One side stands, and the hole is dug but for one block
            for (var placed : NurseryLayout.parts())
            {
                if (placed.side() == Direction.NORTH)
                    level.setBlockAndUpdate(LANCE.offset(placed.offset()), NurseryContent.block(placed.part().kind()).defaultBlockState());
            }
            for (int spot = 2; spot <= NurseryLayout.MOUTHS; spot++)
                level.removeBlock(LANCE.offset(NurseryLayout.mouth(spot)), false);
        });
        aimFrom(context, server, 0.5, LANCE.getY() - 1.5, 3.5, 0.5, LANCE.getY() + 0.5, 0.5, 10);
        rightClick(context);
        waitFor(context, server, 40, "An unfinished nursery should show what is missing once its lance is used", minecraft -> lance(minecraft).isPreviewActive());
        context.waitTicks(4);
        expect(overlay(context).contains("not finished"), "It should say it is not finished, not: " + overlay(context));
        view(context, server, 7, 4, 8, "nursery-preview");
    }

    private static void checkForming(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(NurseryClientTest::placeLoose);
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(!lance(minecraft).isFormed(), "It should not form with a block standing in its mouth"));
        view(context, server, 7, 4, 8, "nursery-loose");
        server.runOnServer(minecraft -> minecraft.overworld().removeBlock(LANCE.offset(NurseryLayout.mouth(1)), false));
        waitFor(context, server, 40, "The whole nursery should form", minecraft -> lance(minecraft).isFormed());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            for (var placed : NurseryLayout.parts())
            {
                var state = minecraft.overworld().getBlockState(LANCE.offset(placed.offset()));
                expect(state.getBlock() instanceof NurseryPartBlock block && state.getValue(block.spot()) == placed.part().spot() && state.getValue(NurseryPartBlock.FACING) == placed.side(),
                        placed + " should show its piece, not " + state);
                state.randomTick(minecraft.overworld(), LANCE.offset(placed.offset()), minecraft.overworld().getRandom());
                expect(minecraft.overworld().getBlockState(LANCE.offset(placed.offset())) == state, placed + " should stay a piece while its lance stands");
            }
            for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            {
                var state = minecraft.overworld().getBlockState(LANCE.offset(NurseryLayout.mouth(spot)));
                expect(state.is(NurseryContent.NURSERY_MOUTH) && state.getValue(NurseryMouthBlock.SPOT) == spot && state.getValue(NurseryMouthBlock.GLOW) == 0, "Its mouth should be open and dark, not " + state);
            }
        });
        view(context, server, 7, 4, 8, "nursery-formed");
        view(context, server, 0.5, 0, 9, "nursery-formed-side");
        view(context, server, -4, 1, 5, "nursery-formed-sluice");
        aimFrom(context, server, 2.5, FLAT_FEET, 2.5, 0.5, LANCE.getY() + 0.5, 0.5, 8);
        context.takeScreenshot("nursery-formed-lance");

        // As a lance leaves those it couldn't reach when it went
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var at = LANCE.offset(0, 6, 0);
            for (var part : new NurseryPartBlock[] { (NurseryPartBlock) NurseryContent.NURSERY_KERB, (NurseryPartBlock) NurseryContent.NURSERY_RIB, (NurseryPartBlock) NurseryContent.NURSERY_SLUICE })
            {
                var left = part.defaultBlockState().setValue(part.spot(), 1);
                level.setBlockAndUpdate(at, left);
                expect(left.isRandomlyTicking() && !part.defaultBlockState().isRandomlyTicking(), "Only a piece should look for its lance");
                left.randomTick(level, at, level.getRandom());
                expect(level.getBlockState(at) == part.defaultBlockState(), "One with no lance should be loose again, not " + level.getBlockState(at));
            }
            level.removeBlock(at, false);
        });

        var rib = LANCE.offset(NurseryLayout.part(NurseryLayout.Kind.RIB, 6).offset(Direction.EAST));
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(rib, false));
        waitFor(context, server, 5, "A nursery losing a rib should come apart", minecraft -> !lance(minecraft).isFormed());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(SLUICE) == NurseryContent.NURSERY_SLUICE.defaultBlockState(), "Its blocks should be loose again");
            for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
                expect(level.getBlockState(LANCE.offset(NurseryLayout.mouth(spot))).isAir(), "Its mouth should be gone");
            level.setBlockAndUpdate(rib, NurseryContent.NURSERY_RIB.defaultBlockState());
        });
        waitFor(context, server, 40, "It should form again with the rib back", minecraft -> lance(minecraft).isFormed());
    }

    /** Only what somebody it answers to throws in sinks, and a void holds one star. */
    private static void checkSeeding(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> letFall(minecraft, new ItemStack(NurseryContent.STAR_SEED), false));
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(star(minecraft) == null && lying(minecraft, NurseryContent.STAR_SEED) == 1, "A seed nobody threw should lie on the mouth");
            sweep(minecraft);
            letFall(minecraft, new ItemStack(NurseryContent.STAR_SEED), true);
        });
        waitFor(context, server, 60, "A seed its owner throws should sink in", minecraft -> star(minecraft) != null);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            expect(lying(minecraft, NurseryContent.STAR_SEED) == 0, "The seed should be gone from the world");
            expect(star(minecraft).kindled() == 0 && !star(minecraft).lit(), "It should hang cold");
            expect(minecraft.overworld().getBlockState(LANCE.below(NurseryLayout.HEIGHT)).getValue(NurseryMouthBlock.GLOW) == 1, "The mouth should show the seed");
            letFall(minecraft, new ItemStack(NurseryContent.STAR_SEED), true);
        });
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(lying(minecraft, NurseryContent.STAR_SEED) == 1, "A second seed should be left lying");
            sweep(minecraft);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.SALT, 4));
        });
        view(context, server, 5, 3, 6, "nursery-seeded");
        aimMouth(context, server);
        rightClick(context);
        context.waitTicks(4);
        expect(overlay(context).contains("until it is lit"), "A cold seed should refuse salt, not: " + overlay(context));
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        rightClick(context);
        context.waitFor(client -> client.gui.screen() instanceof StarScreen);
        expect(lines(context).contains("cold"), "Its screen should tell of a cold seed: " + lines(context));
        context.waitTicks(20);
        context.takeScreenshot("star-screen-seed");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitFor(client -> client.gui.screen() == null);
    }

    private static void aimMouth(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 2.5, FLAT_FEET, 2.5, 1, FLAT_FEET - 0.5, 1, 10);
    }

    private static void checkKindling(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            expect(lance(minecraft).lack() == KindlingLanceTile.Lack.ENERGY && !lance(minecraft).isBeaming(), "With nothing given it should want energy, not " + lance(minecraft).lack());
            minecraft.overworld().setBlockAndUpdate(SOURCE, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        });
        waitFor(context, server, 100, "With energy it should want Fiery", minecraft -> lance(minecraft).lack() == KindlingLanceTile.Lack.FIERY);
        int given = server.computeOnServer(minecraft ->
        {
            expect(lance(minecraft).receive(EssenceRegistry.VOID, 100) == 0, "The lance should take nothing but Fiery");
            return lance(minecraft).receive(EssenceRegistry.FIERY, 100_000);
        });
        expect(given == StarBalance.KINDLING_FIERY_MAX * StarBalance.LANCE_KEPT_TICKS, "It should take Fiery up to what it holds, not " + given);
        waitFor(context, server, 40, "With both its beam should light", minecraft -> lance(minecraft).isBeaming());
        context.waitTicks(20);
        view(context, server, 5, 2, 6, "nursery-beam");
        // The Fiery it was given runs out, and the seed cools faster than it warmed
        waitFor(context, server, 400, "Its beam should falter once its Fiery is gone", minecraft -> !lance(minecraft).isBeaming());
        double reached = server.computeOnServer(minecraft -> star(minecraft).kindled());
        expect(reached > 100.0 / StarBalance.KINDLING_TICKS, "The seed should have warmed, not only to " + reached);
        context.waitTicks(10);
        double after = server.computeOnServer(minecraft -> star(minecraft).kindled());
        expect(after < reached - 20.0 / StarBalance.KINDLING_TICKS, "It should cool without the beam: " + reached + " to " + after);
        waitFor(context, server, 400, "It should cool to nothing and no further", minecraft -> star(minecraft).kindled() == 0);
        server.runOnServer(minecraft -> expect(star(minecraft) != null && told(minecraft).contains("cold"), "The seed should be there still, cold: " + told(minecraft)));
    }

    private static void checkLighting(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute positioned 0 " + LANCE.getY() + " 0 run voidheart star free");
        server.runOnServer(minecraft -> star(minecraft).kindleTo(1 - 60.0 / StarBalance.KINDLING_TICKS, Stars.now(minecraft)));
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(told(minecraft).contains("blazes"), "It should tell it is close: " + told(minecraft)));
        waitFor(context, server, 100, "The seed should take light", minecraft -> star(minecraft).lit());
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockState(LANCE.below(NurseryLayout.HEIGHT)).getValue(NurseryMouthBlock.GLOW) == 1, "Its mouth should wait for the star to open"));
        context.waitTicks(StarIgnition.TICKS);
        server.runOnServer(minecraft ->
        {
            expect(!lance(minecraft).isBeaming(), "Its beam should stop once the star is lit");
            expect(lance(minecraft).spaceFor(EssenceRegistry.FIERY) == 0, "Its lance should take no more Fiery");
            expect(minecraft.overworld().getBlockState(LANCE.below(NurseryLayout.HEIGHT)).getValue(NurseryMouthBlock.GLOW) == 2, "The mouth should show the star");
            expect(told(minecraft).equals("A young star, even in all things"), "It should be told in words: " + told(minecraft));
        });
        view(context, server, 6, 4, 7, "nursery-lit");
        server.runCommand("time set midnight");
        view(context, server, 6, 4, 7, "nursery-lit-night");
        server.runCommand("time set noon");
    }

    /** A lit star takes nothing more until its owner has learned to breed one. */
    private static void checkUnlearned(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            expect(sluice(minecraft, Direction.NORTH).spaceFor(EssenceRegistry.FIERY) == 0, "A sluice should pass nothing before its star's owner learned to breed");
            letFall(minecraft, new ItemStack(VoidHeartItems.SEETHING_STEEL_INGOT, 2), true);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.SALT, 4));
        });
        aimMouth(context, server);
        rightClick(context);
        context.waitTicks(4);
        expect(overlay(context).equals(translated("nursery.unlearned")), "Salt should be refused for want of its research, not: " + overlay(context));
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(lying(minecraft, VoidHeartItems.SEETHING_STEEL_INGOT) == 2 && star(minecraft).step(Sin.WRATH) == 0, "Nor should it take a sin");
            sweep(minecraft);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            knowledge(minecraft).grant(id("per_aspera"));
            expect(sluice(minecraft, Direction.NORTH).spaceFor(EssenceRegistry.FIERY) > 0, "Learned, its sluices should pass");
        });
    }

    private static String translated(String key)
    {
        return net.minecraft.locale.Language.getInstance().getOrDefault("voidheart." + key);
    }

    private static void checkSluices(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var sluice = sluice(minecraft, Direction.NORTH);
            expect(sluice.receive(EssenceRegistry.FIERY, 100_000) <= StarBalance.SLUICE_KEEPS, "A sluice should pass only so much at once");
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var sluice = sluice(minecraft, Direction.NORTH);
            int passed = sluice.receive(EssenceRegistry.FIERY, 100_000);
            expect(passed == StarBalance.SLUICE_KEEPS, "Left a while it should have saved up " + StarBalance.SLUICE_KEEPS + ", not " + passed);
            expect(sluice.receive(EssenceRegistry.FIERY, 100_000) == 0, "And pass no more in the same tick");
            expect(star(minecraft).trait(StarTrait.HEAT) > 0, "Fiery should draw the star hot");
            minecraft.overworld().setBlockAndUpdate(SLUICE.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            expect(sluice(minecraft, Direction.NORTH).spaceFor(EssenceRegistry.FIERY) == 0, "A signal should shut the sluice");
            expect(sluice(minecraft, Direction.SOUTH).spaceFor(EssenceRegistry.FIERY) > 0, "And leave the others open");
            minecraft.overworld().setBlockAndUpdate(SLUICE.below(), Blocks.DIRT.defaultBlockState());
        });
    }

    /** A relay hung over a sluice pours what a storage holds into the star, by itself. */
    private static void checkRelay(ClientGameTestContext context, TestServerContext server)
    {
        double before = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            level.setBlockAndUpdate(STORAGE, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            ((RavenousStorageTile) level.getBlockEntity(STORAGE)).receive(EssenceRegistry.SUFFERING, 20_000);
            return star(minecraft).trait(StarTrait.VOICE);
        });
        waitFor(context, server, 300, "A relay should pour Suffering through the sluice", minecraft -> star(minecraft).trait(StarTrait.VOICE) > before + 0.01);
        view(context, server, -7, 3, 5, "nursery-relay");
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().removeBlock(RELAY, false);
            minecraft.overworld().removeBlock(STORAGE, false);
            sweep(minecraft);
        });
    }

    private static void checkSins(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> letFall(minecraft, new ItemStack(VoidHeartItems.SEETHING_STEEL_INGOT, 24), true));
        waitFor(context, server, 60, "Steel thrown in should sink", minecraft -> star(minecraft).step(Sin.WRATH) == 2);
        server.runOnServer(minecraft ->
        {
            expect(lying(minecraft, VoidHeartItems.SEETHING_STEEL_INGOT) == 0, "None of it should be left");
            expect(told(minecraft).contains("Wrath runs through it"), "It should tell of its sin: " + told(minecraft));
            letFall(minecraft, new ItemStack(Blocks.COBBLESTONE, 8), true);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.SALT, 4));
            player(minecraft).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        });
        aimMouth(context, server);
        rightClick(context);
        waitFor(context, server, 20, "Salt used on the mouth should wash its sin", minecraft -> star(minecraft).step(Sin.WRATH) == 1);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).getMainHandItem().getCount() == 3, "It should cost one salt, leaving 3, not " + player(minecraft).getMainHandItem().getCount());
            expect(lying(minecraft, Blocks.COBBLESTONE.asItem()) == 8, "What a star doesn't want should lie on the mouth");
            sweep(minecraft);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        aimFrom(context, server, 2.5, FLAT_FEET, 2.5, 0.5, LANCE.getY() + 0.5, 0.5, 10);
        rightClick(context);
        context.waitTicks(4);
        expect(overlay(context).contains("A young star"), "Its lance used should tell how the star fares, not: " + overlay(context));
        aimMouth(context, server);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(4);
        rightClick(context);
        context.waitTicks(4);
        context.getInput().releaseKey(options -> options.keyShift);
        expect(overlay(context).contains("no covenant"), "Sneaking should try to open it to a covenant, not: " + overlay(context));
        server.runOnServer(minecraft ->
        {
            var stranger = new UUID(7, 7);
            expect(!Stars.get(minecraft).mayUse(minecraft, stranger, player(minecraft).getUUID()), "A stranger should have no say in it");
        });
    }

    /** An empty hand on the mouth opens its screen, which keeps up with the star, fits every window and shuts once its player is far off. */
    private static void checkScreen(ClientGameTestContext context, TestServerContext server)
    {
        aimMouth(context, server);
        rightClick(context);
        context.waitFor(client -> client.gui.screen() instanceof StarScreen);
        expect(seen(context).sharing() == StarPayloads.Sharing.NO_COVENANT, "With no covenant there should be nobody to open it to, not " + seen(context).sharing());
        expect(lines(context).contains("Wrath"), "Its screen should tell of its sin: " + lines(context));
        server.runOnServer(minecraft ->
        {
            star(minecraft).setTrait(StarTrait.HEAT, 0.95);
            star(minecraft).setTrait(StarTrait.WEIGHT, -0.95);
            star(minecraft).setTrait(StarTrait.VOICE, 0.95);
            Stars.get(minecraft).setDirty();
        });
        String before = lines(context);
        context.waitTicks(30);
        expect(!lines(context).equals(before), "Its screen should keep up with the star, still: " + lines(context));
        for (int[] size : new int[][] { { 640, 480, 2 }, { 960, 720, 3 }, { 854, 480, 2 }, { 1280, 720, 2 }, { 1920, 1080, 2 } })
        {
            resize(context, size[0], size[1], size[2]);
            context.getInput().setCursorPos(size[0] / 2.0, size[1] / 2.0);
            context.waitTicks(80);
            context.takeScreenshot("star-screen-" + size[0] / size[2] + "x" + size[1] / size[2]);
        }
        resize(context, 1280, 720, 2);
        for (int[] corner : new int[][] { { 4, 4 }, { 1270, 700 } })
        {
            context.getInput().setCursorPos(corner[0], corner[1]);
            context.waitTicks(40);
            context.takeScreenshot("star-screen-drift-" + (corner[0] < 100 ? "nw" : "se"));
        }
        server.runCommand("tp @a 40.5 " + FLAT_FEET + " 0.5");
        context.waitFor(client -> client.gui.screen() == null);
        waitFor(context, server, 200, "A star far out in all three should be known of", minecraft -> player(minecraft).getAdvancements()
                .getOrStartProgress(minecraft.getAdvancements().get(id("star_far"))).isDone());
        server.runOnServer(minecraft ->
        {
            for (var trait : StarTrait.values())
                star(minecraft).setTrait(trait, 0);
        });
    }

    /** Opened to a covenant from its screen, a mate has a say in it, and none once it is shut again. */
    private static void checkMates(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(), "no covenant was founded");
        });
        aimMouth(context, server);
        rightClick(context);
        context.waitFor(client -> client.gui.screen() instanceof StarScreen);
        expect(seen(context).sharing() == StarPayloads.Sharing.KEPT, "It should be its owner's to open, not " + seen(context).sharing());
        var plate = context.computeOnClient(client -> ((StarScreen) client.gui.screen()).sharePosition());
        hover(context, plate);
        context.takeScreenshot("star-screen-open-hint");
        click(context, plate);
        context.waitFor(client -> seen(client).sharing() == StarPayloads.Sharing.OPENED, 60);
        hover(context, plate);
        context.takeScreenshot("star-screen-opened");
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            expect(Stars.get(minecraft).mayUse(minecraft, MATE, self), "A mate should be let at it");
        });
        click(context, plate);
        context.waitFor(client -> seen(client).sharing() == StarPayloads.Sharing.KEPT, 60);
        server.runOnServer(minecraft -> expect(!Stars.get(minecraft).mayUse(minecraft, MATE, player(minecraft).getUUID()), "Kept again, a mate should have no say in it"));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitFor(client -> client.gui.screen() == null);
        server.runOnServer(minecraft -> expect(Covenants.get(minecraft).change(book -> book.eject(player(minecraft).getUUID(), MATE)).done(), "the mate could not be sent away"));
    }

    private static StarPayloads.Told seen(ClientGameTestContext context)
    {
        return context.computeOnClient(NurseryClientTest::seen);
    }

    private static StarPayloads.Told seen(net.minecraft.client.Minecraft client)
    {
        return ((StarScreen) client.gui.screen()).told();
    }

    private static String lines(ClientGameTestContext context)
    {
        return String.join(" / ", seen(context).lines().stream().map(line -> line.getString()).toList());
    }

    /** All four sluices at once choke it: it trembles, flares at whoever stands near, breaks nothing, and shuts a while. */
    private static void checkFlare(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> star(minecraft).setTrait(StarTrait.HEAT, -1));
        aimFrom(context, server, 4.5, FLAT_FEET, 4.5, 0.5, FLAT_FEET, 0.5, 10);
        boolean trembled = false;
        boolean flared = false;
        for (int tick = 0; tick < 600 && !flared; tick++)
        {
            server.runOnServer(minecraft ->
            {
                for (var side : Direction.Plane.HORIZONTAL)
                    sluice(minecraft, side).receive(EssenceRegistry.FIERY, 100_000);
            });
            context.waitTick();
            trembled |= server.computeOnServer(minecraft -> told(minecraft).contains("trembles"));
            flared = server.computeOnServer(minecraft -> star(minecraft).shut(Stars.now(minecraft)));
        }
        expect(trembled, "Overfed it should tremble first");
        expect(flared, "Overfed it should flare");
        context.waitTicks(4);
        context.takeScreenshot("nursery-flare");
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).hasEffect(VoidHeartEffects.RADIANT), "Its flare should reach whoever stands near");
            expect(lance(minecraft).isFormed(), "And break nothing");
            expect(sluice(minecraft, Direction.NORTH).spaceFor(EssenceRegistry.FIERY) == 0, "And shut its mouth");
            expect(told(minecraft).contains("shut against its flare"), "It should tell so: " + told(minecraft));
            player(minecraft).removeAllEffects();
            heal(minecraft);
        });
        server.runCommand("gamemode creative @a");
    }

    private static void checkBlueprint(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            expect(!knowledge(minecraft).knowsBlueprint(Blueprints.AD_ASTRA), "Nobody should know of it before a pilgrim falls");
            PilgrimState.get(minecraft).see(player(minecraft).getUUID(), ShoresPilgrim.WEEPER);
        });
        waitFor(context, server, 200, "Whoever saw a pilgrim fall should learn of it", minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.AD_ASTRA));
    }

    /** Its blocks and seed in the hotbar, and its research on the star's face. */
    private static void checkResearch(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, false);
        server.runOnServer(minecraft ->
        {
            var items = new net.minecraft.world.level.ItemLike[] { NurseryContent.STAR_SEED, NurseryContent.NURSERY_KERB, NurseryContent.NURSERY_SLUICE, NurseryContent.NURSERY_RIB, NurseryContent.KINDLING_LANCE };
            for (int slot = 0; slot < items.length; slot++)
                player(minecraft).getInventory().setItem(slot, new ItemStack(items[slot]));
        });
        // The mouth in sight, for its tooltip
        aimFrom(context, server, 3.5, FLAT_FEET, 6, 1, FLAT_FEET - 0.5, 1, 40);
        context.takeScreenshot("nursery-items");
        aimFrom(context, server, 2.5, FLAT_FEET, 2.5, 1, FLAT_FEET - 0.5, 1, 40);
        context.takeScreenshot("nursery-tooltip");

        var research = id("ad_astra");
        server.runCommand("clear @a");
        for (var before : new String[] { "rubicon", "orichalcum", "rubrum_pearls" })
            server.runCommand("execute as @a run voidheart research grant voidheart:" + before);
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 10.5 0 10");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            minecraft.overworld().setBlockAndUpdate(LECTERN, Blocks.LECTERN.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
            useOn(player, LECTERN);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
        server.runOnServer(minecraft -> useOn(player(minecraft), LECTERN));
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(20);
        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).eyePosition()));
        context.waitTicks(35);
        context.waitFor(client -> ((ResearchScreen) client.gui.screen()).isShown(research), 100);
        context.takeScreenshot("nursery-star-face");
        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).nodePosition(research)));
        context.waitTicks(20);
        context.takeScreenshot("nursery-research");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);

        // Lighting a star comes before breeding one
        var breeding = id("per_aspera");
        server.runOnServer(minecraft -> expect(knowledge(minecraft).getCompleted().contains(breeding), "The test should have learned " + breeding));
        server.runOnServer(minecraft -> knowledge(minecraft).grant(research));
        context.waitTicks(5);
        server.runOnServer(minecraft -> useOn(player(minecraft), LECTERN));
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(20);
        if (!context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).isShown(breeding)))
            click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).eyePosition()));
        context.waitTicks(35);
        context.waitFor(client -> ((ResearchScreen) client.gui.screen()).isShown(breeding), 100);
        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).nodePosition(breeding)));
        context.waitTicks(20);
        context.takeScreenshot("nursery-research-breeding");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
    }

    private static void checkReload(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 100, "The nursery should stand formed in the world opened again", minecraft -> minecraft.overworld().getBlockEntity(LANCE) instanceof KindlingLanceTile lance && lance.isFormed());
        server.runOnServer(minecraft ->
        {
            var star = star(minecraft);
            expect(star != null && star.lit(), "The star should burn still");
            expect(star.way(StarTrait.WEIGHT) == -1 && star.step(Sin.WRATH) == 1, "As it was: " + told(minecraft));
            expect(player(minecraft).getUUID().equals(lance(minecraft).starOwner()), "The lance should open onto it still");
        });
    }

    /** Its lance broken, the mouth shuts and every block drops itself, while the star goes on. */
    private static void checkDrops(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.destroyBlock(LANCE, true);
            for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
                expect(level.getBlockState(LANCE.offset(NurseryLayout.mouth(spot))).isAir(), "Its mouth should be gone with its lance");
            for (var placed : NurseryLayout.parts())
            {
                expect(level.getBlockState(LANCE.offset(placed.offset())) == NurseryContent.block(placed.part().kind()).defaultBlockState(), placed + " should be loose");
                level.destroyBlock(LANCE.offset(placed.offset()), true);
            }
            expect(lying(minecraft, NurseryContent.KINDLING_LANCE.asItem()) == 1, "The lance should drop itself");
            for (var kind : NurseryLayout.Kind.values())
            {
                long stood = NurseryLayout.parts().stream().filter(placed -> placed.part().kind() == kind).count();
                int dropped = lying(minecraft, NurseryContent.block(kind).asItem());
                expect(dropped == stood, "It should drop its " + stood + " " + kind + ", not " + dropped);
            }
            expect(star(minecraft).lit(), "The star should burn on without it");
        });
    }
}
