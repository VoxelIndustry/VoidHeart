package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.KleinStarRender;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGridKind;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.kleinstar.RadiantCover;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarLink;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.litany.FuriousSunMouthLitany;
import net.voxelindustry.voidheart.common.content.star.litany.SunMouth;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Furious Sun Mouth from the refusal of a spent star to the last of its light: cast in survival it opens before it burns, its caster only creeping, then burns
 * everything in its way but them, friend or foe, up to a wall and never past it, and leaves the wall lit for whoever stands near, its caster too; it turns
 * slowly after their gaze; a blow stops only a proud star's, letting go of the staff any; each trait changes it as it should; and the Assault Staff casts it.
 */
public class FuriousSunMouthClientTest implements FabricClientGameTest
{
    private static final int    Y      = FLAT_FEET;
    private static final double HEALTH = 1000;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    knowledge(minecraft).attune(4);
                    Stars.get(minecraft).seed(player(minecraft).getUUID());
                });
                server.runCommand("execute as @p run voidheart rune litany learn " + FuriousSunMouthLitany.ID);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                checkSpent(context, server);
                checkPour(context, server);
                checkItsLightBurnsItsCaster(context, server);
                checkCoveredLight(context, server);
                checkTurnAndCreep(context, server);
                checkSinking(context, server);
                checkStops(context, server);
                checkMakings(context, server);
                checkCannon(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    static Star star(MinecraftServer minecraft)
    {
        return Stars.get(minecraft).of(player(minecraft).getUUID());
    }

    private static double brilliance(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> star(minecraft).brilliance(Stars.now(minecraft)));
    }

    private static int charge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
    }

    static SunMouth mouth(MinecraftServer minecraft)
    {
        var mouths = minecraft.overworld().getEntities(VoidHeartEntities.SUN_MOUTH, Entity::isAlive);
        return mouths.isEmpty() ? null : mouths.getFirst();
    }

    private static boolean pours(MinecraftServer minecraft)
    {
        var mouth = mouth(minecraft);
        return mouth != null && mouth.pouring();
    }

    static boolean shut(MinecraftServer minecraft)
    {
        var mouth = mouth(minecraft);
        return mouth == null || mouth.shutting();
    }

    /** An even star, lit and whole, a staff linked to it, and nothing about. */
    static void reset(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().getEntities(VoidHeartEntities.SUN_MOUTH, mouth -> true).forEach(Entity::discard);
            RadiantCover.clear();
            var self = player(minecraft).getUUID();
            var stars = Stars.get(minecraft);
            stars.forget(self);
            stars.seed(self);
            star(minecraft).kindleTo(1, Stars.now(minecraft));
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, FuriousSunMouthLitany.ARRANGEMENT);
            RuneHolders.setCharge(staff, RuneHolders.element(staff), RuneHolders.capacity(staff));
            staff.set(VoidHeartDataComponents.STAR_LINK, new StarLink(self, "Somebody"));
            player(minecraft).getInventory().setItem(0, staff);
            player(minecraft).getInventory().setSelectedSlot(0);
        });
        clearScene(server);
        clearArea(server, 0);
        server.runCommand("fill -4 " + Y + " 1 4 " + (Y + 6) + " 31 air");
        server.runCommand("effect clear @a");
        server.runOnServer(GameTestKit::heal);
        tp(server, 0.5, Y, 0.5);
        context.waitTicks(5);
    }

    static void wall(TestServerContext server, int z)
    {
        server.runCommand("fill -4 " + Y + " " + z + " 4 " + (Y + 6) + " " + z + " deepslate");
    }

    private static int stand(TestServerContext server, EntityType<? extends Mob> type, double x, double z, double health)
    {
        return server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, type, x, Y, z);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            mob.setHealth((float) health);
            mob.setPersistenceRequired();
            mob.setNoAi(true);
            return mob.getId();
        });
    }

    private static double lost(TestServerContext server, int id)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntity(id) instanceof LivingEntity living ? (double) (living.getMaxHealth() - living.getHealth()) : -1D);
    }

    /** Holds use through the windup, looking at a point. */
    static void cast(ClientGameTestContext context, TestServerContext server, double x, double y, double z)
    {
        aimCamera(server, 0.5, Y, 0.5, x, y, z);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP + 2);
        context.getInput().releaseKey(options -> options.keyUse);
    }

    static void opens(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 10, "Expected a mouth to open", minecraft -> mouth(minecraft) != null);
    }

    static void pouring(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 80, "Expected it to pour", FuriousSunMouthClientTest::pours);
    }

    private static void checkSpent(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runOnServer(minecraft -> star(minecraft).draw(star(minecraft).brilliance(Stars.now(minecraft)) - 100, Stars.now(minecraft)));
        int before = charge(server);
        cast(context, server, 0.5, Y + 1.6, 9.5);
        context.waitTicks(4);
        expect(overlay(context).contains("no brilliance"), "Expected to be told the star is spent, not: " + overlay(context));
        expect(server.computeOnServer(minecraft -> mouth(minecraft) == null), "Expected no mouth onto a spent star");
        expect(charge(server) == before, "Expected a refused cast to cost nothing");
    }

    private static void checkPour(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        wall(server, 24);
        int foe = stand(server, EntityTypes.HUSK, 0.5, 10.5, HEALTH);
        int friend = stand(server, EntityTypes.COW, 0.5, 16.5, HEALTH);
        int behind = stand(server, EntityTypes.HUSK, 0.5, 27.5, HEALTH);
        int before = charge(server);
        cast(context, server, 0.5, Y + 1.2, 10.5);
        opens(context, server);
        expect(before - charge(server) == FuriousSunMouthLitany.COST, "Expected the staff to pay " + FuriousSunMouthLitany.COST + ", paid " + (before - charge(server)));
        double drawn = 1_000 - brilliance(server);
        expect(drawn > 155 && drawn < 168, "Expected a sixth of the star's brilliance drawn, drew " + drawn);
        context.waitTicks(28);
        context.takeScreenshot("sun-mouth-opening");
        expect(lost(server, foe) == 0, "Expected it to burn nothing before it is open");
        pouring(context, server);
        context.waitTicks(30);
        context.takeScreenshot("sun-mouth-pours");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(3);
        context.takeScreenshot("sun-mouth-behind");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(3);
        context.takeScreenshot("sun-mouth-front");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(foe) instanceof LivingEntity living && living.getRemainingFireTicks() > 0
                && living.hasEffect(VoidHeartEffects.RADIANT)), "Expected what it burns alight and Radiant");
        waitFor(context, server, 120, "Expected it to shut", FuriousSunMouthClientTest::shut);
        // Twelve burns of 45, beside what fire and Radiant take
        double lost = lost(server, foe);
        System.out.println("SUN MOUTH foe lost " + lost + ", friend " + lost(server, friend));
        expect(lost > 11 * 45 && lost < 13 * 45 + 60, "Expected about twelve burns of 45, lost " + lost);
        expect(lost(server, friend) > 11 * 45, "Expected it to burn through one to the next, friend or not, which lost " + lost(server, friend));
        expect(lost(server, behind) == 0, "Expected the wall to stop it, one behind it lost " + lost(server, behind));
        int lit = server.computeOnServer(minecraft -> RadiantCover.swept(minecraft.overworld()));
        int shown = context.computeOnClient(minecraft -> KleinStarRender.sweptFaces());
        expect(lit > 4 && lit == shown, "Expected the wall lit where it landed and drawn so, " + lit + " faces lit, " + shown + " drawn");
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() == player(minecraft).getMaxHealth()), "Expected its caster spared, far from its light");
        context.waitTicks(20);
        context.takeScreenshot("sun-mouth-cover");
        waitFor(context, server, 230, "Expected its light to go out", minecraft -> RadiantCover.swept(minecraft.overworld()) == 0);
    }

    private static void checkItsLightBurnsItsCaster(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        cast(context, server, 0.5, Y, 2.5);
        pouring(context, server);
        waitFor(context, server, 40, "Expected the light at its caster's feet to burn them too", minecraft -> player(minecraft).hasEffect(VoidHeartEffects.RADIANT));
        expect(!server.computeOnServer(FuriousSunMouthClientTest::shut), "Expected its caster burning not to stop it");
    }

    /** Poured into a wall nearer than the mouth hangs in its caster's own view, then its light covered and bared again, which puts it out for good. */
    private static void checkCoveredLight(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        // What an earlier check lit is forgotten on the server alone
        context.runOnClient(minecraft -> KleinStarRender.clear());
        wall(server, 2);
        cast(context, server, 0.5, Y + 1.6, 2);
        pouring(context, server);
        context.waitTicks(15);
        context.takeScreenshot("sun-mouth-near-wall");
        server.runOnServer(minecraft -> mouth(minecraft).discard());
        context.waitTicks(3);
        int lit = server.computeOnServer(minecraft -> RadiantCover.swept(minecraft.overworld()));
        wall(server, 1);
        context.waitTicks(3);
        server.runCommand("fill -4 " + Y + " 1 4 " + (Y + 6) + " 1 air");
        context.waitTicks(3);
        int left = server.computeOnServer(minecraft -> RadiantCover.swept(minecraft.overworld()));
        int shown = context.computeOnClient(minecraft -> KleinStarRender.sweptFaces());
        expect(lit > 4 && left < lit && left == shown, "Expected what was covered put out and drawn so, of " + lit + " faces " + left + " lit, " + shown + " drawn");
    }

    private static void checkSinking(ClientGameTestContext context, TestServerContext server)
    {
        double pace = sunk(context, server, false), creep = sunk(context, server, true);
        server.runCommand("gamemode survival @a");
        System.out.println("SUN MOUTH sank " + creep + " of " + pace);
        expect(creep > 0.05 && creep < pace * 0.4, "Expected its caster to sink slowly in flight, going " + creep + " where they sink " + pace);
    }

    private static double sunk(ClientGameTestContext context, TestServerContext server, boolean holding)
    {
        reset(context, server);
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            player(minecraft).getAbilities().flying = true;
            player(minecraft).onUpdateAbilities();
        });
        tp(server, 0.5, Y + 12, 0.5);
        context.waitTicks(5);
        if (holding)
        {
            server.runOnServer(minecraft -> FuriousSunMouthLitany.INSTANCE.cast(minecraft.overworld(), player(minecraft), InteractionHand.MAIN_HAND));
            opens(context, server);
            context.waitTicks(3);
        }
        double from = server.computeOnServer(minecraft -> player(minecraft).getY());
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(20);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
        return from - server.computeOnServer(minecraft -> player(minecraft).getY());
    }

    private static void checkTurnAndCreep(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        double pace = walked(context, server);
        reset(context, server);
        cast(context, server, 0.5, Y + 1.6, 40);
        opens(context, server);
        double creep = walked(context, server);
        expect(creep > 0.1 && creep < pace * 0.4, "Expected its caster to creep, going " + creep + " where they walk " + pace);
        pouring(context, server);
        context.waitTicks(5);
        server.runCommand("execute as @p at @s run tp @s ~ ~ ~ -90 0");
        context.waitTicks(2);
        double from = turned(server);
        context.waitTicks(20);
        double turned = turned(server) - from;
        System.out.println("SUN MOUTH turned " + turned + " degrees in a second, crept " + creep + " of " + pace);
        expect(turned > 20 && turned < 30, "Expected it to turn about 25 degrees in a second, turned " + turned);
    }

    private static double walked(ClientGameTestContext context, TestServerContext server)
    {
        double from = server.computeOnServer(minecraft -> player(minecraft).getZ());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(20);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(3);
        return server.computeOnServer(minecraft -> player(minecraft).getZ()) - from;
    }

    /** How far its beam points from south, in degrees. */
    private static double turned(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var heading = mouth(minecraft).heading(1);
            return Math.toDegrees(Math.atan2(Math.abs(heading.x), heading.z));
        });
    }

    private static void hurt(TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 1));
    }

    private static void checkStops(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        cast(context, server, 0.5, Y + 1.6, 40);
        opens(context, server);
        hurt(server);
        pouring(context, server);
        hurt(server);
        context.waitTicks(5);
        expect(!server.computeOnServer(FuriousSunMouthClientTest::shut), "Expected a star without Pride to mind no blow");
        // The other slot, as the client scrolls to it
        context.getInput().pressKey(options -> options.keyHotbarSlots[1]);
        waitFor(context, server, 10, "Expected it to shut once its caster lets go of the staff", FuriousSunMouthClientTest::shut);
        waitFor(context, server, 20, "Expected it gone", minecraft -> mouth(minecraft) == null);
        context.getInput().pressKey(options -> options.keyHotbarSlots[0]);

        reset(context, server);
        server.runOnServer(minecraft -> star(minecraft).feedSin(Sin.PRIDE, 8));
        cast(context, server, 0.5, Y + 1.6, 40);
        opens(context, server);
        context.waitTicks(10);
        expect(!server.computeOnServer(FuriousSunMouthClientTest::shut), "Expected a proud star's to open for one left alone");
        hurt(server);
        waitFor(context, server, 5, "Expected a blow to break a proud star's", FuriousSunMouthClientTest::shut);
    }

    /** One stands just aside of the beam's middle: a swollen star's takes them in, a dense one's passes them by. */
    private static void checkMakings(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        int far = stand(server, EntityTypes.HUSK, 0.5, 38.5, HEALTH);
        int aside = stand(server, EntityTypes.HUSK, 1.5, 12.5, HEALTH);
        server.runOnServer(minecraft ->
        {
            star(minecraft).setTrait(StarTrait.HEAT, -1);
            star(minecraft).setTrait(StarTrait.WEIGHT, -1);
            star(minecraft).setTrait(StarTrait.VOICE, 1);
        });
        cast(context, server, 0.5, Y + 1.2, 38.5);
        pouring(context, server);
        context.waitTicks(15);
        context.takeScreenshot("sun-mouth-cold-swollen");
        expect(lost(server, aside) >= 30, "Expected a swollen star's beam to take in one beside it, who lost " + lost(server, aside));
        expect(lost(server, far) >= 30, "Expected it to reach 38 blocks out, one there lost " + lost(server, far));
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(far) instanceof LivingEntity living && living.hasEffect(MobEffects.SLOWNESS)
                && living.hasEffect(RuneContent.BLEEDING)), "Expected a cold raging star's to slow and bleed");

        reset(context, server);
        int spared = stand(server, EntityTypes.HUSK, 1.5, 12.5, HEALTH);
        for (int row = 0; row < 3; row++)
            stand(server, EntityTypes.HUSK, 0.5, 8.5 + row * 3, 20);
        server.runOnServer(minecraft ->
        {
            star(minecraft).setTrait(StarTrait.HEAT, 1);
            star(minecraft).setTrait(StarTrait.WEIGHT, 1);
            star(minecraft).setTrait(StarTrait.VOICE, -1);
            star(minecraft).feedSin(Sin.GLUTTONY, 64);
            player(minecraft).setHealth(4);
        });
        cast(context, server, 0.5, Y + 1.2, 38.5);
        opens(context, server);
        double after = brilliance(server);
        pouring(context, server);
        context.waitTicks(15);
        context.takeScreenshot("sun-mouth-hot-dense");
        expect(lost(server, spared) == 0, "Expected a dense star's beam to pass by one beside it, who lost " + lost(server, spared));
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) >= 10, "Expected a serene star's kills to mend their caster");
        expect(brilliance(server) > after + 200, "Expected Gluttony to give brilliance back for its kills, from " + after + " to " + brilliance(server));
    }

    private static void checkCannon(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        int foe = stand(server, EntityTypes.HUSK, 0.5, 12.5, HEALTH);
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var grids = ArmorGrids.EMPTY.with(ArmorGridKind.CORE, new Placement(ArmorModule.BATTERY_CELL, 0, 0, 0))
                    .with(ArmorGridKind.LIMBS, new Placement(ArmorModule.ASSAULT_STAFF, 0, 0, 0, FuriousSunMouthLitany.ARRANGEMENT, new StarLink(self, "Somebody")));
            var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
            frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
            frame.set(RubrumContent.VOID_CHARGE, grids.stats().capacity());
            player(minecraft).getInventory().clearContent();
            ArmorWear.stepIn(player(minecraft), frame, new Vec3(0.5, Y, 0.5));
        });
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1.2, 12.5);
        server.runOnServer(minecraft -> AssaultStaff.arm(player(minecraft)));
        context.waitTicks(10);
        context.getInput().holdKey(options -> options.keyUse);
        waitFor(context, server, ArmorBalance.ASSAULT_WINDUP + 20, "Expected the cannon to open one", minecraft -> mouth(minecraft) != null);
        context.getInput().releaseKey(options -> options.keyUse);
        pouring(context, server);
        context.waitTicks(25);
        context.takeScreenshot("sun-mouth-cannon");
        expect(lost(server, foe) >= 90, "Expected the cannon's to burn as a staff's does, lost " + lost(server, foe));
        server.runOnServer(minecraft -> AssaultStaff.disarm(player(minecraft)));
        waitFor(context, server, 5, "Expected it to shut as the cannon is put down", FuriousSunMouthClientTest::shut);
    }
}
