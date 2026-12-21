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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.palatine.PalatineBreathClient;
import net.voxelindustry.voidheart.client.palatine.PalatineAbyssClient;
import net.voxelindustry.voidheart.client.palatine.SocketWakeClient;
import net.voxelindustry.voidheart.client.particle.PalatineMoteParticle;
import net.voxelindustry.voidheart.client.render.palatine.BreathPass;
import net.voxelindustry.voidheart.client.render.palatine.ConduitLightRender;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.JoiningBlock;
import net.voxelindustry.voidheart.common.content.palatine.GlyphBlock;
import net.voxelindustry.voidheart.common.content.palatine.ModuleBlock;
import net.voxelindustry.voidheart.common.world.daedalus.WallKnit;
import net.voxelindustry.voidheart.common.world.palatine.ConduitLight;
import net.voxelindustry.voidheart.common.world.palatine.NodeKind;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.AbyssFall;
import net.voxelindustry.voidheart.common.world.palatine.PalatineAbyss;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.PalatineSeat;
import net.voxelindustry.voidheart.client.render.palatine.PalatineHorizon;
import net.voxelindustry.voidheart.client.render.palatine.SocketWakeRender;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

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
 * day and by night, how they read together and how their glyphs and grooves glow; the halls are reached at a well, a nave, a Carceri, a Hypostyle and
 * an Audience and seen from their lookouts in the dark and with night vision; every block of the chunk underfoot is what the plan says; and a wall broken
 * there drops its block, knits back as the plan has it, and broken again drops nothing. The halls breathe: a wave held in view brightens the lines of the
 * land and the horizon, held between two waves it leaves them still, and let go it sounds its swell as the next wave reaches the player, in the halls'
 * own air. Drops of light fall down the conduits, caught passing the eyes and gone again, and motes gather over the abyss, brighter at the breath's crest.
 */
