package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The profane glyphs the Deities teach, used by a survival player: finishing a Deities research teaches its glyph; a Hunger Touch from a staff wounds a zombie,
 * mends its caster and corrupts them; a Teeth-tempered Fiery Touch leaves the zombie burning and bleeding; a Fiery Gullet lights a zombie further from its
 * point than a Burst reaches; and a sword's Glut rune answers a kill by lighting the next foe, corrupting its wielder.
 */
public class ProfaneGlyphClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "midnight");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule natural_health_regeneration false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runOnServer(minecraft -> knowledge(minecraft).attune(4));
            clearArea(server, 0);

            taught(server);
            hunger(context, server);
            teeth(context, server);
            bloodless(context, server);
            gullet(context, server);
            glut(context, server);
        }
    }

    // (a) Each of the first four Deities teaches its profane glyph

    private static void taught(TestServerContext server)
    {
        expect(!knows(server, HUNGER), "Hunger should be unknown before its research");
        server.runOnServer(minecraft ->
        {
            for (var name : new String[]{"hunger_beneath", "litany_of_teeth", "gullet", "maw"})
                knowledge(minecraft).grant(Identifier.fromNamespaceAndPath("voidheart", name));
        });
        for (var glyph : new Glyph[]{HUNGER, TEETH, GULLET, GLUT})
            expect(knows(server, glyph), "Finishing its Deities research should teach " + glyph);
    }

    // (b) Hunger's Touch wounds, mends its caster from the harm it did, and corrupts them

    private static void hunger(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 3);
        // Below 18 food a player never mends on their own, so only Hunger can mend them here
        server.runOnServer(minecraft ->
        {
            player(minecraft).setHealth(8);
            player(minecraft).getFoodData().setFoodLevel(10);
            player(minecraft).getFoodData().setSaturation(0);
        });
        int before = corruption(server);
        giveStaff(server, staffRune(HUNGER, TOUCH));
        castAt(context, server, 0.5, Y + 1.2, 3);
        context.takeScreenshot("profane-hunger");
        expect(health(server, zombie) < 200, "Hunger's Touch should wound the zombie, health " + health(server, zombie));
        float mended = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(mended > 8, "Hunger should mend its caster from the harm it did, health " + mended);
        int after = corruption(server);
        // Corruption fades a little out of the void, at most a point in these few ticks
        expect(after >= before + RuneBalance.PROFANE_CORRUPTION - 1, "A Hunger rune should corrupt its caster, from " + before + " to " + after);
        reset(context, server);
    }

    // (c) Teeth leave the wound a Fiery Touch burns open bleeding

    private static void teeth(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 3);
        giveStaff(server, staffRune(FIERY, TOUCH, TEETH));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(server.computeOnServer(minecraft -> living(minecraft, zombie).isOnFire()), "A toothed Fiery Touch should still set the zombie alight");
        expect(server.computeOnServer(minecraft -> living(minecraft, zombie).hasEffect(RuneContent.BLEEDING)), "Teeth should leave the zombie bleeding");
        reset(context, server);
    }

    // (c') Nothing without blood bleeds, however toothed the wound

    private static void bloodless(ClientGameTestContext context, TestServerContext server)
    {
        UUID golem = server.computeOnServer(minecraft ->
        {
            var spawned = spawn(minecraft, EntityTypes.IRON_GOLEM, 0.5, Y, 3);
            spawned.setNoAi(true);
            spawned.setPersistenceRequired();
            return spawned.getUUID();
        });
        giveStaff(server, staffRune(FIERY, TOUCH, TEETH));
        castAt(context, server, 0.5, Y + 1.2, 3);
        expect(server.computeOnServer(minecraft -> living(minecraft, golem).isOnFire() || living(minecraft, golem).getHealth() < living(minecraft, golem).getMaxHealth()),
                "A toothed Fiery Touch should still harm the iron golem");
        expect(!server.computeOnServer(minecraft -> living(minecraft, golem).hasEffect(RuneContent.BLEEDING)), "An iron golem has no blood to bleed");
        for (EntityType<? extends Mob> type : List.<EntityType<? extends Mob>>of(VoidHeartEntities.AUTOMATON, VoidHeartEntities.LEGIONARY, VoidHeartEntities.KERNACIAN_DRAGOON, VoidHeartEntities.VOID_SKELETON))
        {
            boolean bled = server.computeOnServer(minecraft ->
            {
                var spawned = spawn(minecraft, type, 4.5, Y, 6);
                spawned.setNoAi(true);
                boolean took = spawned.addEffect(new MobEffectInstance(RuneContent.BLEEDING, 100, 0));
                spawned.discard();
                return took;
            });
            expect(!bled, type.toShortString() + " has no blood to bleed");
        }
        reset(context, server);
    }

    // (d) A Fiery Gullet reaches further than a Burst would

    private static void gullet(ClientGameTestContext context, TestServerContext server)
    {
        var center = zombie(server, 0.5, 8);
        double beyondBurst = (RuneBalance.BURST_RADIUS + RuneBalance.GULLET_RADIUS) / 2;
        var edge = zombie(server, 0.5, 8 + beyondBurst);
        giveStaff(server, staffRune(FIERY, GULLET));
        castAt(context, server, 0.5, Y + 1.2, 8);
        context.takeScreenshot("profane-gullet");
        expect(server.computeOnServer(minecraft -> living(minecraft, center).isOnFire()), "The Gullet should light the zombie at its throat");
        expect(server.computeOnServer(minecraft -> living(minecraft, edge).isOnFire()), "The Gullet should reach a zombie " + beyondBurst + " blocks out, past a Burst");
        reset(context, server);
    }

    // (e) A sword's Glut rune answers a kill, lighting the next foe, and corrupts its wielder

    private static void glut(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.WEAPON, FIERY, TOUCH, GLUT);
        server.runOnServer(minecraft ->
        {
            var sword = new ItemStack(Items.IRON_SWORD);
            sword.set(VoidHeartDataComponents.RUNE, rune);
            RuneHolders.setCharge(sword, FIERY, RuneHolders.capacity(sword));
            player(minecraft).getInventory().setItem(0, sword);
            player(minecraft).getInventory().setSelectedSlot(0);
        });
        var slain = zombie(server, 0.5, 2.5);
        server.runOnServer(minecraft -> living(minecraft, slain).setHealth(1));
        var next = zombie(server, 2.5, 4.5);
        int before = corruption(server);
        aimFrom(context, server, 0.5, Y, 0.5, 0.5, Y + 1.2, 2.5, 15);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.takeScreenshot("profane-glut");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(slain) == null || !living(minecraft, slain).isAlive()),
                "The struck zombie should be slain");
        expect(server.computeOnServer(minecraft -> living(minecraft, next).isOnFire()), "Glut should answer the kill, lighting the next zombie");
        int after = corruption(server);
        expect(after >= before + RuneBalance.PROFANE_CORRUPTION - 1, "A Glut rune should corrupt its wielder, from " + before + " to " + after);
        reset(context, server);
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
            var element = rune.single(GlyphRole.ELEMENT).orElseThrow();
            if (RuneHolders.holdsCharge(element))
                RuneHolders.setCharge(staff, element, RuneHolders.capacity(staff));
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
        server.runOnServer(minecraft -> player(minecraft).getMainHandItem().remove(VoidHeartDataComponents.RUNE_REST));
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
        server.runOnServer(minecraft -> Corruption.set(player(minecraft), 0));
        context.waitTicks(5);
    }

    private static boolean knows(TestServerContext server, Glyph glyph)
    {
        return server.computeOnServer(minecraft -> knowledge(minecraft).knowsGlyph(glyph, Knowledge.tree(minecraft.registryAccess())));
    }

    private static int corruption(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> Corruption.get(player(minecraft)));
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
