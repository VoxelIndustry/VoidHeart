package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Stages ruling 40's fights and reports them into {@code abomination-balance.txt} in the run folder: a Large guardian of Ichor with a full fighting kit,
 * of each form, meets each netherite-tier Daedalus mob alone in a corridor from full health, then three of them in turn without a rest, then the
 * writhing's warden at its post, among the living walls its slam throws foes against. It should win every duel, hold through the three in most tries,
 * and fall to the warden. The run of three swings with where the blows land, so it is tried a few times.
 */
public class AbominationBalanceClientTest implements FabricClientGameTest
{
    private static final String KIT   = "claws+maw+horns+spines+carapace+legs+spit";
    private static final String STOPS = "bulk+ferocity+guardian+ichor";

    private static final int    CORRIDOR_X  = 600;
    private static final int    CORRIDOR    = 28;
    private static final double BODY_X      = CORRIDOR_X + 4.5;
    private static final double FOE_X       = BODY_X + 10;
    private static final int    FIGHT_TICKS = 3000;
    private static final int    STEP_TICKS  = 10;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final double WARDEN_RANGE        = 48;
    private static final String FOE_TAG             = "balance_foe";
    private static final int    GAUNTLET_TRIES      = 3;
    private static final int    GAUNTLETS_HELD      = 2;

    private record Foe(String name, EntityType<? extends Mob> type)
    {
    }

