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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.palace.PalaceSounds;
import net.voxelindustry.voidheart.common.content.palace.PalaceTrapTile;
import net.voxelindustry.voidheart.common.content.palace.PalaceTrapTileBlock;
import net.voxelindustry.voidheart.common.content.palace.PortcullisHousingBlock;
import net.voxelindustry.voidheart.common.content.palace.PortcullisHousingBlock.Phase;
import net.voxelindustry.voidheart.common.content.palace.Seneschal;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Move;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Stance;
import net.voxelindustry.voidheart.common.content.palace.SeneschalSeal;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.PalaceHazards;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Palace's Seneschal: each of its poses with its halberd, from at ease through its guard, parry, riposte, three swings, standing open and striking
 * the floor; a blow at its front parried and answered by a riposte while one at its back lands; a swing striking what stands in its sweep, and blows
 * landing while it swings and once it stands open; in a real Palace, sealing its room with a player in it, the gates rising when its time is up, sealing
 * it again, and rising at once on its death, leaving its room's coffers safe to open; and what one drops when a player kills it.
 */
public class SeneschalClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
    /** Ticks a Seneschal is given to notice a player in its room and seal it */
    private static final int SEAL_LIMIT = 1200;
    /** Ticks a held gate may take to start up once let go: its wait runs out, and the hold is only renewed so often */
    private static final int RELEASE_LIMIT = PortcullisHousingBlock.HOLD_TICKS + 40;
    private static final int BLOW_APART = 21;
    private static final float BLOW = 6;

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
            context.runOnClient(SeneschalClientTest::checkSoundsResolve);

            poses(context, server, waitForChunks);
            duel(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(PalaceSounds.SENESCHAL_PARRY, PalaceSounds.SENESCHAL_RIPOSTE, PalaceSounds.SENESCHAL_SWING, PalaceSounds.SENESCHAL_OPEN,
                    PalaceSounds.SENESCHAL_SLAM), "the Seneschal's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inPalace(context, server, seed, waitForChunks);

            server.runCommand("effect clear @a");
            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(PalaceSounds.SENESCHAL.ambient(), PalaceSounds.SENESCHAL.hurt(), PalaceSounds.SENESCHAL.death(), PalaceSounds.SENESCHAL.step(),
                PalaceSounds.SENESCHAL_PARRY, PalaceSounds.SENESCHAL_RIPOSTE, PalaceSounds.SENESCHAL_SWING, PalaceSounds.SENESCHAL_SLAM,
                PalaceSounds.SENESCHAL_OPEN);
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

    private static void floor(ServerLevel level, BlockPos o, int radius, int height)
    {
        for (int x = -radius; x <= radius; x++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** A Seneschal standing at the middle of o's block, facing south. */
    private static Seneschal seneschal(ServerLevel level, BlockPos o, boolean ai)
    {
        var seneschal = VoidHeartEntities.SENESCHAL.create(level, EntitySpawnReason.COMMAND);
        if (seneschal == null)
            throw new AssertionError("No Seneschal could be made");
        seneschal.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
        seneschal.setYBodyRot(0);
        seneschal.setYHeadRot(0);
        seneschal.setNoAi(!ai);
        seneschal.setPersistenceRequired();
        level.addFreshEntity(seneschal);
        return seneschal;
    }

    private static Seneschal find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Seneschal seneschal))
            throw new AssertionError("The Seneschal " + id + " is gone");
        return seneschal;
    }

    private static Seneschal findOnClient(Minecraft minecraft, int id)
    {
        if (!(minecraft.level.getEntity(id) instanceof Seneschal seneschal))
            throw new AssertionError("The client never saw the Seneschal " + id);
        return seneschal;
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

    /** Waits until its duel may start a run, then starts one of these moves. */
    private static void attack(ClientGameTestContext context, TestServerContext server, int id, List<Move> moves)
    {
        waitFor(context, server, "the Seneschal to be ready to attack", minecraft -> find(minecraft, id).duel().canAttack());
        server.runOnServer(minecraft ->
        {
            if (!find(minecraft, id).duel().attack(moves))
                throw new AssertionError("The Seneschal would not start its run " + moves);
        });
    }

    private static void waitForClientPose(ClientGameTestContext context, int id, Stance stance, Move move, float ticks)
    {
        context.waitFor(minecraft ->
        {
            var seneschal = findOnClient(minecraft, id);
            return seneschal.stance() == stance && seneschal.move() == move && seneschal.poseTicks() >= ticks;
        }, WAIT_LIMIT);
    }

    // Poses ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POSES = new BlockPos(300, 150, 0);

    /** A still Seneschal through each of its poses, seen from its right front, and its blade's glint from close by. */
    private static void poses(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POSES;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            floor(minecraft.overworld(), o, 6, 5);
            return new int[] { seneschal(minecraft.overworld(), o, false).getId(), pig(minecraft.overworld(), o.getX() + 0.5, o.getY(), o.getZ() + 2.6) };
        });
        int id = ids[0];
        Runnable front = () -> look(server, o.getX() - 2.8, o.getY() + 2.0, o.getZ() + 3.6, o.getX() + 0.3, o.getY() + 1.3, o.getZ() + 0.6);
        front.run();
        settle(context, waitForChunks);
        context.takeScreenshot("seneschal-at-ease");

        server.runOnServer(minecraft -> find(minecraft, id).setAggressive(true));
        context.waitTicks(5);
        context.takeScreenshot("seneschal-guard");

        // The parry's snap and the draw back, the glint partway up the blade
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            find(minecraft, id).hurtServer(level, level.damageSources().mobAttack((Pig) level.getEntity(ids[1])), BLOW);
        });
        waitForClientPose(context, id, Stance.RIPOSTE, null, 1);
        context.takeScreenshot("seneschal-parry");
        waitForClientPose(context, id, Stance.RIPOSTE, null, 6);
        context.takeScreenshot("seneschal-riposte-drawn");

        for (var move : Move.values())
        {
            String name = move.name().toLowerCase();
            attack(context, server, id, List.of(move));
            waitForClientPose(context, id, Stance.SWING, move, move.windup - 3);
            context.takeScreenshot("seneschal-" + name + "-wound");
            waitForClientPose(context, id, Stance.SWING, move, move.windup + 1);
            context.takeScreenshot("seneschal-" + name + "-struck");
            if (move == Move.WIDE)
            {
                waitForClientPose(context, id, Stance.OPEN, null, SeneschalDuel.OPEN_TICKS / 2F);
                context.takeScreenshot("seneschal-open");
            }
        }

        waitFor(context, server, "the Seneschal to stand in guard", minecraft -> find(minecraft, id).stance() == Stance.GUARD);
        server.runOnServer(minecraft -> find(minecraft, id).startSlam());
        context.waitFor(minecraft -> findOnClient(minecraft, id).slamTicks() >= SeneschalSeal.SLAM_STRIKE - 2, WAIT_LIMIT);
        context.takeScreenshot("seneschal-slam-raised");
        context.waitFor(minecraft -> findOnClient(minecraft, id).slamTicks() >= SeneschalSeal.SLAM_STRIKE + 2, WAIT_LIMIT);
        context.takeScreenshot("seneschal-slam-struck");

        // Its back and its left, in guard
        waitFor(context, server, "the slam to end", minecraft -> find(minecraft, id).slamTicks() == 0);
        look(server, o.getX() + 3.5, o.getY() + 2.2, o.getZ() - 3.0, o.getX() + 0.5, o.getY() + 1.5, o.getZ() + 0.5);
        context.waitTicks(5);
        context.takeScreenshot("seneschal-guard-back");

        // The glint, close by its blade
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            find(minecraft, id).hurtServer(level, level.damageSources().mobAttack((Pig) level.getEntity(ids[1])), BLOW);
        });
        look(server, o.getX() - 3.0, o.getY() + 1.9, o.getZ() + 3.0, o.getX() - 0.3, o.getY() + 1.3, o.getZ() + 1.2);
        for (int frame = 0; frame < 3; frame++)
        {
            waitForClientPose(context, id, Stance.RIPOSTE, null, 3 + frame * 2);
            context.takeScreenshot("seneschal-glint-" + frame);
        }
        server.runCommand("kill @e[type=pig]");
        server.runOnServer(minecraft -> find(minecraft, id).discard());
    }

    // The duel -------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DUEL = new BlockPos(340, 150, 0);

    /**
     * Pigs that cannot walk before and behind a still Seneschal facing south. The one before it strikes and is parried and answered; the one behind
     * lands its blow. A swing strikes the pig before it, a blow lands while it winds up, and one lands while it stands open.
     */
    private static void duel(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DUEL;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, 8, 5);
            return new int[] { seneschal(level, o, false).getId(), pig(level, o.getX() + 0.5, o.getY(), o.getZ() + 2.4),
                    pig(level, o.getX() + 0.5, o.getY(), o.getZ() - 1.6) };
        });
        int id = ids[0];
        look(server, o.getX() + 4, o.getY() + 2.6, o.getZ() + 3, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        settle(context, waitForChunks);
        waitFor(context, server, "the Seneschal to settle in guard", minecraft -> find(minecraft, id).duel().canAttack());

        float parried = blow(server, id, ids[1]);
        var stance = server.computeOnServer(minecraft -> find(minecraft, id).stance());
        if (parried > 0 || stance != Stance.RIPOSTE)
            throw new AssertionError("A blow at its front should be parried into a riposte, took " + parried + " and stands " + stance);
        waitFor(context, server, "the riposte to land", minecraft -> find(minecraft, id).duel().ticks() > SeneschalDuel.RIPOSTE_TICKS
                || find(minecraft, id).stance() != Stance.RIPOSTE);
        float[] frontPig = server.computeOnServer(minecraft ->
        {
            var pig = minecraft.overworld().getEntity(ids[1]) instanceof Pig alive ? alive : null;
            return pig == null ? new float[] { 0, 1 } : new float[] { pig.getHealth(), pig.getMaxHealth() };
        });
        System.out.println("[Seneschal] the riposte left the pig before it at " + frontPig[0] + " of " + frontPig[1]);
        if (frontPig[0] >= frontPig[1])
            throw new AssertionError("The riposte should strike whoever it parried");

        context.waitTicks(BLOW_APART);
        float fromBack = blow(server, id, ids[2]);
        System.out.println("[Seneschal] a blow of " + BLOW + " from behind took " + fromBack);
        if (fromBack <= 0)
            throw new AssertionError("A blow at its back should land");

        // A wide swing at a fresh pig before it, struck at while it winds up and once it stands open
        int target = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            if (level.getEntity(ids[1]) != null)
                level.getEntity(ids[1]).discard();
            int pig = pig(level, o.getX() + 1.2, o.getY(), o.getZ() + 2.2);
            find(minecraft, id).setTarget((LivingEntity) level.getEntity(pig));
            return pig;
        });
        context.waitTicks(BLOW_APART);
        attack(context, server, id, List.of(Move.WIDE));
        context.waitTicks(4);
        float whileSwinging = blow(server, id, target);
        waitFor(context, server, "the swing to strike", minecraft -> find(minecraft, id).stance() != Stance.SWING);
        boolean struck = server.computeOnServer(minecraft ->
                !(minecraft.overworld().getEntity(target) instanceof Pig pig) || pig.getHealth() < pig.getMaxHealth());
        waitFor(context, server, "the Seneschal to stand open", minecraft -> find(minecraft, id).stance() == Stance.OPEN);
        context.waitTicks(BLOW_APART);
        context.takeScreenshot("seneschal-duel-open");
        float whileOpen = blow(server, id, ids[2]);
        System.out.println("[Seneschal] while it swung a blow took " + whileSwinging + ", while it stood open " + whileOpen + ", its swing struck " + struck);
        if (whileSwinging <= 0)
            throw new AssertionError("A blow at its front should land while it winds up a swing");
        if (!struck)
            throw new AssertionError("Its wide swing should strike the pig before it");
        if (whileOpen <= 0)
            throw new AssertionError("A blow should land while it stands open");
        server.runCommand("kill @e[type=pig]");
        server.runOnServer(minecraft -> find(minecraft, id).discard());
    }

    /** A pig's blow at the Seneschal, returning the health it took, then healing it. */
    private static float blow(TestServerContext server, int id, int pigId)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var seneschal = find(minecraft, id);
            if (!(level.getEntity(pigId) instanceof Pig pig))
                throw new AssertionError("The pig " + pigId + " is gone");
            float before = seneschal.getHealth();
            seneschal.hurtServer(level, level.damageSources().mobAttack(pig), BLOW);
            float lost = before - seneschal.getHealth();
            seneschal.setHealth(seneschal.getMaxHealth());
            return lost;
        });
    }

    // Drops ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(380, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, 4, 4);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int nuggets = 0, ingots = 0, bare = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var seneschal = seneschal(level, o, false);
                // Turned from the player, so the blow comes at its back
                float toward = (float) (Mth.atan2(player.getZ() - seneschal.getZ(), player.getX() - seneschal.getX()) * Mth.RAD_TO_DEG) - 90;
                seneschal.setYRot(toward + 180);
                seneschal.setYBodyRot(toward + 180);
                seneschal.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (seneschal.isAlive())
                    throw new AssertionError("A Seneschal struck from behind by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(VoidHeartItems.RAVENOUS_GOLD_NUGGET))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.RAVENOUS_GOLD_INGOT))
                        ingots += stack.getCount();
                    item.discard();
                }
                nuggets += here;
                if (here == 0)
                    bare++;
            }
            return new int[] { nuggets, ingots, bare };
        });
        System.out.println("[Seneschal] " + KILLS + " kills dropped " + counts[0] + " ravenous gold nuggets and " + counts[1] + " ingots");
        if (counts[2] > 0)
            throw new AssertionError(counts[2] + " of " + KILLS + " Seneschals dropped no nuggets");
        if (counts[1] == 0)
            throw new AssertionError("None of " + KILLS + " Seneschals killed by a player dropped an ingot");
        context.waitTicks(2);
    }

    // The Palace -----------------------------------------------------------------------------------------------------------------------

    private record Keep(DungeonAddress address, BlockPos seneschal, SeneschalSeal.Room room, BlockPos stand) {}

    /** A Palace whose plan stands a Seneschal in a trapped room with a coffer, and where in that room a player may stand clear of it. */
    private static Keep keep(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.PALACE, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() != DungeonMob.SENESCHAL)
                    continue;
                var gated = plan.gatedRooms().stream()
                        .filter(room -> mob.x() > room.minX() && mob.x() < room.maxX() && mob.z() > room.minZ() && mob.z() < room.maxZ()
                                && mob.y() >= room.minY() - 2 && mob.y() <= room.maxY())
                        .findFirst().orElse(null);
                if (gated == null || gated.coffers().isEmpty())
                    continue;
                var stand = standing(plan, gated, mob.x(), mob.y(), mob.z());
                if (stand == null)
                    continue;
                var origin = address.origin();
                var room = new SeneschalSeal.Room(origin.getX() + gated.minX(), origin.getY() + gated.minY(), origin.getZ() + gated.minZ(),
                        origin.getX() + gated.maxX(), origin.getY() + gated.maxY(), origin.getZ() + gated.maxZ(),
                        gated.housings().stream().map(cell -> origin.offset(cell[0], cell[1], cell[2])).toList(),
                        gated.coffers().stream().map(cell -> origin.offset(cell[0], cell[1], cell[2])).toList());
                return new Keep(address, origin.offset(mob.x(), mob.y(), mob.z()), room, origin.offset(stand.getX(), stand.getY(), stand.getZ()));
            }
        }
        throw new AssertionError("No Palace with a Seneschal in a trapped room with a coffer found");
    }

    /** A floor in the room four to six blocks from the Seneschal where a player stands with room overhead, or none. */
    private static BlockPos standing(DungeonPlan plan, PalaceHazards.GatedRoom room, int sx, int sy, int sz)
    {
        var grid = plan.grid();
        for (int x = room.minX() + 1; x < room.maxX(); x++)
        {
            for (int z = room.minZ() + 1; z < room.maxZ(); z++)
            {
                int far = Math.abs(x - sx) + Math.abs(z - sz);
                if (far < 4 || far > 6)
                    continue;
                int fx = x, fz = z;
                // Not on a trap tile, which would drop the gates itself
                if (plan.traps().stream().anyMatch(trap -> trap.x() == fx && trap.y() == sy - 1 && trap.z() == fz))
                    continue;
                if (grid.material(x, sy, z).isOpen() && grid.material(x, sy + 1, z).isOpen() && !grid.material(x, sy - 1, z).isOpen())
                    return new BlockPos(x, sy, z);
            }
        }
        return null;
    }

    private static boolean all(MinecraftServer minecraft, List<BlockPos> housings, Predicate<Phase> phase)
    {
        var level = VoidDungeons.level(minecraft);
        for (var housing : housings)
        {
            var state = level.getBlockState(housing);
            if (!(state.getBlock() instanceof PortcullisHousingBlock) || !phase.test(state.getValue(PortcullisHousingBlock.PHASE)))
                return false;
        }
        return true;
    }

    private static Seneschal keeper(MinecraftServer minecraft, Keep keep)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(Seneschal.class, new AABB(keep.seneschal()).inflate(48));
        if (found.isEmpty())
            throw new AssertionError("The Seneschal of " + keep.address() + " is gone");
        // Rooms stack, and another may keep the room over or under its own
        return found.stream().min(java.util.Comparator.comparingDouble(seneschal -> seneschal.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(keep.seneschal())))).orElseThrow();
    }

    /**
     * A survival player walks into the Seneschal's room and is sealed in; the gates rise when its time is up, fall again once it has waited, and rise at
     * once when it dies, and the room's coffers no longer spring.
     */
    private static void inPalace(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var keep = keep(seed);
        var spot = keep.seneschal();
        System.out.println("[Seneschal] keeping " + keep.address() + " at " + spot.toShortString() + ", " + keep.room().housings().size() + " housings, "
                + keep.room().coffers().size() + " coffers");
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a Seneschal to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Seneschal.class, new AABB(spot).inflate(48)).isEmpty());
        var housings = keep.room().housings();
        if (!server.computeOnServer(minecraft -> all(minecraft, housings, phase -> phase == Phase.RAISED)))
            throw new AssertionError("The Seneschal's room should stand open before it seals it");

        // Unharmed by whatever guards the Palace, and in survival so it may be trapped
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        server.runCommand("effect give @a minecraft:saturation infinite 0 true");
        var stand = keep.stand();
        var seneschalAt = server.computeOnServer(minecraft -> keeper(minecraft, keep).position());
        look(server, "voidheart:dungeons", stand.getX() + 0.5, stand.getY() + EYE_HEIGHT, stand.getZ() + 0.5, seneschalAt.x, seneschalAt.y + 1.6, seneschalAt.z);
        server.runCommand("gamemode survival @a");
        long[] sealedAt = { 0 };
        waitFor(context, server, "the Seneschal to seal its room", minecraft ->
        {
            if (!all(minecraft, housings, phase -> phase == Phase.DOWN))
                return false;
            sealedAt[0] = minecraft.overworld().getGameTime();
            return true;
        }, SEAL_LIMIT);
        context.waitTicks(5);
        context.takeScreenshot("seneschal-sealed");
        var door = housings.get(housings.size() / 2);
        // From the middle of the room, nearer the floor's height than the door's
        Runnable atDoor = () -> look(server, "voidheart:dungeons", keep.room().middleX(), stand.getY() + EYE_HEIGHT, keep.room().middleZ(), door.getX() + 0.5,
                door.getY() - 2, door.getZ() + 0.5);
        atDoor.run();
        context.waitTicks(5);
        context.takeScreenshot("seneschal-sealed-door");
        if (!server.computeOnServer(minecraft -> keeper(minecraft, keep).isSealing()))
            throw new AssertionError("The room's gates fell but the Seneschal holds none of them");

        // Its time runs out: the gates rise though it still stands
        long[] risenAt = { 0 };
        waitFor(context, server, "the gates to rise when the seal runs out", minecraft ->
        {
            if (!all(minecraft, housings, phase -> phase == Phase.RAISING || phase == Phase.RAISED))
                return false;
            risenAt[0] = minecraft.overworld().getGameTime();
            return true;
        }, SeneschalSeal.SEAL_TICKS + RELEASE_LIMIT + 100);
        long held = risenAt[0] - sealedAt[0];
        System.out.println("[Seneschal] its room was sealed for " + held + " ticks");
        if (held < SeneschalSeal.SEAL_TICKS - SeneschalSeal.SLAM_TICKS - PortcullisHousingBlock.WARNING_TICKS)
            throw new AssertionError("The gates rose after " + held + " ticks, before the seal's time was up");

        // It seals the room again once it has waited, the player back in the room if its blows threw them out, then is slain: the gates rise at once
        var againAt = server.computeOnServer(minecraft -> keeper(minecraft, keep).position());
        look(server, "voidheart:dungeons", stand.getX() + 0.5, stand.getY() + EYE_HEIGHT, stand.getZ() + 0.5, againAt.x, againAt.y + 1.6, againAt.z);
        try
        {
            waitFor(context, server, "the Seneschal to seal its room again", minecraft -> all(minecraft, housings, phase -> phase == Phase.DOWN),
                    SeneschalSeal.COOLDOWN_TICKS + SEAL_LIMIT);
        }
        catch (AssertionError error)
        {
            server.runOnServer(minecraft ->
            {
                var seneschal = keeper(minecraft, keep);
                var player = minecraft.getPlayerList().getPlayers().getFirst();
                System.out.println("[Seneschal] not sealed again: it stands at " + seneschal.position() + " in " + seneschal.stance() + " targeting "
                        + seneschal.getTarget() + ", the player at " + player.position() + " in its room " + keep.room().contains(player.getX(), player.getY(), player.getZ())
                        + ", it in its room " + keep.room().contains(seneschal.getX(), seneschal.getY(), seneschal.getZ()));
            });
            throw error;
        }
        long[] diedAt = { 0 };
        server.runOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var seneschal = keeper(minecraft, keep);
            diedAt[0] = minecraft.overworld().getGameTime();
            seneschal.kill(level);
        });
        waitFor(context, server, "the gates to rise on its death", minecraft -> all(minecraft, housings, phase -> phase == Phase.RAISING || phase == Phase.RAISED),
                RELEASE_LIMIT);
        waitFor(context, server, "the gates to be wound up", minecraft -> all(minecraft, housings, phase -> phase == Phase.RAISED), WAIT_LIMIT);
        atDoor.run();
        context.waitTicks(5);
        context.takeScreenshot("seneschal-gates-risen");

        // Its keys leave the room's coffers safe
        var coffers = keep.room().coffers();
        var armed = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var wrong = new ArrayList<String>();
            for (var coffer : coffers)
            {
                if (!(level.getBlockEntity(coffer) instanceof PalaceTrapTile tile))
                    wrong.add(coffer.toShortString() + " holds no trap tile");
                else if (!tile.isDisarmed())
                    wrong.add(coffer.toShortString() + " is still armed");
                else
                    PalaceTrapTileBlock.spring(level, coffer);
            }
            return wrong;
        });
        if (!armed.isEmpty())
            throw new AssertionError("The Seneschal's death should disarm its room's coffers: " + armed);
        context.waitTicks(PortcullisHousingBlock.WARNING_TICKS + 10);
        if (!server.computeOnServer(minecraft -> all(minecraft, housings, phase -> phase == Phase.RAISED)))
            throw new AssertionError("A disarmed coffer dropped its room's gates");
    }

    // Helpers --------------------------------------------------------------------------------------------------------------------------

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition)
    {
        waitFor(context, server, what, condition, WAIT_LIMIT);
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
