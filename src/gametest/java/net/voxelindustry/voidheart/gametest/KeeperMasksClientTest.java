package net.voxelindustry.voidheart.gametest;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;
import net.voxelindustry.voidheart.common.content.palatine.mask.MaskEntities;
import net.voxelindustry.voidheart.common.content.palatine.mask.MaskState;
import net.voxelindustry.voidheart.common.content.palatine.mask.MaskStoop;
import net.voxelindustry.voidheart.common.content.palatine.mask.NightjarsMask;
import net.voxelindustry.voidheart.common.content.palatine.mask.VergersMask;
import net.voxelindustry.voidheart.common.content.palatine.mask.WallGuard;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The keepers' masks in a real client. A keeper slain leaves its mask to whoever fought it, once. Each shows over the face, before a helmet too, its light
 * showing in the dark. The Pallbearer's lands an unheard blow far harder and hushes a sneaking wearer to a keeper that goes by its ears; the Verger's turns
 * blows from the front with a wall at its wearer's back and at no other time. The Nightjar's takes a falling wearer through a foe unhurt and brings a flyer
 * down; the Gisant's stands their reflection across a foe, which strikes with their third blow; the Handmaiden's has hands hold a foe to a wall by it.
 */
public class KeeperMasksClientTest implements FabricClientGameTest
{
    private static final int   SETTLE_TICKS = 10;
    /** How many steps to each side the view turns in a sweep, and how far each is. */
    private static final int   SWEEP_STEPS = 2;
    private static final float SWEEP_DEGREES = 3;
    private static final int   CLOSE_FOV    = 30;
    private static final double X = 0.5, Z = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule natural_health_regeneration false");
            server.runCommand("difficulty normal");
            world.getConnection().waitForChunksRender();
            clearScene(server);
            clearArea(server, 0);
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 0");
            context.waitTicks(SETTLE_TICKS);
            var saved = saveClient(context);
            int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
            try
            {
                hideGui(context, true);
                left(context, server);
                worn(context, server);
                context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                pallbearer(context, server);
                verger(context, server);
                nightjar(context, server);
                gisant(context, server);
                handmaiden(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void wear(MinecraftServer minecraft, KeeperMask mask)
    {
        expect(TrinketsApi.getAttachment(player(minecraft)).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0).set(new ItemStack(KeeperMasks.item(mask))),
                mask + "'s mask should go in the relic slot");
        expect(KeeperMasks.wears(player(minecraft), mask), mask + "'s mask should be worn from the relic slot");
    }

    private static void takeOff(MinecraftServer minecraft)
    {
        TrinketsApi.getAttachment(player(minecraft)).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0).set(ItemStack.EMPTY);
    }

