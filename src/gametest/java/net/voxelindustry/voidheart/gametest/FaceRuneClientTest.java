package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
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
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.FaceInscribing;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Runes graved on block faces, for a survival player: graving one by sneaking with its slate pays ink and essence and keeps the slate, while a player
 * short of ink or a Greater rune with no room is refused; then each trigger answering a zombie and never its owner (Tread on a floor, Approach and Signal
 * on walls, Harm when the zombie strikes the owner) and Gaze healing the owner who looks at an Offering. Each answer draws the rune's charge; a spent rune
 * goes dark and keeps still, a relay fills it again, and breaking its block, or its block vanishing, erases it. Runes naming a target act on the world when
 * signalled: Contravoid breaks the block before it, Fiery smelts sand to glass and raw iron lying there to an ingot, and Offering grows wheat, while a lone
 * Suffering rune on blocks is refused. Such a rune also answers its owner, who breaks a block by walking up to an Approach rune. Three Suffering runes in a
 * row hand two stacks of raw iron along through a barrel with room for only part of it, whose overflow merges into raw iron lying there, and the last
 * barrel ends with all of it.
 */
public class FaceRuneClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TICKS = 1200;
    private static final int KEPT_CHARGE = 37;
    /** Raw iron the middle barrel of the handoff holds before, and the two stacks of it carried in, each smaller than the room left beside it but not both. */
    private static final int   HELD        = 59;
    private static final int[] CARRIED     = {3, 4};
    /** Raw iron lying where the middle barrel's overflow lands, which the overflow merges into. */
    private static final int   LOOSE       = 10;
    private static final int Y = FLAT_FEET;
    private static final int G = FLAT_GROUND;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        int[] kept;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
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
                handoff(context, server, false);
                handoff(context, server, true);
                fanOut(context, server);
                unmade(context, server);
                keptByChunk(context, server);
                kept = beforeStop(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        afterStop(context, save, kept[0], kept[1]);
    }

    private static final BlockPos MIGRATED = new BlockPos(3000, FLAT_GROUND, 0);
    private static final BlockPos LAID_FAR = new BlockPos(4000, FLAT_GROUND, 0);

    /**
     * Before the world stops: one complex kept the old way by the level, its home chunk unloaded, and another laid far off in a chunk that is written as the
     * world stops. Returns their ids.
     */
    private static int[] beforeStop(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.SIGNAL);
        int migrated = server.computeOnServer(minecraft ->
        {
            expect(!minecraft.overworld().isLoaded(MIGRATED), "The old complex's chunk should not be loaded yet");
            return laid(minecraft).keepUnhomed(id -> new LaidComplex(id, List.of(new LaidComplex.Node(rune, List.of(new RuneFace(MIGRATED, Direction.UP)))), List.of()))
                    .id();
        });
        tp(server, LAID_FAR.getX() + 0.5, Y, 2.5);
        waitFor(context, server, CHUNK_TICKS, "The far chunk never loaded", minecraft -> minecraft.overworld().isLoaded(LAID_FAR));
        int far = server.computeOnServer(minecraft ->
        {
            int id = laid(minecraft).lay(minecraft.overworld(),
                    complex -> new LaidComplex(complex, List.of(new LaidComplex.Node(rune, List.of(new RuneFace(LAID_FAR, Direction.UP)))), List.of())).id();
            // The counter is on disk the moment laying returns, before the world saves or the chunk can be written, so no stop hands the id out again
            int stored = storedNext(minecraft);
            expect(stored > id, "The id counter on disk should be past the complex just laid, " + id + ", holds " + stored);
            return id;
        });
        tp(server, 0.5, Y, 2.5);
        context.waitTicks(10);
        return new int[] { migrated, far };
    }

    /**
     * After the world stops and opens again: a complex laid before the far one's chunk loads takes a new id, and the old complex moves into its chunk with
     * the level keeping its own copy until a later run reads the chunk back holding it.
     */
    private static void afterStop(ClientGameTestContext context, TestWorldSave save, int migrated, int far)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.SIGNAL);
        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            tp(server, 0.5, Y, 2.5);
            int near = server.computeOnServer(minecraft ->
            {
                expect(!minecraft.overworld().isLoaded(LAID_FAR), "The far complex's chunk should not be loaded yet");
                return laid(minecraft).lay(minecraft.overworld(),
                        id -> new LaidComplex(id, List.of(new LaidComplex.Node(rune, List.of(new RuneFace(new BlockPos(5, G, 5), Direction.UP)))), List.of())).id();
            });
            expect(near != far && near != migrated, "A complex laid after the stop should take a new id, took " + near);

            tp(server, MIGRATED.getX() + 0.5, Y, 2.5);
            waitFor(context, server, CHUNK_TICKS, "The old complex never came into its chunk", minecraft -> holds(minecraft, migrated));
            server.runOnServer(minecraft ->
            {
                var kept = minecraft.overworld().getChunkAt(MIGRATED).getAttached(LaidComplexes.CHUNK);
                expect(kept != null && kept.complexes().stream().anyMatch(complex -> complex.id() == migrated), "The chunk should take the old complex, holds " + kept);
                expect(laid(minecraft).keepsUnhomed(migrated), "The level should keep its copy while the chunk is unwritten");
            });
            tp(server, 0.5, Y, 2.5);
            waitFor(context, server, CHUNK_TICKS, "The old complex's chunk never unloaded", minecraft -> !holds(minecraft, migrated));
            tp(server, MIGRATED.getX() + 0.5, Y, 2.5);
            waitFor(context, server, CHUNK_TICKS, "The old complex never came back with its chunk", minecraft -> holds(minecraft, migrated));
            server.runOnServer(minecraft -> expect(laid(minecraft).keepsUnhomed(migrated), "A chunk read back in the run that moved the complex proves nothing"));

            tp(server, LAID_FAR.getX() + 0.5, Y, 2.5);
            waitFor(context, server, CHUNK_TICKS, "The far complex never came back with its chunk", minecraft -> holds(minecraft, far));
            server.runOnServer(minecraft -> expect(holds(minecraft, near), "The complex laid after the stop should still be there"));
            tp(server, 0.5, Y, 2.5);
        }
        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            tp(server, MIGRATED.getX() + 0.5, Y, 2.5);
            waitFor(context, server, CHUNK_TICKS, "The old complex was lost", minecraft -> holds(minecraft, migrated));
            server.runOnServer(minecraft -> expect(!laid(minecraft).keepsUnhomed(migrated), "A chunk read back in a later run should end the level's copy"));
        }
    }

    /** The id counter the overworld's complexes' saved data holds on disk now, read from that level's own file. */
    private static int storedNext(MinecraftServer minecraft)
    {
        var data = DimensionType.getStorageFolder(Level.OVERWORLD, minecraft.getWorldPath(LevelResource.ROOT)).resolve("data");
        var file = LaidComplexes.TYPE.id().withSuffix(".dat").resolveAgainst(data);
        expect(Files.exists(file), "The overworld's complexes should be saved at " + file);
        try
        {
            return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data").getIntOr("next", -1);
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean holds(MinecraftServer minecraft, int id)
    {
        return laid(minecraft).complexes().stream().anyMatch(complex -> complex.id() == id);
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
            // The Offering glyph is paid in its essence, from a storage carried
            var stored = new EssenceStorage(EssenceRegistry.OFFERING, RavenousStorageTile.CAPACITY);
            stored.fill(EssenceRegistry.OFFERING, RuneBalance.ELEMENT_ESSENCE + 50);
            var storage = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
            storage.set(VoidHeartDataComponents.ESSENCE_STORAGE, stored);
            player.getInventory().setItem(2, storage);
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
                var left = player.getInventory().getItem(2).get(VoidHeartDataComponents.ESSENCE_STORAGE);
                expect(left != null && left.amount() == 50, "Graving an Offering should take " + RuneBalance.ELEMENT_ESSENCE + " Offering, left " + left);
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
        // Offering on plants spends bone meal from the container it lies on
        var grower = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        var growerBarrel = new BlockPos(80, Y, 4);
        server.runCommand("setblock 80 " + Y + " 4 barrel[facing=east]");
        server.runOnServer(minecraft -> ((Container) minecraft.overworld().getBlockEntity(growerBarrel)).setItem(0, new ItemStack(Items.BONE_MEAL, 3)));
        grave(server, grower, growerBarrel, Direction.EAST);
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
        expect(server.computeOnServer(minecraft -> ((Container) minecraft.overworld().getBlockEntity(growerBarrel)).getItem(0).getCount()) < 3,
                "Growing the wheat should spend the barrel's bone meal");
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
     * A Suffering rune signalled lifts two stacks of raw iron off its face and carries them to the barrel under the next rune, which has room for only part
     * of them, so it stores some of each and lays the rest on top, where it merges into raw iron already lying a little aside, past a full stack lying right
     * where it is laid. That rune passes on all it was given, and never what the barrel held before nor the raw iron that lay there, to the barrel under the
     * last rune, laid far enough on that the last one never reaches back to what lies on the middle barrel. With the middle barrel full, all of it is laid
     * on top and merges into the raw iron there, and only as much as was laid goes on.
     */
    private static void handoff(ClientGameTestContext context, TestServerContext server, boolean full)
    {
        var first = new BlockPos(90, G, 6);
        var middle = first.east(2);
        var last = middle.east(4);
        // Whatever a run before left is cleared first: the barrels, and the redstone block, so the signal rises again
        for (var pos : List.of(first.west(), middle, last))
            server.runCommand("setblock " + pos.getX() + " " + G + " " + pos.getZ() + " stone");
        server.runCommand("setblock " + middle.getX() + " " + G + " " + middle.getZ() + " barrel[facing=up]");
        server.runCommand("setblock " + last.getX() + " " + G + " " + last.getZ() + " barrel[facing=up]");
        tp(server, 93.5, Y, 9.5);
        var sender = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.SIGNAL);
        var passer = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int held = full ? 0 : HELD;
        int cobbled = full ? 27 * 64 : 26 * 64;
        var lyingIds = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var barrel = (Container) level.getBlockEntity(middle);
            for (int slot = 0; slot < barrel.getContainerSize(); slot++)
                barrel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
            if (!full)
                barrel.setItem(barrel.getContainerSize() - 1, new ItemStack(Items.RAW_IRON, HELD));
            var nodes = List.of(new LaidComplex.Node(sender, List.of(new RuneFace(first, Direction.UP))),
                    new LaidComplex.Node(passer, List.of(new RuneFace(middle, Direction.UP))),
                    new LaidComplex.Node(passer, List.of(new RuneFace(last, Direction.UP))));
            var lines = List.of(new LaidComplex.Line(0, 1, between(first, middle)), new LaidComplex.Line(1, 2, between(middle, last)));
            laid(minecraft).lay(level, id -> new LaidComplex(id, nodes, lines),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, RuneBalance.FACE_START_CHARGE)));
            for (int count : CARRIED)
            {
                var item = new ItemEntity(level, first.getX() + 0.5, Y + 0.1, first.getZ() + 0.5, new ItemStack(Items.RAW_IRON, count));
                item.setDeltaMovement(Vec3.ZERO);
                // Kept from merging, so two stacks of one kind go into the middle barrel
                item.setUnlimitedLifetime();
                level.addFreshEntity(item);
            }
            // The overflow merges into this stack a little aside, while a full stack nearer, right where the overflow is laid, can take none of it
            var lying = new ItemEntity(level, middle.getX() + 0.9, Y + 0.05, middle.getZ() + 0.5, new ItemStack(Items.RAW_IRON, LOOSE));
            lying.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(lying);
            if (full)
                return new UUID[] { lying.getUUID(), null };
            var whole = new ItemEntity(level, middle.getX() + 0.5, Y + 0.05, middle.getZ() + 0.5, new ItemStack(Items.RAW_IRON, 64));
            whole.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(whole);
            return new UUID[] { lying.getUUID(), whole.getUUID() };
        });
        var lyingId = lyingIds[0];
        var wholeId = lyingIds[1];
        int carried = Arrays.stream(CARRIED).sum();
        int overflow = carried - (full ? 0 : Items.RAW_IRON.getDefaultMaxStackSize() - HELD);
        context.waitTicks(10);
        server.runCommand("setblock " + (first.getX() - 1) + " " + G + " " + first.getZ() + " redstone_block");
        // The overflow laid on the middle barrel merges into the raw iron lying there, as items lying together do, before the middle rune answers
        boolean merged = false;
        for (int tick = 0; tick < 40 && !merged; tick++)
        {
            merged = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var laid = level.getEntitiesOfClass(ItemEntity.class, new AABB(middle.above()),
                        item -> item.getItem().is(Items.RAW_IRON) && !item.getUUID().equals(lyingId) && !item.getUUID().equals(wholeId));
                for (var item : laid)
                    if (item.isAlive())
                        item.teleportTo(level, item.getX(), item.getY(), item.getZ(), Set.of(), 0, 0, false);
                // Read in the same tick as the merge, before the middle rune can pass it on
                return lyingCount(minecraft, lyingId) == LOOSE + overflow;
            });
            if (!merged)
                context.waitTick();
        }
        expect(merged, "The overflow should merge into the raw iron lying on the middle barrel");
        waitFor(context, server, 80, () -> "The last barrel should end with all " + carried + " raw iron, holds " + server.computeOnServer(minecraft -> held(minecraft, last, Items.RAW_IRON))
                + ", " + loose(server, Items.RAW_IRON) + " lying about", minecraft -> held(minecraft, last, Items.RAW_IRON) == carried);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            expect(held(minecraft, last, Items.RAW_IRON) == carried, "The last barrel should keep all " + carried + " raw iron, holds " + held(minecraft, last, Items.RAW_IRON));
            expect(held(minecraft, middle, Items.RAW_IRON) == held, "The middle barrel should keep its " + held + " raw iron, holds " + held(minecraft, middle, Items.RAW_IRON));
            int cobblestone = held(minecraft, middle, Items.COBBLESTONE);
            expect(cobblestone == cobbled, "The middle barrel should keep its cobblestone, holds " + cobblestone);
        });
        int left = LOOSE + (full ? 0 : 64);
        expect(loose(server, Items.RAW_IRON) == left, "Only the raw iron that lay on the middle barrel should be left lying about, " + loose(server, Items.RAW_IRON) + " is");
        server.runOnServer(minecraft ->
        {
            expect(lyingCount(minecraft, lyingId) == LOOSE, "The raw iron that lay on the middle barrel should keep its own, " + lyingCount(minecraft, lyingId) + " does");
            if (wholeId != null)
                expect(lyingCount(minecraft, wholeId) == 64, "The full stack beside it should stay whole, " + lyingCount(minecraft, wholeId) + " does");
        });
        aimFrom(context, server, 93.5, Y + 1, 9.5, middle.getX() + 0.5, G + 1, middle.getZ() + 0.5, 5);
        context.takeScreenshot(full ? "face-rune-handoff-full" : "face-rune-handoff");
        reset(server);
    }

    /**
     * One Suffering rune carries raw iron to two runes on stone, so all of it is laid before the first of them. The rune it was laid before has nowhere to
     * pass it on, and the other, given nothing, takes nothing of it.
     */
    private static void fanOut(ClientGameTestContext context, TestServerContext server)
    {
        var from = new BlockPos(90, G, 14);
        var first = from.east(2);
        var second = from.south(3);
        for (var pos : List.of(from.west(), from, first, second))
            server.runCommand("setblock " + pos.getX() + " " + G + " " + pos.getZ() + " stone");
        tp(server, 91.5, Y, 19.5);
        var sender = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.SIGNAL);
        var passer = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int carried = Arrays.stream(CARRIED).sum();
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var nodes = List.of(new LaidComplex.Node(sender, List.of(new RuneFace(from, Direction.UP))),
                    new LaidComplex.Node(passer, List.of(new RuneFace(first, Direction.UP))),
                    new LaidComplex.Node(passer, List.of(new RuneFace(second, Direction.UP))));
            var south = java.util.stream.IntStream.range(from.getZ() + 1, second.getZ()).mapToObj(z -> new RuneFace(new BlockPos(from.getX(), G, z), Direction.UP)).toList();
            var lines = List.of(new LaidComplex.Line(0, 1, between(from, first)), new LaidComplex.Line(0, 2, south));
            laid(minecraft).lay(level, id -> new LaidComplex(id, nodes, lines),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, RuneBalance.FACE_START_CHARGE)));
            var item = new ItemEntity(level, from.getX() + 0.5, Y + 0.1, from.getZ() + 0.5, new ItemStack(Items.RAW_IRON, carried));
            item.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(item);
        });
        context.waitTicks(10);
        server.runCommand("setblock " + (from.getX() - 1) + " " + G + " " + from.getZ() + " redstone_block");
        waitFor(context, server, 40, "The raw iron should be laid before the first rune it was carried to",
                minecraft -> lyingNear(minecraft, first) == carried);
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(lyingNear(minecraft, first) == carried, "The raw iron laid before the first rune should stay there, " + lyingNear(minecraft, first) + " does");
            expect(lyingNear(minecraft, second) == 0, "The other rune should take none of it, " + lyingNear(minecraft, second) + " lies before it");
        });
        reset(server);
    }

    /**
     * A Suffering rune carries 10 raw iron to a Contravoid rune on stone and lays it before it, where 3 raw iron lying there merge into it before the second
     * rune answers. That one unmakes only the 10 it was given, and the 3 stay.
     */
    private static void unmade(ClientGameTestContext context, TestServerContext server)
    {
        var from = new BlockPos(90, G, 22);
        var to = from.east(2);
        for (var pos : List.of(from.west(), from, to))
            server.runCommand("setblock " + pos.getX() + " " + G + " " + pos.getZ() + " stone");
        tp(server, 91.5, Y, 26.5);
        var sender = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.SIGNAL);
        var unmaker = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.CONTRAVOID, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int given = 10;
        int lying = 3;
        var looseId = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var nodes = List.of(new LaidComplex.Node(sender, List.of(new RuneFace(from, Direction.UP))), new LaidComplex.Node(unmaker, List.of(new RuneFace(to, Direction.UP))));
            laid(minecraft).lay(level, id -> new LaidComplex(id, nodes, List.of(new LaidComplex.Line(0, 1, between(from, to)))),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, RuneBalance.FACE_START_CHARGE, Glyph.CONTRAVOID, RuneBalance.FACE_START_CHARGE)));
            var carried = new ItemEntity(level, from.getX() + 0.5, Y + 0.1, from.getZ() + 0.5, new ItemStack(Items.RAW_IRON, given));
            carried.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(carried);
            var loose = new ItemEntity(level, to.getX() + 0.5, Y + 0.05, to.getZ() + 0.5, new ItemStack(Items.RAW_IRON, lying));
            loose.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(loose);
            return loose.getUUID();
        });
        context.waitTicks(10);
        server.runCommand("setblock " + (from.getX() - 1) + " " + G + " " + from.getZ() + " redstone_block");
        // The raw iron laid there takes in what lay there, as items lying together do, before the second rune answers
        boolean merged = false;
        for (int tick = 0; tick < 40 && !merged; tick++)
        {
            merged = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(to.above()), item -> item.isAlive() && !item.getUUID().equals(looseId)))
                    item.teleportTo(level, item.getX(), item.getY(), item.getZ(), Set.of(), 0, 0, false);
                return lyingCount(minecraft, looseId) == 0 && lyingNear(minecraft, to) == given + lying;
            });
            if (!merged)
                context.waitTick();
        }
        expect(merged, "What lay before the second rune should merge into the raw iron laid there");
        waitFor(context, server, 80, () -> "The second rune should unmake only the " + given + " it was given, "
                + server.computeOnServer(minecraft -> lyingNear(minecraft, to)) + " lie there", minecraft -> lyingNear(minecraft, to) == lying);
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(lyingNear(minecraft, to) == lying, "The " + lying + " that lay there should stay, " + lyingNear(minecraft, to) + " do"));
        reset(server);
    }

    /** How much raw iron lies on the block over this one. */
    private static int lyingNear(MinecraftServer minecraft, BlockPos pos)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(pos.above()).inflate(0.5), item -> item.getItem().is(Items.RAW_IRON)).stream()
                .mapToInt(item -> item.getItem().getCount()).sum();
    }

    /** The upward faces a line crosses between two runes in a row along x. */
    private static List<RuneFace> between(BlockPos from, BlockPos to)
    {
        return java.util.stream.IntStream.range(from.getX() + 1, to.getX()).mapToObj(x -> new RuneFace(new BlockPos(x, from.getY(), from.getZ()), Direction.UP)).toList();
    }

    private static int held(MinecraftServer minecraft, BlockPos pos, Item item)
    {
        var container = (Container) minecraft.overworld().getBlockEntity(pos);
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++)
            if (container.getItem(slot).is(item))
                count += container.getItem(slot).getCount();
        return count;
    }

    /** How many items an entity lying about holds, none once it is gone. */
    private static int lyingCount(MinecraftServer minecraft, UUID id)
    {
        return minecraft.overworld().getEntity(id) instanceof ItemEntity item && item.isAlive() ? item.getItem().getCount() : 0;
    }

    private static int loose(TestServerContext server, Item item)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(80, G, 0)).inflate(30),
                entity -> entity.getItem().is(item)).stream().mapToInt(entity -> entity.getItem().getCount()).sum());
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
