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
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.geode.GeodeClusterBlock;
import net.voxelindustry.voidheart.common.content.geode.GeodeContent;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.voxelindustry.voidheart.common.content.geode.Peacock;
import net.voxelindustry.voidheart.common.content.geode.PeacockGem;
import net.voxelindustry.voidheart.common.content.geode.PeacockTrain;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.geode.GeodeCrystal.AZURIUM;
import static net.voxelindustry.voidheart.common.content.geode.GeodeCrystal.RUBRUM;

/**
 * The Geode Reliquary's Peacock: its poses bare, with a full train, fanning and grazing; a cluster beside it grazed into a gem of its crystal, and
 * clusters a few blocks off walked to and grazed in turn; a blow on its train knocking a gem loose as a shard while one from the front does not;
 * a full train fanned at a pig, the gems flying and the resonant crystal around ringing apart; a player close by sending it running; what it drops,
 * the shards it carried among them; and in a real Geode Reliquary, one standing where its plan puts it.
 */
public class PeacockClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
    private static final Identifier HELD = Identifier.fromNamespaceAndPath(MODID, "test_held_still");
    private static final List<GeodeCrystal> FULL = List.of(AZURIUM, RUBRUM, AZURIUM, AZURIUM, RUBRUM, AZURIUM);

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
            server.runCommand("difficulty normal");
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("gamerule spawn_mobs false");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            context.runOnClient(PeacockClientTest::checkSoundsResolve);

            poses(context, server, waitForChunks);
            grazing(context, server, waitForChunks);
            blows(context, server, waitForChunks);
            volley(context, server, waitForChunks);
            flight(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(VoidHeartSounds.PEACOCK_GRAZE, VoidHeartSounds.PEACOCK_FAN, VoidHeartSounds.PEACOCK_VOLLEY, VoidHeartSounds.PEACOCK_GEM_LOOSE,
                    VoidHeartSounds.PEACOCK_GEM_HIT), "the Peacock's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inReliquary(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.PEACOCK.ambient(), VoidHeartSounds.PEACOCK.hurt(), VoidHeartSounds.PEACOCK.death(), VoidHeartSounds.PEACOCK.step(),
                VoidHeartSounds.PEACOCK_GRAZE, VoidHeartSounds.PEACOCK_FAN, VoidHeartSounds.PEACOCK_VOLLEY, VoidHeartSounds.PEACOCK_GEM_LOOSE,
                VoidHeartSounds.PEACOCK_PECK, VoidHeartSounds.PEACOCK_GEM_HIT);
    }

    private static void checkSoundsResolve(Minecraft minecraft)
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

    // Benches ------------------------------------------------------------------------------------------------------------------------

    /** A floor of the given block round o, open up to height. */
    private static void pad(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1, int height, Block floor)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), floor.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static void cluster(ServerLevel level, BlockPos at, GeodeCrystal crystal)
    {
        level.setBlockAndUpdate(at, GeodeContent.GEODE_CLUSTER.defaultBlockState().setValue(GeodeClusterBlock.CRYSTAL, crystal)
                .setValue(AmethystClusterBlock.FACING, Direction.UP));
    }

    /** A Peacock standing at the middle of o's block facing south, held still if asked. */
    private static Peacock peacock(ServerLevel level, BlockPos o, boolean held)
    {
        var peacock = VoidHeartEntities.PEACOCK.create(level, EntitySpawnReason.COMMAND);
        if (peacock == null)
            throw new AssertionError("No Peacock could be made");
        peacock.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
        face(peacock, 0);
        if (held)
            peacock.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        peacock.setPersistenceRequired();
        level.addFreshEntity(peacock);
        return peacock;
    }

    private static Peacock face(Peacock peacock, float yaw)
    {
        peacock.setYRot(yaw);
        peacock.setYBodyRot(yaw);
        peacock.setYHeadRot(yaw);
        return peacock;
    }

    private static Peacock find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Peacock peacock))
            throw new AssertionError("The Peacock " + id + " is gone");
        return peacock;
    }

    private static Peacock findOnClient(Minecraft minecraft, int id)
    {
        if (!(minecraft.level.getEntity(id) instanceof Peacock peacock))
            throw new AssertionError("The client never saw the Peacock " + id);
        return peacock;
    }

    private static int pig(ServerLevel level, double x, double y, double z)
    {
        var pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(x, y, z, 0, 0);
        pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pig.setPersistenceRequired();
        level.addFreshEntity(pig);
        return pig.getId();
    }

    private static int countItems(ServerLevel level, AABB box, net.minecraft.world.item.Item item)
    {
        return level.getEntitiesOfClass(ItemEntity.class, box).stream().filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    // Poses ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POSES = new BlockPos(500, 150, 0);

    private static void poses(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POSES;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -6, 6, -8, 8, 5, Blocks.SMOOTH_QUARTZ);
            return peacock(level, o, true).getId();
        });
        Runnable front = () -> look(server, o.getX() + 3.5, o.getY() + 2.6, o.getZ() + 5.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        Runnable side = () -> look(server, o.getX() - 6.0, o.getY() + 2.4, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        Runnable back = () -> look(server, o.getX() + 2.5, o.getY() + 3.0, o.getZ() - 6.0, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        front.run();
        settle(context, waitForChunks);
        context.takeScreenshot("peacock-bare");
        side.run();
        context.waitTicks(5);
        context.takeScreenshot("peacock-bare-side");

        server.runOnServer(minecraft -> find(minecraft, id).setTrain(FULL));
        context.waitTicks(5);
        context.takeScreenshot("peacock-full-side");
        back.run();
        context.waitTicks(5);
        context.takeScreenshot("peacock-full-back");

        // Fanned with nothing to throw at: the gems fly straight ahead
        server.runOnServer(minecraft ->
        {
            if (!face(find(minecraft, id), 0).startFan())
                throw new AssertionError("A Peacock with a full train should fan");
        });
        context.waitFor(minecraft -> findOnClient(minecraft, id).fanTicks() >= PeacockTrain.FAN_WINDUP - 4, WAIT_LIMIT);
        context.takeScreenshot("peacock-fanned-back");
        front.run();
        context.waitTicks(1);
        context.takeScreenshot("peacock-fanned-front");
        waitFor(context, server, "the fan to fold", minecraft -> find(minecraft, id).fanTicks() == 0);

        // Grazing a cluster set beside its beak
        side.run();
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            cluster(level, o.offset(0, 0, 2), AZURIUM);
            var peacock = find(minecraft, id);
            peacock.startGraze(o.offset(0, 0, 2));
        });
        context.waitFor(minecraft -> findOnClient(minecraft, id).grazeTicks() >= 6, WAIT_LIMIT);
        context.takeScreenshot("peacock-grazing");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // Grazing --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos GRAZE = new BlockPos(560, 150, 0);

    /** A cluster within reach grazed where it stands; then clusters a few blocks off walked to and grazed, each a gem of its own crystal. */
    private static void grazing(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = GRAZE;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -8, 8, -8, 8, 5, Blocks.SMOOTH_QUARTZ);
            cluster(level, o.offset(1, 0, 1), RUBRUM);
            return peacock(level, o, false).getId();
        });
        look(server, o.getX() + 0.5, o.getY() + 9, o.getZ() + 9, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
        settle(context, waitForChunks);
        waitFor(context, server, "the cluster beside it to be grazed", minecraft -> find(minecraft, id).gems().size() == 1);
        var first = server.computeOnServer(minecraft -> List.of(find(minecraft, id).gems(), minecraft.overworld().getBlockState(o.offset(1, 0, 1)).isAir()));
        System.out.println("[Peacock] grazed the cluster beside it: train " + first.get(0) + ", the cluster gone " + first.get(1));
        if (!first.get(0).equals(List.of(RUBRUM)) || !(boolean) first.get(1))
            throw new AssertionError("The cluster beside it should become a rubrum gem in its train, the train is " + first.get(0));

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            cluster(level, o.offset(6, 0, 3), AZURIUM);
            cluster(level, o.offset(-5, 0, -6), AZURIUM);
        });
        long start = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        waitFor(context, server, "it to walk to the other clusters and graze them", minecraft -> find(minecraft, id).gems().size() == 3);
        long took = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - start;
        var train = server.computeOnServer(minecraft -> find(minecraft, id).gems());
        System.out.println("[Peacock] walked to and grazed two clusters in " + took + " ticks: train " + train);
        if (!train.equals(List.of(RUBRUM, AZURIUM, AZURIUM)))
            throw new AssertionError("Its train should hold the three gems in the order grazed: " + train);
        context.takeScreenshot("peacock-grazed-three");
        server.runCommand("kill @e[type=!player]");
    }

    // Blows ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos BLOWS = new BlockPos(620, 150, 0);

    /** A blow from behind lands on the train and knocks its last gem loose as a shard; a blow from before it does not. */
    private static void blows(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = BLOWS;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -5, 5, -5, 5, 5, Blocks.SMOOTH_QUARTZ);
            var peacock = peacock(level, o, true);
            peacock.setTrain(List.of(AZURIUM, AZURIUM, RUBRUM));
            return peacock.getId();
        });
        // The player stands behind it, to the north, where its train trails
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() - 3.5, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 0.5);
        settle(context, waitForChunks);
        var behind = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var peacock = face(find(minecraft, id), 0);
            peacock.damageCooldownTime = 0;
            peacock.hurtServer(level, level.damageSources().playerAttack(player), 2);
            return new Object[] { peacock.gems(), countItems(level, new AABB(o).inflate(6), VoidHeartItems.RUBRUM_SHARD) };
        });
        context.waitTicks(10);
        context.takeScreenshot("peacock-gem-loose");
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 0.5);
        context.waitTicks(5);
        var before = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var peacock = face(find(minecraft, id), 0);
            peacock.damageCooldownTime = 0;
            peacock.hurtServer(level, level.damageSources().playerAttack(player), 2);
            return peacock.gems();
        });
        System.out.println("[Peacock] a blow from behind left its train " + behind[0] + " and dropped " + behind[1] + " rubrum shards; one from before it left " + before);
        if (!behind[0].equals(List.of(AZURIUM, AZURIUM)) || (int) behind[1] != 1)
            throw new AssertionError("A blow on its train should knock the last gem loose as a shard: " + behind[0] + ", " + behind[1] + " shards");
        if (!before.equals(List.of(AZURIUM, AZURIUM)))
            throw new AssertionError("A blow from before it should leave its train whole: " + before);
        server.runCommand("kill @e[type=!player]");
    }

    // The volley -----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos VOLLEY = new BlockPos(680, 150, 0);

    /** Fanned at a pig: six gems fly and strike it, its train is bare after, and the resonant crystal round it rings apart. */
    private static void volley(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = VOLLEY;
        arrive(context, server, waitForChunks, o.offset(0, 0, 4));
        var resonant = o.offset(-3, 0, -2);
        var far = o.offset(-3, 0, -12);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -6, 6, -14, 12, 5, Blocks.SMOOTH_QUARTZ);
            level.setBlockAndUpdate(resonant, GeodeContent.RESONANT_CRYSTAL.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
            level.setBlockAndUpdate(far, GeodeContent.RESONANT_CRYSTAL.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
            var peacock = peacock(level, o, true);
            int pig = pig(level, o.getX() + 0.5, o.getY(), o.getZ() + 3.5);
            return new int[] { peacock.getId(), pig };
        });
        look(server, o.getX() + 7.0, o.getY() + 3.0, o.getZ() + 4.0, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 3.5);
        settle(context, waitForChunks);
        // A full train and a foe in sight: it fans on its own
        server.runOnServer(minecraft ->
        {
            var peacock = face(find(minecraft, ids[0]), 0);
            peacock.setTrain(FULL);
            peacock.setTarget((Pig) minecraft.overworld().getEntity(ids[1]));
        });
        waitFor(context, server, "a full train to fan at the pig", minecraft -> find(minecraft, ids[0]).fanTicks() > 0);
        context.waitFor(minecraft -> findOnClient(minecraft, ids[0]).fanTicks() >= PeacockTrain.FAN_WINDUP + 2, WAIT_LIMIT);
        int flying = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(PeacockGem.class, new AABB(o).inflate(16)).size());
        context.takeScreenshot("peacock-volley");
        context.waitTicks(20);
        var after = server.computeOnServer(minecraft -> new Object[] {
                minecraft.overworld().getEntity(ids[1]) instanceof Pig pig ? pig.getHealth() : 0F,
                find(minecraft, ids[0]).gems(),
                minecraft.overworld().getBlockState(resonant).is(GeodeContent.RESONANT_CRYSTAL),
                minecraft.overworld().getBlockState(far).is(GeodeContent.RESONANT_CRYSTAL) });
        System.out.println("[Peacock] its volley threw " + flying + " gems, left the pig at " + after[0] + ", its train " + after[1] + "; the near resonant crystal stands "
                + after[2] + ", the far one " + after[3]);
        if (flying != FULL.size())
            throw new AssertionError("Every gem in a full train should fly, " + flying + " did");
        if ((float) after[0] > 0)
            throw new AssertionError("More than one of its gems should strike a pig close before it, the pig is left at " + after[0]);
        if (!((List<?>) after[1]).isEmpty())
            throw new AssertionError("Its train should be bare once it has fanned");
        if ((boolean) after[2])
            throw new AssertionError("Its fan should ring apart the resonant crystal beside it");
        if (!(boolean) after[3])
            throw new AssertionError("Resonant crystal far from it should stand");
        server.runCommand("kill @e[type=!player]");
    }

    // Flight ---------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos FLIGHT = new BlockPos(740, 150, 0);

    /** A player close by sends it running. */
    private static void flight(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = FLIGHT;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -14, 14, -14, 14, 4, Blocks.SMOOTH_QUARTZ);
            return peacock(level, o, false).getId();
        });
        settle(context, waitForChunks);
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 60 4 true");
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 0.5);
        double start = server.computeOnServer(minecraft -> find(minecraft, id).distanceTo(minecraft.getPlayerList().getPlayers().getFirst()));
        context.waitTicks(15);
        context.takeScreenshot("peacock-flees");
        context.waitTicks(45);
        var result = server.computeOnServer(minecraft ->
        {
            var peacock = find(minecraft, id);
            return new Object[] { peacock.distanceTo(minecraft.getPlayerList().getPlayers().getFirst()), peacock.getTarget() != null };
        });
        System.out.println("[Peacock] a player " + start + " off: three seconds later it stands " + result[0] + " off, hunted " + result[1]);
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
        if ((float) result[0] < start + 4)
            throw new AssertionError("A player close by should send it running, it went from " + start + " to " + result[0]);
        server.runCommand("kill @e[type=!player]");
    }

    // Drops ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(800, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 4, 4, Blocks.SMOOTH_QUARTZ);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int feathers = 0, ingots = 0, azurium = 0, rubrum = 0, none = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var peacock = peacock(level, o, true);
                peacock.setTrain(List.of(AZURIUM, RUBRUM));
                peacock.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (peacock.isAlive())
                    throw new AssertionError("A Peacock struck by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(net.minecraft.world.item.Items.FEATHER))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.SEETHING_STEEL_INGOT))
                        ingots += stack.getCount();
                    else if (stack.is(VoidHeartItems.AZURIUM_SHARD))
                        azurium += stack.getCount();
                    else if (stack.is(VoidHeartItems.RUBRUM_SHARD))
                        rubrum += stack.getCount();
                    item.discard();
                }
                feathers += here;
                if (here == 0)
                    none++;
            }
            return new int[] { feathers, ingots, azurium, rubrum, none };
        });
        System.out.println("[Peacock] " + KILLS + " kills, each carrying an azurium and a rubrum gem, dropped " + counts[0] + " feathers, " + counts[1]
                + " seething steel ingots, " + counts[2] + " azurium and " + counts[3] + " rubrum shards");
        if (counts[4] > 0)
            throw new AssertionError(counts[4] + " of " + KILLS + " Peacocks dropped no feathers");
        if (counts[1] == 0)
            throw new AssertionError("None of " + KILLS + " Peacocks killed by a player dropped an ingot");
        if (counts[2] != KILLS || counts[3] != KILLS)
            throw new AssertionError("Each should drop the shards it carried: " + counts[2] + " azurium and " + counts[3] + " rubrum from " + KILLS);
        context.waitTicks(2);
    }

    // The Geode Reliquary --------------------------------------------------------------------------------------------------------------

    private record Haunt(DungeonAddress address, BlockPos peacock) {}

    private static Haunt haunt(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.GEODE, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.PEACOCK)
                    return new Haunt(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No Geode Reliquary with a Peacock found");
    }

    private static Peacock nearest(MinecraftServer minecraft, BlockPos spot)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(Peacock.class, new AABB(spot).inflate(24));
        if (found.isEmpty())
            throw new AssertionError("No Peacock stands near " + spot.toShortString());
        return found.stream().min(java.util.Comparator.comparingDouble(peacock -> peacock.distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
    }

    private static void inReliquary(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var haunt = haunt(seed);
        var spot = haunt.peacock();
        System.out.println("[Peacock] haunting " + haunt.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a Peacock to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Peacock.class, new AABB(spot).inflate(24)).isEmpty());
        var at = server.computeOnServer(minecraft ->
        {
            var peacock = nearest(minecraft, spot);
            peacock.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            return new Object[] { peacock.position(), peacock.gems() };
        });
        var position = (Vec3) at[0];
        System.out.println("[Peacock] it stands " + Math.sqrt(position.distanceToSqr(Vec3.atBottomCenterOf(spot))) + " from its planned spot, train " + at[1]);
        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, nearest(minecraft, spot)));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, position.x, position.y + 1.2, position.z);
        context.waitTicks(20);
        context.takeScreenshot("peacock-reliquary");
    }

    /** An open spot four to seven blocks from it, a little over its head, with nothing between, to see it from. */
    private static Vec3 viewpoint(MinecraftServer minecraft, Peacock peacock)
    {
        var level = VoidDungeons.level(minecraft);
        var target = peacock.position().add(0, 1.2, 0);
        for (int reach = 7; reach >= 4; reach--)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = 1.6; up >= 0.6; up -= 0.5)
                {
                    var eye = peacock.position().add(Math.cos(angle) * reach, up + 0.8, Math.sin(angle) * reach);
                    var feet = BlockPos.containing(eye.x, eye.y - EYE_HEIGHT, eye.z);
                    if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty())
                        continue;
                    var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, target, net.minecraft.world.level.ClipContext.Block.VISUAL,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS)
                        return eye;
                }
            }
        }
        System.out.println("[Peacock] no clear view of it found, looking from above");
        return peacock.position().add(0.5, 6, 3.5);
    }

    // Helpers --------------------------------------------------------------------------------------------------------------------------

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

    /** Brings the camera over a bench before anything is set there, so its chunks are loaded and what stands on it stays. */
    private static void arrive(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks, BlockPos o)
    {
        look(server, o.getX() + 0.5, o.getY() + 8, o.getZ() + 6.5, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
        settle(context, waitForChunks);
    }

    private static void settle(ClientGameTestContext context, Runnable waitForChunks)
    {
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(SETTLE_TICKS);
    }

    private static void look(TestServerContext server, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        look(server, "minecraft:overworld", x, y, z, targetX, targetY, targetZ);
    }

    // Puts the eye at x y z: tp places the feet, and the eye stands above them
    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
