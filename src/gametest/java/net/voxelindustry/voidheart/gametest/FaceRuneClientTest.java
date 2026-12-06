package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.rune.ComplexRender;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.rune.RuneGates;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.face.FaceInscribing;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Runes graved on block faces, for a survival player: graving one by sneaking with its slate pays ink and experience and keeps the slate, while a player
 * short of ink or a Greater rune with no room is refused; then each trigger answering a zombie and never its owner (Tread on a floor, Approach and Signal
 * on walls, Harm when the zombie strikes the owner) and Gaze healing the owner who looks at an Offering. Each answer draws the rune's charge; a spent rune
 * goes dark and keeps still, a relay fills it again, and breaking its block, or its block vanishing, erases it. Runes naming a target act on the world when
 * signalled: Contravoid breaks the block before it, Fiery smelts sand to glass and raw iron lying there to an ingot, and Offering grows wheat, while a lone
 * Suffering rune on blocks is refused. Such a rune also answers its owner, who breaks a block by walking up to an Approach rune.
 */
public class FaceRuneClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TICKS = 1200;
    private static final int KEPT_CHARGE = 37;
    private static final int Y = FLAT_FEET;
    private static final int G = FLAT_GROUND;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runCommand("fill -4 " + G + " -6 100 " + G + " 10 stone");
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                graving(context, server);
                tread(context, server);
                approach(context, server);
                signal(context, server);
                harm(context, server);
                gaze(context, server);
                relay(context, server);
                erasing(context, server);
                blocks(context, server);
                owners(context, server);
                items(context, server);
                keptByChunk(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void graving(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.OFFERING, Glyph.TOUCH, Glyph.APPROACH);
        int ink = RuneBalance.FACE_INK + Glyph.TOUCH.shape().size() + Glyph.APPROACH.shape().size();
        var block = new BlockPos(0, G, 0);
        tp(server, 0.5, Y, 2.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, slate(rune));
            player.getInventory().setSelectedSlot(0);
            player.giveExperienceLevels(RuneBalance.ELEMENT_EXPERIENCE + 2);
            player.setShiftKeyDown(true);
            useOn(player, block);
            expect(laid(minecraft).complexes().isEmpty(), "Graving before Graven Faces should be refused");
        });
        context.waitTicks(2);
        expect(overlay(context).contains("Graven Faces"), "A graving refused for research should name it, got " + overlay(context));
        server.runOnServer(minecraft ->
        {
            knowledge(minecraft).grant(RuneGates.GRAVEN_FACES);
            useOn(player(minecraft), block);
            player(minecraft).setShiftKeyDown(false);
            expect(laid(minecraft).complexes().isEmpty(), "Graving with no ink should be refused");
        });
        context.waitTicks(2);
        expect(overlay(context).contains("lack"), "A refused graving should say what is lacking, got " + overlay(context));

        // Graved as a player does: sneaking and using the slate in hand on the floor's top face
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(1, new ItemStack(RuneContent.GRAVING_INK, ink + 2)));
        aimCamera(server, 0.5, Y, 2.5, 0.5, G + 1, 0.5);
        context.waitTicks(3);
        // Held still, so the rune can't answer its owner standing by before its first charge is read; the player's input still goes through
        server.runCommand("tick freeze");
        try
        {
            context.getInput().holdKey(options -> options.keyShift);
            try
            {
                context.waitTicks(3);
                context.getInput().pressKey(options -> options.keyUse);
                context.waitTicks(3);
            }
            finally
            {
                // Let go of sneak however it ends, so the tests after this one walk upright
                context.getInput().releaseKey(options -> options.keyShift);
            }
            context.waitTicks(2);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(laid(minecraft).complexes().size() == 1, "The rune should be graved on the face");
                var graved = laid(minecraft).complexes().getFirst();
                var face = graved.nodes().getFirst().faces().getFirst();
                expect(face.block().equals(block) && face.facing() == Direction.UP, "It should lie on the face used, lies on " + face);
                expect(player.getInventory().getItem(1).getCount() == 2, "Graving should take " + ink + " ink, left " + player.getInventory().getItem(1).getCount());
                expect(player.experienceLevel == 2, "Graving an Offering should take its levels, left " + player.experienceLevel);
                expect(player.getMainHandItem().is(RuneContent.slate(SlateSize.LESSER)), "The slate should stay in hand as a template");
                expect(laid(minecraft).power(graved.id()).charge(Glyph.OFFERING) == RuneBalance.FACE_START_CHARGE,
                        "A graved rune should hold its first charge, holds " + laid(minecraft).power(graved.id()).charge(Glyph.OFFERING));
            });
        }
        finally
        {
            server.runCommand("tick unfreeze");
        }
        // The slate held in first person would hide the floor it looks down at
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, ItemStack.EMPTY));
        aimFrom(context, server, 0.5, Y + 1.5, 2.5, 0.5, G + 1, 0.5, 10);
        context.takeScreenshot("face-rune-graved");

        // Atop a lone pillar a Greater rune has no 2x2 faces to lie on
        server.runCommand("setblock 4 " + Y + " 0 stone");
        var greater = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.FACE, Glyph.FIERY, Glyph.BURST, Glyph.TREAD);
        tp(server, 4.5, Y + 1, 2.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, slate(greater));
            player.setShiftKeyDown(true);
            useOn(player, new BlockPos(4, Y, 0));
            player.setShiftKeyDown(false);
            expect(laid(minecraft).complexes().size() == 1, "A Greater rune with no room should not be graved");
        });
        context.waitTicks(2);
        expect(overlay(context).contains("no room"), "It should say there is no room, got " + overlay(context));
        aimFrom(context, server, 4.5, Y + 2, 2.5, 4.5, Y + 1, 0.5, 5);
        context.takeScreenshot("face-rune-no-room");
        reset(server);
    }

    private static void tread(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD);
        int id = grave(server, rune, new BlockPos(10, G, 0), Direction.UP);

        tp(server, 10.5, Y, 0.5);
        context.waitTicks(12);
        expect(!server.computeOnServer(minecraft -> player(minecraft).isOnFire()), "Tread should not answer its owner");
        expect(charge(server, id, Glyph.FIERY) == RuneBalance.FACE_START_CHARGE, "Its owner treading should draw nothing");

        tp(server, 10.5, Y, 4.5);
        var zombie = zombie(server, 10.5, 0.5);
        waitFor(context, server, 20, "Tread should set the zombie stepping on it alight", minecraft -> living(minecraft, zombie).isOnFire());
        expect(charge(server, id, Glyph.FIERY) == RuneBalance.FACE_START_CHARGE - RuneBalance.castCost(rune), "An answer should draw its cost");
        aimFrom(context, server, 10.5, Y + 1, 4.5, 10.5, G + 1, 0.5, 2);
        context.takeScreenshot("face-rune-tread");

        // Spent, it goes dark and keeps still
        server.runOnServer(minecraft ->
        {
            living(minecraft, zombie).clearFire();
            laid(minecraft).power(id).set(Glyph.FIERY, 0);
            laid(minecraft).powerChanged(minecraft.overworld(), id);
            expect(laid(minecraft).dark().contains(id), "A spent rune should be dark");
        });
        context.waitTicks(20);
        expect(!server.computeOnServer(minecraft -> living(minecraft, zombie).isOnFire()), "A spent rune should not answer");
        context.takeScreenshot("face-rune-dark");
        reset(server);
    }

    private static void approach(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 20 " + Y + " 0 20 " + (Y + 1) + " 0 stone");
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.STILLNESS, Glyph.BOLT, Glyph.APPROACH);
        grave(server, rune, new BlockPos(20, Y, 0), Direction.EAST);
        tp(server, 24.5, Y, 6.5);
        var zombie = zombie(server, 23.5, 0.5);
        waitFor(context, server, 40, "Approach should pin the zombie with a bolt", minecraft -> living(minecraft, zombie).hasEffect(RuneContent.PINNED));
        aimFrom(context, server, 24.5, Y + 1, 4.5, 20.9, Y + 0.5, 0.5, 2);
        context.takeScreenshot("face-rune-approach");
        reset(server);
    }

    private static void signal(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 30 " + Y + " 0 30 " + (Y + 1) + " 0 stone");
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.BOLT, Glyph.SIGNAL);
        grave(server, rune, new BlockPos(30, Y, 0), Direction.EAST);
        tp(server, 32.5, Y, 6.5);
        var zombie = zombie(server, 36.5, 0.5);
        context.waitTicks(12);
        expect(!server.computeOnServer(minecraft -> living(minecraft, zombie).isOnFire()), "Signal should wait for redstone");
        server.runCommand("setblock 30 " + Y + " -1 redstone_block");
        waitFor(context, server, 40, "A rising signal should send a bolt into the zombie in front", minecraft -> living(minecraft, zombie).isOnFire());
        reset(server);
    }

    private static void harm(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.HARM);
        grave(server, rune, new BlockPos(40, G, 0), Direction.UP);
        tp(server, 40.5, Y, 2.5);
        var zombie = zombie(server, 41.5, 0.5);
        context.waitTicks(5);
        expect(!server.computeOnServer(minecraft -> living(minecraft, zombie).isOnFire()), "Harm should wait for someone hurt");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            player(minecraft).hurtServer(level, level.damageSources().mobAttack(living(minecraft, zombie)), 1);
        });
        waitFor(context, server, 10, "Harm should answer the zombie that struck its owner", minecraft -> living(minecraft, zombie).isOnFire());
        server.runOnServer(GameTestKit::heal);
        reset(server);
    }

    private static void gaze(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 50 " + Y + " 0 50 " + (Y + 1) + " 0 stone");
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.OFFERING, Glyph.TOUCH, Glyph.GAZE);
        grave(server, rune, new BlockPos(50, Y, 0), Direction.EAST);
        // Too hungry to regenerate, so only the Gaze can heal the owner
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(8);
            player.getFoodData().setFoodLevel(6);
            player.getFoodData().setSaturation(0);
        });
        aimFrom(context, server, 52.5, Y, 0.5, 50.9, Y + 0.5, 0.5, 2);
        waitFor(context, server, 60, "Holding a look on an Offering Gaze should heal its owner", minecraft -> player(minecraft).getHealth() > 8);
        context.takeScreenshot("face-rune-gaze");
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            player(minecraft).getFoodData().setFoodLevel(20);
        });
        reset(server);
    }

    private static void relay(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD);
        int id = grave(server, rune, new BlockPos(60, G, 0), Direction.UP);
        server.runOnServer(minecraft ->
        {
            laid(minecraft).power(id).set(Glyph.FIERY, 0);
            laid(minecraft).powerChanged(minecraft.overworld(), id);
            var level = minecraft.overworld();
            level.setBlockAndUpdate(new BlockPos(60, Y, 4), VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            var stored = new EssenceStorage(EssenceRegistry.FIERY, RavenousStorageTile.CAPACITY);
            stored.fill(EssenceRegistry.FIERY, RavenousStorageTile.CAPACITY);
            var stack = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
            stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, stored);
            var pos = new BlockPos(63, Y, 6);
            level.setBlockAndUpdate(pos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            VoidHeartBlocks.RAVENOUS_STORAGE.setPlacedBy(level, pos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState(), null, stack);
        });
        tp(server, 57.5, Y, 6.5);
        waitFor(context, server, 200, () -> "A relay should fill the spent rune, it holds " + charge(server, id, Glyph.FIERY),
                minecraft -> laid(minecraft).power(id).charge(Glyph.FIERY) >= RuneBalance.castCost(rune));
        expect(server.computeOnServer(minecraft -> !laid(minecraft).dark().contains(id)), "A filled rune should light again");
        expect(charge(server, id, Glyph.FIERY) <= FacePower.capacity(1), "It should never hold more than its capacity");
        aimFrom(context, server, 57.5, Y + 1, 6.5, 60.5, G + 1, 0.5, 5);
        context.takeScreenshot("face-rune-relay");
        reset(server);
    }

    private static void erasing(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD);
        var broken = new BlockPos(66, G, 0);
        grave(server, rune, broken, Direction.UP);
        tp(server, 66.5, Y, 2.5);
        server.runOnServer(minecraft ->
        {
            player(minecraft).gameMode.destroyBlock(broken);
            expect(laid(minecraft).complexes().isEmpty(), "Breaking the block should erase its rune");
        });

        var vanished = new BlockPos(68, G, 0);
        grave(server, rune, vanished, Direction.UP);
        server.runCommand("setblock 68 " + G + " 0 air");
        waitFor(context, server, 2 * RuneBalance.FACE_SCAN_TICKS + 2, "A rune whose block is gone should be erased", minecraft -> laid(minecraft).complexes().isEmpty());
    }

    private static void blocks(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 80 " + Y + " 0 80 " + Y + " 4 stone");
        tp(server, 83.5, Y, 6.5);
        var breaker = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.CONTRAVOID, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        int breakerId = grave(server, breaker, new BlockPos(80, Y, 0), Direction.EAST);
        var smelter = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        grave(server, smelter, new BlockPos(80, Y, 2), Direction.EAST);
        var grower = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        grave(server, grower, new BlockPos(80, Y, 4), Direction.EAST);
        server.runCommand("setblock 81 " + Y + " 0 cobblestone");
        server.runCommand("setblock 81 " + Y + " 2 sand");
        server.runCommand("setblock 81 " + G + " 4 farmland");
        server.runCommand("setblock 81 " + Y + " 4 wheat[age=0]");
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(new BlockPos(81, Y, 0)).is(Blocks.COBBLESTONE)), "Nothing should act before the signal");

        server.runCommand("fill 79 " + Y + " 0 79 " + Y + " 4 redstone_block");
        waitFor(context, server, 20, "Contravoid on blocks should break the cobblestone in front", minecraft -> minecraft.overworld().getBlockState(new BlockPos(81, Y, 0)).isAir());
        waitFor(context, server, 20, "Fiery on blocks should smelt the sand to glass", minecraft -> minecraft.overworld().getBlockState(new BlockPos(81, Y, 2)).is(Blocks.GLASS));
        waitFor(context, server, 20, "Offering on blocks should grow the wheat",
                minecraft -> minecraft.overworld().getBlockState(new BlockPos(81, Y, 4)).getValue(CropBlock.AGE) > 0);
        expect(charge(server, breakerId, Glyph.CONTRAVOID) == RuneBalance.FACE_START_CHARGE - RuneBalance.castCost(breaker), "Breaking should draw the cost");
        aimFrom(context, server, 83.5, Y + 1, 2.5, 80.9, Y + 0.5, 2.5, 5);
        context.takeScreenshot("face-rune-blocks");

        // Fiery lights a campfire, and Stillness holds sand up once what bore it is gone
        server.runCommand("fill 80 " + Y + " 6 80 " + Y + " 8 stone");
        grave(server, smelter, new BlockPos(80, Y, 6), Direction.EAST);
        var holder = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.STILLNESS, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        grave(server, holder, new BlockPos(80, Y, 8), Direction.EAST);
        server.runCommand("setblock 81 " + Y + " 6 campfire[lit=false]");
        server.runCommand("setblock 81 " + Y + " 8 sand");
        context.waitTicks(5);
        server.runCommand("fill 79 " + Y + " 6 79 " + Y + " 8 redstone_block");
        waitFor(context, server, 20, "Fiery on blocks should light the campfire",
                minecraft -> minecraft.overworld().getBlockState(new BlockPos(81, Y, 6)).getValue(net.minecraft.world.level.block.CampfireBlock.LIT));
        context.waitTicks(RuneBalance.FACE_SCAN_TICKS + 2);
        server.runCommand("setblock 81 " + G + " 8 air");
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(new BlockPos(81, Y, 8)).is(Blocks.SAND)),
                "Stillness on blocks should hold the sand up with nothing under it");
        server.runCommand("fill 79 " + Y + " 6 81 " + Y + " 8 air");
        server.runCommand("setblock 81 " + G + " 8 grass_block");

        // Suffering moves what it takes along a complex's edges, so alone it is refused, even to a creative player who pays nothing
        server.runCommand("setblock 86 " + Y + " 0 stone");
        var mover = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            int before = laid(minecraft).complexes().size();
            var result = FaceInscribing.inscribe(player(minecraft), slate(mover), mover, new BlockPos(86, Y, 0), Direction.EAST);
            expect(result == InteractionResult.FAIL, "A lone Suffering rune on blocks should be refused, got " + result);
            expect(laid(minecraft).complexes().size() == before, "A refused lone Suffering rune should lay nothing");
        });
        server.runCommand("gamemode survival @a");
        context.waitTicks(2);
        expect(overlay(context).contains("nowhere to move"), "A lone Suffering rune should be refused for having nowhere to move, got " + overlay(context));
        reset(server);
    }

    private static void owners(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 83.5, Y, 14.5);
        server.runCommand("setblock 80 " + Y + " 8 stone");
        var breaker = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.CONTRAVOID, Glyph.TOUCH, Glyph.BLOCK, Glyph.APPROACH);
        grave(server, breaker, new BlockPos(80, Y, 8), Direction.EAST);
        server.runCommand("setblock 81 " + Y + " 8 cobblestone");
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(new BlockPos(81, Y, 8)).is(Blocks.COBBLESTONE)),
                "Nothing should act with no one near");

        tp(server, 82.5, Y, 8.5);
        waitFor(context, server, 20, "A rune acting on blocks should answer its owner approaching",
                minecraft -> minecraft.overworld().getBlockState(new BlockPos(81, Y, 8)).isAir());
        reset(server);
    }

    private static void items(ClientGameTestContext context, TestServerContext server)
    {
        var smelter = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.ITEM, Glyph.SIGNAL);
        grave(server, smelter, new BlockPos(90, G, 0), Direction.UP);
        tp(server, 92.5, Y, 2.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var item = new ItemEntity(level, 90.5, Y + 0.1, 0.5, new ItemStack(Items.RAW_IRON, 3));
            item.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(item);
        });
        context.waitTicks(10);
        server.runCommand("setblock 89 " + G + " 0 redstone_block");
        waitFor(context, server, 20, "Fiery on items should smelt the raw iron lying on it", minecraft ->
                minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(90, Y, 0)).inflate(1)).stream()
                        .anyMatch(item -> item.getItem().is(Items.IRON_INGOT) && item.getItem().getCount() == 3));
        reset(server);
    }

    /**
     * A rune is kept with the chunk under it: when that chunk unloads the rune sleeps, out of the level's list and the client's, and when it loads again the
     * rune comes back from the chunk's save with the charge it held.
     */
    private static void keptByChunk(ClientGameTestContext context, TestServerContext server)
    {
        var far = new BlockPos(2000, G, 0);
        tp(server, 2000.5, Y, 2.5);
        waitFor(context, server, CHUNK_TICKS, "The far chunk never loaded", minecraft -> minecraft.overworld().isLoaded(far));
        server.runCommand("setblock 2000 " + G + " 0 stone");
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.SIGNAL);
        int id = grave(server, rune, far, Direction.UP);
        server.runOnServer(minecraft ->
        {
            laid(minecraft).power(id).set(Glyph.FIERY, KEPT_CHARGE);
            laid(minecraft).powerChanged(minecraft.overworld(), id);
            var kept = minecraft.overworld().getChunkAt(far).getAttached(LaidComplexes.CHUNK);
            expect(kept != null && kept.complexes().stream().anyMatch(complex -> complex.id() == id), "The chunk under the rune should keep it, holds " + kept);
        });
        waitForClient(context, 40, "The client should be sent the rune with its chunk", minecraft -> shown(id));

        tp(server, 0.5, Y, 2.5);
        // Once its chunk unloads the rune sleeps, out of the level's list
        waitFor(context, server, CHUNK_TICKS, "The far chunk never unloaded, so its rune stayed in the level's list",
                minecraft -> laid(minecraft).power(id) == null && laid(minecraft).complexes().stream().noneMatch(complex -> complex.id() == id));
        server.runOnServer(minecraft -> expect(!minecraft.overworld().isLoaded(far), "The rune should only leave the list with its chunk"));
        waitForClient(context, 40, "The client should forget a rune whose chunk it let go", minecraft -> !shown(id));

        tp(server, 2000.5, Y, 2.5);
        waitFor(context, server, CHUNK_TICKS, "The rune never came back with its chunk",
                minecraft -> minecraft.overworld().isLoaded(far) && laid(minecraft).power(id) != null);
        expect(charge(server, id, Glyph.FIERY) == KEPT_CHARGE, "The rune should come back with the charge it held, holds " + charge(server, id, Glyph.FIERY));
        waitForClient(context, 40, "The client should be sent the rune again with its chunk", minecraft -> shown(id));

        server.runOnServer(minecraft -> laid(minecraft).lift(minecraft.overworld(), far, 8));
        server.runOnServer(minecraft -> expect(minecraft.overworld().getChunkAt(far).getAttached(LaidComplexes.CHUNK) == null,
                "A chunk whose last rune was lifted should keep nothing"));
        tp(server, 0.5, Y, 2.5);
        context.waitTicks(10);
    }

    private static boolean shown(int id)
    {
        return ComplexRender.shown().stream().anyMatch(complex -> complex.id() == id);
    }

    private static int grave(TestServerContext server, Rune rune, BlockPos block, Direction side)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            boolean survival = !player.isCreative();
            if (survival)
                minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "gamemode creative " + player.getScoreboardName());
            var result = FaceInscribing.inscribe(player, slate(rune), rune, block, side);
            if (survival)
                minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "gamemode survival " + player.getScoreboardName());
            expect(result == InteractionResult.SUCCESS, "The rune should be graved on " + block + " " + side + ", got " + result);
            return laid(minecraft).complexes().getLast().id();
        });
    }

    private static void reset(TestServerContext server)
    {
        clearScene(server);
        server.runOnServer(minecraft ->
        {
            var laid = laid(minecraft);
            laid.lift(minecraft.overworld(), new BlockPos(35, G, 0), 64);
        });
    }

    private static ItemStack slate(Rune rune)
    {
        var slate = new ItemStack(RuneContent.slate(rune.slate()));
        slate.set(VoidHeartDataComponents.RUNE, rune);
        return slate;
    }

    private static UUID zombie(TestServerContext server, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, Y, z);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    private static int charge(TestServerContext server, int id, Glyph element)
    {
        return server.computeOnServer(minecraft -> laid(minecraft).power(id).charge(element));
    }

    private static LaidComplexes laid(MinecraftServer minecraft)
    {
        return LaidComplexes.get(minecraft.overworld());
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the creature " + id + " to be there");
        return living;
    }
}
