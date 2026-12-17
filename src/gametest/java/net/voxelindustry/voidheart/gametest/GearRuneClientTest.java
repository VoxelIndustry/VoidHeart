package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge;
import net.voxelindustry.voidheart.common.content.rune.RuneGates;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Weapon and armor runes answering their triggers in play, for a survival player: Strike on a charged swing and not a hasty one, a Strike Bolt passing on
 * to the next foe, even from one it slew while a Touch on the slain is not paid; on a full bow draw and not a half one; Kill leaping from the slain to the
 * nearest foe; Wound on a creature's hit, then resting; Brink once as health drops below a third, and not for a hit already below it; Fall around a hurting
 * landing. Each answer draws the item's charge, a spent item or a rune heavier than its holder bears
 * does nothing, and setting a slate into a sword at the Graving Table takes memoriam and ink and lifting it out gives the slate back.
 */
public class GearRuneClientTest implements FabricClientGameTest
{
    private static final int      Y       = FLAT_FEET;
    private static final BlockPos TABLE   = new BlockPos(6, FLAT_FEET, 0);
    private static final int      CHARGED = 15;
    private static final String   FOREIGN = "It does not know your hand";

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
                server.runCommand("gamerule fall_damage true");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                strikeBySwing(context, server);
                strikeBolt(context, server);
                strikeBoltAlone(context, server);
                strikeKilling(context, server);
                strikeByBow(context, server);
                strikeByBowOnBlock(context, server);
                kill(context, server);
                wound(context, server);
                brinkAlreadyLow(context, server);
                brink(context, server);
                fallUnhurt(context, server);
                fall(context, server);
                spentAndForeign(context, server);
                graving(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void strikeBySwing(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        hold(server, Items.IRON_SWORD, rune);
        var zombie = target(server, 0.5, 2.5, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);

        swing(context);
        expect(burning(server, zombie), "A charged swing should answer Strike and set the zombie alight");
        int afterCharged = heldCharge(server);
        expect(afterCharged == RuneHolders.capacity(RuneCarrier.WEAPON, rune) - RuneBalance.castCost(rune), "A charged Strike should draw its cost, left " + afterCharged);
        context.takeScreenshot("gear-rune-strike");

        // A hasty swing right after lands, but the rune keeps still
        server.runOnServer(minecraft -> living(minecraft, zombie).clearFire());
        standBack(context, server, zombie, 0.5, 2.5);
        float before = health(server, zombie);
        swing(context);
        expect(health(server, zombie) < before, "The hasty swing should still land on the zombie");
        expect(!burning(server, zombie), "A hasty swing should not answer Strike");
        expect(heldCharge(server) == afterCharged, "A hasty swing should not draw the sword's charge, left " + heldCharge(server));
        reset(context, server);
    }

    private static void strikeBolt(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.WEAPON, Glyph.STILLNESS, Glyph.BOLT, Glyph.STRIKE);
        hold(server, Items.IRON_SWORD, rune);
        var struck = target(server, 0.5, 2.5, 200);
        var next = target(server, 4.5, 5.5, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);

        swing(context);
        context.takeScreenshot("gear-rune-strike-bolt");
        waitFor(context, server, 40, "A Strike Bolt should pass through the struck zombie and pin the next one",
                minecraft -> living(minecraft, next).hasEffect(RuneContent.PINNED));
        expect(!server.computeOnServer(minecraft -> living(minecraft, struck).hasEffect(RuneContent.PINNED)),
                "The bolt should fly on from the struck zombie, not pin it");
        int left = heldCharge(server);
        expect(left == RuneHolders.capacity(RuneCarrier.WEAPON, rune) - RuneBalance.castCost(rune), "The Strike Bolt should draw its cost, left " + left);
        reset(context, server);
    }

