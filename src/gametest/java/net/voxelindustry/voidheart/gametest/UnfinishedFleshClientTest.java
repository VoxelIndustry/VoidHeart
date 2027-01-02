package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.abomination.SensedFoes;
import net.voxelindustry.voidheart.client.screen.BodyRingScreen;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyAct;
import net.voxelindustry.voidheart.common.content.body.BodyContent;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.ExtendedBody;
import net.voxelindustry.voidheart.common.content.body.unfinished.Growth;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import net.voxelindustry.voidheart.common.content.body.unfinished.OrganBalance;
import net.voxelindustry.voidheart.common.content.body.unfinished.Unfinished;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

import java.util.Map;
import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Unfinished Flesh, in survival and by its keys: reagents eaten only by whoever has it, one organ taking another's place; feet climbing a wall up, down and
 * hanging on, fins swimming and breathing, horns charging, the gland spitting, quills pricking, eyes and ears finding what hides, and all of it kept by death.
 */
public class UnfinishedFleshClientTest implements FabricClientGameTest
{
    private static final Vec3 HOME = new Vec3(0.5, FLAT_FEET, 0.5);
    private static final int  WALL = 6;

    private static final Map<Organ, Item> RAW = Map.of(Organ.HOOKED_FEET, AbominationContent.HOOKED_DACTYL, Organ.FINS, AbominationContent.FANNED_CIRRUS,
            Organ.HORNS, AbominationContent.KNURLED_HORN, Organ.GLAND, AbominationContent.ACRID_GLAND, Organ.QUILLS, AbominationContent.BARBED_ELYTRON,
            Organ.EYES, AbominationContent.UNLIDDED_EYE, Organ.EARS, AbominationContent.WHORLED_COCHLEA);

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
                server.runCommand("gamerule immediate_respawn true");
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode survival @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                stand(context, server, HOME, HOME.add(0, 1.6, 10));

