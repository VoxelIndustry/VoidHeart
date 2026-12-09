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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.depths.ColonyBell;
import net.voxelindustry.voidheart.common.content.depths.ColonyChain;
import net.voxelindustry.voidheart.common.content.depths.SmokerCycle;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Still Depths' Colony: a chain grown from one bell, unrolled and hanging over the floor by day and glowing by night; its threads stinging a player
 * caught under them; its head drawn by an arrow landing and by a light; a middle bell cut out, parting it in two that drift apart; a bell cut loose dying
 * alone; the last bell of each colony dropping what the colony leaves; a smoker's jet burning it; and in a real trench, one hanging where its plan puts it.
 */
public class ColonyClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int UNROLL_TICKS = 80;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int LENGTH = 8;
    private static final int COLONIES = 8;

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
            context.runOnClient(ColonyClientTest::checkSoundsResolve);

            looks(context, server, waitForChunks);
            sting(context, server, waitForChunks);
            lures(context, server, waitForChunks);
            severing(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            jet(context, server, waitForChunks);
            waitHeard(context, List.of(VoidHeartSounds.COLONY_STING, VoidHeartSounds.COLONY_SEVER, VoidHeartSounds.COLONY_LONE), "the Colony's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inTrench(context, server, seed, waitForChunks);

            server.runCommand("time set noon");
            server.runCommand("gamemode spectator @a");
            server.runCommand("effect clear @a");
            server.runCommand("clear @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.COLONY.ambient(), VoidHeartSounds.COLONY.hurt(), VoidHeartSounds.COLONY.death(), VoidHeartSounds.COLONY.step(),
                VoidHeartSounds.COLONY_STING, VoidHeartSounds.COLONY_SEVER, VoidHeartSounds.COLONY_LONE);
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

    private static void waitHeard(ClientGameTestContext context, List<SoundEvent> events, String where)
    {
        for (int tick = 0; tick < 40; tick++)
        {
            if (events.stream().allMatch(event -> HEARD.contains(event.location())))
                return;
            context.waitTick();
        }
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        throw new AssertionError("Never heard " + missing + " during " + where);
    }

    // Benches ------------------------------------------------------------------------------------------------------------------------

    private static void pad(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1, int height)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.MUD_BRICKS.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** A colony grown from one bell hung at its height over the floor at {@code floor}, its chain laid out along the given way. */
    private static ColonyBell colony(ServerLevel level, double x, double floor, double z, int length)
    {
        var head = VoidHeartEntities.COLONY_BELL.create(level, EntitySpawnReason.COMMAND);
        if (head == null)
            throw new AssertionError("No bell could be made");
        head.snapTo(x, floor + ColonyChain.HOVER, z, 0, 0);
        head.setPersistenceRequired();
        level.addFreshEntity(head);
        head.grow(level, length);
        return head;
    }

    /** Its chain from the head down, as the server knows it. */
    private static List<ColonyBell> chain(ColonyBell head)
    {
        var chain = new ArrayList<ColonyBell>();
        for (var bell = head; bell != null && chain.size() <= ColonyChain.MOST_BELLS * 2; bell = bell.follower())
            chain.add(bell);
        return chain;
    }

    private static ColonyBell bell(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof ColonyBell bell) || !bell.isAlive())
            throw new AssertionError("The bell " + id + " is gone");
        return bell;
    }

    private static boolean gone(MinecraftServer minecraft, int id)
    {
        var entity = minecraft.overworld().getEntity(id);
        return entity == null || entity.isRemoved() || !entity.isAlive();
    }

    private static void cleanUp(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // Looks --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos LOOKS = new BlockPos(500, 150, 0);

    /** Grown from one bell, it unrolls into a chain hanging over the floor, its threads stopping short of it; seen by day, from under it, and by night. */
    private static void looks(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = LOOKS;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -12, 12, -8, 8, 9);
            var head = colony(level, o.getX() - 4.5, o.getY(), o.getZ() + 0.5, LENGTH);
            return head.getId();
        });
        // A noise across the pad draws it out straight behind its head
        for (int call = 0; call < 2; call++)
        {
            server.runOnServer(minecraft -> bell(minecraft, id).hear(new Vec3(o.getX() + 11.5, o.getY(), o.getZ() + 0.5)));
            context.waitTicks(ColonyChain.NOISE_MEMORY - 10);
        }
        // Held still once unrolled, so each capture shows the same chain
        var report = server.computeOnServer(minecraft ->
        {
            var chain = chain(bell(minecraft, id));
            double worst = 0, lowest = Double.MAX_VALUE;
            for (int i = 1; i < chain.size(); i++)
                worst = Math.max(worst, Math.abs(chain.get(i).distanceTo(chain.get(i - 1)) - ColonyChain.SPACING));
            for (var bell : chain)
            {
                lowest = Math.min(lowest, bell.getY() - o.getY());
                bell.setNoAi(true);
            }
            return new double[] { chain.size(), worst, lowest, chain.getFirst().threadLength() };
        });
        System.out.println("[Colony] unrolled " + (int) report[0] + " bells, links off their spacing by at most " + report[1] + ", the lowest foot " + report[2]
                           + " over the floor, threads " + report[3] + " long");
        if ((int) report[0] != LENGTH)
            throw new AssertionError("A colony grown to " + LENGTH + " holds " + (int) report[0] + " bells");
        if (report[1] > 0.5)
            throw new AssertionError("Its links stand " + report[1] + " off their spacing");
        if (report[2] < ColonyChain.HOVER - 1)
            throw new AssertionError("A bell hangs only " + report[2] + " over the floor");
        if (report[3] < ColonyChain.THREAD_LENGTH - 0.2)
            throw new AssertionError("Its threads reach only " + report[3]);

        // Seen square to the line from its head to its tail, so every bell shows
        var frame = server.computeOnServer(minecraft ->
        {
            var chain = chain(bell(minecraft, id));
            var sum = Vec3.ZERO;
            for (var bell : chain)
                sum = sum.add(bell.position());
            var along = chain.getLast().position().subtract(chain.getFirst().position()).multiply(1, 0, 1);
            return new Vec3[] { sum.scale(1.0 / chain.size()), along };
        });
        var middle = frame[0];
        var along = frame[1].lengthSqr() > 1.0E-4 ? frame[1].normalize() : new Vec3(1, 0, 0);
        var side = new Vec3(-along.z, 0, along.x);
        System.out.println("[Colony] from head to tail it spans " + frame[1].length() + " across");
        look(server, middle.x + side.x * 10, middle.y - 1.5, middle.z + side.z * 10, middle.x, middle.y - 1.2, middle.z);
        context.waitTicks(20);
        context.takeScreenshot("colony-side");
        look(server, middle.x + side.x * 1.5, o.getY() + 1.1, middle.z + side.z * 1.5, middle.x, middle.y + 0.5, middle.z);
        context.waitTicks(10);
        context.takeScreenshot("colony-under");
        look(server, middle.x + side.x * 4 - along.x * 2, middle.y + 2, middle.z + side.z * 4 - along.z * 2, middle.x, middle.y + 0.3, middle.z);
        context.waitTicks(10);
        context.takeScreenshot("colony-close");
        server.runCommand("time set midnight");
        look(server, middle.x + side.x * 10, middle.y - 1.5, middle.z + side.z * 10, middle.x, middle.y - 1.2, middle.z);
        context.waitTicks(20);
        context.takeScreenshot("colony-night");
        server.runCommand("time set noon");
        cleanUp(context, server);
    }

    // Sting --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos STING = new BlockPos(560, 150, 0);

    /** A player standing under a bell is stung, poisoned and slowed. */
    private static void sting(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = STING;
        arrive(context, server, waitForChunks, o);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -8, 8, -8, 8, 9);
            for (var bell : chain(colony(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 3)))
                bell.setNoAi(false);
        });
        context.waitTicks(UNROLL_TICKS);
        var head = server.computeOnServer(minecraft ->
        {
            var bells = minecraft.overworld().getEntitiesOfClass(ColonyBell.class, new AABB(o).inflate(10));
            var first = bells.stream().filter(bell -> bell.leader() == null).findFirst().orElseThrow();
            bells.forEach(bell -> bell.setNoAi(true));
            return first.position();
        });
        // NoAi stops its stinging too, so it is woken again once the player stands under it
        server.runCommand("gamemode survival @a");
        server.runCommand("effect clear @a");
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            player.setHealth(player.getMaxHealth());
        });
        look(server, head.x, o.getY() + EYE_HEIGHT, head.z, head.x + 4, o.getY() + 2, head.z + 4);
        context.waitTicks(4);
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ColonyBell.class, new AABB(o).inflate(10)).forEach(bell -> bell.setNoAi(false)));
        context.waitTicks(ColonyChain.STING_INTERVAL * 3);
        var hurt = server.computeOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            return new boolean[] { player.getHealth() < player.getMaxHealth(), player.hasEffect(MobEffects.POISON), player.hasEffect(MobEffects.SLOWNESS) };
        });
        System.out.println("[Colony] a player under it was hurt " + hurt[0] + ", poisoned " + hurt[1] + ", slowed " + hurt[2]);
        if (!hurt[0] || !hurt[1] || !hurt[2])
            throw new AssertionError("A player under a bell should be stung, poisoned and slowed");
        cleanUp(context, server);
    }

    // Lures --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos LURES = new BlockPos(620, 150, 0);

    /** An arrow landing away from it draws its head over; with no noise, a lamp it can see does. */
    private static void lures(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = LURES;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -16, 16, -16, 16, 9);
            return colony(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 4).getId();
        });
        context.waitTicks(40);
        var landing = new Vec3(o.getX() + 0.5, o.getY(), o.getZ() + 10.5);
        double before = server.computeOnServer(minecraft -> horizontal(bell(minecraft, id).position(), landing));
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var arrow = new Arrow(level, landing.x, landing.y + 3, landing.z, new net.minecraft.world.item.ItemStack(Items.ARROW), null);
            arrow.setDeltaMovement(0, -1, 0);
            level.addFreshEntity(arrow);
        });
        context.waitTicks(100);
        double after = server.computeOnServer(minecraft -> horizontal(bell(minecraft, id).position(), landing));
        System.out.println("[Colony] an arrow landing " + before + " off drew its head to " + after);
        if (after > before - 2)
            throw new AssertionError("An arrow's landing should draw the Colony: from " + before + " only to " + after);

        // Out of earshot of that, a lamp set on the other side draws it instead
        var lamp = new BlockPos(o.getX() - 8, o.getY(), o.getZ());
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(lamp, Blocks.GLOWSTONE.defaultBlockState()));
        context.waitTicks(ColonyChain.NOISE_MEMORY);
        double lampBefore = server.computeOnServer(minecraft -> horizontal(bell(minecraft, id).position(), Vec3.atCenterOf(lamp)));
        context.waitTicks(160);
        double lampAfter = server.computeOnServer(minecraft -> horizontal(bell(minecraft, id).position(), Vec3.atCenterOf(lamp)));
        System.out.println("[Colony] a lamp " + lampBefore + " off drew its head to " + lampAfter);
        if (lampAfter > lampBefore - 2)
            throw new AssertionError("A lamp should draw the Colony: from " + lampBefore + " only to " + lampAfter);
        cleanUp(context, server);
    }

    private static double horizontal(Vec3 a, Vec3 b)
    {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    // Severing -----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos SEVER = new BlockPos(680, 150, 0);

    /**
     * A middle bell struck dead parts the chain into two colonies that drift apart; a bell then cut loose from the end of one dies alone, and counts as the
     * player's kill.
     */
    private static void severing(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = SEVER;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -14, 14, -14, 14, 9);
            return colony(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, LENGTH).getId();
        });
        context.waitTicks(UNROLL_TICKS);
        int[] ends = server.computeOnServer(minecraft ->
        {
            var chain = chain(bell(minecraft, id));
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var cut = chain.get(3);
            cut.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), 1000);
            return new int[] { chain.get(2).getId(), chain.get(4).getId(), chain.get(0).getId() };
        });
        context.waitTicks(2);
        var lengths = server.computeOnServer(minecraft -> new int[] { chain(bell(minecraft, ends[2])).size(), chain(bell(minecraft, ends[1])).size(),
                bell(minecraft, ends[1]).leader() == null ? 1 : 0 });
        double apart = server.computeOnServer(minecraft -> bell(minecraft, ends[0]).distanceTo(bell(minecraft, ends[1])));
        context.takeScreenshot("colony-severed");
        context.waitTicks(ColonyChain.PART_TICKS);
        double drifted = server.computeOnServer(minecraft -> bell(minecraft, ends[0]).distanceTo(bell(minecraft, ends[1])));
        System.out.println("[Colony] cut in the middle it parted into " + lengths[0] + " and " + lengths[1] + " bells, " + apart + " then " + drifted + " apart");
        if (lengths[0] != 3 || lengths[1] != 4 || lengths[2] != 1)
            throw new AssertionError("Cutting the fourth of eight should leave three and four, the four with a head of its own, not " + lengths[0] + " and "
                                     + lengths[1]);
        if (drifted < apart + 1)
            throw new AssertionError("The two halves should drift apart: " + apart + " then " + drifted);

        // The second of the three cut: its head is left alone and dies to the player who cut it
        int lone = server.computeOnServer(minecraft ->
        {
            var front = chain(bell(minecraft, ends[2]));
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            front.get(1).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), 1000);
            return front.get(0).getId();
        });
        context.waitTicks(ColonyChain.LONE_TICKS / 2);
        context.takeScreenshot("colony-lone");
        server.computeOnServer(minecraft -> gone(minecraft, lone));
        for (int tick = 0; tick < ColonyChain.LONE_TICKS + 20 && !server.computeOnServer(minecraft -> gone(minecraft, lone)); tick++)
            context.waitTick();
        if (!server.computeOnServer(minecraft -> gone(minecraft, lone)))
            throw new AssertionError("A bell left alone should die");
        System.out.println("[Colony] a bell left alone died");
        cleanUp(context, server);
    }

    // Drops --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(740, 150, 0);

    /** Colonies of three cut in the middle: both ends die alone, and only the last of each drops what the colony leaves, its sin metal now and then. */
    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        var heads = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -12, 12, -12, 12, 9);
            var ids = new ArrayList<Integer>();
            for (int i = 0; i < COLONIES; i++)
                ids.add(colony(level, o.getX() + 0.5 + (i % 4) * 5 - 7.5, o.getY(), o.getZ() + 0.5 + (i / 4) * 8 - 4, 3).getId());
            return ids;
        });
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            for (int id : heads)
            {
                var chain = chain(bell(minecraft, id));
                chain.get(1).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), 1000);
            }
        });
        context.waitTicks(ColonyChain.LONE_TICKS + 20);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            int alive = level.getEntitiesOfClass(ColonyBell.class, new AABB(o).inflate(20), ColonyBell::isAlive).size();
            int crystalStacks = 0, crystals = 0, ingots = 0, sacs = 0, other = 0;
            for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(20)))
            {
                var stack = item.getItem();
                if (stack.is(Items.PRISMARINE_CRYSTALS))
                {
                    crystalStacks++;
                    crystals += stack.getCount();
                }
                else if (stack.is(VoidHeartItems.LISTLESS_LEAD_INGOT))
                    ingots += stack.getCount();
                else if (stack.is(Items.GLOW_INK_SAC))
                    sacs += stack.getCount();
                else
                    other++;
            }
            return new int[] { alive, crystalStacks, crystals, ingots, sacs, other };
        });
        System.out.println("[Colony] " + COLONIES + " colonies cut down left " + counts[0] + " bells, " + counts[1] + " stacks of " + counts[2]
                           + " prismarine crystals, " + counts[3] + " listless lead ingots, " + counts[4] + " glow ink sacs and " + counts[5] + " other items");
        if (counts[0] != 0)
            throw new AssertionError(counts[0] + " bells outlived their colonies");
        if (counts[1] != COLONIES)
            throw new AssertionError("Each colony's last bell should drop its remains once, but " + counts[1] + " stacks of crystals fell from " + COLONIES);
        if (counts[3] == 0)
            throw new AssertionError("No colony in " + COLONIES + " dropped the Still Depths' sin metal");
        cleanUp(context, server);
    }

    // Jet ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos JET = new BlockPos(800, 150, 0);

    /** A smoker erupting under a bell burns it. */
    private static void jet(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = JET;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -8, 8, -8, 8, 9);
            level.setBlockAndUpdate(o.below(), VoidHeartBlocks.SMOKER_VENT.defaultBlockState());
            var head = colony(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 3);
            chain(head).forEach(bell -> bell.setNoAi(true));
            return head.getId();
        });
        context.waitTicks(20);
        // Held over the vent, low enough for its jet to reach
        server.runOnServer(minecraft ->
        {
            var head = bell(minecraft, id);
            head.snapTo(o.getX() + 0.5, o.getY() + 2, o.getZ() + 0.5, 0, 0);
        });
        float before = server.computeOnServer(minecraft -> bell(minecraft, id).getMaxHealth());
        long seed = SmokerCycle.seed(o.below());
        waitFor(context, server, "the smoker to erupt", minecraft -> SmokerCycle.phase(seed, minecraft.overworld().getGameTime()) == SmokerCycle.Phase.ERUPTING);
        look(server, o.getX() + 0.5, o.getY() + 3, o.getZ() + 7, o.getX() + 0.5, o.getY() + 2, o.getZ() + 0.5);
        context.waitTicks(25);
        context.takeScreenshot("colony-jet");
        float after = server.computeOnServer(minecraft -> gone(minecraft, id) ? 0 : bell(minecraft, id).getHealth());
        System.out.println("[Colony] a smoker's jet took its bell from " + before + " to " + after);
        if (after >= before)
            throw new AssertionError("A smoker's jet should burn a bell over it");
        cleanUp(context, server);
    }

    // A real trench ------------------------------------------------------------------------------------------------------------------

    private record Haunt(DungeonAddress address, BlockPos colony) {}

    private static Haunt haunt(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.DEPTHS, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.COLONY)
                    return new Haunt(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No trench with a colony found");
    }

    private static void inTrench(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var haunt = haunt(seed);
        var spot = haunt.colony();
        System.out.println("[Colony] haunting " + haunt.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a colony near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(ColonyBell.class, new AABB(spot).inflate(24)).isEmpty());
        context.waitTicks(40);
        var found = server.computeOnServer(minecraft ->
        {
            var bells = VoidDungeons.level(minecraft).getEntitiesOfClass(ColonyBell.class, new AABB(spot).inflate(32));
            var head = bells.stream().filter(bell -> bell.leader() == null)
                    .min(Comparator.comparingDouble(bell -> bell.distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
            int tracked = (int) bells.stream().filter(bell -> bell.entityTags().contains(DungeonMobSpawner.TRACKED_TAG)).count();
            return new Object[] { head.position(), bells.size(), tracked, chain(head).size() };
        });
        var position = (Vec3) found[0];
        System.out.println("[Colony] its head hangs " + horizontal(position, Vec3.atBottomCenterOf(spot)) + " across and " + (position.y - spot.getY())
                           + " over its planned spot, " + found[1] + " bells near, " + found[3] + " in its chain, " + found[2] + " counted toward clearing");
        if ((int) found[3] < ColonyChain.FEWEST_BELLS)
            throw new AssertionError("A colony in a trench should grow at least " + ColonyChain.FEWEST_BELLS + " bells, not " + found[3]);
        if ((int) found[2] != 1)
            throw new AssertionError("Exactly one bell of a colony should count toward clearing its dungeon, not " + found[2]);

        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, position));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, position.x, position.y - 1, position.z);
        context.waitTicks(20);
        context.takeScreenshot("colony-trench");
        var far = server.computeOnServer(minecraft -> farView(minecraft, position));
        if (far != null)
        {
            look(server, "voidheart:dungeons", far.x, far.y, far.z, position.x, position.y - 1, position.z);
            context.waitTicks(20);
            System.out.println("[Colony] seen from " + Math.sqrt(far.distanceToSqr(position)) + " away");
            context.takeScreenshot("colony-trench-far");
        }
        else
            System.out.println("[Colony] no far view of it found");
    }

    /** The nearest open spot four to ten blocks from it, below it, with nothing between, to see it from. */
    private static Vec3 viewpoint(MinecraftServer minecraft, Vec3 at)
    {
        var found = view(minecraft, at, 4, 10);
        return found != null ? found : at.add(0.5, 2, 6);
    }

    /** A spot twenty to forty blocks away with a clear line to it, to see its glow through the fog. */
    private static Vec3 farView(MinecraftServer minecraft, Vec3 at)
    {
        return view(minecraft, at, 16, 40);
    }

    private static Vec3 view(MinecraftServer minecraft, Vec3 at, int near, int far)
    {
        var level = VoidDungeons.level(minecraft);
        var target = at.add(0, -1, 0);
        for (int reach = near; reach <= far; reach += 2)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = -2; up <= (near > 10 ? 8 : 2); up += 1)
                {
                    var eye = at.add(Math.cos(angle) * reach, up, Math.sin(angle) * reach);
                    var feet = BlockPos.containing(eye.x, eye.y - EYE_HEIGHT, eye.z);
                    if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty())
                        continue;
                    var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, target, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS)
                        return eye;
                }
            }
        }
        return null;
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
