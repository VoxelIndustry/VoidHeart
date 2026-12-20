package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.army.RuneBanner;
import net.voxelindustry.voidheart.common.content.shores.army.Standard;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanners;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A company's standard bearer on real blocks: it stands at its post before its company's front rank carrying its banner, plants it when a survival player
 * comes near, and takes it up again once the fight is over. While the banner stands, a Taken near it takes far less of a blow; broken by a player, which
 * nothing else can do, the banner is gone and the same blow lands whole. A Covenant Banner planted near snuffs it as long as it stands. One killed with its banner in hand leaves it planted where it fell. Takes
 * pictures of the bearer at its post, its banner planted, a warded blow, the banner snuffed and a banner left standing over a fallen bearer.
 */
public class ShoresStandardClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    PLANT_TICKS         = 200;
    private static final int    RECOVER_TICKS       = 800;
    private static final int    LOST_TICKS          = 60;
    private static final int    THREAD_TICKS        = 3;
    private static final int    SNUFF_TICKS         = 40;
    private static final double SNUFF_ASIDE         = 2;
    private static final double POST_SEARCH         = 2;
    private static final float  BLOW                = 10;
    /** How far before the bearer, inland, and to its side the player stands to draw it into a fight. */
    private static final int    FIGHT_BEFORE        = 4;
    private static final int    FIGHT_SIDE          = 7;
    /** A shielded blow must land at most this share of an unshielded one, a little over {@link RuneBanner#SHIELDED} for armour's rounding. */
    private static final float  SHIELDED_AT_MOST    = 0.55F;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores muster drill calm 60");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                server.runCommand("execute as @a run voidheart shores army " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var muster = plan.muster(DOMINION);
                var post = plan.army(DOMINION).posts().stream()
                        .filter(at -> at.kind() == ShoresArmy.Kind.STANDARD && at.x() > muster.axis())
                        .findFirst().orElseThrow();
                double sx = post.x() + 0.5, sz = post.z() + 0.5;

                // From before it, inland, its company drawn up behind it
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(sx - 2, post.y() + 1, sz - 4.5,
                        sx, post.y() + 2, sz));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-standard-post");
                server.runOnServer(minecraft ->
                {
                    var standard = standardAt(minecraft, post);
                    expect(standard != null, "A standard bearer should stand at its post at " + post);
                    expect(standard.carriesBanner(), "A standard bearer at its post should carry its banner");
                });

                // A survival player near draws it into a fight, and it plants its banner
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                int fightInland = -post.z() + FIGHT_BEFORE;
                String fightPose = aimedPose(post.x() - FIGHT_SIDE + 0.5, muster.floorAt(fightInland), -fightInland + 0.5, sx, post.y() + 1.6, sz);
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + fightPose);
                server.runCommand("gamemode survival @a");
                waitFor(context, server, PLANT_TICKS, "The standard bearer should plant its banner at a survival player near", minecraft -> planted(minecraft, post));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-standard-planted");

                // Once the fight is over it goes back for its banner and takes it up: the player, unseen, stays near enough that the camp doesn't rest
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                server.runOnServer(minecraft ->
                {
                    for (var mob : VoidShores.level(minecraft).getEntitiesOfClass(ArmyMob.class, new AABB(BlockPos.containing(sx, post.y(), sz)).inflate(RECOVER_SEARCH * 2)))
                        mob.setTarget(null);
                });
                waitFor(context, server, RECOVER_TICKS, "The standard bearer should take its banner up again once the fight is over", minecraft ->
                {
                    var standard = standardAt(minecraft, post, RECOVER_SEARCH);
                    return standard != null && standard.carriesBanner() && VoidShores.level(minecraft).getEntitiesOfClass(RuneBanner.class,
                            new AABB(BlockPos.containing(sx, post.y(), sz)).inflate(RECOVER_SEARCH), RuneBanner::isAlive).isEmpty();
                });

                // Drawn in again, it plants it again; a Taken near the banner takes far less of a blow
                server.runCommand("effect clear @a minecraft:invisibility");
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + fightPose);
                waitFor(context, server, PLANT_TICKS, "The standard bearer should plant its banner again", minecraft -> planted(minecraft, post));
                float[] shielded = new float[1];
                int[] struck = new int[1];
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var banner = standardAt(minecraft, post, RECOVER_SEARCH).plantedBanner(level);
                    var taken = level.getEntitiesOfClass(Taken.class, banner.getBoundingBox().inflate(RuneBanner.SHIELD_RADIUS - 2), Taken::isAlive).stream()
                            .min(Comparator.comparingDouble(banner::distanceToSqr)).orElse(null);
                    expect(taken != null, "A Taken should stand near the planted banner");
                    struck[0] = taken.getId();
                    shielded[0] = blow(minecraft, taken);
                });
                context.waitTicks(THREAD_TICKS);
                context.takeScreenshot("shores-standard-ward");

                // A Covenant Banner planted near snuffs it: its rune goes to ash, and the same blow lands whole until the Covenant Banner is gone
                int[] covenant = new int[1];
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var banner = standardAt(minecraft, post, RECOVER_SEARCH).plantedBanner(level);
                    var player = level.players().getFirst();
                    var planted = VoidHeartEntities.COVENANT_BANNER.create(level, EntitySpawnReason.COMMAND);
                    planted.snapTo(banner.getX() + SNUFF_ASIDE, banner.getY(), banner.getZ(), 0, 0);
                    planted.setOwner(player.getUUID());
                    CovenantBanners.get(minecraft).plant(player.getUUID(), planted.getUUID());
                    level.addFreshEntity(planted);
                    covenant[0] = planted.getId();
                });
                waitFor(context, server, SNUFF_TICKS, "A Covenant Banner planted near should snuff the rune banner", minecraft ->
                        standardAt(minecraft, post, RECOVER_SEARCH).plantedBanner(VoidShores.level(minecraft)).snuffed());
                waitForClient(context, SNUFF_TICKS, "The client should see the rune banner snuffed", minecraft ->
                {
                    var banners = minecraft.level.getEntitiesOfClass(RuneBanner.class,
                            new AABB(BlockPos.containing(sx, post.y(), sz)).inflate(RECOVER_SEARCH), RuneBanner::isAlive);
                    return !banners.isEmpty() && banners.stream().allMatch(RuneBanner::snuffed);
                });
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var taken = (Taken) level.getEntity(struck[0]);
                    expect(RuneBanner.shieldAt(level, taken) == null, "A snuffed rune banner should shield no one");
                    float whole = blow(minecraft, taken);
                    expect(shielded[0] <= whole * SHIELDED_AT_MOST,
                            "Near a snuffed banner a blow should land whole, " + whole + " against " + shielded[0] + " shielded");
                    level.getEntity(covenant[0]).discard();
                });
                waitFor(context, server, SNUFF_TICKS, "The rune banner should light again once the Covenant Banner is gone", minecraft ->
                        !standardAt(minecraft, post, RECOVER_SEARCH).plantedBanner(VoidShores.level(minecraft)).snuffed());

                // Nothing but a player breaks the banner, and its bearer's shield is gone with it
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var banner = standardAt(minecraft, post, RECOVER_SEARCH).plantedBanner(level);
                    banner.hurtServer(level, level.damageSources().generic(), 100);
                    expect(banner.isAlive(), "A rune banner should take no harm but from a player");
                    var player = level.players().getFirst();
                    banner.hurtServer(level, level.damageSources().playerAttack(player), 100);
                    expect(!banner.isAlive(), "A player's blow should break the rune banner");
                });
                waitFor(context, server, LOST_TICKS, "A standard bearer whose banner was broken should have lost it", minecraft ->
                {
                    var standard = standardAt(minecraft, post, RECOVER_SEARCH);
                    return standard != null && standard.bannerState() == Standard.LOST;
                });
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var taken = (Taken) level.getEntity(struck[0]);
                    expect(taken != null && taken.isAlive(), "The struck Taken should still stand");
                    expect(RuneBanner.shieldAt(level, taken) == null, "No banner should shield the struck Taken once its banner is broken");
                    float whole = blow(minecraft, taken);
                    expect(shielded[0] > 0 && shielded[0] <= whole * SHIELDED_AT_MOST,
                            "A blow near the banner should land at most " + SHIELDED_AT_MOST + " of one without it, not " + shielded[0] + " of " + whole);
                });

                // One killed with its banner in hand leaves it planted where it fell
                server.runCommand("gamemode spectator @a");
                server.runOnServer(minecraft -> MusterWaves.recall(VoidShores.level(minecraft), DOMINION));
                int fallInland = -post.z() + FIGHT_BEFORE + 2;
                double fx = muster.axis() + 3.5, fz = -fallInland + 0.5;
                int fy = muster.floorAt(fallInland);
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var standard = VoidHeartEntities.STANDARD.create(level, EntitySpawnReason.COMMAND);
                    standard.snapTo(fx, fy, fz, 0, 0);
                    level.addFreshEntity(standard);
                    expect(standard.carriesBanner(), "A new standard bearer should carry its banner");
                    standard.kill(level);
                });
                waitFor(context, server, SETTLE_TICKS * 2, "A standard bearer killed with its banner in hand should leave it planted where it fell", minecraft ->
                        !VoidShores.level(minecraft).getEntitiesOfClass(RuneBanner.class, new AABB(BlockPos.containing(fx, fy, fz)).inflate(POST_SEARCH),
                                RuneBanner::isAlive).isEmpty());
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(fx - 3, fy + 1, fz - 3.5, fx, fy + 1.6, fz));
                context.waitTicks(SETTLE_TICKS * 2);
                context.takeScreenshot("shores-standard-fallen");

                // The same lone banner snuffed by a Covenant Banner beside it: its rune gone to ash and unlit
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var player = level.players().getFirst();
                    var planted = VoidHeartEntities.COVENANT_BANNER.create(level, EntitySpawnReason.COMMAND);
                    planted.snapTo(fx + SNUFF_ASIDE, fy, fz, 180, 0);
                    planted.setOwner(player.getUUID());
                    CovenantBanners.get(minecraft).plant(player.getUUID(), planted.getUUID());
                    level.addFreshEntity(planted);
                });
                waitFor(context, server, SNUFF_TICKS, "A Covenant Banner beside a fallen bearer's banner should snuff it", minecraft ->
                        VoidShores.level(minecraft).getEntitiesOfClass(RuneBanner.class, new AABB(BlockPos.containing(fx, fy, fz)).inflate(POST_SEARCH),
                                RuneBanner::isAlive).stream().allMatch(RuneBanner::snuffed));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-standard-snuffed");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** How far from its post a bearer drawn into a fight may have gone. */
    private static final double RECOVER_SEARCH = 24;

    /** Strikes a Taken with a plain blow, its last one long forgotten, and gives how much it took. */
    private static float blow(MinecraftServer minecraft, Taken taken)
    {
        var level = VoidShores.level(minecraft);
        taken.damageCooldownTime = 0;
        float before = taken.getHealth();
        taken.hurtServer(level, level.damageSources().generic(), BLOW);
        return before - taken.getHealth();
    }

    private static boolean planted(MinecraftServer minecraft, ShoresArmy.Post post)
    {
        var standard = standardAt(minecraft, post, RECOVER_SEARCH);
        return standard != null && standard.bannerState() == Standard.PLANTED && standard.plantedBanner(VoidShores.level(minecraft)) != null;
    }

    private static @Nullable Standard standardAt(MinecraftServer minecraft, ShoresArmy.Post post)
    {
        return standardAt(minecraft, post, POST_SEARCH);
    }

    /** The standard bearer posted at a post, within some distance of it. */
    private static @Nullable Standard standardAt(MinecraftServer minecraft, ShoresArmy.Post post, double search)
    {
        var at = new BlockPos(post.x(), post.y(), post.z());
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Standard.class, new AABB(at).inflate(search),
                standard -> standard.isAlive() && at.equals(standard.post()));
        return found.isEmpty() ? null : found.getFirst();
    }
}
