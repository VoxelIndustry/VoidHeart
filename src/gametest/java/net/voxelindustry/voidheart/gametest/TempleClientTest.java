package net.voxelindustry.voidheart.gametest;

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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.voidtemple.MasonryPhase;
import net.voxelindustry.voidheart.common.content.voidtemple.PhasingVoidstoneBlock;
import net.voxelindustry.voidheart.common.content.voidtemple.VeinBreath;
import net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleContent;
import net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleSounds;
import net.voxelindustry.voidheart.common.content.voidtemple.WatchingMonolithBlock;
import net.voxelindustry.voidheart.common.content.voidtemple.WatchingMonolithTile;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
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
 * The Void Temple's hazards: a breathing vein lifts a player and a dropped item as it exhales; phasing voidstone fades from under a player, who drops into
 * the pit beneath and is set back on top when it returns; a watching monolith marks a player it sees and sets a husk that can't see them on them, its eye
 * turned toward whoever it watches; and in a real Temple every monolith, vein and tile stands where the plan put it.
 */
public class TempleClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 96;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int SOUND_DRAWS = 200;
    /** A breath or a phase comes round within one full cycle, with room to spare. */
    private static final int BREATH_LIMIT = VeinBreath.MIN_REST_TICKS + VeinBreath.REST_SPREAD_TICKS + VeinBreath.INHALE_TICKS + VeinBreath.EXHALE_TICKS + 100;
    private static final int PHASE_LIMIT = MasonryPhase.MIN_SOLID_TICKS + MasonryPhase.SOLID_SPREAD_TICKS + MasonryPhase.FADING_TICKS + MasonryPhase.GONE_TICKS
            + 100;
    private static final int MARK_LIMIT = 200;
    /** How high over the vein's top a player and an item must be carried for the lift to count. */
    private static final double PLAYER_LIFT = 3;
    private static final double ITEM_LIFT = 2;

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
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("difficulty normal");
            server.runCommand("effect give @a minecraft:resistance infinite 4 true");
            server.runCommand("effect give @a minecraft:regeneration infinite 4 true");
            context.waitTicks(10);
            // All tests share one client, so the camera and HUD go back as they were, whether this passes or not
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                GameTestKit.hideGui(context, true);

                context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
                context.runOnClient(TempleClientTest::checkSoundsResolve);

                server.runOnServer(minecraft -> bench(minecraft.overworld()));
                gallery(context, server, waitForChunks);
                breathingVein(context, server, waitForChunks);
                phasingMasonry(context, server, waitForChunks);
                watchingMonolith(context, server, waitForChunks);

                server.runCommand("gamemode spectator @a");
                long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
                var address = find(seed);
                server.runOnServer(minecraft -> checkHazardsPlaced(minecraft, address, seed));
                dungeonViews(context, server, address, seed, waitForChunks);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
                GameTestKit.restoreClient(context, server, saved);
            }
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidTempleSounds.VEIN_INHALE, VoidTempleSounds.VEIN_EXHALE, VoidTempleSounds.MONOLITH_NOTICE, VoidTempleSounds.MONOLITH_MARK,
                VoidTempleSounds.MASONRY_FADE, VoidTempleSounds.MASONRY_RETURN);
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

    /** How long a sound sent by the server may take to reach the client. */
    private static final int HEARD_LIMIT = 40;

    private static void expectHeard(List<SoundEvent> events, String where)
    {
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    // The bench --------------------------------------------------------------------------------------------------------------------

    /** The floor's top layer; players stand one block over it. Every patch lies in one four-block cell of its own, as a dungeon lays them. */
    private static final BlockPos FLOOR = new BlockPos(0, 149, 0);
    /** A two-by-two vein patch from here, in the cell at x 0..3, z 0..3. */
    private static final BlockPos VEIN = FLOOR;
    /** Three tiles in a row from here east, in the cell at x 8..11, over a one-block pit. */
    private static final BlockPos TILES = FLOOR.offset(8, 0, 0);
    /** The monolith's eye, facing south, a plain monolith over it. */
    private static final BlockPos MONOLITH = FLOOR.offset(24, 1, 0);
    /** A husk sealed in stone behind the monolith, where it can't see anyone. */
    private static final BlockPos HUSK = MONOLITH.offset(0, 0, -8);

    private static void bench(ServerLevel level)
    {
        var stone = VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState();
        for (int x = -6; x <= 32; x++)
        {
            for (int z = -12; z <= 10; z++)
            {
                level.setBlockAndUpdate(FLOOR.offset(x, -2, z), stone);
                level.setBlockAndUpdate(FLOOR.offset(x, -1, z), stone);
                level.setBlockAndUpdate(FLOOR.offset(x, 0, z), stone);
            }
        }
        for (int x = 0; x <= 1; x++)
        {
            for (int z = 0; z <= 1; z++)
                level.setBlockAndUpdate(VEIN.offset(x, 0, z), VoidTempleContent.BREATHING_VEIN.defaultBlockState());
        }
        for (int x = 0; x <= 2; x++)
        {
            level.setBlockAndUpdate(TILES.offset(x, -1, 0), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(TILES.offset(x, 0, 0), VoidTempleContent.PHASING_VOIDSTONE.defaultBlockState());
        }
        level.setBlockAndUpdate(MONOLITH, VoidTempleContent.WATCHING_MONOLITH.defaultBlockState().setValue(WatchingMonolithBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(MONOLITH.above(), brokenMonolith());
        for (int x = -1; x <= 1; x++)
        {
            for (int y = 0; y <= 2; y++)
            {
                for (int z = -1; z <= 1; z++)
                {
                    boolean inside = x == 0 && z == 0 && y < 2;
                    if (!inside)
                        level.setBlockAndUpdate(HUSK.offset(x, y, z), stone);
                }
            }
        }
    }

    private static BlockState brokenMonolith()
    {
        return VoidHeartBlocks.VOID_MONOLITH.defaultBlockState().setValue(StateProperties.BROKEN, true);
    }

    /** The three hazards side by side, by day. */
    private static void gallery(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        look(server, "minecraft:overworld", VEIN.getX() + 1, VEIN.getY() + 3.5, VEIN.getZ() + 4.5, VEIN.getX() + 1, VEIN.getY() + 1, VEIN.getZ() + 1);
        settle(context, waitForChunks);
        context.takeScreenshot("temple-gallery-vein");
        look(server, "minecraft:overworld", TILES.getX() + 1.5, TILES.getY() + 3.5, TILES.getZ() + 3.5, TILES.getX() + 1.5, TILES.getY() + 1, TILES.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("temple-gallery-tiles");
        // A spectator is never watched, so the eye stays shut and dim
        look(server, "minecraft:overworld", MONOLITH.getX() + 0.5, MONOLITH.getY() + 0.8, MONOLITH.getZ() + 3.5, MONOLITH.getX() + 0.5, MONOLITH.getY() + 0.5,
                MONOLITH.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("temple-gallery-monolith-shut");
    }

    // Breathing vein ---------------------------------------------------------------------------------------------------------------

    /** Standing on a vein as a player, with an item lying on the vein beside: both are carried up as it exhales. */
    private static void breathingVein(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        double top = VEIN.getY() + 1;
        long seed = VeinBreath.seed(VEIN);
        // Start out of an exhale, so the whole lift is seen from the ground
        waitFor(context, server, "the vein to rest", minecraft -> VeinBreath.phase(seed, minecraft.overworld().getGameTime()) == VeinBreath.Phase.REST,
                BREATH_LIMIT);
        var item = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var entity = new ItemEntity(level, VEIN.getX() + 1.5, top + 0.1, VEIN.getZ() + 1.5, new ItemStack(Items.STICK));
            entity.setDeltaMovement(0, 0, 0);
            entity.setNeverPickUp();
            level.addFreshEntity(entity);
            return entity.getUUID();
        });
        server.runCommand("execute in minecraft:overworld run tp @a " + (VEIN.getX() + 0.5) + " " + top + " " + (VEIN.getZ() + 0.5) + " facing "
                + (VEIN.getX() + 0.5) + " " + (top + 1.5) + " " + (VEIN.getZ() + 6.5));
        server.runCommand("gamemode adventure @a");
        waitFor(context, server, "the vein to exhale", minecraft -> VeinBreath.phase(seed, minecraft.overworld().getGameTime()) == VeinBreath.Phase.EXHALE,
                BREATH_LIMIT);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        double playerHighest = 0, itemHighest = 0;
        boolean shot = false;
        for (int tick = 0; tick < VeinBreath.EXHALE_TICKS + 10; tick++)
        {
            double playerY = context.computeOnClient(minecraft -> minecraft.player.getY()) - top;
            double itemY = server.computeOnServer(minecraft -> minecraft.overworld().getEntity(item) instanceof ItemEntity entity ? entity.getY() : top) - top;
            playerHighest = Math.max(playerHighest, playerY);
            itemHighest = Math.max(itemHighest, itemY);
            if (!shot && playerY > PLAYER_LIFT)
            {
                context.takeScreenshot("temple-vein-lifting");
                shot = true;
            }
            context.waitTick();
        }
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        System.out.println("[Temple] the exhale carried the player " + playerHighest + " and the item " + itemHighest + " over the vein");
        if (playerHighest < PLAYER_LIFT)
            throw new AssertionError("The vein lifted the player only " + playerHighest);
        if (itemHighest < ITEM_LIFT)
            throw new AssertionError("The vein lifted the item only " + itemHighest);
        waitFor(context, server, "the player to land", minecraft -> minecraft.getPlayerList().getPlayers().getFirst().onGround(), BREATH_LIMIT);
        expectHeard(List.of(VoidTempleSounds.VEIN_INHALE, VoidTempleSounds.VEIN_EXHALE), "the vein breathing");
        server.runCommand("gamemode spectator @a");
        server.runCommand("kill @e[type=minecraft:item]");
    }

    // Phasing masonry --------------------------------------------------------------------------------------------------------------

    /** Standing on the middle tile: it fades, the player drops into the pit, and the returning tile sets them back on top. */
    private static void phasingMasonry(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var middle = TILES.offset(1, 0, 0);
        double top = middle.getY() + 1;
        Predicate<MinecraftServer> solid = minecraft -> phase(minecraft, middle) == MasonryPhase.Phase.SOLID;
        // One whole cycle watched from beside the patch, then a second stood on it
        look(server, "minecraft:overworld", TILES.getX() + 1.5, TILES.getY() + 3.5, TILES.getZ() + 3.5, TILES.getX() + 1.5, TILES.getY() + 0.5,
                TILES.getZ() + 0.5);
        waitFor(context, server, "the tiles to stand solid", solid, PHASE_LIMIT);
        waitFor(context, server, "the tiles to fade", minecraft -> phase(minecraft, middle) == MasonryPhase.Phase.FADING, PHASE_LIMIT);
        context.waitTicks(MasonryPhase.FADING_TICKS / 2);
        context.takeScreenshot("temple-tiles-fading");
        waitFor(context, server, "the tiles to be gone", minecraft -> phase(minecraft, middle) == MasonryPhase.Phase.GONE, PHASE_LIMIT);
        context.waitTicks(10);
        context.takeScreenshot("temple-tiles-gone");
        waitFor(context, server, "the tiles to stand solid again", solid, PHASE_LIMIT);

        server.runCommand("execute in minecraft:overworld run tp @a " + (middle.getX() + 0.5) + " " + top + " " + (middle.getZ() + 0.5) + " facing "
                + (middle.getX() + 0.5) + " " + (top + 1) + " " + (middle.getZ() + 6.5));
        server.runCommand("gamemode adventure @a");
        waitFor(context, server, "the tiles to be gone under the player", minecraft -> phase(minecraft, middle) == MasonryPhase.Phase.GONE, PHASE_LIMIT);
        waitForClient(context, "the player to drop into the pit", minecraft -> minecraft.player.getY() < top - 0.5 && minecraft.player.onGround(),
                MasonryPhase.GONE_TICKS);
        waitFor(context, server, "the tiles to return", solid, PHASE_LIMIT);
        waitFor(context, server, "the player to be set back on top", minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getY() >= top - 0.01,
                20);
        waitForClient(context, "the client to see the player on top", minecraft -> minecraft.player.getY() >= top - 0.01, 20);
        expectHeard(List.of(VoidTempleSounds.MASONRY_FADE, VoidTempleSounds.MASONRY_RETURN), "the masonry phasing");
        server.runCommand("gamemode spectator @a");
        look(server, "minecraft:overworld", TILES.getX() + 1.5, TILES.getY() + 3.5, TILES.getZ() + 3.5, TILES.getX() + 1.5, TILES.getY() + 0.5,
                TILES.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("temple-tiles-returned");
    }

    private static MasonryPhase.Phase phase(MinecraftServer minecraft, BlockPos pos)
    {
        var state = minecraft.overworld().getBlockState(pos);
        if (!state.is(VoidTempleContent.PHASING_VOIDSTONE))
            throw new AssertionError("No phasing voidstone at " + pos.toShortString() + ": " + state);
        return state.getValue(PhasingVoidstoneBlock.PHASE);
    }

    // Watching monolith ------------------------------------------------------------------------------------------------------------

    /** Seen by the monolith, a player is marked, and a husk sealed where it sees nothing is set on them; the eye turns toward them. */
    private static void watchingMonolith(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var husk = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var mob = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            mob.snapTo(HUSK.getX() + 0.5, HUSK.getY(), HUSK.getZ() + 0.5, 0, 0);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            return mob.getUUID();
        });
        context.waitTicks(20);
        if (server.computeOnServer(minecraft -> target(minecraft, husk) != null))
            throw new AssertionError("The sealed husk found a target before any monolith marked one");

        // Off to the right of someone facing the monolith, so the eye has somewhere to turn
        double standX = MONOLITH.getX() + 3.5, standZ = MONOLITH.getZ() + 5.5;
        server.runCommand("execute in minecraft:overworld run tp @a " + standX + " " + MONOLITH.getY() + " " + standZ + " facing " + (MONOLITH.getX() + 0.5)
                + " " + (MONOLITH.getY() + 0.5) + " " + (MONOLITH.getZ() + 0.5));
        server.runCommand("gamemode adventure @a");
        waitFor(context, server, "the monolith to mark the player", minecraft -> monolith(minecraft).marks(minecraft.getPlayerList().getPlayers().getFirst()),
                MARK_LIMIT);
        waitFor(context, server, "the husk to be set on the player", minecraft ->
                target(minecraft, husk) == minecraft.getPlayerList().getPlayers().getFirst(), MARK_LIMIT);
        // The mark's sound comes from the server, so it may reach the client a few ticks after the mark itself
        for (int tick = 0; tick < HEARD_LIMIT && !HEARD.contains(VoidTempleSounds.MONOLITH_MARK.location()); tick++)
            context.waitTick();
        expectHeard(List.of(VoidTempleSounds.MONOLITH_NOTICE, VoidTempleSounds.MONOLITH_MARK), "the monolith marking");
        settle(context, waitForChunks);
        context.takeScreenshot("temple-monolith-watching-right");
        server.runCommand("execute in minecraft:overworld run tp @a " + (MONOLITH.getX() - 2.5) + " " + MONOLITH.getY() + " " + standZ + " facing "
                + (MONOLITH.getX() + 0.5) + " " + (MONOLITH.getY() + 0.5) + " " + (MONOLITH.getZ() + 0.5));
        settle(context, waitForChunks);
        context.takeScreenshot("temple-monolith-watching-left");
        var eye = context.computeOnClient(minecraft -> minecraft.level.getBlockEntity(MONOLITH) instanceof WatchingMonolithTile tile
                ? new float[] { tile.lookAcross, tile.lookUp, tile.open } : null);
        if (eye == null)
            throw new AssertionError("The client holds no monolith tile");
        System.out.println("[Temple] the eye looks across " + eye[0] + ", up " + eye[1] + ", open " + eye[2]);
        if (eye[2] < 0.9F || eye[0] > -0.2F)
            throw new AssertionError("The eye should be open and turned left, toward the player, is across " + eye[0] + " open " + eye[2]);
        server.runCommand("gamemode spectator @a");
        server.runCommand("kill @e[type=minecraft:husk]");
    }

    private static WatchingMonolithTile monolith(MinecraftServer minecraft)
    {
        if (!(minecraft.overworld().getBlockEntity(MONOLITH) instanceof WatchingMonolithTile tile))
            throw new AssertionError("No watching monolith at " + MONOLITH.toShortString());
        return tile;
    }

    private static Object target(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Mob mob))
            throw new AssertionError("The husk is gone");
        return mob.getTarget();
    }

    // The dungeon ------------------------------------------------------------------------------------------------------------------

    private static DungeonAddress find(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.TEMPLE, 3, index);
            var laid = VoidDungeons.plan(seed, address).templeHazards();
            if (!laid.monoliths().isEmpty() && !laid.veins().isEmpty() && !laid.tiles().isEmpty())
                return address;
        }
        throw new AssertionError("No Temple holding all three hazards found");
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

    /** Every monolith faces the way the plan turned it, every vein and tile stands where it was laid, and every tile has its pit. */
    private static void checkHazardsPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var laid = VoidDungeons.plan(seed, address).templeHazards();
        var wrong = new ArrayList<String>();
        for (var monolith : laid.monoliths())
        {
            var pos = origin.offset(monolith[0], monolith[1], monolith[2]);
            var state = level.getBlockState(pos);
            if (!state.is(VoidTempleContent.WATCHING_MONOLITH) || state.getValue(WatchingMonolithBlock.FACING) != Direction.values()[monolith[3]])
                wrong.add("monolith at " + pos.toShortString() + " is " + state);
            else if (!(level.getBlockEntity(pos) instanceof WatchingMonolithTile))
                wrong.add("monolith at " + pos.toShortString() + " has no block entity");
        }
        for (var vein : laid.veins())
        {
            var pos = origin.offset(vein[0], vein[1], vein[2]);
            if (!level.getBlockState(pos).is(VoidTempleContent.BREATHING_VEIN))
                wrong.add("vein at " + pos.toShortString() + " is " + level.getBlockState(pos));
        }
        for (var tile : laid.tiles())
        {
            var pos = origin.offset(tile[0], tile[1], tile[2]);
            if (!level.getBlockState(pos).is(VoidTempleContent.PHASING_VOIDSTONE))
                wrong.add("tile at " + pos.toShortString() + " is " + level.getBlockState(pos));
            if (!level.getBlockState(pos.below()).isAir())
                wrong.add("pit under " + pos.toShortString() + " is " + level.getBlockState(pos.below()));
            if (!level.getBlockState(pos.below(2)).isCollisionShapeFullBlock(level, pos.below(2)))
                wrong.add("ground under the pit at " + pos.toShortString() + " is " + level.getBlockState(pos.below(2)));
        }
        System.out.println("[Temple] " + address + ": " + laid.monoliths().size() + " watching monoliths, " + laid.veins().size() + " vein blocks, "
                + laid.tiles().size() + " phasing tiles");
        if (!wrong.isEmpty())
            throw new AssertionError("Temple hazards out of place: " + wrong.subList(0, Math.min(20, wrong.size())));
    }

    /** A monolith, a vein patch and a masonry patch in the generated Temple, as a player coming upon each would see it. */
    private static void dungeonViews(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        var laid = VoidDungeons.plan(seed, address).templeHazards();
        var origin = address.origin();
        var monolith = laid.monoliths().getFirst();
        var facing = Direction.values()[monolith[3]];
        double mx = origin.getX() + monolith[0] + 0.5, my = origin.getY() + monolith[1] + 0.5, mz = origin.getZ() + monolith[2] + 0.5;
        look(server, "voidheart:dungeons", mx + facing.getStepX() * 3.5, my + 0.2, mz + facing.getStepZ() * 3.5, mx, my + 0.2, mz);
        settle(context, waitForChunks);
        context.takeScreenshot("temple-dungeon-monolith");

        var vein = laid.veins().getFirst();
        double vx = origin.getX() + vein[0] + 0.5, vy = origin.getY() + vein[1] + 1, vz = origin.getZ() + vein[2] + 0.5;
        look(server, "voidheart:dungeons", vx + 2.5, vy + 3, vz + 2.5, vx, vy, vz);
        settle(context, waitForChunks);
        context.takeScreenshot("temple-dungeon-vein");

        // Over the first tile, where the patch's floor is sure to stand clear, looking almost straight down; once solid, once fading
        var tile = laid.tiles().getFirst();
        var tilePos = origin.offset(tile[0], tile[1], tile[2]);
        double ft = tilePos.getY() + 1;
        look(server, "voidheart:dungeons", tilePos.getX() + 0.5, ft + 1.9, tilePos.getZ() + 0.3, tilePos.getX() + 0.5, ft, tilePos.getZ() + 0.6);
        settle(context, waitForChunks);
        waitFor(context, server, "the Temple's tiles to stand solid", minecraft -> VoidDungeons.level(minecraft).getBlockState(tilePos)
                .getValue(PhasingVoidstoneBlock.PHASE) == MasonryPhase.Phase.SOLID, PHASE_LIMIT);
        context.takeScreenshot("temple-dungeon-tiles");
        waitFor(context, server, "the Temple's tiles to fade", minecraft -> VoidDungeons.level(minecraft).getBlockState(tilePos)
                .getValue(PhasingVoidstoneBlock.PHASE) == MasonryPhase.Phase.FADING, PHASE_LIMIT);
        context.waitTicks(MasonryPhase.FADING_TICKS / 2);
        context.takeScreenshot("temple-dungeon-tiles-fading");
    }

    // Helpers ----------------------------------------------------------------------------------------------------------------------

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition, int limit)
    {
        for (int tick = 0; tick < limit; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    private static void waitForClient(ClientGameTestContext context, String what, Predicate<net.minecraft.client.Minecraft> condition, int limit)
    {
        for (int tick = 0; tick < limit; tick++)
        {
            if (context.computeOnClient(condition::test))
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

    // Puts the eye at x y z: tp places the feet, and the eye stands above them
    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
