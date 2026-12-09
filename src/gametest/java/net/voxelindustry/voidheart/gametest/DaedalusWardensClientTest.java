package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile;
import net.voxelindustry.voidheart.common.content.daedalus.ConductorCoilBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CrierBellBlock;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornBlock;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornTile;
import net.voxelindustry.voidheart.common.content.daedalus.IngrownKnotBlock;
import net.voxelindustry.voidheart.common.content.mob.Automaton;
import net.voxelindustry.voidheart.common.content.mob.Conductor;
import net.voxelindustry.voidheart.common.content.mob.Crier;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.content.mob.Ingrown;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Discovery;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarBlock;
import net.voxelindustry.voidheart.client.DeafHearing;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import net.voxelindustry.voidheart.common.world.daedalus.ConductorRing;
import net.voxelindustry.voidheart.common.world.daedalus.CrierCry;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusArcs;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMobSpawner;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Daedalus's wardens. A writhing district's Ingrown stands at its post among a garrison. On open ground it gathers a slam toward a player, raising its
 * arms, then a ridge of living stone rises along the floor toward them: the player is hurt and thrown up and aside, and the ridge stands two blocks high
 * until it crumbles about ten seconds later, leaving nothing behind, as a ridge block broken by hand does. Slain by the player, it drops ravenous gold
 * and the knot of its stone, and is remembered; the knot set down stirs while someone stands near it and stills once they leave.
 * <p>
 * A gallery district's Conductor stands at its post among a garrison too. Out of charge, it walks into a colonnade's aisle and drinks the arc there
 * unhurt. Charged, it plants its staff, and a ring of current runs out along the floor: a player on it is hurt and slowed, a Legionary overloaded, while
 * a husk on a step and one behind a wall are passed. Slain by the player, it drops covetous copper and its coil, and is remembered; the coil set down
 * is powered by redstone.
 * <p>
 * A warren district's Crier stands at its post among a garrison, with speaking horns in reach, and idle its cry comes out of one of them. On open ground,
 * set on a player standing before a horn twelve blocks off, it draws breath: the horn's throat lights while nothing is yet struck, then the horn blasts
 * the player back, hurting and deafening them, their client muffled under a ringing until hearing comes back; a husk before its own mouth is struck
 * too, one behind a wall is spared. Slain by the player, it drops ravenous gold and its bell, and is remembered; the bell set down moans while powered.
 */
