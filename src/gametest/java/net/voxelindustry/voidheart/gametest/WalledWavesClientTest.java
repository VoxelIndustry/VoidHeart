package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.BatterGoal;
import net.voxelindustry.voidheart.common.content.mob.Battering;
import net.voxelindustry.voidheart.common.content.underway.KeyDefence;
import net.voxelindustry.voidheart.common.content.underway.UnderwayKeyEntity;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * No wall keeps a wave from what it is sent at: mobs of every way of moving batter through cobblestone built round a hatch's key, come up inside a wall
 * nothing breaks, leave blocks be where mobs may not grief, and still come with the hatch room's floor built over.
 */
public class WalledWavesClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int FLOOR = UnderwayLevels.HATCH_FLOOR;
    /** Clear of the seven blocks the key's shield takes up. */
    private static final int KEY_WALL    = 6;
    private static final int MOBS_FROM   = 9;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");

            server.runCommand("execute as @a run voidheart underway hatch station");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            setKey(server);
            for (EntityType<? extends Mob> type : List.of(VoidHeartEntities.VOID_SKELETON, VoidHeartEntities.CENTURION, VoidHeartEntities.EYE_MAW,
                    VoidHeartEntities.MALIGNANT_BOULDER, VoidHeartEntities.WRAITH))
                reachesKey(context, server, type, Blocks.COBBLESTONE, 1200);
            reachesKey(context, server, VoidHeartEntities.VOID_GHOUL, Blocks.BEDROCK, Battering.RESURFACE_TICKS + 900);

            server.runCommand("gamerule mob_griefing false");
            reachesKey(context, server, VoidHeartEntities.VOID_SKELETON, Blocks.COBBLESTONE, Battering.RESURFACE_TICKS + 900);
            server.runOnServer(minecraft -> expect(standing(minecraft, key(minecraft), KEY_WALL, Blocks.COBBLESTONE) == walled,
                    "Mobs that may not grief broke the wall round the key"));
            server.runCommand("gamerule mob_griefing true");
            wavesComeToAFilledRoom(context, server);

            server.runCommand("effect clear @a");
        }
    }

    /** How many blocks the last wall was made of. */
    private static int walled;

    private static void setKey(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var fort = UnderwayPlans.fort(level.getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ()));
            var key = VoidHeartEntities.UNDERWAY_KEY.create(level, EntitySpawnReason.COMMAND);
            key.snapTo(new Vec3(fort.hatchX() + DistrictPos.CELL / 2.0, FLOOR + 1, fort.hatchZ() + DistrictPos.CELL / 2.0));
            level.addFreshEntity(key);
            clear(level, new AABB(key.position(), key.position()).inflate(40));
        });
    }

    /** Takes away every mob but what is being defended. */
    private static void clear(ServerLevel level, AABB round)
    {
        level.getEntitiesOfClass(Mob.class, round, mob -> !(mob instanceof UnderwayKeyEntity)).forEach(Mob::discard);
    }

    private static UnderwayKeyEntity key(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var keys = player.level().getEntitiesOfClass(UnderwayKeyEntity.class, player.getBoundingBox().inflate(48));
        expect(!keys.isEmpty(), "The key is gone");
        return keys.getFirst();
    }

    /** Walls the key in, sends one mob at it from outside and waits for its first blow on the shield. */
    private static void reachesKey(ClientGameTestContext context, TestServerContext server, EntityType<? extends Mob> type, Block wall, int within)
    {
        String name = type.toShortString() + " shut out by " + wall.getName().getString();
        server.runOnServer(minecraft ->
        {
            // A fresh key each time, its shield whole, charging before its first wave is due
            clear(VoidDaedalus.level(minecraft), key(minecraft).getBoundingBox().inflate(40));
            key(minecraft).discard();
        });
        context.waitTicks(1);
        setKey(server);
        context.waitTicks(1);
        server.runOnServer(minecraft ->
        {
            var key = key(minecraft);
            var level = VoidDaedalus.level(minecraft);
            walled = wall(level, key, KEY_WALL, pos -> wall);
            var player = player(minecraft);
            player.teleportTo(key.getX() + 0.1, FLOOR + 3, key.getZ() - 1);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            var mob = type.create(level, EntitySpawnReason.COMMAND);
            var from = freeSpot(level, mob, key);
            mob.snapTo(from);
            mob.setPersistenceRequired();
            mob.addTag("walled_out");
            level.addFreshEntity(mob);
            mob.setTarget(key);
            BatterGoal.attach(mob, key);
        });
        waitFor(context, server, within, () -> name + " never struck the key: " + server.computeOnServer(WalledWavesClientTest::where), minecraft ->
        {
            var key = key(minecraft);
            // Its waves are held off, so the blow is the lone mob's
            key.skipTo(0);
            loneMobs(minecraft).forEach(mob -> mob.setTarget(key));
            return key.panes() != KeyDefence.ALL_PANES;
        });
        context.takeScreenshot("walled-key-" + type.toShortString() + "-" + wall.getDescriptionId().replaceAll(".*\\.", ""));
    }

    private static List<Mob> loneMobs(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64), mob -> mob.entityTags().contains("walled_out"));
    }

    private static String where(MinecraftServer minecraft)
    {
        return key(minecraft).position() + ", mobs " + loneMobs(minecraft).stream().map(mob -> mob.position() + " " + mob.getTarget()).toList()
               + ", wall " + standing(minecraft, key(minecraft), KEY_WALL, Blocks.COBBLESTONE) + " of " + walled;
    }

    private static Vec3 freeSpot(ServerLevel level, Mob mob, LivingEntity key)
    {
        for (int far = MOBS_FROM; far <= 11; far++)
            for (int along = 0; along <= far; along++)
                for (int side : new int[] { 1, -1 })
                    for (boolean onX : new boolean[] { true, false })
                    {
                        var spot = new Vec3(Math.floor(key.getX()) + 0.5 + (onX ? far * side : along), FLOOR + 1, Math.floor(key.getZ()) + 0.5 + (onX ? along : far * side));
                        if (level.noCollision(mob.getDimensions(mob.getPose()).makeBoundingBox(spot)) && !level.getBlockState(BlockPos.containing(spot).below()).isAir())
                            return spot;
                    }
        throw new AssertionError("No free spot outside the wall");
    }

    /** Raises a square wall round something from its floor to the ceiling, filling only what is free. @return the blocks it took */
    private static int wall(ServerLevel level, LivingEntity round, int out, Function<BlockPos, Block> of)
    {
        int laid = 0;
        for (var pos : ring(round, out))
            for (int up = 0; up < 8; up++)
            {
                var at = pos.above(up);
                var state = level.getBlockState(at);
                if (!state.isAir() && !state.is(Blocks.COBBLESTONE) && !state.is(Blocks.BEDROCK))
                    continue;
                level.setBlockAndUpdate(at, of.apply(at).defaultBlockState());
                laid++;
            }
        return laid;
    }

    private static List<BlockPos> ring(LivingEntity round, int out)
    {
        var ring = new ArrayList<BlockPos>();
        var middle = round.blockPosition();
        for (int dx = -out; dx <= out; dx++)
            for (int dz = -out; dz <= out; dz++)
                if (Math.max(Math.abs(dx), Math.abs(dz)) == out)
                    ring.add(middle.offset(dx, 0, dz));
        return ring;
    }

    private static int standing(MinecraftServer minecraft, LivingEntity round, int out, Block of)
    {
        int standing = 0;
        for (var pos : ring(round, out))
            for (int up = 0; up < 8; up++)
                if (round.level().getBlockState(pos.above(up)).is(of))
                    standing++;
        return standing;
    }

    /** With every free block round the key filled as far as a wave may come from, it comes all the same. */
    private static void wavesComeToAFilledRoom(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var key = key(minecraft);
            var level = VoidDaedalus.level(minecraft);
            clear(level, key.getBoundingBox().inflate(40));
            for (int out = KEY_WALL; out <= 19; out++)
                for (var pos : ring(key, out))
                    for (int up = 0; up < 8; up++)
                        if (level.getBlockState(pos.above(up)).isAir())
                            level.setBlock(pos.above(up), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            key.callWave();
            var wave = level.getEntitiesOfClass(Mob.class, key.getBoundingBox().inflate(40), mob -> mob.entityTags().contains("voidheart_hatch_wave"));
            expect(!wave.isEmpty(), "Filling the hatch room kept the wave away");
            expect(wave.stream().anyMatch(mob -> mob.getTarget() == key), "No mob of the wave in a filled room goes for the key");
        });
        waitFor(context, server, 1200, "The wave in a filled room never struck the key", minecraft -> key(minecraft).panes() != KeyDefence.ALL_PANES);
    }
}
