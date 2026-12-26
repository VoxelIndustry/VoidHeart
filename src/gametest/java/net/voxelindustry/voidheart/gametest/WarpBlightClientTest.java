package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.particle.blight.BlightParticle;
import net.voxelindustry.voidheart.client.render.blight.FallThroughLook;
import net.voxelindustry.voidheart.client.render.blight.BlightSeepRender;
import net.voxelindustry.voidheart.client.render.blight.CinchLook;
import net.voxelindustry.voidheart.common.content.blight.BlightBalance;
import net.voxelindustry.voidheart.common.content.blight.EclipseLink;
import net.voxelindustry.voidheart.common.content.blight.EclipseLinks;
import net.voxelindustry.voidheart.common.content.blight.Harvest;
import net.voxelindustry.voidheart.common.content.blight.HarvestWraith;
import net.voxelindustry.voidheart.common.content.blight.RapierStrikes;
import net.voxelindustry.voidheart.common.content.blight.SpearHole;
import net.voxelindustry.voidheart.common.content.blight.ThrownBlightSpear;
import net.voxelindustry.voidheart.common.content.blight.Wound;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.content.sin.Sin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Map;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The warp blights, the void blights reforged around a shard. The rapier's charged thrusts unseam at six, a foe dying with its punctures open passes them
 * on to the nearest foe, and right click steps its wielder through the seam, through foes but never through blocks, puncturing what it passes. Any kill of the
 * scythe's, or of its wraiths', raises a stronger wraith, five at most, and right click sends them all through the foe looked at. The spear's hole is wider,
 * longer and reaches further, swallows missiles, and its thrower may fall through it while it is open, collapsing it on what it holds. The crossbow's links
 * hold five for longer and run a killing blow on whole, and a left click at the air draws every thread taut, dragging its foes together.
 */
