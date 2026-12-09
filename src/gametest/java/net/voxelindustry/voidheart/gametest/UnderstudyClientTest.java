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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.theatre.LimelightBlock;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.common.content.theatre.Understudy;
import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire;
import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire.Act;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Grand Theatre's Understudy: blank, then dressed as a player in armour and crouching as they crouch; learning each kind of blow a player lands
 * on it and nothing from a stick; each act it learned played at a sturdy pig, posed in its windup and its strike, with what it does; a limelight's
 * beam making it perform, a flourish before its act and faster on its feet; what it drops; and in a real Grand Theatre, one standing where its plan
 * puts it.
 */
public class UnderstudyClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
    private static final float STURDY = 100;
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
            context.runOnClient(UnderstudyClientTest::checkSoundsResolve);

            mirror(context, server, waitForChunks);
            learning(context, server, waitForChunks);
            acts(context, server, waitForChunks);
            limelight(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(VoidHeartSounds.UNDERSTUDY_DRESS, VoidHeartSounds.UNDERSTUDY_LEARN, VoidHeartSounds.UNDERSTUDY_SWING, VoidHeartSounds.UNDERSTUDY_CHOP,
                    VoidHeartSounds.UNDERSTUDY_THRUST, VoidHeartSounds.UNDERSTUDY_SLAM, VoidHeartSounds.UNDERSTUDY_LOOSE, VoidHeartSounds.UNDERSTUDY_FLOURISH),
                    "the Understudy's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inTheatre(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            server.runCommand("clear @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.UNDERSTUDY.ambient(), VoidHeartSounds.UNDERSTUDY.hurt(), VoidHeartSounds.UNDERSTUDY.death(), VoidHeartSounds.UNDERSTUDY.step(),
                VoidHeartSounds.UNDERSTUDY_LEARN, VoidHeartSounds.UNDERSTUDY_DRESS, VoidHeartSounds.UNDERSTUDY_FLOURISH, VoidHeartSounds.UNDERSTUDY_SWING,
                VoidHeartSounds.UNDERSTUDY_CHOP, VoidHeartSounds.UNDERSTUDY_THRUST, VoidHeartSounds.UNDERSTUDY_SLAM, VoidHeartSounds.UNDERSTUDY_LOOSE);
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

    /** An Understudy at the middle of o's block facing south, held still if asked, knowing what it is given. */
    private static Understudy understudy(ServerLevel level, BlockPos o, boolean held, Act... known)
    {
        var understudy = VoidHeartEntities.UNDERSTUDY.create(level, EntitySpawnReason.COMMAND);
        if (understudy == null)
            throw new AssertionError("No Understudy could be made");
        understudy.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
        face(understudy, 0);
        if (held)
            understudy.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        int repertoire = 0;
        for (var act : known)
            repertoire |= act.bit();
        understudy.setRepertoire(repertoire);
        understudy.setPersistenceRequired();
        level.addFreshEntity(understudy);
        return understudy;
    }

    private static Understudy face(Understudy understudy, float yaw)
    {
        understudy.setYRot(yaw);
        understudy.setYBodyRot(yaw);
        understudy.setYHeadRot(yaw);
        return understudy;
    }

    private static Understudy find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Understudy understudy))
            throw new AssertionError("The Understudy " + id + " is gone");
        return understudy;
    }

    private static Understudy findOnClient(Minecraft minecraft, int id)
    {
        if (!(minecraft.level.getEntity(id) instanceof Understudy understudy))
            throw new AssertionError("The client never saw the Understudy " + id);
        return understudy;
    }

    /** A pig that stands still and takes a hundred health of blows, to measure what lands. */
    private static int pig(ServerLevel level, double x, double y, double z)
    {
        var pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(x, y, z, 180, 0);
        pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(STURDY);
        pig.setHealth(STURDY);
        pig.setPersistenceRequired();
        level.addFreshEntity(pig);
        return pig.getId();
    }

    private static float pigHealth(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof Pig pig ? pig.getHealth() : 0;
    }

    // The mirror -----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos MIRROR = new BlockPos(500, 150, 0);

    /** Blank until it sees a player, then dressed in a copy of their armour; crouching as they crouch. */
    private static void mirror(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = MIRROR;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -6, 6, -6, 10, 5, Blocks.DARK_OAK_PLANKS);
            return understudy(level, o, true).getId();
        });
        Runnable front = () -> look(server, o.getX() + 2.5, o.getY() + 2.4, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        Runnable side = () -> look(server, o.getX() - 4.5, o.getY() + 2.0, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        front.run();
        settle(context, waitForChunks);
        context.takeScreenshot("understudy-blank");
        side.run();
        context.waitTicks(5);
        context.takeScreenshot("understudy-blank-side");

        // A player in armour comes into its sight
        server.runCommand("item replace entity @a armor.head with minecraft:iron_helmet");
        server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
        server.runCommand("item replace entity @a armor.legs with minecraft:golden_leggings");
        server.runCommand("item replace entity @a armor.feet with minecraft:chainmail_boots");
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 60 4 true");
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 6.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        waitFor(context, server, "it to dress as the player", minecraft -> find(minecraft, id).costume(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE));
        var costume = server.computeOnServer(minecraft ->
        {
            var understudy = find(minecraft, id);
            return List.of(understudy.costume(EquipmentSlot.HEAD).getItem(), understudy.costume(EquipmentSlot.CHEST).getItem(),
                    understudy.costume(EquipmentSlot.LEGS).getItem(), understudy.costume(EquipmentSlot.FEET).getItem(),
                    understudy.getItemBySlot(EquipmentSlot.CHEST).getItem());
        });
        System.out.println("[Understudy] dressed as the player in " + costume.subList(0, 4) + ", wearing as equipment " + costume.get(4));
        if (costume.get(0) != Items.IRON_HELMET || costume.get(2) != Items.GOLDEN_LEGGINGS || costume.get(3) != Items.CHAINMAIL_BOOTS)
            throw new AssertionError("It should copy each piece the player wears: " + costume);
        if (costume.get(4) != Items.AIR)
            throw new AssertionError("Its copy is a look only, never worn as equipment");
        server.runCommand("gamemode spectator @a");
        front.run();
        context.waitTicks(10);
        context.takeScreenshot("understudy-dressed");

        // The player crouches in its sight; it crouches with them
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 60 4 true");
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 6.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        server.runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().setShiftKeyDown(true));
        waitFor(context, server, "it to crouch with the player", minecraft -> find(minecraft, id).getPose() == Pose.CROUCHING);
        server.runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().setShiftKeyDown(false));
        waitFor(context, server, "it to stand with the player", minecraft -> find(minecraft, id).getPose() == Pose.STANDING);
        System.out.println("[Understudy] crouched and stood again with the player");
        server.runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().setShiftKeyDown(true));
        waitFor(context, server, "it to crouch again", minecraft -> find(minecraft, id).getPose() == Pose.CROUCHING);
        // Seen from the crouching player's own eyes
        context.waitFor(minecraft -> findOnClient(minecraft, id).isCrouching(), WAIT_LIMIT);
        context.waitTicks(5);
        context.takeScreenshot("understudy-crouching");
        server.runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().setShiftKeyDown(false));
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
        server.runCommand("clear @a");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // Learning -------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos LEARN = new BlockPos(560, 150, 0);

    /** Each kind of blow a player lands teaches it an act; a stick teaches it nothing. */
    private static void learning(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = LEARN;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -5, 5, -5, 8, 5, Blocks.DARK_OAK_PLANKS);
            return understudy(level, o, true).getId();
        });
        look(server, o.getX() + 2.5, o.getY() + 2.4, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        settle(context, waitForChunks);
        var learned = new ArrayList<String>();
        record Lesson(String what, net.minecraft.world.item.Item held, Act teaches) {}
        for (var lesson : List.of(new Lesson("a stick", Items.STICK, null), new Lesson("a sword", Items.IRON_SWORD, Act.SWORD),
                new Lesson("an axe", Items.IRON_AXE, Act.AXE), new Lesson("a mace", Items.MACE, Act.MACE), new Lesson("a trident", Items.TRIDENT, Act.TRIDENT)))
        {
            server.runCommand("item replace entity @a weapon.mainhand with " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(lesson.held()));
            int before = server.computeOnServer(minecraft -> find(minecraft, id).repertoire());
            int after = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var understudy = find(minecraft, id);
                understudy.damageCooldownTime = 0;
                understudy.hurtServer(level, level.damageSources().playerAttack(minecraft.getPlayerList().getPlayers().getFirst()), 1);
                return understudy.repertoire();
            });
            learned.add(lesson.what() + " -> " + UnderstudyRepertoire.known(after));
            int expected = lesson.teaches() == null ? before : before | lesson.teaches().bit();
            if (after != expected)
                throw new AssertionError("A blow with " + lesson.what() + " should teach " + lesson.teaches() + ", it knows " + UnderstudyRepertoire.known(after));
            if (lesson.teaches() == Act.SWORD)
            {
                context.waitTicks(8);
                context.takeScreenshot("understudy-learns-sword");
            }
        }
        // An arrow shot by a player teaches the bow
        int afterArrow = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var understudy = find(minecraft, id);
            var arrow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            understudy.damageCooldownTime = 0;
            understudy.hurtServer(level, level.damageSources().arrow(arrow, player), 1);
            return understudy.repertoire();
        });
        learned.add("an arrow -> " + UnderstudyRepertoire.known(afterArrow));
        if (!UnderstudyRepertoire.knows(afterArrow, Act.BOW))
            throw new AssertionError("An arrow should teach it the bow");
        // A blank one learns the trident from a thrown one too
        int thrown = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var blank = understudy(level, o.offset(3, 0, 0), true);
            var trident = new ThrownTrident(level, player, new ItemStack(Items.TRIDENT));
            blank.hurtServer(level, level.damageSources().trident(trident, player), 1);
            int known = blank.repertoire();
            blank.discard();
            trident.discard();
            return known;
        });
        learned.add("a thrown trident -> " + UnderstudyRepertoire.known(thrown));
        System.out.println("[Understudy] learned from " + learned);
        if (thrown != Act.TRIDENT.bit())
            throw new AssertionError("A thrown trident should teach it the trident, it knows " + UnderstudyRepertoire.known(thrown));
        server.runCommand("clear @a");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // Acts -----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos ACTS = new BlockPos(620, 150, 0);

    /** Each act played at a sturdy pig: its windup, its strike, and what it did. */
    private static void acts(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        record Scene(Act act, double distance) {}
        var report = new ArrayList<String>();
        int column = 0;
        for (var scene : List.of(new Scene(Act.SLAP, 1.8), new Scene(Act.SWORD, 2.0), new Scene(Act.AXE, 2.0), new Scene(Act.TRIDENT, 5.0),
                new Scene(Act.MACE, 4.0), new Scene(Act.BOW, 10.0)))
        {
            var o = ACTS.offset(column, 0, 0);
            column += 24;
            arrive(context, server, waitForChunks, o);
            var act = scene.act();
            int[] ids = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                pad(level, o, -6, 6, -4, 14, 5, Blocks.DARK_OAK_PLANKS);
                var understudy = act == Act.SLAP ? understudy(level, o, true) : understudy(level, o, true, act);
                return new int[] { understudy.getId(), pig(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5 + scene.distance()) };
            });
            double viewZ = o.getZ() + 0.5 + scene.distance() / 2;
            look(server, o.getX() - 5.5, o.getY() + 2.6, viewZ, o.getX() + 0.5, o.getY() + 1.2, viewZ);
            settle(context, waitForChunks);
            var start = server.computeOnServer(minecraft -> find(minecraft, ids[0]).position());
            server.runOnServer(minecraft ->
            {
                var understudy = find(minecraft, ids[0]);
                if (!understudy.startAct(act, (Pig) minecraft.overworld().getEntity(ids[1])))
                    throw new AssertionError("It should open its " + act);
            });
            int strike = UnderstudyRepertoire.strikeAt(act, false);
            String name = act.name().toLowerCase(java.util.Locale.ROOT);
            context.waitFor(minecraft -> findOnClient(minecraft, ids[0]).actTicks() >= strike - 1, WAIT_LIMIT);
            context.takeScreenshot("understudy-" + name + "-windup");
            context.waitFor(minecraft -> findOnClient(minecraft, ids[0]).actTicks() >= strike + 3 || findOnClient(minecraft, ids[0]).act() == null, WAIT_LIMIT);
            context.takeScreenshot("understudy-" + name + "-strike");
            waitFor(context, server, "its " + act + " to end", minecraft -> find(minecraft, ids[0]).act() == null);
            context.waitTicks(4);
            var result = server.computeOnServer(minecraft -> new double[] { STURDY - pigHealth(minecraft, ids[1]),
                    find(minecraft, ids[0]).position().distanceTo(start), find(minecraft, ids[0]).actCooldown() });
            report.add(act + " from " + scene.distance() + ": " + result[0] + " to the pig, carried " + String.format("%.2f", result[1]) + ", " + (int) result[2]
                       + " ticks before the next");
            // A slam strikes whole at its middle and half at its edge
            if (result[0] < act.damage * (act == Act.MACE ? 0.5 : 0.75))
                throw new AssertionError("Its " + act + " should land on a pig " + scene.distance() + " off, it took " + result[0]);
            if ((act == Act.TRIDENT || act == Act.MACE) && result[1] < 1.5)
                throw new AssertionError("Its " + act + " should carry it at the pig, it moved " + result[1]);
            server.runCommand("kill @e[type=!player]");
        }
        report.forEach(line -> System.out.println("[Understudy] " + line));

        // Its axe knocks a raised shield aside
        var o = ACTS.offset(column, 0, 0);
        arrive(context, server, waitForChunks, o);
        server.runCommand("gamemode survival @a");
        // An invulnerable player is no foe to it, so resistance keeps the player whole instead
        server.runCommand("effect give @a minecraft:resistance 60 4 true");
        server.runCommand("clear @a");
        server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
        server.runOnServer(minecraft -> pad(minecraft.overworld(), o, -4, 4, -4, 6, 5, Blocks.DARK_OAK_PLANKS));
        // Facing it, as a shield only blocks what comes from in front
        server.runCommand("tp @a " + (o.getX() + 0.5) + " " + o.getY() + " " + (o.getZ() + 2.5) + " 180 0");
        // The client counts a raised shield's ticks, so it is raised by holding the use key
        context.getInput().holdKey(options -> options.keyUse);
        waitFor(context, server, "the shield to be raised", minecraft -> minecraft.getPlayerList().getPlayers().getFirst().isBlocking());
        var shield = server.computeOnServer(minecraft ->
        {
            var understudy = understudy(minecraft.overworld(), o, true, Act.AXE);
            understudy.startAct(Act.AXE, minecraft.getPlayerList().getPlayers().getFirst());
            return understudy.getId();
        });
        boolean[] blocked = new boolean[1];
        waitFor(context, server, "its axe to end", minecraft -> find(minecraft, shield).act() == null);
        context.getInput().releaseKey(options -> options.keyUse);
        blocked[0] = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getCooldowns().isOnCooldown(new ItemStack(Items.SHIELD)));
        System.out.println("[Understudy] its axe on a raised shield left the shield " + (blocked[0] ? "knocked aside" : "up"));
        server.runCommand("gamemode spectator @a");
        server.runCommand("clear @a");
        server.runCommand("effect clear @a");
        server.runCommand("kill @e[type=!player]");
        if (!blocked[0])
            throw new AssertionError("Its axe should knock a raised shield aside");
    }

    // The limelight --------------------------------------------------------------------------------------------------------------------

    private static final BlockPos LIGHT = new BlockPos(800, 150, 0);

    /** In a limelight's beam it is lit and quicker; an act opened there begins with a flourish. */
    private static void limelight(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = LIGHT;
        var lamp = o.offset(0, 5, 0);
        double reach = (lamp.getY() + 0.6 - o.getY() - 1) / Math.tan(Math.toRadians(32));
        var stand = BlockPos.containing(o.getX() + 0.5, o.getY(), lamp.getZ() + 0.5 + reach);
        arrive(context, server, waitForChunks, stand);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -10, 10, -2, 18, 6, Blocks.DARK_OAK_PLANKS);
            for (int y = 0; y < 5; y++)
                level.setBlockAndUpdate(o.offset(0, y, 0), TheatreContent.THEATRE_MARBLE.defaultBlockState());
            level.setBlockAndUpdate(lamp, TheatreContent.LIMELIGHT.defaultBlockState().setValue(LimelightBlock.FACING, Direction.SOUTH));
            var understudy = understudy(level, stand, true, Act.SWORD);
            face(understudy, 180);
            return new int[] { understudy.getId(), pig(level, stand.getX() + 0.5, stand.getY(), stand.getZ() - 1.5) };
        });
        server.runCommand("time set midnight");
        look(server, stand.getX() + 6.5, stand.getY() + 3.0, stand.getZ() + 3.5, stand.getX() + 0.5, stand.getY() + 1.2, stand.getZ() + 0.5);
        settle(context, waitForChunks);
        long start = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        waitFor(context, server, "the beam to light it", minecraft -> find(minecraft, ids[0]).isLit());
        long waited = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - start;
        var lit = server.computeOnServer(minecraft ->
        {
            var understudy = find(minecraft, ids[0]);
            // It stands still here, so the light's quickening is read off its modifier rather than its speed
            var modifier = understudy.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Understudy.LIT_SPEED);
            double speed = modifier == null ? 0 : 1 + modifier.amount();
            boolean opened = understudy.startAct(Act.SWORD, (Pig) minecraft.overworld().getEntity(ids[1]));
            return new Object[] { speed, opened, understudy.isPerforming() };
        });
        System.out.println("[Understudy] lit by the beam after " + waited + " ticks; its speed times " + lit[0] + "; its sword opened "
                           + lit[1] + " performing " + lit[2]);
        if (!(boolean) lit[1] || !(boolean) lit[2])
            throw new AssertionError("An act opened in the light should open on a flourish");
        if ((double) lit[0] <= 1)
            throw new AssertionError("The light should quicken it");
        context.waitFor(minecraft -> findOnClient(minecraft, ids[0]).actTicks() >= UnderstudyRepertoire.FLOURISH_TICKS / 2, WAIT_LIMIT);
        context.takeScreenshot("understudy-flourish");
        waitFor(context, server, "its lit sword to end", minecraft -> find(minecraft, ids[0]).act() == null);
        var after = server.computeOnServer(minecraft -> new double[] { STURDY - pigHealth(minecraft, ids[1]), find(minecraft, ids[0]).actCooldown() });
        System.out.println("[Understudy] its lit sword took " + after[0] + " from the pig, " + (int) after[1] + " ticks before the next");
        if (after[0] < Act.SWORD.damage * 0.75)
            throw new AssertionError("Its lit sword should still land");
        if (after[1] > UnderstudyRepertoire.recovery(Act.SWORD, true))
            throw new AssertionError("In the light it should recover in half the time");
        server.runCommand("time set noon");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // Drops ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(860, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        server.runCommand("item replace entity @a armor.head with minecraft:iron_helmet");
        server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 4, 4, Blocks.DARK_OAK_PLANKS);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int string = 0, ingots = 0, armour = 0, none = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var understudy = understudy(level, o, true);
                understudy.dressAs(level, player);
                understudy.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (understudy.isAlive())
                    throw new AssertionError("An Understudy struck by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(Items.STRING))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.RAVENOUS_GOLD_INGOT))
                        ingots += stack.getCount();
                    else
                        armour += stack.getCount();
                    item.discard();
                }
                string += here;
                if (here == 0)
                    none++;
            }
            return new int[] { string, ingots, armour, none };
        });
        System.out.println("[Understudy] " + KILLS + " kills dropped " + counts[0] + " string, " + counts[1] + " ravenous gold ingots and " + counts[2] + " other items");
        if (counts[3] > 0)
            throw new AssertionError(counts[3] + " of " + KILLS + " Understudies dropped no string");
        if (counts[1] == 0)
            throw new AssertionError("None of " + KILLS + " Understudies killed by a player dropped an ingot");
        if (counts[2] > 0)
            throw new AssertionError("Its costume is a look only and should never drop");
        server.runCommand("clear @a");
        context.waitTicks(2);
    }

    // The Grand Theatre ----------------------------------------------------------------------------------------------------------------

    private record Haunt(DungeonAddress address, BlockPos understudy) {}

    private static Haunt haunt(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.THEATRE, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.UNDERSTUDY)
                    return new Haunt(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No Grand Theatre with an Understudy found");
    }

    private static Understudy nearest(MinecraftServer minecraft, BlockPos spot)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(Understudy.class, new AABB(spot).inflate(24));
        if (found.isEmpty())
            throw new AssertionError("No Understudy stands near " + spot.toShortString());
        return found.stream().min(java.util.Comparator.comparingDouble(understudy -> understudy.distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
    }

    private static void inTheatre(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var haunt = haunt(seed);
        var spot = haunt.understudy();
        System.out.println("[Understudy] haunting " + haunt.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "an Understudy to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Understudy.class, new AABB(spot).inflate(24)).isEmpty());
        var position = server.computeOnServer(minecraft ->
        {
            var understudy = nearest(minecraft, spot);
            understudy.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            return understudy.position();
        });
        System.out.println("[Understudy] it stands " + Math.sqrt(position.distanceToSqr(Vec3.atBottomCenterOf(spot))) + " from its planned spot");
        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, nearest(minecraft, spot)));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, position.x, position.y + 1.2, position.z);
        context.waitTicks(20);
        context.takeScreenshot("understudy-theatre");
    }

    /** An open spot three to six blocks from it, a little over its head, with nothing between, to see it from. */
    private static Vec3 viewpoint(MinecraftServer minecraft, Understudy understudy)
    {
        var level = VoidDungeons.level(minecraft);
        var target = understudy.position().add(0, 1.2, 0);
        for (int reach = 6; reach >= 3; reach--)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = 1.6; up >= 0.6; up -= 0.5)
                {
                    var eye = understudy.position().add(Math.cos(angle) * reach, up + 0.8, Math.sin(angle) * reach);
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
        System.out.println("[Understudy] no clear view of it found, looking from above");
        return understudy.position().add(0.5, 6, 3.5);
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
