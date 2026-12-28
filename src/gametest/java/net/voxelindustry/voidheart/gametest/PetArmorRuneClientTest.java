package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Armor runes on tamed creatures, for a survival owner: a Wound rune on a tamed wolf's armor answers a zombie's hit from the wolf, draws the armor's charge
 * and rests, while its owner's own hit and an untamed wolf's hit stay quiet; Brink answers once a tamed horse drops below a third of its health; Fall answers
 * a tamed wolf's and a tamed horse's landing around where they came down. The armor is named an armor carrier by its component, as no vanilla animal armor
 * is in the rune armor tag.
 */
public class PetArmorRuneClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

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
                // Midnight, so the zombies never burn on their own: fire also quenches a Stillness rune
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule fall_damage true");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                wound(context, server);
                quiet(context, server);
                brink(context, server);
                fall(context, server, EntityTypes.WOLF, Items.WOLF_ARMOR, "wolf");
                fall(context, server, EntityTypes.HORSE, Items.IRON_HORSE_ARMOR, "horse");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void wound(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.ARMOR, Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND);
        var wolf = pet(server, EntityTypes.WOLF, Items.WOLF_ARMOR, rune, true, Y);
        var zombie = target(server, 0.5, 2.0);
        aimCamera(server, -3.5, Y, 0.5, 0.5, Y + 0.5, 1.5);
        hurtBy(server, wolf, zombie, 2);
        context.waitTicks(2);
        expect(stilled(server, zombie), "A zombie's hit on the tamed wolf should answer Wound and still it");
        context.takeScreenshot("pet-armor-rune-wound");
        int left = charge(server, wolf);
        expect(left == full(rune) - RuneBalance.armorCost(rune), "Wound should draw the wolf armor's charge, left " + left);

        // Struck again right away, the armor rests
        server.runOnServer(minecraft -> living(minecraft, zombie).removeAllEffects());
        hurtBy(server, wolf, zombie, 2);
        context.waitTicks(2);
        expect(!stilled(server, zombie), "Wound should rest between answers");
        expect(charge(server, wolf) == left, "A resting Wound should not draw charge, left " + charge(server, wolf));
        context.waitTicks(RuneBalance.ARMOR_REST_TICKS + 2);
        hurtBy(server, wolf, zombie, 2);
        context.waitTicks(2);
        expect(stilled(server, zombie), "Wound should answer again once rested");
        reset(context, server);
    }

    /** The owner's own hit is an ally's and answers nothing, and an untamed wolf's armor answers no one. */
    private static void quiet(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.ARMOR, Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND);
        var tamed = pet(server, EntityTypes.WOLF, Items.WOLF_ARMOR, rune, true, Y);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            living(minecraft, tamed).hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 2);
        });
        context.waitTicks(2);
        expect(charge(server, tamed) == full(rune), "The owner's own hit should not answer Wound, left " + charge(server, tamed));
        reset(context, server);

        var wild = pet(server, EntityTypes.WOLF, Items.WOLF_ARMOR, rune, false, Y);
        var zombie = target(server, 0.5, 2.0);
        hurtBy(server, wild, zombie, 2);
        context.waitTicks(2);
        expect(!stilled(server, zombie), "An untamed wolf's armor should not answer Wound");
        expect(charge(server, wild) == full(rune), "An untamed wolf's armor should keep its charge, left " + charge(server, wild));
        reset(context, server);
    }

    /** Wolf armor takes every hit in the wolf's stead, so the brink is a horse's, whose armor only softens them. */
    private static void brink(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.ARMOR, Glyph.FIERY, Glyph.BOLT, Glyph.BRINK);
        var horse = pet(server, EntityTypes.HORSE, Items.IRON_HORSE_ARMOR, rune, true, Y);
        var zombie = target(server, 0.5, 6.0);
        server.runOnServer(minecraft ->
        {
            var living = living(minecraft, horse);
            living.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30);
            living.setHealth(30);
        });
        hurtBy(server, horse, zombie, 6);
        context.waitTicks(15);
        expect(!burning(server, zombie), "Brink should keep still above a third of the horse's health");
        hurtBy(server, horse, zombie, 20);
        waitFor(context, server, 30, () -> "The horse dropping below a third should answer Brink with a Fiery Bolt, horse health "
                        + server.computeOnServer(minecraft -> living(minecraft, horse).getHealth()) + ", armor charge " + charge(server, horse),
                minecraft -> living(minecraft, zombie).isOnFire());
        int left = charge(server, horse);
        expect(left == full(rune) - RuneBalance.armorCost(rune), "Brink should draw the horse armor's charge, left " + left);
        reset(context, server);
    }

    /** A landing from high enough answers Fall around where the creature came down, though nothing hurt it. */
    private static void fall(ClientGameTestContext context, TestServerContext server, EntityType<? extends Mob> type, Item armor, String name)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.ARMOR, Glyph.FIERY, Glyph.TOUCH, Glyph.FALL);
        var near = target(server, 2.0, 0.5);
        var far = target(server, 6.5, 0.5);
        var pet = pet(server, type, armor, rune, true, Y + 9);
        server.runOnServer(minecraft -> ((Mob) living(minecraft, pet)).setNoAi(false));
        waitFor(context, server, 80, "The " + name + " should land", minecraft -> living(minecraft, pet).onGround());
        context.waitTicks(2);
        expect(burning(server, near), "The " + name + "'s landing should answer Fall and set alight the zombie beside it");
        expect(!burning(server, far), "Fall should not reach a zombie 6 blocks off the " + name);
        expect(charge(server, pet) == full(rune) - RuneBalance.armorCost(rune), "Fall should draw the " + name + " armor's charge");
        reset(context, server);
    }

    // Scene

    /**
     * A creature still where it stands, wearing the armor named an armor carrier and charged with the rune, tamed by the player or wild.
     */
    private static UUID pet(TestServerContext server, EntityType<? extends Mob> type, Item armor, Rune rune, boolean tamed, double y)
    {
        return server.computeOnServer(minecraft ->
        {
            var pet = spawn(minecraft, type, 0.5, y, 0.5);
            pet.setNoAi(true);
            pet.setPersistenceRequired();
            if (tamed && pet instanceof TamableAnimal animal)
                animal.tame(player(minecraft));
            else if (tamed && pet instanceof AbstractHorse horse)
                horse.tameWithName(player(minecraft));
            var stack = new ItemStack(armor);
            stack.set(VoidHeartDataComponents.RUNE_CARRIER, RuneCarrier.ARMOR.id());
            stack.set(VoidHeartDataComponents.RUNE, rune);
            RuneHolders.setCharge(stack, RuneHolders.element(stack), RuneHolders.capacity(stack));
            expect(RuneHolders.charge(stack) == full(rune), "The " + stack + " should hold an armor piece's full charge for its rune");
            pet.setItemSlot(EquipmentSlot.BODY, stack);
            return pet.getUUID();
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

    /** The zombie hits the creature, past its grace after an earlier hit, so each call lands. */
    private static void hurtBy(TestServerContext server, UUID pet, UUID attacker, float damage)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var hurt = living(minecraft, pet);
            hurt.damageCooldownTime = 0;
            hurt.hurtServer(level, level.damageSources().mobAttack(living(minecraft, attacker)), damage);
        });
    }

    private static void reset(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        context.waitTicks(25);
        server.runCommand("kill @e[type=item]");
    }

    /** What an armor piece holds for the rune, sized by what each of its answers draws. */
    private static int full(Rune rune)
    {
        return RuneHolders.capacity(RuneCarrier.ARMOR, rune);
    }

    private static int charge(TestServerContext server, UUID pet)
    {
        return server.computeOnServer(minecraft -> RuneHolders.charge(living(minecraft, pet).getItemBySlot(EquipmentSlot.BODY)));
    }

    private static boolean burning(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).isOnFire());
    }

    private static boolean stilled(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).hasEffect(RuneContent.STILLED));
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the creature " + id + " to be there");
        return living;
    }
}
