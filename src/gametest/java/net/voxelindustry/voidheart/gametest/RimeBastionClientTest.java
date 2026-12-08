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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.particle.rime.RimeGlintParticle;
import net.voxelindustry.voidheart.common.content.rime.BreachCycle;
import net.voxelindustry.voidheart.common.content.rime.FrozenEffigyBlock;
import net.voxelindustry.voidheart.common.content.rime.FrozenEffigyTile;
import net.voxelindustry.voidheart.common.content.rime.LooseIcicle;
import net.voxelindustry.voidheart.common.content.rime.RimeContent;
import net.voxelindustry.voidheart.common.content.rime.RimeIcicleBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonRoom;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Rime Bastion's ice and rime are placed where the plan calls for them, the ice leaves nothing behind when broken, its hazards act on what
 * comes near (an icicle falls on a hunting mob, a breach freezes whoever stands in its gust, an effigy frees its mob once a player comes close),
 * its sounds resolve to real files and play where they should, and a tour of its rooms in both layouts for review.
 */
public class RimeBastionClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 64;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final List<SoundEvent> RIME_SOUNDS = List.of(VoidHeartSounds.RIME_LOOP, VoidHeartSounds.RIME_MOOD, VoidHeartSounds.RIME_ADDITIONS,
            VoidHeartSounds.ICICLE_CRACKLE, VoidHeartSounds.ICICLE_LOOSEN, VoidHeartSounds.ICICLE_FALL, VoidHeartSounds.ICICLE_SHATTER,
            VoidHeartSounds.BREACH_WHISTLE, VoidHeartSounds.BREACH_HOWL, VoidHeartSounds.EFFIGY_CRACK, VoidHeartSounds.EFFIGY_SHATTER);
    private static final List<SoundEvent> HAZARD_SOUNDS = RIME_SOUNDS.subList(3, RIME_SOUNDS.size());
    private static final int SOUND_DRAWS = 400;
    /** At the biome's addition chance, all but certain to hear one */
    private static final int AMBIENCE_WAIT_TICKS = 2400;

    /** Every sound the client sent to its engine since the test began */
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

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            var buried = find(seed, DungeonSize.MEDIUM, DungeonLayout.BURIED);
            var floating = find(seed, DungeonSize.MEDIUM, DungeonLayout.FLOATING);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            context.runOnClient(RimeBastionClientTest::checkSoundsResolve);

            gallery(context, server, waitForChunks);
            hazards(context, server, waitForChunks);
            expectHeard(HAZARD_SOUNDS, "the hazards");
            server.runOnServer(minecraft -> checkFrostPlaced(minecraft, buried, seed));
            server.runOnServer(minecraft -> checkIceLeavesNoWater(minecraft, buried, seed));
            server.runOnServer(minecraft -> checkBreachesBlow(minecraft, buried, seed));
            server.runOnServer(minecraft -> checkBreachesBlow(minecraft, floating, seed));
            tour(context, server, buried, seed, waitForChunks);
            ambience(context, server, buried, seed, waitForChunks);
            tour(context, server, floating, seed, waitForChunks);

            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /**
     * Each Rime sound is known to the client and every file it can pick is in the resources, so none plays as silence.
     */
    private static void checkSoundsResolve(net.minecraft.client.Minecraft minecraft)
    {
        var random = RandomSource.create(17);
        for (var event : RIME_SOUNDS)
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
            System.out.println("[RimeBastion] " + event.location() + " plays from " + files.size() + " files");
        }
    }

    private static void expectHeard(List<SoundEvent> events, String where)
    {
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    /**
     * Inside the bastion its wind loops at once, and its creaks and cracks come before long.
     */
    private static void ambience(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        DungeonPlan plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        int[] entry = plan.entry();
        look(server, origin.getX() + entry[0] + 0.5, origin.getY() + entry[1] + 1.6, origin.getZ() + entry[2] + 0.5, origin.getX() + entry[0] + 4.5, origin.getY() + entry[1] + 1.6, origin.getZ() + entry[2] + 0.5);
        settle(context, waitForChunks);
        expectHeard(List.of(VoidHeartSounds.RIME_LOOP), "the bastion");
        context.waitFor(minecraft -> HEARD.contains(VoidHeartSounds.RIME_ADDITIONS.location()), AMBIENCE_WAIT_TICKS);
    }

    private static DungeonAddress find(long seed, DungeonSize size, DungeonLayout layout)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(size, DungeonTheme.RIME, layout == DungeonLayout.BURIED ? 4 : 2, index);
            if (DungeonBlueprint.of(seed, address).layout() == layout)
                return address;
        }
        throw new AssertionError("No " + layout + " Rime Bastion found");
    }

    /** As far as the plan asks a breach's stream to run clear before it opens one */
    private static final int BREACH_MIN_REACH = 3;

    /**
     * Every breach the plan opened blows in the world as far as the plan saw it clear, whatever rime or carpet lies in its way.
     */
    private static void checkBreachesBlow(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var grid = VoidDungeons.plan(seed, address).grid();
        int edge = address.size().edge();
        int breaches = 0;
        var short_ = new ArrayList<String>();
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    if (grid.material(x, y, z) != DungeonMaterial.BREACH)
                        continue;
                    breaches++;
                    var pos = origin.offset(x, y, z);
                    var state = level.getBlockState(pos);
                    if (!state.is(RimeContent.BREACH))
                    {
                        short_.add(pos.toShortString() + " is " + state);
                        continue;
                    }
                    var facing = state.getValue(HorizontalDirectionalBlock.FACING);
                    int reach = net.voxelindustry.voidheart.common.content.rime.RimeBreachTile.reach(level, pos, facing);
                    if (reach < BREACH_MIN_REACH)
                        short_.add(pos.toShortString() + " reaches " + reach + " into " + level.getBlockState(pos.relative(facing, reach + 1)));
                }
            }
        }
        System.out.println("[RimeBastion] " + breaches + " breaches in " + address);
        if (!short_.isEmpty())
            throw new AssertionError("Breaches whose gust is cut short: " + short_);
    }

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
     * Every void-ice and rime cell of the plan is that block in the world, and rime stays where it lies when its neighbours update.
     */
    private static void checkFrostPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var grid = VoidDungeons.plan(seed, address).grid();
        int edge = address.size().edge();

        int ice = 0, crust = 0, wrong = 0, fallen = 0, water = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    var state = level.getBlockState(pos);
                    if (!state.getFluidState().isEmpty())
                        water++;
                    var material = grid.material(x, y, z);
                    if (material == DungeonMaterial.VOID_ICE)
                    {
                        ice++;
                        if (!state.is(RimeContent.VOID_ICE))
                            wrong++;
                    }
                    else if (material == DungeonMaterial.RIME_CRUST)
                    {
                        crust++;
                        if (!state.is(RimeContent.RIME_CRUST))
                            wrong++;
                        else if (!state.canSurvive(level, pos))
                            fallen++;
                    }
                }
            }
        }
        System.out.println("[RimeBastion] " + ice + " void-ice, " + crust + " rime, " + wrong + " misplaced, " + fallen + " unable to stay, " + water + " water");
        if (ice == 0 || crust == 0)
            throw new AssertionError("A Rime Bastion should hold void-ice and rime, found " + ice + " and " + crust);
        if (wrong > 0 || fallen > 0)
            throw new AssertionError(wrong + " frost cells were not placed and " + fallen + " rime cannot stay where it lies");
        if (water > 0)
            throw new AssertionError("A Rime Bastion holds " + water + " fluid blocks");
    }

    // Ice broken without silk touch leaves neither water nor an item
    private static void checkIceLeavesNoWater(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        var pos = address.origin().offset(address.size().edge() / 2, 8, address.size().edge() / 2);
        level.setBlockAndUpdate(pos.below(), Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(pos, RimeContent.VOID_ICE.defaultBlockState());
        level.destroyBlock(pos, true);
        var after = level.getBlockState(pos);
        if (!after.isAir())
            throw new AssertionError("Broken void-ice left " + after);
    }

    private static final BlockPos GALLERY = new BlockPos(0, 150, 0);

    /**
     * Every Rime block on a platform in daylight, stairs in each shape and half, beside crust and ice, seen from all sides, above and below.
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
            for (int x = -1; x <= 15; x++)
            {
                for (int z = -1; z <= 11; z++)
                    level.setBlockAndUpdate(o.offset(x, -1, z), RimeContent.RIME_STONE.defaultBlockState());
            }

            // Row 0: every full block
            Block[] cubes = { RimeContent.RIME_STONE, RimeContent.RIME_STONE_BRICKS, RimeContent.CRACKED_RIME_STONE_BRICKS, RimeContent.FROSTED_RIME_STONE_BRICKS,
                    RimeContent.CHISELED_RIME_STONE, RimeContent.POLISHED_RIME_STONE, RimeContent.RIME_FLAGSTONES, RimeContent.RIME_STONE_PILLAR, RimeContent.VOID_ICE };
            for (int i = 0; i < cubes.length; i++)
                level.setBlockAndUpdate(o.offset(i, 0, 0), cubes[i].defaultBlockState());
            level.setBlockAndUpdate(o.offset(9, 0, 0), RimeContent.RIME_STONE_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));

            // Row 3: a free standing flight of three, a 2-wide flight, and a top-half flight
            var stairs = RimeContent.RIME_STONE_BRICKS_STAIRS.defaultBlockState();
            for (int i = 0; i < 3; i++)
            {
                for (int s = 0; s < i; s++)
                    level.setBlockAndUpdate(o.offset(0, s, 3 + i), RimeContent.RIME_STONE_BRICKS.defaultBlockState());
                level.setBlockAndUpdate(o.offset(0, i, 3 + i), stairs.setValue(StairBlock.FACING, Direction.SOUTH));
                for (int w = 0; w < 2; w++)
                    level.setBlockAndUpdate(o.offset(2 + w, i, 3 + i), stairs.setValue(StairBlock.FACING, Direction.SOUTH));
                level.setBlockAndUpdate(o.offset(5, 2, 3 + i), stairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
            }

            // Corners: an outer and an inner one, bottom and top
            level.setBlockAndUpdate(o.offset(7, 0, 3), stairs.setValue(StairBlock.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(o.offset(8, 0, 3), stairs.setValue(StairBlock.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(o.offset(8, 0, 4), stairs.setValue(StairBlock.FACING, Direction.WEST));
            level.setBlockAndUpdate(o.offset(10, 0, 3), stairs.setValue(StairBlock.FACING, Direction.NORTH));
            level.setBlockAndUpdate(o.offset(11, 0, 3), stairs.setValue(StairBlock.FACING, Direction.NORTH));
            level.setBlockAndUpdate(o.offset(11, 0, 4), stairs.setValue(StairBlock.FACING, Direction.WEST));
            level.setBlockAndUpdate(o.offset(7, 2, 3), stairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
            level.setBlockAndUpdate(o.offset(8, 2, 3), stairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
            level.setBlockAndUpdate(o.offset(8, 2, 4), stairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));

            // Row 8: slabs, a wall, crust on stone and on a stair, ice against a stair
            var slab = RimeContent.RIME_STONE_BRICKS_SLAB.defaultBlockState();
            level.setBlockAndUpdate(o.offset(0, 0, 8), slab);
            level.setBlockAndUpdate(o.offset(1, 0, 8), slab.setValue(SlabBlock.TYPE, SlabType.TOP));
            level.setBlockAndUpdate(o.offset(2, 0, 8), slab.setValue(SlabBlock.TYPE, SlabType.DOUBLE));
            for (int x = 4; x <= 6; x++)
                level.setBlockAndUpdate(o.offset(x, 0, 8), RimeContent.RIME_STONE_BRICKS_WALL.defaultBlockState());
            level.setBlockAndUpdate(o.offset(5, 1, 8), RimeContent.RIME_STONE_BRICKS_WALL.defaultBlockState());
            level.setBlockAndUpdate(o.offset(8, 0, 8), RimeContent.RIME_CRUST.defaultBlockState());
            level.setBlockAndUpdate(o.offset(9, 0, 8), stairs.setValue(StairBlock.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(o.offset(9, 1, 8), RimeContent.RIME_CRUST.defaultBlockState());
            level.setBlockAndUpdate(o.offset(11, 0, 8), stairs.setValue(StairBlock.FACING, Direction.EAST));
            level.setBlockAndUpdate(o.offset(12, 0, 8), RimeContent.VOID_ICE.defaultBlockState());
            level.setBlockAndUpdate(o.offset(11, 0, 9), RimeContent.VOID_ICE.defaultBlockState());
        });

        double cx = GALLERY.getX() + 6, cy = GALLERY.getY() + 0.5, cz = GALLERY.getZ() + 5;
        String[] names = { "south", "west", "north", "east" };
        double[][] eyes = { { cx + 2, cy + 3, cz + 10 }, { cx - 11, cy + 3, cz + 1 }, { cx - 1, cy + 3, cz - 9 }, { cx + 12, cy + 3, cz - 1 } };
        for (int i = 0; i < eyes.length; i++)
        {
            look(server, "overworld", eyes[i][0], eyes[i][1], eyes[i][2], cx, cy, cz);
            settle(context, waitForChunks);
            context.takeScreenshot("rime-gallery-" + names[i]);
        }
        look(server, "overworld", cx, cy + 9, cz + 4, cx, cy, cz);
        settle(context, waitForChunks);
        context.takeScreenshot("rime-gallery-above");

        // Close on the stairs from the side and from behind, where missing faces would show the sky
        look(server, "overworld", GALLERY.getX() - 2.5, cy + 2, GALLERY.getZ() + 4.5, GALLERY.getX() + 2, cy + 1, GALLERY.getZ() + 4.5);
        settle(context, waitForChunks);
        context.takeScreenshot("rime-gallery-stairs-side");
        look(server, "overworld", GALLERY.getX() + 2.5, cy + 2.5, GALLERY.getZ() + 1, GALLERY.getX() + 2.5, cy + 1, GALLERY.getZ() + 5);
        settle(context, waitForChunks);
        context.takeScreenshot("rime-gallery-stairs-back");
        look(server, "overworld", GALLERY.getX() + 8.5, cy + 2.5, GALLERY.getZ() + 7, GALLERY.getX() + 8, cy + 0.5, GALLERY.getZ() + 3.5);
        settle(context, waitForChunks);
        context.takeScreenshot("rime-gallery-corners");
    }

    private static final BlockPos HAZARDS = new BlockPos(40, 150, 0);
    private static final int WAIT_LIMIT = 400;
    /** Ticks for the client to see what the server just did. */
    private static final int CLIENT_CATCH_UP = 4;

    /**
     * Each hazard on its own on a platform in daylight: an icicle over a hunting husk, a breach blowing over another, an effigy woken by a player, and void-ice
     * at night for its glints.
     */
    private static void hazards(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("difficulty normal");
        server.runCommand("kill @e[type=!player]");
        var o = HAZARDS;
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = -2; x <= 30; x++)
            {
                for (int z = -6; z <= 6; z++)
                    level.setBlockAndUpdate(o.offset(x, -1, z), RimeContent.RIME_FLAGSTONES.defaultBlockState());
            }
            // The icicle's ceiling, three open blocks over the floor under its tip
            for (int x = -1; x <= 1; x++)
            {
                for (int z = -1; z <= 1; z++)
                    level.setBlockAndUpdate(o.offset(x, 6, z), RimeContent.RIME_STONE_BRICKS.defaultBlockState());
            }
            var icicle = RimeContent.ICICLE.defaultBlockState();
            level.setBlockAndUpdate(o.offset(0, 5, 0), icicle.setValue(RimeIcicleBlock.SEGMENT, RimeIcicleBlock.Segment.BASE));
            level.setBlockAndUpdate(o.offset(0, 4, 0), icicle.setValue(RimeIcicleBlock.SEGMENT, RimeIcicleBlock.Segment.MIDDLE));
            level.setBlockAndUpdate(o.offset(0, 3, 0), icicle.setValue(RimeIcicleBlock.SEGMENT, RimeIcicleBlock.Segment.TIP));

            // A wall with a breach blowing east down an open run
            for (int z = -2; z <= 2; z++)
            {
                for (int y = 0; y <= 4; y++)
                    level.setBlockAndUpdate(o.offset(10, y, z), RimeContent.RIME_STONE_BRICKS.defaultBlockState());
            }
            level.setBlockAndUpdate(o.offset(10, 2, 0), RimeContent.BREACH.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));

            // An effigy facing west, toward where a player will come
            var effigy = RimeContent.FROZEN_EFFIGY.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST);
            level.setBlockAndUpdate(o.offset(26, 0, 0), effigy);
            level.setBlockAndUpdate(o.offset(26, 1, 0), effigy.setValue(FrozenEffigyBlock.HALF, DoubleBlockHalf.UPPER));
            for (int y = 0; y <= 2; y++)
                for (int z = -1; z <= 1; z++)
                    level.setBlockAndUpdate(o.offset(27, y, z), RimeContent.RIME_STONE_BRICKS.defaultBlockState());
            if (level.getBlockEntity(o.offset(26, 0, 0)) instanceof FrozenEffigyTile tile)
                tile.hold(DungeonMob.VOID_GHOUL);
        });
        waitForChunks.run();

        icicleFalls(context, server, waitForChunks);
        breachBlows(context, server, waitForChunks);
        effigyWakes(context, server, waitForChunks);
        glints(context, server, waitForChunks);
        server.runCommand("kill @e[type=!player]");
        server.runCommand("gamemode spectator @a");
    }

    private static java.util.UUID spawnHusk(MinecraftServer minecraft, BlockPos at, boolean hunting)
    {
        var level = minecraft.overworld();
        var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90, 0);
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        if (hunting)
        {
            var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            stand.snapTo(at.getX() + 0.5, at.getY(), at.getZ() - 3.5, 0, 0);
            level.addFreshEntity(stand);
            husk.setTarget(stand);
        }
        return husk.getUUID();
    }

    private static void icicleFalls(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS;
        look(server, "minecraft:overworld", o.getX() + 4.5, o.getY() + 2.5, o.getZ() + 3.5, o.getX() + 0.5, o.getY() + 2.5, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("rime-icicle-hanging");

        var husk = server.computeOnServer(minecraft -> spawnHusk(minecraft, o, true));
        waitFor(context, server, "the icicle to work loose",
                minecraft -> !minecraft.overworld().getEntitiesOfClass(LooseIcicle.class, new AABB(o).inflate(2, 8, 2)).isEmpty());
        if (server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(o.offset(0, 5, 0)).isAir()))
            throw new AssertionError("The loosened icicle left its blocks behind");
        context.waitTicks(LooseIcicle.HOLD_TICKS / 2);
        context.takeScreenshot("rime-icicle-shaking");
        context.waitTicks(LooseIcicle.HOLD_TICKS / 2 + 3);
        context.takeScreenshot("rime-icicle-falling");
        waitFor(context, server, "the icicle to shatter",
                minecraft -> minecraft.overworld().getEntitiesOfClass(LooseIcicle.class, new AABB(o).inflate(2, 8, 2)).isEmpty());
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("rime-icicle-shattered");

        float health = server.computeOnServer(minecraft -> ((LivingEntity) minecraft.overworld().getEntity(husk)).getHealth());
        System.out.println("[RimeBastion] husk under the icicle has " + health + " health");
        // A husk's two points of armour take a little off the blow
        if (health > 20 - (LooseIcicle.LONG_DAMAGE - 1))
            throw new AssertionError("A three-block icicle should hurt the husk under it by " + LooseIcicle.LONG_DAMAGE + ", it has " + health + " left");
        server.runCommand("kill @e[type=!player]");
    }

    private static void breachBlows(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS;
        var breach = o.offset(10, 2, 0);
        var husk = server.computeOnServer(minecraft -> spawnHusk(minecraft, o.offset(13, 0, 0), false));
        long seed = BreachCycle.seed(breach);
        look(server, "minecraft:overworld", breach.getX() + 4.5, breach.getY() + 1.5, breach.getZ() + 6.5, breach.getX() + 4.5, breach.getY(), breach.getZ() + 0.5);

        waitFor(context, server, "the breach's warning",
                minecraft -> BreachCycle.phase(seed, minecraft.overworld().getGameTime()) == BreachCycle.Phase.WARNING
                        && BreachCycle.ticksUntilBlowing(seed, minecraft.overworld().getGameTime()) <= BreachCycle.WARNING_TICKS / 2);
        context.takeScreenshot("rime-breach-warning");
        waitFor(context, server, "the breach to blow",
                minecraft -> BreachCycle.phase(seed, minecraft.overworld().getGameTime()) == BreachCycle.Phase.BLOWING);
        context.waitTicks(25);
        context.takeScreenshot("rime-breach-gust-side");
        look(server, "minecraft:overworld", breach.getX() + 7.5, breach.getY() + 0.7, breach.getZ() + 0.5, breach.getX() + 0.5, breach.getY() + 0.5, breach.getZ() + 0.5);
        context.waitTicks(4);
        context.takeScreenshot("rime-breach-gust-inside");

        int frozen = server.computeOnServer(minecraft -> ((LivingEntity) minecraft.overworld().getEntity(husk)).getTicksFrozen());
        System.out.println("[RimeBastion] husk in the gust is frozen " + frozen + " ticks");
        if (frozen <= 0)
            throw new AssertionError("The husk standing in the breach's gust did not freeze");
        server.runCommand("kill @e[type=!player]");
    }

    private static void effigyWakes(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS;
        var effigy = o.offset(26, 0, 0);
        look(server, "minecraft:overworld", effigy.getX() - 5.5, effigy.getY() + 1.7, effigy.getZ() + 2.5, effigy.getX() + 0.5, effigy.getY() + 1, effigy.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("rime-effigy-held");
        look(server, "minecraft:overworld", effigy.getX() - 2.5, effigy.getY() + 1.4, effigy.getZ() - 1.5, effigy.getX() + 0.5, effigy.getY() + 1, effigy.getZ() + 0.5);
        context.waitTicks(5);
        context.takeScreenshot("rime-effigy-held-close");

        // A spectator never wakes it: stand on the floor in reach as a player
        look(server, "minecraft:overworld", effigy.getX() - 2.5, effigy.getY() + EYE_HEIGHT, effigy.getZ() + 0.5, effigy.getX() + 0.5, effigy.getY() + 1, effigy.getZ() + 0.5);
        server.runCommand("gamemode adventure @a");
        waitFor(context, server, "the effigy to crack",
                minecraft -> minecraft.overworld().getBlockEntity(effigy) instanceof FrozenEffigyTile tile && tile.crackStart() != FrozenEffigyTile.NOT_CRACKING);
        context.waitTicks(FrozenEffigyTile.CRACK_TICKS / 2);
        context.takeScreenshot("rime-effigy-cracking");
        waitFor(context, server, "the effigy to shatter", minecraft -> minecraft.overworld().getBlockState(effigy).isAir());
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("rime-effigy-shattered");
        server.runCommand("gamemode spectator @a");

        int freed = server.computeOnServer(minecraft -> minecraft.overworld().getEntities(DungeonMobSpawner.type(DungeonMob.VOID_GHOUL),
                new AABB(effigy).inflate(3), entity -> true).size());
        if (freed != 1)
            throw new AssertionError("Expected the effigy to free one ghoul, found " + freed);
        if (server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(effigy.above()).isAir()))
            throw new AssertionError("The effigy's upper half stayed after it shattered");
        server.runCommand("kill @e[type=!player]");
    }

    private static void glints(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS.offset(18, 0, -5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = 0; x < 5; x++)
                for (int y = 0; y < 4; y++)
                    for (int z = 0; z < 2; z++)
                        level.setBlockAndUpdate(o.offset(x, y, z), RimeContent.VOID_ICE.defaultBlockState());
        });
        server.runCommand("time set midnight");
        look(server, "minecraft:overworld", o.getX() + 2.5, o.getY() + 2, o.getZ() + 5.5, o.getX() + 2.5, o.getY() + 2, o.getZ() + 1);
        settle(context, waitForChunks);
        // Glints are rare by design: wait for each of a few and capture it while it shines
        for (int shot = 0; shot < 3; shot++)
        {
            int before = context.computeOnClient(minecraft -> RimeGlintParticle.spawned());
            for (int tick = 0; tick < WAIT_LIMIT && context.computeOnClient(minecraft -> RimeGlintParticle.spawned()) == before; tick++)
                context.waitTick();
            if (context.computeOnClient(minecraft -> RimeGlintParticle.spawned()) == before)
                throw new AssertionError("No glint on the void-ice in " + WAIT_LIMIT + " ticks");
            context.waitTicks(2);
            context.takeScreenshot("rime-glint-" + shot);
        }
        server.runCommand("time set noon");
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, java.util.function.Predicate<MinecraftServer> condition)
    {
        for (int tick = 0; tick < WAIT_LIMIT; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    private static void tour(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        DungeonPlan plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        var name = "rime-" + plan.blueprint().layout().name().toLowerCase();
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
            double cx = origin.getX() + (room.minX() + room.maxX()) / 2.0 + 0.5;
            double cz = origin.getZ() + (room.minZ() + room.maxZ()) / 2.0 + 0.5;
            double eye = origin.getY() + room.minY() + 2.6;
            look(server, cx, eye, cz, alongX ? origin.getX() + room.maxX() : cx, eye + 1.4, alongX ? cz : origin.getZ() + room.maxZ());
            settle(context, waitForChunks);
            context.takeScreenshot(name + "-" + room.kind.name());

            if (room.kind.name().equals("round_tower") || room.kind.name().equals("curtain_wall") || room.kind.name().equals("great_hall"))
            {
                // From a corner, looking up across the room at its stairs and roof
                // From the first open cell along the diagonal: a camera inside the wall sees through it, every face against it culled
                int inset = 1;
                int eyeY = room.minY() + 2;
                while (inset < (room.maxX() - room.minX()) / 2 && (!plan.grid().material(room.minX() + inset, eyeY, room.minZ() + inset).isPassable()
                        || !plan.grid().material(room.minX() + inset, eyeY + 1, room.minZ() + inset).isPassable()))
                    inset++;
                System.out.println("[RimeBastion] " + room.kind.name() + " corner camera " + inset + " in, the plain corner holds "
                        + plan.grid().material(room.minX() + 1, eyeY, room.minZ() + 1));
                double fromX = origin.getX() + room.minX() + inset + 0.5;
                double fromZ = origin.getZ() + room.minZ() + inset + 0.5;
                look(server, fromX, eye, fromZ, cx, origin.getY() + room.maxY() - 2, cz);
                settle(context, waitForChunks);
                context.takeScreenshot(name + "-" + room.kind.name() + "-up");
                stairsCloseUp(context, server, plan, origin, room, name + "-" + room.kind.name(), waitForChunks);
            }
        }

        var overlook = origin.offset(address.size().edge() * 3 / 4, address.size().edge() * 2 / 3, address.size().edge() * 3 / 4);
        look(server, overlook.getX(), overlook.getY(), overlook.getZ(), origin.getX() + centre / 2, origin.getY() + centre / 2, origin.getZ() + centre / 2);
        settle(context, waitForChunks);
        context.takeScreenshot(name + "-overview");
    }

    // A few blocks from the room's middle stair, from either side and from below
    private static void stairsCloseUp(ClientGameTestContext context, TestServerContext server, DungeonPlan plan, BlockPos origin, DungeonRoom room, String name, Runnable waitForChunks)
    {
        var grid = plan.grid();
        var found = new ArrayList<int[]>();
        for (int y = room.minY(); y <= room.maxY(); y++)
        {
            for (int z = room.minZ(); z <= room.maxZ(); z++)
            {
                for (int x = room.minX(); x <= room.maxX(); x++)
                {
                    if (grid.material(x, y, z) == DungeonMaterial.STAIRS)
                        found.add(new int[] { x, y, z });
                }
            }
        }
        if (found.isEmpty())
            return;
        var at = found.get(found.size() / 2);
        double x = origin.getX() + at[0] + 0.5, y = origin.getY() + at[1] + 0.5, z = origin.getZ() + at[2] + 0.5;
        // Only from open cells, as a camera inside a block sees through it
        int[][] offsets = { { 3, 1, 2 }, { -3, 1, -2 }, { 2, 1, -3 }, { -2, 1, 3 }, { 1, -3, 2 }, { -1, -3, -2 }, { 4, 0, 0 }, { 0, 0, 4 }, { -4, 0, 0 }, { 0, 0, -4 } };
        int shots = 0;
        for (var offset : offsets)
        {
            int ex = at[0] + offset[0], ey = at[1] + offset[1], ez = at[2] + offset[2];
            if (ey < 0 || ey >= grid.width || !grid.material(ex, ey, ez).isPassable())
                continue;
            look(server, origin.getX() + ex + 0.5, origin.getY() + ey + 0.5, origin.getZ() + ez + 0.5, x, y, z);
            settle(context, waitForChunks);
            context.takeScreenshot(name + "-stairs-" + shots);
            if (++shots == 3)
                return;
        }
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
