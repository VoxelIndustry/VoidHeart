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
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.saltpits.FiredampTile;
import net.voxelindustry.voidheart.common.content.saltpits.Penitent;
import net.voxelindustry.voidheart.common.content.saltpits.PenitentRules;
import net.voxelindustry.voidheart.common.content.saltpits.PenitentRules.Hood;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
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
 * The Salt Pits' Penitent: its poses at ease, casting its hook, jabbing and clawing at its burning hood; its hook catching a pig and dragging it in;
 * in a pit with two pockets of firedamp, its soaked hood shrugging off the first pocket's burn and drying, then, dry and burning, standing in the
 * second pocket without lighting it, and its lamp telling gas from none; what one drops when a player kills it; and in real Salt Pits, one standing
 * in the gas where its plan puts it.
 */
public class PenitentClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
    /** How long a burning Penitent stands in idle gas, past several of the gas's looks for a spark. */
    private static final int STAND_IN_GAS_TICKS = 100;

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
            context.runOnClient(PenitentClientTest::checkSoundsResolve);

            poses(context, server, waitForChunks);
            hook(context, server, waitForChunks);
            gas(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(VoidHeartSounds.PENITENT_HOOK, VoidHeartSounds.PENITENT_CATCH, VoidHeartSounds.PENITENT_JAB, VoidHeartSounds.PENITENT_DRY,
                    VoidHeartSounds.PENITENT_CATCH_FIRE), "the Penitent's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inPits(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.PENITENT.ambient(), VoidHeartSounds.PENITENT.hurt(), VoidHeartSounds.PENITENT.death(), VoidHeartSounds.PENITENT.step(),
                VoidHeartSounds.PENITENT_HOOK, VoidHeartSounds.PENITENT_CATCH, VoidHeartSounds.PENITENT_JAB, VoidHeartSounds.PENITENT_DRY,
                VoidHeartSounds.PENITENT_CATCH_FIRE);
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

    /** A floor of rock salt round o, open up to height. */
    private static void pad(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1, int height)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), SaltPitsContent.ROCK_SALT.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** A Penitent standing at the middle of o's block facing south, that cannot walk but casts and strikes. */
    private static Penitent penitent(ServerLevel level, BlockPos o)
    {
        var penitent = VoidHeartEntities.PENITENT.create(level, EntitySpawnReason.COMMAND);
        if (penitent == null)
            throw new AssertionError("No Penitent could be made");
        penitent.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
        penitent.setYBodyRot(0);
        penitent.setYHeadRot(0);
        penitent.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        penitent.setPersistenceRequired();
        level.addFreshEntity(penitent);
        return penitent;
    }

    private static Penitent find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Penitent penitent))
            throw new AssertionError("The Penitent " + id + " is gone");
        return penitent;
    }

    private static Penitent findOnClient(Minecraft minecraft, int id)
    {
        if (!(minecraft.level.getEntity(id) instanceof Penitent penitent))
            throw new AssertionError("The client never saw the Penitent " + id);
        return penitent;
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

    // Poses ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POSES = new BlockPos(500, 150, 0);

    /** One Penitent through each of its poses: at ease, its hook drawn back, thrown and yanked, a jab, and clawing at its burning hood. */
    private static void poses(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POSES;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -5, 5, -5, 8, 5);
            return penitent(level, o).getId();
        });
        Runnable front = () -> look(server, o.getX() + 2.5, o.getY() + 1.9, o.getZ() + 4.0, o.getX() + 0.5, o.getY() + 1.1, o.getZ() + 0.5);
        Runnable side = () -> look(server, o.getX() - 4.5, o.getY() + 1.8, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        front.run();
        settle(context, waitForChunks);
        context.takeScreenshot("penitent-at-ease");
        side.run();
        context.waitTicks(5);
        context.takeScreenshot("penitent-at-ease-side");

        // Its hook cast at nothing, seen from its side
        server.runOnServer(minecraft ->
        {
            var penitent = find(minecraft, id);
            if (!penitent.startHook(null))
                throw new AssertionError("A Penitent at ease should cast its hook");
        });
        context.waitFor(minecraft -> findOnClient(minecraft, id).hookTicks() >= PenitentRules.HOOK_WINDUP - 1, WAIT_LIMIT);
        context.takeScreenshot("penitent-hook-drawn");
        context.waitFor(minecraft -> findOnClient(minecraft, id).hookTicks() >= PenitentRules.HOOK_WINDUP + 2, WAIT_LIMIT);
        context.takeScreenshot("penitent-hook-thrown");
        context.waitFor(minecraft -> findOnClient(minecraft, id).hookTicks() >= PenitentRules.HOOK_WINDUP + 6, WAIT_LIMIT);
        context.takeScreenshot("penitent-hook-yanked");
        waitFor(context, server, "the cast to end", minecraft -> find(minecraft, id).hookTicks() == 0);

        server.runOnServer(minecraft -> find(minecraft, id).startJab());
        context.waitFor(minecraft -> findOnClient(minecraft, id).jabTicks() >= PenitentRules.JAB_WINDUP + 2, WAIT_LIMIT);
        context.takeScreenshot("penitent-jab");
        waitFor(context, server, "the jab to end", minecraft -> find(minecraft, id).jabTicks() == 0);

        // Its hood dried, then set alight: it claws at it
        front.run();
        server.runOnServer(minecraft ->
        {
            var penitent = find(minecraft, id);
            penitent.setHood(Hood.DRY);
            penitent.igniteForSeconds(4);
        });
        context.waitFor(minecraft -> findOnClient(minecraft, id).staggerTicks() >= 8, WAIT_LIMIT);
        context.takeScreenshot("penitent-burning");
        waitFor(context, server, "the stagger to end", minecraft -> find(minecraft, id).staggerTicks() == 0);
        context.waitTicks(10);
        context.takeScreenshot("penitent-dry");
        server.runCommand("kill @e[type=!player]");
    }

    // The hook -------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos HOOK = new BlockPos(560, 150, 0);

    /** A pig four blocks before it is caught on its hook, hurt and dragged in to its feet. */
    private static void hook(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HOOK;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 8, 5);
            return new int[] { penitent(level, o).getId(), pig(level, o.getX() + 0.5, o.getY(), o.getZ() + 4.5) };
        });
        look(server, o.getX() - 5.5, o.getY() + 2.4, o.getZ() + 2.5, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 2.5);
        settle(context, waitForChunks);
        context.takeScreenshot("penitent-hook-before");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            if (!(level.getEntity(ids[1]) instanceof Pig pig) || !find(minecraft, ids[0]).startHook(pig))
                throw new AssertionError("The Penitent should cast at the pig");
        });
        context.waitFor(minecraft -> findOnClient(minecraft, ids[0]).hookTicks() >= PenitentRules.HOOK_WINDUP + 3, WAIT_LIMIT);
        context.takeScreenshot("penitent-hook-catch");
        waitFor(context, server, "the cast to end", minecraft -> find(minecraft, ids[0]).hookTicks() == 0);
        context.waitTicks(20);
        float[] pig = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var penitent = find(minecraft, ids[0]);
            return level.getEntity(ids[1]) instanceof Pig alive ? new float[] { alive.getHealth(), alive.getMaxHealth(), alive.distanceTo(penitent) } : new float[] { 0, 1, 0 };
        });
        context.takeScreenshot("penitent-hook-after");
        System.out.println("[Penitent] its hook left the pig at " + pig[0] + " of " + pig[1] + " health, " + pig[2] + " from it");
        if (pig[0] >= pig[1])
            throw new AssertionError("Its hook should hurt what it catches");
        if (pig[2] > 2.5F)
            throw new AssertionError("Its hook should drag the pig in to it, the pig lies " + pig[2] + " away");
        server.runCommand("kill @e[type=!player]");
    }

    // The gas --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos GAS = new BlockPos(620, 150, 0);
    /** Where the second pocket lies from the first. */
    private static final int SECOND = 10;
    private static final int POCKET = 4;

    /** A pocket of gas over a seep, POCKET wide each way from x0 z0 and three high. */
    private static BlockPos pocket(ServerLevel level, BlockPos o)
    {
        var seep = o.offset(POCKET / 2, -1, POCKET / 2);
        level.setBlockAndUpdate(seep, SaltPitsContent.FIREDAMP_SEEP.defaultBlockState());
        var cells = new ArrayList<BlockPos>();
        for (int x = 0; x < POCKET; x++)
        {
            for (int z = 0; z < POCKET; z++)
            {
                for (int y = 0; y < 3; y++)
                    cells.add(o.offset(x, y, z));
            }
        }
        if (!(level.getBlockEntity(seep) instanceof FiredampTile tile))
            throw new AssertionError("The seep holds no tile");
        tile.hold(cells);
        return seep;
    }

    private static FiredampTile tile(MinecraftServer minecraft, BlockPos seep)
    {
        if (!(minecraft.overworld().getBlockEntity(seep) instanceof FiredampTile tile))
            throw new AssertionError("The seep at " + seep.toShortString() + " holds no tile");
        return tile;
    }

    /**
     * Two pockets side by side. A soaked Penitent in the first is caught by its burn and only dries; then, dry and set alight, it stands in the second
     * without lighting it, burning as anything else would. Its lamp burns blue in idle gas and plain away from it.
     */
    private static void gas(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        server.runCommand("time set midnight");
        var o = GAS;
        arrive(context, server, waitForChunks, o.offset(SECOND / 2, 0, 0));
        var seeps = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -3, SECOND + POCKET + 3, -3, POCKET + 3, 4);
            return new BlockPos[] { pocket(level, o), pocket(level, o.offset(SECOND, 0, 0)) };
        });
        // Away from both pockets first, so its lamp should burn plain
        int id = server.computeOnServer(minecraft -> penitent(minecraft.overworld(), o.offset(SECOND / 2 + 1, 0, POCKET + 2)).getId());
        look(server, o.getX() + SECOND / 2.0 + 1, o.getY() + 2.5, o.getZ() + POCKET + 7.5, o.getX() + SECOND / 2.0 + 1, o.getY() + 0.8, o.getZ() + POCKET / 2.0);
        settle(context, waitForChunks);
        context.waitTicks(20);
        boolean awayNearGas = context.computeOnClient(minecraft -> findOnClient(minecraft, id).nearGas());
        context.takeScreenshot("penitent-lamp-away");
        if (awayNearGas)
            throw new AssertionError("Its lamp should burn plain far from gas");

        // Into the first pocket: its lamp turns blue
        server.runOnServer(minecraft -> find(minecraft, id).snapTo(o.getX() + 1.5, o.getY(), o.getZ() + 1.5, 0, 0));
        context.waitFor(minecraft -> findOnClient(minecraft, id).nearGas(), WAIT_LIMIT);
        look(server, o.getX() + 1.5, o.getY() + 1.9, o.getZ() + 5.5, o.getX() + 1.5, o.getY() + 1.0, o.getZ() + 1.5);
        context.waitTicks(10);
        context.takeScreenshot("penitent-lamp-gas");

        // A burning husk lights the first pocket with the Penitent soaked inside it
        float before = server.computeOnServer(minecraft -> find(minecraft, id).getHealth());
        var husk = server.computeOnServer(minecraft -> spawnHusk(minecraft, o.getX() + 3.5, o.getY(), o.getZ() + 3.5));
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(husk).igniteForSeconds(20));
        waitFor(context, server, "the first pocket to light", minecraft -> tile(minecraft, seeps[0]).isLit());
        context.waitTicks(15);
        context.takeScreenshot("penitent-gas-burning");
        waitFor(context, server, "the first pocket to burn out", minecraft -> tile(minecraft, seeps[0]).isSpent());
        var after = server.computeOnServer(minecraft ->
        {
            var penitent = find(minecraft, id);
            var burnt = (LivingEntity) minecraft.overworld().getEntity(husk);
            return new Object[] { penitent.getHealth(), penitent.hood(), penitent.isOnFire(), burnt == null ? 0F : burnt.getHealth() };
        });
        System.out.println("[Penitent] the first burn left it at " + after[0] + " of " + before + " health, its hood " + after[1] + ", on fire " + after[2]
                + "; the husk at " + after[3]);
        if ((float) after[0] < before)
            throw new AssertionError("A soaked hood should shrug off the burn, it lost " + (before - (float) after[0]));
        if (after[1] != Hood.DRY)
            throw new AssertionError("The burn should dry its hood, it is " + after[1]);
        if ((boolean) after[2])
            throw new AssertionError("A soaked hood should not be left burning");
        context.waitTicks(5);
        context.takeScreenshot("penitent-gas-dried");
        server.runCommand("kill @e[type=husk]");

        // Dry, set alight, into the second pocket: the gas waits
        server.runOnServer(minecraft ->
        {
            var penitent = find(minecraft, id);
            penitent.snapTo(o.getX() + SECOND + 1.5, o.getY(), o.getZ() + 1.5, 0, 0);
            penitent.igniteForSeconds(4);
        });
        look(server, o.getX() + SECOND + 1.5, o.getY() + 1.9, o.getZ() + 5.5, o.getX() + SECOND + 1.5, o.getY() + 1.0, o.getZ() + 1.5);
        boolean[] staggered = { false };
        for (int tick = 0; tick < STAND_IN_GAS_TICKS; tick++)
        {
            if (server.computeOnServer(minecraft -> find(minecraft, id).staggerTicks() > 0))
                staggered[0] = true;
            if (tick == 10)
                context.takeScreenshot("penitent-burning-in-gas");
            context.waitTick();
        }
        var second = server.computeOnServer(minecraft ->
        {
            var tile = tile(minecraft, seeps[1]);
            var penitent = find(minecraft, id);
            return new Object[] { tile.isIdle(), penitent.getHealth(), penitent.nearGas(), penitent.inGas() };
        });
        System.out.println("[Penitent] burning in the second pocket: gas idle " + second[0] + ", health " + second[1] + ", lamp near gas " + second[2]
                + ", in gas " + second[3] + ", staggered " + staggered[0]);
        if (!(boolean) second[0])
            throw new AssertionError("A burning Penitent should never light the gas it stands in");
        if ((boolean) second[3] == false)
            throw new AssertionError("The Penitent should stand in the second pocket's gas");
        if ((float) second[1] >= (float) after[0])
            throw new AssertionError("A dry Penitent should burn like anything else");
        if (!staggered[0])
            throw new AssertionError("A dry Penitent catching fire should stagger");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("time set noon");
    }

    private static UUID spawnHusk(MinecraftServer minecraft, double x, double y, double z)
    {
        var level = minecraft.overworld();
        var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.snapTo(x, y, z, 90, 0);
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        return husk.getUUID();
    }

    // Drops ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(700, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 4, 4);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int salt = 0, ingots = 0, bare = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var penitent = penitent(level, o);
                penitent.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (penitent.isAlive())
                    throw new AssertionError("A Penitent struck by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(VoidHeartItems.SALT))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.COVETOUS_COPPER_INGOT))
                        ingots += stack.getCount();
                    item.discard();
                }
                salt += here;
                if (here == 0)
                    bare++;
            }
            return new int[] { salt, ingots, bare };
        });
        System.out.println("[Penitent] " + KILLS + " kills dropped " + counts[0] + " salt and " + counts[1] + " covetous copper ingots");
        if (counts[2] > 0)
            throw new AssertionError(counts[2] + " of " + KILLS + " Penitents dropped no salt");
        if (counts[1] == 0)
            throw new AssertionError("None of " + KILLS + " Penitents killed by a player dropped an ingot");
        context.waitTicks(2);
    }

    // The Salt Pits --------------------------------------------------------------------------------------------------------------------

    private record Station(DungeonAddress address, BlockPos penitent) {}

    private static Station station(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.SALT_PITS, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.PENITENT)
                    return new Station(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No Salt Pits with a Penitent found");
    }

    private static Penitent nearest(MinecraftServer minecraft, BlockPos spot)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(Penitent.class, new AABB(spot).inflate(24));
        if (found.isEmpty())
            throw new AssertionError("No Penitent stands near " + spot.toShortString());
        return found.stream().min(java.util.Comparator.comparingDouble(penitent -> penitent.distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
    }

    /** One stands in the gas where its pit's plan puts it, its lamp burning blue. */
    private static void inPits(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var station = station(seed);
        var spot = station.penitent();
        System.out.println("[Penitent] keeping " + station.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 6, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 2.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a Penitent to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Penitent.class, new AABB(spot).inflate(24)).isEmpty());
        var at = server.computeOnServer(minecraft ->
        {
            var penitent = nearest(minecraft, spot);
            // Held still for the camera
            penitent.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            return penitent.position();
        });
        System.out.println("[Penitent] it stands " + Math.sqrt(at.distanceToSqr(Vec3.atBottomCenterOf(spot))) + " from its planned spot");
        waitFor(context, server, "its lamp to find the gas", minecraft -> nearest(minecraft, spot).nearGas());
        boolean inGas = server.computeOnServer(minecraft -> nearest(minecraft, spot).inGas());
        System.out.println("[Penitent] in the gas " + inGas);
        if (!inGas)
            throw new AssertionError("A Penitent should stand in its pocket's gas");
        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, nearest(minecraft, spot)));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, at.x, at.y + 1.1, at.z);
        context.waitTicks(20);
        context.takeScreenshot("penitent-pits");
    }

    /** An open spot three to five blocks from it, a little over its head, with nothing between, to see it from. */
    private static Vec3 viewpoint(MinecraftServer minecraft, Penitent penitent)
    {
        var level = VoidDungeons.level(minecraft);
        var target = penitent.position().add(0, 1.1, 0);
        for (int reach = 5; reach >= 3; reach--)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = 1.4; up >= 0.4; up -= 0.5)
                {
                    var eye = penitent.position().add(Math.cos(angle) * reach, up + 0.8, Math.sin(angle) * reach);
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
        System.out.println("[Penitent] no clear view of it found, looking from above");
        return penitent.position().add(0.5, 5, 2.5);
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
