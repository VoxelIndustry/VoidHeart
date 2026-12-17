package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.sin.GreedDebts;
import net.voxelindustry.voidheart.common.content.sin.RuneTemperament;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.sin.SinBalance;
import net.voxelindustry.voidheart.common.content.sin.SinProficiencies;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Weapon runes coloured by the sin of their blade and the devotion of the survival player wielding it: a wrath blade's Fiery Touch burns longer, and longer
 * still at low health; a sloth blade's rune refills while its wielder stands still and costs more swung on the sprint; an empty gluttony rune eats from its
 * wielder's hunger; an empty greed rune answers on credit once per wait and is repaid in weakness; a pride rune answers harder in a row and, once devoted,
 * falters after its wielder is struck; a wrath Fiery Bolt's own damage is raised once, not twice, and an answer on a foe hunting the player teaches the sin.
 * With their kindred elements, a gluttony blade's Suffering feeds its wielder, a greed blade's Contravoid hands them what it strips, and a pride blade's Void
 * folds longer.
 */
public class SinRuneClientTest implements FabricClientGameTest
{
    private static final int   Y       = FLAT_FEET;
    private static final int   CHARGED = 15;
    private static final float LOW     = 4;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                wrath(context, server);
                sloth(context, server);
                gluttony(context, server);
                greed(context, server);
                pride(context, server);
                wrathBolt(context, server);
                teaching(context, server);
                gluttonyKindred(context, server);
                greedKindred(context, server);
                prideKindred(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    // (a) Wrath: a Fiery Touch burns longer on a wrath blade, and longer still at low health

    private static void wrath(ClientGameTestContext context, TestServerContext server)
    {
        float devotion = 0.5F;
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        devote(server, Sin.WRATH, devotion);

        int plain = burnOfStrike(context, server, rune, null);
        int full = burnOfStrike(context, server, rune, Sin.WRATH);
        server.runOnServer(minecraft -> player(minecraft).setHealth(LOW));
        int low = burnOfStrike(context, server, rune, Sin.WRATH);
        server.runOnServer(GameTestKit::heal);

        expectBurn(plain, RuneBalance.FIERY_BURN_SECONDS, "a plain sword's Fiery Touch");
        float kindred = RuneTemperament.wrathKindredBurn(devotion);
        expectBurn(full, RuneBalance.FIERY_BURN_SECONDS * kindred, "a wrath blade's Fiery Touch at full health");
        expectBurn(low, RuneBalance.FIERY_BURN_SECONDS * kindred * RuneTemperament.wrathStrength(LOW, 20, devotion), "a wrath blade's Fiery Touch at low health");
        expect(full > plain + 20, "A wrath blade's Fiery Touch should burn longer than a plain sword's, " + full + " against " + plain + " ticks");
        expect(low > full + 20, "At low health a wrath blade's Fiery Touch should burn longer than at full, " + low + " against " + full + " ticks");
    }

    /**
     * The fire ticks a charged Strike leaves on a fresh zombie, for a sword of the given sin.
     */
    private static int burnOfStrike(ClientGameTestContext context, TestServerContext server, Rune rune, @Nullable Sin sin)
    {
        hold(server, rune, sin);
        var zombie = target(server, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        int burn = server.computeOnServer(minecraft -> living(minecraft, zombie).getRemainingFireTicks());
        expect(burn > 0, "The Strike of a " + sin + " sword should have set the zombie alight");
        reset(context, server);
        return burn;
    }

    private static void expectBurn(int ticks, float seconds, String what)
    {
        int full = (int) Math.floor(seconds * 20);
        expect(ticks <= full && ticks >= full - 5, what + " should burn about " + full + " ticks, left " + ticks);
    }

    // (b) Sloth: a sloth rune refills while its wielder stands still, and a Strike on the sprint costs more

    private static void sloth(ClientGameTestContext context, TestServerContext server)
    {
        float devotion = 0.5F;
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        devote(server, Sin.SLOTH, devotion);
        hold(server, rune, Sin.SLOTH);

        // Standing on the ground, the rune gains charge each second
        int start = 100;
        server.runOnServer(minecraft -> RuneHolders.setCharge(player(minecraft).getMainHandItem(), Glyph.FIERY, start));
        grounded(server);
        context.waitTicks(65);
        int refilled = heldCharge(server);
        int refill = RuneTemperament.slothRefill(devotion);
        expect(refilled >= start + 2 * refill, "Standing still for three seconds should refill a sloth rune by " + refill + " a second, from " + start + " to " + refilled);

        // Set full, as the weapon holds for this rune, so no refill can land before the swing
        int full = RuneHolders.capacity(RuneCarrier.WEAPON, rune);
        // Struck from a hover, standing, the Strike costs its plain price. Aimed from a step off, so the refill's count of still ticks starts over and
        // can't land between the swing and the reading
        server.runOnServer(minecraft -> RuneHolders.setCharge(player(minecraft).getMainHandItem(), Glyph.FIERY, full));
        var standing = target(server, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        expect(burning(server, standing), "A standing Strike should answer");
        int standingCost = full - heldCharge(server);
        expect(standingCost == RuneBalance.castCost(rune), "A standing Strike should cost " + RuneBalance.castCost(rune) + ", cost " + standingCost);
        reset(context, server);

        // On the sprint it costs more
        server.runOnServer(minecraft -> RuneHolders.setCharge(player(minecraft).getMainHandItem(), Glyph.FIERY, full));
        var sprinted = target(server, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, -3.5, 0.5, Y + 1.2, 2.5, 2);
        grounded(server);
        context.waitTicks(CHARGED);
        var input = context.getInput();
        input.holdKey(options -> options.keyUp);
        input.holdKey(options -> options.keySprint);
        try
        {
            waitFor(context, server, 60, "The player should sprint up to the zombie", minecraft ->
            {
                var player = player(minecraft);
                return player.isSprinting() && player.position().distanceTo(living(minecraft, sprinted).position()) < 2.6;
            });
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
        }
        finally
        {
            input.releaseKey(options -> options.keySprint);
            input.releaseKey(options -> options.keyUp);
        }
        expect(burning(server, sprinted), "A Strike on the sprint should answer");
        int sprintCost = full - heldCharge(server);
        int expected = RuneTemperament.slothCost(RuneBalance.castCost(rune), true, devotion);
        expect(sprintCost == expected, "A Strike on the sprint should cost " + expected + ", cost " + sprintCost);
        expect(sprintCost > standingCost, "A Strike on the sprint should cost more than a standing one, " + sprintCost + " against " + standingCost);
        reset(context, server);
    }

    // (c) Gluttony: an empty gluttony rune still answers, and eats from its wielder

    private static void gluttony(ClientGameTestContext context, TestServerContext server)
    {
        float devotion = 0.5F;
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        devote(server, Sin.GLUTTONY, devotion);

        // Charged, only the blade's own bite eats
        hold(server, rune, Sin.GLUTTONY);
        float fedBite = mealOfStrike(context, server);
        // Empty, the rune eats as well
        server.runOnServer(minecraft -> RuneHolders.setCharge(player(minecraft).getMainHandItem(), Glyph.FIERY, 0));
        float fedRune = mealOfStrike(context, server);
        expect(heldCharge(server) == 0, "An empty gluttony rune should stay empty, holds " + heldCharge(server));
        expect(fedRune > fedBite + RuneTemperament.gluttonyFood(devotion) - 0.2F,
                "An empty gluttony rune should eat about " + RuneTemperament.gluttonyFood(devotion) + " more than the blade's bite, ate " + fedRune + " against " + fedBite);
        feed(server);
    }

    /**
     * How much food and saturation a charged Strike on a fresh zombie took, from a full belly.
     */
    private static float mealOfStrike(ClientGameTestContext context, TestServerContext server)
    {
        feed(server);
        var zombie = target(server, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        float before = belly(server);
        swing(context);
        expect(burning(server, zombie), "The gluttony rune should answer");
        float eaten = before - belly(server);
        reset(context, server);
        return eaten;
    }

    private static void feed(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var food = player(minecraft).getFoodData();
            food.setFoodLevel(20);
            food.setSaturation(5);
        });
    }

    private static float belly(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getFoodData().getFoodLevel() + player(minecraft).getFoodData().getSaturationLevel());
    }

    // (d) Greed: an empty greed rune answers on credit once per wait, repaid in weakness

    private static void greed(ClientGameTestContext context, TestServerContext server)
    {
        float devotion = 0;
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        devote(server, Sin.GREED, devotion);
        hold(server, rune, Sin.GREED);
        server.runOnServer(minecraft ->
        {
            RuneHolders.setCharge(player(minecraft).getMainHandItem(), Glyph.FIERY, 0);
            player(minecraft).removeAllEffects();
        });
        var zombie = target(server, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);

        long credited = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        swing(context);
        expect(burning(server, zombie), "An empty greed rune should answer on credit");
        expect(heldCharge(server) == 0, "Credit should leave the rune empty, holds " + heldCharge(server));
        waitFor(context, server, 5, "Weakness should follow an answer on credit as its debt", minecraft -> player(minecraft).hasEffect(MobEffects.WEAKNESS));
        context.takeScreenshot("sin-rune-greed");

        // Within the wait, the next answer is refused
        server.runOnServer(minecraft -> living(minecraft, zombie).clearFire());
        standBack(context, server, zombie, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        float before = health(server, zombie);
        long second = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        expect(second - credited < RuneTemperament.greedCreditCooldown(devotion), "The second swing should come within the credit's wait");
        swing(context);
        expect(health(server, zombie) < before, "The second swing should still land, through the weakness");
        expect(!burning(server, zombie), "A second answer on credit within the wait should do nothing");

        // Once the wait is over, credit is given again
        int waited = (int) (server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - credited);
        context.waitTicks(Math.max(0, RuneTemperament.greedCreditCooldown(devotion) - waited) + 2);
        standBack(context, server, zombie, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        expect(burning(server, zombie), "Once the wait is over, an empty greed rune should answer on credit again");
        server.runOnServer(minecraft ->
        {
            player(minecraft).removeAllEffects();
            player(minecraft).removeAttached(GreedDebts.DEBTS);
        });
        reset(context, server);
    }

    // (e) Pride: answers in a row grow, and once devoted, a blow makes the next falter

    private static void pride(ClientGameTestContext context, TestServerContext server)
    {
        float devotion = 1;
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        devote(server, Sin.PRIDE, devotion);
        hold(server, rune, Sin.PRIDE);
        var zombie = target(server, 0.5, 2.5);

        int[] burns = new int[3];
        for (int index = 0; index < burns.length; index++)
        {
            standBack(context, server, zombie, 0.5, 2.5);
            aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
            swing(context);
            burns[index] = server.computeOnServer(minecraft -> living(minecraft, zombie).getRemainingFireTicks());
            expectBurn(burns[index], RuneBalance.FIERY_BURN_SECONDS * RuneTemperament.prideStrength(index, devotion), "Pride answer " + (index + 1) + " in a row");
            server.runOnServer(minecraft -> living(minecraft, zombie).clearFire());
        }
        expect(burns[1] > burns[0] && burns[2] > burns[1], "Pride answers in a row should burn longer each time, " + burns[0] + ", " + burns[1] + ", " + burns[2]);

        // Struck, the devoted wielder's next Strike falters
        var attacker = target(server, 0.5, -2.5);
        hurtBy(server, attacker, 2);
        // Pride's own weakness on a blow would keep the next swing from landing at all
        server.runOnServer(minecraft -> player(minecraft).removeEffect(MobEffects.WEAKNESS));
        int charge = heldCharge(server);
        standBack(context, server, zombie, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        float before = health(server, zombie);
        swing(context);
        expect(health(server, zombie) < before, "The swing after the blow should still land");
        expect(!burning(server, zombie), "A devoted pride rune should falter on the Strike after its wielder was struck");
        expect(heldCharge(server) == charge, "A faltering Strike should not draw charge, left " + heldCharge(server) + " of " + charge);

        // The falter passes, and the streak starts again from nothing
        context.waitTicks(RuneTemperament.prideFalterTicks(devotion));
        standBack(context, server, zombie, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        int after = server.computeOnServer(minecraft -> living(minecraft, zombie).getRemainingFireTicks());
        expect(after > 0, "Once the falter passes, the pride rune should answer again");
        expect(after < burns[2], "A blow should have broken the streak, burning " + after + " against " + burns[2] + " before it");
        server.runOnServer(GameTestKit::heal);
        reset(context, server);
    }

    // (f) Wrath on a Fiery Bolt: its own damage raised once, and a hunting foe teaches

    private static void wrathBolt(ClientGameTestContext context, TestServerContext server)
    {
        float devotion = 0.5F;
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.BOLT, Glyph.STRIKE);
        devote(server, Sin.WRATH, devotion);
        hold(server, rune, Sin.WRATH);
        server.runOnServer(minecraft -> player(minecraft).setHealth(LOW));
        target(server, 0.5, 2.5);
        var next = target(server, 4.5, 5.5);
        // Fire's own ticks would blur the bolt's damage
        server.runOnServer(minecraft -> living(minecraft, next).addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600)));
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);

        swing(context);
        float health = 200;
        for (int tick = 0; tick < 40 && health >= 200; tick++)
        {
            context.waitTicks(1);
            health = health(server, next);
        }
        float dealt = 200 - health;
        float strength = RuneTemperament.wrathStrength(LOW, 20, devotion);
        float once = RuneBalance.FIERY_BOLT_DAMAGE * strength;
        expect(dealt > 0, "The Fiery Bolt should have reached the next zombie");
        expect(Math.abs(dealt - once) < 0.01F,
                "A wrath blade's Fiery Bolt should deal " + once + " at low health, raised once, not " + once * strength + "; dealt " + dealt);
        context.takeScreenshot("sin-rune-wrath-bolt");
        server.runOnServer(GameTestKit::heal);
        reset(context, server);
    }

    private static void teaching(ClientGameTestContext context, TestServerContext server)
    {
        // At full health a wrath blade's own blow teaches nothing, so only the rune's answer can
        float devotion = 0.1F;
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.BOLT, Glyph.STRIKE);
        devote(server, Sin.WRATH, devotion);
        hold(server, rune, Sin.WRATH);
        server.runOnServer(GameTestKit::heal);
        target(server, 0.5, 2.5);
        var hunter = target(server, 4.5, 5.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        server.runOnServer(minecraft -> ((Mob) living(minecraft, hunter)).setTarget(player(minecraft)));
        float before = points(server, Sin.WRATH);
        swing(context);
        expect(server.computeOnServer(minecraft -> ((Mob) living(minecraft, hunter)).getTarget() == player(minecraft)), "The next zombie should still hunt the player");
        float after = points(server, Sin.WRATH);
        expect(after > before, "A wrath rune answering on a zombie hunting the player should teach Wrath, " + before + " to " + after);
        reset(context, server);
    }

    // (h) Gluttony with Suffering: what the rune takes feeds its wielder

    private static void gluttonyKindred(ClientGameTestContext context, TestServerContext server)
    {
        devote(server, Sin.GLUTTONY, 0.5F);
        float fiery = eatenByBolt(context, server, GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.BOLT, Glyph.STRIKE));
        float suffering = eatenByBolt(context, server, GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.SUFFERING, Glyph.BOLT, Glyph.STRIKE));
        expect(suffering < fiery - 0.5F, "A gluttony blade's Suffering Bolt should feed its wielder from the harm it does, ate " + suffering + " against " + fiery);
    }

    /**
     * What a gluttony blade's charged Strike left its wielder's belly short by, with a bolt that lands on the struck zombie for want of another.
     */
    private static float eatenByBolt(ClientGameTestContext context, TestServerContext server, Rune rune)
    {
        hold(server, rune, Sin.GLUTTONY);
        feed(server);
        server.runOnServer(minecraft -> player(minecraft).getFoodData().setSaturation(0));
        server.runOnServer(minecraft -> player(minecraft).getFoodData().setFoodLevel(14));
        var zombie = target(server, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        float before = belly(server);
        swing(context);
        expect(health(server, zombie) < 200, "The gluttony blade's rune should strike");
        float eaten = before - belly(server);
        reset(context, server);
        return eaten;
    }

    // (i) Greed with Contravoid: what the rune strips goes to its wielder

    private static void greedKindred(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.CONTRAVOID, Glyph.TOUCH, Glyph.STRIKE);
        devote(server, Sin.GREED, 0.5F);
        for (var sin : new Sin[]{null, Sin.GREED})
        {
            server.runCommand("effect clear @a");
            hold(server, rune, sin);
            var zombie = target(server, 0.5, 2.5);
            aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
            server.runOnServer(minecraft ->
            {
                // A greed blade's own blow steals the strongest gift, so the stronger Strength is left to it and the Speed to the rune
                living(minecraft, zombie).addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600, 3));
                living(minecraft, zombie).addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 1));
            });
            swing(context);
            expect(server.computeOnServer(minecraft -> !living(minecraft, zombie).hasEffect(MobEffects.SPEED)), "Contravoid's Touch should strip the zombie's speed");
            var seized = server.computeOnServer(minecraft -> player(minecraft).getEffect(MobEffects.SPEED));
            if (sin == null)
                expect(seized == null, "A plain sword's Contravoid should hand its wielder nothing");
            else
            {
                int expected = Math.round(600 * RuneTemperament.greedKindredSeize(0.5F));
                expect(seized != null && seized.getDuration() <= expected && seized.getDuration() > expected - 20,
                        "A greed blade's Contravoid should hand its wielder the stripped speed for about " + expected + " ticks, got " + seized);
            }
            reset(context, server);
        }
        // The Strength the blow stole would be repaid in a weakness that leaves the next sword's blows harmless
        server.runOnServer(minecraft -> player(minecraft).removeAttached(GreedDebts.DEBTS));
        server.runCommand("effect clear @a");
    }

    // (j) Pride with Void: a fold holds longer, where the void reaches

    private static void prideKindred(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.VOID, Glyph.TOUCH, Glyph.STRIKE);
        float devotion = 0.25F;
        devote(server, Sin.PRIDE, devotion);
        server.runCommand("setblock -3 " + Y + " 0 voidheart:creative_void_well");
        try
        {
            int plain = foldOfStrike(context, server, rune, null);
            int pride = foldOfStrike(context, server, rune, Sin.PRIDE);
            expect(Math.abs(plain - RuneBalance.FOLD_TICKS) <= 3, "A plain sword's Void Touch should fold for about " + RuneBalance.FOLD_TICKS + " ticks, got " + plain);
            int expected = Math.round(RuneBalance.FOLD_TICKS * RuneTemperament.prideKindredFold(devotion));
            expect(Math.abs(pride - expected) <= 3, "A pride blade's Void Touch should fold for about " + expected + " ticks, got " + pride);
        }
        finally
        {
            server.runCommand("setblock -3 " + Y + " 0 minecraft:air");
        }
    }

    private static int foldOfStrike(ClientGameTestContext context, TestServerContext server, Rune rune, @Nullable Sin sin)
    {
        hold(server, rune, sin);
        var zombie = target(server, 0.5, 2.5);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        var fold = server.computeOnServer(minecraft -> living(minecraft, zombie).getEffect(net.voxelindustry.voidheart.common.content.rune.RuneContent.FOLDED));
        expect(fold != null, "The " + sin + " sword's Void Touch should fold the zombie where the void reaches");
        int ticks = fold.getDuration();
        reset(context, server);
        return ticks;
    }

    // Scene

    private static void devote(TestServerContext server, Sin sin, float devotion)
    {
        server.runOnServer(minecraft -> SinProficiencies.set(player(minecraft), sin, devotion * SinBalance.DEVOTED_POINTS));
    }

    private static float points(TestServerContext server, Sin sin)
    {
        return server.computeOnServer(minecraft -> SinProficiencies.of(player(minecraft)).points(sin));
    }

    private static void hold(TestServerContext server, Rune rune, @Nullable Sin sin)
    {
        server.runOnServer(minecraft ->
        {
            var sword = new ItemStack(Items.IRON_SWORD);
            sword.set(VoidHeartDataComponents.RUNE, rune);
            RuneHolders.setCharge(sword, RuneHolders.element(sword), RuneHolders.capacity(sword));
            if (sin != null)
                sword.set(VoidHeartDataComponents.SIN, sin);
            player(minecraft).getInventory().setItem(0, sword);
            player(minecraft).getInventory().setSelectedSlot(0);
            expect(SinProficiencies.combatSinOf(player(minecraft).getMainHandItem()) == sin, "The sword should fight with " + sin);
        });
        tp(server, 0.5, Y, 0.5);
    }

    private static void reset(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        context.waitTicks(25);
        server.runCommand("kill @e[type=item]");
    }

    private static void grounded(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
    }

    private static UUID target(TestServerContext server, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, Y, z);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            zombie.setHealth(200);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    private static void standBack(ClientGameTestContext context, TestServerContext server, UUID id, double x, double z)
    {
        server.runOnServer(minecraft ->
        {
            var zombie = living(minecraft, id);
            zombie.snapTo(x, Y, z, 90, 0);
            zombie.setDeltaMovement(Vec3.ZERO);
            zombie.damageCooldownTime = 0;
        });
        context.waitTicks(2);
    }

    private static void hurtBy(TestServerContext server, UUID attacker, float damage)
    {
        tp(server, 0.5, Y, 0.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.damageCooldownTime = 0;
            expect(player.hurtServer(level, level.damageSources().mobAttack(living(minecraft, attacker)), damage), "The blow should land on the player");
        });
    }

    private static void swing(ClientGameTestContext context)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static int heldCharge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
    }

    private static float health(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).getHealth());
    }

    private static boolean burning(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).isOnFire());
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the creature " + id + " to be there");
        return living;
    }
}