    private record Outcome(String form, String fight, boolean won, int ticks, float health, float maxHealth, String foeLeft)
    {
        String line()
        {
            return String.format(Locale.ROOT, "%-6s %-34s %-5s %5d ticks  body %5.1f/%5.1f  %s", form, fight, won ? "WON" : "LOST", ticks, health, maxHealth,
                    foeLeft);
        }
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, world, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode creative @a");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        server.runCommand(String.format(Locale.ROOT, "fill %d %d -2 %d %d -2 minecraft:polished_deepslate", CORRIDOR_X, FLAT_FEET, CORRIDOR_X + CORRIDOR,
                FLAT_FEET + 3));
        server.runCommand(String.format(Locale.ROOT, "fill %d %d 2 %d %d 2 minecraft:polished_deepslate", CORRIDOR_X, FLAT_FEET, CORRIDOR_X + CORRIDOR,
                FLAT_FEET + 3));
        aimFrom(context, server, BODY_X + 5, FLAT_FEET + 9, -9, BODY_X + 5, FLAT_FEET, 0.5, 10);

        var netherite = List.of(
                new Foe("stalking wraith", VoidHeartEntities.STALKING_WRAITH),
                new Foe("fallen bishop", VoidHeartEntities.FALLEN_BISHOP),
                new Foe("malignant boulder", VoidHeartEntities.MALIGNANT_BOULDER),
                new Foe("legionary", VoidHeartEntities.LEGIONARY),
                new Foe("centurion", VoidHeartEntities.CENTURION));
        var gauntlet = List.of(netherite.get(3), netherite.get(4), netherite.get(1));

        checkKitIsLegal();
        var outcomes = new ArrayList<Outcome>();
        for (var form : FrameForm.values())
        {
            var name = form.getSerializedName();
            for (var foe : netherite)
            {
                spawnBody(context, server, form);
                outcomes.add(fight(context, server, name, "duel " + foe.name(), foe, foe.name().equals("legionary")));
            }
            for (int attempt = 1; attempt <= GAUNTLET_TRIES; attempt++)
            {
                spawnBody(context, server, form);
                for (var foe : gauntlet)
                {
                    var outcome = fight(context, server, name, "gauntlet " + attempt + " " + foe.name(), foe, false);
                    outcomes.add(outcome);
                    if (!outcome.won())
                        break;
                }
            }
        }
        outcomes.addAll(wardenFights(context, world, server));
        report(outcomes);

        var misses = new ArrayList<String>();
        for (var outcome : outcomes)
        {
            if (outcome.fight().startsWith("duel") && !outcome.won() || outcome.fight().startsWith("warden") && outcome.won())
                misses.add(outcome.line());
        }
        for (var form : FrameForm.values())
        {
            var name = form.getSerializedName();
            long lost = outcomes.stream().filter(outcome -> outcome.form().equals(name) && outcome.fight().startsWith("gauntlet") && !outcome.won()).count();
            if (GAUNTLET_TRIES - lost < GAUNTLETS_HELD)
                misses.add(name + " held the corridor in " + (GAUNTLET_TRIES - lost) + " of " + GAUNTLET_TRIES + " tries");
        }
        expect(misses.isEmpty(), "Ruling 40 not met: a full Large Ichor creature should win every duel, mostly hold the corridor and lose to the warden:\n"
                                 + String.join("\n", misses));
    }

    private static void checkKitIsLegal()
    {
        var parts = Arrays.stream(KIT.split("\\+")).map(name -> AbominationPart.valueOf(name.toUpperCase(Locale.ROOT))).toList();
        var design = new AbominationDesign(FrameSize.LARGE, FrameForm.FLESH, BloodTier.ICHOR, parts, EnumSet.of(OrganStop.BULK, OrganStop.FEROCITY),
                Calling.GUARDIAN, 1);
        var refusals = MakingRules.check(design, 3, List.of(AbominationPart.values()), false, Integer.MAX_VALUE);
        expect(refusals.isEmpty(), "The fighting kit should be a making the organ allows, refused for " + refusals);
    }

    /** A fresh guardian of this form, set down at the corridor's near end and keeping to that spot. */
    private static void spawnBody(ClientGameTestContext context, TestServerContext server, FrameForm form)
    {
        clear(server);
        server.runCommand("execute as @a at @a run voidheart abomination spawn large " + form.getSerializedName() + " " + KIT + " " + STOPS);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft);
            expect(body != null, "Expected the command to form a Large body");
            body.teleportTo(BODY_X, FLAT_FEET, 0.5);
            body.setYRot(-90);
            body.unsettle();
            body.settle(minecraft.overworld());
        });
        context.waitTicks(5);
    }

    private static Outcome fight(ClientGameTestContext context, TestServerContext server, String form, String fight, Foe foe, boolean screenshot)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var mob = foe.type().create(level, EntitySpawnReason.COMMAND);
            expect(mob != null, "Expected a " + foe.name());
            mob.snapTo(FOE_X, FLAT_FEET, 0.5, 90, 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.COMMAND, null);
            mob.setPersistenceRequired();
            mob.addTag(FOE_TAG);
            level.addFreshEntity(mob);
        });
        return watch(context, server, form, fight, screenshot, null);
    }

    /** Lets the body and its foe fight it out, keeping them on each other and clearing anything else that would join in. */
    private static Outcome watch(ClientGameTestContext context, TestServerContext server, String form, String fight, boolean screenshot,
                                 @Nullable Vec3 clearAround)
    {
        int ticks = 0;
        boolean shot = !screenshot;
        while (ticks < FIGHT_TICKS)
        {
            boolean over = server.computeOnServer(minecraft ->
            {
                var body = body(minecraft);
                var mob = foe(minecraft);
                if (body == null || mob == null)
                    return true;
                if (clearAround != null)
                    for (var other : body.level().getEntitiesOfClass(Monster.class, new AABB(clearAround, clearAround).inflate(WARDEN_RANGE),
                            other -> other != mob && other.isAlive()))
                        other.discard();
                if (body.getTarget() != mob)
                    body.setTarget(mob);
                if (mob.getTarget() != body)
                    mob.setTarget(body);
                return false;
            });
            if (over)
                break;
            context.waitTicks(STEP_TICKS);
            ticks += STEP_TICKS;
            if (!shot && ticks >= 100)
            {
                context.takeScreenshot("abomination-balance-" + form + "-" + fight.replace(' ', '-'));
                shot = true;
            }
        }
        int spent = ticks;
        return server.computeOnServer(minecraft ->
        {
            var body = body(minecraft);
            var mob = foe(minecraft);
            String foeLeft = mob == null ? "foe slain" : String.format(Locale.ROOT, "foe %.1f/%.1f", mob.getHealth(), mob.getMaxHealth());
            if (mob != null && body != null)
                mob.discard();
            return new Outcome(form, fight, body != null && mob == null, spent, body == null ? 0 : body.getHealth(),
                    body == null ? 0 : body.getMaxHealth(), foeLeft);
        });
    }

    /**
     * Each form against the writhing district's Ingrown at its post. Its garrison and any wave the body brings are cleared away, so it fights the warden
     * alone, and a slain warden is stood up again where it stood for the next form.
     */
    private static List<Outcome> wardenFights(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        clear(server);
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        server.runCommand("execute as @a run voidheart daedalus warden writhing");
        context.waitTicks(40);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The writhing district's post should have its Ingrown", minecraft -> warden(minecraft) != null);
        var post = server.computeOnServer(minecraft ->
        {
            var warden = warden(minecraft);
            warden.addTag(FOE_TAG);
            return warden.position();
        });
        var standing = server.computeOnServer(minecraft -> player(minecraft).position());

        var outcomes = new ArrayList<Outcome>();
        for (var form : FrameForm.values())
        {
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                var warden = foe(minecraft);
                if (warden == null)
                {
                    warden = VoidHeartEntities.INGROWN.create(level, EntitySpawnReason.COMMAND);
                    expect(warden != null, "Expected a fresh Ingrown");
                    warden.snapTo(post.x, post.y, post.z, 0, 0);
                    warden.setPersistenceRequired();
                    warden.addTag(FOE_TAG);
                    level.addFreshEntity(warden);
                }
                warden.setTarget(null);
                warden.teleportTo(post.x, post.y, post.z);
                warden.setHealth(warden.getMaxHealth());
            });
            server.runCommand(String.format(Locale.ROOT, "execute in voidheart:daedalus run tp @a %.3f %.3f %.3f", standing.x, standing.y, standing.z));
            context.waitTicks(5);
            server.runCommand("execute as @a at @a run voidheart abomination spawn large " + form.getSerializedName() + " " + KIT + " " + STOPS);
            context.waitTicks(2);
            server.runOnServer(minecraft ->
            {
                var body = body(minecraft);
                expect(body != null, "Expected the command to form a Large body in the Daedalus");
                body.teleportTo(standing.x, standing.y, standing.z);
                body.unsettle();
                body.settle((ServerLevel) body.level());
                var player = player(minecraft);
                player.teleportTo(standing.x, standing.y + 5, standing.z);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.waitTicks(5);
            outcomes.add(watch(context, server, form.getSerializedName(), "warden ingrown", true, post));
            server.runOnServer(minecraft ->
            {
                var body = body(minecraft);
                if (body != null)
                    body.discard();
            });
        }
        return outcomes;
    }

    private static @Nullable Mob warden(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var found = VoidDaedalus.level(minecraft).getEntities(VoidHeartEntities.INGROWN, warden -> warden.isAlive() && warden.distanceTo(player) < WARDEN_RANGE);
        return found.isEmpty() ? null : found.getFirst();
    }

    private static void report(List<Outcome> outcomes)
    {
        var lines = outcomes.stream().map(Outcome::line).toList();
        lines.forEach(line -> System.out.println("[abomination balance] " + line));
        try
        {
            Files.write(Path.of("abomination-balance.txt"), lines);
        }
        catch (IOException e)
        {
            throw new AssertionError("Could not write the balance report", e);
        }
    }

    private static void clear(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var body : minecraft.overworld().getEntities(Abomination.typeOf(FrameSize.LARGE), Abomination::isAlive))
                body.discard();
            for (var mob : minecraft.overworld().getEntities((Entity) null, new AABB(CORRIDOR_X - 20, FLAT_FEET - 5, -20, CORRIDOR_X + CORRIDOR + 20,
                    FLAT_FEET + 20, 20), entity -> !(entity instanceof Player)))
                mob.discard();
        });
    }

    private static @Nullable Abomination body(MinecraftServer minecraft)
    {
        for (var level : minecraft.getAllLevels())
        {
            var bodies = level.getEntities(Abomination.typeOf(FrameSize.LARGE), Abomination::isAlive);
            if (!bodies.isEmpty())
                return bodies.getFirst();
        }
        return null;
    }

    private static @Nullable Mob foe(MinecraftServer minecraft)
    {
        for (var level : minecraft.getAllLevels())
            for (var entity : level.getAllEntities())
                if (entity instanceof Mob mob && mob.isAlive() && entity.entityTags().contains(FOE_TAG))
                    return mob;
        return null;
    }
}
