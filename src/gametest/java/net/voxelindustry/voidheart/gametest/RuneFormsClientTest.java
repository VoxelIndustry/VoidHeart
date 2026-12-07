package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneColour;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RunePayment;
import net.voxelindustry.voidheart.common.content.rune.RuneWard;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The forms, elements and tempers past Fiery and Stillness as Touch and Bolt, cast from a Rune Staff by a survival player: a Beam burns every zombie on its
 * line and stops at a wall; a Chain leaps from zombie to zombie and leaves a cow be; a Burst pins its caster too unless Clear; a Ward lays embers and is
 * quenched by a Stillness Bolt; Suffering's Touch opens a wound, Contravoid's strips effects, Void's folds only where the void reaches, and Offering's mends
 * for the caster's experience. A Stillness Touch quenches a fire it meets, a Scoured rune cleanses rather than burns, and a Wrung bolt drinks back charge.
 * Then a sword's Fiery Burst on Strike lights the foe beside the one struck. Last, a Fiery Gullet keeps what it drags in, against its own blow's knockback
 * and a creature already moving away.
 */
public class RuneFormsClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        // Shot from the player's eyes, and the camera handed back to the tests after this one however it ends
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            freezeTime(server, "midnight");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule natural_health_regeneration false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runOnServer(minecraft -> knowledge(minecraft).attune(4));
            clearArea(server, 0);

            beam(context, server);
            chain(context, server);
            burst(context, server);
            ward(context, server);
            touches(context, server);
            voidTouch(context, server);
            folded(context, server);
            offering(context, server);
            tether(context, server);
            tempers(context, server);
            stillWaits(context, server);
            commands(context, server);
            gearBurst(context, server);
            gulletHolds(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    // (a) A Fiery Beam burns every zombie on its line, and stops at a wall

    private static void beam(ClientGameTestContext context, TestServerContext server)
    {
        var near = zombie(server, 0.5, 4);
        var far = zombie(server, 0.5, 8);
        var hidden = zombie(server, 0.5, 13);
        server.runCommand("fill -2 " + Y + " 11 2 " + (Y + 3) + " 11 minecraft:stone");
        giveStaff(server, staffRune(FIERY, BEAM));
        castAt(context, server, 0.5, Y + 1.2, 8);
        context.takeScreenshot("rune-forms-beam");
        expect(burning(server, near) && burning(server, far), "A Fiery Beam should set alight both zombies on its line");
        expect(!burning(server, hidden), "A Fiery Beam should stop at the wall and leave the zombie behind it be");
        server.runCommand("fill -2 " + Y + " 11 2 " + (Y + 3) + " 11 minecraft:air");
        reset(context, server);

        // Its width never reaches round a thin wall close in front, head on or at a slant, though it reaches one hugging the caster in the open
        server.runCommand("fill -2 " + Y + " 1 3 " + (Y + 2) + " 1 minecraft:iron_bars");
        var behind = zombie(server, 0.5, 2);
        giveStaff(server, staffRune(FIERY, BEAM));
        castAt(context, server, 0.5, Y + 1.2, 2);
        expect(!burning(server, behind), "A Fiery Beam stopped by bars should spare the zombie close behind them");
        reset(context, server);
        var slanted = zombie(server, 1.6, 1.95);
        giveStaff(server, staffRune(FIERY, BEAM));
        castAt(context, server, 1.6, Y + 1.2, 1.95);
        expect(!burning(server, slanted), "A Fiery Beam meeting bars at a slant should spare the zombie behind them");
        server.runCommand("fill -2 " + Y + " 1 3 " + (Y + 2) + " 1 minecraft:air");
        reset(context, server);
        var hugging = zombie(server, 0.5, 1.3);
        giveStaff(server, staffRune(FIERY, BEAM));
        castAt(context, server, 0.5, Y + 1.2, 1.3);
        expect(burning(server, hugging), "A Fiery Beam in the open should reach a zombie hugging the caster");
        reset(context, server);
    }

    // (b) A Fiery Chain leaps from zombie to zombie, never to a cow

    private static void chain(ClientGameTestContext context, TestServerContext server)
    {
        var first = zombie(server, 0.5, 5);
        var second = zombie(server, 2.5, 7);
        var third = zombie(server, 4.5, 9);
        var cow = server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, EntityTypes.COW, -1.5, Y, 6);
            mob.setNoAi(true);
            return mob.getUUID();
        });
        giveStaff(server, staffRune(FIERY, CHAIN));
        castAt(context, server, 0.5, Y + 1.2, 5);
        context.takeScreenshot("rune-forms-chain");
        expect(burning(server, first) && burning(server, second) && burning(server, third), "A Fiery Chain should leap through all three zombies");
        expect(!burning(server, cow), "A Fiery Chain should not leap onto a cow");
        reset(context, server);
    }

    // (c) A Stillness Burst pins all around, its caster too, unless it is Clear

    private static void burst(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 3);
        giveStaff(server, staffRune(STILLNESS, BURST));
        castAt(context, server, 0.5, Y + 1.2, 3);
        context.takeScreenshot("rune-forms-burst");
        expect(has(server, zombie, RuneContent.PINNED), "A Stillness Burst should pin the zombie");
        expect(server.computeOnServer(minecraft -> player(minecraft).hasEffect(RuneContent.PINNED)), "A Burst without Clear should pin its caster as well");
        server.runCommand("effect clear @a");
        reset(context, server);

        var spared = zombie(server, 0.5, 3);
        giveStaff(server, staffRune(STILLNESS, BURST, CLEAR));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(has(server, spared, RuneContent.PINNED), "A Clear Stillness Burst should still pin the zombie");
        expect(!server.computeOnServer(minecraft -> player(minecraft).hasEffect(RuneContent.PINNED)), "A Clear Burst should spare its caster");
        reset(context, server);
    }

    // (d) A Fiery Ward lays embers that light a zombie standing in them, and a Stillness Bolt flown into it quenches both

    private static void ward(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 5);
        giveStaff(server, staffRune(FIERY, WARD));
        castAt(context, server, 0.5, Y, 5);
        expect(wards(server) == 1, "A Fiery Ward should lie on the ground, found " + wards(server));
        context.waitTicks(RuneBalance.WARD_PULSE + 2);
        context.takeScreenshot("rune-forms-ward");
        expect(burning(server, zombie), "The ward's embers should light the zombie standing in them");

        server.runOnServer(minecraft -> living(minecraft, zombie).discard());
        giveStaff(server, staffRune(STILLNESS, BOLT));
        castAt(context, server, 0.5, Y + 0.5, 5);
        context.waitTicks(10);
        expect(wards(server) == 0, "A Stillness Bolt flown into a Fiery Ward should quench it");
        reset(context, server);
    }

    // (e) Suffering's Touch opens a wound, Contravoid's strips effects, and a Stillness Touch quenches the fire it meets

    private static void touches(ClientGameTestContext context, TestServerContext server)
    {
        var wounded = zombie(server, 0.5, 3);
        giveStaff(server, staffRune(SUFFERING, TOUCH));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(has(server, wounded, RuneContent.BLEEDING), "Suffering's Touch should open a bleeding wound");
        reset(context, server);

        var quickened = zombie(server, 0.5, 3);
        server.runOnServer(minecraft -> living(minecraft, quickened).addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 1)));
        giveStaff(server, staffRune(CONTRAVOID, TOUCH));
        castAt(context, server, 0.5, Y + 1.2, 3);
        var left = server.computeOnServer(minecraft -> living(minecraft, quickened).getActiveEffects().toString());
        expect(left.equals("[]"), "Contravoid's Touch should strip every effect, left " + left + ", staff charge "
                + server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem())));
        reset(context, server);

        var burning = zombie(server, 0.5, 3);
        server.runOnServer(minecraft -> living(minecraft, burning).igniteForSeconds(10));
        giveStaff(server, staffRune(STILLNESS, TOUCH));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(!burning(server, burning), "A Stillness Touch meeting fire should quench it");
        expect(!has(server, burning, RuneContent.STILLED), "Quenched, the Stillness Touch should still nothing");
        reset(context, server);
    }

    // (f) Void's Touch folds a zombie out of step, but only where the void reaches

    private static void voidTouch(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 3);
        giveStaff(server, staffRune(VOID, TOUCH));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(!has(server, zombie, RuneContent.FOLDED), "Out of the void's reach a Void rune should not answer");
        int kept = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
        expect(kept == RuneBalance.STAFF_CHARGE, "A Void rune refused should cost nothing, left " + kept);

        server.runCommand("setblock -3 " + Y + " 0 voidheart:creative_void_well");
        context.waitTicks(2);
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(has(server, zombie, RuneContent.FOLDED), "Where the void reaches, Void's Touch should fold the zombie out of step");
        server.runCommand("setblock -3 " + Y + " 0 minecraft:air");
        reset(context, server);
    }

    // (f2) Folded, a player can't loose a loaded crossbow, and a blaze that had them as its quarry lets them go and shoots nothing

    private static void folded(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("difficulty normal");
        server.runOnServer(minecraft ->
        {
            var crossbow = new ItemStack(Items.CROSSBOW);
            crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
            var player = player(minecraft);
            player.getInventory().setItem(0, crossbow);
            player.getInventory().setSelectedSlot(0);
            player.addEffect(new MobEffectInstance(RuneContent.FOLDED, 200, 0));
        });
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1.6, 8);
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
        expect(arrows(server) == 0, "A folded player should not loose a loaded crossbow");
        expect(server.computeOnServer(minecraft -> !player(minecraft).getMainHandItem().getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY).isEmpty()),
                "A folded player's crossbow should stay loaded");
        // Unfolded, the same crossbow shoots, so the refusal above was the fold's
        server.runCommand("effect clear @a");
        context.waitTicks(2);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
        expect(arrows(server) == 1, "Unfolded, the crossbow should shoot, arrows " + arrows(server));

        // A bow drawn, then folded mid-draw, looses nothing on release; unfolded, a fresh draw looses one arrow
        server.runCommand("kill @e[type=arrow]");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, new ItemStack(Items.BOW));
            player.getInventory().setItem(1, new ItemStack(Items.ARROW, 16));
            player.getInventory().setSelectedSlot(0);
        });
        context.waitTicks(2);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(12);
        expect(server.computeOnServer(minecraft -> player(minecraft).isUsingItem()), "The bow should be drawn before the fold");
        server.runOnServer(minecraft -> player(minecraft).addEffect(new MobEffectInstance(RuneContent.FOLDED, 200, 0)));
        context.waitTicks(10);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(5);
        expect(arrows(server) == 0, "A bow folded mid-draw should loose nothing, arrows " + arrows(server));
        server.runCommand("effect clear @a");
        context.waitTicks(2);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(25);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(5);
        expect(arrows(server) == 1, "Unfolded, a fresh draw should loose one arrow, arrows " + arrows(server));

        var blaze = server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, EntityTypes.BLAZE, 0.5, Y, 6.5);
            mob.setPersistenceRequired();
            mob.setTarget(player(minecraft));
            return mob.getUUID();
        });
        // Folded only once its attack is under way: a blaze glows, charged, from the start of its windup to the end of its volley
        waitFor(context, server, 120, "The blaze should start winding up its attack on the player", minecraft -> living(minecraft, blaze).isOnFire());
        float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        server.runOnServer(minecraft -> living(minecraft, blaze).addEffect(new MobEffectInstance(RuneContent.FOLDED, 200, 0)));
        for (int tick = 0; tick < 60; tick++)
        {
            context.waitTicks(1);
            server.runOnServer(minecraft ->
            {
                var folded = (Mob) living(minecraft, blaze);
                expect(folded.getTarget() == null, "A folded blaze should hold no quarry");
                int fireballs = minecraft.overworld().getEntitiesOfClass(SmallFireball.class, folded.getBoundingBox().inflate(30)).size();
                expect(fireballs == 0, "A folded blaze should shoot nothing, fireballs " + fireballs);
                var player = player(minecraft);
                expect(player.getHealth() >= health && !player.isOnFire(), "A folded blaze's quarry should take no fire, health " + player.getHealth());
            });
        }
        reset(context, server);
    }

    private static int arrows(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(AbstractArrow.class, player(minecraft).getBoundingBox().inflate(30)).size());
    }

    // (g) Offering's Touch mends for the caster's experience, gives nothing from an empty one, and draws on a skull nearby first

    private static void offering(ClientGameTestContext context, TestServerContext server)
    {
        var rune = staffRune(OFFERING, TOUCH);
        int price = RunePayment.experience(RuneBalance.castCost(rune));
        var hurt = zombie(server, 0.5, 3);
        server.runOnServer(minecraft -> living(minecraft, hurt).setHealth(100));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setExperienceLevels(0);
            player.setExperiencePoints(0);
            player.totalExperience = 0;
        });
        giveStaff(server, rune);
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(health(server, hurt) == 100, "With no experience to give, Offering's Touch should mend nothing, health " + health(server, hurt));

        server.runOnServer(minecraft -> player(minecraft).giveExperiencePoints(price + 10));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(health(server, hurt) > 100, "Offering's Touch should mend the zombie, health " + health(server, hurt));
        int left = server.computeOnServer(minecraft -> player(minecraft).totalExperience);
        expect(left == 10, "Offering's Touch should take " + price + " experience, left " + left);

        // An Experience Skull nearby gives first, and the caster keeps their own
        server.runCommand("setblock -2 " + Y + " -1 voidheart:experience_skull");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            if (minecraft.overworld().getBlockEntity(new BlockPos(-2, Y, -1)) instanceof ExperienceSkullTile skull)
                skull.setExperience(price + 5);
        });
        server.runOnServer(minecraft -> living(minecraft, hurt).setHealth(100));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(health(server, hurt) > 100, "Offering's Touch should mend from the skull, health " + health(server, hurt));
        int kept = server.computeOnServer(minecraft -> player(minecraft).totalExperience);
        expect(kept == 10, "With a skull nearby, Offering should leave the caster's experience whole, left " + kept);
        int inSkull = server.computeOnServer(minecraft -> minecraft.overworld().getBlockEntity(new BlockPos(-2, Y, -1)) instanceof ExperienceSkullTile skull
                ? skull.getExperience() : -1);
        expect(inSkull == 5, "Offering should take " + price + " experience from the skull, left in it " + inSkull);
        server.runCommand("setblock -2 " + Y + " -1 minecraft:air");
        reset(context, server);
    }

    // (g2) An Offering Beam binds a tether to the ally it reaches, mending it pulse by pulse for the caster's experience, until a wall comes between

    private static void tether(ClientGameTestContext context, TestServerContext server)
    {
        var wolf = server.computeOnServer(minecraft ->
        {
            var pet = spawn(minecraft, EntityTypes.WOLF, 0.5, Y, 4.5);
            pet.tame(player(minecraft));
            pet.setNoAi(true);
            pet.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            pet.setHealth(10);
            pet.setPersistenceRequired();
            var player = player(minecraft);
            player.setExperienceLevels(0);
            player.setExperiencePoints(0);
            player.totalExperience = 0;
            player.giveExperiencePoints(500);
            return pet.getUUID();
        });
        giveStaff(server, staffRune(OFFERING, BEAM));
        castAt(context, server, 0.5, Y + 0.5, 4.5);
        float first = health(server, wolf);
        context.waitTicks(RuneBalance.TETHER_PULSE_TICKS * 3);
        context.takeScreenshot("rune-forms-tether");
        float later = health(server, wolf);
        expect(later >= first + 2 * RuneBalance.TETHER_HEAL - 0.01F, "The tether should keep mending the wolf, " + first + " then " + later);
        int paid = server.computeOnServer(minecraft -> 500 - player(minecraft).totalExperience);
        expect(paid > RunePayment.experience(RuneBalance.castCost(staffRune(OFFERING, BEAM))),
                "The tether should keep taking the caster's experience past the cast, took " + paid);

        // A wall between them breaks it
        server.runCommand("fill -1 " + Y + " 2 1 " + (Y + 2) + " 2 stone");
        context.waitTicks(RuneBalance.TETHER_PULSE_TICKS);
        float walled = health(server, wolf);
        context.waitTicks(RuneBalance.TETHER_PULSE_TICKS * 3);
        expect(health(server, wolf) == walled, "A wall between should break the tether, health " + walled + " then " + health(server, wolf));
        server.runCommand("fill -1 " + Y + " 2 1 " + (Y + 2) + " 2 air");
        reset(context, server);
    }

    // (h) A Scoured Fiery Touch cleanses instead of burning, and a Wrung bolt drinks back charge from the harm it does

    private static void tempers(ClientGameTestContext context, TestServerContext server)
    {
        var scoured = zombie(server, 0.5, 3);
        server.runOnServer(minecraft ->
        {
            living(minecraft, scoured).igniteForSeconds(10);
            living(minecraft, scoured).addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 0));
            // The fire's own ticks through the windup would blur whether the rune did harm
            living(minecraft, scoured).addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0));
        });
        giveStaff(server, staffRune(FIERY, TOUCH, SCOURED));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(!burning(server, scoured), "A Scoured Fiery Touch should put out the fire");
        expect(!has(server, scoured, MobEffects.SLOWNESS), "A Scoured rune should take away harmful effects");
        expect(health(server, scoured) == 200, "A Scoured rune should do no harm, health " + health(server, scoured));
        reset(context, server);

        var struck = zombie(server, 0.5, 6);
        var rune = staffRune(FIERY, BOLT, WRUNG);
        giveStaff(server, rune);
        castAt(context, server, 0.5, Y + 1.2, 6);
        context.waitTicks(15);
        expect(health(server, struck) < 200, "The Wrung Fiery Bolt should strike the zombie");
        int left = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
        expect(left > RuneBalance.STAFF_CHARGE - RuneBalance.castCost(rune), "A Wrung bolt should drink back some of its cost, left " + left);
        reset(context, server);
    }

    // (h2) A Still rune gathers where it will land before it acts

    private static void stillWaits(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 3);
        giveStaff(server, staffRune(FIERY, TOUCH, STILL));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(!burning(server, zombie), "A Still Fiery Touch should not have landed yet");
        context.takeScreenshot("rune-forms-still-gathering");
        waitFor(context, server, RuneBalance.STILL_WAIT_TICKS + 10, "The Still Fiery Touch should land once it has gathered",
                minecraft -> living(minecraft, zombie).isOnFire());
        reset(context, server);
    }

    // (h3) The review commands grave a rune named by its glyphs on what is in hand, and fill its charge

    private static void commands(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, new ItemStack(RuneContent.RUNE_STAFF)));
        server.runCommand("execute as @a run voidheart rune inscribe stillness bolt searing");
        server.runCommand("execute as @a run voidheart rune charge");
        server.runOnServer(minecraft ->
        {
            var staff = player(minecraft).getMainHandItem();
            var rune = RuneHolders.rune(staff);
            expect(rune != null && rune.has(STILLNESS) && rune.has(BOLT) && rune.has(SEARING), "The staff should hold the rune named, got " + rune);
            expect(RuneHolders.charge(staff) == RuneHolders.capacity(staff), "The staff should be filled, holds " + RuneHolders.charge(staff));
        });
        reset(context, server);
    }

    // (i) A sword's Fiery Burst on Strike lights the foe beside the one struck

    private static void gearBurst(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, FIERY, BURST, STRIKE);
        server.runOnServer(minecraft ->
        {
            var sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
            sword.set(VoidHeartDataComponents.RUNE, rune);
            RuneHolders.setCharge(sword, FIERY, RuneHolders.capacity(sword));
            player(minecraft).getInventory().setItem(0, sword);
            player(minecraft).getInventory().setSelectedSlot(0);
        });
        var struck = zombie(server, 0.5, 2.5);
        var beside = zombie(server, 2.5, 3.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, 15);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.takeScreenshot("rune-forms-gear-burst");
        expect(burning(server, struck) && burning(server, beside), "A sword's Fiery Burst should light both the struck zombie and the one beside it");
        reset(context, server);
    }

    // (j) A Fiery Gullet keeps what it drags in: one zombie beyond the throat, where its blow knocks away from the caster, and one already moving out

    private static void gulletHolds(ClientGameTestContext context, TestServerContext server)
    {
        var center = new Vec3(0.5, Y + 1, 8);
        var beyond = loose(server, 0.5, 11);
        var fleeing = loose(server, 3.5, 8);
        context.waitTicks(5);
        // Let go straight at the point in the same tick the zombie is sent outward, so its motion is still all its own when the throat opens
        double[] before = server.computeOnServer(minecraft ->
        {
            double[] from = {flat(living(minecraft, beyond), center), flat(living(minecraft, fleeing), center)};
            living(minecraft, fleeing).setDeltaMovement(1.5, 0, 0);
            var player = player(minecraft);
            var act = RuneAct.of(minecraft.overworld(), RuneEffects.Cast.of(FIERY, GULLET), player, null, RuneColour.PLAIN);
            RuneCasting.release(act, new RuneCasting.Aim(player.getEyePosition(), player, null, center, player.getLookAngle()));
            return from;
        });
        context.waitTicks(20);
        double beyondAfter = server.computeOnServer(minecraft -> flat(living(minecraft, beyond), center));
        double fleeingAfter = server.computeOnServer(minecraft -> flat(living(minecraft, fleeing), center));
        expect(burning(server, beyond) && burning(server, fleeing), "A Fiery Gullet should light both zombies around its throat");
        expect(beyondAfter <= before[0], "A zombie beyond the Gullet's throat should end no farther out, from " + before[0] + " to " + beyondAfter);
        expect(fleeingAfter <= before[1], "A zombie moving away from the Gullet's throat should end no farther out, from " + before[1] + " to " + fleeingAfter);
        reset(context, server);
    }

    /**
     * A zombie that can be moved, unlike one without AI, though it never walks.
     */
    private static UUID loose(TestServerContext server, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, Y, z);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            zombie.setHealth(200);
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    private static double flat(LivingEntity living, Vec3 center)
    {
        return Math.hypot(living.getX() - center.x, living.getZ() - center.z);
    }

    // Scene

    private static Rune staffRune(Glyph... glyphs)
    {
        return GearRuneClientTest.rune(SlateSize.SUPREME, RuneCarrier.STAFF, glyphs);
    }

    private static void giveStaff(TestServerContext server, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, rune);
            var element = rune.single(net.voxelindustry.voidheart.common.content.rune.GlyphRole.ELEMENT).orElseThrow();
            if (RuneHolders.holdsCharge(element))
                RuneHolders.setCharge(staff, element, RuneBalance.STAFF_CHARGE);
            var player = player(minecraft);
            player.getInventory().setItem(0, staff);
            player.getInventory().setSelectedSlot(0);
        });
    }

    /**
     * Aims from the player's spot at a point and holds use through the staff's windup.
     */
    private static void castAt(ClientGameTestContext context, TestServerContext server, double x, double y, double z)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getMainHandItem().remove(VoidHeartDataComponents.RUNE_REST);
        });
        aimCamera(server, 0.5, Y, 0.5, x, y, z);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP + 3);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(4);
    }

    private static UUID zombie(TestServerContext server, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, Y, z);
            zombie.setNoAi(true);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            zombie.setHealth(200);
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    private static void reset(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        server.runCommand("effect clear @a");
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(5);
    }

    private static int wards(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(RuneWard.class, player(minecraft).getBoundingBox().inflate(30)).size());
    }

    private static boolean burning(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).isOnFire());
    }

    private static boolean has(TestServerContext server, UUID id, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).hasEffect(effect));
    }

    private static float health(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).getHealth());
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the creature " + id + " to be there");
        return living;
    }
}