                eaten(context, server);
                climbs(context, server);
                swims(context, server);
                charges(context, server);
                spits(context, server);
                pricks(context, server);
                finds(context, server);
                ring(context, server);
                kept(context, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUse);
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keyShift);
                context.getInput().releaseKey(options -> options.keySprint);
                context.getInput().releaseKey(InputConstants.KEY_Z);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, Vec3 feet, Vec3 toward)
    {
        aimCamera(server, feet.x, feet.y, feet.z, toward.x, toward.y, toward.z);
        context.waitTicks(4);
        waitForClient(context, 40, "The player should stand on the ground", minecraft -> minecraft.player.onGround());
    }

    private static void bear(ClientGameTestContext context, TestServerContext server, Organ organ)
    {
        server.runOnServer(minecraft ->
        {
            Unfinished.hurry(player(minecraft));
            player(minecraft).setHealth(player(minecraft).getMaxHealth());
            Body.set(player(minecraft), ExtendedBody.PLAIN.with(BodyExtension.UNFINISHED_FLESH).growing(Optional.of(organ)));
        });
        waitForClient(context, 20, "The client should be told of it", minecraft -> Unfinished.has(minecraft.player, organ));
    }

    private static LivingEntity mob(MinecraftServer server, int id)
    {
        return (LivingEntity) server.overworld().getEntity(id);
    }

    /** A husk, which no daylight burns, rooted where it stands. */
    private static int husk(TestServerContext server, double x, double z)
    {
        return still(server, EntityTypes.HUSK, x, z);
    }

    private static int still(TestServerContext server, EntityType<? extends Mob> type, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, type, x, FLAT_FEET, z);
            mob.setPersistenceRequired();
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            return mob.getId();
        });
    }

    private static void away(TestServerContext server, int... ids)
    {
        server.runOnServer(minecraft ->
        {
            for (int id : ids)
                if (minecraft.overworld().getEntity(id) != null)
                    minecraft.overworld().getEntity(id).discard();
        });
    }

    private static Vec3 at(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> minecraft.player.position());
    }

    private static void hold(TestServerContext server, Item item)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(player(minecraft).getInventory().getSelectedSlot(), new ItemStack(item, 2)));
    }

    private static int held(MinecraftServer minecraft)
    {
        return player(minecraft).getMainHandItem().getCount();
    }

    /** Holds the use key a while, as long as it takes to eat. */
    private static void eat(ClientGameTestContext context)
    {
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(45);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(2);
    }

    private static void eaten(ClientGameTestContext context, TestServerContext server)
    {
        hold(server, AbominationContent.KNURLED_HORN);
        eat(context);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(held(minecraft) == 2 && Body.of(player).organ().isEmpty(), "Nobody should eat a reagent without Unfinished Flesh");
            var stack = new ItemStack(BodyContent.UNFINISHED_FLESH);
            expect(stack.getItem().finishUsingItem(stack, player.level(), player).isEmpty(), "Unfinished Flesh should be eaten");
            expect(Body.bears(player, BodyExtension.UNFINISHED_FLESH), "Eating it should have it borne");
            var second = new ItemStack(BodyContent.UNFINISHED_FLESH);
            expect(!second.getItem().finishUsingItem(second, player.level(), player).isEmpty(), "A second one should be refused and kept");
            player.removeAllEffects();
            expect(BodyAct.offeredBy(Body.of(player)).isEmpty(), "With no organ grown the key should offer nothing");
        });
        context.waitTicks(20);
        context.getInput().holdKey(options -> options.keyUse);
        waitFor(context, server, 60, "Held and used, a reagent should be eaten",
                minecraft -> Body.of(player(minecraft)).organ().equals(Optional.of(Organ.HORNS)));
        context.getInput().releaseKey(options -> options.keyUse);
        server.runOnServer(minecraft ->
        {
            expect(held(minecraft) == 1, "One should be eaten, not " + (2 - held(minecraft)));
            expect(!Unfinished.has(player(minecraft), Organ.HORNS), "Horns should take a while to grow");
        });
        context.waitTicks(2);
        context.takeScreenshot("organ-eaten-eyes");
        hold(server, AbominationContent.UNLIDDED_EYE);
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        expect(overlay(context).contains("still busy"), "While one grows another should be refused, not \"" + overlay(context) + "\"");
        waitFor(context, server, Growth.TICKS + 20, "The horns should be out", minecraft -> Unfinished.has(player(minecraft), Organ.HORNS));

        hold(server, AbominationContent.KNURLED_HORN);
        eat(context);
        expect(overlay(context).contains("already"), "The organ borne should be refused, not \"" + overlay(context) + "\"");
        server.runOnServer(minecraft -> expect(held(minecraft) == 2, "What is refused should be kept"));
        for (var organ : Organ.values())
        {
            if (organ == Organ.HORNS)
                continue;
            hold(server, RAW.get(organ));
            eat(context);
            server.runOnServer(minecraft ->
            {
                expect(Body.of(player(minecraft)).organ().equals(Optional.of(organ)), organ + " should take the last one's place");
                Unfinished.hurry(player(minecraft));
            });
        }
        server.runCommand("clear @a");
    }

    private static void climbs(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -3 %d %d 3 %d %d stone".formatted(FLAT_FEET, WALL, FLAT_FEET + 9, WALL + 2));
        var foot = new Vec3(0.5, FLAT_FEET, WALL - 0.5);
        bear(context, server, Organ.HORNS);
        stand(context, server, foot, foot.add(0, 1.62, 5));
        onto(context);
        context.waitTicks(15);
        expect(at(context).y < FLAT_FEET + 1.5, "Nobody should climb without the feet for it");
        letGo(context);

        bear(context, server, Organ.HOOKED_FEET);
        stand(context, server, foot, foot.add(0, 1.62, 5));
        onto(context);
        waitForClient(context, 60, "Jumping at a wall and keeping on should climb it", minecraft -> minecraft.player.getY() > FLAT_FEET + 5);
        context.takeScreenshot("organ-climbs-eyes");
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        double hung = at(context).y;
        letGo(context);
        context.waitTicks(30);
        expect(Math.abs(at(context).y - hung) < 0.1, "Sneaking should hang on, not go from " + hung + " to " + at(context).y);
        context.runOnClient(minecraft -> minecraft.player.setXRot(70));
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(20);
        double down = at(context).y;
        expect(down < hung - 0.8 && down > hung - 3, "Looking down should climb down at ease, from " + hung + " to " + down);
        waitForClient(context, 120, "They should come down to the ground", minecraft -> minecraft.player.onGround());
        letGo(context);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "Climbing down should not hurt"));

        stand(context, server, foot, foot.add(0, 1.62, 5));
        onto(context);
        waitForClient(context, 120, "They should come up over the top", minecraft -> minecraft.player.onGround() && minecraft.player.getY() > FLAT_FEET + 9);
        letGo(context);
        server.runCommand("fill -3 %d %d 3 %d %d air".formatted(FLAT_FEET, WALL, FLAT_FEET + 9, WALL + 2));
        stand(context, server, HOME, HOME.add(0, 1.6, 10));
    }

    private static void onto(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyJump);
        context.waitTicks(3);
        context.getInput().releaseKey(options -> options.keyJump);
    }

    private static void letGo(ClientGameTestContext context)
    {
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(2);
    }

    private static double swum(ClientGameTestContext context, TestServerContext server)
    {
        aimCamera(server, 0.5, FLAT_FEET + 1.2, 12, 0.5, FLAT_FEET + 1.2 + 1.62, 60);
        server.runOnServer(minecraft -> player(minecraft).setAirSupply(player(minecraft).getMaxAirSupply()));
        context.waitTicks(4);
        context.getInput().holdKey(options -> options.keySprint);
        context.getInput().holdKey(options -> options.keyUp);
        waitForClient(context, 30, "They should swim", minecraft -> minecraft.player.isSwimming());
        context.waitTicks(10);
        double from = at(context).z;
        context.waitTicks(30);
        double swum = at(context).z - from;
        context.getInput().releaseKey(options -> options.keySprint);
        letGo(context);
        return swum;
    }

    private static void swims(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -4 %d 10 5 %d 56 glass".formatted(FLAT_FEET, FLAT_FEET + 5));
        server.runCommand("fill -3 %d 11 4 %d 55 water".formatted(FLAT_FEET, FLAT_FEET + 5));
        bear(context, server, Organ.HORNS);
        double common = swum(context, server);
        server.runOnServer(minecraft -> expect(player(minecraft).getAirSupply() < player(minecraft).getMaxAirSupply(),
                "Without fins their air should run down"));
        bear(context, server, Organ.FINS);
        double finned = swum(context, server);
        context.takeScreenshot("organ-swims-eyes");
        expect(finned > common * 1.4, "Fins should swim faster: " + finned + " blocks against " + common);
        server.runOnServer(minecraft -> expect(player(minecraft).getAirSupply() == player(minecraft).getMaxAirSupply(),
                "With fins they should breathe in water"));
        server.runCommand("fill -4 %d 10 5 %d 56 air".formatted(FLAT_FEET, FLAT_FEET + 5));
        context.waitTicks(10);
        stand(context, server, HOME, HOME.add(0, 1.6, 10));
    }

    private static void charges(ClientGameTestContext context, TestServerContext server)
    {
        bear(context, server, Organ.HORNS);
        int foe = husk(server, 0.5, 6.5);
        context.waitTicks(5);
        context.getInput().pressKey(InputConstants.KEY_Z);
        waitFor(context, server, 20, "The charge should strike what it meets",
                minecraft -> mob(minecraft, foe).getHealth() <= mob(minecraft, foe).getMaxHealth() - 10);
        context.takeScreenshot("organ-gores-eyes");
        double met = at(context).z;
        expect(met > 2.5 && met < 7, "They should stop at whoever they struck, not at " + met);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            double thrown = mob(minecraft, foe).getZ() - 6.5;
            expect(thrown > 2.5, "Whoever is met should be thrown, not by " + thrown);
        });
        expect(at(context).z < met + 2, "The charge should be over");
        away(server, foe);

        stand(context, server, HOME, HOME.add(0, 1.6, 10));
        context.getInput().pressKey(InputConstants.KEY_Z);
        context.waitTicks(10);
        expect(at(context).z < 1, "They should rest between charges");
        context.waitTicks(OrganBalance.CHARGE_RESTS);
        context.getInput().pressKey(InputConstants.KEY_Z);
        context.waitTicks(OrganBalance.CHARGE_TICKS + 15);
        double run = at(context).z - HOME.z;
        expect(run > OrganBalance.CHARGE_BLOCKS * 0.7 && run < OrganBalance.CHARGE_BLOCKS * 1.5,
                "A charge that meets nobody should run about ten blocks, not " + run);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "A charge should not hurt them"));
        stand(context, server, HOME, HOME.add(0, 1.6, 10));
    }

    private static void spits(ClientGameTestContext context, TestServerContext server)
    {
        bear(context, server, Organ.GLAND);
        int foe = husk(server, 0.5, 7.5);
        int friend = still(server, EntityTypes.HUSK, 6.5, 0.5);
        stand(context, server, HOME, new Vec3(0.5, FLAT_FEET + 1.3, 7.5));
        context.getInput().pressKey(InputConstants.KEY_Z);
        context.waitTicks(2);
        context.takeScreenshot("organ-spits-eyes");
        waitFor(context, server, 40, "The acid should strike whoever it is spat at",
                minecraft -> mob(minecraft, foe).getHealth() <= mob(minecraft, foe).getMaxHealth() - 8);
        server.runOnServer(minecraft ->
        {
            expect(mob(minecraft, foe).hasEffect(VoidHeartEffects.CORRODED), "It should corrode them");
            expect(mob(minecraft, friend).getHealth() == mob(minecraft, friend).getMaxHealth(), "It should strike nobody aside");
        });
        float left = server.computeOnServer(minecraft -> mob(minecraft, foe).getHealth());
        context.getInput().pressKey(InputConstants.KEY_Z);
        context.waitTicks(15);
        server.runOnServer(minecraft -> expect(mob(minecraft, foe).getHealth() == left, "The gland should need to fill again"));
        away(server, foe, friend);
    }

    private static void pricks(ClientGameTestContext context, TestServerContext server)
    {
        bear(context, server, Organ.QUILLS);
        int foe = husk(server, 0.5, 2);
        server.runOnServer(minecraft ->
        {
            var striker = mob(minecraft, foe);
            var player = player(minecraft);
            float before = striker.getHealth();
            player.hurtServer(minecraft.overworld(), player.damageSources().mobAttack(striker), 10);
            float given = before - striker.getHealth();
            expect(given > 2.5F && given <= 10 * OrganBalance.QUILLS_SHARE + 0.01F, "Quills should hand back a share of a blow, not " + given);
        });
        // Past the grace both are left by the first
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var striker = mob(minecraft, foe);
            float then = striker.getHealth();
            player(minecraft).hurtServer(minecraft.overworld(), player(minecraft).damageSources().indirectMagic(striker, striker), 4);
            expect(striker.getHealth() == then, "Only what is struck by hand should prick, not a spell");
        });
        away(server, foe);
    }

    private static void finds(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 4 %d 5 9 %d 5 stone".formatted(FLAT_FEET, FLAT_FEET + 4));
        bear(context, server, Organ.EYES);
        int unseen = husk(server, -2, 9), plain = husk(server, 0.5, 10), walled = husk(server, 6.5, 7);
        server.runOnServer(minecraft ->
        {
            for (int id : new int[]{unseen, walled})
                mob(minecraft, id).addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, -1, 0, false, false));
        });
        waitForClient(context, 40, "Eyes should find what is invisible", minecraft -> SensedFoes.senses(unseen));
        expectClient(context, "Eyes should not see through a wall", minecraft -> !SensedFoes.senses(walled));
        expectClient(context, "What stands in plain sight by day needs no showing", minecraft -> !SensedFoes.senses(plain));
        freezeTime(server, "midnight");
        waitForClient(context, 60, "Eyes should find a monster in the dark",
                minecraft -> SensedFoes.senses(plain) && SensedFoes.isUnseen((LivingEntity) minecraft.level.getEntity(plain)));
        context.waitTicks(15);
        context.takeScreenshot("organ-sees-eyes");
        freezeTime(server, "noon");

        bear(context, server, Organ.EARS);
        waitForClient(context, 60, "Ears should not hear what keeps still",
                minecraft -> !SensedFoes.senses(unseen) && !SensedFoes.senses(plain) && !SensedFoes.senses(walled));
        server.runOnServer(minecraft ->
        {
            mob(minecraft, walled).removeAllEffects();
            mob(minecraft, walled).setLastHurtMob(mob(minecraft, unseen));
        });
        waitForClient(context, 40, "Ears should hear a fight through a wall",
                minecraft -> SensedFoes.senses(walled) && !SensedFoes.isUnseen((LivingEntity) minecraft.level.getEntity(walled)));
        context.takeScreenshot("organ-hears-eyes");
        bear(context, server, Organ.QUILLS);
        waitForClient(context, 40, "With the ears gone nothing should be heard", minecraft -> !SensedFoes.senses(walled));
        away(server, unseen, plain, walled);
        server.runCommand("fill 4 %d 5 9 %d 5 air".formatted(FLAT_FEET, FLAT_FEET + 4));
    }

    private static void ring(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var body = ExtendedBody.PLAIN.with(BodyExtension.UNFINISHED_FLESH).with(BodyExtension.FAR_HAND).with(BodyExtension.SHED_SKIN);
            Body.set(player(minecraft), body.growing(Optional.of(Organ.GLAND)));
            Unfinished.hurry(player(minecraft));
        });
        context.waitTicks(4);
        int foe = husk(server, 0.5, 7.5);
        stand(context, server, HOME, new Vec3(0.5, FLAT_FEET + 1.3, 7.5));
        context.getInput().holdKey(InputConstants.KEY_Z);
        waitForClient(context, 20, "Holding the key should open the ring", minecraft -> minecraft.gui.screen() instanceof BodyRingScreen);
        hover(context, context.computeOnClient(minecraft -> ((BodyRingScreen) minecraft.gui.screen()).plateCenter(BodyAct.SPIT)));
        context.waitTicks(3);
        context.takeScreenshot("organ-ring");
        context.getInput().releaseKey(InputConstants.KEY_Z);
        waitFor(context, server, 40, "Letting go over it should spit", minecraft -> mob(minecraft, foe).getHealth() < mob(minecraft, foe).getMaxHealth());
        away(server, foe);
        bear(context, server, Organ.HORNS);
    }

    private static void kept(ClientGameTestContext context, TestServerContext server)
    {
        bear(context, server, Organ.EYES);
        server.runCommand("kill @a");
        waitFor(context, server, 100, "They should come back", minecraft -> player(minecraft) != null && player(minecraft).isAlive());
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(Unfinished.has(player(minecraft), Organ.EYES), "Death should take nothing of it"));
        expectClient(context, "The client should know it was kept", minecraft -> Unfinished.has(minecraft.player, Organ.EYES));
    }
}
