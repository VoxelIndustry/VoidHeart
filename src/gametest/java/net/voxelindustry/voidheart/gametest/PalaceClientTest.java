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
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palace.PalaceContent;
import net.voxelindustry.voidheart.common.content.palace.PalaceSounds;
import net.voxelindustry.voidheart.common.content.palace.PalaceTrapTile;
import net.voxelindustry.voidheart.common.content.palace.PalaceTrapTileBlock;
import net.voxelindustry.voidheart.common.content.palace.PortcullisBlock;
import net.voxelindustry.voidheart.common.content.palace.PortcullisHousingBlock;
import net.voxelindustry.voidheart.common.content.palace.SentinelStatue;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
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
 * The Palace's traps and guards: its blocks in daylight, a trap tile stepped on drops the gates across its room's doorway, shoving whoever stands in it out,
 * and winds them back up; a trapped coffer opened drops them too; a Sentinel Statue holds still while watched and closes in while not; and in a real Palace
 * every trap, gate and coffer stands where the plan put it, and its gates fall across real doorways.
 */
public class PalaceClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 96;
    /** Degrees a generated sentinel may stand turned from the way its plan faced it */
    private static final float SENTINEL_FACING_SLACK = 15;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    /** Down, then wound back up a row at a time, with room to spare */
    private static final int RAISE_LIMIT = PortcullisHousingBlock.DOWN_TICKS + 200;
    private static final int SOUND_DRAWS = 200;
    private static final int HELD_TICKS = 40;
    private static final int LOOK_SETTLE_TICKS = 5;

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
            context.waitTicks(10);
            // All tests share one client, so the camera and HUD go back as they were, whether this passes or not
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                GameTestKit.hideGui(context, true);

                context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
                context.runOnClient(PalaceClientTest::checkSoundsResolve);

                gallery(context, server, waitForChunks);
                gateTrap(context, server, waitForChunks);
                trappedCoffer(context, server, waitForChunks);
                sentinel(context, server, waitForChunks);

                server.runCommand("gamemode spectator @a");
                server.runCommand("effect clear @a");
                long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
                var address = find(seed);
                server.runOnServer(minecraft -> checkHazardsPlaced(minecraft, address, seed));
                dungeonGate(context, server, address, seed, waitForChunks);
                dungeonSentinel(context, server, address, seed, waitForChunks);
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
        return List.of(PalaceSounds.TRAP_CLICK, PalaceSounds.PORTCULLIS_GRIND, PalaceSounds.PORTCULLIS_SLAM, PalaceSounds.PORTCULLIS_RAISE,
                PalaceSounds.SENTINEL_GRIND, PalaceSounds.SENTINEL.ambient(), PalaceSounds.SENTINEL.hurt(), PalaceSounds.SENTINEL.death(),
                PalaceSounds.SENTINEL.step());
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

    // The gallery ------------------------------------------------------------------------------------------------------------------

    private static final BlockPos GALLERY = new BlockPos(0, 150, 0);

    /** A seamed tile among the floor it hides in, a housing, a dropped gate and a statue, by day. */
    private static void gallery(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = GALLERY;
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, -4, 8, -4, 6);
            level.setBlockAndUpdate(o.offset(0, -1, 0), PalaceContent.TRAP_TILE.defaultBlockState());
            // Wound up, so nothing ticks the bars hung under it away; a gate that is down winds itself up
            level.setBlockAndUpdate(o.offset(3, 3, 0), PalaceContent.PORTCULLIS_HOUSING.defaultBlockState().setValue(PortcullisHousingBlock.FACING, Direction.SOUTH));
            for (int y = 2; y >= 0; y--)
                level.setBlockAndUpdate(o.offset(3, y, 0), PalaceContent.PORTCULLIS.defaultBlockState().setValue(PortcullisBlock.AXIS, Direction.Axis.Z));
            level.setBlockAndUpdate(o.offset(4, 3, 0), PalaceContent.PORTCULLIS_HOUSING.defaultBlockState().setValue(PortcullisHousingBlock.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(o.offset(2, 3, 0), PalaceContent.PORTCULLIS_HOUSING.defaultBlockState().setValue(PortcullisHousingBlock.FACING, Direction.SOUTH));
            var statue = VoidHeartEntities.SENTINEL_STATUE.create(level, EntitySpawnReason.COMMAND);
            statue.snapTo(o.getX() + 6.5, o.getY(), o.getZ() + 0.5, 0, 0);
            statue.setYHeadRot(0);
            statue.setYBodyRot(0);
            statue.setNoAi(true);
            level.addFreshEntity(statue);
        });
        look(server, "minecraft:overworld", o.getX() + 2.5, o.getY() + 3, o.getZ() + 6.5, o.getX() + 2.5, o.getY() + 1, o.getZ());
        settle(context, waitForChunks);
        context.takeScreenshot("palace-gallery-front");
        look(server, "minecraft:overworld", o.getX() + 0.5, o.getY() + 2.2, o.getZ() + 2.5, o.getX() + 0.5, o.getY() - 1, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-gallery-seamed-tile");
        look(server, "minecraft:overworld", o.getX() + 6.5, o.getY() + 1.8, o.getZ() + 3.5, o.getX() + 6.5, o.getY() + 1.2, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-gallery-sentinel");
        look(server, "minecraft:overworld", o.getX() + 3.5, o.getY() - 0.5 + EYE_HEIGHT, o.getZ() + 2.5, o.getX() + 3.5, o.getY() + 3.5, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-gallery-housing-under");
        server.runCommand("kill @e[type=voidheart:sentinel_statue]");
    }

    // The gate trap ---------------------------------------------------------------------------------------------------------------

    private static final BlockPos ROOMS = new BlockPos(60, 150, 0);

    /**
     * A room with one doorway to the east, three housings over it and a trap tile in the middle of its floor, linked as a Palace links them.
     *
     * @return the housings
     */
    private static List<BlockPos> room(ServerLevel level, BlockPos o)
    {
        floor(level, o, -4, 8, -4, 4);
        for (int z = -4; z <= 4; z++)
        {
            for (int y = 0; y <= 4; y++)
            {
                boolean opening = Math.abs(z) <= 1 && y <= 2;
                boolean housing = Math.abs(z) <= 1 && y == 3;
                if (!opening && !housing)
                    level.setBlockAndUpdate(o.offset(4, y, z), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            }
        }
        var housings = new ArrayList<BlockPos>();
        for (int z = -1; z <= 1; z++)
        {
            var housing = o.offset(4, 3, z);
            level.setBlockAndUpdate(housing, PalaceContent.PORTCULLIS_HOUSING.defaultBlockState().setValue(PortcullisHousingBlock.FACING, Direction.EAST));
            housings.add(housing);
        }
        return housings;
    }

    private static void link(ServerLevel level, BlockPos tile, List<BlockPos> housings)
    {
        level.setBlockAndUpdate(tile, PalaceContent.TRAP_TILE.defaultBlockState());
        if (!(level.getBlockEntity(tile) instanceof PalaceTrapTile trap))
            throw new AssertionError("No trap tile entity at " + tile.toShortString());
        trap.link(housings);
    }

    private static boolean gateDown(MinecraftServer minecraft, List<BlockPos> housings)
    {
        var level = minecraft.overworld();
        for (var housing : housings)
        {
            var state = level.getBlockState(housing);
            if (!state.is(PalaceContent.PORTCULLIS_HOUSING) || state.getValue(PortcullisHousingBlock.PHASE) != PortcullisHousingBlock.Phase.DOWN)
                return false;
            for (int row = 1; row <= 3; row++)
            {
                if (!level.getBlockState(housing.below(row)).is(PalaceContent.PORTCULLIS))
                    return false;
            }
        }
        return true;
    }

    private static boolean gateUp(MinecraftServer minecraft, List<BlockPos> housings)
    {
        var level = minecraft.overworld();
        for (var housing : housings)
        {
            var state = level.getBlockState(housing);
            if (!state.is(PalaceContent.PORTCULLIS_HOUSING) || state.getValue(PortcullisHousingBlock.PHASE) != PortcullisHousingBlock.Phase.RAISED)
                return false;
            for (int row = 1; row <= 3; row++)
            {
                if (!level.getBlockState(housing.below(row)).isAir())
                    return false;
            }
        }
        return true;
    }

    /** Stepped on as a player, the tile drops the gate; an armour stand in the doorway is shoved out; the gate stays down, then winds back up. */
    private static void gateTrap(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = ROOMS;
        var tile = o.offset(0, -1, 0);
        var housings = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var placed = room(level, o);
            link(level, tile, placed);
            return placed;
        });
        var stand = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var armorStand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            armorStand.snapTo(o.getX() + 4.6, o.getY(), o.getZ() + 0.5, 90, 0);
            level.addFreshEntity(armorStand);
            return armorStand.getUUID();
        });
        look(server, "minecraft:overworld", o.getX() - 2.5, o.getY() + EYE_HEIGHT, o.getZ() + 0.5, o.getX() + 4.5, o.getY() + 1.5, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-gate-raised");

        // Step on the tile as a player: spectators never spring it
        server.runCommand("execute in minecraft:overworld run tp @a " + (tile.getX() + 0.5) + " " + (tile.getY() + 1) + " " + (tile.getZ() + 0.5) + " facing " + (o.getX() + 4.5) + " " + (o.getY() + 1.5) + " " + (o.getZ() + 0.5));
        server.runCommand("gamemode adventure @a");
        waitFor(context, server, "the gate to start down", minecraft -> minecraft.overworld().getBlockState(housings.get(1)).getValue(PortcullisHousingBlock.PHASE) != PortcullisHousingBlock.Phase.RAISED, WAIT_LIMIT);
        context.waitTicks(2);
        context.takeScreenshot("palace-gate-warning");
        waitFor(context, server, "the gate to fall across the doorway", minecraft -> gateDown(minecraft, housings), WAIT_LIMIT);
        server.runCommand("gamemode spectator @a");
        look(server, "minecraft:overworld", o.getX() - 2.5, o.getY() + EYE_HEIGHT, o.getZ() + 0.5, o.getX() + 4.5, o.getY() + 1.5, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-gate-down");
        look(server, "minecraft:overworld", o.getX() + 8.5, o.getY() + EYE_HEIGHT, o.getZ() + 3.5, o.getX() + 4.5, o.getY() + 1.5, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-gate-down-outside");

        double standX = server.computeOnServer(minecraft -> minecraft.overworld().getEntity(stand).getX());
        System.out.println("[Palace] the armour stand in the doorway stands at x " + standX + " after the gate fell at " + (o.getX() + 4.5));
        if (standX < o.getX() + 5.2)
            throw new AssertionError("The armour stand under the gate should be shoved out east, stands at x " + standX);
        expectHeard(List.of(PalaceSounds.TRAP_CLICK, PalaceSounds.PORTCULLIS_GRIND, PalaceSounds.PORTCULLIS_SLAM), "the gate trap");

        waitFor(context, server, "the gate to wind back up", minecraft -> gateUp(minecraft, housings), RAISE_LIMIT);
        expectHeard(List.of(PalaceSounds.PORTCULLIS_RAISE), "the gate rising");
        boolean armed = server.computeOnServer(minecraft -> minecraft.overworld().getBlockEntity(tile) instanceof PalaceTrapTile trap
                && trap.isArmed(minecraft.overworld().getGameTime()));
        if (armed)
            throw new AssertionError("The tile should stay quiet a while after its gate winds back up");
        server.runCommand("kill @e[type=minecraft:armor_stand]");
    }

    /** A trapped coffer standing on a linked tile drops the gate when a player opens it. */
    private static void trappedCoffer(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = ROOMS.offset(0, 0, 14);
        var chest = o.offset(-2, 0, 0);
        var housings = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var placed = room(level, o);
            link(level, chest.below(), placed);
            level.setBlockAndUpdate(chest, Blocks.TRAPPED_CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
            return placed;
        });
        server.runCommand("execute in minecraft:overworld run tp @a " + (chest.getX() + 2.5) + " " + chest.getY() + " " + (chest.getZ() + 0.5) + " facing " + (chest.getX() + 0.5) + " " + (chest.getY() + 0.5) + " " + (chest.getZ() + 0.5));
        server.runCommand("gamemode adventure @a");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var level = minecraft.overworld();
            var hit = new BlockHitResult(Vec3.atCenterOf(chest), Direction.EAST, chest, false);
            level.getBlockState(chest).useWithoutItem(level, player, hit);
        });
        waitFor(context, server, "the coffer to drop the gate", minecraft -> gateDown(minecraft, housings), WAIT_LIMIT);
        server.runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().closeContainer());
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        server.runCommand("gamemode spectator @a");
        look(server, "minecraft:overworld", o.getX() - 3.5, o.getY() + 2.2, o.getZ() + 2.5, o.getX() + 4.5, o.getY() + 1.2, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-coffer-sprung");
    }

    // The sentinel ----------------------------------------------------------------------------------------------------------------

    private static final BlockPos ARENA = new BlockPos(120, 150, 0);

    /**
     * Watched by a player, a sentinel stands still and keeps still; with the player's back turned it closes in; looked at again, it halts with a grind.
     */
    private static void sentinel(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = ARENA;
        var statue = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, -4, 24, -5, 5);
            var mob = VoidHeartEntities.SENTINEL_STATUE.create(level, EntitySpawnReason.COMMAND);
            mob.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, -90, 0);
            mob.setYHeadRot(-90);
            mob.setYBodyRot(-90);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            return mob.getUUID();
        });
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        server.runCommand("effect give @a minecraft:regeneration infinite 4 true");
        var stand = o.offset(16, 0, 0);
        String facingStatue = " facing " + (o.getX() + 0.5) + " " + (o.getY() + 1.5) + " " + (o.getZ() + 0.5);
        String facingAway = " facing " + (o.getX() + 40.5) + " " + (o.getY() + 1.5) + " " + (o.getZ() + 0.5);
        server.runCommand("execute in minecraft:overworld run tp @a " + (stand.getX() + 0.5) + " " + stand.getY() + " " + (stand.getZ() + 0.5) + facingStatue);
        server.runCommand("gamemode adventure @a");
        // The client sends back its own facing a tick or so after a teleport, so the server briefly sees the old one; let it settle first
        context.waitTicks(LOOK_SETTLE_TICKS);
        waitFor(context, server, "the watched sentinel to hold still", minecraft -> sentinel(minecraft, statue).isStill(), WAIT_LIMIT);
        var before = server.computeOnServer(minecraft -> sentinel(minecraft, statue).position());
        context.waitTicks(HELD_TICKS);
        var after = server.computeOnServer(minecraft -> sentinel(minecraft, statue).position());
        if (before.distanceTo(after) > 0.01)
            throw new AssertionError("A watched sentinel moved from " + before + " to " + after);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-sentinel-watched");

        server.runCommand("execute in minecraft:overworld run tp @a " + (stand.getX() + 0.5) + " " + stand.getY() + " " + (stand.getZ() + 0.5) + facingAway);
        waitFor(context, server, "the unwatched sentinel to close in", minecraft -> sentinel(minecraft, statue).position().distanceTo(before) > 6, WAIT_LIMIT);
        boolean stillWhileMoving = server.computeOnServer(minecraft -> sentinel(minecraft, statue).isStill());
        if (stillWhileMoving)
            throw new AssertionError("A sentinel no one watches should not count itself still");
        server.runCommand("execute in minecraft:overworld run tp @a " + (stand.getX() + 0.5) + " " + stand.getY() + " " + (stand.getZ() + 0.5) + facingStatue);
        waitFor(context, server, "the sentinel to halt when looked at", minecraft -> sentinel(minecraft, statue).isStill(), WAIT_LIMIT);
        context.waitTicks(LOOK_SETTLE_TICKS);
        waitFor(context, server, "the sentinel to stay halted", minecraft -> sentinel(minecraft, statue).isStill(), WAIT_LIMIT);
        var halted = server.computeOnServer(minecraft -> sentinel(minecraft, statue).position());
        context.waitTicks(HELD_TICKS);
        var stillThere = server.computeOnServer(minecraft -> sentinel(minecraft, statue).position());
        if (halted.distanceTo(stillThere) > 0.01)
            throw new AssertionError("A sentinel caught again moved from " + halted + " to " + stillThere);
        System.out.println("[Palace] the sentinel closed from " + before + " to " + halted + " while unwatched");
        settle(context, waitForChunks);
        context.takeScreenshot("palace-sentinel-closer");
        expectHeard(List.of(PalaceSounds.SENTINEL_GRIND), "the sentinel halting");
        server.runCommand("gamemode spectator @a");
        server.runCommand("kill @e[type=voidheart:sentinel_statue]");
    }

    private static SentinelStatue sentinel(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof SentinelStatue statue))
            throw new AssertionError("The sentinel is gone");
        return statue;
    }

    // The dungeon -----------------------------------------------------------------------------------------------------------------

    private static DungeonAddress find(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.PALACE, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            boolean floorTrap = plan.traps().stream().anyMatch(trap -> plan.grid().material(trap.x(), trap.y() + 1, trap.z()) == DungeonMaterial.AIR);
            boolean coffer = plan.chests().stream().anyMatch(chest -> plan.grid().material(chest[0], chest[1], chest[2]) == DungeonMaterial.TRAPPED_CHEST);
            if (floorTrap && coffer)
                return address;
        }
        throw new AssertionError("No Palace with a floor trap and a trapped coffer found");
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

    /** Every trap tile stands linked to its housings, every housing wound up, every trapped coffer filled from the theme's loot. */
    private static void checkHazardsPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var plan = VoidDungeons.plan(seed, address);
        var wrong = new ArrayList<String>();
        int housings = 0;
        for (var trap : plan.traps())
        {
            var pos = origin.offset(trap.x(), trap.y(), trap.z());
            if (!(level.getBlockEntity(pos) instanceof PalaceTrapTile tile))
            {
                wrong.add("trap tile at " + pos.toShortString() + " is " + level.getBlockState(pos));
                continue;
            }
            if (tile.housings().size() != trap.housings().size())
                wrong.add("trap tile at " + pos.toShortString() + " knows " + tile.housings().size() + " housings of " + trap.housings().size());
            for (var housing : trap.housings())
            {
                var at = origin.offset(housing[0], housing[1], housing[2]);
                var state = level.getBlockState(at);
                if (!state.is(PalaceContent.PORTCULLIS_HOUSING) || state.getValue(PortcullisHousingBlock.PHASE) != PortcullisHousingBlock.Phase.RAISED
                        || state.getValue(PortcullisHousingBlock.FACING) != Direction.values()[housing[3]])
                    wrong.add("housing at " + at.toShortString() + " is " + state);
                housings++;
            }
        }
        int coffers = 0;
        for (var chest : plan.chests())
        {
            if (plan.grid().material(chest[0], chest[1], chest[2]) != DungeonMaterial.TRAPPED_CHEST)
                continue;
            var pos = origin.offset(chest[0], chest[1], chest[2]);
            if (!level.getBlockState(pos).is(Blocks.TRAPPED_CHEST))
                wrong.add("coffer at " + pos.toShortString() + " is " + level.getBlockState(pos));
            else if (!(level.getBlockEntity(pos) instanceof RandomizableContainer container) || container.getLootTable() == null)
                wrong.add("coffer at " + pos.toShortString() + " holds no loot table");
            if (!level.getBlockState(pos.below()).is(PalaceContent.TRAP_TILE))
                wrong.add("under the coffer at " + pos.toShortString() + " is " + level.getBlockState(pos.below()));
            coffers++;
        }
        long sentinels = plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.SENTINEL_STATUE).count();
        System.out.println("[Palace] " + address + ": " + plan.traps().size() + " trap tiles, " + housings + " housing links, " + coffers + " trapped coffers, "
                + sentinels + " sentinels");
        if (!wrong.isEmpty())
            throw new AssertionError("Palace hazards out of place: " + wrong.subList(0, Math.min(20, wrong.size())));
    }

    /** From a floor trap, looking at one of its room's doorways; sprung, every gate of the room falls to the floor. */
    private static void dungeonGate(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        var plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        var trap = plan.traps().stream().filter(t -> plan.grid().material(t.x(), t.y() + 1, t.z()) == DungeonMaterial.AIR).findFirst().orElseThrow();
        var housing = trap.housings().get(1);
        double tx = origin.getX() + trap.x() + 0.5;
        double ty = origin.getY() + trap.y() + 1 + EYE_HEIGHT;
        double tz = origin.getZ() + trap.z() + 0.5;
        double hx = origin.getX() + housing[0] + 0.5;
        double hy = origin.getY() + housing[1] - 1.5;
        double hz = origin.getZ() + housing[2] + 0.5;
        look(server, "voidheart:dungeons", tx, ty, tz, hx, hy, hz);
        settle(context, waitForChunks);
        context.takeScreenshot("palace-dungeon-gate-raised");

        var tile = origin.offset(trap.x(), trap.y(), trap.z());
        server.runOnServer(minecraft -> PalaceTrapTileBlock.spring(VoidDungeons.level(minecraft), tile));
        waitFor(context, server, "the room's gates to fall", minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            for (var h : trap.housings())
            {
                var at = origin.offset(h[0], h[1], h[2]);
                if (level.getBlockState(at).getValue(PortcullisHousingBlock.PHASE) != PortcullisHousingBlock.Phase.DOWN)
                    return false;
            }
            return true;
        }, WAIT_LIMIT);
        var gaps = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var open = new ArrayList<String>();
            for (var h : trap.housings())
            {
                var at = origin.offset(h[0], h[1], h[2]);
                for (int row = 1; row <= 3; row++)
                {
                    if (!level.getBlockState(at.below(row)).is(PalaceContent.PORTCULLIS))
                        open.add(at.below(row).toShortString() + " is " + level.getBlockState(at.below(row)));
                }
            }
            return open;
        });
        if (!gaps.isEmpty())
            throw new AssertionError("Gates left gaps in a Palace's doorways: " + gaps.subList(0, Math.min(10, gaps.size())));
        settle(context, waitForChunks);
        context.takeScreenshot("palace-dungeon-gate-down");
    }

    /** One of the Palace's sentinels, as a player coming into its room would first see it. */
    private static void dungeonSentinel(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        var plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        var placement = plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.SENTINEL_STATUE).findFirst().orElse(null);
        if (placement == null)
            throw new AssertionError("The Palace " + address + " holds no sentinel");
        var facing = placement.surface();
        double sx = origin.getX() + placement.x() + 0.5;
        double sy = origin.getY() + placement.y();
        double sz = origin.getZ() + placement.z() + 0.5;
        look(server, "voidheart:dungeons", sx + facing.getStepX() * 5, sy + 2, sz + facing.getStepZ() * 5, sx, sy + 1.2, sz);
        settle(context, waitForChunks);
        // The plan's placement alone would let a Palace whose generation dropped the statue still reach the picture
        String standing = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var near = level.getEntitiesOfClass(SentinelStatue.class, new net.minecraft.world.phys.AABB(sx - 1.5, sy - 1, sz - 1.5, sx + 1.5, sy + 3, sz + 1.5));
            if (near.isEmpty())
                return "no sentinel stands at " + sx + " " + sy + " " + sz;
            float off = Math.abs(net.minecraft.util.Mth.wrapDegrees(near.getFirst().getYRot() - facing.toYRot()));
            return off > SENTINEL_FACING_SLACK ? "the sentinel at " + sx + " " + sy + " " + sz + " faces " + near.getFirst().getYRot() + ", not " + facing.toYRot() : null;
        });
        if (standing != null)
            throw new AssertionError(standing);
        context.takeScreenshot("palace-dungeon-sentinel");
    }

    // Helpers ---------------------------------------------------------------------------------------------------------------------

    private static void floor(ServerLevel level, BlockPos o, int fromX, int toX, int fromZ, int toZ)
    {
        for (int x = fromX; x <= toX; x++)
        {
            for (int z = fromZ; z <= toZ; z++)
                level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.CUT_SANDSTONE.defaultBlockState());
        }
    }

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
