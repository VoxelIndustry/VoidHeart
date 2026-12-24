package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.AmbientMoodSettings;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.palatine.PalatineBreathClient;
import net.voxelindustry.voidheart.client.palatine.PalatineAbyssClient;
import net.voxelindustry.voidheart.client.palatine.ConfluenceBeatClient;
import net.voxelindustry.voidheart.client.palatine.LampWakeClient;
import net.voxelindustry.voidheart.client.palatine.PalatineFlaresClient;
import net.voxelindustry.voidheart.client.palatine.SocketWakeClient;
import net.voxelindustry.voidheart.client.particle.PalatineMoteParticle;
import net.voxelindustry.voidheart.client.render.palatine.BreathPass;
import net.voxelindustry.voidheart.client.render.palatine.ConduitLightRender;
import net.voxelindustry.voidheart.client.render.palatine.ConfluenceBeatRender;
import net.voxelindustry.voidheart.client.render.palatine.LampWakeRender;
import net.voxelindustry.voidheart.client.render.palatine.ShardDriftRender;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent;
import net.voxelindustry.voidheart.common.content.palatine.JoiningBlock;
import net.voxelindustry.voidheart.common.content.palatine.GlyphBlock;
import net.voxelindustry.voidheart.common.content.palatine.ModuleBlock;
import net.voxelindustry.voidheart.common.content.palatine.PalatineLeafBlock;
import net.voxelindustry.voidheart.common.world.daedalus.WallKnit;
import net.voxelindustry.voidheart.common.world.palatine.ConduitLight;
import net.voxelindustry.voidheart.common.world.palatine.CellPlan;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTeleportLock;
import net.voxelindustry.voidheart.common.world.palatine.AbyssFall;
import net.voxelindustry.voidheart.common.world.palatine.PalatineAbyss;
import net.voxelindustry.voidheart.common.world.palatine.SealedDoor;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.Reliquary;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatineFlares;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.PalatineSeat;
import net.voxelindustry.voidheart.client.render.palatine.PalatineHorizon;
import net.voxelindustry.voidheart.client.render.palatine.SocketWakeRender;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.Direction;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The palatine halls in a real client. A cube of ashlar shows whether every face's joints line up into courses, and a sample wall of every block, by
 * day and by night, how they read together and how their glyphs and grooves glow; the halls are reached in a well, a gallery, a hall, a shaft and a
 * scala and seen from their lookouts in the dark and with night vision; every block of the chunk underfoot is what the plan says; and a wall broken
 * there drops its block, knits back as the plan has it, and broken again drops nothing. The halls breathe: a wave held in view brightens the lines of the
 * land and the horizon, held between two waves it leaves them still, and let go it sounds its swell as the next wave reaches the player, in the halls'
 * own air. Night vision lights the stone and leaves the haze dark. Drops of light fall down the conduits, caught passing the eyes and gone again, and
 * motes gather over the abyss, brighter at the breath's crest.
 */
