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
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.saltpits.FallingTimber;
import net.voxelindustry.voidheart.common.content.saltpits.FiredampTile;
import net.voxelindustry.voidheart.common.content.saltpits.OreCartTile;
import net.voxelindustry.voidheart.common.content.saltpits.RottenTimberBlock;
import net.voxelindustry.voidheart.common.content.saltpits.RunawayCart;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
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

/**
 * The Salt Pits' blocks seen in daylight, each hazard acting on what comes near (rotten scaffolding giving way under a weight, a runaway cart
 * striking a mob and crashing, firedamp lit by a burning mob rolling over another), its sounds resolving to real files and playing, the dungeon's
 * seeps and carts written as the plan asks, and a tour of a medium and a large pit for review.
 */
public class SaltPitsClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 64;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int CLIENT_CATCH_UP = 4;
    private static final List<SoundEvent> SOUNDS = List.of(VoidHeartSounds.SALT_PITS_LOOP, VoidHeartSounds.SALT_PITS_MOOD, VoidHeartSounds.SALT_PITS_ADDITIONS,
            VoidHeartSounds.ROTTEN_TIMBER_CREAK, VoidHeartSounds.ROTTEN_TIMBER_GIVE, VoidHeartSounds.ROTTEN_TIMBER_SPLINTER,
            VoidHeartSounds.FIREDAMP_HISS, VoidHeartSounds.FIREDAMP_IGNITE, VoidHeartSounds.FIREDAMP_ROAR,
            VoidHeartSounds.CART_RELEASE, VoidHeartSounds.CART_RUMBLE, VoidHeartSounds.CART_HIT, VoidHeartSounds.CART_CRASH);
    private static final List<SoundEvent> HAZARD_SOUNDS = List.of(VoidHeartSounds.ROTTEN_TIMBER_CREAK, VoidHeartSounds.ROTTEN_TIMBER_GIVE,
            VoidHeartSounds.FIREDAMP_IGNITE, VoidHeartSounds.FIREDAMP_ROAR, VoidHeartSounds.CART_RELEASE, VoidHeartSounds.CART_RUMBLE, VoidHeartSounds.CART_HIT,
            VoidHeartSounds.CART_CRASH);
    private static final int SOUND_DRAWS = 400;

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
            context.runOnClient(SaltPitsClientTest::checkSoundsResolve);

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            var medium = find(seed, DungeonSize.MEDIUM);
            var large = find(seed, DungeonSize.LARGE);

            gallery(context, server, waitForChunks);
            scaffolding(context, server, waitForChunks);
            cart(context, server, waitForChunks);
            firedamp(context, server, waitForChunks);
            expectHeard(HAZARD_SOUNDS, "the hazards");

            server.runOnServer(minecraft -> checkHazardsWritten(minecraft, medium, seed));
            server.runOnServer(minecraft -> checkHazardsWritten(minecraft, large, seed));
            tour(context, server, medium, seed, waitForChunks);
            expectHeard(List.of(VoidHeartSounds.SALT_PITS_LOOP), "the pits");
            tour(context, server, large, seed, waitForChunks);

            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static void checkSoundsResolve(net.minecraft.client.Minecraft minecraft)
    {
        var random = RandomSource.create(17);
        for (var event : SOUNDS)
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

    private static DungeonAddress find(long seed, DungeonSize size)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(size, DungeonTheme.SALT_PITS, 4, index);
            if (!VoidDungeons.plan(seed, address).firedamp().isEmpty())
                return address;
        }
        throw new AssertionError("No " + size + " Salt Pits with firedamp found");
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
     * Every seep of the plan holds its pocket in the world, idle, with its blue lamps lit; every cart stands on its platform and finds its trip.
     */
    private static void checkHazardsWritten(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var plan = VoidDungeons.plan(seed, address);
        var problems = new ArrayList<String>();
        for (var pocket : plan.firedamp())
        {
            var pos = origin.offset(pocket.x(), pocket.y(), pocket.z());
            if (!(level.getBlockEntity(pos) instanceof FiredampTile tile))
            {
                problems.add("no seep at " + pos.toShortString() + ", found " + level.getBlockState(pos));
                continue;
            }
            if (tile.cells().size() != pocket.cells().size() || !tile.isIdle())
                problems.add("seep at " + pos.toShortString() + " holds " + tile.cells().size() + " of " + pocket.cells().size() + " cells, idle " + tile.isIdle());
            for (var cell : tile.cells())
            {
                if (!level.getBlockState(cell).isAir())
                    problems.add("gas cell " + cell.toShortString() + " holds " + level.getBlockState(cell));
            }
        }
        var grid = plan.grid();
        int edge = address.size().edge();
        int carts = 0, armed = 0, blue = 0, glow = 0;
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    var material = grid.material(x, y, z);
                    var pos = origin.offset(x, y, z);
                    var state = level.getBlockState(pos);
                    if (material == DungeonMaterial.ORE_CART)
                    {
                        carts++;
                        if (!state.is(SaltPitsContent.ORE_CART))
                            problems.add("cart at " + pos.toShortString() + " is " + state);
                        else if (OreCartTile.findTrip(level, pos, state.getValue(HorizontalDirectionalBlock.FACING)) != null)
                            armed++;
                    }
                    else if (material == DungeonMaterial.FIREDAMP_LAMP)
                    {
                        blue++;
                        if (!state.is(Blocks.SOUL_LANTERN))
                            problems.add("blue lamp at " + pos.toShortString() + " is " + state);
                    }
                    else if (material == DungeonMaterial.SALT_GLOW)
                    {
                        glow++;
                        if (!state.is(SaltPitsContent.SALT_GLOW))
                            problems.add("glowing salt at " + pos.toShortString() + " is " + state);
                    }
                }
            }
        }
        System.out.println("[SaltPits] " + address + ": " + plan.firedamp().size() + " pockets, " + carts + " carts (" + armed + " with a trip), " + blue
                           + " blue lamps, " + glow + " glowing salt");
        if (!problems.isEmpty())
            throw new AssertionError("Salt Pits hazards not written as planned: " + problems.subList(0, Math.min(12, problems.size())));
        if (carts > 0 && armed < carts)
            throw new AssertionError((carts - armed) + " of " + carts + " carts find no tripwire down their line");
    }

    private static final BlockPos GALLERY = new BlockPos(0, 150, 0);

    /**
     * Every Salt Pits block on a platform in daylight: panels of the varied cubes, so their random drawings show side by side, the brick family,
     * the scaffolding's three stages, the props and a hanging chandelier.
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
            for (int x = -1; x <= 30; x++)
            {
                for (int z = -1; z <= 12; z++)
                    level.setBlockAndUpdate(o.offset(x, -1, z), SaltPitsContent.PIT_ROCK.defaultBlockState());
            }
            // Row 0: a wall of 4x3 panels, one per cube
            Block[] panels = { SaltPitsContent.ROCK_SALT, SaltPitsContent.SALT_BRICKS, SaltPitsContent.CUT_SALT, SaltPitsContent.CARVED_SALT, SaltPitsContent.SALT_GLOW,
                    SaltPitsContent.PIT_ROCK, SaltPitsContent.SALT_PILLAR };
            for (int i = 0; i < panels.length; i++)
            {
                for (int dx = 0; dx < 4; dx++)
                {
                    for (int y = 0; y < 3; y++)
                        level.setBlockAndUpdate(o.offset(i * 4 + dx, y, 0), panels[i].defaultBlockState());
                }
            }
            level.setBlockAndUpdate(o.offset(28, 0, 0), SaltPitsContent.SALT_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            level.setBlockAndUpdate(o.offset(29, 0, 0), SaltPitsContent.FIREDAMP_SEEP.defaultBlockState());
            // Row 4: a flight of stairs, slabs and a wall
            var stairs = SaltPitsContent.SALT_BRICK_STAIRS.defaultBlockState();
            for (int i = 0; i < 3; i++)
            {
                for (int s = 0; s < i; s++)
                    level.setBlockAndUpdate(o.offset(i, s, 4), SaltPitsContent.SALT_BRICKS.defaultBlockState());
                level.setBlockAndUpdate(o.offset(i, i, 4), stairs.setValue(StairBlock.FACING, Direction.EAST));
            }
            var slab = SaltPitsContent.SALT_BRICK_SLAB.defaultBlockState();
            level.setBlockAndUpdate(o.offset(5, 0, 4), slab);
            level.setBlockAndUpdate(o.offset(6, 0, 4), slab.setValue(SlabBlock.TYPE, SlabType.TOP));
            for (int x = 8; x <= 10; x++)
                level.setBlockAndUpdate(o.offset(x, 0, 4), SaltPitsContent.SALT_BRICK_WALL.defaultBlockState());
            // Rotten timber in its three stages
            for (int stage = 0; stage <= RottenTimberBlock.SPLIT_STEPS; stage++)
                level.setBlockAndUpdate(o.offset(13 + stage, 0, 4), SaltPitsContent.ROTTEN_TIMBER.defaultBlockState().setValue(RottenTimberBlock.STAGE, stage));
            // Row 8: the props facing the camera, and a chandelier under an arch
            level.setBlockAndUpdate(o.offset(1, 0, 8), SaltPitsContent.ORE_CART.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
            level.setBlockAndUpdate(o.offset(3, 0, 8), SaltPitsContent.CART_WRECK.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(o.offset(5, 0, 8), SaltPitsContent.SPILLED_ORE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(o.offset(6, 0, 8), SaltPitsContent.SPILLED_ORE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
            for (int y = 0; y <= 3; y++)
            {
                level.setBlockAndUpdate(o.offset(8, y, 8), SaltPitsContent.SALT_PILLAR.defaultBlockState());
                level.setBlockAndUpdate(o.offset(12, y, 8), SaltPitsContent.SALT_PILLAR.defaultBlockState());
            }
            for (int x = 8; x <= 12; x++)
                level.setBlockAndUpdate(o.offset(x, 4, 8), SaltPitsContent.CARVED_SALT.defaultBlockState());
            level.setBlockAndUpdate(o.offset(10, 3, 8), SaltPitsContent.SALT_CHANDELIER.defaultBlockState());
        });
        double cx = GALLERY.getX() + 14, cy = GALLERY.getY() + 1, cz = GALLERY.getZ() + 5;
        look(server, "overworld", cx, cy + 4, cz + 12, cx, cy, cz);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-gallery-south");
        look(server, "overworld", cx - 4, cy + 2, cz + 6, cx - 4, cy, cz - 5);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-gallery-panels-west");
        look(server, "overworld", cx + 10, cy + 2, cz + 6, cx + 10, cy, cz - 5);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-gallery-panels-east");
        look(server, "overworld", GALLERY.getX() + 6, cy + 1.5, GALLERY.getZ() + 12, GALLERY.getX() + 6, cy - 0.5, GALLERY.getZ() + 8);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-gallery-props");
        look(server, "overworld", GALLERY.getX() + 14, cy + 1.5, GALLERY.getZ() + 7, GALLERY.getX() + 14, cy - 1, GALLERY.getZ() + 4);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-gallery-timber");
        server.runCommand("time set midnight");
        look(server, "overworld", GALLERY.getX() + 10.5, cy + 1, GALLERY.getZ() + 12, GALLERY.getX() + 10.5, cy + 2.5, GALLERY.getZ() + 8.5);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-gallery-chandelier-night");
        server.runCommand("time set noon");
    }

    private static final BlockPos HAZARDS = new BlockPos(60, 150, 0);

    private static void floor(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1, Block block)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
                level.setBlockAndUpdate(o.offset(x, -1, z), block.defaultBlockState());
        }
    }

    /**
     * A bridge of rotten scaffolding five long between two posts, three blocks over the floor. A weight set on its middle sets it creaking, it
     * splits twice and gives way, and the boards beside it follow one by one.
     */
    private static void scaffolding(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("kill @e[type=!player]");
        var o = HAZARDS;
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, -3, 9, -3, 3, SaltPitsContent.PIT_ROCK);
            for (int y = 0; y <= 2; y++)
            {
                level.setBlockAndUpdate(o.offset(0, y, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
                level.setBlockAndUpdate(o.offset(6, y, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
            }
            for (int x = 0; x <= 6; x++)
                level.setBlockAndUpdate(o.offset(x, 3, 0), SaltPitsContent.ROTTEN_TIMBER.defaultBlockState());
        });
        look(server, "minecraft:overworld", o.getX() + 3.5, o.getY() + 3.5, o.getZ() + 6.5, o.getX() + 3.5, o.getY() + 3, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-scaffold-whole");
        // An armor stand has weight and falls onto it, where a mob without its AI would never move to step on anything
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            stand.snapTo(o.getX() + 3.5, o.getY() + 5, o.getZ() + 0.5, 0, 0);
            level.addFreshEntity(stand);
        });
        var middle = o.offset(3, 3, 0);
        waitFor(context, server, "the board to split", minecraft -> stage(minecraft, middle) >= 1);
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("salt-scaffold-split-1");
        waitFor(context, server, "the board to split through", minecraft -> stage(minecraft, middle) >= 2);
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("salt-scaffold-split-2");
        waitFor(context, server, "the board to give way", minecraft -> minecraft.overworld().getBlockState(middle).isAir());
        context.waitTicks(3);
        context.takeScreenshot("salt-scaffold-falling");
        int fell = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(FallingTimber.class, new AABB(o).inflate(10)).size());
        System.out.println("[SaltPits] " + fell + " boards falling just after the first gave way");
        waitFor(context, server, "the whole bridge to fall", minecraft ->
        {
            for (int x = 0; x <= 6; x++)
            {
                if (!minecraft.overworld().getBlockState(o.offset(x, 3, 0)).isAir())
                    return false;
            }
            return true;
        });
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("salt-scaffold-gone");
        waitFor(context, server, "the falling boards to burst",
                minecraft -> minecraft.overworld().getEntitiesOfClass(FallingTimber.class, new AABB(o).inflate(10)).isEmpty());
        server.runCommand("kill @e[type=!player]");
    }

    private static int stage(MinecraftServer minecraft, BlockPos pos)
    {
        var state = minecraft.overworld().getBlockState(pos);
        return state.is(SaltPitsContent.ROTTEN_TIMBER) ? state.getValue(RottenTimberBlock.STAGE) : RottenTimberBlock.SPLIT_STEPS + 1;
    }

    private static UUID spawnHusk(MinecraftServer minecraft, double x, double y, double z)
    {
        var level = minecraft.overworld();
        var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.snapTo(x, y, z, 90, 0);
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        return husk.getUUID();
    }

    /**
     * A cart on its platform at the top of a slope, a line running east from it with a tripwire across and a husk standing on the line, and a salt
     * wall at its end. The wire is tripped by hand: the cart runs, strikes the husk aside and crashes into a wreck and spilled ore.
     */
    private static void cart(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("kill @e[type=!player]");
        var o = HAZARDS.offset(0, 0, 12);
        int end = 24;
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, -2, end + 1, -3, 3, SaltPitsContent.PIT_ROCK);
            level.setBlockAndUpdate(o, SaltPitsContent.CUT_SALT.defaultBlockState());
            level.setBlockAndUpdate(o.above(), SaltPitsContent.ORE_CART.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
            level.setBlockAndUpdate(o.east(), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.ASCENDING_WEST));
            for (int x = 2; x < end; x++)
                level.setBlockAndUpdate(o.offset(x, 0, 0), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
            level.setBlockAndUpdate(o.offset(6, 0, 0), Blocks.TRIPWIRE.defaultBlockState().setValue(TripWireBlock.EAST, true).setValue(TripWireBlock.WEST, true));
            for (int y = 0; y <= 2; y++)
            {
                for (int z = -1; z <= 1; z++)
                    level.setBlockAndUpdate(o.offset(end, y, z), SaltPitsContent.SALT_BRICKS.defaultBlockState());
            }
        });
        var husk = server.computeOnServer(minecraft -> spawnHusk(minecraft, o.getX() + 12.5, o.getY(), o.getZ() + 0.5));
        // A mob without its AI never moves, so the shove shows on an armor stand further down the line
        var stand = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var entity = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            entity.snapTo(o.getX() + 18.5, o.getY(), o.getZ() + 0.5, 0, 0);
            level.addFreshEntity(entity);
            return entity.getUUID();
        });
        look(server, "minecraft:overworld", o.getX() + 9.5, o.getY() + 3, o.getZ() + 8.5, o.getX() + 9.5, o.getY(), o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-cart-waiting");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var wire = o.offset(6, 0, 0);
            level.setBlockAndUpdate(wire, level.getBlockState(wire).setValue(TripWireBlock.POWERED, true));
        });
        waitFor(context, server, "the cart to run",
                minecraft -> !minecraft.overworld().getEntitiesOfClass(RunawayCart.class, new AABB(o).inflate(end + 4, 4, 4)).isEmpty());
        context.waitTicks(8);
        context.takeScreenshot("salt-cart-running");
        waitFor(context, server, "the cart to crash",
                minecraft -> minecraft.overworld().getEntitiesOfClass(RunawayCart.class, new AABB(o).inflate(end + 4, 4, 4)).isEmpty());
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("salt-cart-crashed");
        look(server, "minecraft:overworld", o.getX() + end - 4.5, o.getY() + 2.5, o.getZ() + 3.5, o.getX() + end - 1, o.getY(), o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("salt-cart-wreck");

        var report = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var entity = (LivingEntity) level.getEntity(husk);
            var shoved = level.getEntity(stand);
            int wrecks = 0, ore = 0;
            for (var pos : BlockPos.betweenClosed(o.offset(end - 5, -1, -3), o.offset(end, 2, 3)))
            {
                if (level.getBlockState(pos).is(SaltPitsContent.CART_WRECK))
                    wrecks++;
                if (level.getBlockState(pos).is(SaltPitsContent.SPILLED_ORE))
                    ore++;
            }
            boolean wireGone = !level.getBlockState(o.offset(6, 0, 0)).is(Blocks.TRIPWIRE);
            return new double[] { entity.getHealth(), shoved == null ? -1 : Math.abs(shoved.getZ() - (o.getZ() + 0.5)), wrecks, ore, wireGone ? 1 : 0 };
        });
        System.out.printf("[SaltPits] husk struck by the cart: %.1f health, armor stand pushed %.2f aside; %d wreck, %d spilled ore, wire snapped %b%n", report[0], report[1],
                (int) report[2], (int) report[3], report[4] > 0);
        // A husk's two points of armour take a little off the blow
        if (report[0] > 20 - (RunawayCart.DAMAGE - 2))
            throw new AssertionError("The cart should hurt the husk on its line by " + RunawayCart.DAMAGE + ", it has " + report[0] + " left");
        if (report[1] < 0.3)
            throw new AssertionError("The cart should knock the armor stand aside, it stands " + report[1] + " off the line");
        if (report[2] != 1 || report[3] < 1)
            throw new AssertionError("The crash should leave a wreck and spilled ore, found " + (int) report[2] + " and " + (int) report[3]);
        server.runCommand("kill @e[type=!player]");
    }

    /**
     * A seep in a pit's floor holding the air over it, a soul lantern in reach and two husks: at night the gas shimmers, a burning husk lights it,
     * the flame rolls over the other husk and burns it, and the spent pocket puts its lamp back to plain copper.
     */
    private static void firedamp(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("kill @e[type=!player]");
        server.runCommand("time set midnight");
        var o = HAZARDS.offset(0, 0, 30);
        var seep = o.offset(4, -1, 4);
        var lamp = o.offset(0, 2, 4);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, -1, 9, -1, 9, SaltPitsContent.ROCK_SALT);
            // A low wall round three sides, open to the south for the camera
            for (int x = -1; x <= 9; x++)
            {
                for (int y = 0; y <= 3; y++)
                {
                    level.setBlockAndUpdate(o.offset(x, y, -1), SaltPitsContent.ROCK_SALT.defaultBlockState());
                    if (x == -1 || x == 9)
                    {
                        for (int z = 0; z <= 8; z++)
                            level.setBlockAndUpdate(o.offset(x, y, z), SaltPitsContent.ROCK_SALT.defaultBlockState());
                    }
                }
            }
            level.setBlockAndUpdate(seep, SaltPitsContent.FIREDAMP_SEEP.defaultBlockState());
            level.setBlockAndUpdate(lamp.west(), SaltPitsContent.ROCK_SALT.defaultBlockState());
            level.setBlockAndUpdate(lamp, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            level.setBlockAndUpdate(lamp.below(), SaltPitsContent.ROCK_SALT.defaultBlockState());
            var cells = new ArrayList<BlockPos>();
            for (int x = 0; x <= 8; x++)
            {
                for (int z = 0; z <= 8; z++)
                {
                    for (int y = 0; y < 3; y++)
                    {
                        var cell = o.offset(x, y, z);
                        if (level.getBlockState(cell).isAir())
                            cells.add(cell);
                    }
                }
            }
            if (level.getBlockEntity(seep) instanceof FiredampTile tile)
                tile.hold(cells);
        });
        var victim = server.computeOnServer(minecraft -> spawnHusk(minecraft, o.getX() + 7.5, o.getY(), o.getZ() + 7.5));
        look(server, "minecraft:overworld", o.getX() + 4.5, o.getY() + 3.5, o.getZ() + 13.5, o.getX() + 4.5, o.getY() + 0.5, o.getZ() + 3.5);
        settle(context, waitForChunks);
        context.waitTicks(40);
        context.takeScreenshot("salt-firedamp-idle");
        look(server, "minecraft:overworld", o.getX() + 4.5, o.getY() + 0.8, o.getZ() + 9.5, o.getX() + 4.5, o.getY() + 0.2, o.getZ() + 3.5);
        context.waitTicks(40);
        context.takeScreenshot("salt-firedamp-idle-low");
        look(server, "minecraft:overworld", o.getX() + 4.5, o.getY() + 3.5, o.getZ() + 13.5, o.getX() + 4.5, o.getY() + 0.5, o.getZ() + 3.5);
        context.waitTicks(5);
        // A husk already burning walks into the gas
        server.runOnServer(minecraft ->
        {
            var uuid = spawnHusk(minecraft, o.getX() + 1.5, o.getY(), o.getZ() + 1.5);
            minecraft.overworld().getEntity(uuid).igniteForSeconds(20);
        });
        waitFor(context, server, "the gas to light", minecraft -> minecraft.overworld().getBlockEntity(seep) instanceof FiredampTile tile && tile.isLit());
        context.waitTicks(30);
        context.takeScreenshot("salt-firedamp-rolling");
        context.waitTicks(40);
        context.takeScreenshot("salt-firedamp-rolling-late");
        waitFor(context, server, "the gas to burn out", minecraft -> minecraft.overworld().getBlockEntity(seep) instanceof FiredampTile tile && tile.isSpent());
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("salt-firedamp-spent");
        var report = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var entity = (LivingEntity) level.getEntity(victim);
            return new Object[] { entity.getHealth(), entity.getRemainingFireTicks(), level.getBlockState(lamp) };
        });
        System.out.println("[SaltPits] husk in the gas: " + report[0] + " health, " + report[1] + " fire ticks; lamp is now " + report[2]);
        if ((float) report[0] > 20 - FiredampTile.DAMAGE + 1)
            throw new AssertionError("The flame should hurt the husk in the gas, it has " + report[0] + " health");
        if (!((net.minecraft.world.level.block.state.BlockState) report[2]).is(FiredampTile.PLAIN_LAMP))
            throw new AssertionError("The spent pocket should put its lamp back to plain copper, it is " + report[2]);
        server.runCommand("kill @e[type=!player]");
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
        var name = "salt-" + address.size().getSerializedName();
        int[] entry = plan.entry();
        double centre = address.size().edge() / 2.0;
        look(server, origin.getX() + entry[0] + 0.5, origin.getY() + entry[1] + 1.6, origin.getZ() + entry[2] + 0.5, origin.getX() + centre,
                origin.getY() + entry[1] + 3, origin.getZ() + centre);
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
            if (room.kind.name().equals("stair_hall") || room.kind.name().equals("shaft") || room.kind.name().equals("chapel"))
            {
                // From the first open cell in from a corner, looking up across the room
                int inset = 1;
                int eyeY = room.minY() + 2;
                while (inset < (room.maxX() - room.minX()) / 2 && (!plan.grid().material(room.minX() + inset, eyeY, room.minZ() + inset).isPassable()
                        || !plan.grid().material(room.minX() + inset, eyeY + 1, room.minZ() + inset).isPassable()))
                    inset++;
                look(server, origin.getX() + room.minX() + inset + 0.5, eye, origin.getZ() + room.minZ() + inset + 0.5, cx, origin.getY() + room.maxY() - 2, cz);
                settle(context, waitForChunks);
                context.takeScreenshot(name + "-" + room.kind.name() + "-up");
            }
        }
        // Each pocket of firedamp from beside its seep
        int shots = 0;
        for (var pocket : plan.firedamp())
        {
            if (shots++ == 2)
                break;
            var cell = pocket.cells().getLast();
            look(server, origin.getX() + cell[0] + 0.5, origin.getY() + pocket.y() + 2.6, origin.getZ() + cell[2] + 0.5, origin.getX() + pocket.x() + 0.5,
                    origin.getY() + pocket.y() + 1, origin.getZ() + pocket.z() + 0.5);
            settle(context, waitForChunks);
            context.takeScreenshot(name + "-firedamp-" + shots);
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
