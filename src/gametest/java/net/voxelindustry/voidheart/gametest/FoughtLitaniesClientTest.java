package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.rune.*;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Blessing;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BlessingRules;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The fourteen litanies a fight teaches. Slaying an Aurochs teaches its blueprint, and its research the litany; then each is cast from a staff by a survival
 * player at husks, and what it leaves in the world is checked and captured: the glaze sliding what stands on it, the ridge rising and crumbling, the fan's
 * shards leaving the pack, the swing carrying its caster under the chain and striking at the bottom, the lift, the sprouts, the ram, the rooting holding
 * until its caster steps off, the budded bell, the bite devouring a weakened husk and only biting a whole one, the count bringing its stroke down, and the
 * worm's gulp swallowing a pig to spit it out far off and only biting an iron golem, and the Apostle's Court, taught by slaying an Apostle, throwing out
 * three doubles that turn a husk hunting their caster, one puffing apart when struck and the rest when their time runs out, and the
 * Nuncio's Blessing, taught by slaying a Nuncio, having a cow get up as two that go for a husk.
 */
public class FoughtLitaniesClientTest implements FabricClientGameTest
{
    private static final int    Y      = FLAT_FEET;
    private static final double HEALTH = 500;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runOnServer(minecraft -> knowledge(minecraft).attune(4));
            hideGui(context, true);

