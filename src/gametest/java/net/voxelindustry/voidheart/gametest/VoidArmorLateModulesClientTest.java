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
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.AblativePlating;
import net.voxelindustry.voidheart.common.content.armor.ArcConductor;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.InertialAnchor;
import net.voxelindustry.voidheart.common.content.armor.PlatingPlate;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorItem;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation;
import net.voxelindustry.voidheart.common.content.mob.KernacianDragoon;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceTile;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearArea;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearScene;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * The Void Armor's inertial anchor, arc conductor and walking pylon, worn together. The anchor holds the frame where it stands against a mob's hit and
 * a blast that throws a husk beside it, paying for each, and shows a ripple at its feet. The arc, thrown from the hotbar at the first of six husks in a
 * row, strikes five of them at once and not the sixth, costs its charge, waits out its cooldown, throws nothing at the empty sky, and is magic to the
 * Kernacian Dragoon. The walking pylon, switched on from the hotbar, runs a void furnace beside its wearer from the frame's charge, which a frame's base
 * can't draw on, and stops when switched off. The frame takes its share of each blow, and the ablative plating pays for a heavy one past its
 * threshold, flashing the plate on the side it came from, then for all of one right after it, lets a light one through a second later and pays nothing once
 * the frame has shed it. Captures show the arc forming and breaking, a sweep around it held still, the ripple and the field's ring.
 */
public class VoidArmorLateModulesClientTest implements FabricClientGameTest
{
    private static final Vec3     STAND   = new Vec3(0.5, FLAT_FEET, 0.5);
    private static final BlockPos FURNACE = new BlockPos(3, FLAT_FEET, -2);
    private static final float    HEAVY_BLOW = 16;
    private static final float    LIGHT_BLOW = 4;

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
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            clearArea(server, 0);
            clearScene(server);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("tp @a " + STAND.x + " " + STAND.y + " " + STAND.z + " 0 0");
            context.waitTicks(10);