    /** A creature that stands where it is put and takes a great deal of killing. */
    private static Mob dummy(MinecraftServer minecraft, double x, double y, double z)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, y, z);
        husk.setNoAi(true);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        return husk;
    }

    private static float struck(LivingEntity creature, Runnable blow)
    {
        float before = creature.getHealth();
        creature.damageCooldownTime = 0;
        blow.run();
        return before - creature.getHealth();
    }

    /** Two keepers slain by one player leave them one mask. */
    private static void left(ClientGameTestContext context, TestServerContext server)
    {
        for (int time = 0; time < 2; time++)
        {
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var keeper = spawn(minecraft, KeeperContent.PALLBEARER, X, FLAT_FEET, Z + 40);
                expect(keeper.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 5), "The keeper should take the blow");
                keeper.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
                expect(!keeper.isAlive(), "The keeper should be slain");
            });
            context.waitTicks(25);
            server.runOnServer(minecraft -> expect(player(minecraft).getInventory().countItem(KeeperMasks.item(KeeperMask.PALLBEARER)) == 1,
                    "Whoever fought it should be left one mask in all, not " + player(minecraft).getInventory().countItem(KeeperMasks.item(KeeperMask.PALLBEARER))));
        }
        server.runOnServer(minecraft ->
        {
            expect(!MaskState.get(minecraft).owes(player(minecraft).getUUID()), "Nothing should be owed once it is given");
            player(minecraft).getInventory().clearContent();
        });
        waitFor(context, server, 200, "The slain keepers should be gone", minecraft -> minecraft.overworld().getEntities(KeeperContent.PALLBEARER, keeper -> true).isEmpty());
    }

    private static void worn(ClientGameTestContext context, TestServerContext server)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            minecraft.options.fov().set(CLOSE_FOV);
        });
        for (var mask : KeeperMask.values())
        {
            server.runOnServer(minecraft -> wear(minecraft, mask));
            context.waitTicks(SETTLE_TICKS);
            context.takeScreenshot("keeper-mask-" + mask.keeper());
        }
        server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)));
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot("keeper-mask-helmed");
        server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
        freezeTime(server, "midnight");
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot("keeper-mask-dark");
        sweep(context, server);
        freezeTime(server, "noon");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot("keeper-mask-first-person");
    }

    /** The glow in the dark from a few steps of the same turn, everything else held still, so that anything flickering as the view moves shows. */
    private static void sweep(ClientGameTestContext context, TestServerContext server)
    {
        float yaw = context.computeOnClient(minecraft -> minecraft.player.getYRot());
        server.runCommand("tick freeze");
        try
        {
            for (int step = -SWEEP_STEPS; step <= SWEEP_STEPS; step++)
            {
                float turned = yaw + step * SWEEP_DEGREES;
                context.runOnClient(minecraft -> minecraft.player.setYRot(turned));
                context.waitTicks(2);
                context.takeScreenshot("keeper-mask-sweep-" + (step + SWEEP_STEPS));
            }
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.player.setYRot(yaw));
            server.runCommand("tick unfreeze");
        }
    }

    private static void pallbearer(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            var blow = level.damageSources().playerAttack(player);
            wear(minecraft, KeeperMask.PALLBEARER);
            var husk = dummy(minecraft, X, FLAT_FEET, Z + 2);
            float unheard = struck(husk, () -> husk.hurtServer(level, blow, 6));
            float after = struck(husk, () -> husk.hurtServer(level, blow, 6));
            expect(Math.abs(unheard - 24) < 0.01, "A blow on a foe that hasn't noticed its wearer should land four times over, not for " + unheard);
            expect(Math.abs(after - 6) < 0.01, "Once struck, a foe has noticed them and the next blow is a common one, not " + after);
            husk.discard();
            var hunter = dummy(minecraft, X, FLAT_FEET, Z + 2);
            hunter.setTarget(player);
            float hunted = struck(hunter, () -> hunter.hurtServer(level, blow, 6));
            expect(Math.abs(hunted - 6) < 0.01, "A foe hunting them has noticed them, but took " + hunted);
            hunter.discard();

            // Only once it stands does it listen
            spawn(minecraft, KeeperContent.PALLBEARER, X, FLAT_FEET, Z + 24);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var keeper = (Pallbearer) minecraft.overworld().getEntities(KeeperContent.PALLBEARER, found -> true).getFirst();
            expect(keeper.isCalm(), "The keeper should be at its procession");
            player.setShiftKeyDown(true);
            expect(player.dampensVibrations(), "Sneaking under the mask should dampen every vibration");
            player.gameEvent(GameEvent.BLOCK_DESTROY);
            expect(keeper.isCalm(), "A keeper should not hear a sneaking wearer break a block");
            player.setShiftKeyDown(false);
            expect(!player.dampensVibrations(), "Standing, its wearer should be heard again");
            player.gameEvent(GameEvent.BLOCK_DESTROY);
            expect(!keeper.isCalm(), "A keeper should hear them break one standing");
            keeper.discard();
        });
    }

    private static void verger(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var pos : BlockPos.betweenClosed(-2, FLAT_FEET, -1, 2, FLAT_FEET + 3, -1))
                minecraft.overworld().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            wear(minecraft, KeeperMask.VERGER);
        });
        // The wall's face is at z 0, and the player's back 0.3 off their middle
        server.runCommand("tp @a " + X + " " + FLAT_FEET + " 0.4 0 0");
        context.waitTicks(SETTLE_TICKS);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            var husk = dummy(minecraft, X, FLAT_FEET, 2.4);
            var blow = level.damageSources().mobAttack(husk);
            expect(VergersMask.braced(player), "They should stand with the wall at their back");
            player.setHealth(20);
            float turned = struck(player, () -> player.hurtServer(level, blow, 10));
            expect(Math.abs(turned - 10 * WallGuard.LANDS) < 0.01, "A blow from the front should be mostly turned, not land for " + turned);
            husk.setPos(X + 2, FLAT_FEET, 0.4);
            player.setHealth(20);
            float aside = struck(player, () -> player.hurtServer(level, blow, 10));
            expect(Math.abs(aside - 10) < 0.01, "One from the side should land whole, not for " + aside);
            husk.setPos(X, FLAT_FEET, 2.4);
            takeOff(minecraft);
            player.setHealth(20);
            float bare = struck(player, () -> player.hurtServer(level, blow, 10));
            expect(Math.abs(bare - 10) < 0.01, "Without the mask the wall should be no help, but it took " + bare);
            wear(minecraft, KeeperMask.VERGER);
            player.setHealth(20);
        });
        server.runCommand("tp @a " + X + " " + FLAT_FEET + " 2 0 0");
        context.waitTicks(SETTLE_TICKS);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            var husk = dummy(minecraft, X, FLAT_FEET, 4);
            float open = struck(player, () -> player.hurtServer(level, level.damageSources().mobAttack(husk), 10));
            expect(Math.abs(open - 10) < 0.01, "Away from the wall a blow should land whole, not for " + open);
            level.getEntities(EntityTypes.HUSK, found -> true).forEach(net.minecraft.world.entity.Entity::discard);
            player.setHealth(20);
        });
    }

    private static void nightjar(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            wear(minecraft, KeeperMask.NIGHTJAR);
            player(minecraft).setHealth(20);
            dummy(minecraft, X, FLAT_FEET, 6);
        });
        server.runCommand("tp @a " + X + " " + (FLAT_FEET + 14) + " 6 0 40");
        // Off the ground first
        context.waitTicks(6);
        waitFor(context, server, 100, "They should land", minecraft -> player(minecraft).onGround());
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var husk = minecraft.overworld().getEntities(EntityTypes.HUSK, found -> true).getFirst();
            float hurt = husk.getMaxHealth() - husk.getHealth();
            expect(hurt > MaskStoop.LEAST && hurt <= MaskStoop.MOST, "Falling through a foe should strike it once, hard, not for " + hurt);
            expect(player(minecraft).getHealth() == 20, "The fall should be forgiven them, but they have " + player(minecraft).getHealth());
            husk.discard();

            var flyer = spawn(minecraft, EntityTypes.VEX, X, FLAT_FEET + 12, 6);
            flyer.setNoAi(true);
            flyer.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            flyer.setHealth(1000);
        });
        server.runCommand("tp @a " + X + " " + (FLAT_FEET + 22) + " 6 0 40");
        waitFor(context, server, 100, "They should go through the flyer", minecraft -> minecraft.overworld().getEntities(EntityTypes.VEX, found -> true).getFirst().getHealth() < 1000);
        server.runOnServer(minecraft ->
        {
            var flyer = minecraft.overworld().getEntities(EntityTypes.VEX, found -> true).getFirst();
            expect(NightjarsMask.isDowned(flyer), "A flyer gone through should be knocked out of the air");
            // Given its wings back, it would stay up but for that
            flyer.setNoAi(false);
        });
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var flyer = minecraft.overworld().getEntities(EntityTypes.VEX, found -> true).getFirst();
            expect(flyer.getY() < FLAT_FEET + 2, "The flyer should be driven to the ground, but is at " + flyer.getY());
            flyer.discard();
        });
        server.runOnServer(minecraft ->
        {
            takeOff(minecraft);
            player(minecraft).setHealth(20);
        });
        server.runCommand("tp @a " + X + " " + (FLAT_FEET + 9) + " 6 0 0");
        waitFor(context, server, 100, "Without the mask the fall should hurt", minecraft -> player(minecraft).getHealth() < 20);
        server.runOnServer(minecraft ->
        {
            player(minecraft).setHealth(20);
        });
    }

    /** Strikes with the player's own hand swinging, so the pictures show it. */
    private static void strike(MinecraftServer minecraft, LivingEntity foe)
    {
        var player = player(minecraft);
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        foe.damageCooldownTime = 0;
        foe.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), 10);
    }

    private static void gisant(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            wear(minecraft, KeeperMask.GISANT);
            player(minecraft).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            dummy(minecraft, X, FLAT_FEET, 12).setYRot(180);
            // Beside the reflection, out of its wearer's own reach
            dummy(minecraft, X - 1.4, FLAT_FEET, 13.6);
        });
        server.runCommand("tp @a " + X + " " + FLAT_FEET + " 10.0 0 5");
        context.waitTicks(SETTLE_TICKS);
        server.runOnServer(minecraft ->
        {
            strike(minecraft, minecraft.overworld().getEntities(EntityTypes.HUSK, found -> found.getZ() < 13).getFirst());
            var stands = minecraft.overworld().getEntities(MaskEntities.STEEL_REFLECTION, found -> true);
            expect(stands.size() == 1 && Math.abs(stands.getFirst().getZ() - 14) < 0.1, "Their reflection should stand across the foe from them, at " + player(minecraft).position()
                    + ", but stands at " + stands.stream().map(net.minecraft.world.entity.Entity::position).toList());
        });
        context.waitTicks(3);
        context.takeScreenshot("keeper-mask-gisant-rising");
        context.waitTicks(10);
        context.takeScreenshot("keeper-mask-gisant-reflection");
        shootFrom(context, server, "keeper-mask-gisant-side", X + 5, FLAT_FEET + 1, 12, 90, 5, minecraft ->
                strike(minecraft, minecraft.overworld().getEntities(EntityTypes.HUSK, found -> found.getZ() < 13).getFirst()));
        server.runOnServer(minecraft ->
        {
            var beside = minecraft.overworld().getEntities(EntityTypes.HUSK, found -> found.getZ() > 13).getFirst();
            expect(beside.getHealth() == beside.getMaxHealth(), "The reflection shouldn't strike before the third blow");
            strike(minecraft, minecraft.overworld().getEntities(EntityTypes.HUSK, found -> found.getZ() < 13).getFirst());
        });
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var foe = minecraft.overworld().getEntities(EntityTypes.HUSK, found -> found.getZ() < 13).getFirst();
            var beside = minecraft.overworld().getEntities(EntityTypes.HUSK, found -> found.getZ() > 13).getFirst();
            expect(Math.abs(foe.getMaxHealth() - foe.getHealth() - 37) < 0.1, "With the third blow the reflection should land its own, not " + (foe.getMaxHealth() - foe.getHealth()) + " in all");
            expect(Math.abs(beside.getMaxHealth() - beside.getHealth() - 7) < 0.1, "And on whoever stands before it, not " + (beside.getMaxHealth() - beside.getHealth()));
            minecraft.overworld().getEntities(EntityTypes.HUSK, found -> true).forEach(net.minecraft.world.entity.Entity::discard);
        });
        waitFor(context, server, 40, "With its foe gone it should sink", minecraft -> minecraft.overworld().getEntities(MaskEntities.STEEL_REFLECTION, found -> true).isEmpty());
        server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY));
    }

    /** A picture from beside the player, who stays where they stand, through a marker the camera is given to. */
    private static void shootFrom(ClientGameTestContext context, TestServerContext server, String name, double x, double y, double z, float yaw, float pitch,
                                  java.util.function.Consumer<MinecraftServer> just)
    {
        server.runCommand("summon minecraft:armor_stand " + x + " " + y + " " + z + " {Marker:1b,Invisible:1b,NoGravity:1b,Tags:[\"eye\"],Rotation:[" + yaw + "f," + pitch + "f]}");
        context.waitTicks(5);
        context.runOnClient(minecraft -> minecraft.setCameraEntity(java.util.stream.StreamSupport.stream(minecraft.level.entitiesForRendering().spliterator(), false)
                .filter(found -> found.getType() == EntityTypes.ARMOR_STAND).findFirst().orElseThrow()));
        context.waitTicks(3);
        server.runOnServer(just::accept);
        context.waitTicks(3);
        context.takeScreenshot(name);
        context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
        server.runCommand("kill @e[tag=eye]");
        context.waitTicks(3);
    }

    private static void handmaiden(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var pos : BlockPos.betweenClosed(-3, FLAT_FEET, 20, 3, FLAT_FEET + 3, 20))
                minecraft.overworld().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            wear(minecraft, KeeperMask.HANDMAIDEN);
            // Out of the wall's reach, then within it
            dummy(minecraft, X, FLAT_FEET, 14);
        });
        server.runCommand("tp @a " + X + " " + FLAT_FEET + " 16.2 0 5");
        context.waitTicks(SETTLE_TICKS);
        server.runOnServer(minecraft ->
        {
            var husk = minecraft.overworld().getEntities(EntityTypes.HUSK, found -> true).getFirst();
            strike(minecraft, husk);
            expect(minecraft.overworld().getEntities(MaskEntities.STONE_HANDS, found -> true).isEmpty(), "No hands should come where no wall is near");
            husk.discard();
            dummy(minecraft, X, FLAT_FEET, 18.4).setYRot(180);
        });
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            strike(minecraft, minecraft.overworld().getEntities(EntityTypes.HUSK, found -> true).getFirst());
            expect(minecraft.overworld().getEntities(MaskEntities.STONE_HANDS, found -> true).size() == 1, "Hands should come for a foe struck by a wall");
        });
        context.waitTicks(4);
        context.takeScreenshot("keeper-mask-handmaiden-reach");
        context.waitTicks(12);
        context.takeScreenshot("keeper-mask-handmaiden-hold");
        server.runOnServer(minecraft ->
        {
            var husk = minecraft.overworld().getEntities(EntityTypes.HUSK, found -> true).getFirst();
            expect(husk.getZ() > 19.5, "They should have drawn it to the wall, but it is at " + husk.getZ());
            // Woken, it can't leave
            husk.setNoAi(false);
            husk.setTarget(player(minecraft));
        });
        shootFrom(context, server, "keeper-mask-handmaiden-side", X - 2.2, FLAT_FEET + 1.4, 17.6, -40, 12, minecraft -> {});
        server.runOnServer(minecraft ->
        {
            var husk = minecraft.overworld().getEntities(EntityTypes.HUSK, found -> true).getFirst();
            expect(husk.getZ() > 19.2, "Held, it should not get away, but it is at " + husk.getZ());
        });
        waitFor(context, server, 100, "They should let go", minecraft -> minecraft.overworld().getEntities(MaskEntities.STONE_HANDS, found -> true).isEmpty());
        waitFor(context, server, 100, "Let go, it should come for them", minecraft -> minecraft.overworld().getEntities(EntityTypes.HUSK, found -> true).getFirst().getZ() < 18.8);
        server.runOnServer(minecraft ->
        {
            var husk = minecraft.overworld().getEntities(EntityTypes.HUSK, found -> true).getFirst();
            strike(minecraft, husk);
            expect(minecraft.overworld().getEntities(MaskEntities.STONE_HANDS, found -> true).isEmpty(), "The stone should leave it alone a while after");
            husk.discard();
            player(minecraft).setHealth(20);
        });
    }
}
