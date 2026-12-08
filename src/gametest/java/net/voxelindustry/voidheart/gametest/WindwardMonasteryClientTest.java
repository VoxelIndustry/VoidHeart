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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.client.MonasteryFog;
import net.voxelindustry.voidheart.common.content.monastery.BellYokeTile;
import net.voxelindustry.voidheart.common.content.monastery.GustCycle;
import net.voxelindustry.voidheart.common.content.monastery.IconPanelBlock;
import net.voxelindustry.voidheart.common.content.monastery.MonasteryContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.minecraft.world.level.block.StairBlock;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomCanvas;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Windward Monastery's gusts push what stands in them toward the edge and spare what shelters in a wall's lee, a sneaking player less than a
 * walking one; its crumbling rock gives way under a mob, which a net catches, and stays gone; its yokes are placed where the plan keeps them; its
 * sounds resolve and play; and a tour of each size for review.
 */
public class WindwardMonasteryClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 32;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int CLIENT_CATCH_UP = 4;
    private static final List<SoundEvent> SOUNDS = List.of(VoidHeartSounds.MONASTERY_LOOP, VoidHeartSounds.MONASTERY_MOOD, VoidHeartSounds.MONASTERY_ADDITIONS,
            VoidHeartSounds.YOKE_STREAMERS, VoidHeartSounds.YOKE_GUST, VoidHeartSounds.CRUMBLE_TRICKLE, VoidHeartSounds.CRUMBLE_FALL);
    private static final List<SoundEvent> HAZARD_SOUNDS = SOUNDS.subList(3, SOUNDS.size());
    private static final int SOUND_DRAWS = 400;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    private static final BlockPos PLATFORM = new BlockPos(0, 150, 0);
    /** The yoke stands over the platform's floor, its wind blowing east. */
    private static final BlockPos YOKE = PLATFORM.offset(0, 2, 0);
    private static final BlockPos BELL = PLATFORM.offset(0, 1, 0);
    private static final BlockPos EXPOSED = PLATFORM.offset(3, 0, -3);
    private static final BlockPos SHELTERED = PLATFORM.offset(3, 0, 4);
    private static final BlockPos ITEM = PLATFORM.offset(2, 0, 2);
    private static final BlockPos PLAYER = PLATFORM.offset(2, 0, -6);
    /** Three crumbling blocks in a row over an open fall, a net slung eight blocks under them. */
    private static final BlockPos LEDGE = PLATFORM.offset(24, -1, 0);
    private static final int NET_DROP = 8;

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
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("gamemode spectator @a");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            context.runOnClient(WindwardMonasteryClientTest::checkSoundsResolve);

            buildPlatform(server);
            waitForChunks.run();
            gallery(context, server, waitForChunks);
            gusts(context, server, waitForChunks);
            crumbling(context, server, waitForChunks);
            expectHeard(HAZARD_SOUNDS, "the hazards");
            server.runCommand("kill @e[type=!player]");
            server.runCommand("gamemode spectator @a");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            for (var size : DungeonSize.values())
            {
                var address = find(seed, size);
                server.runOnServer(minecraft -> checkYokesPlaced(minecraft, address, seed));
                tour(context, server, address, seed, waitForChunks);
                if (size == DungeonSize.MEDIUM)
                    cloud(context, server, address, seed, waitForChunks);
            }
            expectHeard(List.of(VoidHeartSounds.MONASTERY_LOOP), "the monastery");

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

    private static void buildPlatform(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var o = PLATFORM;
            for (int x = -6; x <= 34; x++)
            {
                for (int z = -9; z <= 9; z++)
                    level.setBlockAndUpdate(o.offset(x, -1, z), MonasteryContent.PILLAR_FLAGSTONES.defaultBlockState());
            }

            // The bell frame: two posts, a beam across the wind, the yoke at its middle and a bell hanging under it
            for (int side = -1; side <= 1; side += 2)
            {
                for (int y = 0; y <= 1; y++)
                    level.setBlockAndUpdate(o.offset(0, y, side), MonasteryContent.GALLERY_FENCE.defaultBlockState());
                level.setBlockAndUpdate(o.offset(0, 2, side), MonasteryContent.GALLERY_BEAM.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
            level.setBlockAndUpdate(YOKE, MonasteryContent.BELL_YOKE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
            level.setBlockAndUpdate(BELL, Blocks.BELL.defaultBlockState().setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.CEILING)
                    .setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));

            // A wall upwind of the sheltered cow, two blocks off
            for (int z = 3; z <= 5; z++)
            {
                for (int y = 0; y <= 1; y++)
                    level.setBlockAndUpdate(o.offset(1, y, z), MonasteryContent.WHITEWASH.defaultBlockState());
            }

            // The crumbling ledge over an open fall onto a net
            for (int x = -2; x <= 2; x++)
            {
                for (int z = -3; z <= 3; z++)
                {
                    level.setBlockAndUpdate(LEDGE.offset(x, 0, z), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(LEDGE.offset(x, -NET_DROP, z), MonasteryContent.NETTING.defaultBlockState());
                }
            }
            for (int z = -1; z <= 1; z++)
                level.setBlockAndUpdate(LEDGE.offset(0, 0, z), MonasteryContent.CRUMBLING_ROCK.defaultBlockState());
        });
    }

    private static final BlockPos GALLERY = PLATFORM.offset(-4, 0, 8);

    /**
     * A wall of the monastery's blocks on the platform's far side: rock, flagstone, the three washes, tiles, planks, beam and the four icons.
     */
    private static void gallery(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var blocks = List.of(MonasteryContent.PILLAR_ROCK, MonasteryContent.CRUMBLING_ROCK, MonasteryContent.PILLAR_FLAGSTONES, MonasteryContent.WHITEWASH,
                    MonasteryContent.STAINED_WHITEWASH, MonasteryContent.FLAKING_WHITEWASH, MonasteryContent.ROOF_TILES, MonasteryContent.GALLERY_PLANKS,
                    MonasteryContent.GALLERY_BEAM);
            for (int i = 0; i < blocks.size(); i++)
            {
                for (int y = 0; y <= 2; y++)
                    level.setBlockAndUpdate(GALLERY.offset(i, y, 0), blocks.get(i).defaultBlockState());
            }
            for (int icon = 0; icon < IconPanelBlock.ICONS; icon++)
                level.setBlockAndUpdate(GALLERY.offset(blocks.size() + icon, 1, 0), MonasteryContent.ICON_PANEL.defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(IconPanelBlock.ICON, icon));
            for (int x = 0; x < 6; x++)
                level.setBlockAndUpdate(GALLERY.offset(x, 3, 0), MonasteryContent.ROOF_TILE_STAIRS.defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        });
        look(server, "minecraft:overworld", GALLERY.getX() + 6.5, GALLERY.getY() + 2, GALLERY.getZ() - 6, GALLERY.getX() + 6.5, GALLERY.getY() + 1.5, GALLERY.getZ());
        settle(context, waitForChunks);
        context.takeScreenshot("monastery-gallery");
        look(server, "minecraft:overworld", GALLERY.getX() + 10.5, GALLERY.getY() + 1.6, GALLERY.getZ() - 2.5, GALLERY.getX() + 11, GALLERY.getY() + 1.5, GALLERY.getZ());
        context.waitTicks(5);
        context.takeScreenshot("monastery-gallery-icons");
        look(server, "minecraft:overworld", LEDGE.getX() + 3.5, LEDGE.getY() - 2, LEDGE.getZ() + 4.5, LEDGE.getX(), LEDGE.getY() - NET_DROP, LEDGE.getZ());
        context.waitTicks(5);
        context.takeScreenshot("monastery-gallery-net");
    }

    /**
     * Two gusts: in the first the player walks on, in the second they sneak. A cow out in the open and an item drift east each time, a cow in a
     * wall's lee stays put, and the bell under the yoke rings as the warning starts.
     */
    private static void gusts(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        long seed = GustCycle.seed(YOKE);
        if (server.computeOnServer(minecraft -> !(minecraft.overworld().getBlockEntity(YOKE) instanceof BellYokeTile)))
            throw new AssertionError("The bell yoke holds no tile");

        double walking = 0;
        double sneaking = 0;
        for (int gust = 0; gust < 2; gust++)
        {
            server.runCommand("kill @e[type=!player]");
            var exposed = server.computeOnServer(minecraft -> spawnCow(minecraft, EXPOSED));
            var sheltered = server.computeOnServer(minecraft -> spawnCow(minecraft, SHELTERED));
            var item = server.computeOnServer(minecraft ->
            {
                var entity = new ItemEntity(minecraft.overworld(), ITEM.getX() + 0.5, ITEM.getY(), ITEM.getZ() + 0.5, new ItemStack(Items.COBBLESTONE));
                entity.setDeltaMovement(0, 0, 0);
                entity.setPickUpDelay(32767);
                entity.setUnlimitedLifetime();
                minecraft.overworld().addFreshEntity(entity);
                return entity.getUUID();
            });

            // Wait until a calm with time enough left to set the scene
            waitFor(context, server, "a calm before the gust",
                    minecraft -> GustCycle.phase(seed, minecraft.overworld().getGameTime()) == GustCycle.Phase.CALM
                            && GustCycle.ticksUntilBlowing(seed, minecraft.overworld().getGameTime()) > GustCycle.WARNING_TICKS + 40);
            server.runCommand("gamemode adventure @a");
            server.runCommand("execute in minecraft:overworld run tp @a " + (PLAYER.getX() + 0.5) + " " + PLAYER.getY() + " " + (PLAYER.getZ() + 0.5) + " facing "
                    + (YOKE.getX() + 0.5) + " " + (YOKE.getY() - 0.5) + " " + (YOKE.getZ() + 0.5));
            if (gust == 1)
                context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(20);

            waitFor(context, server, "the yoke's warning", minecraft -> GustCycle.phase(seed, minecraft.overworld().getGameTime()) == GustCycle.Phase.WARNING);
            context.waitTicks(CLIENT_CATCH_UP);
            boolean rang = server.computeOnServer(minecraft -> minecraft.overworld().getBlockEntity(BELL) instanceof BellBlockEntity bell && bell.shaking);
            if (!rang)
                throw new AssertionError("The bell under the yoke did not ring as the warning began");
            if (gust == 0)
            {
                context.waitTicks(GustCycle.WARNING_TICKS / 2);
                context.takeScreenshot("monastery-gust-warning");
            }

            waitFor(context, server, "the gust", minecraft -> GustCycle.phase(seed, minecraft.overworld().getGameTime()) == GustCycle.Phase.BLOWING);
            double playerFrom = context.computeOnClient(minecraft -> minecraft.player.getX());
            double exposedFrom = x(server, exposed);
            double shelteredFrom = x(server, sheltered);
            double itemFrom = x(server, item);
            if (gust == 0)
            {
                context.waitTicks(GustCycle.BLOWING_TICKS / 2);
                context.takeScreenshot("monastery-gust-blowing");
            }
            waitFor(context, server, "the gust to die", minecraft -> GustCycle.phase(seed, minecraft.overworld().getGameTime()) == GustCycle.Phase.CALM);
            context.waitTicks(10);
            if (gust == 1)
                context.getInput().releaseKey(options -> options.keyShift);

            double player = context.computeOnClient(minecraft -> minecraft.player.getX()) - playerFrom;
            double exposedMoved = x(server, exposed) - exposedFrom;
            double shelteredMoved = x(server, sheltered) - shelteredFrom;
            double itemMoved = x(server, item) - itemFrom;
            System.out.printf("[WindwardMonastery] gust %d: player %.2f, exposed cow %.2f, sheltered cow %.2f, item %.2f blocks east%n",
                    gust, player, exposedMoved, shelteredMoved, itemMoved);
            if (exposedMoved < 0.6)
                throw new AssertionError("The cow out in the gust moved only " + exposedMoved + " blocks east");
            if (Math.abs(shelteredMoved) > 0.2)
                throw new AssertionError("The cow in the wall's lee moved " + shelteredMoved + " blocks");
            if (itemMoved < 0.6)
                throw new AssertionError("The item out in the gust moved only " + itemMoved + " blocks east");
            if (gust == 0)
                walking = player;
            else
                sneaking = player;
            server.runCommand("gamemode spectator @a");
        }
        if (walking < 0.6)
            throw new AssertionError("The player standing in the gust moved only " + walking + " blocks east");
        if (sneaking <= 0.1 || sneaking > walking * 0.7)
            throw new AssertionError("Sneaking should about halve the push: walking " + walking + ", sneaking " + sneaking);
        server.runCommand("kill @e[type=!player]");
    }

    private static UUID spawnCow(MinecraftServer minecraft, BlockPos at)
    {
        var level = minecraft.overworld();
        var cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        // It keeps its AI, as one without never travels and so ignores pushes, but cannot walk away
        cow.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        cow.setPersistenceRequired();
        level.addFreshEntity(cow);
        return cow.getUUID();
    }

    private static double x(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft ->
        {
            Entity entity = minecraft.overworld().getEntity(id);
            if (entity == null)
                throw new AssertionError("Lost the entity " + id);
            return entity.getX();
        });
    }

    /**
     * A cow on the middle of three crumbling blocks: they give way one after another, the net eight blocks down catches the cow with little harm, and
     * the ledge stays gone.
     */
    private static void crumbling(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("gamemode spectator @a");
        look(server, "minecraft:overworld", LEDGE.getX() + 5.5, LEDGE.getY() + 2.5, LEDGE.getZ() + 5.5, LEDGE.getX() + 0.5, LEDGE.getY() - 1, LEDGE.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("monastery-ledge-whole");

        var cow = server.computeOnServer(minecraft -> spawnCow(minecraft, LEDGE.above()));
        waitFor(context, server, "the ledge to start crumbling",
                minecraft -> !minecraft.overworld().getBlockState(LEDGE).is(MonasteryContent.CRUMBLING_ROCK)
                        || minecraft.overworld().getBlockState(LEDGE).getValue(net.voxelindustry.voidheart.common.content.monastery.CrumblingRockBlock.CRUMBLING));
        context.waitTicks(5);
        context.takeScreenshot("monastery-ledge-trickling");
        waitFor(context, server, "the ledge to fall", minecraft ->
        {
            var level = minecraft.overworld();
            return level.getBlockState(LEDGE).isAir() && level.getBlockState(LEDGE.north()).isAir() && level.getBlockState(LEDGE.south()).isAir();
        });
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("monastery-ledge-falling");
        waitFor(context, server, "the cow to land", minecraft ->
        {
            var entity = (LivingEntity) minecraft.overworld().getEntity(cow);
            return entity != null && entity.onGround() && entity.getY() < LEDGE.getY() - NET_DROP + 2;
        });
        context.waitTicks(20);
        context.takeScreenshot("monastery-ledge-caught");

        float health = server.computeOnServer(minecraft -> ((LivingEntity) minecraft.overworld().getEntity(cow)).getHealth());
        System.out.println("[WindwardMonastery] cow caught by the net has " + health + " health");
        if (health < 8.5F)
            throw new AssertionError("The net should soften an eight-block fall, the cow kept only " + health + " health");

        context.waitTicks(100);
        var leftovers = server.computeOnServer(minecraft ->
        {
            var found = new ArrayList<String>();
            var level = minecraft.overworld();
            for (int z = -1; z <= 1; z++)
            {
                if (!level.getBlockState(LEDGE.offset(0, 0, z)).isAir())
                    found.add("ledge at " + z + " is " + level.getBlockState(LEDGE.offset(0, 0, z)));
            }
            for (int x = -2; x <= 2; x++)
            {
                for (int z = -3; z <= 3; z++)
                {
                    var above = level.getBlockState(LEDGE.offset(x, -NET_DROP + 1, z));
                    if (!above.isAir())
                        found.add("debris left on the net: " + above);
                }
            }
            return found;
        });
        if (!leftovers.isEmpty())
            throw new AssertionError("The crumbled ledge left " + leftovers);
        server.runCommand("kill @e[type=!player]");
    }

    private static DungeonAddress find(long seed, DungeonSize size)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(size, DungeonTheme.MONASTERY, 3, index);
            if (!VoidDungeons.plan(seed, address).yokes().isEmpty() || size == DungeonSize.SMALL)
                return address;
        }
        throw new AssertionError("No " + size + " Windward Monastery with a yoke found");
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
     * Each yoke of the plan is a bell yoke in the world facing its wind and holding its tile, and the crumbling rock and nets are placed.
     */
    private static void checkYokesPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var plan = VoidDungeons.plan(seed, address);
        if (plan.blueprint().layout() != DungeonLayout.FLOATING)
            throw new AssertionError("A Windward Monastery should always float, " + address + " is " + plan.blueprint().layout());
        var wrong = new ArrayList<String>();
        for (var yoke : plan.yokes())
        {
            var pos = origin.offset(yoke.x(), yoke.y(), yoke.z());
            var state = level.getBlockState(pos);
            if (!state.is(MonasteryContent.BELL_YOKE) || state.getValue(HorizontalDirectionalBlock.FACING) != yoke.wind() || !(level.getBlockEntity(pos) instanceof BellYokeTile))
                wrong.add(pos.toShortString() + " is " + state);
        }
        var grid = plan.grid();
        int edge = address.size().edge();
        int crumbles = 0, nets = 0;
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    var material = grid.material(x, y, z);
                    var state = level.getBlockState(origin.offset(x, y, z));
                    if (material == DungeonMaterial.CRUMBLE)
                    {
                        crumbles++;
                        if (!state.is(MonasteryContent.CRUMBLING_ROCK))
                            wrong.add("crumbling rock at " + x + " " + y + " " + z + " is " + state);
                    }
                    else if (material == DungeonMaterial.NET)
                    {
                        nets++;
                        if (!state.is(MonasteryContent.NETTING))
                            wrong.add("net at " + x + " " + y + " " + z + " is " + state);
                    }
                }
            }
        }
        System.out.println("[WindwardMonastery] " + address + ": " + plan.yokes().size() + " yokes, " + crumbles + " crumbling rock, " + nets + " nets, "
                + plan.rooms().size() + " rooms");
        if (!wrong.isEmpty())
            throw new AssertionError("Misplaced monastery hazards: " + wrong.subList(0, Math.min(10, wrong.size())));
    }

    private static void tour(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        DungeonPlan plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        var name = "monastery-" + address.size().getSerializedName();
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
        }

        undercroft(context, server, plan, origin, name, waitForChunks);
        coveredGallery(context, server, plan, origin, name, waitForChunks);

        if (!plan.yokes().isEmpty())
        {
            var yoke = plan.yokes().getFirst();
            var back = yoke.wind().getOpposite();
            double yx = origin.getX() + yoke.x() + 0.5, yy = origin.getY() + yoke.y(), yz = origin.getZ() + yoke.z() + 0.5;
            look(server, yx + back.getStepX() * 4 + yoke.wind().getClockWise().getStepX() * 3, yy, yz + back.getStepZ() * 4 + yoke.wind().getClockWise().getStepZ() * 3,
                    yx + yoke.wind().getStepX() * 3, yy - 2, yz + yoke.wind().getStepZ() * 3);
            settle(context, waitForChunks);
            context.takeScreenshot(name + "-yoke");
        }

        // From outside a corner, the pillars standing in the cloud
        int edge = address.size().edge();
        look(server, origin.getX() + edge * 0.9, origin.getY() + edge * 0.55, origin.getZ() + edge * 0.9, origin.getX() + centre * 0.8, origin.getY() + centre * 0.6, origin.getZ() + centre * 0.8);
        settle(context, waitForChunks);
        context.takeScreenshot(name + "-overview");
        // From just inside the cube's south wall, low down, from the first open cell going up: a camera in rock sees through it
        int px = edge / 2, pz = edge - 4, py = edge / 5;
        while (py < edge - 4 && !plan.grid().material(px, py, pz).isOpen())
            py++;
        look(server, origin.getX() + px + 0.5, origin.getY() + py + 0.5, origin.getZ() + pz + 0.5, origin.getX() + centre, origin.getY() + centre * 0.8, origin.getZ() + edge * 0.2);
        settle(context, waitForChunks);
        context.takeScreenshot(name + "-pillars");
    }

    /**
     * Stands at the foot of the first undercroft's flight, looking into the rock-cut room and then up the flight, after checking the flight stands
     * in the world as planned.
     */
    private static void undercroft(ClientGameTestContext context, TestServerContext server, DungeonPlan plan, BlockPos origin, String name, Runnable waitForChunks)
    {
        var grid = plan.grid();
        for (var room : plan.rooms())
        {
            int y = room.minY() - RoomCanvas.BELOW + 1;
            for (int z = room.minZ(); z <= room.maxZ(); z++)
            {
                for (int x = room.minX(); x <= room.maxX(); x++)
                {
                    short cell = grid.cell(x, y, z);
                    if (DungeonCell.material(cell) != DungeonMaterial.STAIRS)
                        continue;
                    var up = DungeonCell.facing(cell);
                    if (grid.material(x + up.getStepX(), y + 1, z + up.getStepZ()) != DungeonMaterial.STAIRS)
                        continue;
                    var tread = origin.offset(x, y, z);
                    var top = origin.offset(x + up.getStepX() * 3, y + 3, z + up.getStepZ() * 3);
                    server.runOnServer(minecraft ->
                    {
                        var level = VoidDungeons.level(minecraft);
                        for (var at : List.of(tread, top))
                        {
                            if (!(level.getBlockState(at).getBlock() instanceof StairBlock))
                                throw new AssertionError("The undercroft flight of " + room.kind.name() + " has " + level.getBlockState(at) + " at " + at);
                        }
                    });
                    double lx = origin.getX() + x - up.getStepX() + 0.5, ly = origin.getY() + y + EYE_HEIGHT, lz = origin.getZ() + z - up.getStepZ() + 0.5;
                    double cx = origin.getX() + (room.minX() + room.maxX()) / 2.0 + 0.5, cz = origin.getZ() + (room.minZ() + room.maxZ()) / 2.0 + 0.5;
                    look(server, lx, ly, lz, cx, ly - 0.4, cz);
                    settle(context, waitForChunks);
                    context.takeScreenshot(name + "-undercroft-" + room.kind.name());
                    look(server, lx, ly, lz, lx + up.getStepX() * 5, ly + 4, lz + up.getStepZ() * 5);
                    settle(context, waitForChunks);
                    context.takeScreenshot(name + "-undercroft-flight");
                    return;
                }
            }
        }
        System.out.println("[WindwardMonastery] no undercroft in " + plan.blueprint());
    }

    /**
     * Stands inside the first covered gallery, a corridor roofed in tiles over its timber ceiling, looking down its length.
     */
    private static void coveredGallery(ClientGameTestContext context, TestServerContext server, DungeonPlan plan, BlockPos origin, String name, Runnable waitForChunks)
    {
        var grid = plan.grid();
        for (int y = 5; y < grid.height; y++)
        {
            for (int z = 1; z < grid.depth - 4; z++)
            {
                for (int x = 1; x < grid.width - 4; x++)
                {
                    if (grid.material(x, y, z) != DungeonMaterial.ROOF_SLAB || grid.material(x, y - 1, z) != DungeonMaterial.CEILING)
                        continue;
                    boolean open = true;
                    for (int below = 2; below <= 3; below++)
                        open &= grid.material(x, y - below, z).isPassable();
                    if (!open)
                        continue;
                    // Down the longest run of open headroom under the roof, so the shot looks along the gallery rather than into its wall
                    Direction best = null;
                    int longest = 0;
                    for (var side : Direction.Plane.HORIZONTAL)
                    {
                        int run = 0;
                        while (run < 12 && grid.material(x + side.getStepX() * (run + 1), y - 3, z + side.getStepZ() * (run + 1)).isPassable()
                                && grid.material(x + side.getStepX() * (run + 1), y - 1, z + side.getStepZ() * (run + 1)) == DungeonMaterial.CEILING)
                            run++;
                        if (run > longest)
                        {
                            longest = run;
                            best = side;
                        }
                    }
                    if (best == null || longest < 4)
                        continue;
                    // From a step back, so the walls on both sides frame the way ahead
                    double ex = origin.getX() + x + 0.5 - best.getStepX() * 0.4, ey = origin.getY() + y - 4 + EYE_HEIGHT, ez = origin.getZ() + z + 0.5 - best.getStepZ() * 0.4;
                    look(server, ex, ey, ez, ex + best.getStepX() * 8, ey - 0.3, ez + best.getStepZ() * 8);
                    settle(context, waitForChunks);
                    context.takeScreenshot(name + "-covered-gallery");
                    return;
                }
            }
        }
        System.out.println("[WindwardMonastery] no covered gallery in " + plan.blueprint());
    }

    private static final int CLOUD_WAIT = 4000;
    private static final float BIOME_FOG_END = 56;

    // Stands at the entry while the cloud drifts: the fog the renderer uses must close in a bank and open out of one
    private static void cloud(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        DungeonPlan plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        int[] entry = plan.entry();
        double centre = address.size().edge() / 2.0;
        look(server, origin.getX() + entry[0] + 0.5, origin.getY() + entry[1] + 1.6, origin.getZ() + entry[2] + 0.5, origin.getX() + centre, origin.getY() + entry[1] + 3, origin.getZ() + centre);
        settle(context, waitForChunks);
        context.waitTicks(MonasteryFog.EASE_TICKS);

        float thick = waitForCloud(context, true);
        context.takeScreenshot("monastery-cloud-thick");
        float thin = waitForCloud(context, false);
        context.takeScreenshot("monastery-cloud-thin");
        System.out.println("Monastery fog end: thick " + thick + ", thin " + thin);
        if (thick > BIOME_FOG_END * 0.6F)
            throw new AssertionError("The fog in a bank ends at " + thick + ", not closer than the biome's " + BIOME_FOG_END);
        if (thin < BIOME_FOG_END)
            throw new AssertionError("The fog out of a bank ends at " + thin + ", not past the biome's " + BIOME_FOG_END);
    }

    private static float waitForCloud(ClientGameTestContext context, boolean thick)
    {
        for (int tick = 0; tick < CLOUD_WAIT; tick++)
        {
            double density = context.computeOnClient(minecraft -> MonasteryFog.density(minecraft.gameRenderer.mainCamera(), minecraft.level));
            if (thick ? density > 0.9 : density < 0.1)
            {
                // A couple of frames so the drawn fog has caught up with the density read
                context.waitTicks(2);
                return context.computeOnClient(minecraft -> minecraft.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData.environmentalEnd);
            }
            context.waitTick();
        }
        throw new AssertionError("The cloud never turned " + (thick ? "thick" : "thin") + " in " + CLOUD_WAIT + " ticks");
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