public class PalatineClientTest implements FabricClientGameTest
{
    private static final int VIEW_CHUNKS = 16;
    private static final int CHUNK_TIMEOUT_TICKS = 2400;
    private static final int PLATE_CUBE = 8;
    /** How far toward the shaft a terrace's edge is looked for. */
    private static final int EDGE_SEARCH = 24;
    /** View distance for the horizon, short so most of what is seen is the far cells. */
    private static final int HORIZON_VIEW_CHUNKS = 8;
    /** Cells the horizon must hold before it is looked at; the whole reach is several hundred. */
    private static final int HORIZON_CELLS = 300;
    private static final int HORIZON_TIMEOUT_TICKS = 24_000;
    /** Room round the lookout in the void between four cells, so the view out is clear. */
    private static final int LOOKOUT_ROOM = 8;
    /** How far out from the middle of an Audience's court, toward its seat, the seat is looked up at. */
    private static final int AUDIENCE_BEFORE_SEAT = 88;
    /** How far above the eye, at the middle, the look from before the seat aims: about 22 degrees up. */
    private static final double AUDIENCE_SEAT_RISE = 37.6;
    /** How far out the court's corner the hall is looked up from lies, on both axes. */
    private static final int AUDIENCE_CORNER = 84;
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
                nave(context, world, server);
                server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
                knitting(context, server);
                horizon(context, world, server);
                carceri(context, world, server);
                hypostyle(context, world, server);
                audience(context, world, server);
                breath(context, world, server);
                conduits(context, world, server);
                abyss(context, world, server);
                sockets(context, world, server);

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
                });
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

    private static void arrive(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, NodeKind kind)
    {
        server.runCommand("execute as @a run voidheart palatine node " + kind.getSerializedName());
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.level().dimension() == VoidPalatine.WORLD_KEY, "The player should be in the halls, not " + player.level().dimension());
            var under = player.level().getBlockState(player.blockPosition().below());
            expect(!under.isAir(), "The player should stand on the halls' floor at " + player.blockPosition().toShortString() + ", not on air");
            expect(player.level().getBlockState(player.blockPosition()).isAir() && player.level().getBlockState(player.blockPosition().above()).isAir(),
                    "The player should have room to stand at " + player.blockPosition().toShortString());
        });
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
     * From the inner edge of the highest terrace that has one within a few steps toward the shaft's middle: across the shaft, down it and up it, in the
     * dark and then with night vision.
     */
    private static void well(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        arrive(context, world, server, NodeKind.WELL);
        var edge = server.computeOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            var player = player(minecraft);
            var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
            var plan = PalatinePlans.get(Palatine.key(level.getSeed()), node);
            var terraces = plan.spots.stream().filter(spot -> spot.kindOf().equals("terrace")).sorted(Comparator.comparingInt(spot -> -spot.y())).toList();
            for (var spot : terraces)
            {
                double ux = plan.well.centreX() - spot.x();
                double uz = plan.well.centreZ() - spot.z();
                double length = Math.hypot(ux, uz);
                ux /= length;
                uz /= length;
                double x = spot.x() + 0.5;
                double z = spot.z() + 0.5;
                for (int step = 0; step < EDGE_SEARCH; step++)
                {
                    var next = BlockPos.containing(x + ux, spot.y(), z + uz);
                    if (level.getBlockState(next.below()).isAir())
                        return new double[] { x - ux, spot.y(), z - uz, ux, uz };
                    if (!level.getBlockState(next).isAir() || !level.getBlockState(next.above()).isAir())
                        break;
                    x += ux;
                    z += uz;
                }
            }
            throw new AssertionError("Some terrace of the well at node " + node + " should have an edge onto the shaft");
        });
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

    /** In a gallery short of a crossing, facing it as the player arrives: down the gallery to it, up at its vault, and back the other way. */
    private static void nave(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        arrive(context, world, server, NodeKind.NAVE);
        var feet = feet(server);
        float yaw = server.computeOnServer(minecraft -> player(minecraft).getYRot());
        double eye = feet[1] + 1.62;
        double dx = -Math.sin(Math.toRadians(yaw));
        double dz = Math.cos(Math.toRadians(yaw));
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, feet, feet[0] + dx * 300, eye + 4, feet[2] + dz * 300, "palatine-nave-gallery" + suffix);
            look(context, server, feet, feet[0] + dx * 40, eye + 60, feet[2] + dz * 40, "palatine-nave-up" + suffix);
            look(context, server, feet, feet[0] - dx * 300, eye + 4, feet[2] - dz * 300, "palatine-nave-back" + suffix);
        }
        server.runCommand("effect clear @a");
        aimInHalls(context, server, feet, feet[0] + dx * 10, feet[1], feet[2] + dz * 10);
    }

    /**
     * At a Carceri: from the highest mouth into the vault; from a landing halfway up, out across it, down and up; and from its floor up, in the dark and
     * then with night vision. The chunk under the landing is checked against the plan.
     */
    private static void carceri(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        arrive(context, world, server, NodeKind.CARCERI);
        var mouth = feet(server);
        double[] places = server.computeOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            var player = player(minecraft);
            var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
            var plan = PalatinePlans.get(Palatine.key(level.getSeed()), node);
            // A landing's spot is on its ledge's low corner, so from a pier past the middle on both axes the way to the middle is clear of it
            var landings = plan.spots.stream().filter(spot -> spot.kindOf().equals("landing") && spot.x() > node.centreX() && spot.z() > node.centreZ())
                    .sorted(Comparator.comparingInt(spot -> spot.y())).toList();
            expect(!landings.isEmpty(), "The Carceri at node " + node + " should have landings");
            var landing = landings.get(landings.size() / 2);
            var bay = plan.spots.stream().filter(spot -> spot.kindOf().equals("floor")).findFirst().orElseThrow(() -> new AssertionError("The Carceri at node " + node + " should have a floor"));
            return new double[] { node.centreX() + 0.5, node.centreZ() + 0.5, landing.x() + 0.5, landing.y(), landing.z() + 0.5, bay.x() + 0.5, bay.y(), bay.z() + 0.5 };
        });
        double[] landing = { places[2], places[3], places[4] };
        double[] floor = { places[5], places[6], places[7] };
        double toX = places[0] - landing[0];
        double toZ = places[1] - landing[2];
        double length = Math.hypot(toX, toZ);
        toX /= length;
        toZ /= length;
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, mouth, places[0], mouth[1] - 10, places[1], "palatine-carceri-mouth" + suffix);
            aimInHalls(context, server, landing, landing[0] + toX * 200, landing[1] + 1.62, landing[2] + toZ * 200);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, landing, landing[0] + toX * 200, landing[1] + 1.62, landing[2] + toZ * 200, "palatine-carceri-across" + suffix);
            look(context, server, landing, landing[0] + toX * 60, landing[1] - 100, landing[2] + toZ * 60, "palatine-carceri-down" + suffix);
            look(context, server, landing, landing[0] + toX * 60, landing[1] + 100, landing[2] + toZ * 60, "palatine-carceri-up" + suffix);
            aimInHalls(context, server, floor, places[0] + 40, floor[1] + 100, places[1] + 40);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, floor, places[0] + 40, floor[1] + 100, places[1] + 40, "palatine-carceri-floor-up" + suffix);
        }
        server.runCommand("effect clear @a");
        aimInHalls(context, server, landing, landing[0] + toX * 10, landing[1], landing[2] + toZ * 10);
        server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
    }

    /**
     * At a Hypostyle: from the highest mouth into the forest of columns; from a deck halfway up, down the aisle toward the middle, down and up; and from
     * its floor up, in the dark and then with night vision. The chunk under the deck is checked against the plan.
     */
    private static void hypostyle(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        arrive(context, world, server, NodeKind.HYPOSTYLE);
        var mouth = feet(server);
        double[] places = server.computeOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            var player = player(minecraft);
            var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
            var plan = PalatinePlans.get(Palatine.key(level.getSeed()), node);
            var decks = plan.spots.stream().filter(spot -> spot.kindOf().equals("deck")).sorted(Comparator.comparingInt(spot -> spot.y())).toList();
            expect(decks.size() > 2, "The Hypostyle at node " + node + " should have decks over its floor");
            var deck = decks.get(decks.size() / 2);
            var floor = decks.getFirst();
            return new double[] { node.centreX() + 0.5, node.centreZ() + 0.5, deck.x() + 0.5, deck.y(), deck.z() + 0.5, floor.x() + 0.5, floor.y(), floor.z() + 0.5 };
        });
        double[] deck = { places[2], places[3], places[4] };
        double[] floor = { places[5], places[6], places[7] };
        // Down the aisle along x toward the middle, between the columns
        double toX = Math.signum(places[0] - deck[0]);
        double eye = deck[1] + 1.62;
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, mouth, places[0], mouth[1] - 10, places[1], "palatine-hypostyle-mouth" + suffix);
            aimInHalls(context, server, deck, deck[0] + toX * 200, eye, deck[2]);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, deck, deck[0] + toX * 200, eye, deck[2], "palatine-hypostyle-aisle" + suffix);
            look(context, server, deck, deck[0] + toX * 60, eye - 50, deck[2], "palatine-hypostyle-down" + suffix);
            look(context, server, deck, deck[0] + toX * 60, eye + 50, deck[2], "palatine-hypostyle-up" + suffix);
            aimInHalls(context, server, floor, places[0], floor[1] + 100, places[1]);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, floor, places[0], floor[1] + 100, places[1], "palatine-hypostyle-floor-up" + suffix);
        }
        server.runCommand("effect clear @a");
        aimInHalls(context, server, deck, deck[0] + toX * 10, deck[1], deck[2]);
        server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
    }

    /**
     * At an Audience: from the highest mouth into the hall; from the front of a tier halfway up, across the hall and down onto the seat; from the court
     * before the seat, up at it; and from a corner of the court up the hall, in the dark and then with night vision. The chunk under the tier is checked
     * against the plan.
     */
    private static void audience(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        arrive(context, world, server, NodeKind.AUDIENCE);
        var mouth = feet(server);
        double[] places = server.computeOnServer(minecraft ->
        {
            var level = VoidPalatine.level(minecraft);
            var player = player(minecraft);
            var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
            var plan = PalatinePlans.get(Palatine.key(level.getSeed()), node);
            var tiers = plan.spots.stream().filter(spot -> spot.kindOf().equals("tier")).sorted(Comparator.comparingInt(spot -> spot.y())).toList();
            expect(tiers.size() > 2, "The Audience at node " + node + " should have tiers round its walls");
            var tier = tiers.get(tiers.size() / 2);
            var seat = plan.spots.stream().filter(spot -> spot.kindOf().equals("seat")).findFirst()
                    .orElseThrow(() -> new AssertionError("The Audience at node " + node + " should have a seat"));
            return new double[] { node.centreX() + 0.5, node.centreZ() + 0.5, tier.x() + 0.5, tier.y(), tier.z() + 0.5, seat.x() + 0.5, seat.y(), seat.z() + 0.5 };
        });
        double cx = places[0];
        double cz = places[1];
        double[] tier = { places[2], places[3], places[4] };
        double[] seat = { places[5], places[6], places[7] };
        // The seat stands off the middle along one axis, so the court before it lies the other way
        double frontX = Math.signum(Math.round(seat[0] - cx));
        double frontZ = Math.signum(Math.round(seat[2] - cz));
        double[] before = { cx + frontX * AUDIENCE_BEFORE_SEAT, Palatine.ABYSS_TOP, cz + frontZ * AUDIENCE_BEFORE_SEAT };
        double[] corner = { cx - AUDIENCE_CORNER, Palatine.ABYSS_TOP, cz - AUDIENCE_CORNER };
        double eye = tier[1] + 1.62;
        for (boolean lit : new boolean[] { false, true })
        {
            if (lit)
                server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            String suffix = lit ? "-lit" : "-dark";
            look(context, server, mouth, cx, mouth[1] - 30, cz, "palatine-audience-mouth" + suffix);
            aimInHalls(context, server, tier, cx, eye - 15, cz);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, tier, cx, eye - 15, cz, "palatine-audience-tier" + suffix);
            look(context, server, tier, seat[0], seat[1], seat[2], "palatine-audience-down" + suffix);
            // Toward the middle, raised as far as the middle is out, so the eye meets the seat at about 22 degrees up and the hall at 45
            aimInHalls(context, server, before, cx, before[1] + AUDIENCE_SEAT_RISE, cz);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, before, cx, before[1] + AUDIENCE_SEAT_RISE, cz, "palatine-audience-seat" + suffix);
            aimInHalls(context, server, corner, cx, corner[1] + AUDIENCE_CORNER * Math.sqrt(2), cz);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            look(context, server, corner, cx, corner[1] + AUDIENCE_CORNER * Math.sqrt(2), cz, "palatine-audience-up" + suffix);
        }
        server.runCommand("effect clear @a");
        aimInHalls(context, server, tier, cx, tier[1], cz);
        server.runOnServer(PalatineClientTest::checkChunkMatchesThePlan);
    }

    /**
     * At a nave, looking down a gallery: a wave of the breath held a little way down it, then held between two waves, in the dark; the air is the halls'
     * own, every sound of it picks a file, and let go the breath sounds its swell as the next wave reaches the player.
     */
    private static void breath(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
        try
        {
            HEARD.clear();
            arrive(context, world, server, NodeKind.NAVE);
            var feet = feet(server);
            float yaw = server.computeOnServer(minecraft -> player(minecraft).getYRot());
            double eye = feet[1] + 1.62;
            double dx = -Math.sin(Math.toRadians(yaw));
            double dz = Math.cos(Math.toRadians(yaw));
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
            expect(!context.computeOnClient(minecraft -> BreathPass.ran()), "Held between two waves, the land's breath should not be drawn");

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
        arrive(context, world, server, NodeKind.NAVE);
        server.runCommand("execute as @a run voidheart palatine conduit");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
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
            arrive(context, world, server, NodeKind.WELL);
            server.runCommand("execute as @a run voidheart palatine socket");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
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

    private static void holdBreath(ClientGameTestContext context, TestServerContext server, double phase)
    {
        server.runCommand(String.format(java.util.Locale.ROOT, "voidheart palatine breath %.4f", phase * 100));
        context.waitTicks(2);
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(17);
        var ambience = VoidHeartSounds.PALATINE;
        for (var event : List.of(ambience.loop(), ambience.mood(), ambience.additions(), VoidHeartSounds.PALATINE_BREATH, VoidHeartSounds.PALATINE_SOCKET_KINDLE))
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
     * Hovering in the void where four cells meet, at a short view distance so the far cells fill most of the view: out
     * along the void, across it, down into the abyss, up, and toward the Seat, then the cost of drawing them.
     */
    private static void horizon(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var lookout = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            long key = Palatine.key(VoidPalatine.level(minecraft).getSeed());
            var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
            for (int offset = Palatine.BAND + 24; offset <= Palatine.PITCH - Palatine.BAND - 24; offset += 8)
            {
                int x = node.centreX() + offset;
                int z = node.centreZ() + offset;
                for (int y = 120; y < Palatine.MAX_Y - LOOKOUT_ROOM; y += 4)
                {
                    if (clearAround(key, x, y, z, LOOKOUT_ROOM))
                        return new double[] { x + 0.5, y, z + 0.5, PalatineSeat.bearing(key) };
                }
            }
            throw new AssertionError("The void between the galleries round " + node + " should have room for a lookout");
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
        server.runCommand("voidheart palatine breath free");
        look(context, server, feet, feet[0] + 1000, eye, feet[2] + 1000, "palatine-horizon-across");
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

    /** Every block of the chunk the player stands in is what the cell's plan paints there. */
    private static void checkChunkMatchesThePlan(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var level = (ServerLevel) player.level();
        long key = Palatine.key(level.getSeed());
        int minX = player.getBlockX() & ~15;
        int minZ = player.getBlockZ() & ~15;
        int checked = 0;
        for (int y = level.getMinY(); y <= level.getMaxY(); y++)
        {
            for (int z = minZ; z < minZ + 16; z++)
            {
                for (int x = minX; x < minX + 16; x++)
                {
                    var expected = PalatineBlocks.state(PalatinePlans.materialAt(key, x, y, z), x, y, z, (nx, ny, nz) -> PalatinePlans.materialAt(key, nx, ny, nz));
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
