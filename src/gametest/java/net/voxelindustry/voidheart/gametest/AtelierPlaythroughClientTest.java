package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.LeafScreen;
import net.voxelindustry.voidheart.common.content.atelier.AtelierArena;
import net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.AtelierGallery;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The atelier played through as a player would, on foot and by hand: down the gallery from the hub, the Core set in the lock by a click, into
 * the hall and down to the star chart, the Mess fought with a netherite sword, then the vault and the diary. Every walk follows a route the
 * game's own pathfinder finds, by the movement keys, and wherever the player is held up it is noted with a shot rather than failed. The fight's
 * numbers and these notes are printed to the log after {@value #NOTE}.
 */
public class AtelierPlaythroughClientTest implements FabricClientGameTest
{
    private static final String NOTE = "PLAYTHROUGH ";
    private static final int CHUNK_TIMEOUT_TICKS = 2400;
    private static final int STUCK_CHECK_TICKS = 30;
    private static final double STUCK_DISTANCE = 0.5;
    private static final double REACHED = 0.7;
    private static final int FIGHT_TICKS = 7200, FINISH_TICKS = 400, SHOT_EVERY = 600;
    /** A netherite sword's full swing, the health of the player it counts deaths against, and how often a fed player heals a point. */
    private static final int SWING_TICKS = 13, REGEN_TICKS = 10;
    private static final float BAR = 20;
    private static final double MELEE_FAR = 2.0, MELEE_NEAR = 0.8;

    private final List<String> notes = new ArrayList<>();
    /** What reaches the Mess on the server, by kind of damage: blows the player lands, blows it lets through and what they take off. */
    private static final Map<String, Float> attacked = new java.util.concurrent.ConcurrentHashMap<>(), allowed = new java.util.concurrent.ConcurrentHashMap<>(),
            dealtTo = new java.util.concurrent.ConcurrentHashMap<>();
    private static boolean listening;
    /** Whether a playthrough's fight is on, so the listeners, registered for good, count only its blows. */
    private static volatile boolean recording;
    private static volatile java.util.@Nullable UUID fought;
    private int stuckShots;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean autoJump = context.computeOnClient(minecraft -> minecraft.options.autoJump().get());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamerule immediate_respawn true");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.runOnClient(minecraft -> minecraft.options.autoJump().set(true));

            server.runCommand("execute as @a run voidheart atelier enter");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            var site = server.computeOnServer(minecraft -> Ateliers.at(VoidDaedalus.level(minecraft).getSeed(), DistrictPos.at(player(minecraft).getBlockX(),
                    player(minecraft).getBlockZ())));
            expect(site != null, "Not in an atelier");

            kit(server);
            server.runCommand("gamemode survival @a");
            // Spared on the way in: whatever guards the hub is not what this reviews
            server.runCommand("effect give @a minecraft:resistance infinite 4 true");
            server.runCommand("effect give @a minecraft:saturation infinite 0 true");

            downTheGallery(context, server, site);
            setTheCore(context, server, site);
            intoTheHall(context, server, site);
            context.getInput().pressKey(options -> options.keyHotbarSlots[1]);
            fight(context, server, site);
            vaultAndDiary(context, server, site);

            for (var note : notes)
                System.out.println(NOTE + note);
            expect(notes.stream().noneMatch(note -> note.startsWith("a click") || note.startsWith("after ") || note.startsWith("leapt") || note.startsWith("the Mess could not") || note.startsWith("no route")),
                    "The playthrough was blocked: " + notes);
            server.runCommand("effect clear @a");
            server.runCommand("gamemode creative @a");
        }
        finally
        {
            recording = false;
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(camera);
                minecraft.options.autoJump().set(autoJump);
            });
        }
    }

    private void downTheGallery(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        var legs = AtelierGallery.legs(site);
        var first = legs.getFirst();
        double y = UnderwayLevels.PLATFORM_FLOOR + 1;
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(first.x0() + 0.5, y, first.z0() + 0.5, first.x1() + 0.5, y + 1.6, first.z1() + 0.5));
        context.waitTicks(10);
        shot(context, "walk-gallery-start");
        var points = new ArrayList<Vec3>();
        for (var leg : legs)
            points.add(new Vec3(leg.x1() + 0.5, y, leg.z1() + 0.5));
        long start = time(server);
        walk(context, server, points, "the gallery");
        notes.add("gallery walked in " + (time(server) - start) / 20 + " s");
        shot(context, "walk-gallery-mouth");
        var entry = world(site, ENTRY_X, ENTRY_Y, ENTRY_Z);
        walk(context, server, List.of(Vec3.atBottomCenterOf(entry)), "the forecourt");
        shot(context, "walk-forecourt");
    }

    private void setTheCore(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        var lock = world(site, LOCK_X, LOCK_Y, LOCK_Z);
        route(context, server, world(site, LOCK_X - 1, ENTRY_Y, LOCK_Z + 2), "the lock");
        lookAt(context, Vec3.atCenterOf(lock));
        context.waitTicks(2);
        rightClick(context);
        boolean set = server.computeOnServer(minecraft -> !player(minecraft).getInventory().contains(VoidHeartItems.KERNACIAN_CORE.getDefaultInstance()));
        if (!set)
            notes.add("clicking the lock with the Core in hand did not set it");
        expect(set, "Clicking the lock did not take the Core");
        waitFor(context, server, 600, "The door never opened", minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (int x = DOOR_X0; x <= DOOR_X1; x++)
                for (int y = DOOR_Y0; y <= DOOR_Y1; y++)
                    if (!level.getBlockState(world(site, x, y, DOOR_Z)).isAir())
                        return false;
            return true;
        });
        shot(context, "walk-door-open");
    }

    private void intoTheHall(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        route(context, server, world(site, CENTRE_X, GALLERY_FLOOR + 1, 100), "the Hall of Instruments");
        shot(context, "walk-hall");
        route(context, server, world(site, CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 26), "the balcony");
        shot(context, "walk-balcony");
        // To the rim of the star chart and no further, where treading it wakes the Mess
        route(context, server, world(site, CENTRE_X, FOUNDRY_FLOOR + 1, CENTRE_Z + (int) ARENA_RADIUS - 3), "the star chart");
        shot(context, "walk-star-chart");
    }

    private void fight(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        server.runCommand("effect clear @a minecraft:resistance");
        server.runCommand("effect give @a minecraft:health_boost infinite 4 true");
        server.runOnServer(GameTestKit::heal);
        server.runOnServer(minecraft ->
        {
            var guards = new ArrayList<net.minecraft.world.entity.Entity>();
            for (var entity : VoidDaedalus.level(minecraft).getAllEntities())
                if (entity instanceof Enemy && !(entity instanceof KernacianMess))
                    guards.add(entity);
            guards.forEach(net.minecraft.world.entity.Entity::discard);
        });
        long trodden = time(server);
        waitFor(context, server, 100, "Treading the star chart sounded no alarm", minecraft -> mess(minecraft) != null && mess(minecraft).action() != Action.DORMANT);
        shot(context, "fight-alarm");
        waitFor(context, server, AtelierBalance.ALARM_TICKS + 40, "Staying on the star chart did not wake the Mess", minecraft -> mess(minecraft).action() == Action.WAKING);
        notes.add("warned for " + (time(server) - trodden) / 20 + " s before it woke");
        if (!listening)
        {
            listening = true;
            AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
            {
                if (recording && !level.isClientSide() && entity instanceof KernacianMess mess && mess.getUUID().equals(fought))
                    attacked.merge(mess.action().name(), 1F, Float::sum);
                return InteractionResult.PASS;
            });
            ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
            {
                if (recording && entity instanceof KernacianMess && entity.getUUID().equals(fought))
                    allowed.merge(source.type().msgId(), 1F, Float::sum);
                return true;
            });
            ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, damage, blocked) ->
            {
                if (recording && entity instanceof KernacianMess && entity.getUUID().equals(fought))
                    dealtTo.merge(source.type().msgId(), damage, Float::sum);
            });
        }
        attacked.clear();
        allowed.clear();
        dealtTo.clear();
        fought = server.computeOnServer(minecraft -> mess(minecraft).getUUID());
        recording = true;
        long start = time(server);
        var taken = new TreeMap<String, Float>();
        var byAction = new TreeMap<String, Float>();
        int deaths = 0, swings = 0, sinceSwing = SWING_TICKS;
        float bar = BAR, dealt = 0;
        long bared = -1;
        int openChest = 0, bareCore = 0;
        boolean leaptUnder = false;
        var input = context.getInput();
        boolean forward = false, back = false;
        for (int tick = 0; tick < FIGHT_TICKS + FINISH_TICKS; tick++)
        {
            if (tick == FIGHT_TICKS)
            {
                notes.add("after " + FIGHT_TICKS / 20 + " s of swinging the Mess still stands; brought down to finish");
                server.runOnServer(minecraft -> mess(minecraft).setHealth(5));
            }
            var aim = context.computeOnClient(AtelierPlaythroughClientTest::aimAtMess);
            if (aim == null)
                break;
            forward = key(context, forward, aim.gap() > MELEE_FAR, true);
            back = key(context, back, aim.gap() < MELEE_NEAR, false);
            sinceSwing++;
            float messBefore = server.computeOnServer(minecraft -> mess(minecraft).getHealth());
            if (sinceSwing >= SWING_TICKS && aim.onMess())
            {
                input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                swings++;
                sinceSwing = 0;
            }
            else
                context.waitTicks(1);
            // Kept alive while what would have killed a player of 20 health, who heals as a fed one does, is counted
            var sample = server.computeOnServer(minecraft ->
            {
                var player = player(minecraft);
                var mess = mess(minecraft);
                var last = player.getLastDamageSource();
                float hurt = player.getMaxHealth() - player.getHealth();
                player.setHealth(player.getMaxHealth());
                return new Sample(hurt, mess == null ? 0 : mess.getHealth(), mess == null ? "gone" : mess.action().name(), mess != null && mess.coreOpen(), mess != null && mess.coreBare(),
                        last == null ? "none" : last.type().msgId(), mess == null || mess.isDeadOrDying(), mess != null && mess.action() == Action.CROUCH && mess.underGantry());
            });
            if (sample.messHealth() < messBefore)
                dealt += messBefore - sample.messHealth();
            if (sample.hurt() > 0)
            {
                taken.merge(sample.source(), sample.hurt(), Float::sum);
                byAction.merge(sample.action(), sample.hurt(), Float::sum);
                bar -= sample.hurt();
                if (bar <= 0)
                {
                    deaths++;
                    notes.add("would have died at " + (time(server) - start) / 20 + " s, last hurt by " + sample.source() + " while the Mess was " + sample.action());
                    bar = BAR;
                }
            }
            else if (tick % REGEN_TICKS == 0)
                bar = Math.min(BAR, bar + 1);
            if (sample.leapUnderGantry() && !leaptUnder)
            {
                leaptUnder = true;
                notes.add("leapt from under its gantry at " + (time(server) - start) / 20 + " s");
            }
            if (sample.coreOpen())
                openChest++;
            if (sample.coreBare())
                bareCore++;
            if (bared < 0 && sample.coreOpen())
            {
                bared = time(server) - start;
                notes.add("chest opened after " + bared / 20 + " s");
                shot(context, "fight-core-bared");
            }
            if (tick % SHOT_EVERY == 0)
                shot(context, "fight-" + tick / 20 + "s");
            if (sample.dead())
                break;
        }
        key(context, forward, false, true);
        key(context, back, false, false);
        long took = time(server) - start;
        notes.add("fight: " + took / 20 + " s, " + swings + " swings, " + Math.round(dealt) + " dealt, " + deaths + " deaths of a 20 health player");
        notes.add("core bare for " + bareCore + " of the " + openChest + " turns its chest stood open");
        notes.add("damage taken by kind " + rounded(taken));
        notes.add("blows reaching the Mess by what it was doing " + rounded(attacked) + ", let through by kind " + rounded(allowed) + ", taken by kind " + rounded(dealtTo));
        notes.add("damage taken by what the Mess was doing " + rounded(byAction));
        boolean dying = server.computeOnServer(minecraft -> mess(minecraft) == null || mess(minecraft).isDeadOrDying());
        if (!dying)
        {
            notes.add("the Mess could not be finished by hand");
            server.runOnServer(minecraft -> mess(minecraft).kill(VoidDaedalus.level(minecraft)));
        }
        shot(context, "fight-fallen");
        waitFor(context, server, AtelierBalance.DEATH_COLLAPSE + 100, "The Mess never collapsed", minecraft -> mess(minecraft) == null);
        context.waitTicks(60);
        shot(context, "fight-wreck");
    }

    private void vaultAndDiary(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        var vault = world(site, REWARD_X, REWARD_Y, REWARD_Z);
        route(context, server, vault, "the vault");
        lookAt(context, Vec3.atCenterOf(vault));
        context.waitTicks(2);
        shot(context, "walk-vault");
        lookAt(context, Vec3.atCenterOf(vault));
        rightClick(context);
        int portolans = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.PORTOLAN));
        int contraptions = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.BLESSED_CONTRAPTION));
        if (portolans != 1 || contraptions != 1)
            notes.add("a click on the vault gave " + portolans + " Portolans and " + contraptions + " contraptions; it said \"" + overlay(context) + "\"; " + state(server, site));

        var desk = world(site, DIARY_X, DIARY_Y, DIARY_Z - 1);
        route(context, server, desk, "the study's desk");
        var top = Vec3.atCenterOf(desk).add(0, 0.45, 0);
        lookAt(context, top);
        context.waitTicks(2);
        shot(context, "walk-study");
        lookAt(context, top);
        rightClick(context);
        context.waitTicks(10);
        boolean reading = context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof LeafScreen);
        if (!reading)
            notes.add("a click on the diary opened nothing; it said \"" + overlay(context) + "\"; " + state(server, site) + "; aiming at "
                      + context.computeOnClient(minecraft -> String.valueOf(minecraft.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                                                                           ? minecraft.level.getBlockState(hit.getBlockPos()) : minecraft.hitResult)));
        context.takeScreenshot("walk-diary-leaf");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
    }

    private record Sample(float hurt, float messHealth, String action, boolean coreOpen, boolean coreBare, String source, boolean dead, boolean leapUnderGantry)
    {
    }

    /** Where the player stands to the Mess: the gap between them, and whether the crosshair is on it. */
    private record Aim(double gap, boolean onMess)
    {
    }

    /** Turns the player on the Mess, at its core once bare, else its chest. */
    private static @Nullable Aim aimAtMess(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null)
            return null;
        var found = minecraft.level.getEntitiesOfClass(KernacianMess.class, player.getBoundingBox().inflate(60));
        if (found.isEmpty() || found.getFirst().isDeadOrDying())
            return null;
        var mess = found.getFirst();
        var target = mess.coreBare() ? mess.core(1) : mess.position().add(0, mess.getBbHeight() * 0.6, 0);
        var eyes = player.getEyePosition();
        double dx = target.x - eyes.x, dy = target.y - eyes.y, dz = target.z - eyes.z;
        player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
        player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
        double gap = Math.sqrt(mess.getBoundingBox().distanceToSqr(eyes));
        boolean on = minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity() == mess;
        return new Aim(gap, on);
    }

    /** Presses or lets go of the forward or back key, returning whether it is now held. */
    private static boolean key(ClientGameTestContext context, boolean held, boolean want, boolean forward)
    {
        if (held == want)
            return held;
        if (want)
            context.getInput().holdKey(options -> forward ? options.keyUp : options.keyDown);
        else
            context.getInput().releaseKey(options -> forward ? options.keyUp : options.keyDown);
        return want;
    }

    /** Walks to a place by a route the pathfinder finds from where the player stands, noting where there is none. */
    private void route(ClientGameTestContext context, TestServerContext server, BlockPos to, String what)
    {
        var points = server.computeOnServer(minecraft -> pathTo(minecraft, to));
        if (points == null)
        {
            notes.add("no route on foot to " + what + " at " + to.toShortString() + "; carried there");
            var centre = Vec3.atBottomCenterOf(to);
            server.runCommand("execute in voidheart:daedalus run tp @a " + centre.x + " " + centre.y + " " + centre.z);
            context.waitTicks(10);
            return;
        }
        walk(context, server, points, what);
    }

    /** @return the nodes of a route a player-sized walker finds from the player to a place, or null when it finds none that reaches it */
    private static @Nullable List<Vec3> pathTo(MinecraftServer minecraft, BlockPos to)
    {
        var level = VoidDaedalus.level(minecraft);
        var from = player(minecraft).position();
        var walker = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        if (walker == null)
            return null;
        walker.snapTo(from.x, from.y, from.z, 0, 0);
        walker.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(200);
        walker.setOnGround(true);
        var navigation = walker.getNavigation();
        navigation.updatePathfinderMaxVisitedNodes();
        navigation.setMaxVisitedNodesMultiplier(8);
        var path = navigation.createPath(to, 1);
        if (path == null || !path.canReach())
            return null;
        var points = new ArrayList<Vec3>();
        for (int i = 0; i < path.getNodeCount(); i++)
            points.add(Vec3.atBottomCenterOf(path.getNodePos(i)));
        return points;
    }

    /**
     * Walks the player through points by the movement keys, sprinting and jumping as a player would. Where it makes no headway for a moment it
     * notes the spot with a shot and carries the player on to the point it was making for.
     */
    private void walk(ClientGameTestContext context, TestServerContext server, List<Vec3> points, String what)
    {
        var input = context.getInput();
        input.holdKey(options -> options.keyUp);
        input.holdKey(options -> options.keySprint);
        int index = 0, ticks = 0;
        var checked = context.computeOnClient(minecraft -> minecraft.player.position());
        while (index < points.size())
        {
            var target = points.get(index);
            var at = context.computeOnClient(minecraft -> minecraft.player.position());
            if (Math.hypot(target.x - at.x, target.z - at.z) < REACHED && Math.abs(target.y - at.y) < 1.2)
            {
                index++;
                continue;
            }
            context.runOnClient(minecraft -> minecraft.player.setYRot((float) Math.toDegrees(Math.atan2(-(target.x - at.x), target.z - at.z))));
            context.runOnClient(minecraft -> minecraft.player.setXRot(10));
            context.waitTicks(1);
            if (++ticks % STUCK_CHECK_TICKS != 0)
                continue;
            if (at.distanceTo(checked) < STUCK_DISTANCE)
            {
                String name = "stuck-" + stuckShots++;
                notes.add("held up on the way to " + what + " at " + BlockPos.containing(at).toShortString() + " heading for " + BlockPos.containing(target).toShortString()
                          + " (shot " + name + ")");
                input.releaseKey(options -> options.keyUp);
                shot(context, name);
                input.holdKey(options -> options.keyUp);
                server.runCommand("execute in voidheart:daedalus run tp @a " + target.x + " " + target.y + " " + target.z);
                context.waitTicks(2);
            }
            checked = context.computeOnClient(minecraft -> minecraft.player.position());
        }
        input.releaseKey(options -> options.keySprint);
        input.releaseKey(options -> options.keyUp);
        context.waitTicks(5);
    }

    private static void lookAt(ClientGameTestContext context, Vec3 target)
    {
        context.runOnClient(minecraft ->
        {
            var eyes = minecraft.player.getEyePosition();
            double dx = target.x - eyes.x, dy = target.y - eyes.y, dz = target.z - eyes.z;
            minecraft.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
            minecraft.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
        });
    }

    private static void kit(TestServerContext server)
    {
        server.runCommand("clear @a");
        for (var piece : new String[][] { { "armor.head", "netherite_helmet" }, { "armor.chest", "netherite_chestplate" }, { "armor.legs", "netherite_leggings" },
                { "armor.feet", "netherite_boots" } })
            // It takes far more blows than one life would, which would wear any armour out
            server.runCommand("item replace entity @a " + piece[0] + " with minecraft:" + piece[1] + "[enchantments={\"minecraft:protection\":4},unbreakable={}]");
        server.runCommand("item replace entity @a hotbar.0 with voidheart:kernacian_core");
        server.runCommand("item replace entity @a hotbar.1 with minecraft:netherite_sword[enchantments={\"minecraft:sharpness\":5}]");
    }

    private static @Nullable KernacianMess mess(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(KernacianMess.class, player.getBoundingBox().inflate(80));
        return found.isEmpty() ? null : found.getFirst();
    }

    private static BlockPos world(AtelierSite site, int x, int y, int z)
    {
        return AtelierArena.world(site, x, y, z);
    }

    /** @return what the atelier remembers of the player and what they hold, for a note */
    private static String state(TestServerContext server, AtelierSite site)
    {
        return server.computeOnServer(minecraft ->
        {
            var records = net.voxelindustry.voidheart.common.content.atelier.AtelierRecords.get(VoidDaedalus.level(minecraft));
            var player = player(minecraft);
            var record = records == null ? null : records.of(site);
            return "fallen " + (record != null && record.fallen()) + ", witnessed " + (record != null && record.witnessed(player.getUUID())) + ", holding "
                   + player.getMainHandItem();
        });
    }

    private static long time(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getGameTime());
    }

    private static Map<String, Integer> rounded(Map<String, Float> amounts)
    {
        var rounded = new TreeMap<String, Integer>();
        amounts.forEach((key, amount) -> rounded.put(key, Math.round(amount)));
        return rounded;
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