            teaching(context, server);
            rimeGlaze(context, server);
            ingrownRidge(context, server);
            peacockFan(context, server);
            pendulumSwing(context, server);
            lammergeierLift(context, server);
            capSprouts(context, server);
            stokerRam(context, server);
            treantRooting(context, server);
            colonyBell(context, server);
            devouringBite(context, server);
            tallymansCount(context, server);
            wormsGulp(context, server);
            apostlesCourt(context, server);
            nunciosBlessing(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
        }
    }

    // The scenes

    private static void teaching(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runOnServer(minecraft ->
        {
            var aurochs = spawn(minecraft, VoidHeartEntities.AUROCHS, 0.5, Y, 6.5);
            var level = minecraft.overworld();
            aurochs.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 1);
            aurochs.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 100_000);
        });
        waitFor(context, server, 20, "Expected slaying an Aurochs to teach Rime Glaze's blueprint",
                minecraft -> knowledge(minecraft).knowsBlueprint(FoughtLitanies.RIME_GLAZE));
        server.runOnServer(minecraft -> knowledge(minecraft).grant(FoughtLitanies.RIME_GLAZE));
        waitForClient(context, 30, "Expected Rime Glaze's research to teach the litany", minecraft -> Litanies.knows(minecraft.player, FoughtLitanies.RIME_GLAZE));
        for (var litany : FoughtLitanies.ALL)
            server.runCommand("execute as @p run voidheart rune litany learn " + litany);
        context.waitTicks(10);
    }

    private static void rimeGlaze(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var on = husk(server, 0.5, Y, 4.5, true);
        var off = husk(server, 8.5, Y, -6.5, true);
        cast(context, server, RimeGlazeLitany.ARRANGEMENT, Glyph.STILLNESS, 0.5, Y, 6.5);
        expect(count(server, VoidHeartEntities.RIME_GLAZE) == 1, "Expected Rime Glaze to lay its sheet");
        expect(server.computeOnServer(minecraft -> RimeGlaze.glazed(minecraft.overworld(), new BlockPos(0, Y - 1, 4))),
                "Expected the floor four blocks ahead glazed");
        expect(!server.computeOnServer(minecraft -> RimeGlaze.glazed(minecraft.overworld(), new BlockPos(0, Y - 1, -3))),
                "Expected the floor behind the caster bare");
        // The same shove slides a husk on the glaze further than one on grass
        server.runOnServer(minecraft ->
        {
            for (var id : List.of(on, off))
            {
                var husk = minecraft.overworld().getEntity(id);
                husk.setDeltaMovement(0.6, 0, 0);
                husk.needsSync = true;
            }
        });
        context.waitTicks(20);
        double slid = server.computeOnServer(minecraft -> minecraft.overworld().getEntity(on).getX() - 0.5);
        double held = server.computeOnServer(minecraft -> minecraft.overworld().getEntity(off).getX() - 8.5);
        expect(slid > held * 1.5, "Expected a husk on the glaze to slide further than one on grass, slid " + slid + " against " + held);
        aimCamera(server, 0.5, Y + 2.5, -2.5, 0.5, Y, 5.5);
        context.waitTicks(3);
        context.takeScreenshot("fought-litany-rime-glaze");
        waitFor(context, server, RimeGlaze.HOLDS + RimeGlaze.CRACKS + 20, "Expected the glaze gone once it cracked",
                minecraft -> count(minecraft, VoidHeartEntities.RIME_GLAZE) == 0);
    }

    private static void ingrownRidge(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        cast(context, server, IngrownRidgeLitany.ARRANGEMENT, Glyph.SUFFERING, 0.5, Y, 9.5);
        waitFor(context, server, 40, "Expected the ridge to rise", minecraft -> ridge(minecraft) > 0);
        aimCamera(server, 2.5, Y + 1.5, -1.5, 0.5, Y + 1, 6.5);
        context.waitTicks(12);
        context.takeScreenshot("fought-litany-ingrown-ridge");
        waitFor(context, server, 400, "Expected the ridge to crumble away", minecraft -> ridge(minecraft) == 0);
    }

    private static void peacockFan(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var target = husk(server, 0.5, Y, 7.5, false);
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.setItem(3, CrystalBundles.withHabit(new ItemStack(VoidHeartItems.AZURIUM_SHARD, 4), CrystalHabit.SEARING));
            inventory.setItem(4, new ItemStack(VoidHeartItems.RUBRUM_SHARD, 5));
        });
        cast(context, server, PeacockFanLitany.ARRANGEMENT, Glyph.CONTRAVOID, 0.5, Y + 1, 7.5, false);
        context.waitTicks(1);
        context.takeScreenshot("fought-litany-peacock-fan");
        context.waitTicks(4);
        context.takeScreenshot("fought-litany-peacock-fan-spread");
        context.waitTicks(11);
        int left = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.AZURIUM_SHARD)
                + player(minecraft).getInventory().countItem(VoidHeartItems.RUBRUM_SHARD));
        expect(left == 2, "Expected seven of nine shards thrown, " + left + " left");
        expect(health(server, target) < HEALTH, "Expected the fan's shards to strike the husk");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(target).getRemainingFireTicks() > 0), "Expected a Searing shard to set it alight");
    }

    private static void pendulumSwing(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        reachVoid(server);
        // A ceiling over a trench, the husk in the trench where the swing bottoms out
        server.runCommand("fill -4 " + (Y + 6) + " -2 4 " + (Y + 6) + " 16 stone");
        server.runCommand("fill -2 " + (Y - 3) + " 2 2 " + (Y - 1) + " 13 air");
        var target = husk(server, 0.5, Y - 3, 6.5, false);
        cast(context, server, PendulumSwingLitany.ARRANGEMENT, Glyph.VOID, 0.5, Y + 6, 6.5, false);
        var said = overlay(context);
        waitFor(context, server, 5, () -> "Expected the chain to bind, the staff said '" + said + "', resting "
                + server.computeOnServer(minecraft -> RuneStaffItem.resting(player(minecraft).getMainHandItem(), minecraft.overworld())),
                minecraft -> count(minecraft, VoidHeartEntities.SWING_CHAIN) == 1);
        context.waitTicks(6);
        context.takeScreenshot("fought-litany-pendulum-swing");
        waitFor(context, server, SwingChain.LASTS + 10, "Expected the chain to let go", minecraft -> count(minecraft, VoidHeartEntities.SWING_CHAIN) == 0);
        double z = server.computeOnServer(minecraft -> player(minecraft).getZ());
        expect(z > 5, "Expected the swing to carry its caster past where it bound, reached z " + z);
        expect(health(server, target) < HEALTH, "Expected the swing to strike the husk at the bottom of the arc");

        // Used again mid-swing, the chain lets go at once
        reset(context, server);
        reachVoid(server);
        server.runCommand("fill -4 " + (Y + 6) + " -2 4 " + (Y + 6) + " 16 stone");
        cast(context, server, PendulumSwingLitany.ARRANGEMENT, Glyph.VOID, 0.5, Y + 6, 6.5, false);
        waitFor(context, server, 5, "Expected the chain to bind again", minecraft -> count(minecraft, VoidHeartEntities.SWING_CHAIN) == 1);
        context.waitTicks(SwingChain.HOLDS_FIRM);
        rightClick(context);
        waitFor(context, server, 5, "Expected using the staff again to let go", minecraft -> count(minecraft, VoidHeartEntities.SWING_CHAIN) == 0);
    }

    private static void lammergeierLift(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        reachVoid(server);
        var target = husk(server, 0.5, Y, 6.5, true);
        cast(context, server, LammergeierLiftLitany.ARRANGEMENT, Glyph.VOID, 0.5, Y + 1, 6.5, false);
        context.waitTicks(LammergeierLiftLitany.HAULS - 2);
        double y = server.computeOnServer(minecraft -> minecraft.overworld().getEntity(target).getY());
        expect(y > Y + 5, "Expected the husk hauled up, at " + (y - Y) + " over the floor");
        aimCamera(server, 0.5, Y, 0.5, 0.5, y, 6.5);
        context.waitTicks(1);
        context.takeScreenshot("fought-litany-lammergeier-lift");
        waitFor(context, server, 80, "Expected the husk to fall back", minecraft -> minecraft.overworld().getEntity(target).onGround());
        expect(health(server, target) < HEALTH, "Expected the talons and the fall to hurt it");
    }

    private static void capSprouts(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var target = husk(server, 0.5, Y, 6.5, false);
        cast(context, server, CapSproutsLitany.ARRANGEMENT, Glyph.FIERY, 0.5, Y, 6.5);
        waitFor(context, server, 60, "Expected sprouts to take root", minecraft -> count(minecraft, VoidHeartEntities.CAP_SPROUT) >= 3);
        context.takeScreenshot("fought-litany-cap-sprouts");
        waitFor(context, server, 160, "Expected the sprouts to burst on the husk", minecraft -> healthIn(minecraft, target) < HEALTH);
    }

    private static void stokerRam(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var target = husk(server, 0.5, Y, 4.5, true);
        cast(context, server, StokerRamLitany.ARRANGEMENT, Glyph.FIERY, 0.5, Y + 1, 8.5, false);
        context.waitTicks(StokerRamLitany.BRACES);
        context.takeScreenshot("fought-litany-stoker-ram");
        context.waitTicks(StokerRamLitany.CHARGES + 6);
        double z = server.computeOnServer(minecraft -> player(minecraft).getZ());
        expect(z > 2.5, "Expected the ram to carry its caster forward, reached z " + z);
        expect(health(server, target) < HEALTH, "Expected the ram to strike the husk");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(target).getRemainingFireTicks() > 0), "Expected the ram to set it alight");
    }

    private static void treantRooting(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var target = husk(server, 0.5, Y, 2.5, true);
        cast(context, server, TreantRootingLitany.ARRANGEMENT, Glyph.OFFERING, 0.5, Y, 2.5);
        waitFor(context, server, 5, "Expected roots spread under the caster", minecraft -> count(minecraft, VoidHeartEntities.ROOT_SPREAD) == 1);
        expect(server.computeOnServer(minecraft -> player(minecraft).getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1),
                "Expected the rooted caster not to be knocked back");
        waitFor(context, server, TreantRootingLitany.SNARE_EVERY + 5, "Expected the roots to snare the husk",
                minecraft -> ((Husk) minecraft.overworld().getEntity(target)).hasEffect(RuneContent.PINNED));
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y, 1.2);
        context.waitTicks(3);
        context.takeScreenshot("fought-litany-treant-rooting");
        expect(TreantRootingLitany.rooted(server.computeOnServer(GameTestKit::player)), "Expected the caster still rooted standing still");
        tp(server, 3.5, Y, 0.5);
        waitFor(context, server, RootSpread.WITHERS + 5, "Expected stepping off to end the rooting",
                minecraft -> count(minecraft, VoidHeartEntities.ROOT_SPREAD) == 0 && player(minecraft).getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1);
    }

    private static void colonyBell(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        // The husk may land blows while it fights; the caster shrugs them off
        server.runCommand("effect give @a resistance 30 4 true");
        // A husk that walks up to fight, which the bell steers over
        var target = husk(server, 0.5, Y, 7.5, false);
        server.runOnServer(minecraft -> ((Husk) minecraft.overworld().getEntity(target)).setNoAi(false));
        cast(context, server, ColonyBellLitany.ARRANGEMENT, Glyph.SUFFERING, 0.5, Y + 2, 4.5, false);
        waitFor(context, server, 5, "Expected a bell to bud", minecraft -> count(minecraft, VoidHeartEntities.BUDDED_BELL) == 1);
        context.waitTicks(20);
        context.takeScreenshot("fought-litany-colony-bell");
        waitFor(context, server, 200, "Expected the bell to sting the husk", minecraft -> healthIn(minecraft, target) < HEALTH);
    }

    private static void devouringBite(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var weak = husk(server, 0.5, Y, 3.0, false);
        server.runOnServer(minecraft -> ((Husk) minecraft.overworld().getEntity(weak)).setHealth((float) (HEALTH * 0.1)));
        cast(context, server, DevouringBiteLitany.ARRANGEMENT, Glyph.HUNGER, 0.5, Y + 1, 3.0, false);
        waitFor(context, server, 5, "Expected the maw to rise", minecraft -> count(minecraft, VoidHeartEntities.DEVOURING_MAW) == 1);
        context.waitTicks(DevouringMaw.GAPE);
        context.takeScreenshot("fought-litany-devouring-bite-gape");
        waitFor(context, server, DevouringMaw.CLOSES + 4, "Expected the weakened husk devoured",
                minecraft -> minecraft.overworld().getEntity(weak) == null);
        context.takeScreenshot("fought-litany-devouring-bite-shut");

        reset(context, server);
        var whole = husk(server, 0.5, Y, 3.0, false);
        cast(context, server, DevouringBiteLitany.ARRANGEMENT, Glyph.HUNGER, 0.5, Y + 1, 3.0, false);
        waitFor(context, server, DevouringMaw.CLOSES + 6, "Expected a whole husk only bitten", minecraft -> healthIn(minecraft, whole) < HEALTH);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(whole) != null), "Expected a whole husk left alive");
    }

    private static void tallymansCount(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var target = husk(server, 0.5, Y, 6.5, false);
        cast(context, server, TallymansCountLitany.ARRANGEMENT, Glyph.STILLNESS, 0.5, Y + 1, 6.5, false);
        waitFor(context, server, 5, "Expected a count over the husk", minecraft ->
                !minecraft.overworld().getEntities(VoidHeartEntities.TALLY_MARK, mark -> mark.countsDown(minecraft.overworld().getEntity(target))).isEmpty());
        context.waitTicks(10);
        context.takeScreenshot("fought-litany-tallymans-count");
        context.waitTicks(TallyMark.LITANY_STROKE_TICKS * 3);
        context.takeScreenshot("fought-litany-tallymans-count-late");
        waitFor(context, server, TallyMark.LITANY_STROKE_TICKS * 6 + 60, "Expected the stroke to come down on the husk", minecraft -> healthIn(minecraft, target) < HEALTH);
    }

    private static void wormsGulp(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        int pig = server.computeOnServer(minecraft ->
        {
            var spawned = spawn(minecraft, EntityTypes.PIG, 0.5, Y, 6.5);
            spawned.setNoAi(true);
            spawned.setPersistenceRequired();
            return spawned.getId();
        });
        cast(context, server, WormsGulpLitany.ARRANGEMENT, Glyph.HUNGER, 0.5, Y + 0.5, 6.5, false);
        waitFor(context, server, 5, "Expected the maw to rise round the pig", minecraft -> count(minecraft, VoidHeartEntities.DEVOURING_MAW) == 1);
        context.waitTicks(DevouringMaw.GAPE);
        context.takeScreenshot("fought-litany-worms-gulp-gape");
        waitFor(context, server, DevouringMaw.CLOSES + 4, "Expected the pig swallowed, held far off", minecraft ->
                minecraft.overworld().getEntity(pig) instanceof net.minecraft.world.entity.LivingEntity held && WormsGulpLitany.isHeld(held) && held.isInvisible()
                && held.position().distanceTo(new net.minecraft.world.phys.Vec3(0.5, Y, 6.5)) > WormsGulpLitany.SPIT_NEAR - 2);
        waitFor(context, server, WormsGulpLitany.HOLD_TICKS + 20, "Expected the pig spat out as it was", minecraft ->
                minecraft.overworld().getEntity(pig) instanceof net.minecraft.world.entity.Mob spat && !WormsGulpLitany.isHeld(spat) && !spat.isInvisible()
                && spat.isNoAi() && !spat.isInvulnerable() && spat.getHealth() == spat.getMaxHealth());

        reset(context, server);
        int golem = server.computeOnServer(minecraft ->
        {
            var spawned = spawn(minecraft, EntityTypes.IRON_GOLEM, 0.5, Y, 6.5);
            spawned.setNoAi(true);
            spawned.setPersistenceRequired();
            return spawned.getId();
        });
        cast(context, server, WormsGulpLitany.ARRANGEMENT, Glyph.HUNGER, 0.5, Y + 1, 6.5, false);
        waitFor(context, server, DevouringMaw.CLOSES + 6, "Expected the iron golem only bitten", minecraft ->
                minecraft.overworld().getEntity(golem) instanceof net.minecraft.world.entity.LivingEntity bitten && bitten.getHealth() < bitten.getMaxHealth()
                && !WormsGulpLitany.isHeld(bitten));
    }

    private static void apostlesCourt(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runOnServer(minecraft ->
        {
            var apostle = spawn(minecraft, VoidHeartEntities.APOSTLE, 0.5, Y, 8.5);
            apostle.setNoAi(true);
            var level = minecraft.overworld();
            apostle.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 1);
            apostle.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 100_000);
        });
        waitFor(context, server, 20, "Expected slaying an Apostle to teach the Apostle's Court's blueprint",
                minecraft -> knowledge(minecraft).knowsBlueprint(FoughtLitanies.APOSTLES_COURT));

        reset(context, server);
        server.runCommand("effect give @a resistance 30 4 true");
        // A husk that hunts the caster from where it stands, never reaching anyone
        var hunter = husk(server, 0.5, Y, 12.5, true);
        server.runOnServer(minecraft -> ((Husk) minecraft.overworld().getEntity(hunter)).setTarget(player(minecraft)));
        cast(context, server, ApostlesCourtLitany.ARRANGEMENT, Glyph.OFFERING, 0.5, Y, 6.5);
        waitFor(context, server, 5, "Expected three doubles thrown out", minecraft -> count(minecraft, VoidHeartEntities.COURT_DOUBLE) == 3);
        waitForClient(context, 20, "Expected the client to draw the doubles",
                minecraft -> minecraft.level.getEntities(VoidHeartEntities.COURT_DOUBLE, minecraft.player.getBoundingBox().inflate(20), d -> true).size() == 3);
        context.waitTicks(30);
        context.takeScreenshot("fought-litany-apostles-court");
        waitFor(context, server, CourtDouble.DRAWS_EVERY * 2, "Expected a double to draw the husk's aim from its caster",
                minecraft -> ((Husk) minecraft.overworld().getEntity(hunter)).getTarget() instanceof CourtDouble);

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var middle = level.getEntities(VoidHeartEntities.COURT_DOUBLE, Entity::isAlive).stream()
                    .min(java.util.Comparator.comparingDouble(d -> Math.abs(d.getX() - 0.5))).orElseThrow();
            middle.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 1);
        });
        expect(count(server, VoidHeartEntities.COURT_DOUBLE) == 2, "Expected a struck double to puff apart");
        context.waitTicks(3);
        context.takeScreenshot("fought-litany-apostles-court-puff");
        waitFor(context, server, CourtDouble.LASTS, "Expected the rest to fall apart once their time runs out",
                minecraft -> count(minecraft, VoidHeartEntities.COURT_DOUBLE) == 0);
        context.waitTicks(CourtDouble.DRAWS_EVERY * 2);
        expect(server.computeOnServer(minecraft -> !(((Husk) minecraft.overworld().getEntity(hunter)).getTarget() instanceof CourtDouble)),
                "Expected the husk left hunting no double");
    }

    private static void nunciosBlessing(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runOnServer(minecraft ->
        {
            var nuncio = spawn(minecraft, VoidHeartEntities.NUNCIO, 0.5, Y, 8.5);
            var level = minecraft.overworld();
            nuncio.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 1);
            nuncio.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
        });
        waitFor(context, server, 200, "Expected slaying a Nuncio to teach its Blessing's blueprint",
                minecraft -> knowledge(minecraft).knowsBlueprint(FoughtLitanies.NUNCIOS_BLESSING));

        reset(context, server);
        cast(context, server, NuncioBlessingLitany.ARRANGEMENT, Glyph.OFFERING, 0.5, Y, 6.5);
        expect(server.computeOnServer(minecraft -> RuneHolders.charge(minecraft.getPlayerList().getPlayers().getFirst().getMainHandItem())) == RuneBalance.STAFF_CHARGE,
                "Expected a blessing of nobody to cost nothing");
        var husk = husk(server, 4.5, Y, 6.5, false);
        int cow = server.computeOnServer(minecraft ->
        {
            var it = spawn(minecraft, EntityTypes.COW, 0.5, Y, 6.5);
            it.setNoAi(true);
            return it.getId();
        });
        cast(context, server, NuncioBlessingLitany.ARRANGEMENT, Glyph.OFFERING, 0.5, Y + 0.8, 6.5, false);
        waitFor(context, server, 5, "Expected the cow blessed", minecraft -> minecraft.overworld().getEntity(cow).hasAttached(Blessing.LAID));
        context.waitTicks(30);
        context.takeScreenshot("fought-litany-nuncios-blessing");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            minecraft.overworld().getEntity(cow).hurtServer(level, level.damageSources().generic(), 1000);
        });
        waitFor(context, server, 30, "Expected two to get up", minecraft -> minecraft.overworld().getEntities(EntityTypes.COW, Blessing::lent).size() == 2);
        waitFor(context, server, 120, "Expected them to go for the husk", minecraft ->
                ((Husk) minecraft.overworld().getEntity(husk)).getHealth() < HEALTH);
        context.takeScreenshot("fought-litany-nuncios-blessing-twins");
        waitFor(context, server, BlessingRules.LASTS + 10, "Expected them to crumble once their time runs out", minecraft -> count(minecraft, EntityTypes.COW) == 0);
    }

    // Helpers

    private static void reset(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        clearArea(server, 0);
        server.runCommand("fill -20 " + (Y - 3) + " -20 20 " + (Y - 2) + " 20 dirt");
        server.runCommand("effect clear @a");
        server.runOnServer(GameTestKit::heal);
        tp(server, 0.5, Y, 0.5);
        // Long enough for the last scene's particles to clear from the shots
        context.waitTicks(30);
    }

    /** Void runes only answer where the void reaches: a creative well beside the caster brings it. */
    private static void reachVoid(TestServerContext server)
    {
        server.runCommand("setblock -3 " + Y + " 0 voidheart:creative_void_well");
    }

    /** A husk with plenty of health, standing still: kept able to move, with no speed of its own, or without AI. */
    private static int husk(TestServerContext server, double x, double y, double z, boolean movable)
    {
        return server.computeOnServer(minecraft ->
        {
            var husk = spawn(minecraft, EntityTypes.HUSK, x, y, z);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
            husk.setHealth((float) HEALTH);
            husk.setPersistenceRequired();
            if (movable)
                husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            else
                husk.setNoAi(true);
            return husk.getId();
        });
    }

    private static void cast(ClientGameTestContext context, TestServerContext server, Rune rune, Glyph element, double x, double y, double z)
    {
        cast(context, server, rune, element, x, y, z, true);
    }

    /**
     * Gives the player a charged staff of the arrangement, aims from the start at a point, on the floor or at eye height, and holds use through the windup.
     */
    private static void cast(ClientGameTestContext context, TestServerContext server, Rune rune, Glyph element, double x, double y, double z, boolean floor)
    {
        server.runOnServer(minecraft ->
        {
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, rune);
            if (RuneHolders.holdsCharge(element))
                RuneHolders.setCharge(staff, element, RuneBalance.STAFF_CHARGE);
            var player = player(minecraft);
            player.getInventory().setItem(0, staff);
            player.getInventory().setSelectedSlot(0);
        });
        aimCamera(server, 0.5, Y, 0.5, x, floor ? y + 0.05 : y, z);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP + 2);
        context.getInput().releaseKey(options -> options.keyUse);
    }

    private static int count(TestServerContext server, EntityType<?> type)
    {
        return server.computeOnServer(minecraft -> count(minecraft, type));
    }

    private static int count(MinecraftServer minecraft, EntityType<?> type)
    {
        return minecraft.overworld().getEntities(type, Entity::isAlive).size();
    }

    private static int ridge(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        int ridge = 0;
        for (var pos : BlockPos.betweenClosed(-4, Y - 2, -2, 4, Y + 4, 20))
            if (level.getBlockState(pos).is(VoidHeartBlocks.INGROWN_RIDGE))
                ridge++;
        return ridge;
    }

    private static double health(TestServerContext server, int id)
    {
        return server.computeOnServer(minecraft -> healthIn(minecraft, id));
    }

    private static double healthIn(MinecraftServer minecraft, int id)
    {
        var entity = minecraft.overworld().getEntity(id);
        return entity instanceof Husk husk ? husk.getHealth() : -1;
    }
}