public class PalatineClientTest implements FabricClientGameTest
{
    private static final int VIEW_CHUNKS = 16;
    private static final int CHUNK_TIMEOUT_TICKS = 2400;
    /**
     * How far round the player the land must have come before a capture, and how long it may take: the first chunk of a region waits for the
     * region to be decided, so land across a region's edge comes late.
     */
    private static final int LAND_CHUNKS = 10;
    private static final int LAND_TIMEOUT_TICKS = 12_000;
    private static final int PLATE_CUBE = 8;
    /** How far toward a well's middle the edge of a floor in it is looked for. */
    private static final int EDGE_SEARCH = 24;
    /** How far the air must run down past an edge for it to count as one onto a void. */
    private static final int EDGE_DROP = 24;
    /** View distance for the horizon, short so most of what is seen is the far cells. */
    private static final int HORIZON_VIEW_CHUNKS = 8;
    /** Shorter still, so a well's far walls are the horizon's and a flare can be seen running over them. */
    private static final int FLARE_VIEW_CHUNKS = 2;
    /** Cells the horizon must hold before it is looked at; the whole reach is several hundred. */
    private static final int HORIZON_CELLS = 300;
    private static final int HORIZON_TIMEOUT_TICKS = 24_000;
    /** Room round the lookout in the void between four cells, so the view out is clear. */
    private static final int LOOKOUT_ROOM = 8;
    /** How far ahead of the camera a wave of the breath is held to be looked at, on the land and on the horizon. */
    private static final int BREATH_ON_LAND = 120;
    private static final int BREATH_ON_HORIZON = 700;
    private static final int LOOP_TIMEOUT_TICKS = 200;
    /** A drop is caught with its head this far under the eyes, and the nearest tube is clear once no light lies within this far of them. */
    private static final double CONDUIT_HEAD_BELOW = 4;
    private static final double CONDUIT_CLEAR = 14;
    /** Ticks for a drop to come down a tube, a spacing's fall, and some over. */
    /** Where the motes are looked at, under the abyss's top, how many must have gathered first, and how long they may take. */
    private static final double MOTES_HEIGHT = Palatine.ABYSS_TOP - 14;
    private static final int MOTES_GATHERED = 300;
    private static final int MOTES_TIMEOUT_TICKS = 600;
    // Hovering halfway down the abyss, where the horizon is swallowed, then just over the floor; and how near the fog should end there
    private static final double ABYSS_MID = (Palatine.ABYSS_TOP + Palatine.MIN_Y) / 2.0;
    private static final double ABYSS_DEEP = Palatine.MIN_Y + 10;
    private static final float ABYSS_DEEP_FOG = PalatineAbyss.FLOOR_FOG_END + 8;
    private static final int SWALLOW_TIMEOUT_TICKS = 100;
    // Before a socket at a well: how bright the nearest should kindle, how far back the wider look stands, and how long it all may take
    private static final double SOCKET_NEAREST = 0.95;
    private static final double SOCKET_WIDE_BACK = 12;
    private static final int SOCKET_TIMEOUT_TICKS = 200;
    /** Long enough for a confluence to be worked out and for the longest wait for a moment of its beat. */
    private static final int CONFLUENCE_TIMEOUT_TICKS = 900;
    /** The confluences and shards within the horizon's reach are worked out off the game's thread, which the virtual clock outruns. */
    private static final int SOURCES_TIMEOUT_TICKS = 6000;
    // A sealed door seen from its gallery's far wall: looking up from its floor at this slope, then straight on from halfway up with the widest view
    private static final int DOOR_FAR_WALL = 1;
    private static final double DOOR_LOOK_UP = 0.7;
    private static final int DOOR_EYE = 50;
    private static final int DOOR_FOV = 110;
    /** How far over the leaves' top the crown's capture looks, at the frieze and its socket. */
    private static final int DOOR_CROWN = 4;
    private static final int CONDUIT_TIMEOUT_TICKS = (int) Math.ceil(ConduitLight.SPACING / ConduitLight.FALL * 20) + 40;
    private static final int SOUND_DRAWS = 64;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        int[] view = new int[1];
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft ->
                {
                    view[0] = minecraft.options.renderDistance().get();
                    minecraft.options.renderDistance().set(VIEW_CHUNKS);
                    minecraft.options.broadcastOptions();
                    minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                });
                hideGui(context, true);
                ashlarCube(context, world, server);
                sampleWall(context, world, server);
                well(context, world, server);
                gallery(context, world, server);
                server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
                knitting(context, server);
                liquids(context, world, server);
                landing(context, world, server);
                horizon(context, world, server);
                hall(context, world, server);
                interiors(context, world, server);
                shaft(context, world, server);
                scala(context, world, server);
                breath(context, world, server);
                conduits(context, world, server);
                abyss(context, world, server);
                sockets(context, world, server);
                sealedDoors(context, world, server);
                processional(context, world, server);
                reliquary(context, world, server);
                kneeling(context, world, server);
                narrowWays(context, world, server);
                threshold(context, world, server);
                fallenShard(context, world, server);
                confluence(context, world, server);

                int fps = context.computeOnClient(minecraft -> minecraft.getFps());
                double tickMillis = server.computeOnServer(minecraft -> minecraft.getAverageTickTimeNanos() / 1e6);
                System.out.printf("Palatine performance: %d fps at %d view chunks, %.2f ms per server tick%n", fps, VIEW_CHUNKS, tickMillis);

                server.runCommand("execute as @a run voidheart palatine leave");
                context.waitTicks(20);
                String dimension = server.computeOnServer(minecraft -> player(minecraft).level().dimension().identifier().toString());
                expect("minecraft:overworld".equals(dimension), "Leaving should lead to the overworld, the player is in " + dimension);
            }
            finally
            {
                context.runOnClient(minecraft ->
                {
                    minecraft.options.renderDistance().set(view[0]);
                    minecraft.options.broadcastOptions();
                    PalatineHorizon.hide(false);
                    PalatineHorizon.hideCells(false);
                });
                server.runCommand("tick unfreeze");
                server.runCommand("effect clear @a");
                restoreClient(context, server, saved);
            }
        }
    }

    /** The state a block of the halls takes laid at a place, joined to what is already round it. */
    private static BlockState laid(ServerLevel level, BlockPos pos, Block block)
    {
        var state = block.defaultBlockState();
        if (block instanceof ModuleBlock module)
            return module.module().at(state, pos);
        if (block instanceof JoiningBlock)
            return JoiningBlock.joined(state, direction -> level.getBlockState(pos.relative(direction)).is(block));
        if (block instanceof GlyphBlock)
            return GlyphBlock.oriented(state, direction -> level.getBlockState(pos.relative(direction)).is(block));
        return state;
    }

    private static void lay(ServerLevel level, BlockPos pos, Block block)
    {
        level.setBlockAndUpdate(pos, laid(level, pos, block));
    }

    /** A cube of ashlar, its corner on the courses' grid, seen from each side, from above and from below. */
    private static void ashlarCube(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var corner = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var at = new BlockPos(Math.floorDiv(player.getBlockX(), 8) * 8 + 8, 112, Math.floorDiv(player.getBlockZ(), 8) * 8);
            var level = (ServerLevel) player.level();
            for (var pos : BlockPos.betweenClosed(at, at.offset(PLATE_CUBE - 1, PLATE_CUBE - 1, PLATE_CUBE - 1)))
                lay(level, pos.immutable(), PalatineContent.STONE);
            return at;
        });
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        double middle = PLATE_CUBE / 2.0;
        double cx = corner.getX() + middle;
        double cy = corner.getY() + middle;
        double cz = corner.getZ() + middle;
        double away = PLATE_CUBE + 4;
        aimFrom(context, server, cx, cy - 1.62, cz - away, cx, cy, cz, 10);
        context.takeScreenshot("palatine-ashlar-north");
        aimFrom(context, server, cx, cy - 1.62, cz + away, cx, cy, cz, 10);
        context.takeScreenshot("palatine-ashlar-south");
        aimFrom(context, server, cx + away, cy - 1.62, cz, cx, cy, cz, 10);
        context.takeScreenshot("palatine-ashlar-east");
        aimFrom(context, server, cx - away, cy - 1.62, cz, cx, cy, cz, 10);
        context.takeScreenshot("palatine-ashlar-west");
        aimFrom(context, server, cx - 3, cy + away, cz - 3, cx, cy, cz, 10);
        context.takeScreenshot("palatine-ashlar-above");
        aimFrom(context, server, cx - 3, corner.getY() - away, cz - 3, cx, cy, cz, 10);
        context.takeScreenshot("palatine-ashlar-below");
    }

    /**
     * A wall of every block over a mosaic floor, high in the overworld's air: an ashlar plinth, a light strip, glyph friezes, reeded pilasters, panels
     * of carved bands, lit and dark, round a socket and a column of glyphs, an obsidian portal in metal jambs and a malachite reveal, a malachite
     * torus and a reeded gorge. Seen by day, then at midnight, when only the glyphs, lit grooves and strip should stand out.
     */
    private static void sampleWall(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var origin = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = (ServerLevel) player.level();
            var at = new BlockPos(Math.floorDiv(player.getBlockX(), 8) * 8 - 32, 120, Math.floorDiv(player.getBlockZ(), 8) * 8 + 24);
            for (int x = 0; x < 24; x++)
            {
                for (int y = 0; y <= 14; y++)
                {
                    for (int z = 0; z < 2; z++)
                        lay(level, at.offset(x, y, z), sampleBlock(x, y));
                }
                for (int z = -8; z < 0; z++)
                    lay(level, at.offset(x, -1, z), sampleFloor(x, z));
            }
            return at;
        });
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        double cx = origin.getX() + 12;
        double cy = origin.getY() + 7;
        double cz = origin.getZ();
        aimFrom(context, server, cx, origin.getY(), cz - 16, cx, cy, cz, 10);
        context.takeScreenshot("palatine-sample-day");
        aimFrom(context, server, origin.getX() - 6, origin.getY() + 2, cz - 7, cx, cy - 2, cz, 10);
        context.takeScreenshot("palatine-sample-day-oblique");
        aimFrom(context, server, cx, origin.getY() + 10, cz - 6, cx, origin.getY() - 1, cz - 4, 10);
        context.takeScreenshot("palatine-sample-floor");
        freezeTime(server, "midnight");
        context.waitTicks(10);
        aimFrom(context, server, cx, origin.getY(), cz - 16, cx, cy, cz, 10);
        context.takeScreenshot("palatine-sample-night");
        freezeTime(server, "noon");
    }

    /** Ticks a poured bucket, a liquid set down or broken ice is given to show what the halls make of it. */
    private static final int LIQUID_TICKS = 10;

    /** Half the side of the platform laid in the halls' air for the liquids to be tried on. */
    private static final int PLATFORM = 3;

    /**
     * On a platform laid in the halls' air, in survival, the player put back where they stood after: a bucket of water and one of lava aimed at it by hand are both refused and kept full, nothing
     * poured, on the server or the client; water set down there is drained and a waterlogged stair dried; ice broken leaves no water.
     */
    private static void liquids(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var start = feet(server);
        var floor = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = (ServerLevel) player.level();
            long key = Palatine.key(level.getSeed());
            var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
            for (int offset = 24; offset <= Palatine.PITCH; offset += 8)
            {
                int x = node.centreX() + offset;
                int z = node.centreZ() - offset;
                for (int y = 120; y < Palatine.MAX_Y - LOOKOUT_ROOM; y += 4)
                {
                    if (!clearAround(key, x, y, z, LOOKOUT_ROOM))
                        continue;
                    for (int dx = -PLATFORM; dx <= PLATFORM; dx++)
                    {
                        for (int dz = -PLATFORM; dz <= PLATFORM; dz++)
                            level.setBlockAndUpdate(new BlockPos(x + dx, y - 1, z + dz), PalatineContent.STONE.defaultBlockState());
                    }
                    return new BlockPos(x, y - 1, z);
                }
            }
            throw new AssertionError("The halls round " + node + " should have room in the air for a platform");
        });
        var above = floor.above();
        server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a "
                + aimedPose(floor.getX() + 0.5, above.getY(), floor.getZ() - 2.5, floor.getX() + 0.5, above.getY(), floor.getZ() + 0.5));
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runCommand("gamemode survival @a");
        for (var bucket : List.of(Items.WATER_BUCKET, Items.LAVA_BUCKET))
        {
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getInventory().setItem(0, new ItemStack(bucket));
                player.getInventory().setSelectedSlot(0);
            });
            waitForClient(context, 20, "The player should hold " + bucket + ", aiming at the floor's top", minecraft ->
                    minecraft.player.getMainHandItem().is(bucket) && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && hit.getBlockPos().equals(floor) && hit.getDirection() == Direction.UP);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(LIQUID_TICKS);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                var poured = player.level().getBlockState(above);
                expect(poured.isAir(), bucket + " should not pour in the halls, found " + poured);
                expect(player.getMainHandItem().is(bucket), bucket + " should be kept full, holds " + player.getMainHandItem());
            });
            boolean pouredOnClient = context.computeOnClient(minecraft -> !minecraft.level.getBlockState(above).isAir());
            expect(!pouredOnClient, bucket + " should not show poured on the client");
        }

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = player.level();
            level.setBlockAndUpdate(above, Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(above.east(), PalatineContent.STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
            level.setBlockAndUpdate(above.west(), Blocks.ICE.defaultBlockState());
            player.getInventory().setItem(0, ItemStack.EMPTY);
            player.gameMode.destroyBlock(above.west());
        });
        context.waitTicks(LIQUID_TICKS);
        server.runOnServer(minecraft ->
        {
            var level = player(minecraft).level();
            expect(level.getBlockState(above).isAir(), "Water set down in the halls should be drained, found " + level.getBlockState(above));
            var stair = level.getBlockState(above.east());
            expect(stair.is(PalatineContent.STAIRS) && !stair.getValue(BlockStateProperties.WATERLOGGED), "A waterlogged stair should be dried, found " + stair);
            expect(level.getBlockState(above.west()).isAir(), "Ice broken in the halls should leave no water, found " + level.getBlockState(above.west()));
            for (int dx = -PLATFORM; dx <= PLATFORM; dx++)
            {
                for (int dz = -PLATFORM; dz <= PLATFORM; dz++)
                {
                    level.setBlockAndUpdate(floor.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(floor.offset(dx, 0, dz), Blocks.AIR.defaultBlockState());
                }
            }
        });
        server.runCommand("gamemode creative @a");
        aimInHalls(context, server, start, start[0], start[1], start[2] + 10);
    }

    /** How far down a flight the look up it to its landing stands, in treads. */
    private static final int LANDING_BACK = 6;

    /**
     * The nearest flight climbing alongside a deck's edge, with night vision: from a few treads down it, up to the landing its top tread leads straight
     * onto, and from that top tread across the landing and the deck beside it. The player is put back where they stood after.
     */
    private static void landing(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var start = feet(server);
        var flight = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            long key = Palatine.key(VoidPalatine.level(minecraft).getSeed());
            var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
            CellPlan.Flight nearest = null;
            double best = Double.MAX_VALUE;
            for (int di = -1; di <= 1; di++)
            {
                for (int dj = -1; dj <= 1; dj++)
                {
                    for (var f : PalatinePlans.get(key, node.offset(di, dj)).flights)
                    {
                        int y = f.y() + f.rise();
                        int topX = f.treadX(f.rise() - 1, f.width() / 2);
                        int topZ = f.treadZ(f.rise() - 1, f.width() / 2);
                        boolean beside = standsInPlan(key, f.treadX(f.rise() - 1, -1), y, f.treadZ(f.rise() - 1, -1))
                                || standsInPlan(key, f.treadX(f.rise() - 1, f.width()), y, f.treadZ(f.rise() - 1, f.width()));
                        if (!beside || !standsInPlan(key, f.treadX(f.rise(), f.width() / 2), y, f.treadZ(f.rise(), f.width() / 2)) || f.rise() <= LANDING_BACK)
                            continue;
                        double distance = Math.hypot(topX - player.getX(), topZ - player.getZ());
                        if (distance < best)
                        {
                            best = distance;
                            nearest = f;
                        }
                    }
                }
            }
            expect(nearest != null, "The halls round " + node + " should hold a flight climbing alongside a deck");
            return nearest;
        });
        System.out.println("Palatine landing: " + flight);
        server.runCommand("effect give @a minecraft:night_vision 600 0 true");
        int mid = flight.width() / 2;
        int back = flight.rise() - LANDING_BACK;
        double[] below = { flight.treadX(back, mid) + 0.5, flight.y() + back + 1, flight.treadZ(back, mid) + 0.5 };
        aimInHalls(context, server, below, flight.treadX(flight.rise() + 1, mid) + 0.5, flight.y() + flight.rise(), flight.treadZ(flight.rise() + 1, mid) + 0.5);
        waitForLand(context, world);
        context.takeScreenshot("palatine-flight-landing-up");
        double[] top = { flight.treadX(flight.rise() - 1, mid) + 0.5, flight.y() + flight.rise(), flight.treadZ(flight.rise() - 1, mid) + 0.5 };
        look(context, server, top, flight.treadX(flight.rise() + 3, mid) + 0.5, flight.y() + flight.rise() - 1, flight.treadZ(flight.rise() + 3, mid) + 0.5,
                "palatine-flight-landing-top");
        server.runCommand("effect clear @a");
        aimInHalls(context, server, start, start[0], start[1], start[2] + 10);
    }

    /** Whether one can stand at a place as the halls' plan lays it. */
    private static boolean standsInPlan(long key, int x, int y, int z)
    {
        return PalatinePlans.materialAt(key, x, y - 1, z).isGround() && PalatinePlans.materialAt(key, x, y, z).isAir() && PalatinePlans.materialAt(key, x, y + 1, z).isAir();
    }

    private static Block sampleBlock(int x, int y)
    {
        if (y <= 1 || y == 14)
            return PalatineContent.STONE;
        if (y == 2)
            return PalatineContent.LIGHT;
        if (y == 3 || y == 11)
            return PalatineContent.GLYPH;
        if (y == 12)
            return PalatineContent.GREEN;
        if (y == 13)
            return PalatineContent.REEDED;
        int bay = x % 8;
        if (x == 0 || x == 23 || bay == 7 || bay == 0)
            return PalatineContent.REEDED;
        if (x >= 9 && x <= 14)
        {
            if (x >= 11 && x <= 12 && y <= 9)
                return PalatineContent.GLASS;
            if (x >= 10 && x <= 13 && y <= 10)
                return PalatineContent.METAL;
            return PalatineContent.GREEN;
        }
        if (x == 20 && y >= 5 && y <= 9)
            return PalatineContent.GLYPH;
        if (x == 3 && y == 7)
            return PalatineContent.SOCKET;
        boolean outer = bay == 1 || bay == 6 || y == 4 || y == 10;
        boolean inner = x >= 2 && x <= 5 && (y == 6 || y == 8 || (y == 7 && (x == 2 || x == 5)));
        // seen from the north, the right-hand panel's frame is cut dark and the light reaches only its heart; the left's is lit below and dark above
        if (inner)
            return PalatineContent.CARVED;
        if (outer)
            return x < 8 || x > 16 && y > 7 ? PalatineContent.CARVED_DARK : PalatineContent.CARVED;
        return PalatineContent.STONE;
    }

    private static Block sampleFloor(int x, int z)
    {
        if (z == -1 || z == -8)
            return PalatineContent.MOSAIC_SLATE;
        if (z == -2 || z == -7)
            return PalatineContent.MOSAIC_GREEN;
        double d = Math.abs(x - 11.5) / 2 + Math.abs(z + 4.5);
        if (d < 1.5)
            return PalatineContent.MOSAIC_SLATE;
        if (d < 2.5)
            return PalatineContent.MOSAIC_GREEN;
        return PalatineContent.MOSAIC;
    }

    /** Into the nearest space of a kind, standing on its floor; the space the player stands in. */
    private static PalatineVolumes.Volume arrive(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, PalatineVolumes.Kind kind)
    {
        server.runCommand("execute as @a run voidheart palatine space " + kind.id());
        context.waitTicks(20);
        waitForLand(context, world);
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.level().dimension() == VoidPalatine.WORLD_KEY, "The player should be in the halls, not " + player.level().dimension());
            var under = player.level().getBlockState(player.blockPosition().below());
            expect(!under.isAir(), "The player should stand on the halls' floor at " + player.blockPosition().toShortString() + ", not on air");
            expect(player.level().getBlockState(player.blockPosition()).isAir() && player.level().getBlockState(player.blockPosition().above()).isAir(),
                    "The player should have room to stand at " + player.blockPosition().toShortString());
            long key = Palatine.key(VoidPalatine.level(minecraft).getSeed());
            return VoidPalatine.spacesAt(key, player.getBlockX(), player.getBlockY(), player.getBlockZ()).stream().filter(space -> space.kind() == kind).findFirst()
                    .orElseThrow(() -> new AssertionError("The player should stand in a " + kind.id() + " at " + player.blockPosition().toShortString()));
        });
    }

    /** Waits until the client holds every chunk within {@link #LAND_CHUNKS} of the player, and has drawn them. */
    private static void waitForLand(ClientGameTestContext context, TestSingleplayerContext world)
    {
        context.waitFor(minecraft ->
        {
            int cx = minecraft.player.getBlockX() >> 4;
            int cz = minecraft.player.getBlockZ() >> 4;
            for (int dz = -LAND_CHUNKS; dz <= LAND_CHUNKS; dz++)
            {
                for (int dx = -LAND_CHUNKS; dx <= LAND_CHUNKS; dx++)
                {
                    if (!minecraft.level.getChunkSource().hasChunk(cx + dx, cz + dz))
                        return false;
                }
            }
            return true;
        }, LAND_TIMEOUT_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }

    /** The spots of the cells a space meets that lie inside it, the highest first. */
    private static List<double[]> spotsIn(MinecraftServer minecraft, PalatineVolumes.Volume space)
    {
        var level = VoidPalatine.level(minecraft);
        long key = Palatine.key(level.getSeed());
        var spots = new ArrayList<double[]>();
        var low = NodePos.containing(space.x0(), space.z0());
        var high = NodePos.containing(space.x1(), space.z1());
        for (int j = low.j(); j <= high.j(); j++)
        {
            for (int i = low.i(); i <= high.i(); i++)
            {
                for (var spot : PalatinePlans.get(key, new NodePos(i, j)).spots)
                {
                    var pos = new BlockPos(spot.x(), spot.y(), spot.z());
                    if (space.holds(spot.x(), spot.z()) && spot.y() >= space.bottom() && spot.y() <= space.y1() - 2 && !level.getBlockState(pos.below()).isAir()
                            && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir())
                        spots.add(new double[] { spot.x() + 0.5, spot.y(), spot.z() + 0.5 });
                }
            }
        }
        spots.sort(Comparator.comparingDouble(spot -> -spot[1]));
        return spots;
    }

    /**
     * The edge of the highest floor in a space open at its middle that has one within a few steps toward the middle: where to stand there, and the
     * way toward the middle; null if none has.
     */
    private static double @Nullable [] edgeIn(MinecraftServer minecraft, PalatineVolumes.Volume space)
    {
        var level = VoidPalatine.level(minecraft);
        for (var spot : spotsIn(minecraft, space))
        {
            double ux = space.centreX() + 0.5 - spot[0];
            double uz = space.centreZ() + 0.5 - spot[2];
            double length = Math.hypot(ux, uz);
            if (length < 1)
                continue;
            ux /= length;
            uz /= length;
            double x = spot[0];
            double z = spot[2];
            for (int step = 0; step < EDGE_SEARCH; step++)
            {
                var next = BlockPos.containing(x + ux, spot[1], z + uz);
                if (level.getBlockState(next.below()).isAir() && openBelow(level, next))
                    return new double[] { x - ux, spot[1], z - uz, ux, uz };
                if (level.getBlockState(next.below()).isAir() || !level.getBlockState(next).isAir() || !level.getBlockState(next.above()).isAir())
                    break;
                x += ux;
                z += uz;
            }
        }
        return null;
    }

    /** Whether the air under a place runs down {@link #EDGE_DROP} blocks, past any step or landing just under the edge. */
    private static boolean openBelow(ServerLevel level, BlockPos pos)
    {
        for (int down = 1; down <= EDGE_DROP; down++)
        {
            if (!level.getBlockState(pos.below(down)).isAir())
                return false;
        }
        return true;
    }

    /** The way along a gallery or scala's length, toward its middle from where the player stands. */
    private static double[] along(PalatineVolumes.Volume space, double[] feet)
    {
        if (space.x1() - space.x0() >= space.z1() - space.z0())
            return new double[] { feet[0] <= space.centreX() ? 1 : -1, 0 };
        return new double[] { 0, feet[2] <= space.centreZ() ? 1 : -1 };
    }

    /** Stands the player at a spot in the halls looking at a point, flying so they hold there; a bare tp from the server would lead to the overworld. */
    private static void aimInHalls(ClientGameTestContext context, TestServerContext server, double[] feet, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feet[0], feet[1], feet[2], x, y, z));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (player.isCreative())
            {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            }
        });
        context.waitTicks(10);
    }

    /** How far the spot on the dais stands before the seat's middle, how high it stands over the court, and how far back the seat is seen from. */
    private static final double SEAT_BEFORE = 21;
    private static final double SEAT_RISE = 20;
    private static final double SEAT_VIEW = 90;

    private static void look(ClientGameTestContext context, TestServerContext server, double[] feet, double x, double y, double z, String name)
    {
        aimInHalls(context, server, feet, x, y, z);
        context.takeScreenshot(name);
    }

    private static double[] feet(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> new double[] { player(minecraft).getX(), player(minecraft).getY(), player(minecraft).getZ() });
    }

    /**
     * From the edge of the highest floor in a well that has one within a few steps toward its middle: across the well, down it and up it, in the dark
     * and then with night vision.
     */
    private static void well(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var well = arrive(context, world, server, PalatineVolumes.Kind.WELL);
        var edge = server.computeOnServer(minecraft -> edgeIn(minecraft, well));
        expect(edge != null, "Some floor in " + VoidPalatine.describe(well) + " should have an edge onto its void");
        double[] feet = { edge[0], edge[1], edge[2] };
        double ux = edge[3];
        double uz = edge[4];
        double eye = feet[1] + 1.62;
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, feet, feet[0] + ux * 200, eye - 25, feet[2] + uz * 200, "palatine-well-across" + suffix);
            look(context, server, feet, feet[0] + ux * 60, eye - 120, feet[2] + uz * 60, "palatine-well-down" + suffix);
            look(context, server, feet, feet[0] + ux * 60, eye + 120, feet[2] + uz * 60, "palatine-well-up" + suffix);
        }
        server.runCommand("effect clear @a");
    }

    /** In a gallery: along it toward its middle, up at its vault, and back the other way. */
    private static void gallery(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var gallery = arrive(context, world, server, PalatineVolumes.Kind.GALLERY);
        var feet = feet(server);
        double eye = feet[1] + 1.62;
        double[] way = along(gallery, feet);
        double dx = way[0];
        double dz = way[1];
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, feet, feet[0] + dx * 300, eye + 4, feet[2] + dz * 300, "palatine-gallery-along" + suffix);
            look(context, server, feet, feet[0] + dx * 40, eye + 60, feet[2] + dz * 40, "palatine-gallery-up" + suffix);
            look(context, server, feet, feet[0] - dx * 300, eye + 4, feet[2] - dz * 300, "palatine-gallery-back" + suffix);
        }
        server.runCommand("effect clear @a");
        aimInHalls(context, server, feet, feet[0] + dx * 10, feet[1], feet[2] + dz * 10);
    }

    /**
     * In a hall: from where the player arrives toward its middle; from a floor halfway up it, across, down and up; and from its lowest floor up, in the
     * dark and then with night vision. The chunk under the floor halfway up is checked against the plan.
     */
    private static void hall(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var hall = arrive(context, world, server, PalatineVolumes.Kind.HALL);
        var arrival = feet(server);
        var spots = server.computeOnServer(minecraft -> spotsIn(minecraft, hall));
        expect(!spots.isEmpty(), "Some floor of " + hall + " should be stood on");
        var middle = spots.get(spots.size() / 2);
        var lowest = spots.getLast();
        double cx = hall.centreX() + 0.5;
        double cz = hall.centreZ() + 0.5;
        double toX = cx - middle[0];
        double toZ = cz - middle[2];
        double length = Math.max(1, Math.hypot(toX, toZ));
        toX /= length;
        toZ /= length;
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, arrival, cx, arrival[1] - 10, cz, "palatine-hall-arrival" + suffix);
            aimInHalls(context, server, middle, middle[0] + toX * 200, middle[1] + 1.62, middle[2] + toZ * 200);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, middle, middle[0] + toX * 200, middle[1] + 1.62, middle[2] + toZ * 200, "palatine-hall-across" + suffix);
            look(context, server, middle, middle[0] + toX * 60, middle[1] - 100, middle[2] + toZ * 60, "palatine-hall-down" + suffix);
            look(context, server, middle, middle[0] + toX * 60, middle[1] + 100, middle[2] + toZ * 60, "palatine-hall-up" + suffix);
            aimInHalls(context, server, lowest, cx, lowest[1] + 100, cz);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, lowest, cx, lowest[1] + 100, cz, "palatine-hall-floor-up" + suffix);
        }
        server.runCommand("effect clear @a");
        aimInHalls(context, server, middle, middle[0] + toX * 10, middle[1], middle[2] + toZ * 10);
        server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
    }

    /**
     * In a hall or court filled with each interior: from where the player arrives toward its farthest corner, level and up, and from the highest floor
     * inside it one stands on, across and down, with night vision; before an Audience's seat, from the court's floor and from its dais. The chunk
     * underfoot is checked against the plan.
     */
    private static void interiors(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("effect give @a minecraft:night_vision 600 0 true");
        for (var interior : VoidPalatine.interiors())
        {
            server.runCommand("execute as @a run voidheart palatine space " + interior);
            context.waitTicks(20);
            waitForLand(context, world);
            var hall = server.computeOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(player.level().dimension() == VoidPalatine.WORLD_KEY, "The player should be in the halls, not " + player.level().dimension());
                expect(!player.level().getBlockState(player.blockPosition().below()).isAir(),
                        "The player should stand on a floor of the " + interior + " at " + player.blockPosition().toShortString());
                long key = Palatine.key(VoidPalatine.level(minecraft).getSeed());
                return VoidPalatine.spacesAt(key, player.getBlockX(), player.getBlockY(), player.getBlockZ()).stream()
                        .filter(space -> VoidPalatine.describe(key, space).matches(".* filled as an? " + interior + " .*")).findFirst()
                        .orElseThrow(() -> new AssertionError("The player should stand in a space filled as " + interior + " at " + player.blockPosition().toShortString()));
            });
            server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
            var arrival = feet(server);
            lookAcross(context, server, hall, arrival, 15, "palatine-" + interior + "-arrival");
            lookAcross(context, server, hall, arrival, 55, "palatine-" + interior + "-up");
            var spots = server.computeOnServer(minecraft -> spotsIn(minecraft, hall));
            expect(!spots.isEmpty(), "Some floor of the " + interior + " should be stood on");
            var highest = spots.getFirst();
            aimInHalls(context, server, highest, highest[0], highest[1], highest[2]);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            lookAcross(context, server, hall, highest, -10, "palatine-" + interior + "-across");
            lookAcross(context, server, hall, highest, -40, "palatine-" + interior + "-down");
            if (interior.equals("audience"))
                seat(context, world, server, hall);
            else
                rooms(context, world, server, hall, interior);
        }
        server.runCommand("effect clear @a");
    }

    /**
     * A room's own views: the balance from its low pan to its high one and back; a sleeper from before its alcove; the tallest stele from before it;
     * the lamps from a bridge without night vision. Each spot is stood on.
     */
    private static void rooms(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, PalatineVolumes.Volume hall, String interior)
    {
        switch (interior)
        {
            case "weighing" ->
            {
                var low = spotIn(server, hall, "weighing");
                var high = spotIn(server, hall, "pan");
                expect(low != null && high != null, "The weighing hall should hold spots on both pans");
                stoodOn(context, world, server, low, "the low pan");
                look(context, server, low, high[0], high[1] + 8, high[2], "palatine-weighing-balance");
                stoodOn(context, world, server, high, "the high pan");
                look(context, server, high, low[0], high[1] - 6, low[2], "palatine-weighing-from-high");
            }
            case "sleepers" ->
            {
                var before = spotIn(server, hall, "sleeper");
                expect(before != null, "The sleepers' court should hold a spot before a sleeper");
                stoodOn(context, world, server, before, "before a sleeper");
                var figure = nearest(server, before, 4, 8, PalatineContent.METAL);
                expect(figure != null, "A sleeper should stand before " + before[0] + " " + before[2]);
                look(context, server, before, figure[0], figure[1], figure[2], "palatine-sleepers-sleeper");
            }
            case "steles" ->
            {
                var before = spotIn(server, hall, "stele");
                expect(before != null, "The stele field should hold a spot before its tallest stele");
                stoodOn(context, world, server, before, "before the tallest stele");
                var glyph = nearest(server, before, 3, 8, PalatineContent.GLYPH);
                expect(glyph != null, "Glyphs should be written on the stele before " + before[0] + " " + before[2]);
                look(context, server, before, glyph[0], glyph[1] + 6, glyph[2], "palatine-steles-stele");
                scriptScrolls(context, server, before, glyph);
            }
            case "descent" ->
            {
                var end = spotIn(server, hall, "descent");
                expect(end != null, "The descent should end on a landing");
                stoodOn(context, world, server, end, "the descent's last landing");
                expect(nearest(server, end, 1, 6, ForgeContent.PASSAGE) != null, "A dark door should stand behind the descent's last landing");
                var socket = nearest(server, end, 6, 6, PalatineContent.SOCKET);
                expect(socket != null, "A socket should be set in the wall over the door off the descent's last landing at " + end[0] + " " + end[1] + " " + end[2]);
                look(context, server, end, socket[0], socket[1], socket[2], "palatine-descent-socket");
                look(context, server, end, hall.centreX() + 0.5, end[1] + 70, hall.centreZ() + 0.5, "palatine-descent-climb");
            }
            case "lampadarium" ->
            {
                var bridge = spotIn(server, hall, "bridge");
                expect(bridge != null, "The lampadarium should be crossed by a bridge");
                stoodOn(context, world, server, bridge, "a bridge");
                server.runCommand("effect clear @a");
                double[] middle = { hall.centreX() + 0.5, bridge[1], hall.centreZ() + 0.5 };
                look(context, server, bridge, middle[0] + (middle[0] - bridge[0]) * 2, bridge[1] + 6, middle[2] + (middle[2] - bridge[2]) * 2, "palatine-lampadarium-dark");
                lampsKindle(context, server, hall);
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            }
            default ->
            {
            }
        }
    }

    /**
     * The script on a stele runs up it: every block up a column shows the one line a sixteenth further on, so it reads as one long column, and two
     * captures close by, two seconds apart, show it moved.
     */
    private static void scriptScrolls(ClientGameTestContext context, TestServerContext server, double[] before, double[] glyph)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            var at = BlockPos.containing(glyph[0], glyph[1], glyph[2]);
            int column = 0;
            for (var up = at; level.getBlockState(up).is(PalatineContent.GLYPH); up = up.above())
            {
                int scroll = level.getBlockState(up).getValue(GlyphBlock.SCROLL);
                expect(scroll > 0, "The stele's glyphs at " + up.toShortString() + " should scroll");
                var over = level.getBlockState(up.above());
                if (over.is(PalatineContent.GLYPH))
                    expect(Math.floorMod(over.getValue(GlyphBlock.SCROLL) - scroll, GlyphBlock.STRIP) == 1,
                            "The script should run on from " + up.toShortString() + " to the block over it, " + scroll + " then " + over.getValue(GlyphBlock.SCROLL));
                column++;
            }
            System.out.printf("Palatine stele script: %d blocks up its column%n", column);
        });
        double[] close = { glyph[0] + (before[0] - glyph[0]) * 0.7, before[1], glyph[2] + (before[2] - glyph[2]) * 0.7 };
        aimInHalls(context, server, close, glyph[0], glyph[1] + 1, glyph[2]);
        context.waitTicks(10);
        context.takeScreenshot("palatine-steles-script-0");
        context.waitTicks(40);
        context.takeScreenshot("palatine-steles-script-1");
    }

    /**
     * A lampadarium seen from its bridge in the dark: its lamps kindle round a warp shard, caught as the ripple runs out and once it has, one close by,
     * and go dark once it is carried away.
     */
    private static void lampsKindle(ClientGameTestContext context, TestServerContext server, PalatineVolumes.Volume hall)
    {
        expect(context.computeOnClient(minecraft -> LampWakeClient.kindled()) == 0, "No lamp should kindle with no shard borne");
        server.runCommand("give @a voidheart:warp_shard");
        waitForClient(context, SOCKET_TIMEOUT_TICKS, "The lamps nearest a shard's bearer should kindle", minecraft -> LampWakeClient.kindled() > 0);
        context.waitTicks(16);
        context.takeScreenshot("palatine-lampadarium-ripple");
        context.waitTicks(80);
        int kindled = context.computeOnClient(minecraft -> LampWakeClient.kindled());
        expect(context.computeOnClient(minecraft -> LampWakeRender.drawn()) >= kindled, "Every kindled lamp should be drawn");
        context.takeScreenshot("palatine-lampadarium-kindled");
        var feet = feet(server);
        double[] lamp = context.computeOnClient(minecraft -> LampWakeClient.lamps().stream()
                .min(java.util.Comparator.comparingDouble(each -> each.middle.distToCenterSqr(feet[0], feet[1] + 1.62, feet[2])))
                .map(each -> new double[] { each.middle.getX() + 0.5, each.middle.getY() + 0.5, each.middle.getZ() + 0.5 }).orElseThrow());
        look(context, server, feet, lamp[0], lamp[1], lamp[2], "palatine-lampadarium-lamp");
        System.out.printf("Palatine lamps: %d kindled round a warp shard, the nearest %.1f off%n", kindled,
                Math.sqrt(Math.pow(lamp[0] - feet[0], 2) + Math.pow(lamp[1] - feet[1] - 1.62, 2) + Math.pow(lamp[2] - feet[2], 2)));
        // From the hall's middle, looking along it, the lamps come out all round
        double[] hung = { (hall.x0() + hall.x1()) / 2.0, feet[1] + 8, (hall.z0() + hall.z1()) / 2.0 };
        boolean alongX = hall.x1() - hall.x0() >= hall.z1() - hall.z0();
        aimInHalls(context, server, hung, hung[0] + (alongX ? 60 : 8), hung[1] + 10, hung[2] + (alongX ? 8 : 60));
        context.waitTicks(60);
        context.takeScreenshot("palatine-lampadarium-middle");
        aimInHalls(context, server, hung, hung[0] - (alongX ? 60 : 8), hung[1] - 40, hung[2] - (alongX ? 8 : 60));
        context.waitTicks(4);
        context.takeScreenshot("palatine-lampadarium-middle-down");
        server.runCommand("clear @a voidheart:warp_shard");
        waitForClient(context, SOCKET_TIMEOUT_TICKS, "Carried away, the lamps should go dark", minecraft -> LampWakeClient.lamps().isEmpty());
    }

    /** A confluence's beat, seen level with its bulb: at rest with its drops falling, as they gather, and as its core beats. */
    private static void confluenceBeats(ClientGameTestContext context, TestServerContext server, double[] beside, int[] middle)
    {
        aimInHalls(context, server, beside, middle[0] + 0.5, middle[1] + 4, middle[2] + 0.5);
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The confluence should be worked out and drawn", minecraft -> ConfluenceBeatRender.drawn() > 0);
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The confluence should come to rest", minecraft -> beatIn(minecraft, middle, 9, 10));
        context.takeScreenshot("palatine-confluence-rest");
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "Its drops should gather", minecraft -> beatIn(minecraft, middle, 14.9, 15.2));
        context.takeScreenshot("palatine-confluence-gather");
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "Its core should beat", minecraft -> beatIn(minecraft, middle, 0.25, 0.7));
        context.takeScreenshot("palatine-confluence-beat");
    }

    private static boolean beatIn(Minecraft minecraft, int[] middle, double from, double to)
    {
        double seconds = net.voxelindustry.voidheart.common.world.palatine.PalatineBreath.seconds(minecraft.level.getGameTime(), 0);
        return ConfluenceBeatClient.hearts().stream().filter(heart -> heart.x() == middle[0] && heart.z() == middle[2]).map(heart -> heart.since(seconds))
                .anyMatch(since -> since >= from && since <= to);
    }

    /** A spot of a kind the plans hold in a space, as feet {x, y, z}, or null. */
    private static double @org.jspecify.annotations.Nullable [] spotIn(TestServerContext server, PalatineVolumes.Volume space, String kind)
    {
        return server.computeOnServer(minecraft ->
        {
            long key = Palatine.key(VoidPalatine.level(minecraft).getSeed());
            for (int j = Palatine.nodeOf(space.z0()); j <= Palatine.nodeOf(space.z1()); j++)
            {
                for (int i = Palatine.nodeOf(space.x0()); i <= Palatine.nodeOf(space.x1()); i++)
                {
                    for (var spot : PalatinePlans.get(key, new NodePos(i, j)).spots)
                    {
                        if (spot.kindOf().equals(kind) && space.holds(spot.x(), spot.z()) && spot.y() >= space.bottom() && spot.y() <= space.y1())
                            return new double[] { spot.x() + 0.5, spot.y(), spot.z() + 0.5 };
                    }
                }
            }
            return null;
        });
    }

    /** Stands the player on a spot and checks there is a floor under them. */
    private static void stoodOn(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, double[] feet, String where)
    {
        aimInHalls(context, server, feet, feet[0] + 1, feet[1] + 1.6, feet[2]);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        boolean floored = server.computeOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            var under = net.minecraft.core.BlockPos.containing(feet[0], feet[1] - 1, feet[2]);
            return !level.getBlockState(under).isAir() && level.getBlockState(under.above()).isAir() && level.getBlockState(under.above(2)).isAir();
        });
        expect(floored, "There should be a floor to stand on " + where + " at " + feet[0] + " " + feet[1] + " " + feet[2]);
    }

    /** The middle of the nearest block of a kind round a place, within a reach across and a height up from its feet, or null. */
    private static double @org.jspecify.annotations.Nullable [] nearest(TestServerContext server, double[] feet, int up, int reach,
            net.minecraft.world.level.block.Block block)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            double[] best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int dx = -reach; dx <= reach; dx++)
            {
                for (int dz = -reach; dz <= reach; dz++)
                {
                    var at = net.minecraft.core.BlockPos.containing(feet[0] + dx, feet[1] + up, feet[2] + dz);
                    if (!level.getBlockState(at).is(block))
                        continue;
                    double distance = dx * dx + dz * dz;
                    if (distance < bestDistance)
                    {
                        bestDistance = distance;
                        best = new double[] { at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5 };
                    }
                }
            }
            return best;
        });
    }

    /** The empty seat, from the court's floor before it, as far back as the court allows, and from its dais up its back. */
    private static void seat(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, PalatineVolumes.Volume court)
    {
        var dais = server.computeOnServer(minecraft ->
        {
            long key = Palatine.key(VoidPalatine.level(minecraft).getSeed());
            for (int j = Palatine.nodeOf(court.z0()); j <= Palatine.nodeOf(court.z1()); j++)
            {
                for (int i = Palatine.nodeOf(court.x0()); i <= Palatine.nodeOf(court.x1()); i++)
                {
                    for (var spot : PalatinePlans.get(key, new NodePos(i, j)).spots)
                    {
                        if (spot.kindOf().equals("seat") && court.holds(spot.x(), spot.z()) && spot.y() >= court.bottom() && spot.y() <= court.y1())
                            return new double[] { spot.x() + 0.5, spot.y(), spot.z() + 0.5, PalatineSeat.bearing(key) };
                    }
                }
            }
            return null;
        });
        expect(dais != null, "The court should hold a spot before its seat");
        // The seat's back lies toward the far Seat's bearing, along the axis nearer it
        double aheadX = Math.sin(dais[3]);
        double aheadZ = -Math.cos(dais[3]);
        double backX = Math.abs(aheadX) >= Math.abs(aheadZ) ? Math.signum(aheadX) : 0;
        double backZ = backX == 0 ? Math.signum(aheadZ) : 0;
        double middleX = dais[0] + backX * SEAT_BEFORE;
        double middleZ = dais[2] + backZ * SEAT_BEFORE;
        double floor = dais[1] - SEAT_RISE;
        double room = backX < 0 ? court.x1() - middleX : backX > 0 ? middleX - court.x0() : backZ < 0 ? court.z1() - middleZ : middleZ - court.z0();
        double back = Math.min(SEAT_VIEW, room - 24);
        double[] before = { middleX - backX * back, floor, middleZ - backZ * back };
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        look(context, server, before, middleX, floor + 70, middleZ, "palatine-audience-seat");
        double[] onDais = { dais[0], dais[1], dais[2] };
        look(context, server, onDais, middleX, dais[1] + 40, middleZ, "palatine-audience-dais");
        server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
    }

    /** From where one stands toward the corner of a space farthest from them, pitched up or down by the degrees given. */
    private static void lookAcross(ClientGameTestContext context, TestServerContext server, PalatineVolumes.Volume space, double[] feet, double pitch, String name)
    {
        double bestX = space.x0();
        double bestZ = space.z0();
        for (int corner = 1; corner < 4; corner++)
        {
            double x = (corner & 1) == 0 ? space.x0() : space.x1() + 1;
            double z = (corner & 2) == 0 ? space.z0() : space.z1() + 1;
            if (Math.hypot(x - feet[0], z - feet[2]) > Math.hypot(bestX - feet[0], bestZ - feet[2]))
            {
                bestX = x;
                bestZ = z;
            }
        }
        double run = Math.hypot(bestX - feet[0], bestZ - feet[2]);
        look(context, server, feet, bestX, feet[1] + 1.62 + run * Math.tan(Math.toRadians(pitch)), bestZ, name);
    }

    /**
     * At the edge of a floor over a shaft, from the abyss to the world's top: across it, down into the abyss and up to its top, in the dark and then with
     * night vision. The chunk underfoot is checked against the plan.
     */
    private static void shaft(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var shaft = arrive(context, world, server, PalatineVolumes.Kind.SHAFT);
        var edge = server.computeOnServer(minecraft -> edgeIn(minecraft, shaft));
        expect(edge != null, "Some floor in " + VoidPalatine.describe(shaft) + " should have an edge onto it");
        double[] feet = { edge[0], edge[1], edge[2] };
        double toX = edge[3];
        double toZ = edge[4];
        double eye = feet[1] + 1.62;
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, feet, feet[0] + toX * 200, eye - 10, feet[2] + toZ * 200, "palatine-shaft-across" + suffix);
            look(context, server, feet, feet[0] + toX * 40, eye - 140, feet[2] + toZ * 40, "palatine-shaft-down" + suffix);
            look(context, server, feet, feet[0] + toX * 40, eye + 140, feet[2] + toZ * 40, "palatine-shaft-up" + suffix);
        }
        server.runCommand("effect clear @a");
        aimInHalls(context, server, feet, feet[0] + toX * 10, feet[1], feet[2] + toZ * 10);
        server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
    }

    /** In a scala, a gallery climbing as it goes: along it toward its middle and back, in the dark and then with night vision. */
    private static void scala(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var scala = arrive(context, world, server, PalatineVolumes.Kind.SCALA);
        var feet = feet(server);
        double[] way = along(scala, feet);
        double eye = feet[1] + 1.62;
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, feet, feet[0] + way[0] * 200, eye + 30, feet[2] + way[1] * 200, "palatine-scala-along" + suffix);
            look(context, server, feet, feet[0] - way[0] * 200, eye - 10, feet[2] - way[1] * 200, "palatine-scala-back" + suffix);
        }
        server.runCommand("effect clear @a");
        aimInHalls(context, server, feet, feet[0] + way[0] * 10, feet[1], feet[2] + way[1] * 10);
        server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
    }

    /**
     * In a gallery, looking down it: a wave of the breath held a little way down it, then held between two waves, in the dark; the air is the halls'
     * own, every sound of it picks a file, and let go the breath sounds its swell as the next wave reaches the player.
     */
    private static void breath(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
        try
        {
            HEARD.clear();
            var gallery = arrive(context, world, server, PalatineVolumes.Kind.GALLERY);
            var feet = feet(server);
            double eye = feet[1] + 1.62;
            double[] way = along(gallery, feet);
            double dx = way[0];
            double dz = way[1];
            double[] travel = server.computeOnServer(minecraft -> PalatineBreath.travel(Palatine.key(VoidPalatine.level(minecraft).getSeed())));
            // Down the gallery the way the waves run, so the lines between the camera and a wave just past it still swell
            double toward = dx * travel[0] + dz * travel[1];
            if (toward < 0)
            {
                dx = -dx;
                dz = -dz;
                toward = -toward;
            }
            holdBreath(context, server, BREATH_ON_LAND * toward / PalatineBreath.WAVELENGTH);
            look(context, server, feet, feet[0] + dx * 300, eye + 4, feet[2] + dz * 300, "palatine-breath-gallery");
            expect(context.computeOnClient(minecraft -> BreathPass.ran()), "A wave held " + BREATH_ON_LAND + " blocks down the gallery should be drawn on the land");
            holdBreath(context, server, 0.5);
            look(context, server, feet, feet[0] + dx * 300, eye + 4, feet[2] + dz * 300, "palatine-breath-gallery-still");
            expect(!context.computeOnClient(minecraft -> BreathPass.ran() && !BreathPass.flaring() && !BreathPass.shading()), "Held between two waves, the land's breath should not be drawn");

            context.runOnClient(PalatineClientTest::checkSoundsResolve);
            var ambience = VoidHeartSounds.PALATINE;
            waitForClient(context, LOOP_TIMEOUT_TICKS, "The air in the halls should be " + ambience.loop().location(), minecraft ->
                    minecraft.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, minecraft.player.position()).loop()
                            .map(loop -> loop.value() == ambience.loop()).orElse(false));
            var mood = context.computeOnClient(minecraft -> minecraft.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, minecraft.player.position())
                    .mood().map(AmbientMoodSettings::soundEvent).map(holder -> holder.value()).orElse(null));
            expect(mood == ambience.mood(), "The mood in the halls should be " + ambience.mood().location());
            waitForClient(context, LOOP_TIMEOUT_TICKS, "The loop " + ambience.loop().location() + " should start playing in the halls",
                    minecraft -> HEARD.contains(ambience.loop().location()));

            server.runCommand("voidheart palatine breath free");
            int before = context.computeOnClient(minecraft -> PalatineBreathClient.swells());
            waitForClient(context, (int) Math.ceil(PalatineBreath.PERIOD * 20) + 40, "Let go, the breath should sound its swell as the next wave reaches the player",
                    minecraft -> PalatineBreathClient.swells() > before && HEARD.contains(VoidHeartSounds.PALATINE_BREATH.location()));
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            server.runCommand("voidheart palatine breath free");
        }
    }

    /**
     * Before a bundle of conduits at a gallery's height: a drop of light caught as it falls past the eyes down the nearest tube, then the same tube
     * with no light near, and the land drawing the drops.
     */
    private static void conduits(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        arrive(context, world, server, PalatineVolumes.Kind.GALLERY);
        server.runCommand("execute as @a run voidheart palatine conduit");
        context.waitTicks(20);
        waitForLand(context, world);
        waitForClient(context, CONDUIT_TIMEOUT_TICKS, "A drop should come down the nearest conduit tube to just under the eyes",
                minecraft -> conduitLight(minecraft, -CONDUIT_HEAD_BELOW - 1.5, -CONDUIT_HEAD_BELOW + 1.5, true));
        context.takeScreenshot("palatine-conduit-drop");
        expect(context.computeOnClient(minecraft -> ConduitLightRender.drawn()) > 0, "Drops should be drawn down the conduits in reach");
        waitForClient(context, CONDUIT_TIMEOUT_TICKS, "The nearest conduit tube should come clear of light round the eyes",
                minecraft -> !conduitLight(minecraft, -CONDUIT_CLEAR, CONDUIT_CLEAR, false));
        context.takeScreenshot("palatine-conduit-still");
        motes(context, server);
    }

    /**
     * Hovering over the abyss beside the conduits: the motes gather in their numbers, seen along the void and down into it, then held at the
     * breath's crest, brighter.
     */
    private static void motes(ClientGameTestContext context, TestServerContext server)
    {
        var feet = feet(server);
        double[] over = { feet[0], MOTES_HEIGHT, feet[2] };
        aimInHalls(context, server, over, feet[0], MOTES_HEIGHT - 6, feet[2] - 30);
        waitForClient(context, MOTES_TIMEOUT_TICKS, "Motes should gather over the abyss", minecraft -> PalatineMoteParticle.alive() >= MOTES_GATHERED);
        int over0 = context.computeOnClient(minecraft -> PalatineMoteParticle.alive());
        context.takeScreenshot("palatine-motes");
        look(context, server, over, feet[0] + 4, MOTES_HEIGHT - 40, feet[2] - 14, "palatine-motes-down");
        holdBreath(context, server, 0);
        context.waitTicks(4);
        context.takeScreenshot("palatine-motes-breath");
        server.runCommand("voidheart palatine breath free");
        System.out.printf("Palatine motes: %d over the abyss%n", over0);
    }

    /**
     * Sinking into the abyss beside the conduits: the fog closes in and the horizon is swallowed halfway down, and just over the floor little but the
     * murk is left; then, in survival, the abyss swallows whoever sinks past its floor, and they come back to the halls.
     */
    private static void abyss(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var feet = feet(server);
        aimInHalls(context, server, feet, feet[0], feet[1] - 6, feet[2] - 30);
        context.waitTicks(4);
        float over = context.computeOnClient(minecraft -> PalatineAbyssClient.fogEnd());
        int overCells = context.computeOnClient(minecraft -> PalatineHorizon.stats().drawnCells());
        expect(overCells > 0, "The horizon should be drawn over the abyss's top, drew " + overCells + " cells");

        double[] mid = { feet[0], ABYSS_MID, feet[2] };
        look(context, server, mid, feet[0], ABYSS_MID - 6, feet[2] - 30, "palatine-abyss-mid");
        float midFog = context.computeOnClient(minecraft -> PalatineAbyssClient.fogEnd());
        int midCells = context.computeOnClient(minecraft -> PalatineHorizon.stats().drawnCells());
        expect(midFog < over, "The fog should close in halfway down the abyss, ending at " + midFog + " from " + over);
        expect(midCells == 0, "The horizon should be swallowed halfway down the abyss, drew " + midCells + " cells");
        look(context, server, mid, feet[0], ABYSS_MID + 60, feet[2] - 20, "palatine-abyss-mid-up");

        double[] deep = { feet[0], ABYSS_DEEP, feet[2] };
        look(context, server, deep, feet[0], ABYSS_DEEP - 2, feet[2] - 30, "palatine-abyss-deep");
        float deepFog = context.computeOnClient(minecraft -> PalatineAbyssClient.fogEnd());
        expect(deepFog <= ABYSS_DEEP_FOG, "The fog should end within " + ABYSS_DEEP_FOG + " blocks just over the floor, ends at " + deepFog);
        System.out.printf("Palatine abyss: fog ends at %.0f over it, %.0f halfway, %.0f by the floor%n", over, midFog, deepFog);

        server.runCommand("gamerule immediate_respawn true");
        server.runCommand("gamemode survival @a");
        context.waitTicks(5);
        var sinking = new AtomicReference<ServerPlayer>();
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            sinking.set(player);
            expect(DungeonTeleportLock.isLocked(player), "Teleporting should be refused in the halls");
            player.teleportTo(feet[0], Palatine.MIN_Y - 1, feet[2]);
        });
        waitFor(context, server, SWALLOW_TIMEOUT_TICKS, "The abyss should swallow whoever sinks past its floor", minecraft -> sinking.get().isDeadOrDying());
        server.runOnServer(minecraft ->
        {
            var source = sinking.get().getLastDamageSource();
            expect(source != null && source.is(AbyssFall.SWALLOWED), "The abyss should be what killed the player, not " + source);
            String message = source.getLocalizedDeathMessage(sinking.get()).getString();
            expect(message.contains("swallowed by the abyss"), "The death should read as the abyss's, not " + message);
        });
        context.waitTicks(20);
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }

    /**
     * Before a socket up a well's mouth: dark and empty, then kindled once the player carries a warp shard, chiming as each kindles, close and from
     * further back; carried away, the sockets go dark again.
     */
    private static void sockets(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
        try
        {
            HEARD.clear();
            arrive(context, world, server, PalatineVolumes.Kind.WELL);
            server.runCommand("execute as @a run voidheart palatine socket");
            context.waitTicks(20);
            waitForLand(context, world);
            expect(context.computeOnClient(minecraft -> SocketWakeClient.kindled()) == 0, "No socket should kindle with no shard borne");
            context.takeScreenshot("palatine-socket-empty");

            server.runCommand("give @a voidheart:warp_shard");
            waitForClient(context, SOCKET_TIMEOUT_TICKS, "The socket before a shard's bearer should kindle wholly",
                    minecraft -> SocketWakeClient.brightest() >= SOCKET_NEAREST);
            context.takeScreenshot("palatine-socket-kindled");
            expect(context.computeOnClient(minecraft -> SocketWakeRender.drawn()) > 0, "Kindled sockets should be drawn");
            waitForClient(context, SOCKET_TIMEOUT_TICKS, "A socket should chime as it kindles",
                    minecraft -> SocketWakeClient.chimes() > 0 && HEARD.contains(VoidHeartSounds.PALATINE_SOCKET_KINDLE.location()));
            int kindled = context.computeOnClient(minecraft -> SocketWakeClient.kindled());
            int chimes = context.computeOnClient(minecraft -> SocketWakeClient.chimes());

            var feet = feet(server);
            float yaw = server.computeOnServer(minecraft -> player(minecraft).getYRot());
            double dx = -Math.sin(Math.toRadians(yaw));
            double dz = Math.cos(Math.toRadians(yaw));
            double eye = feet[1] + 1.62;
            double[] back = { feet[0] - dx * SOCKET_WIDE_BACK, feet[1], feet[2] - dz * SOCKET_WIDE_BACK };
            look(context, server, back, feet[0] + dx * 6, eye, feet[2] + dz * 6, "palatine-socket-kindled-wide");
            System.out.printf("Palatine sockets: %d kindled round a warp shard, %d chimes%n", kindled, chimes);

            server.runCommand("clear @a voidheart:warp_shard");
            waitForClient(context, SOCKET_TIMEOUT_TICKS, "Carried away, the sockets should go dark", minecraft -> SocketWakeClient.sockets().isEmpty());
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            server.runCommand("clear @a voidheart:warp_shard");
        }
    }

    /**
     * Before the nearest sealed door: the world holds its leaves, seams, jambs and wicket as the plan lays them; seen from the wicket, looking up it
     * from the far wall, across it from halfway up in the dark, and level with its crown with night vision.
     */
    private static void sealedDoors(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        arrive(context, world, server, PalatineVolumes.Kind.GALLERY);
        server.runCommand("execute as @a run voidheart palatine door");
        context.waitTicks(20);
        waitForLand(context, world);
        var door = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return SealedDoor.nearest(Palatine.key(VoidPalatine.level(minecraft).getSeed()), player.getBlockX(), player.getBlockY(), player.getBlockZ());
        });
        expect(door != null, "A sealed door should stand near");
        server.runOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            int m = door.middle();
            int f = door.floor();
            int leaves = door.leaves();
            int behind = leaves + door.into();
            int w0 = door.wicketU();
            expect(level.getBlockState(doorPos(door, m - SealedDoor.HALF_LEAVES + 4, f + 20, leaves)).is(PalatineContent.METAL), "The door's leaves should be living metal");
            expect(level.getBlockState(doorPos(door, m - 1, f + 20, leaves)).is(PalatineContent.LIGHT), "Light should run down the seam between the leaves");
            expect(level.getBlockState(doorPos(door, m - SealedDoor.HALF_LEAVES - 1, f + 20, leaves)).is(PalatineContent.LIGHT), "Light should leak round the leaves");
            expect(level.getBlockState(doorPos(door, m - SealedDoor.HALF_LEAVES - 2, f + 20, door.face())).is(PalatineContent.METAL), "The jambs should be living metal");
            expect(level.getBlockState(doorPos(door, w0, f, leaves)).isAir() && level.getBlockState(doorPos(door, w0, f + 2, leaves)).isAir(),
                    "The wicket should open a step into the leaf");
            var wicket = level.getBlockState(doorPos(door, w0, f + 1, behind));
            expect(wicket.is(PalatineContent.METAL) || wicket.is(PalatineContent.LEAF), "The wicket's own leaf should stand behind it");
            expect(level.getBlockState(doorPos(door, w0 - 1, f + 1, leaves)).is(PalatineContent.CARVED), "The wicket should stand in a lit frame");
        });
        context.takeScreenshot("palatine-door-wicket");

        var gallery = door.gallery();
        int far = door.into() < 0 ? gallery.across1(door.axis()) - DOOR_FAR_WALL : gallery.across0(door.axis()) + DOOR_FAR_WALL;
        double distance = Math.abs(far - door.leaves());
        double axisU = door.middle();
        double standX = door.x(0, far) + 0.5;
        double standZ = door.z(0, far) + 0.5;
        double lookX = door.x(0, door.leaves()) + 0.5;
        double lookZ = door.z(0, door.leaves()) + 0.5;
        if (door.axis() == PalatineVolumes.X)
        {
            standX = axisU;
            lookX = axisU;
        }
        else
        {
            standZ = axisU;
            lookZ = axisU;
        }
        double[] below = { standX, door.floor(), standZ };
        look(context, server, below, lookX, door.floor() + 1.62 + distance * DOOR_LOOK_UP, lookZ, "palatine-door-up");

        int[] fov = new int[1];
        context.runOnClient(minecraft ->
        {
            fov[0] = minecraft.options.fov().get();
            minecraft.options.fov().set(DOOR_FOV);
        });
        try
        {
            double[] across = { standX, door.floor() + DOOR_EYE - 1.62, standZ };
            look(context, server, across, lookX, door.floor() + DOOR_EYE, lookZ, "palatine-door-whole");
            server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            double crown = door.floor() + SealedDoor.HEIGHT + DOOR_CROWN;
            double[] level = { standX, crown - 1.62, standZ };
            look(context, server, level, lookX, crown, lookZ, "palatine-door-crown-lit");
            server.runCommand("effect clear @a");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.fov().set(fov[0]));
        }
        System.out.printf("Palatine sealed door at %d %d %d%n", door.x(door.middle(), door.face()), door.floor(), door.z(door.middle(), door.face()));
    }

    private static BlockPos doorPos(SealedDoor door, int u, int y, int v)
    {
        return new BlockPos(door.x(u, v), y, door.z(u, v));
    }

    /**
     * Whether the conduit tube nearest the camera holds a drop's head between these heights from the eyes, or, not by the head, any of its light
     * there.
     */
    private static boolean conduitLight(Minecraft minecraft, double from, double to, boolean head)
    {
        var camera = minecraft.player.getEyePosition();
        ConduitLight.Tube nearest = null;
        for (var tube : ConduitLight.tubesNear(PalatineHorizon.key(), camera.x, camera.z, 48))
        {
            if (nearest == null || Math.hypot(tube.x() - camera.x, tube.z() - camera.z) < Math.hypot(nearest.x() - camera.x, nearest.z() - camera.z))
                nearest = tube;
        }
        if (nearest == null)
            return false;
        for (double drop : ConduitLight.heads(nearest, PalatineBreath.seconds(minecraft.level.getGameTime(), 0)))
        {
            double low = drop - camera.y + (head ? 0 : -ConduitLight.LEAD);
            double high = drop - camera.y + (head ? 0 : ConduitLight.TAIL);
            if (high >= from && low <= to)
                return true;
        }
        return false;
    }

    /** The way the player faces, as a step along one axis. */
    private static int[] facingStep(MinecraftServer minecraft)
    {
        var facing = player(minecraft).getDirection();
        return new int[] { facing.getStepX(), facing.getStepZ() };
    }

    /**
     * Down a processional: along it both ways, in the dark and with night vision; before a colossus, which stands where the plan says, looking up it
     * from its feet; and from a balcony toward the Seat.
     */
    private static void processional(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var processional = arrive(context, world, server, PalatineVolumes.Kind.PROCESSIONAL);
        var feet = feet(server);
        double eye = feet[1] + 1.62;
        double[] way = along(processional, feet);
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, feet, feet[0] + way[0] * 300, eye + 8, feet[2] + way[1] * 300, "palatine-processional-along" + suffix);
            look(context, server, feet, feet[0] - way[0] * 300, eye + 8, feet[2] - way[1] * 300, "palatine-processional-back" + suffix);
        }
        server.runCommand("effect clear @a");

        server.runCommand("execute as @a run voidheart palatine colossus");
        context.waitTicks(20);
        waitForLand(context, world);
        var colossus = feet(server);
        int[] step = server.computeOnServer(PalatineClientTest::facingStep);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = player.level();
            var pos = player.blockPosition();
            int solid = -1;
            for (int ahead = 1; ahead <= 24 && solid < 0; ahead++)
            {
                if (!level.getBlockState(pos.offset(step[0] * ahead, 1, step[1] * ahead)).isAir())
                    solid = ahead;
            }
            expect(solid > 0, "A colossus should stand before " + pos.toShortString());
            for (int up = 0; up < 40; up += 8)
            {
                var block = pos.offset(step[0] * solid, up, step[1] * solid);
                var material = PalatinePlans.materialAt(Palatine.key(level.getSeed()), block.getX(), block.getY(), block.getZ());
                expect(level.getBlockState(block).isAir() == (material == PalatineMaterial.AIR),
                        "The colossus should stand as the plan lays it at " + block.toShortString() + ", " + material + " there");
            }
        });
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            double cx = colossus[0] + step[0] * 6;
            double cz = colossus[2] + step[1] * 6;
            look(context, server, colossus, cx, colossus[1] + 30, cz, "palatine-colossus-up" + suffix);
            double[] back = { colossus[0] - step[0] * 18, colossus[1], colossus[2] - step[1] * 18 };
            look(context, server, back, cx, colossus[1] + 40, cz, "palatine-colossus-whole" + suffix);
        }
        server.runCommand("effect clear @a");

        server.runCommand("execute as @a run voidheart palatine balcony");
        context.waitTicks(20);
        waitForLand(context, world);
        var balcony = feet(server);
        int[] toSeat = server.computeOnServer(PalatineClientTest::facingStep);
        look(context, server, balcony, balcony[0] + toSeat[0] * 300, balcony[1] + 1.62 - 20, balcony[2] + toSeat[1] * 300, "palatine-balcony-dark");
        server.runCommand("effect give @a minecraft:night_vision 600 0 true");
        look(context, server, balcony, balcony[0] + toSeat[0] * 300, balcony[1] + 1.62 - 20, balcony[2] + toSeat[1] * 300, "palatine-balcony-lit");
        server.runCommand("effect clear @a");
    }

    /** On a reliquary's dais: its plinth, case and socket stand as the plan lays them; seen from the dais and from the foot of its steps. */
    private static void reliquary(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine reliquary");
        context.waitTicks(20);
        waitForLand(context, world);
        var dais = feet(server);
        int[] step = server.computeOnServer(PalatineClientTest::facingStep);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = player.level();
            var pos = player.blockPosition();
            expect(level.getBlockState(pos.offset(step[0] * 2, 0, step[1] * 2)).is(PalatineContent.METAL), "The reliquary's plinth should stand two ahead of " + pos.toShortString());
            expect(level.getBlockState(pos.offset(step[0] * 3, 1, step[1] * 3)).is(PalatineContent.GLASS), "Its case should stand on the plinth");
            int niche = Reliquary.DAIS + Reliquary.NICHE_DEEP;
            expect(level.getBlockState(pos.offset(step[0] * niche, 4, step[1] * niche)).is(PalatineContent.SOCKET), "Its socket should be set in the niche's back");
        });
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            double cx = dais[0] + step[0] * 3;
            double cz = dais[2] + step[1] * 3;
            look(context, server, dais, cx, dais[1] + 1.2, cz, "palatine-reliquary-case" + suffix);
            double[] foot = { dais[0] - step[0] * 12, dais[1] - Reliquary.STEPS, dais[2] - step[1] * 12 };
            look(context, server, foot, cx, dais[1] + 3, cz, "palatine-reliquary-steps" + suffix);
        }
        server.runCommand("effect clear @a");
    }

    /** On a kneeling place's socket: five cushions kneel round it, and the finned pier stands beyond them; seen from the socket and from outside the ring. */
    private static void kneeling(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine kneeling");
        context.waitTicks(20);
        long key = server.computeOnServer(minecraft -> Palatine.key(VoidPalatine.level(minecraft).getSeed()));
        System.out.println("Palatine key: " + key);
        waitForLand(context, world);
        var socket = feet(server);
        int cushions = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = player.level();
            var pos = player.blockPosition();
            expect(level.getBlockState(pos.below()).is(PalatineContent.SOCKET), "A socket should be set in the floor under " + pos.toShortString());
            int found = 0;
            for (int dx = -5; dx <= 5; dx++)
            {
                for (int dz = -5; dz <= 5; dz++)
                {
                    if (level.getBlockState(pos.offset(dx, 0, dz)).is(PalatineContent.METAL))
                        found++;
                }
            }
            return found;
        });
        expect(cushions == 5, "Five cushions should kneel round the socket, found " + cushions);
        var pier = nearest(server, socket, 8, 18, PalatineContent.LIGHT);
        expect(pier != null, "A finned pier should stand near the kneeling place at " + socket[0] + " " + socket[2]);
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, socket, pier[0], socket[1] + 6, pier[2], "palatine-kneeling-pier" + suffix);
            double[] outside = { socket[0] + (socket[0] - pier[0]) * 0.8, socket[1], socket[2] + (socket[2] - pier[2]) * 0.8 };
            look(context, server, outside, socket[0], socket[1], socket[2], "palatine-kneeling-ring" + suffix);
        }
        server.runCommand("effect clear @a");
    }

    /**
     * The threshold a newcomer lands on: entering stands them on a dais facing the Seat over the road; from its mouth, out on the road and looking back,
     * in the dark as they come and with night vision.
     */
    private static void threshold(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        waitForLand(context, world);
        var dais = feet(server);
        System.out.println("Threshold at " + dais[0] + " " + dais[1] + " " + dais[2]);
        int[] step = server.computeOnServer(PalatineClientTest::facingStep);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            long key = Palatine.key(VoidPalatine.level(minecraft).getSeed());
            double bearing = net.voxelindustry.voidheart.common.world.palatine.PalatineSeat.bearing(key);
            expect(step[0] == (int) Math.round(Math.sin(bearing)) && step[1] == -(int) Math.round(Math.cos(bearing)), "A newcomer should face the Seat");
            expect(player.level().getBlockState(player.blockPosition().below()).is(PalatineContent.STONE), "A newcomer should stand on the dais's stone, on "
                    + player.level().getBlockState(player.blockPosition().below()));
        });
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, dais, dais[0] + step[0] * 100, dais[1] + 16, dais[2] + step[1] * 100, "palatine-threshold-arrival" + suffix);
            double[] mouth = { dais[0] + step[0] * 73, dais[1] - 24, dais[2] + step[1] * 73 };
            look(context, server, mouth, dais[0], dais[1] + 8, dais[2], "palatine-threshold-dais" + suffix);
            double[] road = { dais[0] + step[0] * 153 + step[1] * 8, dais[1] - 24, dais[2] + step[1] * 153 + step[0] * 8 };
            look(context, server, road, road[0] + step[0] * 100, road[1] + 22, road[2] + step[1] * 100, "palatine-threshold-road" + suffix);
            look(context, server, road, dais[0], dais[1] + 20, dais[2], "palatine-threshold-mouth" + suffix);
        }
        server.runCommand("effect clear @a");
    }

    /**
     * A narrow way: its far door, a false door from the hall that stays shut for whoever stands before it there; opening from inside for whoever comes
     * to it along the way and shutting once they have gone; the way seen from behind its wicket; and the wicket, shut to whoever stands before it in
     * the gallery with nothing, opening once they carry a warp shard.
     */
    private static void narrowWays(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("clear @a");
        server.runCommand("execute as @a run voidheart palatine way out");
        context.waitTicks(20);
        waitForLand(context, world);
        var hall = feet(server);
        var door = leafNear(server, hall, false);
        expect(door != null, "A far door should stand before " + hall[0] + " " + hall[1] + " " + hall[2]);
        context.waitTicks(20);
        expect(!leafOpen(server, door), "The far door should stay shut to whoever stands before it in the hall");
        server.runCommand("effect give @a minecraft:night_vision 600 0 true");
        look(context, server, new double[] { door[0] + 0.5 - door[3] * 4, door[1], door[2] + 0.5 - door[4] * 4 }, door[0] + 0.5, door[1] + 1.5, door[2] + 0.5,
                "palatine-way-false-door");
        // From inside, along the way
        double[] within = { door[0] + 0.5 + door[3] * 2, door[1], door[2] + 0.5 + door[4] * 2 };
        aimInHalls(context, server, within, door[0] + 0.5 - door[3] * 6, door[1] + 1.5, door[2] + 0.5 - door[4] * 6);
        waitForLeaf(context, server, door, true, 60, "The far door should open for whoever comes to it along the way");
        context.waitTicks(4);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.takeScreenshot("palatine-way-door-open");
        aimInHalls(context, server, new double[] { door[0] + 0.5 - door[3] * 8, door[1], door[2] + 0.5 - door[4] * 8 }, door[0] + 0.5, door[1] + 1.5, door[2] + 0.5);
        waitForLeaf(context, server, door, false, 80, "The far door should shut once nobody is near it");

        server.runCommand("execute as @a run voidheart palatine way");
        context.waitTicks(20);
        waitForLand(context, world);
        var inside = feet(server);
        context.takeScreenshot("palatine-way-inside");
        var wicket = leafNear(server, inside, true);
        expect(wicket != null, "A wicket's leaf should stand behind " + inside[0] + " " + inside[1] + " " + inside[2]);
        // It opened for whoever stood behind it; out in the gallery, away from it, it shuts
        double[] away = { wicket[0] + 0.5 - wicket[3] * 10, wicket[1], wicket[2] + 0.5 - wicket[4] * 10 };
        aimInHalls(context, server, away, wicket[0] + 0.5, wicket[1] + 1, wicket[2] + 0.5);
        waitForLeaf(context, server, wicket, false, 80, "The wicket should shut once nobody is near it");
        double[] gallery = { wicket[0] + 0.5 - wicket[3] * 3, wicket[1], wicket[2] + 0.5 - wicket[4] * 3 };
        aimInHalls(context, server, gallery, wicket[0] + 0.5, wicket[1] + 1, wicket[2] + 0.5);
        context.waitTicks(30);
        expect(!leafOpen(server, wicket), "The wicket should stay shut to whoever stands before it with nothing");
        context.takeScreenshot("palatine-way-wicket-shut");
        server.runCommand("give @a voidheart:warp_shard");
        waitForLeaf(context, server, wicket, true, 60, "The wicket should open for whoever carries a warp shard");
        context.waitTicks(4);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.takeScreenshot("palatine-way-wicket-open");
        server.runCommand("clear @a");
        server.runCommand("effect clear @a");
    }

    /** The lowest block of the nearest narrow way's leaf round a place, a wicket's or a far door's: x, y, z and the step toward its inner side. */
    private static int @org.jspecify.annotations.Nullable [] leafNear(TestServerContext server, double[] feet, boolean wicket)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            int[] best = null;
            double bestDistance = Double.MAX_VALUE;
            var origin = BlockPos.containing(feet[0], feet[1], feet[2]);
            for (var at : BlockPos.betweenClosed(origin.offset(-6, -1, -6), origin.offset(6, 4, 6)))
            {
                var state = level.getBlockState(at);
                if (!state.is(PalatineContent.LEAF) || state.getValue(PalatineLeafBlock.WICKET) != wicket || level.getBlockState(at.below()).is(PalatineContent.LEAF))
                    continue;
                double distance = at.distToCenterSqr(feet[0], feet[1], feet[2]);
                if (distance < bestDistance)
                {
                    bestDistance = distance;
                    var facing = state.getValue(PalatineLeafBlock.FACING);
                    best = new int[] { at.getX(), at.getY(), at.getZ(), facing.getStepX(), facing.getStepZ() };
                }
            }
            return best;
        });
    }

    private static void waitForLeaf(ClientGameTestContext context, TestServerContext server, int[] leaf, boolean open, int ticks, String said)
    {
        for (int tick = 0; tick < ticks && leafOpen(server, leaf) != open; tick++)
            context.waitTick();
        expect(leafOpen(server, leaf) == open, said);
    }

    private static boolean leafOpen(TestServerContext server, int[] leaf)
    {
        return server.computeOnServer(minecraft ->
        {
            var state = VoidPalatine.level(minecraft).getBlockState(new BlockPos(leaf[0], leaf[1], leaf[2]));
            return state.is(PalatineContent.LEAF) && state.getValue(PalatineLeafBlock.OPEN);
        });
    }

    /** From a tier of the nearest fallen shard's well: the crystal stands in the world as the plan lays it, seen across the well, up toward its tip and, from the tier's edge, down it. */
    private static void fallenShard(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine shard");
        context.waitTicks(20);
        waitForLand(context, world);
        var tier = feet(server);
        int[] step = server.computeOnServer(PalatineClientTest::facingStep);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = player.level();
            var pos = player.blockPosition();
            long key = Palatine.key(level.getSeed());
            int inPlan = 0;
            int apart = 0;
            BlockPos first = null;
            for (int ahead = 4; ahead <= 120; ahead += 2)
            {
                for (int up = -100; up <= 100; up += 2)
                {
                    for (int side = -24; side <= 24; side += 2)
                    {
                        var at = pos.offset(step[0] * ahead + step[1] * side, up, step[1] * ahead + step[0] * side);
                        boolean planned = PalatinePlans.materialAt(key, at.getX(), at.getY(), at.getZ()) == PalatineMaterial.SHARD;
                        if (planned)
                            inPlan++;
                        if (planned == level.getBlockState(at).is(PalatineContent.SHARD))
                            continue;
                        apart++;
                        if (first == null)
                            first = at;
                    }
                }
            }
            System.out.printf("Palatine shard before %s facing %d %d: %d sampled blocks of crystal in the plan, %d otherwise in the world, first %s%n", pos.toShortString(),
                    step[0], step[1], inPlan, apart, first == null ? "none" : first.toShortString() + " " + level.getBlockState(first));
            expect(inPlan > 0 && apart == 0, "A fallen shard's crystal should stand across the well from " + pos.toShortString() + " as the plan lays it");
        });
        double eye = tier[1] + 1.62;
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, tier, tier[0] + step[0] * 60, eye, tier[2] + step[1] * 60, "palatine-shard-across" + suffix);
            look(context, server, tier, tier[0] + step[0] * 40, eye + 50, tier[2] + step[1] * 40, "palatine-shard-up" + suffix);
            double[] edge = { tier[0] + step[0] * (6), tier[1], tier[2] + step[1] * (6) };
            look(context, server, edge, edge[0] + step[0] * 30, eye - 60, edge[2] + step[1] * 30, "palatine-shard-down" + suffix);
        }
        shardDrifts(context, server, tier, step);
        server.runCommand("effect clear @a");
        shardFlares(context, server, tier, step);
    }

    /** The fragments held round the shard are drawn, no blocks of the world, and have moved on ten seconds later. */
    private static void shardDrifts(ClientGameTestContext context, TestServerContext server, double[] tier, int[] step)
    {
        aimInHalls(context, server, tier, tier[0] + step[0] * 60, tier[1] + 1.62, tier[2] + step[1] * 60);
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The fragments round the shard should be drawn", minecraft -> ShardDriftRender.drawn() > 0);
        int held = context.computeOnClient(minecraft -> PalatineFlaresClient.drifts().getFirst().fragments().size());
        System.out.printf("Palatine shard: %d fragments held round it, %d drawn%n", held, context.computeOnClient(minecraft -> ShardDriftRender.drawn()));
        var fragment = context.computeOnClient(minecraft ->
        {
            double seconds = PalatineBreath.seconds(minecraft.level.getGameTime(), 0);
            var eye = minecraft.gameRenderer.mainCamera().position();
            return PalatineFlaresClient.drifts().getFirst().fragments().stream()
                    .min(Comparator.comparingDouble(f -> eye.distanceToSqr(f.at(seconds)[0], f.at(seconds)[1], f.at(seconds)[2]))).orElseThrow();
        });
        double[] first = context.computeOnClient(minecraft -> fragment.at(PalatineBreath.seconds(minecraft.level.getGameTime(), 0)));
        // From the tier, held on the nearest one
        aimInHalls(context, server, tier, first[0], first[1], first[2]);
        context.waitTicks(4);
        context.takeScreenshot("palatine-shard-fragment-0");
        context.waitTicks(200);
        context.takeScreenshot("palatine-shard-fragment-1");
        double[] then = context.computeOnClient(minecraft -> fragment.at(PalatineBreath.seconds(minecraft.level.getGameTime(), 0)));
        double moved = Math.sqrt(Math.pow(then[0] - first[0], 2) + Math.pow(then[1] - first[1], 2) + Math.pow(then[2] - first[2], 2));
        System.out.printf("Palatine shard's nearest fragment, of %s, moved %.2f blocks in ten seconds%n", fragment.material(), moved);
        expect(moved > 0.2, "The fragments should go round the shard, the nearest moved " + moved);
    }

    /** With no wave of the breath near, a flare out of the shard lights the lines round it, and between two flares they lie still. */
    private static void shardFlares(ClientGameTestContext context, TestServerContext server, double[] tier, int[] step)
    {
        double[] back = { tier[0], tier[1], tier[2] };
        aimInHalls(context, server, back, tier[0] - step[0] * 40 + step[1] * 60, tier[1] + 20, tier[2] - step[1] * 40 + step[0] * 60);
        holdBreath(context, server, 0.5);
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The lines round the shard should lie still between two flares", minecraft -> flareHere(minecraft) < 0.05);
        context.takeScreenshot("palatine-shard-flare-still");
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The shard should flare", minecraft -> flareHere(minecraft) > 0.8);
        context.takeScreenshot("palatine-shard-flare");
        expect(context.computeOnClient(minecraft -> BreathPass.ran() && BreathPass.flaring()), "A flare out of the shard should be drawn on the land with no wave near");
        // Then with the land cut so short that the well's far walls are the horizon's, across the well at the crystal
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(FLARE_VIEW_CHUNKS);
            minecraft.options.broadcastOptions();
        });
        aimInHalls(context, server, tier, tier[0] + step[0] * 60, tier[1] + 20, tier[2] + step[1] * 60);
        context.waitTicks(40);
        context.waitFor(minecraft -> PalatineHorizon.stats().building() == 0, HORIZON_TIMEOUT_TICKS);
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The horizon round the shard should lie still between two flares", minecraft -> flareHere(minecraft) < 0.05);
        context.takeScreenshot("palatine-shard-flare-horizon-still");
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The shard should flare over the horizon", minecraft -> flareHere(minecraft) > 0.8);
        context.takeScreenshot("palatine-shard-flare-horizon");
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(VIEW_CHUNKS);
            minecraft.options.broadcastOptions();
        });
        server.runCommand("voidheart palatine breath free");
    }

    private static double flareAt(Minecraft minecraft, PalatineFlares.Source source, double distance)
    {
        return source.fronts(PalatineBreath.seconds(minecraft.level.getGameTime(), 0)).glow(distance);
    }

    /** How bright the flares are where the camera stands. */
    private static double flareHere(Minecraft minecraft)
    {
        var eye = minecraft.gameRenderer.mainCamera().position();
        double brightest = 0;
        for (var flare : PalatineFlaresClient.now(eye.x, eye.y, eye.z, 0))
            brightest = Math.max(brightest, flare.fronts().glow(Math.sqrt(flare.x() * flare.x() + flare.y() * flare.y() + flare.z() * flare.z())));
        return brightest;
    }

    /**
     * From a tier of the nearest confluence's well: its glass, core and rings stand in the world as the plan lays them, seen across the well at the
     * bulb, the glass's middle taken as where it hangs.
     */
    private static void confluence(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine confluence");
        context.waitTicks(20);
        waitForLand(context, world);
        var tier = feet(server);
        int[] step = server.computeOnServer(PalatineClientTest::facingStep);
        double[] bulb = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = player.level();
            var pos = player.blockPosition();
            long key = Palatine.key(level.getSeed());
            int inWorld = 0;
            int inPlan = 0;
            int glass = 0;
            double sumX = 0;
            double sumY = 0;
            double sumZ = 0;
            for (int ahead = 4; ahead <= 120; ahead += 3)
            {
                for (int up = -240; up <= 200; up += 3)
                {
                    for (int side = -36; side <= 36; side += 3)
                    {
                        var at = pos.offset(step[0] * ahead + step[1] * side, up, step[1] * ahead + step[0] * side);
                        if (!level.isInsideBuildHeight(at.getY()) || !level.isLoaded(at))
                            continue;
                        var planned = PalatinePlans.materialAt(key, at.getX(), at.getY(), at.getZ());
                        if (planned != PalatineMaterial.CONDUIT && planned != PalatineMaterial.METAL)
                            continue;
                        inPlan++;
                        var state = level.getBlockState(at);
                        if (state.is(planned == PalatineMaterial.CONDUIT ? PalatineContent.CONDUIT : PalatineContent.METAL))
                            inWorld++;
                        if (planned == PalatineMaterial.CONDUIT)
                        {
                            glass++;
                            sumX += at.getX();
                            sumY += at.getY();
                            sumZ += at.getZ();
                        }
                    }
                }
            }
            System.out.printf("Palatine confluence before %s facing %d %d: %d sampled blocks of glass and metal in the world, %d in the plan%n", pos.toShortString(),
                    step[0], step[1], inWorld, inPlan);
            expect(inPlan > 0 && inWorld == inPlan, "A confluence should hang across the well from " + pos.toShortString() + " as the plan lays it");
            return new double[] { sumX / glass, sumY / glass, sumZ / glass };
        });
        int[] middle = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return VoidPalatine.confluenceNear(Palatine.key(player.level().getSeed()), player.getBlockX(), player.getBlockZ());
        });
        expect(middle != null, "A confluence should lie near " + tier[0] + " " + tier[2]);
        System.out.printf("Palatine confluence's glass centred near %.0f %.0f %.0f, its bulb's middle %d %d %d, radius %d%n", bulb[0], bulb[1], bulb[2], middle[0],
                middle[1], middle[2], middle[3]);
        // From the tier, then level with the bulb from over the tier's edge
        double[] beside = { tier[0], middle[1] - 1.62, tier[2] };
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, tier, middle[0] + 0.5, middle[1], middle[2] + 0.5, "palatine-confluence" + suffix);
            look(context, server, beside, middle[0] + 0.5, middle[1], middle[2] + 0.5, "palatine-confluence-level" + suffix);
            if (!lit)
                confluenceBeats(context, server, beside, middle);
        }
        server.runCommand("effect clear @a");
    }

    private static void holdBreath(ClientGameTestContext context, TestServerContext server, double phase)
    {
        server.runCommand(String.format(java.util.Locale.ROOT, "voidheart palatine breath %.4f", phase * 100));
        context.waitTicks(2);
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(17);
        var ambience = VoidHeartSounds.PALATINE;
        for (var event : List.of(ambience.loop(), ambience.mood(), ambience.additions(), VoidHeartSounds.PALATINE_BREATH, VoidHeartSounds.PALATINE_SOCKET_KINDLE,
                VoidHeartSounds.PALATINE_LAMP_KINDLE, VoidHeartSounds.PALATINE_CONFLUENCE_BEAT))
        {
            var events = minecraft.getSoundManager().getSoundEvent(event.location());
            if (events == null)
                throw new AssertionError("The client does not know the sound " + event.location());
            var files = new HashSet<Identifier>();
            for (int draw = 0; draw < SOUND_DRAWS; draw++)
                files.add(events.getSound(random).getPath());
            for (var file : files)
            {
                if (minecraft.getResourceManager().getResource(file).isEmpty())
                    throw new AssertionError(event.location() + " picks the missing file " + file);
            }
        }
    }

    /**
     * Hovering in the air between the halls, at a short view distance so the far cells fill most of the view: out
     * along the void, across it, down into the abyss, up, and toward the Seat, then the cost of drawing them.
     */
    private static void horizon(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var lookout = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            long key = Palatine.key(VoidPalatine.level(minecraft).getSeed());
            var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
            for (int offset = 24; offset <= Palatine.PITCH; offset += 8)
            {
                int x = node.centreX() + offset;
                int z = node.centreZ() + offset;
                for (int y = 120; y < Palatine.MAX_Y - LOOKOUT_ROOM; y += 4)
                {
                    if (clearAround(key, x, y, z, LOOKOUT_ROOM))
                        return new double[] { x + 0.5, y, z + 0.5, PalatineSeat.bearing(key) };
                }
            }
            throw new AssertionError("The halls round " + node + " should have room in the air for a lookout");
        });
        double[] feet = { lookout[0], lookout[1], lookout[2] };
        double bearing = lookout[3];
        double eye = feet[1] + 1.62;
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(HORIZON_VIEW_CHUNKS);
            minecraft.options.broadcastOptions();
        });
        aimInHalls(context, server, feet, feet[0] + 100, eye, feet[2]);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitFor(minecraft ->
        {
            var stats = PalatineHorizon.stats();
            return stats.known() && stats.building() == 0 && stats.cells() >= HORIZON_CELLS;
        }, HORIZON_TIMEOUT_TICKS);
        context.waitTicks(5);

        look(context, server, feet, feet[0] + 1000, eye, feet[2], "palatine-horizon-along");
        context.runOnClient(minecraft -> PalatineHorizon.hide(true));
        context.waitTicks(2);
        context.takeScreenshot("palatine-horizon-along-hidden");
        context.runOnClient(minecraft -> PalatineHorizon.hide(false));
        context.waitTicks(2);
        var stats = context.computeOnClient(minecraft -> PalatineHorizon.stats());
        System.out.printf("Palatine horizon: %d cells held, %d drawn with %d quads looking along the void%n", stats.cells(), stats.drawnCells(), stats.drawnQuads());
        nightVisionHaze(context, server);
        double sweptShown = sweepMillis(context);
        context.runOnClient(minecraft -> PalatineHorizon.hide(true));
        double sweptHidden = sweepMillis(context);
        context.runOnClient(minecraft -> PalatineHorizon.hide(false));
        System.out.printf("Palatine horizon sweep: %.1f ms a frame shown, %.1f hidden%n", sweptShown, sweptHidden);
        aimInHalls(context, server, feet, feet[0] + 1000, eye, feet[2]);
        expect(stats.drawnCells() > 20, "Looking along the void should draw far cells, drew " + stats.drawnCells());
        // Along whichever axis the waves of the breath run most, one held so far out, the light it has passed on the way still swelling; then held
        // between two waves
        double[] travel = server.computeOnServer(minecraft -> PalatineBreath.travel(Palatine.key(VoidPalatine.level(minecraft).getSeed())));
        boolean onX = Math.abs(travel[0]) >= Math.abs(travel[1]);
        double wayX = onX ? Math.signum(travel[0]) : 0;
        double wayZ = onX ? 0 : Math.signum(travel[1]);
        holdBreath(context, server, BREATH_ON_HORIZON * (wayX * travel[0] + wayZ * travel[1]) / PalatineBreath.WAVELENGTH);
        look(context, server, feet, feet[0] + wayX * 1000, eye, feet[2] + wayZ * 1000, "palatine-breath-horizon");
        holdBreath(context, server, 0.5);
        look(context, server, feet, feet[0] + wayX * 1000, eye, feet[2] + wayZ * 1000, "palatine-breath-horizon-still");
        // Still between two waves, toward the nearest confluence or fallen shard: its lines as a flare runs out of it, and before
        waitForClient(context, SOURCES_TIMEOUT_TICKS, "What flares round the lookout should be worked out", minecraft -> !PalatineFlaresClient.sources().isEmpty());
        var flaring = context.computeOnClient(minecraft -> PalatineFlaresClient.sources().stream()
                .min(Comparator.comparingDouble(source -> Math.pow(source.x() - feet[0], 2) + Math.pow(source.y() - eye, 2) + Math.pow(source.z() - feet[2], 2))).orElseThrow());
        System.out.printf("Palatine horizon: %d sources of flares held, the nearest %.0f blocks off%n", context.computeOnClient(minecraft -> PalatineFlaresClient.sources().size()),
                Math.sqrt(Math.pow(flaring.x() - feet[0], 2) + Math.pow(flaring.y() - eye, 2) + Math.pow(flaring.z() - feet[2], 2)));
        aimInHalls(context, server, feet, flaring.x(), flaring.y(), flaring.z());
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The nearest should lie still between two flares", minecraft -> flareAt(minecraft, flaring, 60) < 0.02);
        context.takeScreenshot("palatine-flare-horizon-still");
        waitForClient(context, CONFLUENCE_TIMEOUT_TICKS, "The nearest should flare", minecraft -> flareAt(minecraft, flaring, 60) > 0.6);
        context.takeScreenshot("palatine-flare-horizon");
        server.runCommand("voidheart palatine breath free");
        look(context, server, feet, feet[0] + 1000, eye, feet[2] + 1000, "palatine-horizon-across");
        // The same with the halls held still, a hair further round each time, so the lit lines on far walls can be held to how steady they stay as the
        // camera turns
        server.runCommand("tick freeze");
        context.waitTicks(2);
        for (int step = 0; step < LINES_SWEEP; step++)
        {
            context.takeScreenshot("palatine-lines-sweep-" + step);
            context.runOnClient(minecraft -> minecraft.player.setYRot(minecraft.player.getYRot() + LINES_TURN));
            context.waitTicks(2);
        }
        server.runCommand("tick unfreeze");
        look(context, server, feet, feet[0] + 600, eye - 700, feet[2] + 200, "palatine-horizon-down");
        context.runOnClient(minecraft -> PalatineHorizon.hide(true));
        context.waitTicks(2);
        context.takeScreenshot("palatine-horizon-down-hidden");
        context.runOnClient(minecraft -> PalatineHorizon.hide(false));
        context.waitTicks(2);
        look(context, server, feet, feet[0] + 600, eye + 500, feet[2] + 200, "palatine-horizon-up");
        double aheadX = Math.sin(bearing);
        double aheadZ = -Math.cos(bearing);
        // Toward the Seat from a few places across its bearing, since a near pier may stand right before it
        int shot = 0;
        for (int across : new int[] { 0, 32, -32, 64, -64 })
        {
            double x = feet[0] - aheadZ * across;
            double z = feet[2] + aheadX * across;
            boolean clear = server.computeOnServer(minecraft -> clearAround(Palatine.key(VoidPalatine.level(minecraft).getSeed()), (int) Math.floor(x), (int) feet[1], (int) Math.floor(z), 3));
            if (!clear)
                continue;
            double[] spot = { x, feet[1], z };
            look(context, server, spot, x + aheadX * 1000, eye + 60, z + aheadZ * 1000, "palatine-horizon-seat-" + shot);
            context.runOnClient(minecraft -> PalatineHorizon.hideCells(true));
            context.waitTicks(2);
            context.takeScreenshot("palatine-horizon-seat-alone-" + shot);
            context.runOnClient(minecraft -> PalatineHorizon.hideCells(false));
            context.waitTicks(2);
            if (++shot == 2)
                break;
        }
        int fps = context.computeOnClient(minecraft -> minecraft.getFps());
        System.out.printf("Palatine horizon performance: %d fps at %d view chunks%n", fps, HORIZON_VIEW_CHUNKS);

        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(VIEW_CHUNKS);
            minecraft.options.broadcastOptions();
        });
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitFor(minecraft -> PalatineHorizon.stats().building() == 0, HORIZON_TIMEOUT_TICKS);
        look(context, server, feet, feet[0] + 1000, eye, feet[2] + 1000, "palatine-horizon-across-far");
        fps = context.computeOnClient(minecraft -> minecraft.getFps());
        System.out.printf("Palatine horizon performance: %d fps at %d view chunks%n", fps, VIEW_CHUNKS);
    }

    /** Night vision lights the land's stone, but the haze it and the horizon fade into stays as dark as without it. */
    private static void nightVisionHaze(ClientGameTestContext context, TestServerContext server)
    {
        float before = strongestHaze(context);
        server.runCommand("effect give @a minecraft:night_vision 600 0 true");
        waitForClient(context, 100, "Night vision should reach the player", minecraft -> minecraft.player.hasEffect(MobEffects.NIGHT_VISION));
        context.waitTicks(2);
        context.takeScreenshot("palatine-horizon-along-night-vision");
        float after = strongestHaze(context);
        server.runCommand("effect clear @a");
        waitForClient(context, 100, "Night vision should wear off", minecraft -> !minecraft.player.hasEffect(MobEffects.NIGHT_VISION));
        context.waitTicks(2);
        System.out.printf("Palatine haze: strongest at %.3f, %.3f under night vision%n", before, after);
        expect(after <= before + 0.01F, "Night vision should leave the halls' haze dark, its strongest part went from " + before + " to " + after);
    }

    private static float strongestHaze(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft ->
        {
            var haze = minecraft.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData.color;
            return Math.max(haze.x, Math.max(haze.y, haze.z));
        });
    }

    /** Degrees the camera turns between the captures that judge how steady far lit lines stay. */
    private static final float LINES_TURN = 0.15F;
    private static final int LINES_SWEEP = 6;

    /** Frames over which the camera is swept once round, level, while the horizon's cost is timed. */
    private static final int SWEEP_FRAMES = 60;

    /** The wall time of a frame while the camera turns once round, level: the virtual clock runs as fast as the frames are drawn. */
    private static double sweepMillis(ClientGameTestContext context)
    {
        long start = System.nanoTime();
        for (int frame = 0; frame < SWEEP_FRAMES; frame++)
        {
            float yaw = frame * 360F / SWEEP_FRAMES;
            context.runOnClient(minecraft ->
            {
                minecraft.player.setYRot(yaw);
                minecraft.player.setXRot(0);
            });
            context.waitTicks(1);
        }
        return (System.nanoTime() - start) / 1e6 / SWEEP_FRAMES;
    }

    private static boolean clearAround(long key, int x, int y, int z, int room)
    {
        for (int dy = -1; dy <= room; dy++)
        {
            for (int dx = -room; dx <= room; dx++)
            {
                for (int dz = -room; dz <= room; dz++)
                {
                    if (!PalatinePlans.materialAt(key, x + dx, y + dy, z + dz).isAir())
                        return false;
                }
            }
        }
        return true;
    }

    /** Every block of the chunk the player stands in is what the cell's plan paints there with what a machines' site stands over it. */
    private static void checkChunkMatchesThePlan(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var level = (ServerLevel) player.level();
        long key = Palatine.key(level.getSeed());
        int minX = player.getBlockX() & ~15;
        int minZ = player.getBlockZ() & ~15;
        // Laid as the chunk is written: the machines over the stone, and their light only where nothing stands
        var wrecks = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var site : PalatinePlans.get(key, NodePos.containing(minX, minZ)).sites)
        {
            net.voxelindustry.voidheart.common.world.palatine.WreckBlocks.each(site, wrecks::put);
            net.voxelindustry.voidheart.common.world.palatine.WreckBlocks.glowIn(key, site, minX >> 4, minZ >> 4, (pos, light) ->
            {
                if (PalatinePlans.materialAt(key, pos.getX(), pos.getY(), pos.getZ()).isAir())
                    wrecks.putIfAbsent(pos, light);
            });
        }
        int checked = 0;
        for (int y = level.getMinY(); y <= level.getMaxY(); y++)
        {
            for (int z = minZ; z < minZ + 16; z++)
            {
                for (int x = minX; x < minX + 16; x++)
                {
                    var stands = wrecks.get(new BlockPos(x, y, z));
                    var expected = stands != null ? stands
                            : PalatineBlocks.state(PalatinePlans.materialAt(key, x, y, z), x, y, z, (nx, ny, nz) -> PalatinePlans.materialAt(key, nx, ny, nz));
                    var actual = level.getBlockState(new BlockPos(x, y, z));
                    if (actual != expected)
                        throw new AssertionError("At " + x + " " + y + " " + z + " the halls hold " + actual + " where the plan paints " + expected);
                    if (!actual.isAir())
                        checked++;
                }
            }
        }
        expect(checked > 0, "The chunk underfoot should hold some of the halls");
    }

    private static int dropsAt(ServerLevel level, BlockPos pos)
    {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1.5)).size();
    }

    /** A wall of the plan beside the player is broken, knits back, and broken again drops nothing. */
    private static void knitting(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 600 255 true");
        context.waitTicks(5);
        var wall = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = (ServerLevel) player.level();
            var under = player.blockPosition().below();
            var near = new ArrayList<BlockPos>();
            for (var pos : BlockPos.betweenClosed(under.offset(-4, -2, -4), under.offset(4, 0, 4)))
                near.add(pos.immutable());
            near.sort(Comparator.comparingDouble(pos -> pos.distSqr(under)));
            for (var pos : near)
            {
                var state = level.getBlockState(pos);
                if (state.isAir() || state != KnittingWalls.planned(level, pos) || pos.getX() == under.getX() && pos.getZ() == under.getZ())
                    continue;
                if (level.getBlockState(pos.above()).isAir())
                    return pos;
            }
            throw new AssertionError("There should be a floor of the plan beside the player at " + player.blockPosition().toShortString());
        });
        var planned = server.computeOnServer(minecraft -> VoidPalatine.level(minecraft).getBlockState(wall));
        expect(planned.is(PalatineContent.STONE) || planned.is(PalatineContent.LIGHT) || planned.is(PalatineContent.MOSAIC) || planned.is(PalatineContent.MOSAIC_SLATE)
                || planned.is(PalatineContent.MOSAIC_GREEN), "The floor beside the player should be the halls' stone, mosaic or light, not " + planned);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
            expect(player.gameMode.destroyBlock(wall), "The player should break the floor at " + wall.toShortString());
            var level = VoidPalatine.level(minecraft);
            expect(level.getBlockState(wall).isAir(), "The broken floor should leave air");
            expect(dropsAt(level, wall) > 0, "The halls' stone broken the first time should drop its block");
            long due = KnittingWalls.ledger(level).dueAt(wall);
            expect(due > level.getGameTime() + WallKnit.KNIT_TICKS - 5, "The broken floor should wait to knit, due " + due + " at " + level.getGameTime());
        });
        context.waitTicks(20);
        context.takeScreenshot("palatine-knit-open");
        server.runOnServer(minecraft -> KnittingWalls.knitNear(VoidPalatine.level(minecraft), wall, 2));
        waitFor(context, server, 40, "The floor should knit back as the plan has it", minecraft -> VoidPalatine.level(minecraft).getBlockState(wall) == planned);
        server.runOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(wall).inflate(8)).forEach(Entity::discard);
            expect(KnittingWalls.ledger(level).isKnitted(wall), "The floor should be known to have knitted");
            expect(player(minecraft).gameMode.destroyBlock(wall), "The player should break the knitted floor");
            expect(dropsAt(level, wall) == 0, "A knitted floor should drop nothing, found " + dropsAt(level, wall));
        });
        server.runOnServer(minecraft -> KnittingWalls.knitNear(VoidPalatine.level(minecraft), wall, 2));
        waitFor(context, server, 40, "The knitted floor should knit again", minecraft -> VoidPalatine.level(minecraft).getBlockState(wall) == planned);
        server.runCommand("gamemode creative @a");
    }
}
