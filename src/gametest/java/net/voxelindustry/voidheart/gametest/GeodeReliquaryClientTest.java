package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.SingingBlur;
import net.voxelindustry.voidheart.client.SingingSway;
import net.voxelindustry.voidheart.client.particle.geode.GeodeSparkleParticle;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.geode.GeodeClusterBlock;
import net.voxelindustry.voidheart.common.content.geode.GeodeContent;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.voxelindustry.voidheart.common.content.geode.SingingCrystalBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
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

/**
 * The Geode Reliquary's crystal acts as the brief says: a cluster gives one shard in its habit and never itself, a struck resonant point shatters
 * and sets off its neighbours in a chain, hurting what stands close, spikes cut a walker and spare a sneaker, and a singing crystal sings, sways
 * and blurs the view of whoever comes near. Its blocks are placed where the plan calls for them, its sounds resolve, and a tour of its rooms in
 * both layouts is captured for review.
 */
public class GeodeReliquaryClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 64;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final int CLIENT_CATCH_UP = 4;
    private static final int WAIT_LIMIT = 400;
    private static final double EYE_HEIGHT = 1.62;
    private static final int SOUND_DRAWS = 200;
    private static final BlockPos HAZARDS = new BlockPos(0, 150, 0);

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
            server.runCommand("gamerule natural_regeneration false");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            context.runOnClient(GeodeReliquaryClientTest::checkSoundsResolve);

            platform(server);
            waitForChunks.run();
            clusterDrops(server);
            resonantChain(context, server, waitForChunks);
            spikes(context, server, waitForChunks);
            singing(context, server, waitForChunks);
            sparkles(context, server, waitForChunks);
            singingPlacement(context, server, waitForChunks);
            expectHeard(List.of(GeodeContent.RESONANT_SHATTER, GeodeContent.SINGING_HUM), "the hazards");
            server.runCommand("kill @e[type=!player]");
            server.runCommand("gamemode spectator @a");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            // Every reliquary is buried: a harder one and a milder one
            var harder = find(seed, 4);
            var milder = find(seed, 2);
            server.runOnServer(minecraft -> checkPlaced(minecraft, harder, seed));
            server.runOnServer(minecraft -> checkPlaced(minecraft, milder, seed));
            tour(context, server, harder, seed, waitForChunks);
            expectHeard(List.of(GeodeContent.AMBIENT_LOOP), "the reliquary");
            tour(context, server, milder, seed, waitForChunks);

            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(23);
        for (var event : List.of(GeodeContent.AMBIENT_LOOP, GeodeContent.AMBIENT_MOOD, GeodeContent.AMBIENT_ADDITIONS, GeodeContent.RESONANT_RING,
                GeodeContent.RESONANT_SHATTER, GeodeContent.SINGING_HUM))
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
            System.out.println("[GeodeReliquary] " + event.location() + " plays from " + files.size() + " files");
        }
    }

    private static void expectHeard(List<SoundEvent> events, String where)
    {
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    // A floor of nouveau stone, walled on the north so screenshots have something behind them
    private static void platform(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = -4; x <= 44; x++)
            {
                for (int z = -6; z <= 6; z++)
                {
                    level.setBlockAndUpdate(HAZARDS.offset(x, -1, z), GeodeContent.MOSAIC_TILE.defaultBlockState());
                    for (int y = 0; y < 6; y++)
                        level.setBlockAndUpdate(HAZARDS.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
                for (int y = 0; y < 5; y++)
                    level.setBlockAndUpdate(HAZARDS.offset(x, y, -7), GeodeContent.NOUVEAU_STONE_BRICKS.defaultBlockState());
            }
        });
    }

    /**
     * A habited cluster gives one shard of its crystal in that habit, a plain one a plain shard, and neither gives the cluster.
     */
    private static void clusterDrops(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var searing = HAZARDS.offset(-2, 0, 4);
            var plain = HAZARDS.offset(-2, 0, -4);
            var cluster = GeodeContent.GEODE_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP);
            level.setBlockAndUpdate(searing, cluster.setValue(GeodeClusterBlock.CRYSTAL, GeodeCrystal.RUBRUM).setValue(GeodeClusterBlock.HABIT, CrystalHabit.SEARING));
            level.setBlockAndUpdate(plain, cluster.setValue(GeodeClusterBlock.CRYSTAL, GeodeCrystal.AZURIUM));
            level.destroyBlock(searing, true);
            level.destroyBlock(plain, true);

            var searingDrops = level.getEntitiesOfClass(ItemEntity.class, new AABB(searing).inflate(1.5));
            var plainDrops = level.getEntitiesOfClass(ItemEntity.class, new AABB(plain).inflate(1.5));
            expectOneShard(searingDrops, VoidHeartItems.RUBRUM_SHARD, CrystalHabit.SEARING, "the searing rubrum cluster");
            expectOneShard(plainDrops, VoidHeartItems.AZURIUM_SHARD, null, "the plain azurium cluster");
            searingDrops.forEach(ItemEntity::discard);
            plainDrops.forEach(ItemEntity::discard);
        });
    }

    private static void expectOneShard(List<ItemEntity> drops, net.minecraft.world.item.Item shard, CrystalHabit habit, String what)
    {
        int count = drops.stream().mapToInt(drop -> drop.getItem().getCount()).sum();
        if (drops.size() != 1 || count != 1 || !drops.getFirst().getItem().is(shard))
            throw new AssertionError(what + " dropped " + drops.stream().map(drop -> drop.getItem().toString()).toList() + " instead of one " + shard);
        var kept = drops.getFirst().getItem().get(VoidHeartDataComponents.CRYSTAL_HABIT);
        if (habit != kept && !(habit == null && (kept == null || !kept.isHabit())))
            throw new AssertionError(what + " dropped a shard of habit " + kept + " instead of " + habit);
    }

    /**
     * A hit beside the first of three resonant points four blocks apart shatters it, and the chain takes the next two a few ticks apart, while a
     * point out of reach stays. The husk struck beside the first takes the burst on top of the blow.
     */
    private static void resonantChain(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS.offset(6, 0, 0);
        BlockPos[] points = { o, o.offset(3, 0, 0), o.offset(6, 0, 0), o.offset(13, 0, 0) };
        UUID husk = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var resonant = GeodeContent.RESONANT_CRYSTAL.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP);
            for (int i = 0; i < points.length; i++)
                level.setBlockAndUpdate(points[i], resonant.setValue(GeodeClusterBlock.CRYSTAL, i % 2 == 0 ? GeodeCrystal.AZURIUM : GeodeCrystal.RUBRUM));
            return spawnHusk(level, o.offset(0, 0, 1));
        });
        look(server, "minecraft:overworld", o.getX() + 6.5, o.getY() + 2.5, o.getZ() + 6.5, o.getX() + 6.5, o.getY() + 0.5, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("geode-resonant-standing");

        float before = server.computeOnServer(minecraft -> ((LivingEntity) minecraft.overworld().getEntity(husk)).getHealth());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var victim = (LivingEntity) level.getEntity(husk);
            var attacker = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            attacker.snapTo(o.getX() - 3.5, o.getY(), o.getZ() + 1.5, 0, 0);
            level.addFreshEntity(attacker);
            victim.hurtServer(level, level.damageSources().mobAttack(attacker), 1);
            attacker.discard();
        });
        context.waitTicks(CLIENT_CATCH_UP);
        context.takeScreenshot("geode-resonant-shattering");
        waitFor(context, server, "the chain to reach the third point", minecraft -> minecraft.overworld().getBlockState(points[2]).isAir());
        context.takeScreenshot("geode-resonant-chain");
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int i = 0; i < 3; i++)
            {
                if (!level.getBlockState(points[i]).isAir())
                    throw new AssertionError("Resonant point " + i + " survived the chain");
            }
            if (!level.getBlockState(points[3]).is(GeodeContent.RESONANT_CRYSTAL))
                throw new AssertionError("The point out of reach shattered too");
            if (!level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(8)).isEmpty())
                throw new AssertionError("Shattered crystal left something behind");
        });
        float after = server.computeOnServer(minecraft -> ((LivingEntity) minecraft.overworld().getEntity(husk)).getHealth());
        System.out.println("[GeodeReliquary] husk beside the first point went from " + before + " to " + after + " health");
        // The blow alone takes under 1; the burst adds about 4 through a husk's armour and its hurt cooldown
        if (before - after < 3.5F)
            throw new AssertionError("The husk beside the first point lost only " + (before - after) + " health, without the burst");
        server.runCommand("kill @e[type=!player]");
    }

    /**
     * A player walking over spikes is cut and slowed; one sneaking over them is not.
     */
    private static void spikes(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS.offset(24, 0, 0);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = 0; x < 10; x++)
            {
                for (int z = -1; z <= 1; z++)
                    level.setBlockAndUpdate(o.offset(x, 0, z), GeodeContent.CRYSTAL_SPIKES.defaultBlockState()
                            .setValue(GeodeClusterBlock.CRYSTAL, (x + z) % 3 == 0 ? GeodeCrystal.RUBRUM : GeodeCrystal.AZURIUM));
            }
        });
        look(server, "minecraft:overworld", o.getX() - 3.5, o.getY() + 2.6, o.getZ() + 3.5, o.getX() + 4.5, o.getY(), o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("geode-spikes");

        server.runCommand("gamemode adventure @a");
        float sneaking = walkOver(context, server, o, true);
        float walking = walkOver(context, server, o, false);
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
        System.out.println("[GeodeReliquary] spikes took " + sneaking + " health sneaking and " + walking + " walking");
        if (sneaking > 0)
            throw new AssertionError("Sneaking over spikes still cut the player for " + sneaking);
        if (walking < 2)
            throw new AssertionError("Walking over spikes only took " + walking + " health");
        server.runCommand("effect give @a minecraft:instant_health 1 10 true");
    }

    private static float walkOver(ClientGameTestContext context, TestServerContext server, BlockPos o, boolean sneak)
    {
        server.runCommand("effect give @a minecraft:instant_health 1 10 true");
        // Start two blocks short of the spikes, crouched before the first step when sneaking
        server.runCommand("tp @a " + (o.getX() - 1.5) + " " + o.getY() + " " + (o.getZ() + 0.5) + " -90 10");
        if (sneak)
            context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(20);
        float before = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
        context.getInput().holdKeyFor(options -> options.keyUp, 50);
        context.waitTicks(5);
        if (!sneak)
            context.takeScreenshot("geode-spikes-walked");
        float after = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
        // Let go of Shift only once off the spikes, or the last drift cuts
        server.runCommand("tp @a " + (o.getX() - 1.5) + " " + o.getY() + " " + (o.getZ() + 0.5));
        context.waitTicks(5);
        if (sneak)
            context.getInput().releaseKey(options -> options.keyShift);
        return before - after;
    }

    /**
     * A singing crystal hums and steps its light while a player is near, sways and blurs that player's view, and stays dark and still once they
     * are far.
     */
    private static void singing(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS.offset(38, 0, 0);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lower = GeodeContent.SINGING_CRYSTAL.defaultBlockState().setValue(SingingCrystalBlock.CRYSTAL, GeodeCrystal.AZURIUM);
            level.setBlockAndUpdate(o, lower);
            level.setBlockAndUpdate(o.above(), lower.setValue(SingingCrystalBlock.HALF, DoubleBlockHalf.UPPER));
        });
        server.runCommand("time set midnight");
        server.runCommand("gamemode adventure @a");
        look(server, "minecraft:overworld", o.getX() - 2.5, o.getY() + EYE_HEIGHT, o.getZ() + 1.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        settle(context, waitForChunks);

        int maxPulse = 0;
        float maxSway = 0;
        float maxBlur = 0;
        int shots = 0;
        for (int tick = 0; tick < 160; tick++)
        {
            context.waitTick();
            int pulse = server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(o).getValue(SingingCrystalBlock.PULSE));
            maxPulse = Math.max(maxPulse, pulse);
            maxSway = Math.max(maxSway, context.computeOnClient(minecraft -> SingingSway.strength(1)));
            maxBlur = Math.max(maxBlur, context.computeOnClient(minecraft -> SingingBlur.lastBlur()));
            if (shots < 3 && tick > 30 && tick % 30 == 0)
                context.takeScreenshot("geode-singing-" + shots++);
        }
        System.out.println("[GeodeReliquary] singing up close: pulse up to " + maxPulse + ", sway up to " + maxSway + ", blur up to " + maxBlur);
        if (maxPulse < SingingCrystalBlock.PULSE.getPossibleValues().size() - 1)
            throw new AssertionError("The singing crystal never reached its brightest step, only " + maxPulse);
        if (maxSway < 0.3F)
            throw new AssertionError("The song barely took the player: sway " + maxSway);
        if (maxBlur <= 0)
            throw new AssertionError("The view never blurred beside a singing crystal");

        look(server, "minecraft:overworld", o.getX() - 20.5, o.getY() + EYE_HEIGHT, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        context.waitTicks(120);
        int farPulse = 0;
        for (int tick = 0; tick < 80; tick++)
        {
            context.waitTick();
            farPulse = Math.max(farPulse, server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(o).getValue(SingingCrystalBlock.PULSE)));
        }
        float farSway = context.computeOnClient(minecraft -> SingingSway.strength(1));
        if (farPulse != 0 || farSway > 0.01F)
            throw new AssertionError("The crystal kept singing to a player 20 blocks off: pulse " + farPulse + ", sway " + farSway);
        server.runCommand("gamemode spectator @a");
        server.runCommand("time set noon");
    }

    /** Clusters at night throw off sparkles, captured while one shines. */
    private static void sparkles(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HAZARDS.offset(30, 0, -5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = 0; x < 6; x++)
            {
                level.setBlockAndUpdate(o.offset(x, 0, 0), GeodeContent.GEODE_RIND.defaultBlockState());
                level.setBlockAndUpdate(o.offset(x, 1, 0), GeodeContent.GEODE_CLUSTER.defaultBlockState()
                        .setValue(AmethystClusterBlock.FACING, Direction.UP)
                        .setValue(GeodeClusterBlock.CRYSTAL, x % 2 == 0 ? GeodeCrystal.AZURIUM : GeodeCrystal.RUBRUM)
                        .setValue(GeodeClusterBlock.HABIT, x == 0 ? CrystalHabit.CLEAR : x == 1 ? CrystalHabit.STILL : CrystalHabit.PLAIN));
            }
        });
        server.runCommand("time set midnight");
        look(server, "minecraft:overworld", o.getX() + 2.5, o.getY() + 2, o.getZ() + 4.5, o.getX() + 2.5, o.getY() + 1, o.getZ());
        settle(context, waitForChunks);
        int before = context.computeOnClient(minecraft -> GeodeSparkleParticle.spawned());
        for (int tick = 0; tick < WAIT_LIMIT && context.computeOnClient(minecraft -> GeodeSparkleParticle.spawned()) == before; tick++)
            context.waitTick();
        if (context.computeOnClient(minecraft -> GeodeSparkleParticle.spawned()) == before)
            throw new AssertionError("No sparkle off the clusters in " + WAIT_LIMIT + " ticks");
        context.waitTicks(2);
        context.takeScreenshot("geode-sparkles");
        server.runCommand("time set noon");
    }

    /** A singing crystal set down from its item stands both halves tall. */
    private static void singingPlacement(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var floor = HAZARDS.offset(2, -1, 5);
        server.runCommand("gamemode creative @a");
        server.runCommand("item replace entity @a weapon.mainhand with voidheart:singing_crystal");
        // Standing on the floor two blocks off, so nothing moves the aim before the click
        look(server, "minecraft:overworld", floor.getX() + 0.5, floor.getY() + 1 + EYE_HEIGHT, floor.getZ() - 1.5, floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("geode-singing-placing");
        context.getInput().pressKey(options -> options.keyUse);
        waitFor(context, server, "the singing crystal to be placed", minecraft -> minecraft.overworld().getBlockState(floor.above()).is(GeodeContent.SINGING_CRYSTAL));
        context.waitTicks(CLIENT_CATCH_UP);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lower = level.getBlockState(floor.above());
            var upper = level.getBlockState(floor.above(2));
            if (lower.getValue(SingingCrystalBlock.HALF) != DoubleBlockHalf.LOWER || !upper.is(GeodeContent.SINGING_CRYSTAL)
                || upper.getValue(SingingCrystalBlock.HALF) != DoubleBlockHalf.UPPER)
                throw new AssertionError("A placed singing crystal stands as " + lower + " under " + upper);
            level.setBlockAndUpdate(floor.above(2), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(floor.above(), Blocks.AIR.defaultBlockState());
        });
        server.runCommand("clear @a");
        server.runCommand("gamemode spectator @a");
    }

    private static UUID spawnHusk(ServerLevel level, BlockPos at)
    {
        var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90, 0);
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        return husk.getUUID();
    }

    private static DungeonAddress find(long seed, int difficulty)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.GEODE, difficulty, index);
            if (DungeonBlueprint.of(seed, address).layout() != DungeonLayout.BURIED)
                throw new AssertionError(address + " is not buried");
            return address;
        }
        throw new AssertionError("No Geode Reliquary found");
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
     * Every crystal cell of the plan is that crystal in the world, of the planned kind and turned the planned way, and every singing crystal stands
     * with both halves.
     */
    private static void checkPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var grid = VoidDungeons.plan(seed, address).grid();
        int edge = address.size().edge();
        int clusters = 0;
        int singing = 0;
        var wrong = new ArrayList<String>();
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    var material = grid.material(x, y, z);
                    var state = level.getBlockState(origin.offset(x, y, z));
                    switch (material)
                    {
                        case CLUSTER_AZURIUM, CLUSTER_RUBRUM, CLUSTER_AZURIUM_HABITED, CLUSTER_RUBRUM_HABITED ->
                        {
                            clusters++;
                            var crystal = material.name().contains("AZURIUM") ? GeodeCrystal.AZURIUM : GeodeCrystal.RUBRUM;
                            boolean habited = material.name().endsWith("HABITED");
                            if (!state.is(GeodeContent.GEODE_CLUSTER) || state.getValue(GeodeClusterBlock.CRYSTAL) != crystal
                                || state.getValue(AmethystClusterBlock.FACING) != DungeonCell.facing(grid.cell(x, y, z))
                                || habited != state.getValue(GeodeClusterBlock.HABIT).isHabit())
                                wrong.add(material + " at " + x + " " + y + " " + z + " is " + state);
                        }
                        case SINGING_AZURIUM, SINGING_RUBRUM ->
                        {
                            singing++;
                            if (!state.is(GeodeContent.SINGING_CRYSTAL))
                                wrong.add(material + " at " + x + " " + y + " " + z + " is " + state);
                            else
                            {
                                boolean top = state.getValue(SingingCrystalBlock.HALF) == DoubleBlockHalf.UPPER;
                                var partner = level.getBlockState(origin.offset(x, top ? y - 1 : y + 1, z));
                                if (!partner.is(GeodeContent.SINGING_CRYSTAL))
                                    wrong.add("singing crystal at " + x + " " + y + " " + z + " without its other half");
                            }
                        }
                        case RESONANT_AZURIUM, RESONANT_RUBRUM ->
                        {
                            if (!state.is(GeodeContent.RESONANT_CRYSTAL))
                                wrong.add(material + " at " + x + " " + y + " " + z + " is " + state);
                        }
                        case SPIKES_AZURIUM, SPIKES_RUBRUM ->
                        {
                            if (!state.is(GeodeContent.CRYSTAL_SPIKES))
                                wrong.add(material + " at " + x + " " + y + " " + z + " is " + state);
                        }
                        default ->
                        {
                        }
                    }
                }
            }
        }
        System.out.println("[GeodeReliquary] " + address + ": " + clusters + " clusters, " + singing + " singing halves placed");
        if (!wrong.isEmpty())
            throw new AssertionError(wrong.size() + " crystals not as planned, first: " + wrong.subList(0, Math.min(10, wrong.size())));
    }

    private static void tour(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        DungeonPlan plan = VoidDungeons.plan(seed, address);
        var origin = address.origin();
        var name = "geode-d" + plan.blueprint().difficulty();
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

        // The largest geode's hollow, from its middle
        var grid = plan.grid();
        int[] best = null;
        int bestCount = 0;
        int edge = address.size().edge();
        for (int y = 2; y < edge - 2; y += 2)
        {
            for (int z = 2; z < edge - 2; z += 2)
            {
                for (int x = 2; x < edge - 2; x += 2)
                {
                    if (!grid.material(x, y, z).isOpen())
                        continue;
                    int count = 0;
                    for (int dx = -4; dx <= 4; dx += 2)
                        for (int dy = -4; dy <= 4; dy += 2)
                            for (int dz = -4; dz <= 4; dz += 2)
                                if (grid.material(x + dx, y + dy, z + dz) == DungeonMaterial.GEODE_RIND)
                                    count++;
                    if (count > bestCount)
                    {
                        bestCount = count;
                        best = new int[] { x, y, z };
                    }
                }
            }
        }
        if (best != null)
        {
            for (int turn = 0; turn < 2; turn++)
            {
                double tx = origin.getX() + best[0] + (turn == 0 ? 6 : -6);
                look(server, origin.getX() + best[0] + 0.5, origin.getY() + best[1] + 0.5, origin.getZ() + best[2] + 0.5, tx, origin.getY() + best[1], origin.getZ() + best[2] + 2);
                settle(context, waitForChunks);
                context.takeScreenshot(name + "-geode-" + turn);
            }
        }

        // A passage through a geode: a resonant point set in its wall, seen from across the passage
        tunnels:
        for (int y = 2; y < edge - 2; y++)
        {
            for (int z = 2; z < edge - 2; z++)
            {
                for (int x = 2; x < edge - 2; x++)
                {
                    var material = grid.material(x, y, z);
                    var facing = DungeonCell.facing(grid.cell(x, y, z));
                    if ((material != DungeonMaterial.RESONANT_AZURIUM && material != DungeonMaterial.RESONANT_RUBRUM) || !facing.getAxis().isHorizontal())
                        continue;
                    double ex = origin.getX() + x + 0.5 + facing.getStepX() * 3 + facing.getClockWise().getStepX() * 0.5;
                    double ez = origin.getZ() + z + 0.5 + facing.getStepZ() * 3 + facing.getClockWise().getStepZ() * 0.5;
                    look(server, ex, origin.getY() + y + 0.2, ez, origin.getX() + x + 0.5 - facing.getClockWise().getStepX() * 2, origin.getY() + y + 0.5,
                            origin.getZ() + z + 0.5 - facing.getClockWise().getStepZ() * 2);
                    settle(context, waitForChunks);
                    context.takeScreenshot(name + "-tunnel");
                    break tunnels;
                }
            }
        }

        var overlook = origin.offset(edge * 3 / 4, edge * 2 / 3, edge * 3 / 4);
        look(server, overlook.getX(), overlook.getY(), overlook.getZ(), origin.getX() + centre / 2, origin.getY() + centre / 2, origin.getZ() + centre / 2);
        settle(context, waitForChunks);
        context.takeScreenshot(name + "-overview");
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

    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        // tp turns the feet toward the target, so the target is lowered by as much to put it in front of the eyes
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + (targetY - EYE_HEIGHT) + " " + targetZ);
    }
}