public class DaedalusWardensClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int ARRIVAL_TICKS       = 40;
    private static final int WARDEN_RANGE        = 48;
    private static final String GARRISON_TAG     = "voidheart_garrison/";

    /** Where the Ingrown stands on the flat arena, and the player it slams toward, on one row so the ridge runs along x. */
    private static final double INGROWN_X = 0.5;
    private static final double PLAYER_X  = 8.5;
    private static final double ROW_Z     = 0.5;
    private static final AABB   RIDGE_BOX = new AABB(1, FLAT_FEET, -2, 13, FLAT_FEET + 2, 3);

    private static final BlockPos BROKEN_RIDGE = new BlockPos(3, FLAT_FEET, 10);
    private static final BlockPos KNOT         = new BlockPos(-8, FLAT_FEET, 0);

    /**
     * The Conductor's ring on the flat arena: the player east of it, a Legionary west, a husk south on a step and one north behind a wall, all within
     * the ring's reach. The step is a slab, so the husk stands on its half height whole.
     */
    private static final double   CONDUCTOR_X  = 0.5;
    private static final double   CONDUCTOR_Z  = 0.5;
    private static final double   RING_PLAYER_X = 6.5;
    private static final double   LEGIONARY_X  = -5.5;
    private static final BlockPos STEP        = new BlockPos(0, FLAT_FEET, 6);
    private static final int      WALL_Z       = -4;
    private static final double   SHELTERED_Z  = -6.5;
    private static final BlockPos COIL         = new BlockPos(-8, FLAT_FEET, -6);
    /** How far from its aisle's middle a Conductor sent to drink is counted as standing in it. */
    private static final double   AISLE_SLACK  = 1.2;
    private static final int      DRINK_WALK_TICKS = 300;

    /**
     * The Crier's cry on the flat arena: a horn twelve blocks east of it facing south, the player before the horn's mouth, a husk before the Crier's own
     * mouth as it turns to the player on one side, and one there too on the other but behind a wall.
     */
    private static final double   CRIER_X      = 0.5;
    private static final double   CRIER_Z      = 0.5;
    private static final BlockPos HORN         = new BlockPos(12, FLAT_FEET + 1, 0);
    private static final double   CRY_PLAYER_X = 12.5;
    private static final double   CRY_PLAYER_Z = 3.5;
    private static final double   OPEN_HUSK_X  = 5;
    private static final double   OPEN_HUSK_Z  = -0.6;
    private static final double   WALLED_HUSK_X = 5;
    private static final double   WALLED_HUSK_Z = 4;
    /** The wall shelters the walled husk from the Crier's mouth, and stands clear of the player's view of the Crier. */
    private static final int      CRY_WALL_X   = 3;
    private static final int      CRY_WALL_Z   = 2;
    private static final BlockPos BELL         = new BlockPos(-8, FLAT_FEET, 6);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            server.runOnServer(minecraft ->
            {
                expect(VoidHeartEntities.INGROWN.builtInRegistryHolder().is(VoidHeartTags.SLIPS_WRITHING_WALLS), "The living walls should never swallow the Ingrown");
                expect(VoidHeartBlocks.INGROWN_RIDGE.defaultBlockState().is(VoidHeartTags.ENGULFING), "A ridge should be living stone that swallows");
            });

            checkPost(context, world, server, "writhing", VoidHeartEntities.INGROWN);
            checkPost(context, world, server, "gallery", VoidHeartEntities.CONDUCTOR);
            checkPost(context, world, server, "warren", VoidHeartEntities.CRIER);
            checkHeardFirst(server);
            checkDrink(context, world, server);
            server.runCommand("execute as @a run voidheart daedalus leave");
            context.waitTicks(10);
            server.runCommand("effect clear @a");

            clearArea(server, 0);
            clearScene(server);
            checkSlam(context, server);
            checkBrokenRidge(context, server);
            checkSlain(context, server, VoidHeartEntities.INGROWN, "ingrown", 230, 8, "voidheart:ravenous_gold_ingot", "voidheart:ingrown_knot");
            checkKnot(context, server);

            clearArea(server, 0);
            clearScene(server);
            checkRing(context, server);
            checkCharges(context, server);
            clearScene(server);
            checkSlain(context, server, VoidHeartEntities.CONDUCTOR, "conductor", 210, 12, "voidheart:covetous_copper_ingot", "voidheart:conductor_coil");
            checkCoil(context, server);

            clearArea(server, 0);
            clearScene(server);
            checkCry(context, server);
            clearScene(server);
            checkSlain(context, server, VoidHeartEntities.CRIER, "crier", 200, 10, "voidheart:ravenous_gold_ingot", "voidheart:crier_bell");
            checkBell(context, server);

            context.getInput().pressKey(InputConstants.KEY_F1);
            server.runCommand("gamemode creative @a");
            server.runCommand("effect clear @a");
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Its post in a writhing district
    // ---------------------------------------------------------------------------------------------

    private static void checkPost(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String theme, EntityType<? extends Mob> type)
    {
        var name = EntityType.getKey(type).getPath();
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        server.runCommand("execute as @a run voidheart daedalus warden " + theme);
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The warden's post should have its " + name, minecraft -> !wardensNear(minecraft, type).isEmpty());
        server.runOnServer(minecraft ->
        {
            var found = wardensNear(minecraft, type);
            expect(found.size() == 1, "A " + theme + " district should have one " + name + " near its post, found " + found.size());
            var warden = found.getFirst();
            expect(warden.entityTags().contains(DaedalusMobSpawner.TRACKED_TAG), "The " + name + " should be counted with the district's mobs");
            var garrison = warden.entityTags().stream().filter(tag -> tag.startsWith(GARRISON_TAG)).findFirst().orElse(null);
            expect(garrison != null, "The " + name + " should belong to a garrison, its tags are " + warden.entityTags());
            long mates = VoidDaedalus.level(minecraft).getEntities((Entity) null, warden.getBoundingBox().inflate(WARDEN_RANGE),
                    entity -> entity != warden && entity.entityTags().contains(garrison)).size();
            expect(mates >= 1, "The " + name + "'s garrison should gather round it, found " + mates + " others");
            expect(!EliteMobs.isElite(warden), "The " + name + " should never be an elite");
        });
        context.waitTicks(10);
        context.takeScreenshot("daedalus-warden-" + name + "-post");
    }

    /** The Crier's post has speaking horns in reach, and idle it is heard out of one of them, not out of itself. */
    private static void checkHeardFirst(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var crier = (Crier) wardensNear(minecraft, VoidHeartEntities.CRIER).getFirst();
            var level = VoidDaedalus.level(minecraft);
            var horns = crier.hornsInReach(level);
            expect(!horns.isEmpty(), "The Crier's post should have speaking horns within " + CrierCry.REACH + " blocks");
            expect(crier.getTarget() == null, "The Crier should be idle with a creative player near");
            var from = crier.ambientFrom(level);
            expect(from != null && horns.stream().anyMatch(horn -> SpeakingHornTile.mouth(horn, level.getBlockState(horn)).distanceToSqr(from) < 1.0E-6),
                    "Idle, the Crier should be heard out of a horn's mouth, heard from " + from);
        });
    }

    private static List<Mob> wardensNear(MinecraftServer minecraft, EntityType<? extends Mob> type)
    {
        var player = player(minecraft);
        List<Mob> found = new ArrayList<>();
        VoidDaedalus.level(minecraft).getEntities(type, warden -> warden.isAlive() && warden.distanceTo(player) < WARDEN_RANGE).forEach(found::add);
        return found;
    }

    // ---------------------------------------------------------------------------------------------
    // The Conductor drinks a gallery's arc
    // ---------------------------------------------------------------------------------------------

    private static final String DRINKER = "conductor_drinker";

    /**
     * Out of charge and with no foe, a Conductor walks from the hall into the nearest colonnade's aisle and waits there; the arc that strikes it there
     * leaves it whole and charged.
     */
    private static void checkDrink(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus hazard arc");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var pair = server.computeOnServer(minecraft -> VoidDaedalus.nearestArc(player(minecraft)));
        var lead = new BlockPos(pair.x(), pair.y(), pair.z());
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The leading collar should be loaded", minecraft -> VoidDaedalus.level(minecraft).getBlockEntity(lead) instanceof ArcCollarTile);
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,distance=..64]");
        setArc(context, server, pair, ArcCycle.Phase.REST);
        var middle = VoidDaedalus.arcMiddle(pair);

        // Down the hall from the aisle, where the camera stands in the hazard test
        double fromX = middle.x + (pair.alongX() ? 0 : -4), fromZ = middle.z + (pair.alongX() ? -4 : 0);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var conductor = VoidHeartEntities.CONDUCTOR.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            conductor.snapTo(fromX, middle.y, fromZ, 0, 0);
            conductor.setPersistenceRequired();
            conductor.addTag(DRINKER);
            conductor.setCharge(0);
            level.addFreshEntity(conductor);
        });
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(middle.x + (pair.alongX() ? -1.5 : -6), middle.y + 1.5, middle.z + (pair.alongX() ? -6 : -1.5),
                middle.x, middle.y + 1.2, middle.z));
        fly(server);
        waitFor(context, server, DRINK_WALK_TICKS, "A Conductor out of charge should walk into the colonnade's aisle", minecraft ->
        {
            var drinker = drinker(minecraft);
            return Math.hypot(drinker.getX() - middle.x, drinker.getZ() - middle.z) < AISLE_SLACK && drinker.onGround();
        });
        context.waitTicks(10);
        server.runOnServer(minecraft -> drinker(minecraft).setNoAi(true));
        context.takeScreenshot("conductor-waiting-in-aisle");

        setArc(context, server, pair, ArcCycle.Phase.ARC);
        context.takeScreenshot("conductor-drinking");
        waitFor(context, server, ArcCycle.ARC_TICKS, "The arc should charge the Conductor standing in its aisle", minecraft -> drinker(minecraft).charge() == 1);
        server.runOnServer(minecraft ->
        {
            var drinker = drinker(minecraft);
            expect(drinker.getHealth() == drinker.getMaxHealth(), "The arc should leave the Conductor whole, it has " + drinker.getHealth());
            expect(!drinker.hasEffect(MobEffects.SLOWNESS), "The arc should not slow the Conductor");
            expect(!drinker.isOverloaded(), "The arc should not overload the Conductor");
        });
        setArc(context, server, pair, ArcCycle.Phase.REST);
        server.runOnServer(minecraft -> drinker(minecraft).discard());
    }

    private static Conductor drinker(MinecraftServer minecraft)
    {
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(Conductor.class, new AABB(player(minecraft).blockPosition()).inflate(WARDEN_RANGE),
                conductor -> conductor.entityTags().contains(DRINKER));
        if (found.isEmpty())
            throw new AssertionError("The Conductor sent to drink is gone");
        return found.getFirst();
    }

    private static void setArc(ClientGameTestContext context, TestServerContext server, DaedalusArcs.Pair pair, ArcCycle.Phase phase)
    {
        var lead = new BlockPos(pair.x(), pair.y(), pair.z());
        server.runCommand("execute as @a run voidheart daedalus hazard arc " + phase.getSerializedName());
        waitFor(context, server, 20, "The arc pair should show " + phase,
                minecraft -> VoidDaedalus.level(minecraft).getBlockState(lead).getValue(ArcCollarBlock.PHASE) == phase);
        waitForClient(context, 20, "The client should see the collars " + phase, minecraft -> minecraft.level.getBlockState(lead).getValue(ArcCollarBlock.PHASE) == phase);
        context.waitTicks(3);
    }

    private static void fly(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }

    // ---------------------------------------------------------------------------------------------
    // The slam and its ridge
    // ---------------------------------------------------------------------------------------------

    private static void checkSlam(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> spawn(minecraft, VoidHeartEntities.INGROWN, INGROWN_X, FLAT_FEET, ROW_Z));
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 0 true");
        aimCamera(server, PLAYER_X, FLAT_FEET, ROW_Z, INGROWN_X, FLAT_FEET + 1.6, ROW_Z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(5);
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());

        server.runCommand("execute as @a run voidheart daedalus warden strike");
        waitFor(context, server, 40, "The Ingrown should gather a slam toward the player", minecraft -> first(minecraft, VoidHeartEntities.INGROWN).slamTicks() > 0);
        server.runOnServer(minecraft -> expect(countRidge(minecraft) == 0, "No ridge should rise while the slam gathers"));
        waitFor(context, server, IngrownRidge.WINDUP, "The slam should gather", minecraft -> first(minecraft, VoidHeartEntities.INGROWN).slamTicks() >= IngrownRidge.WINDUP - 5);
        server.runOnServer(minecraft ->
        {
            // Spawned facing away, it has hauled its slab round to face along the line
            float body = first(minecraft, VoidHeartEntities.INGROWN).yBodyRot;
            expect(Math.abs(Mth.wrapDegrees(body + 90)) < 5, "The Ingrown should face the player as its slam gathers, faces " + body);
        });
        int ingrownId = server.computeOnServer(minecraft -> first(minecraft, VoidHeartEntities.INGROWN).getId());
        waitForClient(context, 10, "The client should draw the Ingrown facing the player as its slam gathers",
                minecraft -> Math.abs(Mth.wrapDegrees(((Ingrown) minecraft.level.getEntity(ingrownId)).yBodyRot + 90)) < 10);
        context.takeScreenshot("ingrown-slam-windup");

        waitFor(context, server, IngrownRidge.WINDUP + IngrownRidge.REACH + 10, "The ridge should hurt the player it rises under",
                minecraft -> player(minecraft).getHealth() < before);
        float hurt = before - server.computeOnServer(minecraft -> player(minecraft).getHealth());
        // Eight, less the fifth that Resistance takes
        expect(hurt > 5 && hurt < 8, "The ridge should hurt the player about 6.4 through Resistance, took " + hurt);
        waitForClient(context, 10, "The player should be thrown up", minecraft -> minecraft.player.getY() > FLAT_FEET + 0.5);

        waitFor(context, server, IngrownRidge.REACH + 10, "A ridge should rise toward the player", minecraft -> countRidge(minecraft) >= 5);
        long risen = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        context.takeScreenshot("ingrown-ridge-rising");
        waitForClient(context, 60, "The player should land", minecraft -> minecraft.player.onGround());
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(Math.abs(player.getZ() - ROW_Z) > 1, "The player should be thrown aside off the ridge's line, landed at z " + player.getZ());
            var level = minecraft.overworld();
            for (int x = 1; x < 13; x++)
            {
                var low = level.getBlockState(new BlockPos(x, FLAT_FEET, 0));
                var high = level.getBlockState(new BlockPos(x, FLAT_FEET + 1, 0));
                expect(low.is(VoidHeartBlocks.INGROWN_RIDGE) == high.is(VoidHeartBlocks.INGROWN_RIDGE), "The ridge should stand two blocks high at x " + x);
                expect(!level.getBlockState(new BlockPos(x, FLAT_FEET + 2, 0)).is(VoidHeartBlocks.INGROWN_RIDGE), "The ridge should stand no higher than two blocks");
            }
        });

        // Looked at from beside the row, with the Ingrown at its foot
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.INGROWN).setNoAi(true));
        aimFrom(context, server, 6.5, FLAT_FEET + 3.5, -6.5, 6, FLAT_FEET + 1, ROW_Z, 5);
        context.takeScreenshot("ingrown-ridge");
        aimFrom(context, server, INGROWN_X + 3, FLAT_FEET + 1.2, ROW_Z - 3.5, INGROWN_X, FLAT_FEET + 1, ROW_Z, 3);
        context.takeScreenshot("ingrown-rest-three-quarter");
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.INGROWN).discard());

        server.runOnServer(minecraft -> expect(countRidge(minecraft) >= 5, "The ridge should still stand half way through its life"));
        waitFor(context, server, IngrownRidge.CRUMBLE_AFTER + 40, "The ridge should crumble", minecraft -> countRidge(minecraft) == 0);
        server.runOnServer(minecraft ->
        {
            long lasted = minecraft.overworld().getGameTime() - risen;
            expect(lasted >= IngrownRidge.CRUMBLE_AFTER - IngrownRidge.REACH, "The ridge should stand about ten seconds, it crumbled after " + lasted + " ticks");
            expect(items(minecraft, RIDGE_BOX.inflate(2)).isEmpty(), "A crumbled ridge should leave nothing behind, found " + items(minecraft, RIDGE_BOX.inflate(2)));
        });
    }

    private static int countRidge(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        int count = 0;
        for (var pos : BlockPos.betweenClosed((int) RIDGE_BOX.minX, (int) RIDGE_BOX.minY, (int) RIDGE_BOX.minZ, (int) RIDGE_BOX.maxX, (int) RIDGE_BOX.maxY, (int) RIDGE_BOX.maxZ))
        {
            if (level.getBlockState(pos).is(VoidHeartBlocks.INGROWN_RIDGE))
                count++;
        }
        return count;
    }

    // ---------------------------------------------------------------------------------------------
    // A ridge broken by hand
    // ---------------------------------------------------------------------------------------------

    private static void checkBrokenRidge(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + BROKEN_RIDGE.getX() + " " + BROKEN_RIDGE.getY() + " " + BROKEN_RIDGE.getZ() + " voidheart:ingrown_ridge");
        server.runCommand("gamemode survival @a");
        tp(server, BROKEN_RIDGE.getX() + 2.5, FLAT_FEET, BROKEN_RIDGE.getZ() + 0.5);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).gameMode.destroyBlock(BROKEN_RIDGE), "The player should break the ridge by hand");
            expect(minecraft.overworld().getBlockState(BROKEN_RIDGE).isAir(), "The broken ridge should be gone");
        });
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(items(minecraft, new AABB(BROKEN_RIDGE).inflate(3)).isEmpty(), "A ridge broken by hand should drop nothing"));
        server.runCommand("gamemode creative @a");
    }

    // ---------------------------------------------------------------------------------------------
    // Slain by the player
    // ---------------------------------------------------------------------------------------------

    private static void checkSlain(ClientGameTestContext context, TestServerContext server, EntityType<? extends Mob> type, String name, float health, double armour,
                                   String metal, String trophy)
    {
        var discovery = server.computeOnServer(minecraft -> Discoveries.all(minecraft.registryAccess()).get(id(name)));
        expect(discovery != null && discovery.kind() == Discovery.Kind.SLAY, "Slaying the " + name + " should be a discovery, got " + discovery);
        expect(!server.computeOnServer(minecraft -> knowledge(minecraft).getDiscovered().contains(id(name))), "The " + name + " should not be remembered before it falls");

        tp(server, 0.5, FLAT_FEET, -4.5);
        var at = new AABB(-4, FLAT_FEET - 1, -12, 5, FLAT_FEET + 4, -5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var warden = spawn(minecraft, type, 0.5, FLAT_FEET, -8.5);
            warden.setNoAi(true);
            expect(warden.getMaxHealth() == health, "The " + name + " should have " + health + " health, has " + warden.getMaxHealth());
            expect(warden.getAttributeValue(Attributes.ARMOR) == armour, "The " + name + " should have " + armour + " armour, has " + warden.getAttributeValue(Attributes.ARMOR));
            warden.hurtServer(minecraft.overworld(), player.damageSources().playerAttack(player), 10000);
            expect(!warden.isAlive(), "The " + name + " should be dead");
        });
        waitFor(context, server, 40, "The " + name + " should drop its loot", minecraft -> !items(minecraft, at).isEmpty());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var dropped = items(minecraft, at);
            int ingots = dropped.getOrDefault(metal, 0);
            int trophies = dropped.getOrDefault(trophy, 0);
            expect(ingots >= 1 && ingots <= 2, "The " + name + " should drop one or two of " + metal + ", dropped " + dropped);
            expect(trophies == 1, "The " + name + " should drop one " + trophy + ", dropped " + dropped);
            expect(knowledge(minecraft).getDiscovered().contains(id(name)), "Slaying the " + name + " should be remembered");
        });
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("kill @e[type=minecraft:experience_orb]");
    }

    private static Map<String, Integer> items(MinecraftServer minecraft, AABB box)
    {
        var counts = new TreeMap<String, Integer>();
        for (var item : minecraft.overworld().getEntities(EntityTypes.ITEM, box, ItemEntity::isAlive))
            counts.merge(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString(), item.getItem().getCount(), Integer::sum);
        return counts;
    }

    // ---------------------------------------------------------------------------------------------
    // The knot
    // ---------------------------------------------------------------------------------------------

    private static void checkKnot(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, KNOT.getX() + 12.5, FLAT_FEET, KNOT.getZ() + 0.5);
        server.runCommand("setblock " + KNOT.getX() + " " + KNOT.getY() + " " + KNOT.getZ() + " voidheart:ingrown_knot[facing=east]");
        context.waitTicks(15);
        server.runOnServer(minecraft -> expect(!rippling(minecraft), "The knot should lie still with no one near"));
        context.takeScreenshot("ingrown-knot-still");

        aimFrom(context, server, KNOT.getX() + 2.2, FLAT_FEET + 0.4, KNOT.getZ() + 1.6, KNOT.getX() + 0.5, FLAT_FEET + 0.35, KNOT.getZ() + 0.5, 3);
        waitFor(context, server, 30, "The knot should stir with someone near", DaedalusWardensClientTest::rippling);
        context.waitTicks(4);
        context.takeScreenshot("ingrown-knot-rippling");

        tp(server, KNOT.getX() + 12.5, FLAT_FEET, KNOT.getZ() + 0.5);
        waitFor(context, server, 30, "The knot should still once they leave", minecraft -> !rippling(minecraft));

        // In the hand and the inventory
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.INGROWN_KNOT)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(VoidHeartBlocks.INGROWN_KNOT.asItem()), 40);
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("ingrown-knot-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("ingrown-knot-inventory");
        context.setScreen(() -> null);
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    private static boolean rippling(MinecraftServer minecraft)
    {
        var state = minecraft.overworld().getBlockState(KNOT);
        return state.is(VoidHeartBlocks.INGROWN_KNOT) && state.getValue(IngrownKnotBlock.RIPPLING);
    }

    // ---------------------------------------------------------------------------------------------
    // The Conductor's ring
    // ---------------------------------------------------------------------------------------------

    private static final String SHELTERED = "ring_sheltered";

    /** A mob of the scene that stays where it is put but keeps its AI, so it stands on the ground and can be struck. */
    private static <T extends Mob> T stand(MinecraftServer minecraft, EntityType<T> type, double x, double y, double z)
    {
        var mob = spawn(minecraft, type, x, y, z);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        return mob;
    }

    private static void checkRing(ClientGameTestContext context, TestServerContext server)
    {
        // A step south of it and a wall north of it, each with a husk where the ring would reach it
        server.runCommand("setblock " + STEP.getX() + " " + STEP.getY() + " " + STEP.getZ() + " minecraft:oak_slab[type=bottom]");
        server.runCommand("fill -2 " + FLAT_FEET + " " + WALL_Z + " 2 " + (FLAT_FEET + 1) + " " + WALL_Z + " minecraft:stone_bricks");
        server.runOnServer(minecraft ->
        {
            var conductor = stand(minecraft, VoidHeartEntities.CONDUCTOR, CONDUCTOR_X, FLAT_FEET, CONDUCTOR_Z);
            conductor.setCharge(ConductorRing.MAX_CHARGE);
            stand(minecraft, VoidHeartEntities.LEGIONARY, LEGIONARY_X, FLAT_FEET, CONDUCTOR_Z);
            stand(minecraft, EntityTypes.HUSK, STEP.getX() + 0.5, FLAT_FEET + 0.5, STEP.getZ() + 0.5).addTag(SHELTERED);
            stand(minecraft, EntityTypes.HUSK, CONDUCTOR_X, FLAT_FEET, SHELTERED_Z).addTag(SHELTERED);
        });
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 0 true");
        aimCamera(server, RING_PLAYER_X, FLAT_FEET, CONDUCTOR_Z, CONDUCTOR_X, FLAT_FEET + 1.6, CONDUCTOR_Z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            for (var husk : sheltered(minecraft))
                expect(husk.onGround(), "The husk should have settled, it stands at " + husk.position());
            var onStep = sheltered(minecraft).stream().filter(husk -> husk.getZ() > 3).findFirst().orElseThrow();
            expect(onStep.getY() >= FLAT_FEET + 0.4, "The husk should stand on the step, it stands at " + onStep.getY());
        });
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());

        server.runCommand("execute as @a run voidheart daedalus warden strike");
        waitFor(context, server, 40, "The Conductor should plant its staff", minecraft -> first(minecraft, VoidHeartEntities.CONDUCTOR).plantTicks() > 0);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() == before, "Nothing should be struck while the Conductor's tell runs"));
        int conductorId = server.computeOnServer(minecraft -> first(minecraft, VoidHeartEntities.CONDUCTOR).getId());
        waitForClient(context, ConductorRing.TELL_TICKS, "The client should see the tell", minecraft -> ((Conductor) minecraft.level.getEntity(conductorId)).plantTicks() >= ConductorRing.TELL_TICKS - 6);
        // Spawned facing away, it has turned to face the player east of it
        server.runOnServer(minecraft ->
        {
            float body = first(minecraft, VoidHeartEntities.CONDUCTOR).yBodyRot;
            expect(Math.abs(Mth.wrapDegrees(body + 90)) < 5, "The Conductor should face the player through its tell, faces " + body);
        });
        waitForClient(context, 5, "The client should draw the Conductor facing the player through its tell",
                minecraft -> Math.abs(Mth.wrapDegrees(((Conductor) minecraft.level.getEntity(conductorId)).yBodyRot + 90)) < 10);
        context.takeScreenshot("conductor-tell");
        waitForClient(context, ConductorRing.RUN_TICKS, "The client should see the ring run",
                minecraft -> ((Conductor) minecraft.level.getEntity(conductorId)).plantTicks() >= ConductorRing.TELL_TICKS + 7);
        context.takeScreenshot("conductor-ring");

        waitFor(context, server, ConductorRing.TELL_TICKS + ConductorRing.RUN_TICKS + 10, "The ring should hurt the player on the floor",
                minecraft -> player(minecraft).getHealth() < before);
        waitFor(context, server, ConductorRing.TELL_TICKS + ConductorRing.RUN_TICKS + Conductor.RECOVER_TICKS + 10, "The Conductor should lift its staff again",
                minecraft -> first(minecraft, VoidHeartEntities.CONDUCTOR).plantTicks() == 0);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            float hurt = before - player.getHealth();
            // Twelve, less the fifth that Resistance takes
            expect(hurt > 8.5 && hurt < 10.5, "The ring should hurt the player about 9.6 through Resistance, took " + hurt);
            var slow = player.getEffect(MobEffects.SLOWNESS);
            expect(slow != null && slow.getAmplifier() == ConductorRing.SLOW_AMPLIFIER, "The ring should slow the player, got " + slow);
            var legionary = first(minecraft, VoidHeartEntities.LEGIONARY);
            expect(legionary.isOverloaded(), "The ring should overload the Legionary");
            expect(legionary.getHealth() < legionary.getMaxHealth(), "The ring should hurt the Legionary");
            for (var husk : sheltered(minecraft))
            {
                expect(husk.getHealth() == husk.getMaxHealth() && !husk.hasEffect(MobEffects.SLOWNESS),
                        "The ring should pass the husk " + (husk.getZ() > 0 ? "on the step" : "behind the wall") + ", it has " + husk.getHealth());
            }
            expect(first(minecraft, VoidHeartEntities.CONDUCTOR).charge() == ConductorRing.MAX_CHARGE - 1, "The ring should spend one charge");
        });
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
        server.runCommand("kill @e[type=minecraft:husk]");
        server.runCommand("kill @e[type=voidheart:legionary]");
        server.runCommand("fill -2 " + FLAT_FEET + " " + WALL_Z + " 2 " + (FLAT_FEET + 1) + " " + WALL_Z + " minecraft:air");
        server.runCommand("setblock " + STEP.getX() + " " + STEP.getY() + " " + STEP.getZ() + " minecraft:air");
        // Long enough for the slain to finish falling and their smoke to clear out of the next shots
        context.waitTicks(50);
        server.runCommand("kill @e[type=minecraft:item]");
    }

    private static List<LivingEntity> sheltered(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(LivingEntity.class, new AABB(-20, FLAT_FEET - 2, -20, 20, FLAT_FEET + 4, 20),
                entity -> entity.entityTags().contains(SHELTERED));
    }

    /** Its windings light one by one with its charges, seen from behind, where all three show. */
    private static void checkCharges(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var conductor = first(minecraft, VoidHeartEntities.CONDUCTOR);
            conductor.setNoAi(true);
            conductor.snapTo(CONDUCTOR_X, FLAT_FEET, CONDUCTOR_Z, 0, 0);
            conductor.setYHeadRot(0);
            conductor.setYBodyRot(0);
        });
        aimFrom(context, server, CONDUCTOR_X + 2.5, FLAT_FEET + 0.6, CONDUCTOR_Z + 3.5, CONDUCTOR_X, FLAT_FEET + 1.6, CONDUCTOR_Z, 10);
        context.takeScreenshot("conductor-rest-three-quarter");
        for (int charge = 0; charge <= ConductorRing.MAX_CHARGE; charge++)
        {
            int held = charge;
            server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.CONDUCTOR).setCharge(held));
            aimFrom(context, server, CONDUCTOR_X - 2.2, FLAT_FEET + 1.4, CONDUCTOR_Z - 2.6, CONDUCTOR_X, FLAT_FEET + 1.9, CONDUCTOR_Z, 5);
            context.takeScreenshot("conductor-charge-" + charge);
        }
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.CONDUCTOR).discard());
    }

    // ---------------------------------------------------------------------------------------------
    // The coil
    // ---------------------------------------------------------------------------------------------

    private static void checkCoil(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + COIL.getX() + " " + COIL.getY() + " " + COIL.getZ() + " voidheart:conductor_coil[facing=east]");
        context.waitTicks(3);
        server.runOnServer(minecraft -> expect(!powered(minecraft), "The coil should lie dull with no redstone"));
        aimFrom(context, server, COIL.getX() + 2.2, FLAT_FEET + 0.6, COIL.getZ() + 1.6, COIL.getX() + 0.5, FLAT_FEET + 0.45, COIL.getZ() + 0.5, 5);
        context.takeScreenshot("conductor-coil-dull");

        server.runCommand("setblock " + (COIL.getX() - 1) + " " + COIL.getY() + " " + COIL.getZ() + " minecraft:redstone_block");
        waitFor(context, server, 10, "Redstone beside the coil should power it", DaedalusWardensClientTest::powered);
        context.waitTicks(6);
        context.takeScreenshot("conductor-coil-powered");
        server.runCommand("setblock " + (COIL.getX() - 1) + " " + COIL.getY() + " " + COIL.getZ() + " minecraft:air");
        waitFor(context, server, 10, "The coil should go dull once its redstone is gone", minecraft -> !powered(minecraft));

        // Broken by hand, it drops itself
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
            expect(player.gameMode.destroyBlock(COIL), "The player should break the coil");
        });
        waitFor(context, server, 20, "The broken coil should drop itself",
                minecraft -> items(minecraft, new AABB(COIL).inflate(3)).getOrDefault("voidheart:conductor_coil", 0) == 1);
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("gamemode creative @a");

        // In the hand and the inventory
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.CONDUCTOR_COIL)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(VoidHeartBlocks.CONDUCTOR_COIL.asItem()), 40);
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("conductor-coil-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("conductor-coil-inventory");
        context.setScreen(() -> null);
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    private static boolean powered(MinecraftServer minecraft)
    {
        var state = minecraft.overworld().getBlockState(COIL);
        return state.is(VoidHeartBlocks.CONDUCTOR_COIL) && state.getValue(ConductorCoilBlock.POWERED);
    }

    // ---------------------------------------------------------------------------------------------
    // The Crier's cry
    // ---------------------------------------------------------------------------------------------

    private static final String OPEN_HUSK = "cry_open";
    private static final String WALLED_HUSK = "cry_walled";

    private static void checkCry(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + HORN.getX() + " " + HORN.getY() + " " + HORN.getZ() + " voidheart:speaking_horn[facing=south]");
        server.runCommand("fill " + CRY_WALL_X + " " + FLAT_FEET + " " + CRY_WALL_Z + " " + CRY_WALL_X + " " + (FLAT_FEET + 2) + " " + (CRY_WALL_Z + 1) + " minecraft:stone_bricks");
        server.runOnServer(minecraft ->
        {
            stand(minecraft, VoidHeartEntities.CRIER, CRIER_X, FLAT_FEET, CRIER_Z);
            stand(minecraft, EntityTypes.HUSK, OPEN_HUSK_X, FLAT_FEET, OPEN_HUSK_Z).addTag(OPEN_HUSK);
            stand(minecraft, EntityTypes.HUSK, WALLED_HUSK_X, FLAT_FEET, WALLED_HUSK_Z).addTag(WALLED_HUSK);
        });
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var crier = first(minecraft, VoidHeartEntities.CRIER);
            var mouth = SpeakingHornTile.mouth(HORN, level.getBlockState(HORN));
            var from = crier.ambientFrom(level);
            expect(from != null && from.distanceToSqr(mouth) < 1.0E-6, "Idle, the Crier should be heard out of the horn twelve blocks off, heard from " + from);
            expect(!level.getBlockState(HORN).getValue(SpeakingHornBlock.SOUNDING), "The horn should be quiet before the Crier draws breath");
        });

        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 0 true");
        aimCamera(server, CRY_PLAYER_X, FLAT_FEET, CRY_PLAYER_Z, CRIER_X, FLAT_FEET + 1.4, CRIER_Z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(10);
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        double zBefore = server.computeOnServer(minecraft -> player(minecraft).getZ());

        server.runCommand("execute as @a run voidheart daedalus warden strike");
        waitFor(context, server, 40, "The Crier should draw breath", minecraft -> first(minecraft, VoidHeartEntities.CRIER).cryTicks() > 0);
        server.runOnServer(minecraft ->
        {
            expect(minecraft.overworld().getBlockState(HORN).getValue(SpeakingHornBlock.SOUNDING), "The horn's throat should light as the Crier draws breath");
            expect(player(minecraft).getHealth() == before, "Nothing should be struck while the Crier draws breath");
        });
        waitForClient(context, 10, "The client should see the horn's throat light", minecraft -> minecraft.level.getBlockState(HORN).getValue(SpeakingHornBlock.SOUNDING));
        // A look round at the horn behind the player, its throat lit, then back to the Crier
        aimCamera(server, CRY_PLAYER_X, FLAT_FEET, CRY_PLAYER_Z, HORN.getX() + 0.5, HORN.getY() + 0.5, HORN.getZ() + 0.5);
        context.waitTicks(2);
        context.takeScreenshot("crier-tell-horn");
        aimCamera(server, CRY_PLAYER_X, FLAT_FEET, CRY_PLAYER_Z, CRIER_X, FLAT_FEET + 1.4, CRIER_Z);
        int crierId = server.computeOnServer(minecraft -> first(minecraft, VoidHeartEntities.CRIER).getId());
        waitForClient(context, CrierCry.TELL_TICKS, "The client should see the tell",
                minecraft -> ((Crier) minecraft.level.getEntity(crierId)).cryTicks() >= CrierCry.TELL_TICKS - 6);
        // Spawned facing west, it has turned to face the player east of it
        float toPlayer = (float) Math.toDegrees(Math.atan2(CRY_PLAYER_Z - CRIER_Z, CRY_PLAYER_X - CRIER_X)) - 90;
        server.runOnServer(minecraft ->
        {
            float body = first(minecraft, VoidHeartEntities.CRIER).yBodyRot;
            expect(Math.abs(Mth.wrapDegrees(body - toPlayer)) < 8, "The Crier should face the player through its tell, faces " + body + " not " + toPlayer);
        });
        waitForClient(context, 5, "The client should draw the Crier facing the player through its tell",
                minecraft -> Math.abs(Mth.wrapDegrees(((Crier) minecraft.level.getEntity(crierId)).yBodyRot - toPlayer)) < 12);
        context.takeScreenshot("crier-tell");

        waitFor(context, server, CrierCry.TELL_TICKS + 10, "The horn should blast the player before it", minecraft -> player(minecraft).getHealth() < before);
        context.waitTicks(1);
        context.takeScreenshot("crier-cry");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            float hurt = before - player.getHealth();
            // Ten, less the fifth that Resistance takes
            expect(hurt > 7 && hurt < 9, "The cry should hurt the player about 8 through Resistance, took " + hurt);
            expect(player.getZ() > zBefore + 1, "The cry should shove the player away from the horn's mouth, from z " + zBefore + " to " + player.getZ());
            var deaf = player.getEffect(VoidHeartEffects.DEAFENED);
            expect(deaf != null, "The cry should deafen the player");
            var open = tagged(minecraft, OPEN_HUSK);
            expect(open.getHealth() < open.getMaxHealth() && open.hasEffect(VoidHeartEffects.DEAFENED), "The husk before the Crier's own mouth should be struck and deafened");
            var walled = tagged(minecraft, WALLED_HUSK);
            expect(walled.getHealth() == walled.getMaxHealth() && !walled.hasEffect(VoidHeartEffects.DEAFENED), "The husk behind the wall should be spared, it has " + walled.getHealth());
        });
        waitForClient(context, 10, "The client should know the player is deafened", minecraft -> minecraft.player.hasEffect(VoidHeartEffects.DEAFENED));
        waitForClient(context, 10, "The player's ears should ring", minecraft -> DeafHearing.ringing());
        context.runOnClient(minecraft ->
        {
            int left = DeafHearing.ticksLeft();
            expect(left > DeafHearing.RETURN_TICKS && DeafHearing.volume(net.minecraft.sounds.SoundSource.HOSTILE, left) == 0,
                    "While deaf no creature should be heard, " + left + " ticks left");
        });
        context.takeScreenshot("crier-deafened");
        waitForClient(context, CrierCry.DEAF_TICKS + 20, "Hearing should come back and the ringing stop",
                minecraft -> !minecraft.player.hasEffect(VoidHeartEffects.DEAFENED) && !DeafHearing.ringing());

        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
        server.runCommand("kill @e[type=minecraft:husk]");
        server.runCommand("fill " + CRY_WALL_X + " " + FLAT_FEET + " " + CRY_WALL_Z + " " + CRY_WALL_X + " " + (FLAT_FEET + 2) + " " + (CRY_WALL_Z + 1) + " minecraft:air");
        server.runCommand("setblock " + HORN.getX() + " " + HORN.getY() + " " + HORN.getZ() + " minecraft:air");
        context.waitTicks(50);
        server.runCommand("kill @e[type=minecraft:item]");
    }

    private static LivingEntity tagged(MinecraftServer minecraft, String tag)
    {
        return minecraft.overworld().getEntitiesOfClass(LivingEntity.class, new AABB(-20, FLAT_FEET - 2, -20, 20, FLAT_FEET + 4, 20),
                entity -> entity.entityTags().contains(tag)).stream().findFirst().orElseThrow(() -> new AssertionError("No mob tagged " + tag));
    }

    // ---------------------------------------------------------------------------------------------
    // The bell
    // ---------------------------------------------------------------------------------------------

    private static void checkBell(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + BELL.getX() + " " + BELL.getY() + " " + BELL.getZ() + " voidheart:crier_bell[facing=east]");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            expect(!bellPowered(minecraft), "The bell should lie quiet with no redstone");
            expect(!minecraft.overworld().getBlockTicks().hasScheduledTick(BELL, VoidHeartBlocks.CRIER_BELL), "An unpowered bell should not be waiting to moan");
        });
        aimFrom(context, server, BELL.getX() + 2.4, FLAT_FEET + 0.4, BELL.getZ() + 1.4, BELL.getX() + 0.5, FLAT_FEET + 0.5, BELL.getZ() + 0.5, 5);
        context.takeScreenshot("crier-bell-quiet");

        server.runCommand("setblock " + (BELL.getX() - 1) + " " + BELL.getY() + " " + BELL.getZ() + " minecraft:redstone_block");
        waitFor(context, server, 10, "Redstone beside the bell should power it", DaedalusWardensClientTest::bellPowered);
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockTicks().hasScheduledTick(BELL, VoidHeartBlocks.CRIER_BELL),
                "A powered bell should be waiting to moan"));
        context.waitTicks(8);
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockTicks().hasScheduledTick(BELL, VoidHeartBlocks.CRIER_BELL),
                "A powered bell should keep moaning after its first moan"));
        context.takeScreenshot("crier-bell-powered");
        server.runCommand("setblock " + (BELL.getX() - 1) + " " + BELL.getY() + " " + BELL.getZ() + " minecraft:air");
        waitFor(context, server, 10, "The bell should go quiet once its redstone is gone", minecraft -> !bellPowered(minecraft));
        waitFor(context, server, 120, "An unpowered bell should stop moaning",
                minecraft -> !minecraft.overworld().getBlockTicks().hasScheduledTick(BELL, VoidHeartBlocks.CRIER_BELL));

        // Broken by hand, it drops itself
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
            expect(player.gameMode.destroyBlock(BELL), "The player should break the bell");
        });
        waitFor(context, server, 20, "The broken bell should drop itself",
                minecraft -> items(minecraft, new AABB(BELL).inflate(3)).getOrDefault("voidheart:crier_bell", 0) == 1);
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("gamemode creative @a");

        // In the hand and the inventory
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.CRIER_BELL)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(VoidHeartBlocks.CRIER_BELL.asItem()), 40);
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("crier-bell-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("crier-bell-inventory");
        context.setScreen(() -> null);
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    private static boolean bellPowered(MinecraftServer minecraft)
    {
        var state = minecraft.overworld().getBlockState(BELL);
        return state.is(VoidHeartBlocks.CRIER_BELL) && state.getValue(CrierBellBlock.POWERED);
    }
}
