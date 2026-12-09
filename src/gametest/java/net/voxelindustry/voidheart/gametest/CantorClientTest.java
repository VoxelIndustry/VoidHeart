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
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.cathedral.Cantor;
import net.voxelindustry.voidheart.common.content.cathedral.CantorChant;
import net.voxelindustry.voidheart.common.content.cathedral.CathedralContent;
import net.voxelindustry.voidheart.common.content.cathedral.VotiveRackBlock;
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

/**
 * The Cathedral's Cantor: posed through its phrase; tying the Fallen within earshot to it as they answer, farther by a lit votive rack, and setting them on
 * its foe; a blow shared out along its threads; a blow on its held note breaking the line until the next answer; its staff; what it drops; and in a real
 * Cathedral, one standing where its plan puts it and leading the Fallen around it.
 */
public class CantorClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
    private static final float BLOW = 10;
    private static final Identifier HELD = Identifier.fromNamespaceAndPath(MODID, "test_held_still");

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
            context.runOnClient(CantorClientTest::checkSoundsResolve);

            poses(context, server, waitForChunks);
            choir(context, server, waitForChunks);
            staff(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(VoidHeartSounds.CANTOR_CALL, VoidHeartSounds.CANTOR_HOLD, VoidHeartSounds.CANTOR_ANSWER, VoidHeartSounds.CANTOR_BREAK),
                    "the Cantor's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inCathedral(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            server.runCommand("clear @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.CANTOR.ambient(), VoidHeartSounds.CANTOR.hurt(), VoidHeartSounds.CANTOR.death(), VoidHeartSounds.CANTOR.step(),
                VoidHeartSounds.CANTOR_CALL, VoidHeartSounds.CANTOR_HOLD, VoidHeartSounds.CANTOR_ANSWER, VoidHeartSounds.CANTOR_BREAK);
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

    private static void pad(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1, int height)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static <T extends Mob> T stand(ServerLevel level, EntityType<T> type, double x, double y, double z, float yaw)
    {
        var mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null)
            throw new AssertionError("No " + type + " could be made");
        mob.snapTo(x, y, z, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static Cantor cantor(ServerLevel level, BlockPos o)
    {
        return stand(level, VoidHeartEntities.CANTOR, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0);
    }

    private static Cantor find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Cantor cantor))
            throw new AssertionError("The Cantor " + id + " is gone");
        return cantor;
    }

    private static Cantor findOnClient(Minecraft minecraft, int id)
    {
        if (!(minecraft.level.getEntity(id) instanceof Cantor cantor))
            throw new AssertionError("The client never saw the Cantor " + id);
        return cantor;
    }

    private static float health(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof LivingEntity living ? living.getHealth() : 0;
    }

    /** Sets the Cantor to a point of its phrase and waits for the client to see it there. */
    private static void phraseTo(ClientGameTestContext context, TestServerContext server, int id, int tick, CantorChant.Stage stage)
    {
        server.runOnServer(minecraft -> find(minecraft, id).setPhrase(tick));
        context.waitFor(minecraft -> findOnClient(minecraft, id).stage() == stage, WAIT_LIMIT);
    }

    // Poses --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POSES = new BlockPos(500, 150, 0);

    /** Its call, its held note and its rest, from before and beside it. */
    private static void poses(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POSES;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -5, 5, -5, 5, 5);
            return cantor(minecraft.overworld(), o).getId();
        });
        look(server, o.getX() + 0.5, o.getY() + 2.2, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 0.5);
        settle(context, waitForChunks);

        phraseTo(context, server, id, 0, CantorChant.Stage.CALL);
        context.waitTicks(CantorChant.CALL_TICKS / 2);
        context.takeScreenshot("cantor-call");
        phraseTo(context, server, id, CantorChant.CALL_TICKS + 4, CantorChant.Stage.HELD);
        context.waitTicks(6);
        context.takeScreenshot("cantor-held");
        look(server, o.getX() + 4.5, o.getY() + 2.2, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 0.5);
        context.waitTicks(4);
        context.takeScreenshot("cantor-held-side");
        phraseTo(context, server, id, CantorChant.afterBreak() + 2, CantorChant.Stage.REST);
        context.waitTicks(2);
        context.takeScreenshot("cantor-rest-side");
        look(server, o.getX() + 0.5, o.getY() + 2.2, o.getZ() - 4.5, o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 0.5);
        context.waitTicks(4);
        context.takeScreenshot("cantor-back");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // The choir ----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos CHOIR = new BlockPos(560, 150, 0);

    /**
     * Four Fallen within earshot and one beyond it: those within answer and are tied, the far one only once a lit rack carries the Cantor's voice; they
     * take up its foe; a blow is shared out among them; and a blow on the held note breaks the line until the answer after.
     */
    private static void choir(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = CHOIR;
        arrive(context, server, waitForChunks, o);
        int far = (int) Math.ceil(CantorChant.EARSHOT) + 3;
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -8, 8, -4, far + 2, 5);
            var cantor = cantor(level, o);
            var novices = new int[] {
                    stand(level, VoidHeartEntities.FALLEN_NOVICE, o.getX() - 2.5, o.getY(), o.getZ() + 4.5, 180).getId(),
                    stand(level, VoidHeartEntities.FALLEN_NOVICE, o.getX() + 3.5, o.getY(), o.getZ() + 4.5, 180).getId(),
                    stand(level, VoidHeartEntities.FALLEN_ADEPT, o.getX() - 5.5, o.getY(), o.getZ() + 2.5, 180).getId(),
                    stand(level, VoidHeartEntities.FALLEN_NOVICE, o.getX() + 6.5, o.getY(), o.getZ() + 1.5, 180).getId() };
            int beyond = stand(level, VoidHeartEntities.FALLEN_NOVICE, o.getX() + 0.5, o.getY(), o.getZ() + 0.5 + far, 180).getId();
            var pig = stand(level, EntityTypes.PIG, o.getX() + 0.5, o.getY(), o.getZ() - 3.5, 0);
            cantor.setTarget(pig);
            return new int[] { cantor.getId(), novices[0], novices[1], novices[2], novices[3], beyond, pig.getId() };
        });
        int id = ids[0];

        // The answer ties those within earshot
        server.runOnServer(minecraft -> find(minecraft, id).setPhrase(CantorChant.CALL_TICKS + CantorChant.HELD_TICKS - 2));
        waitFor(context, server, "the choir to answer", minecraft -> !find(minecraft, id).threadIds().isEmpty());
        var tied = server.computeOnServer(minecraft -> find(minecraft, id).threadIds());
        System.out.println("[Cantor] tied " + tied.size() + " of the four within earshot; the one " + far + " off tied: " + tied.contains(ids[5]));
        for (int i = 1; i <= 4; i++)
        {
            if (!tied.contains(ids[i]))
                throw new AssertionError("The Fallen " + ids[i] + " within earshot should answer");
        }
        if (tied.contains(ids[5]))
            throw new AssertionError("A Fallen " + far + " blocks off should not hear it");
        boolean commanded = server.computeOnServer(minecraft ->
        {
            for (int i = 1; i <= 4; i++)
            {
                if (!(minecraft.overworld().getEntity(ids[i]) instanceof Mob mob) || mob.getTarget() == null || mob.getTarget().getId() != ids[6])
                    return false;
            }
            return true;
        });
        System.out.println("[Cantor] the choir took up its foe: " + commanded);
        if (!commanded)
            throw new AssertionError("Those who answer should take up the Cantor's foe");
        // Let them stand: the pig is only a foe to name
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(ids[6]).discard());

        look(server, o.getX() + 0.5, o.getY() + 7, o.getZ() - 6.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 3);
        context.waitFor(minecraft -> findOnClient(minecraft, id).threadIds().size() == 4, WAIT_LIMIT);
        context.waitTicks(6);
        context.takeScreenshot("cantor-threads");
        server.runCommand("time set midnight");
        context.waitTicks(4);
        context.takeScreenshot("cantor-threads-night");
        look(server, o.getX() + 7.5, o.getY() + 2.6, o.getZ() - 1.5, o.getX() - 1, o.getY() + 1.4, o.getZ() + 3);
        context.waitTicks(4);
        context.takeScreenshot("cantor-threads-low");

        // A blow is shared out among the Cantor and the four
        server.runOnServer(minecraft -> find(minecraft, id).setPhrase(CantorChant.afterBreak()));
        float[] before = server.computeOnServer(minecraft -> new float[] { health(minecraft, id), health(minecraft, ids[1]), health(minecraft, ids[3]) });
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var cantor = find(minecraft, id);
            cantor.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), BLOW);
        });
        context.waitTicks(2);
        context.takeScreenshot("cantor-threads-share");
        float[] after = server.computeOnServer(minecraft -> new float[] { health(minecraft, id), health(minecraft, ids[1]), health(minecraft, ids[3]) });
        float share = CantorChant.share(BLOW, 4);
        System.out.println("[Cantor] a blow of " + BLOW + " took " + (before[0] - after[0]) + " from it, " + (before[1] - after[1]) + " from a novice and "
                           + (before[2] - after[2]) + " from the adept");
        if (Math.abs(before[1] - after[1] - share) > 0.01F || Math.abs(before[2] - after[2] - share) > 0.01F)
            throw new AssertionError("Each answerer should carry a share of " + share);
        if (before[0] - after[0] > share + 0.01F || before[0] - after[0] < share * 0.75F)
            throw new AssertionError("The Cantor should keep only its own share, about " + share + ", it took " + (before[0] - after[0]));

        // A lit rack carries its voice to the far one
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(o.offset(-2, 0, -2),
                CathedralContent.VOTIVE_RACK.defaultBlockState().setValue(VotiveRackBlock.LIT, true)));
        server.runOnServer(minecraft -> find(minecraft, id).setPhrase(CantorChant.CALL_TICKS + CantorChant.HELD_TICKS - 2));
        waitFor(context, server, "the far Fallen to answer by the rack's light", minecraft -> find(minecraft, id).threadIds().contains(ids[5]));
        System.out.println("[Cantor] by a lit rack it tied " + server.computeOnServer(minecraft -> find(minecraft, id).threadIds().size()));

        // A blow on its held note breaks the line, takes no share and keeps the threads down until the answer after
        server.runCommand("time set noon");
        server.runOnServer(minecraft -> find(minecraft, id).setPhrase(CantorChant.CALL_TICKS + 4));
        context.waitTicks(12);
        float[] held = server.computeOnServer(minecraft -> new float[] { health(minecraft, id), health(minecraft, ids[1]) });
        long brokeAt = server.computeOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var cantor = find(minecraft, id);
            cantor.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), BLOW);
            return minecraft.overworld().getGameTime();
        });
        look(server, o.getX() + 0.5, o.getY() + 2.4, o.getZ() - 4.5, o.getX() + 0.5, o.getY() + 1.5, o.getZ() + 0.5);
        context.waitFor(minecraft -> findOnClient(minecraft, id).broken() > 0, WAIT_LIMIT);
        context.waitTicks(4);
        context.takeScreenshot("cantor-broken");
        var broke = server.computeOnServer(minecraft -> new Object[] { health(minecraft, id), health(minecraft, ids[1]), find(minecraft, id).broken(),
                find(minecraft, id).threadIds().size() });
        System.out.println("[Cantor] a blow on the held note took " + (held[0] - (float) broke[0]) + " from it and " + (held[1] - (float) broke[1])
                           + " from a novice; broken " + broke[2] + " ticks, " + broke[3] + " threads left");
        if ((int) broke[2] <= 0 || (int) broke[3] != 0)
            throw new AssertionError("A blow on the held note should break the line and drop every thread");
        if (held[1] - (float) broke[1] > 0.01F)
            throw new AssertionError("A blow that breaks the line should not be shared");
        if (held[0] - (float) broke[0] < BLOW * 0.75F)
            throw new AssertionError("A blow that breaks the line should land whole");
        waitFor(context, server, "the choir to answer again", minecraft -> !find(minecraft, id).threadIds().isEmpty());
        long back = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - brokeAt;
        System.out.println("[Cantor] the threads came back " + back + " ticks after the break");
        if (back < CantorChant.BROKEN_TICKS - 2)
            throw new AssertionError("The threads should stay down about " + CantorChant.BROKEN_TICKS + " ticks, they came back in " + back);

        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // The staff ----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos STAFF = new BlockPos(620, 150, 0);

    private static void staff(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = STAFF;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 4, 5);
            var cantor = VoidHeartEntities.CANTOR.create(level, EntitySpawnReason.COMMAND);
            cantor.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
            cantor.setPersistenceRequired();
            level.addFreshEntity(cantor);
            var pig = stand(level, EntityTypes.PIG, o.getX() + 0.5, o.getY(), o.getZ() + 2.5, 180);
            pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            pig.setHealth(100);
            cantor.setTarget(pig);
            return new int[] { cantor.getId(), pig.getId() };
        });
        look(server, o.getX() + 4.5, o.getY() + 2.2, o.getZ() + 1.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 1.5);
        context.waitFor(minecraft -> minecraft.level.getEntity(ids[0]) instanceof Cantor seen && seen.getSwingAnimation(0) > 0.3F, WAIT_LIMIT);
        context.takeScreenshot("cantor-staff");
        waitFor(context, server, "its staff to land", minecraft -> health(minecraft, ids[1]) < 100);
        float took = server.computeOnServer(minecraft -> 100 - health(minecraft, ids[1]));
        System.out.println("[Cantor] its staff took " + took + " from a pig");
        if (took > 5)
            throw new AssertionError("Its staff should be weak, it took " + took);
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // Drops --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(680, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 4, 4);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int bones = 0, ingots = 0, other = 0, none = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var cantor = cantor(level, o);
                cantor.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (cantor.isAlive())
                    throw new AssertionError("A Cantor struck by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(Items.BONE))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.ARROGANT_IRON_INGOT))
                        ingots += stack.getCount();
                    else
                        other++;
                    item.discard();
                }
                if (here == 0)
                    none++;
                bones += here;
            }
            return new int[] { bones, ingots, other, none };
        });
        System.out.println("[Cantor] " + KILLS + " kills dropped " + counts[0] + " bones, " + counts[1] + " arrogant iron ingots and " + counts[2] + " other items");
        if (counts[3] > 0)
            throw new AssertionError(counts[3] + " Cantors dropped no bone");
        if (counts[1] == 0)
            throw new AssertionError("No Cantor in " + KILLS + " dropped the Cathedral's sin metal");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // A real Cathedral ---------------------------------------------------------------------------------------------------------------

    private record Haunt(DungeonAddress address, BlockPos cantor) {}

    private static Haunt haunt(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.CATHEDRAL, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.CANTOR)
                    return new Haunt(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No Cathedral with a Cantor found");
    }

    private static Cantor nearest(MinecraftServer minecraft, BlockPos spot)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(Cantor.class, new AABB(spot).inflate(24));
        if (found.isEmpty())
            throw new AssertionError("No Cantor stands near " + spot.toShortString());
        return found.stream().min(java.util.Comparator.comparingDouble(cantor -> cantor.distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
    }

    private static void inCathedral(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var haunt = haunt(seed);
        var spot = haunt.cantor();
        System.out.println("[Cantor] haunting " + haunt.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a Cantor to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Cantor.class, new AABB(spot).inflate(24)).isEmpty());
        var position = server.computeOnServer(minecraft ->
        {
            var cantor = nearest(minecraft, spot);
            cantor.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            return cantor.position();
        });
        System.out.println("[Cantor] it stands " + Math.sqrt(position.distanceToSqr(Vec3.atBottomCenterOf(spot))) + " from its planned spot");
        waitFor(context, server, "the Fallen around it to answer", minecraft -> !nearest(minecraft, spot).threadIds().isEmpty());
        System.out.println("[Cantor] " + server.computeOnServer(minecraft -> nearest(minecraft, spot).threadIds().size()) + " Fallen answer it in the cathedral");
        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, nearest(minecraft, spot)));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, position.x, position.y + 1.4, position.z);
        context.waitTicks(20);
        context.takeScreenshot("cantor-cathedral");
    }

    /** An open spot three to seven blocks from it, a little over its head, with nothing between, to see it from. */
    private static Vec3 viewpoint(MinecraftServer minecraft, Cantor cantor)
    {
        var level = VoidDungeons.level(minecraft);
        var target = cantor.position().add(0, 1.4, 0);
        for (int reach = 7; reach >= 3; reach--)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = 2.2; up >= 0.6; up -= 0.5)
                {
                    var eye = cantor.position().add(Math.cos(angle) * reach, up + 0.8, Math.sin(angle) * reach);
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
        System.out.println("[Cantor] no clear view of it found, looking from above");
        return cantor.position().add(0.5, 6, 3.5);
    }

    // Helpers ------------------------------------------------------------------------------------------------------------------------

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

    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
