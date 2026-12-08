package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.theatre.FallingChandelier;
import net.voxelindustry.voidheart.common.content.theatre.LimelightBlock;
import net.voxelindustry.voidheart.common.content.theatre.PaintedCeilingBlock;
import net.voxelindustry.voidheart.common.content.theatre.StageTrapBlock;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreProp;
import net.voxelindustry.voidheart.common.content.theatre.TheatrePropBlock;
import net.voxelindustry.voidheart.common.content.theatre.TheatreSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Grand Theatre's blocks show in daylight from every side, its sounds resolve to real files, each hazard acts on its own platform (a chandelier
 * falls on a hunting mob and leaves a wreck of nuggets, a trap drops a player into the understage and a winch lifts them back flush with the deck, a
 * limelight that catches a player turns a mob on them), the plan's hazards stand in the world, phrases drift through it, and a tour of its rooms.
 */
public class TheatreClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 96;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int CLIENT_CATCH_UP = 4;
    private static final int SOUND_DRAWS = 200;
    /** Past the first phrase's delay, with room for a retry or two */
    private static final int PHRASE_WAIT_TICKS = 900;
    private static final int DECK = 6;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            Runnable waitForChunks = () ->
            {
                context.waitTicks(CHUNK_ARRIVAL_TICKS);
                world.getConnection().waitForChunksRender(true, CHUNK_TIMEOUT_TICKS);
            };
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            context.runOnClient(TheatreClientTest::checkSoundsResolve);

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            var floating = find(seed, DungeonLayout.FLOATING);
            var buried = find(seed, DungeonLayout.BURIED);

            gallery(context, server, waitForChunks);
            chandelierFalls(context, server, waitForChunks);
            trapAndLift(context, server, waitForChunks);
            limelightCatches(context, server, waitForChunks);
            server.runCommand("gamemode spectator @a");

            server.runOnServer(minecraft -> checkHazardsPlaced(minecraft, floating, seed));
            server.runOnServer(minecraft -> checkHazardsPlaced(minecraft, buried, seed));
            tour(context, server, floating, seed, waitForChunks);
            phrases(context, server, floating, seed, waitForChunks);
            tour(context, server, buried, seed, waitForChunks);

            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(TheatreSounds.LOOP, TheatreSounds.MOOD, TheatreSounds.ADDITIONS, TheatreSounds.NOTE_HARP, TheatreSounds.NOTE_FLUTE, TheatreSounds.NOTE_BELL,
                TheatreSounds.NOTE_BASS, TheatreSounds.TRAP_CREAK, TheatreSounds.TRAP_OPEN, TheatreSounds.TRAP_SHUT, TheatreSounds.CHANDELIER_TINKLE,
                TheatreSounds.CHANDELIER_FALL, TheatreSounds.CHANDELIER_SHATTER, TheatreSounds.LIMELIGHT_HISS, TheatreSounds.LIMELIGHT_CATCH,
                TheatreSounds.LIMELIGHT_BREAK, TheatreSounds.LIFT_MOVE);
    }

    private static void checkSoundsResolve(net.minecraft.client.Minecraft minecraft)
    {
        var random = RandomSource.create(11);
        for (var event : sounds())
        {
            var events = minecraft.getSoundManager().getSoundEvent(event.location());
            if (events == null)
                throw new AssertionError("The client does not know the sound " + event.location());
            var files = new java.util.HashSet<Identifier>();
            for (int draw = 0; draw < SOUND_DRAWS; draw++)
                files.add(events.getSound(random).getPath());
            for (var file : files)
            {
                if (minecraft.getResourceManager().getResource(file).isEmpty())
                    throw new AssertionError(event.location() + " picks the missing file " + file);
            }
        }
    }

    private static void expectHeard(List<SoundEvent> events, String where)
    {
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    private static DungeonAddress find(long seed, DungeonLayout layout)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.THEATRE, 3, index);
            if (DungeonBlueprint.of(seed, address).layout() == layout)
                return address;
        }
        throw new AssertionError("No " + layout + " Grand Theatre found");
    }

    // The gallery ------------------------------------------------------------------------------------------------------------------

    private static final BlockPos GALLERY = new BlockPos(0, 150, 0);

    /**
     * Every theatre block and prop on a platform at noon, seen from all sides and above, and the painted ceiling from below.
     */
    private static void gallery(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("time set noon");
        server.runCommand("gamerule advance_time false");
        server.runCommand("gamerule advance_weather false");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var o = GALLERY;
            for (int x = -1; x <= 16; x++)
            {
                for (int z = -1; z <= 22; z++)
                    level.setBlockAndUpdate(o.offset(x, -1, z), TheatreContent.STAGE_BOARDS.defaultBlockState());
            }

            Block[] cubes = { TheatreContent.THEATRE_PLASTER, TheatreContent.PLASTER_PANEL, TheatreContent.GILT_CORNICE, TheatreContent.PLASTER_PILASTER,
                    TheatreContent.CRIMSON_VELVET, TheatreContent.STAGE_BOARDS, TheatreContent.FLY_TIMBER, TheatreContent.FLY_TIMBER_BEAM, TheatreContent.THEATRE_MARBLE,
                    TheatreContent.MARBLE_INLAY, TheatreContent.STAGE_TRAP, TheatreContent.STAGE_LIFT };
            for (int i = 0; i < cubes.length; i++)
                level.setBlockAndUpdate(o.offset(i, 0, 0), cubes[i].defaultBlockState());
            level.setBlockAndUpdate(o.offset(12, 0, 0), TheatreContent.FLY_TIMBER_BEAM.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            level.setBlockAndUpdate(o.offset(13, 0, 0), TheatreContent.STAGE_TRAP.defaultBlockState().setValue(StageTrapBlock.PHASE, StageTrapBlock.Phase.OPEN));

            // A wall of each surface, two high, so its random variants show side by side
            Block[] walls = { TheatreContent.THEATRE_PLASTER, TheatreContent.CRIMSON_VELVET, TheatreContent.THEATRE_MARBLE };
            for (int w = 0; w < walls.length; w++)
            {
                for (int x = 0; x < 4; x++)
                    for (int y = 0; y < 3; y++)
                        level.setBlockAndUpdate(o.offset(w * 5 + x, y, 2), walls[w].defaultBlockState());
            }

            // Stairs, slabs and the wall of each family
            Block[] stairs = { TheatreContent.THEATRE_PLASTER_STAIRS, TheatreContent.STAGE_BOARD_STAIRS, TheatreContent.THEATRE_MARBLE_STAIRS };
            Block[] slabs = { TheatreContent.THEATRE_PLASTER_SLAB, TheatreContent.STAGE_BOARD_SLAB, TheatreContent.THEATRE_MARBLE_SLAB };
            for (int i = 0; i < stairs.length; i++)
            {
                for (int s = 0; s < 3; s++)
                    level.setBlockAndUpdate(o.offset(i * 4, s, 6 + s), stairs[i].defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
                level.setBlockAndUpdate(o.offset(i * 4 + 2, 0, 6), slabs[i].defaultBlockState());
                level.setBlockAndUpdate(o.offset(i * 4 + 2, 0, 7), slabs[i].defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
            for (int x = 13; x <= 15; x++)
                level.setBlockAndUpdate(o.offset(x, 0, 6), TheatreContent.THEATRE_PLASTER_WALL.defaultBlockState());

            // Every prop in rows, facing south toward the first camera
            var props = TheatreProp.values();
            for (int i = 0; i < props.length; i++)
            {
                var state = TheatreContent.prop(props[i]).defaultBlockState();
                if (state.hasProperty(TheatrePropBlock.FACING))
                    state = state.setValue(TheatrePropBlock.FACING, Direction.SOUTH);
                level.setBlockAndUpdate(o.offset((i % 8) * 2, 0, 11 + (i / 8) * 2), state);
            }

            // A chandelier on its chain and a limelight on a pedestal
            level.setBlockAndUpdate(o.offset(14, 6, 11), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(o.offset(14, 5, 11), Blocks.IRON_CHAIN.defaultBlockState());
            level.setBlockAndUpdate(o.offset(14, 4, 11), TheatreContent.CHANDELIER.defaultBlockState());
            level.setBlockAndUpdate(o.offset(16, 0, 14), TheatreContent.THEATRE_MARBLE.defaultBlockState());
            level.setBlockAndUpdate(o.offset(16, 1, 14), TheatreContent.LIMELIGHT.defaultBlockState().setValue(LimelightBlock.FACING, Direction.WEST));

            // The painted ceiling, a picture's width across, over an open floor
            var ceiling = o.offset(0, 6, 22);
            for (int x = 0; x < PaintedCeilingBlock.SPAN; x++)
            {
                for (int z = 0; z < PaintedCeilingBlock.SPAN; z++)
                {
                    var pos = ceiling.offset(x, 0, z);
                    level.setBlockAndUpdate(pos, PaintedCeilingBlock.at(TheatreContent.PAINTED_CEILING.defaultBlockState(), pos));
                }
            }
        });

        double cx = GALLERY.getX() + 8, cy = GALLERY.getY() + 0.5, cz = GALLERY.getZ() + 9;
        String[] names = { "south", "west", "north", "east" };
        double[][] eyes = { { cx + 2, cy + 4, cz + 16 }, { cx - 14, cy + 4, cz + 1 }, { cx - 1, cy + 4, cz - 13 }, { cx + 15, cy + 4, cz - 1 } };
        for (int i = 0; i < eyes.length; i++)
        {
            look(server, "overworld", eyes[i][0], eyes[i][1], eyes[i][2], cx, cy, cz);
            settle(context, waitForChunks);
            context.takeScreenshot("theatre-gallery-" + names[i]);
        }
        look(server, "overworld", cx, cy + 12, cz + 4, cx, cy, cz);
        settle(context, waitForChunks);
        context.takeScreenshot("theatre-gallery-above");
        look(server, "overworld", GALLERY.getX() + 6, cy + 3.5, GALLERY.getZ() + 18, GALLERY.getX() + 6, cy, GALLERY.getZ() + 13);
        settle(context, waitForChunks);
        context.takeScreenshot("theatre-gallery-props");
        look(server, "overworld", GALLERY.getX() + 12, cy + 3, GALLERY.getZ() + 15, GALLERY.getX() + 15, cy + 2, GALLERY.getZ() + 12);
        settle(context, waitForChunks);
        context.takeScreenshot("theatre-gallery-chandelier-limelight");
        look(server, "overworld", GALLERY.getX() + 4, cy + 1.5, GALLERY.getZ() + 26, GALLERY.getX() + 4.01, cy + 6, GALLERY.getZ() + 26.01);
        settle(context, waitForChunks);
        context.takeScreenshot("theatre-gallery-painted-ceiling");
    }

    // The hazards ---------------------------------------------------------------------------------------------------------------------

    private static final BlockPos HAZARDS = new BlockPos(60, 150, 0);

    private static void platform(ServerLevel level, BlockPos o, int fromX, int toX, int fromZ, int toZ)
    {
        for (int x = fromX; x <= toX; x++)
        {
            for (int z = fromZ; z <= toZ; z++)
                level.setBlockAndUpdate(o.offset(x, -1, z), TheatreContent.STAGE_BOARDS.defaultBlockState());
        }
    }

    private static UUID spawnHusk(MinecraftServer minecraft, BlockPos at, boolean hunting, boolean noAi)
    {
        var level = minecraft.overworld();
        var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90, 0);
        husk.setNoAi(noAi);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        if (hunting)
        {
            var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            stand.snapTo(at.getX() + 0.5, at.getY(), at.getZ() - 4.5, 0, 0);
            level.addFreshEntity(stand);
            husk.setTarget(stand);
        }
        return husk.getUUID();
    }

    /** A chandelier hangs over a husk hunting an armour stand, falls on it, hurts it and leaves a wreck that breaks into Ravenous Gold. */
    private static void chandelierFalls(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("difficulty normal");
        server.runCommand("kill @e[type=!player]");
        var o = HAZARDS;
        var hub = o.offset(0, 7, 0);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            platform(level, o, -4, 4, -6, 4);
            level.setBlockAndUpdate(hub.above(2), TheatreContent.THEATRE_PLASTER.defaultBlockState());
            level.setBlockAndUpdate(hub.above(), Blocks.IRON_CHAIN.defaultBlockState());
            level.setBlockAndUpdate(hub, TheatreContent.CHANDELIER.defaultBlockState());
        });
        look(server, "minecraft:overworld", o.getX() + 6.5, o.getY() + 4, o.getZ() + 5.5, o.getX() + 0.5, o.getY() + 4, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("theatre-chandelier-hanging");

        var husk = server.computeOnServer(minecraft -> spawnHusk(minecraft, o, true, true));
        waitFor(context, server, "the chandelier to come loose",
                minecraft -> !minecraft.overworld().getEntitiesOfClass(FallingChandelier.class, new AABB(o).inflate(4, 10, 4)).isEmpty());
        if (server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(hub).isAir()))
            throw new AssertionError("The loosened chandelier left its block on the chain");
        context.waitTicks(FallingChandelier.HOLD_TICKS / 2);
        context.takeScreenshot("theatre-chandelier-swaying");
        context.waitTicks(FallingChandelier.HOLD_TICKS / 2 + 4);
        context.takeScreenshot("theatre-chandelier-falling");
        waitFor(context, server, "the chandelier to shatter",
                minecraft -> minecraft.overworld().getEntitiesOfClass(FallingChandelier.class, new AABB(o).inflate(4, 10, 4)).isEmpty());
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("theatre-chandelier-shattered");

        float health = server.computeOnServer(minecraft -> ((LivingEntity) minecraft.overworld().getEntity(husk)).getHealth());
        System.out.println("[Theatre] husk under the chandelier has " + health + " health");
        // A husk's two points of armour take a little off the blow
        if (health > 20 - (FallingChandelier.DAMAGE - 2))
            throw new AssertionError("The chandelier should hurt the husk under it by about " + FallingChandelier.DAMAGE + ", it has " + health + " left");

        server.runCommand("kill @e[type=!player]");
        var wreck = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var pos : BlockPos.betweenClosed(o.offset(-2, 0, -2), o.offset(2, 1, 2)))
            {
                if (level.getBlockState(pos).is(TheatreContent.prop(TheatreProp.CHANDELIER_WRECK)))
                    return pos.immutable();
            }
            return null;
        });
        if (wreck == null)
            throw new AssertionError("The fallen chandelier left no wreck on the floor");
        look(server, "minecraft:overworld", o.getX() + 3.5, o.getY() + 2.5, o.getZ() + 3.5, wreck.getX() + 0.5, wreck.getY() + 0.3, wreck.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("theatre-chandelier-wreck");

        int nuggets = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.destroyBlock(wreck, true);
            return level.getEntitiesOfClass(ItemEntity.class, new AABB(wreck).inflate(2)).stream()
                    .filter(item -> item.getItem().is(VoidHeartItems.RAVENOUS_GOLD_NUGGET)).mapToInt(item -> item.getItem().getCount()).sum();
        });
        System.out.println("[Theatre] the wreck broke into " + nuggets + " nuggets");
        if (nuggets < 2)
            throw new AssertionError("The chandelier's wreck should break into Ravenous Gold nuggets, gave " + nuggets);
        expectHeard(List.of(TheatreSounds.CHANDELIER_TINKLE, TheatreSounds.CHANDELIER_SHATTER), "the chandelier's fall");
        server.runCommand("kill @e[type=!player]");
    }

    /**
     * A player steps onto a stage trap and drops through to the understage, the trap swings shut over them, and the winch there raises its lift with
     * the player on it until it stands flush with the deck.
     */
    private static void trapAndLift(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS.offset(20, 0, 0);
        var trap = o.offset(0, DECK, 0);
        // The lift's corner, two by two on the understage floor, and its winch a block clear of the shaft
        var lift = o.offset(4, 0, 0);
        var winch = o.offset(4, 0, 3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            platform(level, o, -3, 7, -3, 4);
            for (int x = -3; x <= 7; x++)
            {
                for (int z = -3; z <= 4; z++)
                {
                    var deck = o.offset(x, DECK, z);
                    boolean isTrap = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                    boolean isLift = x >= 4 && x <= 5 && z >= 0 && z <= 1;
                    if (isLift)
                        continue;
                    level.setBlockAndUpdate(deck, isTrap ? TheatreContent.STAGE_TRAP.defaultBlockState() : TheatreContent.STAGE_BOARDS.defaultBlockState());
                }
            }
            for (int x = 0; x < 2; x++)
                for (int z = 0; z < 2; z++)
                    level.setBlockAndUpdate(lift.offset(x, 0, z), TheatreContent.STAGE_LIFT.defaultBlockState());
            level.setBlockAndUpdate(winch, TheatreContent.LIFT_WINCH.defaultBlockState().setValue(TheatrePropBlock.FACING, Direction.NORTH));
        });
        look(server, "minecraft:overworld", o.getX() - 5.5, o.getY() + DECK + 3, o.getZ() + 6.5, o.getX() + 1, o.getY() + DECK, o.getZ());
        settle(context, waitForChunks);
        context.takeScreenshot("theatre-stage-traps");

        // Stand on the trap as a player: spectators never spring it
        server.runCommand("execute in minecraft:overworld run tp @a " + (trap.getX() + 0.5) + " " + (trap.getY() + 1) + " " + (trap.getZ() + 0.5) + " facing " + (o.getX() + 6) + " " + (o.getY() + 1) + " " + o.getZ());
        server.runCommand("gamemode adventure @a");
        waitFor(context, server, "the trap to open", minecraft -> minecraft.overworld().getBlockState(trap).getValue(StageTrapBlock.PHASE) == StageTrapBlock.Phase.OPEN);
        context.waitTicks(3);
        context.takeScreenshot("theatre-trap-falling");
        waitFor(context, server, "the player to land in the understage", minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            return player.onGround() && player.getY() < o.getY() + 0.5;
        });
        context.takeScreenshot("theatre-understage-landed");
        waitFor(context, server, "the trap to swing shut", minecraft -> minecraft.overworld().getBlockState(trap).getValue(StageTrapBlock.PHASE) == StageTrapBlock.Phase.CLOSED);
        expectHeard(List.of(TheatreSounds.TRAP_CREAK), "the trap");

        // Onto the lift, and turn the winch as a player would
        server.runCommand("execute in minecraft:overworld run tp @a " + (lift.getX() + 1) + " " + (lift.getY() + 1) + " " + (lift.getZ() + 1) + " facing " + (winch.getX() + 0.5) + " " + (winch.getY() + 0.5) + " " + (winch.getZ() + 0.5));
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("theatre-lift-winch");
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var level = minecraft.overworld();
            var hit = new BlockHitResult(Vec3.atCenterOf(winch), Direction.SOUTH, winch, false);
            level.getBlockState(winch).useWithoutItem(level, player, hit);
        });
        var top = lift.above(DECK);
        waitFor(context, server, "the lift to rise flush with the deck", minecraft -> minecraft.overworld().getBlockState(top).is(TheatreContent.STAGE_LIFT)
                && minecraft.overworld().getBlockState(top.below()).isAir());
        context.waitTicks(CLIENT_CATCH_UP * 3);
        double riderY = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getY());
        System.out.println("[Theatre] the lift stopped at " + top.getY() + ", its rider stands at " + riderY);
        if (riderY < top.getY() + 0.9)
            throw new AssertionError("The lift's rider should stand on the deck at " + (top.getY() + 1) + ", stands at " + riderY);
        context.takeScreenshot("theatre-lift-raised");
        expectHeard(List.of(TheatreSounds.LIFT_MOVE), "the lift");
        server.runCommand("gamemode spectator @a");
    }

    /**
     * A limelight high on a pedestal sweeps the floor before it; a player standing there is caught, and a husk shut in a cell out of sight turns on
     * them. Then the beam from the player's eyes, looking into its lens.
     */
    private static void limelightCatches(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("kill @e[type=!player]");
        var o = HAZARDS.offset(45, 0, 0);
        var lamp = o.offset(0, 5, 0);
        var cell = o.offset(-8, 0, 6);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            platform(level, o, -10, 10, -2, 16);
            for (int y = 0; y < 5; y++)
                level.setBlockAndUpdate(o.offset(0, y, 0), TheatreContent.THEATRE_MARBLE.defaultBlockState());
            level.setBlockAndUpdate(lamp, TheatreContent.LIMELIGHT.defaultBlockState().setValue(LimelightBlock.FACING, Direction.SOUTH));
            // A stone cell, out of the player's sight
            for (int x = -1; x <= 1; x++)
                for (int y = 0; y <= 2; y++)
                    for (int z = -1; z <= 1; z++)
                        if (x != 0 || z != 0 || y == 2)
                            level.setBlockAndUpdate(cell.offset(x, y, z), Blocks.STONE.defaultBlockState());
        });
        server.runCommand("time set midnight");
        var husk = server.computeOnServer(minecraft -> spawnHusk(minecraft, cell, false, false));

        // Where the resting beam meets the floor, a little before the pedestal
        double reach = (lamp.getY() + 0.6 - o.getY()) / Math.tan(Math.toRadians(32));
        double standZ = lamp.getZ() + 0.5 + reach;
        look(server, "minecraft:overworld", o.getX() + 9.5, o.getY() + 4, o.getZ() + reach + 6, o.getX() + 0.5, o.getY() + 2, o.getZ() + reach / 2);
        settle(context, waitForChunks);
        context.takeScreenshot("theatre-limelight-sweep");

        server.runCommand("execute in minecraft:overworld run tp @a " + (o.getX() + 0.5) + " " + o.getY() + " " + standZ + " facing " + (lamp.getX() + 0.5) + " " + (lamp.getY() + 0.6) + " " + (lamp.getZ() + 0.5));
        server.runCommand("gamemode adventure @a");
        waitFor(context, server, "the limelight to turn the husk on the player", minecraft ->
        {
            var mob = (Mob) minecraft.overworld().getEntity(husk);
            return mob != null && mob.getTarget() == minecraft.getPlayerList().getPlayers().getFirst();
        });
        context.takeScreenshot("theatre-limelight-glare");
        expectHeard(List.of(TheatreSounds.LIMELIGHT_CATCH), "the limelight");
        server.runCommand("gamemode spectator @a");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("time set noon");
    }

    // The dungeon ---------------------------------------------------------------------------------------------------------------------

    private static void generate(ServerLevel level, DungeonAddress address)
    {
        var origin = address.origin();
        int edge = address.size().edge();
        for (int z = 0; z < edge; z += 16)
        {
            for (int x = 0; x < edge; x += 16)
                level.getChunk((origin.getX() + x) >> 4, (origin.getZ() + z) >> 4);
        }
    }

    /**
     * Every chandelier, limelight, trap and lift of the plan stands in the world, each chandelier with open air under it and each trap over a drop.
     */
    private static void checkHazardsPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var plan = VoidDungeons.plan(seed, address);
        var grid = plan.grid();
        int edge = address.size().edge();
        int lamps = 0, traps = 0, lifts = 0, winches = 0;
        var wrong = new ArrayList<String>();
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    var material = grid.material(x, y, z);
                    Block expected = switch (material)
                    {
                        case LIMELIGHT -> TheatreContent.LIMELIGHT;
                        case STAGE_TRAP -> TheatreContent.STAGE_TRAP;
                        case STAGE_LIFT -> TheatreContent.STAGE_LIFT;
                        case LIFT_WINCH -> TheatreContent.LIFT_WINCH;
                        case CHANDELIER -> TheatreContent.CHANDELIER;
                        default -> null;
                    };
                    if (expected == null)
                        continue;
                    switch (material)
                    {
                        case LIMELIGHT -> lamps++;
                        case STAGE_TRAP -> traps++;
                        case STAGE_LIFT -> lifts++;
                        case LIFT_WINCH -> winches++;
                        default -> { }
                    }
                    var pos = origin.offset(x, y, z);
                    if (!level.getBlockState(pos).is(expected))
                        wrong.add(material + " at " + pos.toShortString() + " is " + level.getBlockState(pos));
                }
            }
        }
        int hung = 0;
        for (var hub : plan.chandeliers())
        {
            var pos = origin.offset(hub[0], hub[1], hub[2]);
            if (!level.getBlockState(pos).is(TheatreContent.CHANDELIER))
                wrong.add("chandelier at " + pos.toShortString() + " is " + level.getBlockState(pos));
            else if (net.voxelindustry.voidheart.common.content.theatre.ChandelierTile.floorDrop(level, pos) < 4)
                wrong.add("chandelier at " + pos.toShortString() + " hangs " + net.voxelindustry.voidheart.common.content.theatre.ChandelierTile.floorDrop(level, pos) + " over its floor");
            else
                hung++;
        }
        System.out.println("[Theatre] " + address + ": " + hung + " chandeliers, " + lamps + " limelights, " + traps + " traps, " + lifts + " lift blocks, " + winches + " winches");
        if (!wrong.isEmpty())
            throw new AssertionError("Theatre hazards out of place: " + wrong.subList(0, Math.min(20, wrong.size())));
        if (hung == 0 || lamps == 0 || traps == 0 || lifts == 0 || winches == 0)
            throw new AssertionError("A Grand Theatre should hold every hazard, found " + hung + " chandeliers, " + lamps + " limelights, " + traps + " traps, "
                    + lifts + " lift blocks and " + winches + " winches");
    }

    /** In the theatre, faint phrases come before long, on a note instrument. */
    private static void phrases(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        DungeonPlan plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        int[] entry = plan.entry();
        look(server, origin.getX() + entry[0] + 0.5, origin.getY() + entry[1] + 1.6, origin.getZ() + entry[2] + 0.5, origin.getX() + entry[0] + 4.5, origin.getY() + entry[1] + 1.6, origin.getZ() + entry[2] + 0.5);
        settle(context, waitForChunks);
        expectHeard(List.of(TheatreSounds.LOOP), "the theatre");
        var notes = List.of(TheatreSounds.NOTE_HARP.location(), TheatreSounds.NOTE_FLUTE.location(), TheatreSounds.NOTE_BELL.location());
        context.waitFor(minecraft -> notes.stream().anyMatch(HEARD::contains), PHRASE_WAIT_TICKS);
    }

    private static void tour(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        DungeonPlan plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        var name = "theatre-" + plan.blueprint().layout().name().toLowerCase();
        int[] entry = plan.entry();
        double centre = address.size().edge() / 2.0;
        look(server, origin.getX() + entry[0] + 0.5, origin.getY() + entry[1] + 1.6, origin.getZ() + entry[2] + 0.5, origin.getX() + centre, origin.getY() + entry[1] + 3, origin.getZ() + centre);
        settle(context, waitForChunks);
        context.takeScreenshot(name + "-entry");

        var seen = new ArrayList<String>();
        for (var room : plan.rooms())
        {
            if (seen.contains(room.kind.name()))
                continue;
            seen.add(room.kind.name());
            boolean alongX = room.maxX() - room.minX() >= room.maxZ() - room.minZ();
            // From the first open cell in from one end, looking down the room's length, raised so stalls and decks both show
            double cx = origin.getX() + (room.minX() + room.maxX()) / 2.0 + 0.5;
            double cz = origin.getZ() + (room.minZ() + room.maxZ()) / 2.0 + 0.5;
            int eyeY = room.minY() + 3;
            int along = 2;
            int fixed = alongX ? (room.minZ() + room.maxZ()) / 2 : (room.minX() + room.maxX()) / 2;
            while (along < 8 && !open(plan, alongX ? room.minX() + along : fixed, eyeY, alongX ? fixed : room.minZ() + along))
                along++;
            double ex = alongX ? origin.getX() + room.minX() + along + 0.5 : cx;
            double ez = alongX ? cz : origin.getZ() + room.minZ() + along + 0.5;
            double eye = origin.getY() + eyeY + 0.5;
            look(server, ex, eye, ez, alongX ? origin.getX() + room.maxX() : cx, origin.getY() + room.minY() + DECK, alongX ? cz : origin.getZ() + room.maxZ());
            settle(context, waitForChunks);
            context.takeScreenshot(name + "-" + room.kind.name());
            if (room.kind.name().equals("auditorium") || room.kind.name().equals("grand_foyer"))
            {
                look(server, ex, eye, ez, cx, origin.getY() + room.maxY() - 1, cz);
                settle(context, waitForChunks);
                context.takeScreenshot(name + "-" + room.kind.name() + "-ceiling");
            }
        }

        var overlook = origin.offset(address.size().edge() * 3 / 4, address.size().edge() * 2 / 3, address.size().edge() * 3 / 4);
        look(server, overlook.getX(), overlook.getY(), overlook.getZ(), origin.getX() + centre / 2, origin.getY() + centre / 2, origin.getZ() + centre / 2);
        settle(context, waitForChunks);
        context.takeScreenshot(name + "-overview");
    }

    private static boolean open(DungeonPlan plan, int x, int y, int z)
    {
        return plan.grid().material(x, y, z).isPassable() && plan.grid().material(x, y + 1, z).isPassable();
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition)
    {
        for (int tick = 0; tick < WAIT_LIMIT; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    private static void settle(ClientGameTestContext context, Runnable waitForChunks)
    {
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(SETTLE_TICKS);
    }

    private static void look(TestServerContext server, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        look(server, "voidheart:dungeons", x, y, z, targetX, targetY, targetZ);
    }

    // Puts the eye at x y z: tp places the feet, and the eye stands above them
    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
