package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile;
import net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerTile;
import net.voxelindustry.voidheart.common.content.daedalus.ConductorCoilBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CrierBellBlock;
import net.voxelindustry.voidheart.common.content.daedalus.DiverHelmetBlock;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornBlock;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornTile;
import net.voxelindustry.voidheart.common.content.daedalus.IngrownKnotBlock;
import net.voxelindustry.voidheart.common.content.mob.Automaton;
import net.voxelindustry.voidheart.common.content.mob.Conductor;
import net.voxelindustry.voidheart.common.content.mob.Crier;
import net.voxelindustry.voidheart.common.content.mob.Diver;
import net.voxelindustry.voidheart.common.content.mob.DiverHold;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.content.mob.Ingrown;
import net.voxelindustry.voidheart.common.content.mob.Registrar;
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
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusDrawers;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMobSpawner;
import net.voxelindustry.voidheart.common.world.daedalus.DiverDraw;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;
import net.voxelindustry.voidheart.common.world.daedalus.RegistrarStamp;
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
 * <p>
 * A cistern district's Diver stands at its post among a garrison. Set on a player across a pool, it sinks rather than swims, walks the pool floor with
 * its eyes under water and hauls itself up the far wall. A player swimming near it loses air twice as fast as without it. On dry ground, a player in
 * reach sees its hose hiss and its portholes fog with nothing yet done to them, then is held where they stand, walking nowhere, while their air is drawn
 * out two bubbles a second and never comes back; with none left they drown on dry floor, until a blow on the Diver frees them and their breath returns.
 * Water Breathing leaves it nothing to draw, and the hold lets go by itself once spent. Slain by the player, it drops listless lead and its helmet, and
 * is remembered; the helmet lets bubbles out under water.
 * <p>
 * An archive district's Registrar stands at its post among a garrison, with four to six empty catalogue drawers in the walls about it. On open ground,
 * before a wall of three drawers, a player in reach sees it open its ledger with nothing yet done to them, then the stamp comes down: they are hurt, and
 * what they held is filed into the drawer farthest from them, whose label lights, and which can't be mined while it holds it. Left beyond its leash, the
 * Registrar walks back to stand before that drawer; pulling the drawer gives the player their thing back. With every drawer full it stamps for damage
 * only, and it never files from a player in creative. At its fall every drawer springs open, whatever it holds still in it to be taken or broken out.
 * Slain by the player, it drops arrogant iron and its ledger, and is remembered; the ledger set down drops itself when broken.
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

    /** A pool three deep on the flat arena, between the Diver on one bank and the player on the other. */
    private static final int      POOL_MIN_X     = 4;
    private static final int      POOL_MAX_X     = 10;
    private static final int      POOL_HALF_Z    = 2;
    private static final int      POOL_DEPTH     = 3;
    private static final double   POOL_DIVER_X   = 1.5;
    private static final double   POOL_PLAYER_X  = 14.5;
    private static final int      POOL_WALK_TICKS = 300;
    /** How long a swimmer's air is watched, and how much more than water alone the Diver must take in that time. */
    private static final int      DRAIN_TICKS    = 40;
    /** The Diver's grab on dry ground: the player two blocks east of it, in reach. */
    private static final double   GRAB_DIVER_X   = 0.5;
    private static final double   GRAB_PLAYER_X  = 2.5;
    private static final BlockPos HELMET         = new BlockPos(-8, FLAT_FEET, -2);

    /** The Registrar on the flat arena: a wall north of it with three drawers facing it, the player two blocks east of it, in reach of its stamp. */
    private static final int        FILING_WALL_Z  = -4;
    private static final BlockPos[] FILING_DRAWERS = {
            new BlockPos(-5, FLAT_FEET + 1, FILING_WALL_Z), new BlockPos(0, FLAT_FEET + 1, FILING_WALL_Z), new BlockPos(5, FLAT_FEET + 1, FILING_WALL_Z) };
    /** The drawer farthest from the player, which the stamp files into. */
    private static final BlockPos   FARTHEST       = FILING_DRAWERS[0];
    private static final double     REGISTRAR_X    = 0.5;
    private static final double     STAMPED_X      = 2.5;
    /** Where the player watches it keep its drawer from, beyond its leash. */
    private static final double     WATCH_X        = 6.5;
    private static final double     WATCH_Z        = 4.5;
    private static final int        KEEP_WALK_TICKS = 300;
    /** How near the block before its drawer a Registrar keeping it is counted as standing there, its path being laid for a body two blocks wide. */
    private static final double     KEPT_SLACK     = 1.5;
    /** How long a fresh Registrar is watched leaving a player in creative be, past the delay before its first stamp. */
    private static final int        CREATIVE_WATCH_TICKS = 60;
    private static final BlockPos   LEDGER         = new BlockPos(-8, FLAT_FEET, 2);
    /** How far about a generated Registrar its room's drawers are looked for. */
    private static final int        DRAWER_SCAN    = 56;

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
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                server.runOnServer(minecraft ->
                {
                    expect(VoidHeartEntities.INGROWN.builtInRegistryHolder().is(VoidHeartTags.SLIPS_WRITHING_WALLS), "The living walls should never swallow the Ingrown");
                    expect(VoidHeartBlocks.INGROWN_RIDGE.defaultBlockState().is(VoidHeartTags.ENGULFING), "A ridge should be living stone that swallows");
                });

                checkPost(context, world, server, "writhing", VoidHeartEntities.INGROWN);
                checkPost(context, world, server, "gallery", VoidHeartEntities.CONDUCTOR);
                checkPost(context, world, server, "warren", VoidHeartEntities.CRIER);
                checkHeardFirst(server);
                checkPost(context, world, server, "cistern", VoidHeartEntities.DIVER);
                checkPost(context, world, server, "archive", VoidHeartEntities.REGISTRAR);
                checkDrawersAtPost(server);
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

                clearArea(server, 0);
                clearScene(server);
                digPool(server);
                checkPoolWalk(context, server);
                clearScene(server);
                checkSwimmerDrain(context, server);
                checkHelmetUnderwater(context, server);
                fillPool(server);
                clearScene(server);
                checkGrab(context, server);
                clearScene(server);
                checkSlain(context, server, VoidHeartEntities.DIVER, "diver", 240, 14, "voidheart:listless_lead_ingot", "voidheart:diver_helmet");
                checkHelmet(context, server);

                clearArea(server, 0);
                clearScene(server);
                buildFilingWall(server);
                checkStamp(context, server);
                checkFull(context, server);
                checkFall(context, server);
                clearArea(server, 0);
                clearScene(server);
                checkSlain(context, server, VoidHeartEntities.REGISTRAR, "registrar", 220, 12, "voidheart:arrogant_iron_ingot", "voidheart:registrar_ledger");
                checkLedger(context, server);

                server.runCommand("gamemode creative @a");
                server.runCommand("effect clear @a");
            }
            finally
            {
                GameTestKit.restoreClient(context, server, saved);
            }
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

    /** The Registrar's post has four to six empty catalogue drawers in the walls about it, each with room to stand before it, and it knows them all. */
    private static void checkDrawersAtPost(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var registrar = (Registrar) wardensNear(minecraft, VoidHeartEntities.REGISTRAR).getFirst();
            var level = VoidDaedalus.level(minecraft);
            var found = new ArrayList<BlockPos>();
            // Wide enough for the longest room, whose far wall lies well beyond the search a Registrar placed by hand makes
            for (var pos : BlockPos.betweenClosed(registrar.blockPosition().offset(-DRAWER_SCAN, -8, -DRAWER_SCAN), registrar.blockPosition().offset(DRAWER_SCAN, 8, DRAWER_SCAN)))
            {
                if (level.getBlockState(pos).is(VoidHeartBlocks.CATALOGUE_DRAWER))
                    found.add(pos.immutable());
            }
            expect(found.size() >= DaedalusDrawers.MIN && found.size() <= DaedalusDrawers.MAX, "The Registrar's room should have four to six drawers in its walls, found " + found);
            for (var pos : found)
            {
                var state = level.getBlockState(pos);
                var front = pos.relative(state.getValue(CatalogueDrawerBlock.FACING));
                expect(state.getValue(CatalogueDrawerBlock.CONTENTS) == CatalogueDrawerBlock.Contents.EMPTY, "A drawer should stand empty at first: " + pos);
                expect(level.getBlockEntity(pos) instanceof CatalogueDrawerTile, "A drawer should have its block entity: " + pos);
                expect(level.getBlockState(front).isAir() && level.getBlockState(front.below()).isAir() && !level.getBlockState(front.below(2)).isAir(),
                        "A drawer should have room to stand before it: " + pos);
            }
            var known = registrar.drawers(level).stream().map(drawer -> drawer.getBlockPos()).collect(java.util.stream.Collectors.toSet());
            expect(known.equals(new java.util.HashSet<>(found)), "The Registrar should know every drawer of its room and no other, knows " + known);
        });
    }

    static List<Mob> wardensNear(MinecraftServer minecraft, EntityType<? extends Mob> type)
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

    static void checkSlain(ClientGameTestContext context, TestServerContext server, EntityType<? extends Mob> type, String name, float health, double armour,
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

    static Map<String, Integer> items(MinecraftServer minecraft, AABB box)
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
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("ingrown-knot-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("ingrown-knot-inventory");
        context.setScreen(() -> null);
        hideGui(context, true);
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
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("conductor-coil-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("conductor-coil-inventory");
        context.setScreen(() -> null);
        hideGui(context, true);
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
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("crier-bell-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("crier-bell-inventory");
        context.setScreen(() -> null);
        hideGui(context, true);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    private static boolean bellPowered(MinecraftServer minecraft)
    {
        var state = minecraft.overworld().getBlockState(BELL);
        return state.is(VoidHeartBlocks.CRIER_BELL) && state.getValue(CrierBellBlock.POWERED);
    }

    // ---------------------------------------------------------------------------------------------
    // The Diver walks the pools
    // ---------------------------------------------------------------------------------------------

    /** The pool, between walls running the length of the scene on either side of it, so the only way from bank to bank is through it. */
    private static void digPool(TestServerContext server)
    {
        server.runCommand("fill " + POOL_MIN_X + " " + (FLAT_FEET - POOL_DEPTH) + " " + -POOL_HALF_Z + " " + POOL_MAX_X + " " + (FLAT_FEET - 1) + " " + POOL_HALF_Z
                          + " minecraft:water");
        for (int z : new int[] { -POOL_HALF_Z - 1, POOL_HALF_Z + 1 })
            server.runCommand("fill -2 " + (FLAT_FEET - POOL_DEPTH) + " " + z + " 18 " + (FLAT_FEET + 3) + " " + z + " minecraft:stone_bricks");
    }

    private static void fillPool(TestServerContext server)
    {
        server.runCommand("fill " + POOL_MIN_X + " " + (FLAT_FEET - POOL_DEPTH) + " " + -POOL_HALF_Z + " " + POOL_MAX_X + " " + (FLAT_GROUND - 1) + " " + POOL_HALF_Z
                          + " minecraft:dirt");
        server.runCommand("fill " + POOL_MIN_X + " " + FLAT_GROUND + " " + -POOL_HALF_Z + " " + POOL_MAX_X + " " + FLAT_GROUND + " " + POOL_HALF_Z + " minecraft:grass_block");
        for (int z : new int[] { -POOL_HALF_Z - 1, POOL_HALF_Z + 1 })
        {
            server.runCommand("fill -2 " + (FLAT_FEET - POOL_DEPTH) + " " + z + " 18 " + (FLAT_GROUND - 1) + " " + z + " minecraft:dirt");
            server.runCommand("fill -2 " + FLAT_GROUND + " " + z + " 18 " + FLAT_GROUND + " " + z + " minecraft:grass_block");
            server.runCommand("fill -2 " + FLAT_FEET + " " + z + " 18 " + (FLAT_FEET + 3) + " " + z + " minecraft:air");
        }
    }

    /**
     * Set on a player across the pool, it walks into it, sinks to the floor and strides across it under water, never rising off it until it reaches the
     * far wall, which it climbs.
     */
    private static void checkPoolWalk(ClientGameTestContext context, TestServerContext server)
    {
        double floor = FLAT_FEET - POOL_DEPTH;
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        aimCamera(server, POOL_PLAYER_X, FLAT_FEET, 0.5, POOL_MIN_X + 2.5, floor + 1, 0.5);
        server.runOnServer(minecraft ->
        {
            var diver = spawn(minecraft, VoidHeartEntities.DIVER, POOL_DIVER_X, FLAT_FEET, 0.5);
            diver.setPersistenceRequired();
            diver.setTarget(player(minecraft));
        });
        // Whether it was ever on the pool's floor with its eyes under water, and the highest it stood from then until it came to the far wall
        double[] highest = { Double.NEGATIVE_INFINITY };
        double[] lowest = { Double.POSITIVE_INFINITY };
        boolean[] walkedUnder = { false };
        var track = new StringBuilder();
        waitFor(context, server, POOL_WALK_TICKS, "The Diver should cross the pool to the far bank", minecraft ->
        {
            var diver = first(minecraft, VoidHeartEntities.DIVER);
            if (diver.tickCount % 10 == 0)
                track.append(String.format(java.util.Locale.ROOT, " (%.1f %.1f %.1f%s)", diver.getX(), diver.getY(), diver.getZ(), diver.isInWater() ? " wet" : ""));
            lowest[0] = Math.min(lowest[0], diver.getY());
            // Once it has sunk to the floor, until it comes up against the far wall
            if (walkedUnder[0] && diver.getX() < POOL_MAX_X - 1.2)
                highest[0] = Math.max(highest[0], diver.getY());
            if (diver.onGround() && diver.getY() < floor + 0.1 && diver.isEyeInFluid(FluidTags.WATER))
                walkedUnder[0] = true;
            return diver.getX() > POOL_MAX_X + 1 && diver.getY() > FLAT_FEET - 0.1;
        });
        expect(walkedUnder[0], "The Diver should have walked the pool floor with its eyes under water, went no lower than " + lowest[0] + ", by" + track);
        expect(highest[0] < floor + 0.6, "Once down, the Diver should never rise off the pool floor short of the far wall, rose to " + highest[0] + " over a floor at "
                                         + floor + ", by" + track);
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }

    /** A swimmer's air runs out twice as fast near the Diver as in water alone. */
    private static void checkSwimmerDrain(ClientGameTestContext context, TestServerContext server)
    {
        double floor = FLAT_FEET - POOL_DEPTH;
        server.runOnServer(minecraft ->
        {
            var diver = spawn(minecraft, VoidHeartEntities.DIVER, POOL_MIN_X + 1.5, floor, -0.5);
            diver.setNoAi(true);
            diver.setPersistenceRequired();
        });
        int nearIt = airLostSwimming(context, server, "near the Diver");
        server.runCommand("kill @e[type=voidheart:diver]");
        context.waitTicks(25);
        int alone = airLostSwimming(context, server, "alone");
        expect(alone <= DRAIN_TICKS + 2, "Water alone should take a bubble's worth of air a second, took " + alone + " in " + DRAIN_TICKS + " ticks");
        expect(nearIt >= alone + DRAIN_TICKS * 0.6, "Near the Diver a swimmer's air should run out about twice as fast, lost " + nearIt + " against " + alone + " alone");
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }

    private static int airLostSwimming(ClientGameTestContext context, TestServerContext server, String where)
    {
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        tp(server, POOL_MAX_X - 1.5, FLAT_FEET - POOL_DEPTH, 0.5);
        server.runOnServer(minecraft -> player(minecraft).setAirSupply(player(minecraft).getMaxAirSupply()));
        waitFor(context, server, 20, "The player should be under water " + where, minecraft -> player(minecraft).isEyeInFluid(FluidTags.WATER));
        int before = server.computeOnServer(minecraft -> player(minecraft).getAirSupply());
        context.waitTicks(DRAIN_TICKS);
        return server.computeOnServer(minecraft ->
        {
            expect(player(minecraft).isEyeInFluid(FluidTags.WATER), "The player should have stayed under water " + where);
            return before - player(minecraft).getAirSupply();
        });
    }

    /** The helmet set down on the pool floor is waterlogged, and lets bubbles out of its valve. */
    private static void checkHelmetUnderwater(ClientGameTestContext context, TestServerContext server)
    {
        var under = new BlockPos(POOL_MIN_X + 3, FLAT_FEET - POOL_DEPTH, 0);
        server.runCommand("setblock " + under.getX() + " " + under.getY() + " " + under.getZ() + " voidheart:diver_helmet[facing=east,waterlogged=true]");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var state = minecraft.overworld().getBlockState(under);
            expect(state.is(VoidHeartBlocks.DIVER_HELMET) && state.getValue(DiverHelmetBlock.WATERLOGGED) && state.getFluidState().is(FluidTags.WATER),
                    "The helmet on the pool floor should be waterlogged, is " + state);
        });
        aimFrom(context, server, under.getX() + 3.5, FLAT_FEET + 0.5, under.getZ() + 0.5, under.getX() + 0.5, under.getY() + 0.5, under.getZ() + 0.5, 30);
        context.takeScreenshot("diver-helmet-underwater");
    }

    // ---------------------------------------------------------------------------------------------
    // The Diver's grab
    // ---------------------------------------------------------------------------------------------

    private static void checkGrab(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 0 true");
        aimCamera(server, GRAB_PLAYER_X, FLAT_FEET, 0.5, GRAB_DIVER_X, FLAT_FEET + 1.6, 0.5);
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            player(minecraft).setAirSupply(player(minecraft).getMaxAirSupply());
            stand(minecraft, VoidHeartEntities.DIVER, GRAB_DIVER_X, FLAT_FEET, 0.5);
        });
        int diverId = server.computeOnServer(minecraft -> first(minecraft, VoidHeartEntities.DIVER).getId());
        float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());

        // The tell: the hose hisses and the portholes fog, and nothing is done to the player yet
        waitFor(context, server, 80, "The Diver should reach for the player in reach", minecraft -> first(minecraft, VoidHeartEntities.DIVER).grabTicks() > 0);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(!DiverHold.isHeld(player), "The player should not be held through the tell");
            expect(player.getAirSupply() == player.getMaxAirSupply() && player.getHealth() == health, "Nothing should be done to the player through the tell");
        });
        waitForClient(context, 10, "The client should see the portholes fog", minecraft -> ((Diver) minecraft.level.getEntity(diverId)).isFogged());
        context.waitTicks(DiverDraw.TELL_TICKS / 2);
        context.takeScreenshot("diver-tell");

        // The hold: the player is held where they stand and walks nowhere, and their air is drawn out and doesn't come back
        waitFor(context, server, DiverDraw.TELL_TICKS + 10, "The Diver should take hold of the player", minecraft -> DiverHold.isHeld(player(minecraft)));
        waitForClient(context, 10, "The player's client should know they are held", minecraft -> DiverHold.isHeld(minecraft.player));
        var standing = context.computeOnClient(minecraft -> minecraft.player.position());
        int airBefore = server.computeOnServer(minecraft -> player(minecraft).getAirSupply());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(10);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(10);
        context.runOnClient(minecraft -> expect(minecraft.player.position().distanceTo(standing) < 0.05,
                "A held player should walk nowhere, moved from " + standing + " to " + minecraft.player.position()));
        server.runOnServer(minecraft ->
        {
            int drawn = airBefore - player(minecraft).getAirSupply();
            expect(drawn >= 50 && drawn <= 70, "The Diver should draw two bubbles of air a second on dry ground, drew " + drawn + " in a second");
        });
        context.takeScreenshot("diver-hold");

        // With no air left the held player drowns on dry floor
        server.runOnServer(minecraft -> player(minecraft).setAirSupply(0));
        float beforeDrowning = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        waitFor(context, server, 30, "A held player with no air should drown on dry floor", minecraft -> player(minecraft).getHealth() < beforeDrowning);
        server.runOnServer(minecraft -> expect(!player(minecraft).isInWater(), "The player should be drowning out of water"));

        // A blow on the Diver, struck with the attack key, frees them on both sides, and their breath comes back
        context.runOnClient(minecraft ->
        {
            var diver = minecraft.level.getEntity(diverId);
            minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, diver.position().add(0, diver.getBbHeight() * 0.6, 0));
        });
        waitForClient(context, 5, "The held player should have the Diver under their crosshair",
                minecraft -> minecraft.crosshairPickEntity != null && minecraft.crosshairPickEntity.getId() == diverId);
        context.getInput().pressKey(options -> options.keyAttack);
        waitFor(context, server, 5, "A blow on the Diver should break its hold", minecraft -> !DiverHold.isHeld(player(minecraft))
                                                                                                && first(minecraft, VoidHeartEntities.DIVER).heldId() == -1);
        waitForClient(context, 10, "The player's client should know they are let go", minecraft -> !DiverHold.isHeld(minecraft.player));
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(player(minecraft).getAirSupply() >= 60, "Let go, the player's breath should come back, has " + player(minecraft).getAirSupply()));

        // Water Breathing leaves it nothing to draw, and the hold lets go by itself once spent
        server.runCommand("effect give @a minecraft:water_breathing infinite 0 true");
        server.runOnServer(minecraft -> player(minecraft).setAirSupply(player(minecraft).getMaxAirSupply()));
        server.runCommand("execute as @a run voidheart daedalus warden strike");
        waitFor(context, server, DiverDraw.TELL_TICKS + 10, "The Diver should take hold again", minecraft -> DiverHold.isHeld(player(minecraft)));
        int heldAt = server.computeOnServer(minecraft -> minecraft.getTickCount());
        context.waitTicks(30);
        server.runOnServer(minecraft -> expect(player(minecraft).getAirSupply() == player(minecraft).getMaxAirSupply(),
                "Water Breathing should leave the Diver nothing to draw, air is " + player(minecraft).getAirSupply()));
        waitFor(context, server, DiverDraw.HOLD_TICKS, "The hold should let go by itself once spent", minecraft -> !DiverHold.isHeld(player(minecraft)));
        int heldFor = server.computeOnServer(minecraft -> minecraft.getTickCount()) - heldAt;
        expect(heldFor >= DiverDraw.HOLD_TICKS - 5, "The hold should last its full time unstruck, let go after " + heldFor + " ticks");

        // Struck by the player, a killed Diver would count as slain by them: it is taken away instead
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.DIVER).discard());
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }

    // ---------------------------------------------------------------------------------------------
    // The helmet
    // ---------------------------------------------------------------------------------------------

    private static void checkHelmet(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + HELMET.getX() + " " + HELMET.getY() + " " + HELMET.getZ() + " voidheart:diver_helmet[facing=east]");
        context.waitTicks(3);
        server.runOnServer(minecraft -> expect(!minecraft.overworld().getBlockState(HELMET).getValue(DiverHelmetBlock.WATERLOGGED), "The helmet on dry ground should be dry"));
        aimFrom(context, server, HELMET.getX() + 2.4, FLAT_FEET + 0.4, HELMET.getZ() + 1.4, HELMET.getX() + 0.5, FLAT_FEET + 0.45, HELMET.getZ() + 0.5, 5);
        context.takeScreenshot("diver-helmet");

        // Broken by hand, it drops itself
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
            expect(player.gameMode.destroyBlock(HELMET), "The player should break the helmet");
        });
        waitFor(context, server, 20, "The broken helmet should drop itself",
                minecraft -> items(minecraft, new AABB(HELMET).inflate(3)).getOrDefault("voidheart:diver_helmet", 0) == 1);
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("gamemode creative @a");

        // In the hand and the inventory
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.DIVER_HELMET)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(VoidHeartBlocks.DIVER_HELMET.asItem()), 40);
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("diver-helmet-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("diver-helmet-inventory");
        context.setScreen(() -> null);
        hideGui(context, true);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    // ---------------------------------------------------------------------------------------------
    // The Registrar's stamp
    // ---------------------------------------------------------------------------------------------

    private static void buildFilingWall(TestServerContext server)
    {
        server.runCommand("fill -7 " + FLAT_FEET + " " + FILING_WALL_Z + " 7 " + (FLAT_FEET + 2) + " " + FILING_WALL_Z + " minecraft:polished_deepslate");
        for (var drawer : FILING_DRAWERS)
            server.runCommand("setblock " + drawer.getX() + " " + drawer.getY() + " " + drawer.getZ() + " voidheart:catalogue_drawer[facing=south]");
    }

    /** Pulls a drawer as a player would: in reach before it, its face under the crosshair, with the use key. */
    private static void pullDrawer(ClientGameTestContext context, TestServerContext server, BlockPos drawer)
    {
        aimFrom(context, server, drawer.getX() + 0.5, FLAT_FEET, drawer.getZ() + 2.5, drawer.getX() + 0.5, drawer.getY() + 0.5, drawer.getZ() + 1, 3);
        waitForClient(context, 5, "The player should aim at the drawer " + drawer,
                minecraft -> minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(drawer));
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
    }

    private static Registrar registrar(MinecraftServer minecraft)
    {
        return first(minecraft, VoidHeartEntities.REGISTRAR);
    }

    private static CatalogueDrawerTile drawer(MinecraftServer minecraft, BlockPos pos)
    {
        if (minecraft.overworld().getBlockEntity(pos) instanceof CatalogueDrawerTile drawer)
            return drawer;
        throw new AssertionError("No catalogue drawer at " + pos);
    }

    private static CatalogueDrawerBlock.Contents contents(net.minecraft.world.level.Level level, BlockPos pos)
    {
        return level.getBlockState(pos).getValue(CatalogueDrawerBlock.CONTENTS);
    }

    /**
     * A player in reach sees it open its ledger with nothing done to them yet; the stamp hurts them and files what they hold into the drawer farthest
     * from them, which lights and can't be mined. Left beyond its leash it goes to stand before that drawer, and pulling the drawer gives the thing back.
     */
    private static void checkStamp(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        // Enough to outlast a stamp and a blow of its fist together
        server.runCommand("effect give @a minecraft:resistance infinite 2 true");
        aimCamera(server, STAMPED_X, FLAT_FEET, 0.5, REGISTRAR_X, FLAT_FEET + 2, 0.5);
        double[] speed = new double[1];
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            var registrar = spawn(minecraft, VoidHeartEntities.REGISTRAR, REGISTRAR_X, FLAT_FEET, 0.5);
            registrar.setPersistenceRequired();
            speed[0] = registrar.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
            registrar.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        });
        float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        int registrarId = server.computeOnServer(minecraft -> registrar(minecraft).getId());

        // The tell: its ledger opens and its stamp rises, and nothing is done to the player yet
        waitFor(context, server, 80, "The Registrar should open its ledger at a player in reach", minecraft -> registrar(minecraft).stampTicks() > 0);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(registrar(minecraft).stampTicks() < RegistrarStamp.TELL_TICKS, "The stamp should not have come down yet");
            expect(player.getHealth() == health && player.getMainHandItem().is(Items.DIAMOND_SWORD), "Nothing should be done to the player through the tell");
        });
        waitForClient(context, 10, "The client should see the ledger open", minecraft -> ((Registrar) minecraft.level.getEntity(registrarId)).stampTicks() > 0);
        context.waitTicks(RegistrarStamp.TELL_TICKS / 2);
        context.takeScreenshot("registrar-tell");

        // The stamp: the player is hurt, and their sword is filed into the farthest drawer, which lights and can't be mined while it holds it
        waitFor(context, server, RegistrarStamp.TELL_TICKS + 10, "The stamp should file the player's sword", minecraft -> drawer(minecraft, FARTHEST).isFull());
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            expect(player.getHealth() < health, "The stamp should hurt the player, health " + player.getHealth() + " of " + health);
            expect(player.getMainHandItem().isEmpty(), "The player's hand should be empty, holds " + player.getMainHandItem());
            expect(drawer(minecraft, FARTHEST).held().is(Items.DIAMOND_SWORD), "The farthest drawer should hold the sword, holds " + drawer(minecraft, FARTHEST).held());
            expect(contents(level, FARTHEST) == CatalogueDrawerBlock.Contents.FILLED, "The filed drawer's label should light");
            for (int index = 1; index < FILING_DRAWERS.length; index++)
                expect(!drawer(minecraft, FILING_DRAWERS[index]).isFull() && contents(level, FILING_DRAWERS[index]) == CatalogueDrawerBlock.Contents.EMPTY,
                        "Only the farthest drawer should be filed into, " + FILING_DRAWERS[index] + " is " + contents(level, FILING_DRAWERS[index]));
            expect(level.getBlockState(FARTHEST).getDestroyProgress(player, level, FARTHEST) == 0, "A filled drawer should not be mined");
            expect(level.getBlockState(FILING_DRAWERS[1]).getDestroyProgress(player, level, FILING_DRAWERS[1]) > 0, "An empty drawer should be mined");
            expect(FARTHEST.equals(registrar(minecraft).kept()), "The Registrar should keep the drawer it filed into, keeps " + registrar(minecraft).kept());
        });
        waitForClient(context, 10, "The client should see the filed drawer's label light",
                minecraft -> contents(minecraft.level, FARTHEST) == CatalogueDrawerBlock.Contents.FILLED);

        // Left beyond its leash, it goes to stand before the drawer it keeps
        aimCamera(server, WATCH_X, FLAT_FEET, WATCH_Z, FARTHEST.getX() + 0.5, FLAT_FEET + 1.2, FARTHEST.getZ() + 1);
        server.runOnServer(minecraft -> registrar(minecraft).getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed[0]));
        var post = Vec3.atBottomCenterOf(FARTHEST.south().below());
        waitFor(context, server, KEEP_WALK_TICKS, "The Registrar should go to stand before the drawer it keeps",
                minecraft -> Math.hypot(registrar(minecraft).getX() - post.x, registrar(minecraft).getZ() - post.z) < KEPT_SLACK);
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(Math.hypot(registrar(minecraft).getX() - post.x, registrar(minecraft).getZ() - post.z) < RegistrarStamp.POST + 0.5,
                "The Registrar should stay by the drawer it keeps, stands at " + registrar(minecraft).position()));
        context.takeScreenshot("registrar-keeps-drawer");

        // Pulling the drawer gives the sword back, and the Registrar no longer keeps it
        server.runCommand("gamemode creative @a");
        // Its body stands between the player and the drawer it keeps: it is set aside, so the click reaches the drawer
        server.runOnServer(minecraft ->
        {
            var registrar = registrar(minecraft);
            registrar.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            registrar.teleportTo(FARTHEST.getX() + 5.5, FLAT_FEET, 0.5);
        });
        pullDrawer(context, server, FARTHEST);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getInventory().contains(stack -> stack.is(Items.DIAMOND_SWORD)), "Pulling the drawer should give the sword back");
            expect(!drawer(minecraft, FARTHEST).isFull() && contents(minecraft.overworld(), FARTHEST) == CatalogueDrawerBlock.Contents.EMPTY, "The pulled drawer should stand empty and dark");
        });
        waitFor(context, server, 5, "The Registrar should no longer keep a drawer pulled empty", minecraft -> registrar(minecraft).kept() == null);
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
    }

    /** With every drawer full its stamp only hurts; and it never files what a player in creative holds. */
    private static void checkFull(ClientGameTestContext context, TestServerContext server)
    {
        var filed = new net.minecraft.world.item.Item[] { Items.BOOK, Items.MAP, Items.CLOCK };
        server.runOnServer(minecraft ->
        {
            for (int index = 0; index < FILING_DRAWERS.length; index++)
                drawer(minecraft, FILING_DRAWERS[index]).file(new ItemStack(filed[index]));
        });
        waitForClient(context, 10, "The client should see every label lit",
                minecraft -> java.util.Arrays.stream(FILING_DRAWERS).allMatch(pos -> contents(minecraft.level, pos) == CatalogueDrawerBlock.Contents.FILLED));
        aimFrom(context, server, 0.5, FLAT_FEET + 0.5, 0.5, 0.5, FLAT_FEET + 1.5, FILING_WALL_Z + 0.5, 3);
        context.takeScreenshot("catalogue-drawers-filled");
        aimFrom(context, server, FILING_DRAWERS[1].getX() + 1.6, FLAT_FEET + 0.6, FILING_WALL_Z + 1.9, FILING_DRAWERS[1].getX() + 0.5, FLAT_FEET + 1.6,
                FILING_WALL_Z + 1, 3);
        context.takeScreenshot("catalogue-drawer-label-close");

        // Stamped with every drawer full, the player is only hurt
        double[] at = server.computeOnServer(minecraft -> new double[] { registrar(minecraft).getX(), registrar(minecraft).getZ() });
        server.runCommand("gamemode survival @a");
        aimCamera(server, at[0] + 2, FLAT_FEET, at[1], at[0], FLAT_FEET + 2, at[1]);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS)));
        waitFor(context, server, 40, "The Registrar should take the player as its foe", minecraft -> registrar(minecraft).getTarget() != null);
        server.runCommand("execute as @a run voidheart daedalus warden strike");
        waitFor(context, server, 20, "The Registrar should open its ledger", minecraft -> registrar(minecraft).stampTicks() > 0);
        // Whatever its fist did before, the stamp alone is weighed from here
        server.runOnServer(GameTestKit::heal);
        float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        waitFor(context, server, RegistrarStamp.TELL_TICKS + 5, "The stamp should come down", minecraft -> registrar(minecraft).stampTicks() > RegistrarStamp.TELL_TICKS);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() < health, "With every drawer full the stamp should still hurt, health " + player.getHealth() + " of " + health);
            expect(player.getMainHandItem().is(Items.COMPASS), "With every drawer full nothing should be filed, holds " + player.getMainHandItem());
            for (int index = 0; index < FILING_DRAWERS.length; index++)
                expect(drawer(minecraft, FILING_DRAWERS[index]).held().is(filed[index]), "A full drawer should keep what it holds: " + FILING_DRAWERS[index]);
        });

        // A player in creative is never taken as a foe, stamped or filed from: a fresh Registrar, with no stamp behind it to wait out and an empty drawer to
        // file into, leaves them be, and stamps them from the same place once they are in survival
        server.runOnServer(minecraft ->
        {
            // Taken away, not killed, so no drawer springs open
            registrar(minecraft).discard();
            drawer(minecraft, FILING_DRAWERS[1]).takeOut();
        });
        server.runCommand("gamemode creative @a");
        aimCamera(server, STAMPED_X, FLAT_FEET, 0.5, REGISTRAR_X, FLAT_FEET + 2, 0.5);
        server.runOnServer(minecraft ->
        {
            var registrar = spawn(minecraft, VoidHeartEntities.REGISTRAR, REGISTRAR_X, FLAT_FEET, 0.5);
            registrar.setPersistenceRequired();
            registrar.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        });
        for (int tick = 0; tick < CREATIVE_WATCH_TICKS; tick++)
        {
            context.waitTicks(1);
            server.runOnServer(minecraft ->
            {
                var registrar = registrar(minecraft);
                expect(registrar.getTarget() == null, "The Registrar should not take a player in creative as its foe");
                expect(registrar.stampTicks() == 0, "The Registrar should not stamp at a player in creative");
                expect(player(minecraft).getMainHandItem().is(Items.COMPASS) && !drawer(minecraft, FILING_DRAWERS[1]).isFull(),
                        "Nothing should be filed from a player in creative");
            });
        }
        server.runCommand("gamemode survival @a");
        waitFor(context, server, CREATIVE_WATCH_TICKS + RegistrarStamp.TELL_TICKS, "In survival, the same player should be stamped and filed from",
                minecraft -> drawer(minecraft, FILING_DRAWERS[1]).isFull());
        server.runOnServer(minecraft ->
        {
            expect(drawer(minecraft, FILING_DRAWERS[1]).held().is(Items.COMPASS), "The compass should be filed, the drawer holds " + drawer(minecraft, FILING_DRAWERS[1]).held());
            expect(player(minecraft).getMainHandItem().isEmpty(), "The player's hand should be empty, holds " + player(minecraft).getMainHandItem());
            drawer(minecraft, FILING_DRAWERS[1]).takeOut();
            drawer(minecraft, FILING_DRAWERS[1]).file(new ItemStack(Items.MAP));
        });
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }

    /**
     * At its fall every drawer springs open, still holding what it held: pulled, it gives that back; open, it can be mined, and broken with silk touch
     * it drops itself and what it held.
     */
    private static void checkFall(ClientGameTestContext context, TestServerContext server)
    {
        // Never struck by the player, so its fall doesn't count as theirs
        server.runCommand("kill @e[type=voidheart:registrar]");
        waitFor(context, server, 10, "Every drawer should spring open at the Registrar's fall",
                minecraft -> java.util.Arrays.stream(FILING_DRAWERS).allMatch(pos -> contents(minecraft.overworld(), pos) == CatalogueDrawerBlock.Contents.OPEN));
        waitForClient(context, 10, "The client should see every drawer open",
                minecraft -> java.util.Arrays.stream(FILING_DRAWERS).allMatch(pos -> contents(minecraft.level, pos) == CatalogueDrawerBlock.Contents.OPEN));
        server.runOnServer(minecraft ->
        {
            for (var pos : FILING_DRAWERS)
                expect(drawer(minecraft, pos).isFull(), "An opened drawer should still hold what it held: " + pos);
        });
        server.runCommand("kill @e[type=minecraft:item]");
        // An open drawer lets the light in, so the drawer pulled out of it isn't drawn black
        waitForClient(context, 20, "The client should see light inside an open drawer's block",
                minecraft -> minecraft.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, FILING_DRAWERS[1]) > 0);
        aimFrom(context, server, 0.5, FLAT_FEET + 0.5, 0.5, 0.5, FLAT_FEET + 1.5, FILING_WALL_Z + 0.5, 3);
        context.takeScreenshot("catalogue-drawers-open");
        aimFrom(context, server, FILING_DRAWERS[1].getX() + 2.2, FLAT_FEET + 1.4, FILING_WALL_Z + 1.8, FILING_DRAWERS[1].getX() + 0.5, FLAT_FEET + 1.5,
                FILING_WALL_Z + 0.4, 3);
        context.takeScreenshot("catalogue-drawer-open-close");

        // Pulled, an open drawer gives back what it held and stays open
        pullDrawer(context, server, FILING_DRAWERS[1]);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).getInventory().contains(stack -> stack.is(Items.MAP)), "Pulling an open drawer should give back what it held");
            expect(contents(minecraft.overworld(), FILING_DRAWERS[1]) == CatalogueDrawerBlock.Contents.OPEN, "A pulled open drawer should stay open");
            player(minecraft).getInventory().clearContent();
        });

        // Open, a drawer holding something can be mined, and broken with silk touch drops itself and what it held
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            expect(level.getBlockState(FARTHEST).getDestroyProgress(player, level, FARTHEST) > 0, "An open drawer should be mined, whatever it holds");
            var pickaxe = new ItemStack(Items.IRON_PICKAXE);
            pickaxe.enchant(minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
            expect(player.gameMode.destroyBlock(FARTHEST), "The player should break the open drawer");
        });
        waitFor(context, server, 20, "The broken drawer should drop itself and what it held", minecraft ->
        {
            var dropped = items(minecraft, new AABB(FARTHEST).inflate(3));
            return dropped.getOrDefault("voidheart:catalogue_drawer", 0) == 1 && dropped.getOrDefault("minecraft:book", 0) == 1;
        });
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    // ---------------------------------------------------------------------------------------------
    // The ledger
    // ---------------------------------------------------------------------------------------------

    private static void checkLedger(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + LEDGER.getX() + " " + LEDGER.getY() + " " + LEDGER.getZ() + " voidheart:registrar_ledger[facing=east]");
        context.waitTicks(3);
        aimFrom(context, server, LEDGER.getX() + 1.9, FLAT_FEET + 0.5, LEDGER.getZ() + 1.4, LEDGER.getX() + 0.5, FLAT_FEET + 0.15, LEDGER.getZ() + 0.5, 5);
        context.takeScreenshot("registrar-ledger");

        // Broken by hand, it drops itself
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            expect(player.gameMode.destroyBlock(LEDGER), "The player should break the ledger");
        });
        waitFor(context, server, 20, "The broken ledger should drop itself",
                minecraft -> items(minecraft, new AABB(LEDGER).inflate(3)).getOrDefault("voidheart:registrar_ledger", 0) == 1);
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("gamemode creative @a");

        // In the hand and the inventory
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.REGISTRAR_LEDGER)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(VoidHeartBlocks.REGISTRAR_LEDGER.asItem()), 40);
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("registrar-ledger-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("registrar-ledger-inventory");
        context.setScreen(() -> null);
        hideGui(context, true);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }
}