    private static void strikeBoltAlone(ClientGameTestContext context, TestServerContext server)
    {
        // With no other foe the bolt lands on the one struck, ignoring the cooldown the blow left, so it harms on top of the blow
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
            player(minecraft).getInventory().setSelectedSlot(0);
        });
        tp(server, 0.5, Y, 0.5);
        float blow = struckFor(context, server);

        hold(server, Items.IRON_SWORD, rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.BOLT, Glyph.STRIKE));
        float both = struckFor(context, server);
        expect(both >= blow + RuneBalance.FIERY_BOLT_DAMAGE - 0.01F,
                "A Fiery Strike Bolt with no other foe should harm the struck zombie on top of the blow: blow alone " + blow + ", with the bolt " + both);

        // Every other form landing on the one struck ignores that cooldown too
        hold(server, Items.IRON_SWORD, rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.BEAM, Glyph.STRIKE));
        float beam = struckFor(context, server);
        expect(beam >= blow + RuneBalance.FIERY_LINE_DAMAGE - 0.01F,
                "A Fiery Strike Beam should harm the struck zombie on top of the blow: blow alone " + blow + ", with the beam " + beam);

        // Quenched on a pinned zombie, the bolt lands no damage, so the cooldown the blow left stays armed
        hold(server, Items.IRON_SWORD, rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.BOLT, Glyph.STRIKE));
        var pinned = target(server, 0.5, 2.5, 200);
        server.runOnServer(minecraft ->
        {
            var zombie = living(minecraft, pinned);
            zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 600));
            zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(RuneContent.PINNED, 200, 0));
        });
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        server.runOnServer(minecraft ->
        {
            var zombie = living(minecraft, pinned);
            expect(!zombie.hasEffect(RuneContent.PINNED), "The Fiery bolt should quench the zombie's pin");
            expect(200 - zombie.getHealth() <= blow + 0.01F, "A quenched bolt should add no damage to the blow, lost " + (200 - zombie.getHealth()));
            expect(zombie.damageCooldownTime > 0, "A quenched bolt should leave the blow's hurt cooldown armed");
        });
        reset(context, server);
    }

    /**
     * Health a fire-proof zombie lost to one charged swing of what the player holds.
     */
    private static float struckFor(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = target(server, 0.5, 2.5, 200);
        // Fire's own ticks would blur the bolt's damage
        server.runOnServer(minecraft -> living(minecraft, zombie).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 600)));
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        float lost = 200 - health(server, zombie);
        expect(lost > 0, "The charged swing should land on the zombie");
        reset(context, server);
        return lost;
    }

    private static void strikeKilling(ClientGameTestContext context, TestServerContext server)
    {
        // A Bolt's Strike on a killing blow flies on from the slain to the next foe
        var bolt = rune(RuneCarrier.WEAPON, Glyph.STILLNESS, Glyph.BOLT, Glyph.STRIKE);
        hold(server, Items.IRON_SWORD, bolt);
        var weak = target(server, 0.5, 2.5, 1);
        var next = target(server, 4.5, 5.5, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        expect(dead(server, weak), "The charged swing should kill the weak zombie");
        waitFor(context, server, 40, "A Strike Bolt on a killing blow should fly on and pin the next zombie",
                minecraft -> living(minecraft, next).hasEffect(RuneContent.PINNED));
        int left = heldCharge(server);
        expect(left == RuneHolders.capacity(RuneCarrier.WEAPON, bolt) - RuneBalance.castCost(bolt), "The killing Strike Bolt should draw its cost, left " + left);
        reset(context, server);

        // A Touch's Strike on a killing blow has nothing to land on and is not paid
        var touch = rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        hold(server, Items.IRON_SWORD, touch);
        var slain = target(server, 0.5, 2.5, 1);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        expect(dead(server, slain), "The charged swing should kill the weak zombie");
        expect(heldCharge(server) == RuneHolders.capacity(RuneCarrier.WEAPON, touch), "A Touch Strike on a killing blow should not draw charge, left " + heldCharge(server));
        reset(context, server);
    }

    private static void strikeByBow(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.BOLT, Glyph.STRIKE);
        hold(server, Items.BOW, rune);
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(8, new ItemStack(Items.ARROW, 16)));
        var zombie = target(server, 0.5, 5.5, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.5, 5.5, 10);

        // Half drawn, the arrow lands but the rune keeps still
        draw(context, 10);
        waitFor(context, server, 30, "The half drawn arrow should hit the zombie", minecraft -> living(minecraft, zombie).getHealth() < 200);
        context.waitTicks(3);
        expect(!burning(server, zombie), "A half drawn shot should not answer Strike");

        server.runOnServer(minecraft -> living(minecraft, zombie).damageCooldownTime = 0);
        draw(context, 25);
        waitFor(context, server, 30, "A full draw landing should answer Strike with Fiery", minecraft -> living(minecraft, zombie).isOnFire());
        int left = heldCharge(server);
        expect(left == RuneHolders.capacity(RuneCarrier.WEAPON, rune) - RuneBalance.castCost(rune), "The bow's Strike should draw its own charge, left " + left);
        // Once the full draw's crit trail has faded from in front of the camera
        context.waitTicks(10);
        context.takeScreenshot("gear-rune-bow");
        reset(context, server);
    }

    /** A full draw that comes down on a block answers there: a Fiery Burst lights the zombie standing beside where the arrow struck. */
    private static void strikeByBowOnBlock(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.BURST, Glyph.STRIKE);
        hold(server, Items.BOW, rune);
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(8, new ItemStack(Items.ARROW, 16)));
        server.runCommand("fill 0 " + Y + " 7 0 " + (Y + 2) + " 7 stone");
        var beside = target(server, 2.0, 6.0, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.5, 7, 10);
        draw(context, 25);
        waitFor(context, server, 40, "An arrow from a full draw coming down on the stone should answer Strike with a Fiery Burst there",
                minecraft -> living(minecraft, beside).isOnFire());
        expect(health(server, beside) < 200 || burning(server, beside), "The zombie beside the arrow should be caught in the Burst");
        int left = heldCharge(server);
        expect(left == RuneHolders.capacity(RuneCarrier.WEAPON, rune) - RuneBalance.castCost(rune), "The Burst on the stone should draw the bow's charge once, left " + left);
        context.waitTicks(5);
        context.takeScreenshot("gear-rune-bow-block");
        server.runCommand("fill 0 " + Y + " 7 0 " + (Y + 2) + " 7 air");
        reset(context, server);
    }

    private static void kill(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.WEAPON, Glyph.STILLNESS, Glyph.TOUCH, Glyph.KILL);
        hold(server, Items.IRON_SWORD, rune);
        var weak = target(server, 0.5, 2.5, 1);
        var next = target(server, 3.5, 4.5, 200);
        var far = target(server, 7.5, 2.5, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        swing(context);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(weak) == null || !living(minecraft, weak).isAlive()),
                "The weak zombie should have died");
        expect(stilled(server, next), "Kill should leap from the slain to the nearest foe and still it");
        expect(!stilled(server, far), "Kill should land on the nearest foe only");
        int left = heldCharge(server);
        expect(left == RuneHolders.capacity(RuneCarrier.WEAPON, rune) - RuneBalance.castCost(rune), "Kill should draw its cost, left " + left);
        context.takeScreenshot("gear-rune-kill");
        reset(context, server);
    }

    private static void wound(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.ARMOR, Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND);
        wear(server, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE, rune);
        var zombie = target(server, 0.5, 2.0, 200);
        hurtBy(server, zombie, 2);
        context.waitTicks(2);
        expect(stilled(server, zombie), "A creature's hit should answer Wound and still it");
        int left = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getItemBySlot(EquipmentSlot.CHEST)));
        expect(left == RuneHolders.capacity(RuneCarrier.ARMOR, rune) - RuneBalance.armorCost(rune), "Wound should draw the chestplate's charge, left " + left);

        // Struck again right away, the piece rests
        server.runOnServer(minecraft -> clearEffects(minecraft, zombie));
        float beforeSecond = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        hurtBy(server, zombie, 2);
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() < beforeSecond), "The second hit should have landed on the wearer");
        expect(!stilled(server, zombie), "Wound should rest between answers");
        int rested = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getItemBySlot(EquipmentSlot.CHEST)));
        expect(rested == left, "A resting Wound should not draw charge, left " + rested);
        context.waitTicks(RuneBalance.ARMOR_REST_TICKS + 2);
        hurtBy(server, zombie, 2);
        context.waitTicks(2);
        expect(stilled(server, zombie), "Wound should answer again once rested");
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            heal(minecraft);
        });
        reset(context, server);
    }

    /**
     * Already below a third, a hit armor softens must not answer Brink, though its health plus the damage the hit reports before armor stands above it.
     * Runs before the brink scene, so the helmet isn't resting from an answer.
     */
    private static void brinkAlreadyLow(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.ARMOR, Glyph.FIERY, Glyph.BOLT, Glyph.BRINK);
        wear(server, EquipmentSlot.HEAD, Items.IRON_HELMET, rune);
        float low = 6;
        float hit = 6;
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            player.setHealth(low);
            expect(low < player.getMaxHealth() * RuneBalance.BRINK_SHARE, "The wearer should start below a third of their health");
        });
        var zombie = target(server, 0.5, 5.5, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 5.5, 3);
        grounded(server);
        hurtBy(server, zombie, hit);
        context.waitTicks(15);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() < low, "The hit should have landed on the wearer");
            expect(player.getHealth() + hit >= player.getMaxHealth() * RuneBalance.BRINK_SHARE,
                    "Armor should soften the hit enough that health plus its unarmored damage stands above a third, health " + player.getHealth());
        });
        expect(!burning(server, zombie), "A hit on a wearer already below a third should not answer Brink");
        int left = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getItemBySlot(EquipmentSlot.HEAD)));
        expect(left == RuneHolders.capacity(RuneCarrier.ARMOR, rune), "A quiet Brink should not draw the helmet's charge, left " + left);
        server.runOnServer(minecraft ->
        {
            for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
                player(minecraft).setItemSlot(slot, ItemStack.EMPTY);
            heal(minecraft);
        });
        reset(context, server);
    }

    private static void brink(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.ARMOR, Glyph.FIERY, Glyph.BOLT, Glyph.BRINK);
        wear(server, EquipmentSlot.HEAD, Items.IRON_HELMET, rune);
        server.runOnServer(GameTestKit::heal);
        var zombie = target(server, 0.5, 5.5, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 5.5, 3);
        grounded(server);
        // Down to about two thirds, through the helmet: still above the brink
        hurtBy(server, zombie, 6);
        context.waitTicks(15);
        expect(!burning(server, zombie), "Brink should keep still above a third of health");
        hurtBy(server, zombie, 10);
        context.waitTicks(2);
        context.takeScreenshot("gear-rune-brink");
        waitFor(context, server, 30, "Dropping below a third should answer Brink with a Fiery Bolt", minecraft -> living(minecraft, zombie).isOnFire());
        int left = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getItemBySlot(EquipmentSlot.HEAD)));
        expect(left == RuneHolders.capacity(RuneCarrier.ARMOR, rune) - RuneBalance.armorCost(rune), "Brink should draw the helmet's charge, left " + left);

        // A further hit below a third, and even a fresh fall from full health, stay quiet while it rests
        server.runOnServer(minecraft -> living(minecraft, zombie).clearFire());
        hurtBy(server, zombie, 2);
        context.waitTicks(15);
        expect(!burning(server, zombie), "A hit already below a third should not answer Brink again");
        server.runOnServer(GameTestKit::heal);
        hurtBy(server, zombie, 16);
        context.waitTicks(15);
        expect(!burning(server, zombie), "Brink should rest after answering");
        int rested = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getItemBySlot(EquipmentSlot.HEAD)));
        expect(rested == left, "A resting Brink should not draw charge, left " + rested);
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            heal(minecraft);
        });
        reset(context, server);
    }

    /** A landing from high enough answers Fall even when it doesn't hurt. */
    private static void fallUnhurt(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.ARMOR, Glyph.FIERY, Glyph.TOUCH, Glyph.FALL);
        wear(server, EquipmentSlot.FEET, Items.IRON_BOOTS, rune);
        server.runCommand("gamerule fall_damage false");
        server.runOnServer(GameTestKit::heal);
        var near = target(server, 2.0, 0.5, 200);
        aimCamera(server, 0.5, Y + 9, 0.5, 3.5, Y, 0.5);
        grounded(server);
        waitFor(context, server, 80, "The player should land", minecraft -> player(minecraft).onGround() && player(minecraft).getY() < Y + 0.5);
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() == player(minecraft).getMaxHealth()), "The landing should not have hurt");
        expect(burning(server, near), "A landing from high enough should answer Fall though it didn't hurt");
        server.runCommand("gamerule fall_damage true");
        server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY));
        reset(context, server);
        // The boots rest before the next landing
        context.waitTicks(RuneBalance.ARMOR_REST_TICKS);
    }

    private static void fall(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.ARMOR, Glyph.FIERY, Glyph.TOUCH, Glyph.FALL);
        wear(server, EquipmentSlot.FEET, Items.IRON_BOOTS, rune);
        server.runOnServer(GameTestKit::heal);
        var near = target(server, 2.0, 0.5, 200);
        var far = target(server, 5.5, 0.5, 200);
        aimCamera(server, 0.5, Y + 9, 0.5, 3.5, Y, 0.5);
        grounded(server);
        waitFor(context, server, 80, "The player should land", minecraft -> player(minecraft).onGround() && player(minecraft).getY() < Y + 0.5);
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth()), "The landing should have hurt");
        expect(burning(server, near), "A hurting landing should answer Fall and set alight the zombie within 3 blocks");
        expect(!burning(server, far), "Fall should not reach a zombie 5 blocks off");
        // Stepped back to see both: the near one burning, the far one not
        aimCamera(server, -1.5, Y, 0.5, 3.5, Y + 1, 0.5);
        context.waitTicks(3);
        context.takeScreenshot("gear-rune-fall");
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            heal(minecraft);
        });
        reset(context, server);
    }

    private static void spentAndForeign(ClientGameTestContext context, TestServerContext server)
    {
        // Spent: no charge, no answer
        var rune = rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        hold(server, Items.IRON_SWORD, rune);
        server.runOnServer(minecraft -> RuneHolders.setCharge(player(minecraft).getMainHandItem(), Glyph.FIERY, 0));
        var zombie = target(server, 0.5, 2.5, 200);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, CHARGED);
        float before = health(server, zombie);
        swing(context);
        expect(health(server, zombie) < before, "The spent sword's swing should still land");
        expect(!burning(server, zombie), "A spent rune should not answer Strike");
        expect(heldCharge(server) == 0, "A spent sword should stay spent, holds " + heldCharge(server));

        // Foreign: a rune heavier than the holder bears does nothing, and says so
        standBack(context, server, zombie, 0.5, 2.5);
        server.runOnServer(minecraft ->
        {
            RuneHolders.setCharge(player(minecraft).getMainHandItem(), Glyph.FIERY, RuneBalance.WEAPON_CHARGE);
            setIntField(knowledge(minecraft), PlayerKnowledge.class, "attunement", 0);
            int bears = knowledge(minecraft).bearableStrain(Knowledge.rules());
            expect(rune.weight() > bears, "With no attunement the player should bear less than the rune's " + rune.weight() + ", bears " + bears);
        });
        context.waitTicks(CHARGED);
        swing(context);
        expect(!burning(server, zombie), "A rune heavier than its holder bears should not answer");
        expect(heldCharge(server) == RuneBalance.WEAPON_CHARGE, "A refused rune should not draw charge, holds " + heldCharge(server));
        var shown = overlay(context);
        expect(shown.contains(FOREIGN), "The holder should be told the rune doesn't know their hand, overlay shows '" + shown + "'");
        server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
        reset(context, server);
    }

    private static void graving(ClientGameTestContext context, TestServerContext server)
    {
        var rune = rune(RuneCarrier.WEAPON, Glyph.STILLNESS, Glyph.TOUCH, Glyph.STRIKE);
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
            table(minecraft).setOwner(UUID.randomUUID());
            table(minecraft).work().setItem(0, new ItemStack(Items.IRON_SWORD));
            player(minecraft).getInventory().clearContent();
            GravingTableBlock.open(player(minecraft), TABLE);
        });
        context.waitTicks(5);
        // Without memoriam and ink the sword won't take the slate
        setSlate(server, rune);
        expect(!server.computeOnServer(minecraft -> menu(minecraft).workStack().has(VoidHeartDataComponents.RUNE)),
                "A sword should refuse a slate without memoriam and ink");
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setItem(0, new ItemStack(VoidHeartItems.MEMORIAM_SHARD, RuneBalance.GEAR_MEMORIAM));
            player(minecraft).getInventory().setItem(1, new ItemStack(RuneContent.GRAVING_INK, RuneBalance.GEAR_INK));
        });
        context.waitTicks(2);
        // Before Graven Arms, the sword still refuses, and keeps nothing of the price
        setSlate(server, rune);
        server.runOnServer(minecraft ->
        {
            expect(!menu(minecraft).workStack().has(VoidHeartDataComponents.RUNE), "A sword should refuse a slate before Graven Arms");
            var slate = new ItemStack(RuneContent.slate(rune.slate()));
            slate.set(VoidHeartDataComponents.RUNE, rune);
            menu(minecraft).setCarried(slate);
            expect("arms".equals(menu(minecraft).setRefusal()), "The refusal should name the missing research, got " + menu(minecraft).setRefusal());
            menu(minecraft).setCarried(ItemStack.EMPTY);
            expect(player(minecraft).getInventory().countItem(VoidHeartItems.MEMORIAM_SHARD) == RuneBalance.GEAR_MEMORIAM,
                    "A refused slate should take no memoriam");
            knowledge(minecraft).grant(RuneGates.INSCRIBED_ARMS);
        });
        context.waitTicks(2);
        setSlate(server, rune);
        server.runOnServer(minecraft ->
        {
            expect(rune.equals(menu(minecraft).workStack().get(VoidHeartDataComponents.RUNE)), "The sword should take the slate's rune");
            var inventory = player(minecraft).getInventory();
            expect(inventory.countItem(VoidHeartItems.MEMORIAM_SHARD) == 0 && inventory.countItem(RuneContent.GRAVING_INK) == 0,
                    "Setting the slate should take the memoriam and ink");
        });
        // A second slate is refused for the one already in it
        server.runOnServer(minecraft ->
        {
            var slate = new ItemStack(RuneContent.slate(rune.slate()));
            slate.set(VoidHeartDataComponents.RUNE, rune);
            menu(minecraft).setCarried(slate);
            expect("held".equals(menu(minecraft).setRefusal()), "The refusal should name the slate already set, got " + menu(minecraft).setRefusal());
        });
        context.waitTicks(5);
        context.takeScreenshot("graving-slate-already-held");
        server.runOnServer(minecraft -> menu(minecraft).setCarried(ItemStack.EMPTY));
        // Lifted back out, the slate comes back with its glyphs and the sword is bare
        server.runOnServer(minecraft ->
        {
            menu(minecraft).clickMenuButton(player(minecraft), GravingMenu.takeSlateButton());
            var carried = menu(minecraft).getCarried();
            expect(carried.is(RuneContent.slate(rune.slate())) && rune.equals(carried.get(VoidHeartDataComponents.RUNE)),
                    "Lifting the slate out should give back the graved slate, got " + carried);
            expect(!menu(minecraft).workStack().has(VoidHeartDataComponents.RUNE), "The sword should be bare once the slate is lifted out");
            var inventory = player(minecraft).getInventory();
            expect(inventory.countItem(VoidHeartItems.MEMORIAM_SHARD) == RuneBalance.GEAR_MEMORIAM && inventory.countItem(RuneContent.GRAVING_INK) == 0,
                    "Lifting the slate out should give back the memoriam and not the ink");
            menu(minecraft).setCarried(ItemStack.EMPTY);
            player(minecraft).closeContainer();
        });
        context.waitTicks(2);
    }

    private static void setSlate(TestServerContext server, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            var slate = new ItemStack(RuneContent.slate(rune.slate()));
            slate.set(VoidHeartDataComponents.RUNE, rune);
            menu(minecraft).setCarried(slate);
            menu(minecraft).clickMenuButton(player(minecraft), GravingMenu.setSlateButton());
            menu(minecraft).setCarried(ItemStack.EMPTY);
        });
    }

    // Scene

    private static void hold(TestServerContext server, Item item, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setItem(0, charged(new ItemStack(item), rune));
            player(minecraft).getInventory().setSelectedSlot(0);
            expectBears(minecraft, rune);
        });
        tp(server, 0.5, Y, 0.5);
    }

    private static void wear(TestServerContext server, EquipmentSlot slot, Item item, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setItem(0, ItemStack.EMPTY);
            player(minecraft).setItemSlot(slot, charged(new ItemStack(item), rune));
            expectBears(minecraft, rune);
        });
        tp(server, 0.5, Y, 0.5);
        grounded(server);
    }

    /**
     * Clears the creatures and lets the last ones finish dying, then takes up what they dropped, so nothing of one scene shows in the next.
     */
    private static void reset(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        context.waitTicks(25);
        server.runCommand("kill @e[type=item]");
    }

    private static void expectBears(MinecraftServer minecraft, Rune rune)
    {
        int bears = Knowledge.of(minecraft, player(minecraft).getUUID()).bearableStrain(Knowledge.rules());
        expect(rune.weight() <= bears, "The test rune weighs " + rune.weight() + ", more than the " + bears + " the player bears");
    }

    /**
     * Ends the flight aimFrom keeps up, so the player stands, or falls.
     */
    private static void grounded(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
    }

    private static ItemStack charged(ItemStack stack, Rune rune)
    {
        stack.set(VoidHeartDataComponents.RUNE, rune);
        RuneHolders.setCharge(stack, RuneHolders.element(stack), RuneHolders.capacity(stack));
        expect(RuneHolders.charge(stack) == RuneHolders.capacity(stack), "The " + stack + " should hold a full charge");
        return stack;
    }

    private static UUID target(TestServerContext server, double x, double z, float health)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, Y, z);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(health, 1));
            zombie.setHealth(health);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    /**
     * Puts a zombie the last swing knocked back where it stood, out of the grace an earlier hit gives it, so the next swing reaches it and lands.
     */
    private static void standBack(ClientGameTestContext context, TestServerContext server, UUID id, double x, double z)
    {
        server.runOnServer(minecraft ->
        {
            var zombie = living(minecraft, id);
            zombie.snapTo(x, Y, z, 90, 0);
            zombie.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            zombie.damageCooldownTime = 0;
        });
        context.waitTicks(2);
    }

    /**
     * The creature hits the player where they stood, past the player's grace after an earlier hit, so each call lands and the last hit's knockback
     * hasn't carried them off.
     */
    private static void hurtBy(TestServerContext server, UUID attacker, float damage)
    {
        tp(server, 0.5, Y, 0.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().mobAttack(living(minecraft, attacker)), damage);
        });
    }

    private static void swing(ClientGameTestContext context)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static void draw(ClientGameTestContext context, int ticks)
    {
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(ticks);
        context.getInput().releaseKey(options -> options.keyUse);
    }

    private static int heldCharge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
    }

    private static float health(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).getHealth());
    }

    private static boolean dead(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntity(id) == null || !living(minecraft, id).isAlive());
    }

    private static boolean burning(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).isOnFire());
    }

    private static boolean stilled(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).hasEffect(RuneContent.STILLED));
    }

    private static void clearEffects(MinecraftServer minecraft, UUID id)
    {
        living(minecraft, id).removeAllEffects();
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the creature " + id + " to be there");
        return living;
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }

    private static GravingMenu menu(MinecraftServer minecraft)
    {
        return (GravingMenu) player(minecraft).containerMenu;
    }

    // Runes

    /**
     * The first packing of the glyphs on a Lesser slate that reads as a rune on the carrier.
     */
    static Rune rune(RuneCarrier carrier, Glyph... glyphs)
    {
        return rune(SlateSize.LESSER, carrier, glyphs);
    }

    /**
     * The first packing of the glyphs on a slate of this size that reads as a rune on the carrier.
     */
    static Rune rune(SlateSize slate, RuneCarrier carrier, Glyph... glyphs)
    {
        var rune = pack(Rune.blank(slate), List.of(glyphs), carrier);
        if (rune == null)
            throw new AssertionError("No packing of " + List.of(glyphs) + " reads on " + carrier);
        return rune;
    }

    private static @Nullable Rune pack(Rune rune, List<Glyph> glyphs, RuneCarrier carrier)
    {
        if (glyphs.isEmpty())
            return (carrier == RuneCarrier.FACE || carrier == RuneCarrier.COMPLEX_NODE ? RuneEffects.resolveLaid(rune, carrier) : RuneEffects.resolve(rune, carrier)) != null ? rune : null;
        int grid = rune.slate().grid();
        for (int y = 0; y < grid; y++)
            for (int x = 0; x < grid; x++)
                for (int rotation = 0; rotation < 4; rotation++)
                {
                    if (rune.refusal(glyphs.getFirst(), x, y, rotation) != null)
                        continue;
                    var packed = pack(rune.with(new Rune.Placement(glyphs.getFirst(), x, y, rotation)), glyphs.subList(1, glyphs.size()), carrier);
                    if (packed != null)
                        return packed;
                }
        return null;
    }
}