            stepIn(context, server);
            anchorHolds(context, server);
            platingPays(context, server);
            arcStrikes(context, server);
            pylonRuns(context, server);
            clearScene(server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
        }
    }

    private static ItemStack frame()
    {
        var grids = ArmorGrids.EMPTY
                .with(LIMBS, new Placement(ArmorModule.EXOSKELETON_POWER, 0, 0, 0))
                .with(LIMBS, new Placement(ArmorModule.INERTIAL_ANCHOR, 0, 3, 0))
                .with(LIMBS, new Placement(ArmorModule.ARC_CONDUCTOR, 2, 0, 0))
                .with(CORE, new Placement(ArmorModule.BATTERY_CELL, 0, 0, 0))
                .with(CORE, new Placement(ArmorModule.WALKING_PYLON, 1, 3, 0))
                .with(CORE, new Placement(ArmorModule.ABLATIVE_PLATING, 3, 0, 0));
        var stats = grids.stats();
        expect(stats.inertialAnchor() && stats.arcConductor() && stats.walkingPylon() && stats.ablativePlating() && stats.exoskeletons() == 1
               && stats.batteries() == 1,
                "The test frame should hold every module, holds " + stats);
        var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
        frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
        frame.set(RubrumContent.VOID_CHARGE, stats.capacity());
        return frame;
    }

    private static void stepIn(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 5, 4));
            ArmorWear.stepIn(player, frame(), STAND);
        });
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        var phase = server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)) == null ? null : ArmorWear.worn(player(minecraft)).phase());
        expect(phase == WornArmor.Phase.WORN, "Expected the frame worn, got " + phase);
        expect(context.computeOnClient(minecraft -> InertialAnchor.anchored(minecraft.player)), "The client should know the frame is anchored");
    }

    // The inertial anchor

    private static void anchorHolds(ClientGameTestContext context, TestServerContext server)
    {
        var husk = server.computeOnServer(minecraft -> husk(minecraft, new Vec3(-3.5, FLAT_FEET, 0.5)).getId());
        long before = charge(server);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var attacker = minecraft.overworld().getEntity(husk);
            player.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().mobAttack((Husk) attacker), 2);
        });
        context.waitTicks(10);
        expectStill(context, server, "a husk's hit");
        long afterHit = charge(server);
        expect(before - afterHit >= ArmorBalance.ANCHOR_HOLD_DRAIN, "Holding a hit should cost the anchor's charge, cost " + (before - afterHit));

        // A blast between the wearer and a pig throws the pig and not the frame; the pig keeps its AI, since a mob without it ignores pushes
        var thrown = server.computeOnServer(minecraft -> pig(minecraft, new Vec3(4.5, FLAT_FEET, 0.5)).getId());
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        hideGui(context, true);
        server.runOnServer(minecraft -> minecraft.overworld().explode(null, 2.5, FLAT_FEET + 0.5, 0.5, 2F, Level.ExplosionInteraction.NONE));
        context.waitTicks(3);
        context.takeScreenshot("void-armor-anchor-ripple");
        context.waitTicks(10);
        expectStill(context, server, "a blast");
        var pigMoved = server.computeOnServer(minecraft -> minecraft.overworld().getEntity(thrown).position().x - 4.5);
        expect(pigMoved > 0.3, "The blast should have thrown the pig beside the frame, moved it " + pigMoved);
        expect(afterHit - charge(server) >= ArmorBalance.ANCHOR_HOLD_DRAIN, "Holding a blast should cost the anchor's charge");
        hideGui(context, false);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("kill @e[type=husk]");
        server.runCommand("kill @e[type=pig]");
        server.runCommand("kill @e[type=item]");
    }

    // The ablative plating

    private static void platingPays(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("difficulty normal");
        var husk = server.computeOnServer(minecraft -> husk(minecraft, new Vec3(-3.5, FLAT_FEET, 0.5)).getId());
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        hideGui(context, true);

        // A heavy blow from the frame's right: the frame takes its share, the wearer the threshold, and the right shoulder's plate the rest
        var heavy = server.computeOnServer(minecraft -> blow(minecraft, husk, HEAVY_BLOW));
        expect(Math.abs(heavy[0] - ArmorBalance.PLATING_THRESHOLD) < 0.01F, "The plating should leave the wearer its threshold, took " + heavy[0]);
        long paid = (long) heavy[1];
        float guarded = HEAVY_BLOW * ArmorBalance.GUARD_SHARE;
        long guard = (long) (guarded * ArmorBalance.GUARD_DRAIN_PER_POINT);
        long expected = guard + (long) ((HEAVY_BLOW - guarded - ArmorBalance.PLATING_THRESHOLD) * ArmorBalance.PLATING_DRAIN_PER_POINT);
        expect(paid >= expected && paid <= expected + ArmorBalance.ANCHOR_HOLD_DRAIN, "The frame and its plating should pay " + expected + " for the blow, paid " + paid);
        int plate = server.computeOnServer(minecraft -> player(minecraft).getAttached(AblativePlating.STRUCK).plate());
        expect(plate == PlatingPlate.RIGHT_SHOULDER, "A blow from the right should strike the right shoulder's plate, struck " + plate);
        context.waitFor(minecraft ->
        {
            var struck = minecraft.player.getAttached(AblativePlating.STRUCK);
            return struck != null && struck.plate() == PlatingPlate.RIGHT_SHOULDER;
        }, 20);

        // A heavy blow and a light one at once: the wearer has already lost all the plating lets them, so it takes the light one whole
        context.waitTicks(ArmorBalance.PLATING_WINDOW + 1);
        var second = server.computeOnServer(minecraft ->
        {
            blow(minecraft, husk, HEAVY_BLOW);
            return blow(minecraft, husk, LIGHT_BLOW);
        });
        expect(second[0] < 0.01F, "A blow right after a heavy one should not reach the wearer, took " + second[0]);

        // Alone, the light blow costs the plating nothing, only the frame its share
        context.waitTicks(ArmorBalance.PLATING_WINDOW + 1);
        float lightLeft = LIGHT_BLOW * (1 - ArmorBalance.GUARD_SHARE);
        long lightGuard = (long) ((LIGHT_BLOW - lightLeft) * ArmorBalance.GUARD_DRAIN_PER_POINT);
        var light = server.computeOnServer(minecraft -> blow(minecraft, husk, LIGHT_BLOW));
        expect(Math.abs(light[0] - lightLeft) < 0.01F && light[1] <= lightGuard + ArmorBalance.ANCHOR_HOLD_DRAIN,
                "A blow under the threshold should pass the plating whole and cost it nothing, took " + light[0] + " and " + light[1]);

        // Run low enough that the frame has shed its exoskeleton power, the plating pays nothing more
        long full = charge(server);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            ArmorWear.setCharge(player, (long) (VoidArmorItem.stats(ArmorWear.worn(player).frame()).capacity() * (ArmorBalance.SHED_EXOSKELETON - 0.01)));
        });
        var shed = server.computeOnServer(minecraft -> blow(minecraft, husk, HEAVY_BLOW));
        expect(Math.abs(shed[0] - guarded) < 0.01F && shed[1] == guard, "Shed plating should leave a blow to the frame alone, took " + shed[0] + " and " + shed[1]);

        // Empty, the frame takes nothing either
        server.runOnServer(minecraft -> ArmorWear.setCharge(player(minecraft), 0));
        var limp = server.computeOnServer(minecraft -> blow(minecraft, husk, HEAVY_BLOW));
        expect(Math.abs(limp[0] - HEAVY_BLOW) < 0.01F, "A limp frame should let a blow through whole, took " + limp[0]);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            ArmorWear.setCharge(player, full);
            player.setHealth(player.getMaxHealth());
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 5, 4));
        });
        server.runCommand("kill @e[type=husk]");

        // Once the blows have settled, the plates at rest and the chest's flashing, shown without a blow's red
        context.waitTicks(40);
        context.takeScreenshot("void-armor-plating-rest");
        server.runOnServer(minecraft -> player(minecraft).setAttached(AblativePlating.STRUCK,
                new AblativePlating.Struck(minecraft.overworld().getGameTime(), PlatingPlate.CHEST)));
        context.waitTicks(2);
        context.takeScreenshot("void-armor-plating-flash");
        hideGui(context, false);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("kill @e[type=husk]");
    }

    /**
     * Strikes the wearer at full health and without Resistance.
     *
     * @return the health it took and the charge it cost
     */
    private static float[] blow(MinecraftServer minecraft, int attacker, float damage)
    {
        var player = player(minecraft);
        player.removeEffect(MobEffects.RESISTANCE);
        player.setHealth(player.getMaxHealth());
        player.setAbsorptionAmount(0);
        player.damageCooldownTime = 0;
        long before = ArmorWear.charge(player);
        player.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().mobAttack((Husk) minecraft.overworld().getEntity(attacker)), damage);
        return new float[] { player.getMaxHealth() - player.getHealth(), before - ArmorWear.charge(player) };
    }

    private static void expectStill(ClientGameTestContext context, TestServerContext server, String what)
    {
        var at = server.computeOnServer(minecraft -> player(minecraft).position());
        var seen = context.computeOnClient(minecraft -> minecraft.player.position());
        expect(at.distanceTo(STAND) < 0.05 && seen.distanceTo(STAND) < 0.05, "The anchor should hold the frame where it stood against " + what + ", server at "
                + at + ", client at " + seen);
    }

    // The arc conductor

    private static void arcStrikes(ClientGameTestContext context, TestServerContext server)
    {
        var row = server.computeOnServer(minecraft ->
        {
            var ids = new ArrayList<Integer>();
            for (int i = 0; i < 6; i++)
                ids.add(husk(minecraft, new Vec3(0.5, FLAT_FEET, 6.5 + i * 3.5)).getId());
            return ids;
        });
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 1, 6.5, 5);
        long before = charge(server);
        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbarKeys.FIRST + 0]);
        context.waitTicks(2);
        context.takeScreenshot("void-armor-arc-formed");
        context.waitTicks(4);
        context.takeScreenshot("void-armor-arc-breaking");

        var hurt = server.computeOnServer(minecraft -> hurt(minecraft, row));
        expect(hurt.subList(0, 5).stream().allMatch(h -> h) && !hurt.get(5), "The arc should strike the first five husks and not the sixth, struck " + hurt);
        long cost = before - charge(server);
        expect(cost >= ArmorBalance.ARC_DRAIN && cost < ArmorBalance.ARC_DRAIN + 1000, "An arc should cost its charge, cost " + cost);
        expect(server.computeOnServer(minecraft -> KernacianDragoon.kindOf(minecraft.overworld().damageSources().source(ArcConductor.DAMAGE, player(minecraft))))
                == DragoonAdaptation.Kind.MAGIC, "The Dragoon should take the arc as magic");

        // Pressed again at once, it waits out its cooldown
        long thrownAt = server.computeOnServer(minecraft -> player(minecraft).getAttached(ArcConductor.ARC).at());
        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbarKeys.FIRST + 0]);
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> player(minecraft).getAttached(ArcConductor.ARC).at()) == thrownAt, "The arc should wait out its cooldown");

        // Held still to look round it
        context.waitTicks(ArmorBalance.ARC_COOLDOWN_TICKS);
        server.runCommand("tick freeze");
        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbarKeys.FIRST + 0]);
        long stepped = server.computeOnServer(minecraft -> player(minecraft).level().getGameTime()) + 2;
        server.runCommand("tick step 2");
        context.waitFor(minecraft -> minecraft.level.getGameTime() >= stepped, 100);
        hideGui(context, true);
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, 3 + step * 0.15, FLAT_FEET + 1, 5 + step * 0.4, 0.5, FLAT_FEET + 1, 10, 2);
            context.takeScreenshot("void-armor-arc-sweep-" + step);
        }
        hideGui(context, false);
        server.runCommand("tick unfreeze");
        server.runCommand("tp @a " + STAND.x + " " + STAND.y + " " + STAND.z + " 0 0");
        context.waitTicks(ArmorBalance.ARC_COOLDOWN_TICKS + 5);

        // At the empty sky it throws nothing and costs nothing past the frame's hum
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 30, -20, 3);
        long beforeSky = charge(server);
        long lastAt = server.computeOnServer(minecraft -> player(minecraft).getAttached(ArcConductor.ARC).at());
        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbarKeys.FIRST + 0]);
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> player(minecraft).getAttached(ArcConductor.ARC).at()) == lastAt, "An arc at the empty sky should throw nothing");
        expect(beforeSky - charge(server) < 500, "An arc at the empty sky should cost nothing, cost " + (beforeSky - charge(server)));
        server.runCommand("kill @e[type=husk]");
    }

    private static List<Boolean> hurt(MinecraftServer minecraft, List<Integer> ids)
    {
        var hurt = new ArrayList<Boolean>();
        for (int id : ids)
        {
            var husk = minecraft.overworld().getEntity(id);
            hurt.add(!(husk instanceof Husk alive) || alive.getHealth() < alive.getMaxHealth());
        }
        return hurt;
    }

    // The walking pylon

    private static void pylonRuns(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + FURNACE.getX() + " " + FURNACE.getY() + " " + FURNACE.getZ() + " voidheart:void_furnace");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            if (minecraft.overworld().getBlockEntity(FURNACE) instanceof VoidFurnaceTile furnace)
                furnace.setItem(VoidFurnaceTile.INPUT, new ItemStack(Items.RAW_IRON, 16));
        });
        context.waitTicks(40);
        expect(power(server) != MachinePower.POWERED, "With no field near, the furnace should not run");

        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbarKeys.FIRST + 1]);
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)).on().contains(ArmorModule.WALKING_PYLON)),
                "The pylon's key should switch it on");
        waitFor(context, server, 80, "The furnace beside the wearer should run on the walking pylon", minecraft -> power(minecraft) == MachinePower.POWERED);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(VoidEnergy.available(level, FURNACE) > 0, "The walking pylon's field should cover the furnace");
            expect(VoidEnergy.drawStanding(level, FURNACE, 100) == 0, "A frame's base, drawing only from standing fields, should get nothing from it");
        });

        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        hideGui(context, true);
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET - 2, 8, 10);
        context.takeScreenshot("void-armor-pylon-ring");
        freezeTime(server, "midnight");
        context.waitTicks(3);
        context.takeScreenshot("void-armor-pylon-ring-midnight");
        freezeTime(server, "noon");
        hideGui(context, false);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbarKeys.FIRST + 1]);
        context.waitTicks(3);
        server.runOnServer(minecraft -> expect(VoidEnergy.available(minecraft.overworld(), FURNACE) == 0, "Switched off, the field should be gone"));
    }

    private static MachinePower power(TestServerContext server)
    {
        return server.computeOnServer(VoidArmorLateModulesClientTest::power);
    }

    private static MachinePower power(MinecraftServer minecraft)
    {
        return minecraft.overworld().getBlockEntity(FURNACE) instanceof VoidFurnaceTile furnace ? furnace.power() : MachinePower.IDLE;
    }

    private static Husk husk(MinecraftServer minecraft, Vec3 at)
    {
        var husk = EntityTypes.HUSK.create(minecraft.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        husk.setPos(at.x, at.y, at.z);
        husk.setNoAi(true);
        husk.setSilent(true);
        husk.setPersistenceRequired();
        minecraft.overworld().addFreshEntity(husk);
        return husk;
    }

    private static net.minecraft.world.entity.LivingEntity pig(MinecraftServer minecraft, Vec3 at)
    {
        var pig = EntityTypes.PIG.create(minecraft.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        pig.setPos(at.x, at.y, at.z);
        pig.setSilent(true);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pig.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60, 4));
        minecraft.overworld().addFreshEntity(pig);
        return pig;
    }

    private static long charge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> ArmorWear.charge(player(minecraft)));
    }

    /** The hotbar keys after the frame's racks, which use its capabilities in order. */
    private static final class ArmorHotbarKeys
    {
        static final int FIRST = net.voxelindustry.voidheart.common.content.armor.ArmorHotbar.RACKS;
    }
}