public class WarpBlightClientTest implements FabricClientGameTest
{
    private static final double TARGET_Z = 2.8;
    private static final float  STURDY   = 200;
    private static final int    CHARGED  = 13;
    /** Where the spear is thrown at, on the floor ahead. */
    private static final double SPEAR_Z  = 8.5;
    /** Views round a bound bunch for its close sweep, and how far out they stand. */
    private static final int    SWEEP_VIEWS = 6;
    private static final double SWEEP_REACH = 2.2;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("difficulty normal");
            clearArea(server, 0);
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                if (minecraft.gui.hud.isHidden())
                    minecraft.gui.hud.toggle();
            });

            reforging(server);
            shardCommand(server);
            seeping(context, server);
            unseaming(context, server);
            runningOn(context, server);
            seamstep(context, server);
            seamstepStopsAtBlocks(context, server);
            nightfall(context, server);
            gathering(context, server);
            gatheringHold(context, server);
            abyssalHorizon(context, server);
            totality(context, server);
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                FallThroughLook.holdAt(-1);
                CinchLook.holdAt(-1);
                minecraft.options.setCameraType(camera);
                if (minecraft.gui.hud.isHidden() != hudHidden)
                    minecraft.gui.hud.toggle();
            });
        }
    }

    /** The altar raises the Needle into the Seamrend, keeping what was set in it. */
    private static void reforging(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            // And the blades the void blights are first drawn onto keep theirs, sin included
            for (var made : List.of(Map.entry("rapier", Items.NETHERITE_SWORD), Map.entry("scythe", Items.NETHERITE_HOE),
                    Map.entry("spear", Items.NETHERITE_SPEAR), Map.entry("crossbow", Items.CROSSBOW)))
            {
                var rite = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/void_blight_" + made.getKey()))
                        .orElseThrow(() -> new AssertionError("No void blight " + made.getKey() + " rite"));
                var blade = new ItemStack(made.getValue());
                var unbreaking = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
                blade.enchant(unbreaking, 3);
                blade.set(VoidHeartDataComponents.SIN, Sin.WRATH);
                blade.setDamageValue(20);
                var drawn = rite.resultFor(blade);
                expect(!drawn.is(made.getValue()) && rite.changes(blade), "The rite should give a void blight, gave " + drawn);
                expect(drawn.getEnchantments().getLevel(unbreaking) == 3 && drawn.get(VoidHeartDataComponents.SIN) == Sin.WRATH && drawn.getDamageValue() == 20,
                        "The void blight " + made.getKey() + " should keep what was set in it, has " + drawn.getComponentsPatch());
            }

            var rocketed = new ItemStack(Items.CROSSBOW);
            rocketed.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.FIREWORK_ROCKET))));
            var drawing = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/void_blight_crossbow")).orElseThrow();
            expect(!drawing.changes(rocketed), "The rite should refuse a crossbow loaded with a rocket");

            // Every blight can take another sin, and have salt draw it out
            for (var blight : List.of(VoidHeartItems.VOID_BLIGHT_RAPIER, VoidHeartItems.VOID_BLIGHT_SCYTHE, VoidHeartItems.VOID_BLIGHT_SPEAR,
                    VoidHeartItems.VOID_BLIGHT_CROSSBOW, VoidHeartItems.WARP_BLIGHT_RAPIER, VoidHeartItems.WARP_BLIGHT_SCYTHE,
                    VoidHeartItems.WARP_BLIGHT_SPEAR, VoidHeartItems.WARP_BLIGHT_CROSSBOW))
            {
                var infusion = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/sin_infusion_pride")).orElseThrow(() -> new AssertionError("No pride infusion"));
                var cleansing = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/sin_cleansing")).orElseThrow(() -> new AssertionError("No cleansing"));
                var held = new ItemStack(blight);
                held.set(VoidHeartDataComponents.SIN, Sin.WRATH);
                expect(held.is(VoidHeartTags.SIN_INFUSABLE) && infusion.changes(held) && infusion.resultFor(held).get(VoidHeartDataComponents.SIN) == Sin.PRIDE,
                        "Expected another sin to replace the one on " + held);
                expect(held.is(VoidHeartTags.SIN_CLEANSABLE) && !cleansing.resultFor(held).has(VoidHeartDataComponents.SIN), "Expected salt to cleanse " + held);
            }

            var recipe = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/warp_blight_rapier")).orElseThrow(() -> new AssertionError("No Seamrend rite"));
            var needle = new ItemStack(VoidHeartItems.VOID_BLIGHT_RAPIER);
            var sharpness = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
            needle.enchant(sharpness, 3);
            needle.setDamageValue(40);
            expect(recipe.changes(needle), "The altar should reforge a Needle");
            var reforged = recipe.resultFor(needle);
            expect(reforged.is(VoidHeartItems.WARP_BLIGHT_RAPIER), "The rite should give the Seamrend, gave " + reforged);
            expect(reforged.getEnchantments().getLevel(sharpness) == 3, "The Seamrend should keep the Needle's enchantments");
            expect(reforged.getDamageValue() == 40, "The Seamrend should keep the Needle's wear, has " + reforged.getDamageValue());

            var scytheRite = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/warp_blight_scythe")).orElseThrow(() -> new AssertionError("No Nightfall rite"));
            var harvest = new ItemStack(VoidHeartItems.VOID_BLIGHT_SCYTHE);
            harvest.enchant(sharpness, 2);
            harvest.setDamageValue(60);
            expect(scytheRite.changes(harvest), "The altar should reforge a Harvest");
            var nightfall = scytheRite.resultFor(harvest);
            expect(nightfall.is(VoidHeartItems.WARP_BLIGHT_SCYTHE), "The rite should give Nightfall, gave " + nightfall);
            expect(nightfall.getEnchantments().getLevel(sharpness) == 2, "Nightfall should keep the Harvest's enchantments");
            expect(nightfall.getDamageValue() == 60, "Nightfall should keep the Harvest's wear, has " + nightfall.getDamageValue());

            var spearRite = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/warp_blight_spear")).orElseThrow(() -> new AssertionError("No Horizon rite"));
            var pike = new ItemStack(VoidHeartItems.VOID_BLIGHT_SPEAR);
            pike.enchant(sharpness, 1);
            pike.setDamageValue(30);
            expect(spearRite.changes(pike), "The altar should reforge a Pike");
            var horizon = spearRite.resultFor(pike);
            expect(horizon.is(VoidHeartItems.WARP_BLIGHT_SPEAR), "The rite should give the Horizon, gave " + horizon);
            expect(horizon.getEnchantments().getLevel(sharpness) == 1, "The Horizon should keep the Pike's enchantments");
            expect(horizon.getDamageValue() == 30, "The Horizon should keep the Pike's wear, has " + horizon.getDamageValue());

            var crossbowRite = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/warp_blight_crossbow")).orElseThrow(() -> new AssertionError("No Totality rite"));
            var repeater = new ItemStack(VoidHeartItems.VOID_BLIGHT_CROSSBOW);
            var quickCharge = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.QUICK_CHARGE);
            repeater.enchant(quickCharge, 2);
            repeater.setDamageValue(50);
            expect(crossbowRite.changes(repeater), "The altar should reforge a Repeater");
            var totality = crossbowRite.resultFor(repeater);
            expect(totality.is(VoidHeartItems.WARP_BLIGHT_CROSSBOW), "The rite should give Totality, gave " + totality);
            expect(totality.getEnchantments().getLevel(quickCharge) == 2, "Totality should keep the Repeater's enchantments");
            expect(totality.getDamageValue() == 50, "Totality should keep the Repeater's wear, has " + totality.getDamageValue());
        });
    }

    /** The review command hands Shards of Night, which only a trawler's harvest gives otherwise. */
    private static void shardCommand(TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        server.runCommand("execute as @a run voidheart blight shard 3");
        server.runOnServer(minecraft ->
        {
            int shards = player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD);
            expect(shards == 3, "Expected the command to hand 3 Shards of Night, gave " + shards);
            player(minecraft).getInventory().clearContent();
        });
    }

    /** Night seeping off the blade: a wisp lifting off it at rest and a ribbon along a swing, in first and third person, and its sprite in screens. */
    private static void seeping(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.WARP_BLIGHT_RAPIER)));
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.8, 8, 15);
        context.waitTicks(14);
        context.runOnClient(minecraft -> BlightSeepRender.liftNow());
        context.waitTicks(4);
        context.takeScreenshot("warp-blight-seep-rest");
        context.waitTicks(10);
        context.takeScreenshot("warp-blight-seep-rest-fraying");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-seep-swing");
        context.waitTicks(4);
        context.takeScreenshot("warp-blight-seep-swing-after");
        context.waitTicks(20);

        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(14);
        context.runOnClient(minecraft -> BlightSeepRender.liftNow());
        context.waitTicks(4);
        context.takeScreenshot("warp-blight-seep-rest-third");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-seep-swing-third");
        context.waitTicks(4);
        context.takeScreenshot("warp-blight-seep-swing-third-after");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(10);
    }

    private static void unseaming(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.WARP_BLIGHT_RAPIER)));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (1 + BlightBalance.WARP_RAPIER_DAMAGE)) < 1E-3,
                    "Expected the Seamrend to hit for " + (1 + BlightBalance.WARP_RAPIER_DAMAGE) + ", hits for " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            expect(Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - 2) < 1E-3, "Expected 2 attacks a second, got " + player.getAttributeValue(Attributes.ATTACK_SPEED));
        });

        var target = server.computeOnServer(minecraft -> husk(minecraft, 0.5, TARGET_Z, STURDY));
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.2, TARGET_Z, 15);

        for (int hit = 1; hit < Wound.WARP_HITS; hit++)
            attack(context, CHARGED);
        context.waitTicks(2);
        expectOpen(server, target, Wound.WARP_HITS - 1, "after five charged thrusts");

        // The sixth folds it away, and it takes the warp Unseaming as it snaps back
        attack(context, CHARGED);
        context.waitTicks(2);
        float folded = server.computeOnServer(minecraft ->
        {
            var husk = living(minecraft, target);
            expect(RapierStrikes.of(husk).fold().isPresent(), "Expected the sixth puncture to fold the target");
            expect(RapierStrikes.of(husk).fold().get().warp(), "Expected the fold to be a warp one");
            return husk.getHealth();
        });
        waitFor(context, server, 20, "the fold never ended", minecraft -> RapierStrikes.of(living(minecraft, target)).fold().isEmpty());
        float after = server.computeOnServer(minecraft -> living(minecraft, target).getHealth());
        float expected = BlightBalance.unseamingDamage(STURDY, true);
        expect(Math.abs(folded - after - expected) <= 0.5F, "Expected the warp Unseaming to take about " + expected + ", took " + (folded - after));

        // The blade in hand and in the inventory, its sprite seeping in screens
        context.waitTicks(20);
        context.takeScreenshot("warp-blight-rapier-in-hand");
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitTicks(5);
        context.takeScreenshot("warp-blight-rapier-inventory");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        server.runCommand("kill @e[type=husk]");
    }

    /** A foe slain with the Seamrend's punctures open passes them on to the nearest foe, and none to its wielder. */
    private static void runningOn(ClientGameTestContext context, TestServerContext server)
    {
        // Three thrusts leave it at a few health, and the fourth kills it before it can puncture
        var doomed = server.computeOnServer(minecraft -> husk(minecraft, 0.5, TARGET_Z, 45));
        var next = server.computeOnServer(minecraft -> husk(minecraft, 3.5, TARGET_Z, STURDY));
        var far = server.computeOnServer(minecraft -> husk(minecraft, 0.5, TARGET_Z + BlightBalance.SEAM_RUN_RANGE + 4, STURDY));
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.2, TARGET_Z, 15);

        for (int hit = 0; hit < 3; hit++)
            attack(context, CHARGED);
        context.waitTicks(2);
        expectOpen(server, doomed, 3, "after three charged thrusts on the doomed foe");
        attack(context, CHARGED);
        waitFor(context, server, 20, "the doomed foe never died", minecraft -> !(minecraft.overworld().getEntity(doomed) instanceof LivingEntity living) || !living.isAlive());
        context.waitTicks(3);
        expectOpen(server, next, 3, "on the nearest foe once the doomed one died");
        expectOpen(server, far, 0, "on a foe out of reach");
        server.runOnServer(minecraft ->
        {
            var wound = RapierStrikes.of(living(minecraft, next)).woundOf(player(minecraft).getUUID());
            expect(wound.warp(), "Expected the punctures passed on to stay the Seamrend's");
            expect(RapierStrikes.of(player(minecraft)).wounds().isEmpty(), "Expected nothing passed on to the wielder");
        });
        // Their punctures run on as they die, so the next scene waits until nothing of them is left
        server.runCommand("kill @e[type=husk]");
        context.waitTicks(25);
    }

    /** Right click steps through the seam along the look, through a line of foes, puncturing each twice, and nothing lands on the wielder a moment. */
    private static void seamstep(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        server.runOnServer(GameTestKit::heal);
        var first = server.computeOnServer(minecraft -> husk(minecraft, 0.5, 3, STURDY));
        var second = server.computeOnServer(minecraft -> husk(minecraft, 0.5, 5, STURDY));
        var aside = server.computeOnServer(minecraft -> husk(minecraft, 4.5, 5, STURDY));
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.6, 20, 10);

        rightClick(context);
        double z = server.computeOnServer(minecraft -> player(minecraft).getZ());
        expect(Math.abs(z - (0.5 + BlightBalance.SEAMSTEP_REACH)) < 0.6, "Expected Seamstep to carry the wielder about 8 blocks, now at z " + z);
        double clientZ = context.computeOnClient(minecraft -> minecraft.player.getZ());
        expect(Math.abs(clientZ - z) < 0.6, "Expected the client to follow the step, at z " + clientZ + " against " + z);
        expectOpen(server, first, BlightBalance.SEAMSTEP_PUNCTURES, "on the first foe stepped through");
        expectOpen(server, second, BlightBalance.SEAMSTEP_PUNCTURES, "on the second foe stepped through");
        expectOpen(server, aside, 0, "on a foe beside the path");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "Expected Seamstep to wait before the next");
        });

        // It waits its cooldown: a second right click goes nowhere
        aimFrom(context, server, 0.5, FLAT_FEET, z, 0.5, FLAT_FEET + 1.6, 30, 2);
        rightClick(context);
        double still = server.computeOnServer(minecraft -> player(minecraft).getZ());
        expect(Math.abs(still - z) < 0.3, "Expected Seamstep to wait its cooldown, moved from " + z + " to " + still);
        server.runCommand("kill @e[type=husk]");
    }

    /** Facing a wall, it comes out short of it, and nothing reaches its wielder for the moment they are in the seam. */
    private static void seamstepStopsAtBlocks(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(BlightBalance.SEAMSTEP_COOLDOWN_TICKS + 5);
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        server.runCommand("fill -2 " + FLAT_FEET + " 5 3 " + (FLAT_FEET + 3) + " 5 minecraft:stone");
        server.runOnServer(GameTestKit::heal);
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.6, 5, 10);

        rightClick(context);
        var landed = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            float before = player.getHealth();
            player.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 4);
            return new float[] { (float) player.getZ(), before - player.getHealth() };
        });
        expect(landed[0] > 2.5 && landed[0] < 5 - 0.3, "Expected Seamstep to stop short of the wall at z 5, came out at z " + landed[0]);
        expect(landed[1] == 0, "Expected nothing to reach the wielder as they come out of the seam, lost " + landed[1]);
        context.waitTicks(BlightBalance.SEAMSTEP_UNTOUCHABLE_TICKS + 2);
        float hurt = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            float before = player.getHealth();
            player.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 4);
            return before - player.getHealth();
        });
        expect(hurt > 0, "Expected the wielder hurt again once out of the seam");
        server.runCommand("fill -2 " + FLAT_FEET + " 5 3 " + (FLAT_FEET + 3) + " 5 minecraft:air");
    }

    /** Nightfall raises whatever it kills, charged or not, as a stronger wraith, and what that wraith kills rises too, five kept at most. */
    private static void nightfall(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.WARP_BLIGHT_SCYTHE));
            heal(minecraft);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (1 + BlightBalance.WARP_SCYTHE_DAMAGE)) < 1E-3,
                    "Expected Nightfall to hit for " + (1 + BlightBalance.WARP_SCYTHE_DAMAGE) + ", hits for " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            expect(Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - (4 + BlightBalance.SCYTHE_SPEED)) < 1E-3,
                    "Expected Nightfall to swing as slowly as the Harvest, swings " + player.getAttributeValue(Attributes.ATTACK_SPEED));
        });

        // A hasty blow kills a weak husk, and it rises as a warp wraith all the same
        var weak = server.computeOnServer(minecraft -> wounded(minecraft, 0.5, TARGET_Z, 3));
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.2, TARGET_Z, 15);
        server.runOnServer(minecraft -> player(minecraft).resetAttackStrengthTicker());
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            expect(!(minecraft.overworld().getEntity(weak) instanceof LivingEntity living) || !living.isAlive(), "Expected the hasty blow to kill the weak husk");
            var raised = wraiths(minecraft);
            expect(raised.size() == 1, "Expected an uncharged kill to raise one wraith, got " + raised.size());
            var wraith = raised.getFirst();
            expect(wraith.isWarp(), "Expected Nightfall's wraith to be a warp one");
            expect(wraith.getMaxHealth() == BlightBalance.WARP_WRAITH_HEALTH, "Expected a warp wraith with " + BlightBalance.WARP_WRAITH_HEALTH + " health, has " + wraith.getMaxHealth());
            expect(wraith.getAttributeValue(Attributes.ATTACK_DAMAGE) == BlightBalance.WARP_WRAITH_DAMAGE,
                    "Expected a warp wraith to strike for " + BlightBalance.WARP_WRAITH_DAMAGE + ", strikes for " + wraith.getAttributeValue(Attributes.ATTACK_DAMAGE));
        });
        context.waitTicks(BlightBalance.WRAITH_STAIN_TICKS + BlightBalance.WRAITH_RISE_TICKS + 2);

        // Its own kill rises as another warp wraith for the same wielder
        var prey = server.computeOnServer(minecraft ->
        {
            var husk = wounded(minecraft, 0.5, 5.5, 10);
            player(minecraft).setLastHurtByMob(living(minecraft, husk));
            return husk;
        });
        waitFor(context, server, 100, "Expected the warp wraith to kill the husk that struck its wielder",
                minecraft -> !(minecraft.overworld().getEntity(prey) instanceof LivingEntity living) || !living.isAlive());
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var raised = wraiths(minecraft);
            expect(raised.size() == 2, "Expected the wraith's kill to rise as a second wraith, got " + raised.size());
            expect(raised.stream().allMatch(HarvestWraith::isWarp), "Expected the wraith's kill to rise as a warp wraith");
            expect(raised.stream().allMatch(wraith -> player(minecraft).getUUID().equals(wraith.owner())), "Expected the second wraith to answer to the same wielder");

            // Five are kept: a sixth sends the oldest back
            for (int i = 0; i < 4; i++)
            {
                var husk = spawn(minecraft, EntityTypes.HUSK, -3.5 + i * 2, FLAT_FEET, 1.5);
                HarvestWraith.raise(minecraft.overworld(), husk, player(minecraft), true);
                husk.discard();
            }
            long standing = wraiths(minecraft).stream().filter(wraith -> !wraith.isSinking()).count();
            expect(standing == BlightBalance.WARP_WRAITH_MAX, "Expected " + BlightBalance.WARP_WRAITH_MAX + " warp wraiths kept, got " + standing);
        });

        // The blade in hand and in the inventory, its sprite seeping in screens
        context.waitTicks(20);
        context.takeScreenshot("warp-blight-scythe-in-hand");
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitTicks(5);
        context.takeScreenshot("warp-blight-scythe-inventory");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
    }

    /**
     * Right click sends every risen warp wraith through the foe looked at, one after another: it is held where it stands meanwhile, each takes it through
     * its armor for the same and is spent, and what it kills rises again. With no wraith up, right click does nothing.
     */
    private static void gathering(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, BlightBalance.WRAITH_STAIN_TICKS + BlightBalance.WRAITH_RISE_TICKS + 20, "Expected the five wraiths up out of the ground",
                minecraft -> wraiths(minecraft).stream().filter(wraith -> wraith.phase() == Harvest.Phase.FIGHTING).count() == BlightBalance.WARP_WRAITH_MAX);
        var foe = server.computeOnServer(minecraft ->
        {
            var husk = spawn(minecraft, EntityTypes.HUSK, 0.5, FLAT_FEET, 12.5);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            husk.setHealth(400);
            husk.setPersistenceRequired();
            husk.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            husk.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            husk.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            return husk.getUUID();
        });
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.2, 12.5, 3);
        int inkBefore = context.computeOnClient(minecraft -> BlightParticle.spawned(BlightParticle.Kind.INK));
        int glintsBefore = context.computeOnClient(minecraft -> BlightParticle.spawned(BlightParticle.Kind.GLINT));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitFor(context, server, 5, "Expected the right click to call the host",
                minecraft -> wraiths(minecraft).stream().anyMatch(wraith -> wraith.stoopFoeId() >= 0));
        var called = server.computeOnServer(minecraft -> living(minecraft, foe).position());
        // How far the husk strays is sampled only while a wraith still stoops on it, since once the last has passed it is free to walk off
        var hold = new HoldWatch(foe, called);
        server.runOnServer(hold::see);
        // Seen from aside and then at the foe's feet: the host lifting and hanging with flared rims, the dives' ribbons, the hands and each pass
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 7.5, FLAT_FEET + 1, 5.5, 0.5, FLAT_FEET + 1.5, 7, 1);
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-gathering-called");
        server.runOnServer(hold::see);
        context.waitTicks(3);
        context.takeScreenshot("warp-blight-gathering-dive");
        server.runOnServer(hold::see);
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-gathering-dive-later");
        server.runOnServer(hold::see);
        aimFrom(context, server, 2.8, FLAT_FEET + 0.7, 12.5, 0.5, FLAT_FEET + 0.3, 12.5, 1);
        context.takeScreenshot("warp-blight-gathering-hands");
        server.runOnServer(hold::see);
        context.waitTicks(3);
        context.takeScreenshot("warp-blight-gathering-pass");
        server.runOnServer(hold::see);
        context.waitTicks(3);
        context.takeScreenshot("warp-blight-gathering-pass-later");
        server.runOnServer(hold::see);
        aimFrom(context, server, -1.8, FLAT_FEET + 0.7, 12.5, 0.5, FLAT_FEET + 0.3, 12.5, 1);
        context.takeScreenshot("warp-blight-gathering-hands-behind");
        server.runOnServer(hold::see);
        aimFrom(context, server, 7.5, FLAT_FEET + 1, 8.5, 0.5, FLAT_FEET + 1, 10, 1);
        context.takeScreenshot("warp-blight-gathering-last");
        float expected = 400 - BlightBalance.WARP_WRAITH_MAX * BlightBalance.GATHERING_DAMAGE;
        waitFor(context, server, BlightBalance.GATHERING_FLIGHT_TICKS + BlightBalance.WARP_WRAITH_MAX * BlightBalance.GATHERING_GAP_TICKS + 20,
                "Expected every wraith to pass through the armored husk",
                minecraft ->
                {
                    hold.see(minecraft);
                    return living(minecraft, foe).getHealth() <= expected + 1;
                });
        expect(hold.samples >= HoldWatch.ENOUGH, "Expected the husk looked at " + HoldWatch.ENOUGH + " times while held, only " + hold.samples);
        expect(hold.most < 0.5, "Expected the husk held where it stood through the Gathering, strayed " + hold.most);
        server.runOnServer(minecraft ->
        {
            var husk = living(minecraft, foe);
            expect(husk.getHealth() >= expected - 1, "Expected the Gathering to take " + (400 - expected) + " through netherite, took " + (400 - husk.getHealth()));
            var left = wraiths(minecraft);
            expect(left.stream().allMatch(HarvestWraith::isSinking), "Expected every wraith spent by the Gathering, " + left.stream().filter(wraith -> !wraith.isSinking()).count() + " still up");
        });
        context.waitTicks(2);
        int ink = context.computeOnClient(minecraft -> BlightParticle.spawned(BlightParticle.Kind.INK)) - inkBefore;
        int glints = context.computeOnClient(minecraft -> BlightParticle.spawned(BlightParticle.Kind.GLINT)) - glintsBefore;
        expect(ink > 0 && glints > 0, "Expected each pass to splash the blights' own ink and glints, saw " + ink + " drops and " + glints + " glints");
        aimFrom(context, server, 2.8, FLAT_FEET + 0.7, 12.5, 0.5, FLAT_FEET + 0.3, 12.5, 1);
        context.takeScreenshot("warp-blight-gathering-letting-go");
        context.waitTicks(4);
        context.takeScreenshot("warp-blight-gathering-sinking");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        server.runCommand("kill @e[type=husk]");
        waitFor(context, server, BlightBalance.WRAITH_SINK_TICKS + 40, "Expected the spent wraiths gone", minecraft -> wraiths(minecraft).isEmpty());

        // What the Gathering kills rises again
        var weak = server.computeOnServer(minecraft ->
        {
            var husk = spawn(minecraft, EntityTypes.HUSK, -3.5, FLAT_FEET, 1.5);
            HarvestWraith.raise(minecraft.overworld(), husk, player(minecraft), true);
            husk.discard();
            return husk(minecraft, 0.5, 8.5, 20);
        });
        context.waitTicks(BlightBalance.WRAITH_STAIN_TICKS + BlightBalance.WRAITH_RISE_TICKS + 2);
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.2, 8.5, 3);
        rightClick(context);
        waitFor(context, server, BlightBalance.GATHERING_FLIGHT_TICKS + 10, "Expected the lone wraith to fell the weak husk",
                minecraft -> !(minecraft.overworld().getEntity(weak) instanceof LivingEntity living) || !living.isAlive());
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var risen = wraiths(minecraft).stream().filter(wraith -> !wraith.isSinking()).toList();
            expect(risen.size() == 1 && risen.getFirst().isWarp(), "Expected the Gathering's kill to rise as a warp wraith, got " + risen.size());
        });

        // The new one is still in the ground, so there is none to call
        var spared = server.computeOnServer(minecraft -> husk(minecraft, 0.5, 8.5, 50));
        rightClick(context);
        context.waitTicks(BlightBalance.GATHERING_FLIGHT_TICKS);
        float untouched = server.computeOnServer(minecraft -> living(minecraft, spared).getHealth());
        expect(untouched == 50, "Expected nothing to answer the Gathering with no wraith up, the husk lost " + (50 - untouched));
        server.runCommand("kill @e[type=!player]");
    }

    /** The hands holding the foe, staged with one wraith left hanging a while so nothing passes in front of them, then letting go as it falls. */
    private static void gatheringHold(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        var foe = server.computeOnServer(minecraft ->
        {
            var husk = spawn(minecraft, EntityTypes.HUSK, -3.5, FLAT_FEET, 1.5);
            HarvestWraith.raise(minecraft.overworld(), husk, player(minecraft), true);
            husk.discard();
            return husk(minecraft, 0.5, 6.5, 200);
        });
        // Long enough for the wraith to rise and the smoke of what was killed to clear
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            var wraith = wraiths(minecraft).getFirst();
            wraith.stoop(living(minecraft, foe), minecraft.overworld().getGameTime() + 60);
            net.voxelindustry.voidheart.common.content.mob.WraithStain.under(minecraft.overworld(), living(minecraft, foe).position(), 1, 4, 60);
        });
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 2.3, FLAT_FEET + 0.8, 6.5, 0.5, FLAT_FEET + 0.3, 6.5, 2);
        context.takeScreenshot("warp-blight-gathering-hands-rising");
        context.waitTicks(6);
        context.takeScreenshot("warp-blight-gathering-hands-holding");
        aimFrom(context, server, -1.3, FLAT_FEET + 0.8, 6.5, 0.5, FLAT_FEET + 0.3, 6.5, 2);
        context.takeScreenshot("warp-blight-gathering-hands-holding-other");
        aimFrom(context, server, 0.5, FLAT_FEET + 0.9, 8.6, 0.5, FLAT_FEET + 0.3, 6.5, 2);
        context.takeScreenshot("warp-blight-gathering-hands-holding-front");
        aimFrom(context, server, 4.5, FLAT_FEET + 2.5, 3.5, 0.5, FLAT_FEET + 0.5, 6.5, 2);
        context.takeScreenshot("warp-blight-gathering-hanging");

        // Its turn come, it falls, passes through and the hands let go and sink
        server.runOnServer(minecraft -> wraiths(minecraft).getFirst().stoop(living(minecraft, foe), minecraft.overworld().getGameTime()));
        waitFor(context, server, BlightBalance.GATHERING_FLIGHT_TICKS + 5, "Expected the hanging wraith to pass through",
                minecraft -> wraiths(minecraft).stream().allMatch(HarvestWraith::isSinking));
        aimFrom(context, server, 2.3, FLAT_FEET + 0.8, 6.5, 0.5, FLAT_FEET + 0.3, 6.5, 1);
        context.takeScreenshot("warp-blight-gathering-hands-opening");
        context.waitTicks(4);
        context.takeScreenshot("warp-blight-gathering-hands-sinking");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runCommand("kill @e[type=!player]");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        context.waitTicks(5);
    }

    /** The most a foe strays from where the Gathering found it, looked at only while a wraith still stoops on it. */
    /**
     * The Abyssal Horizon's hole draws from past the Pike's reach and swallows a skeleton's arrow loosed through it. With it open, a right click with an
     * empty hand drops the thrower through: they stand where it was with the spear back in their hand, it shrinks to a point holding what it held, then
     * bursts, dealing every crush it had left at once and throwing it out. Seen by the thrower, then from outside, then the ground they fell from.
     */
    private static void abyssalHorizon(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
        // Long enough for the last scene's husks to finish dying out of the frames
        context.waitTicks(25);
        context.runOnClient(minecraft ->
        {
            if (minecraft.gui.hud.isHidden())
                minecraft.gui.hud.toggle();
        });
        arm(server);
        // A pig beside where it lands and one past the Pike's reach but within this one's, neither able to walk but both moved as they are pushed
        var near = server.computeOnServer(minecraft -> rooted(minecraft, 2.5, SPEAR_Z));
        var far = server.computeOnServer(minecraft -> rooted(minecraft, 7.5, SPEAR_Z));
        aimFrom(context, server, 0.5, FLAT_FEET, 3.5, 0.5, FLAT_FEET, SPEAR_Z, 10);
        context.takeScreenshot("warp-blight-spear-in-hand");
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitTicks(5);
        context.takeScreenshot("warp-blight-spear-inventory");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);

        var center = throwHorizon(context, server);
        var farFrom = server.computeOnServer(minecraft -> living(minecraft, far).position().distanceTo(center));
        server.runOnServer(minecraft -> expect(spears(minecraft).getFirst().size() == SpearHole.WARP, "Expected the Horizon to open the wider hole"));
        context.waitTicks(BlightBalance.HOLE_OPEN_TICKS + 4);
        context.takeScreenshot("warp-blight-spear-hole");
        aimFrom(context, server, center.x + 5, FLAT_FEET, center.z, center.x, center.y, center.z, 1);
        context.takeScreenshot("warp-blight-spear-hole-side");

        // A skeleton's arrow loosed down through it, fast enough to cross it between two ticks, never reaches the floor
        var arrow = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var skeleton = spawn(minecraft, EntityTypes.SKELETON, center.x + 14, FLAT_FEET, center.z);
            skeleton.setNoAi(true);
            var shot = new Arrow(level, skeleton, new ItemStack(Items.ARROW), null);
            shot.setPos(center.x, center.y + 6, center.z);
            shot.shoot(0, -1, 0, 3, 0);
            level.addFreshEntity(shot);
            return shot.getUUID();
        });
        waitFor(context, server, 10, "Expected the hole to swallow the skeleton's arrow", minecraft -> minecraft.overworld().getEntity(arrow) == null);

        waitFor(context, server, 30, "Expected the hole to crush the pig beside it", minecraft -> living(minecraft, near).getHealth() < STURDY);
        server.runOnServer(minecraft ->
        {
            double farNow = living(minecraft, far).position().distanceTo(center);
            expect(farNow < farFrom - 0.5, "Expected the pig past the Pike's reach drawn in, " + farFrom + " then " + farNow);
        });
        aimFrom(context, server, 0.5, FLAT_FEET, 3.5, center.x, center.y, center.z, 1);
        context.takeScreenshot("warp-blight-spear-crushing");

        // Fall Through, as its thrower sees it: the ink rising, the glints in it, then the circle opening on the far side
        float before = server.computeOnServer(minecraft -> living(minecraft, near).getHealth());
        int heard = context.computeOnClient(minecraft -> FallThroughLook.heard());
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        // Where they stand is read as the hole starts collapsing, before what it holds bursts out against them
        var landed = new Vec3[1];
        waitFor(context, server, 3, "Expected the right click to drop the thrower through the hole", minecraft ->
        {
            if (spears(minecraft).isEmpty() || !spears(minecraft).getFirst().isCollapsing())
                return false;
            landed[0] = player(minecraft).position();
            return true;
        });
        expectClient(context, "Expected the fall on the thrower's screen", minecraft -> FallThroughLook.onScreen());
        waitForClient(context, 12, "Expected the circle to open", minecraft -> FallThroughLook.opening() > 0);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            double across = Math.hypot(landed[0].x - center.x, landed[0].z - center.z);
            expect(across < 0.6 && landed[0].y >= FLAT_FEET - 0.1 && landed[0].y < center.y,
                    "Expected the thrower standing where the hole was, " + center + ", stood at " + landed[0]);
            expect(player.getMainHandItem().is(VoidHeartItems.WARP_BLIGHT_SPEAR), "Expected the Horizon back in hand, holds " + player.getMainHandItem());
        });
        expectClient(context, "Expected the thrower's client to hear of the fall", minecraft -> FallThroughLook.heard() > heard);
        waitFor(context, server, BlightBalance.FALL_THROUGH_COLLAPSE_TICKS + BlightBalance.FALL_THROUGH_RING_TICKS + 5,
                "Expected the hole to burst and the spear left in it to go", minecraft -> spears(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            // Nothing is crushed while it collapses, so three crushes' worth can only be the burst
            float lost = before - living(minecraft, near).getHealth();
            expect(lost >= 3 * BlightBalance.WARP_HOLE_CRUSH_DAMAGE, "Expected the burst to deal what the hole had left at once, lost " + lost);
        });
        var thrower = server.computeOnServer(minecraft -> player(minecraft).position());
        waitForClient(context, 10, "Expected the client to follow its thrower through", minecraft -> minecraft.player.position().distanceTo(thrower) < 0.6);
        waitFor(context, server, 15, "Expected the burst to throw the pig it held out",
                minecraft -> living(minecraft, near).position().distanceTo(center) > SpearHole.WARP.radius() + 1);
        waitForClient(context, 20, "Expected the thrower's screen clear again", minecraft -> !FallThroughLook.onScreen());
        context.takeScreenshot("warp-blight-fall-out");
        // The test clock passes several ticks a wait, so each moment of the thrower's screen is held still to be captured
        float openedAt = context.computeOnClient(minecraft -> FallThroughLook.openedAt());
        float[] ages = { 0.8F, 1.6F, 3, openedAt + 0.6F, openedAt + 1.6F, openedAt + 2.6F, openedAt + 3.5F };
        String[] names = { "rising", "rising-late", "glints", "opening", "opening-mid", "opening-late", "opening-last" };
        for (int i = 0; i < ages.length; i++)
        {
            float age = ages[i];
            context.runOnClient(minecraft -> FallThroughLook.holdAt(age));
            context.waitTicks(1);
            context.takeScreenshot("warp-blight-fall-" + names[i]);
        }
        context.runOnClient(minecraft -> FallThroughLook.holdAt(-1));

        // Again, seen from in front of the thrower: the hole shrinking round them, what it holds gone dark, and the ring its burst runs out
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(25);
        arm(server);
        var held = server.computeOnServer(minecraft -> rooted(minecraft, 1.5, SPEAR_Z));
        aimFrom(context, server, 0.5, FLAT_FEET, 3.5, 0.5, FLAT_FEET, SPEAR_Z, 5);
        var again = throwHorizon(context, server);
        waitFor(context, server, 30, "Expected the hole to draw the pig in", minecraft -> living(minecraft, held).position().distanceTo(again) < 1.6);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(1);
        context.takeScreenshot("warp-blight-fall-collapse");
        context.waitTicks(1);
        context.takeScreenshot("warp-blight-fall-collapse-late");
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-fall-burst");
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-fall-ring");
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-fall-ring-late");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

        // The ground opening and closing where a thrower stood, looked down on from beside it
        var from = new Vec3(0.5, FLAT_FEET, 3.5);
        aimFrom(context, server, from.x + 2, FLAT_FEET, from.z - 2, from.x, from.y, from.z, 3);
        context.runOnClient(minecraft -> FallThroughLook.seen(from));
        context.waitTicks(1);
        context.takeScreenshot("warp-blight-fall-ground-opening");
        context.waitTicks(1);
        context.takeScreenshot("warp-blight-fall-ground-open");
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-fall-ground-closing");
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.waitTicks(10);
    }

    /**
     * Totality loads quicker, its bolt makes a warp link, and its links hold five. A left click at the air draws every thread taut: the pigs are dragged
     * together, struck for every other they meet and never shared, held bound and let go, and it waits before the next. Drawn taut, its threads snap
     * straight with glints running in, flashes pop where pigs meet, loops close round the bunch and snap at the end. The world is frozen and stepped
     * through the pull, and the look held at each age, since the test clock passes several ticks a wait. A killing blow on a warp link runs on whole, and
     * a sheep, which the tests' data won't let be dragged, stays put while the others come to it.
     */
    private static void totality(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(25);
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.removeAttached(EclipseLinks.LINK);
            player.removeAttached(EclipseLinks.CINCH_READY);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.WARP_BLIGHT_CROSSBOW));
            player.getInventory().add(new ItemStack(Items.ARROW, 16));
            heal(minecraft);
        });
        int charge = server.computeOnServer(minecraft -> CrossbowItem.getChargeDuration(player(minecraft).getMainHandItem(), player(minecraft)));
        expect(charge == BlightBalance.WARP_CROSSBOW_CHARGE_TICKS, "Expected Totality to load in " + BlightBalance.WARP_CROSSBOW_CHARGE_TICKS + " ticks, takes " + charge);

        double[][] places = { { -3.5, 8 }, { -1.5, 11 }, { 0.5, 7 }, { 2.5, 11 }, { 4.5, 8.5 } };
        var pigs = new ArrayList<UUID>();
        for (var place : places)
            pigs.add(server.computeOnServer(minecraft -> rooted(minecraft, place[0], place[1])));
        var middle = new Vec3(0.5, FLAT_FEET + 0.5, 9);
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, middle.x, FLAT_FEET + 1.5, middle.z, 5);
        context.takeScreenshot("warp-blight-crossbow-in-hand");

        // A real bolt makes a warp link, which holds longer, and four more stitched as bolts would fill it to five
        loadAndFire(context, server, pigs.get(2));
        server.runOnServer(minecraft ->
        {
            var link = player(minecraft).getAttachedOrElse(EclipseLinks.LINK, EclipseLink.NONE);
            long now = minecraft.overworld().getGameTime();
            expect(link.warp() && link.until() - now > BlightBalance.LINK_TICKS, "Expected Totality's bolt to make a warp link, got " + link + " at " + now);
            for (var pig : pigs)
                EclipseLinks.struck(player(minecraft), living(minecraft, pig), true);
            int members = player(minecraft).getAttached(EclipseLinks.LINK).members().size();
            expect(members == BlightBalance.WARP_LINK_MAX, "Expected the warp link to hold " + BlightBalance.WARP_LINK_MAX + ", holds " + members);
        });
        // Long enough for the bolt's hurt to wear off, so each pig takes Cinch's blows whole
        context.waitTicks(25);
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, middle.x, middle.y, middle.z, 3);
        context.takeScreenshot("warp-blight-cinch-threads");
        var before = new ArrayList<Float>();
        for (var pig : pigs)
            before.add(server.computeOnServer(minecraft -> living(minecraft, pig).getHealth()));

        // Frozen, the pull runs a tick at a time, the look held at an age a little past each
        int wielder = context.computeOnClient(minecraft -> minecraft.player.getId());
        server.runCommand("tick freeze");
        context.runOnClient(minecraft -> CinchLook.holdAt(0.6F));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 10, "Expected a left click at the air to draw the threads taut",
                minecraft -> player(minecraft).getAttachedOrElse(EclipseLinks.LINK, EclipseLink.NONE).cinchedAt() >= 0);
        waitForClient(context, 10, "Expected the client to see the link drawn taut", minecraft -> CinchLook.isCinching(wielder));
        context.waitTicks(2);
        context.takeScreenshot("warp-blight-cinch-taut");
        float[] pullAges = { 1.6F, 2.6F, 3.6F };
        String[] pullNames = { "pulling", "pulling-late", "meeting" };
        for (int i = 0; i < pullAges.length; i++)
        {
            float age = pullAges[i];
            context.runOnClient(minecraft -> CinchLook.holdAt(age));
            step(context, server, 1);
            context.takeScreenshot("warp-blight-cinch-" + pullNames[i]);
        }
        step(context, server, 1);
        server.runOnServer(minecraft ->
        {
            var together = Vec3.ZERO;
            for (var pig : pigs)
                together = together.add(living(minecraft, pig).position());
            together = together.scale(1D / pigs.size());
            for (int i = 0; i < pigs.size(); i++)
            {
                var pig = living(minecraft, pigs.get(i));
                double off = Math.hypot(pig.getX() - together.x, pig.getZ() - together.z);
                expect(off < 0.8, "Expected every pig dragged into the bunch, one stands " + off + " off at " + pig.position());
                float lost = before.get(i) - pig.getHealth();
                float blows = lost / BlightBalance.CINCH_DAMAGE;
                expect(lost >= 2 * BlightBalance.CINCH_DAMAGE && Math.abs(blows - Math.round(blows)) < 0.01,
                        "Expected each pig struck for every other it met and nothing shared, one lost " + lost);
            }
        });
        // Bound: run on a while, so this client sees the pigs arrive and their hurt fade, though the look is held where it closes
        context.runOnClient(minecraft -> CinchLook.holdAt(5));
        step(context, server, 10);
        context.waitTicks(4);
        // The loops closing round the bunch, then closed, from three sides for flicker, then crept round
        float[] boundAges = { 5, 9, 9, 9, 22 };
        String[] boundNames = { "closing", "bound", "bound-side", "bound-behind", "bound-late" };
        double[][] views = { { 0.5, 0.5 }, { 0.5, 0.5 }, { 6.5, 6 }, { 0.5, 16 }, { 0.5, 0.5 } };
        for (int i = 0; i < boundAges.length; i++)
        {
            float age = boundAges[i];
            context.runOnClient(minecraft -> CinchLook.holdAt(age));
            aimFrom(context, server, views[i][0], FLAT_FEET, views[i][1], middle.x, middle.y, middle.z, 3);
            expectClient(context, "Expected loops round the bound pigs", minecraft -> CinchLook.loopsDrawn() > 0);
            context.takeScreenshot("warp-blight-cinch-" + boundNames[i]);
        }
        // Close round the bunch at one held age, for flicker between the loops, the pigs and each other as the camera moves
        var bunch = server.computeOnServer(minecraft ->
        {
            var together = Vec3.ZERO;
            for (var pig : pigs)
                together = together.add(living(minecraft, pig).position());
            return together.scale(1D / pigs.size());
        });
        context.runOnClient(minecraft -> CinchLook.holdAt(9));
        for (int i = 0; i < SWEEP_VIEWS; i++)
        {
            double angle = Math.PI * 2 * i / SWEEP_VIEWS;
            aimFrom(context, server, bunch.x + Math.sin(angle) * SWEEP_REACH, FLAT_FEET, bunch.z + Math.cos(angle) * SWEEP_REACH, bunch.x, bunch.y + 0.6, bunch.z, 3);
            expectClient(context, "Expected loops round the bound pigs from close", minecraft -> CinchLook.loopsDrawn() > 0);
            context.takeScreenshot("warp-blight-cinch-sweep-" + i);
        }

        // Let go: run on, the client sees it out and its loops snap, held at two ages past that
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, middle.x, middle.y, middle.z, 1);
        context.runOnClient(minecraft -> CinchLook.holdAt(-1));
        server.runCommand("tick unfreeze");
        float[] released = { -1 };
        waitForClient(context, 80, "Expected the client to let the loops go", minecraft ->
        {
            released[0] = CinchLook.releasedAge(wielder);
            if (released[0] < 0)
                return false;
            CinchLook.holdAt(released[0] + 1.2F);
            return true;
        });
        context.waitTicks(1);
        context.takeScreenshot("warp-blight-cinch-snap");
        context.runOnClient(minecraft -> CinchLook.holdAt(released[0] + 3.2F));
        context.waitTicks(1);
        context.takeScreenshot("warp-blight-cinch-snap-late");
        context.runOnClient(minecraft -> CinchLook.holdAt(-1));
        waitFor(context, server, 40, "Expected the pigs let go in time",
                minecraft -> !player(minecraft).getAttachedOrElse(EclipseLinks.LINK, EclipseLink.NONE).isCinching(minecraft.overworld().getGameTime()));

        // It waits before the next: a left click at the air now does nothing
        long cinchedAt = server.computeOnServer(minecraft -> player(minecraft).getAttached(EclipseLinks.LINK).cinchedAt());
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 12, 9, 2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getAttached(EclipseLinks.LINK).cinchedAt() == cinchedAt, "Expected Cinch to wait before drawing taut again");
            long ready = player.getAttachedOrElse(EclipseLinks.CINCH_READY, 0L);
            expect(ready == cinchedAt + BlightBalance.CINCH_COOLDOWN_TICKS, "Expected Cinch ready again " + BlightBalance.CINCH_COOLDOWN_TICKS + " ticks on, at " + ready);
        });

        // A killing blow on a warp link runs on whole: the others each take a share of all it dealt, not only of the health it took
        var lethal = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.removeAttached(EclipseLinks.LINK);
            for (var pig : pigs.subList(0, 3))
                EclipseLinks.struck(player, living(minecraft, pig), true);
            living(minecraft, pigs.getFirst()).setHealth(3);
            return List.of(living(minecraft, pigs.get(1)).getHealth(), living(minecraft, pigs.get(2)).getHealth());
        });
        server.runOnServer(minecraft -> living(minecraft, pigs.getFirst()).hurtServer(minecraft.overworld(),
                minecraft.overworld().damageSources().playerAttack(player(minecraft)), 10));
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            float share = EclipseLink.shareOf(10);
            expect(!(minecraft.overworld().getEntity(pigs.getFirst()) instanceof LivingEntity first) || !first.isAlive(), "Expected the first pig killed");
            for (int i = 1; i <= 2; i++)
            {
                float health = living(minecraft, pigs.get(i)).getHealth();
                expect(Math.abs(health - (lethal.get(i - 1) - share)) < 0.01,
                        "Expected the killing blow run on whole, a pig at " + health + " from " + lethal.get(i - 1) + " with a share of " + share);
            }
        });

        // One that won't be dragged stays put, and the others are dragged to it
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(25);
        var anchor = server.computeOnServer(minecraft ->
        {
            var sheep = spawn(minecraft, EntityTypes.SHEEP, 0.5, FLAT_FEET, 9);
            sheep.setNoAi(true);
            sheep.setPersistenceRequired();
            return sheep.getUUID();
        });
        var left = server.computeOnServer(minecraft -> rooted(minecraft, -3.5, 8));
        var right = server.computeOnServer(minecraft -> rooted(minecraft, 4.5, 10));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.removeAttached(EclipseLinks.LINK);
            player.removeAttached(EclipseLinks.CINCH_READY);
            EclipseLinks.struck(player, living(minecraft, left), true);
            EclipseLinks.struck(player, living(minecraft, anchor), true);
            EclipseLinks.struck(player, living(minecraft, right), true);
        });
        var stood = server.computeOnServer(minecraft -> living(minecraft, anchor).position());
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 20, "Expected the pigs dragged to the sheep", minecraft ->
        {
            var player = player(minecraft);
            var link = player.getAttachedOrElse(EclipseLinks.LINK, EclipseLink.NONE);
            return link.cinchedAt() >= 0 && minecraft.overworld().getGameTime() >= link.cinchedAt() + BlightBalance.CINCH_PULL_TICKS;
        });
        server.runOnServer(minecraft ->
        {
            var sheep = living(minecraft, anchor);
            expect(sheep.position().distanceTo(stood) < 0.1, "Expected the sheep to stay put, moved to " + sheep.position());
            for (var pig : List.of(left, right))
            {
                double off = Math.hypot(living(minecraft, pig).getX() - stood.x, living(minecraft, pig).getZ() - stood.z);
                expect(off < 1.3, "Expected each pig dragged to the sheep, one stands " + off + " off");
            }
        });
        context.waitTicks(BlightBalance.CINCH_BOUND_TICKS + 10);
        context.getInput().pressKey(InputConstants.KEY_F1);

        // In the inventory it is the flat sprite, seeping
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitTicks(5);
        context.takeScreenshot("warp-blight-crossbow-inventory");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        server.runCommand("kill @e[type=!player]");
    }

    /** Loads Totality by holding right click, then looses it at a mob with a real click and waits for the bolt to strike. */
    private static void loadAndFire(ClientGameTestContext context, TestServerContext server, UUID target)
    {
        var at = server.computeOnServer(minecraft -> living(minecraft, target).getBoundingBox().getCenter());
        float health = server.computeOnServer(minecraft -> living(minecraft, target).getHealth());
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, at.x, at.y, at.z, 3);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(BlightBalance.WARP_CROSSBOW_CHARGE_TICKS + 4);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitFor(context, server, 10, "Expected Totality loaded", minecraft -> CrossbowItem.isCharged(player(minecraft).getMainHandItem()));
        context.takeScreenshot("warp-blight-crossbow-loaded");
        context.waitTicks(10);
        context.takeScreenshot("warp-blight-crossbow-loaded-held");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitFor(context, server, 40, "Expected the bolt to strike its pig", minecraft -> living(minecraft, target).getHealth() < health);
    }

    /** The Horizon in an empty inventory's hand, off its cooldown, the thrower whole and standing back from where it will land. */
    /** Steps the frozen server this many ticks, then waits for this client's clock to reach the last, since it trails the server's. */
    private static void step(ClientGameTestContext context, TestServerContext server, int ticks)
    {
        long target = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) + ticks;
        server.runCommand("tick step " + ticks);
        waitForClient(context, 40 + ticks, "Expected the client to see the stepped ticks", minecraft -> minecraft.level != null && minecraft.level.getGameTime() >= target);
    }

    private static void arm(TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 3.5 0 0");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(new ItemStack(VoidHeartItems.WARP_BLIGHT_SPEAR)));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.WARP_BLIGHT_SPEAR));
            heal(minecraft);
        });
    }

    /** Held back, let go, and the middle of the hole it opens. */
    private static Vec3 throwHorizon(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(BlightBalance.SPEAR_CHARGE_TICKS + 6);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitFor(context, server, 10, "Expected letting go to throw the Horizon", minecraft -> !spears(minecraft).isEmpty());
        waitFor(context, server, 40, "Expected the Horizon to open its hole where it landed", minecraft -> spears(minecraft).getFirst().hasOpened());
        return server.computeOnServer(minecraft -> spears(minecraft).getFirst().holeCenter());
    }

    private static List<ThrownBlightSpear> spears(MinecraftServer minecraft)
    {
        return List.copyOf(minecraft.overworld().getEntities(VoidHeartEntities.THROWN_BLIGHT_SPEAR, spear -> spear.isAlive()));
    }

    /** A pig that can't walk but is moved as it is pushed, which a mob without its wits wouldn't be. */
    private static UUID rooted(MinecraftServer minecraft, double x, double z)
    {
        var pig = spawn(minecraft, EntityTypes.PIG, x, FLAT_FEET, z);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(STURDY);
        pig.setHealth(STURDY);
        pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pig.setPersistenceRequired();
        return pig.getUUID();
    }

    private static final class HoldWatch
    {
        /** Looks it must have had while held, so a Gathering over before the first look can't pass unseen. */
        private static final int ENOUGH = 3;

        private final UUID foe;
        private final Vec3 from;
        private double most;
        private int    samples;

        private HoldWatch(UUID foe, Vec3 from)
        {
            this.foe = foe;
            this.from = from;
        }

        private void see(MinecraftServer minecraft)
        {
            if (wraiths(minecraft).stream().noneMatch(wraith -> wraith.stoopFoeId() >= 0))
                return;
            most = Math.max(most, living(minecraft, foe).position().distanceTo(from));
            samples++;
        }
    }

    private static List<HarvestWraith> wraiths(MinecraftServer minecraft)
    {
        return List.copyOf(minecraft.overworld().getEntities(VoidHeartEntities.HARVEST_WRAITH, wraith -> wraith.isAlive()));
    }

    private static UUID husk(MinecraftServer minecraft, double x, double z, float health)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, FLAT_FEET, z);
        husk.setNoAi(true);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        husk.setHealth(health);
        husk.setPersistenceRequired();
        return husk.getUUID();
    }

    /** A husk of full size, so worth a wraith, left with this much health. */
    private static UUID wounded(MinecraftServer minecraft, double x, double z, float health)
    {
        var husk = husk(minecraft, x, z, 20);
        living(minecraft, husk).setHealth(health);
        return husk;
    }

    private static void attack(ClientGameTestContext context, int afterTicks)
    {
        context.waitTicks(afterTicks);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the target alive");
        return living;
    }

    private static void expectOpen(TestServerContext server, UUID target, int expected, String when)
    {
        int open = server.computeOnServer(minecraft ->
        {
            long now = minecraft.overworld().getGameTime();
            return RapierStrikes.of(living(minecraft, target)).wounds().values().stream().mapToInt(wound -> wound.open(now)).sum();
        });
        expect(open == expected, "Expected " + expected + " open punctures " + when + ", got " + open);
    }
}
