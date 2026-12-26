package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.armor.ArmorSight;
import net.voxelindustry.voidheart.client.screen.VoidArmorScreen;
import net.voxelindustry.voidheart.common.content.armor.AblativePlating;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.TideStride;
import net.voxelindustry.voidheart.common.content.armor.UnderFrame;
import net.voxelindustry.voidheart.common.content.armor.UnderFrames;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorBaseBlock;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorBaseTile;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.natives.Backwash;
import net.voxelindustry.voidheart.common.content.underway.security.Automaton;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayShots;
import net.voxelindustry.voidheart.common.content.underway.security.WalkersGait;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.ShoresWeeping;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.HELM;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.ABLATIVE_PLATING;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.BATTERY_CELL;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.EXOSKELETON_POWER;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.LEVITATION;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.NIGHT_VISION;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.SPECTRAL_LENS;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Chthonian and Firmament armour worn under the Void Armor, on a real frame:
 * <ul>
 *     <li>A Chthonian helmet runs the sights for less, and a chestplate lines the plating so a blow costs less.</li>
 *     <li>Chthonian leggings and boots carry a limp frame, which then walks faster and still sprints.</li>
 *     <li>A full Chthonian set walks past an awake Automaton unseen until it strikes it, and no head unit is fooled.</li>
 *     <li>A Firmament chestplate keeps the frame's charge through a death.</li>
 *     <li>On the Shores, Firmament legs wade the shallow high tide unhurt and undrawn but not the deep, a full set breathes the void into the frame,
 *     and a Firmament helmet's sights see through the Weeping.</li>
 * </ul>
 * Takes pictures of the frame over Chthonian, Firmament and a mixed set, its wings over full Firmament, and the Weeping seen bare and through the sights.
 */
public class VoidArmorUnderFrameClientTest implements FabricClientGameTest
{
    private static final Vec3   STAND               = new Vec3(0.5, FLAT_FEET, 0.5);
    private static final int    SETTLE_TICKS        = 20;
    private static final int    MEASURE_TICKS       = 40;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final float  HEAVY_BLOW          = 16;
    /** How long an Automaton is left beside a wearer it should take for a walker, and how soon it turns on them once struck. */
    private static final int    UNSEEN_TICKS        = 80;
    private static final int    TURN_TICKS          = 60;
    private static final int    DOMINION            = 3;
    /** How long a wader is left in the tide, and how far it may draw them. */
    private static final int    WADE_TICKS          = 60;
    /** How far in from the strand's edge the wader stands. */
    private static final int    INLAND              = 3;
    private static final double UNDRAWN_MOST        = 0.3;

    private static UUID automaton;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule immediate_respawn true");
            world.getConnection().waitForChunksRender();
            clearScene(server);
            clearArea(server, 0);
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runCommand("difficulty normal");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                server.runCommand("tp @a " + STAND.x + " " + STAND.y + " " + STAND.z + " 0 0");
                context.waitTicks(10);
                stepIn(context, server, frame(false));

                sights(context, server);
                lining(context, server);
                underframe(context, server);
                looks(context, server);
                gait(context, server);
                wings(context, server);
                keptCharge(context, server);
                screen(context, server);
                shores(context, world, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    // Set up

    private static ItemStack frame(boolean wings)
    {
        var grids = ArmorGrids.EMPTY
                .with(HELM, new Placement(NIGHT_VISION, 0, 0, 0))
                .with(HELM, new Placement(SPECTRAL_LENS, 0, 1, 0))
                .with(LIMBS, new Placement(EXOSKELETON_POWER, 0, 0, 0))
                .with(CORE, new Placement(BATTERY_CELL, 0, 3, 0))
                .with(CORE, new Placement(ABLATIVE_PLATING, 3, 3, 0));
        if (wings)
            grids = grids.with(CORE, new Placement(LEVITATION, 1, 0, 0));
        var stats = grids.stats();
        expect(stats.nightVision() && stats.spectralLens() && stats.ablativePlating() && stats.batteries() == 1 && stats.levitation() == wings,
                "The test frame should hold its modules, holds " + stats);
        var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
        frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
        frame.set(RubrumContent.VOID_CHARGE, stats.capacity());
        return frame;
    }

    private static void stepIn(ClientGameTestContext context, TestServerContext server, ItemStack frame)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 10, 4));
            ArmorWear.stepIn(player, frame, player.position());
        });
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        var phase = server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)) == null ? null : ArmorWear.worn(player(minecraft)).phase());
        expect(phase == WornArmor.Phase.WORN, "Expected the frame worn, got " + phase);
    }

    /** Dresses the player, helmet to boots, each piece Chthonian, Firmament or nothing. */
    private static void dress(TestServerContext server, UnderFrame.Seat helmet, UnderFrame.Seat chestplate, UnderFrame.Seat leggings, UnderFrame.Seat boots)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var seats = List.of(helmet, chestplate, leggings, boots);
            for (int i = 0; i < seats.size(); i++)
            {
                var type = ChthonianContent.PIECES.get(i);
                var stack = switch (seats.get(i))
                {
                    case NONE -> ItemStack.EMPTY;
                    case CHTHONIAN -> new ItemStack(ChthonianContent.CHTHONIAN_ARMOR.get(type));
                    case FIRMAMENT -> new ItemStack(ChthonianContent.FIRMAMENT_ARMOR.get(type));
                };
                player.setItemSlot(type.getSlot(), stack);
            }
            var under = ArmorWear.worn(player) == null ? UnderFrames.worn(player) : UnderFrames.of(player);
            expect(under.equals(new UnderFrame(helmet, chestplate, leggings, boots)), "The frame should seat what was put on, seats " + under);
        });
    }

    private static void dressAll(TestServerContext server, UnderFrame.Seat seat)
    {
        dress(server, seat, seat, seat, seat);
    }

    /** What the worn frame spends a tick, standing, over the given ticks. */
    private static double drainPerTick(ClientGameTestContext context, TestServerContext server)
    {
        long[] before = server.computeOnServer(minecraft -> new long[] { ArmorWear.charge(player(minecraft)), player(minecraft).level().getGameTime() });
        context.waitTicks(MEASURE_TICKS);
        long[] after = server.computeOnServer(minecraft -> new long[] { ArmorWear.charge(player(minecraft)), player(minecraft).level().getGameTime() });
        return (before[0] - after[0]) / (double) Math.max(1, after[1] - before[1]);
    }

    private static void fill(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            ArmorWear.setCharge(player, Long.MAX_VALUE);
        });
    }

    // Chthonian

    private static void sights(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(ArmorWear.toggle(player, NIGHT_VISION) && ArmorWear.toggle(player, SPECTRAL_LENS), "The frame's sights should switch on");
        });
        dressAll(server, UnderFrame.Seat.NONE);
        double bare = drainPerTick(context, server);
        dress(server, UnderFrame.Seat.CHTHONIAN, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE);
        double linked = drainPerTick(context, server);
        double saved = ArmorBalance.NIGHT_VISION_DRAIN + ArmorBalance.SPECTRAL_DRAIN / 2.0;
        expect(Math.abs(bare - linked - saved) < 1.5, "A Chthonian helmet should save the sights " + saved + " a tick, drained " + bare + " bare and " + linked);
    }

    /** The plating takes a heavy blow past its threshold for less over a Chthonian chestplate. */
    private static void lining(ClientGameTestContext context, TestServerContext server)
    {
        dressAll(server, UnderFrame.Seat.NONE);
        long bare = platingPaid(server);
        // What the first blow let through counts against the second for a second
        context.waitTicks(ArmorBalance.PLATING_WINDOW + 1);
        dress(server, UnderFrame.Seat.NONE, UnderFrame.Seat.CHTHONIAN, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE);
        long lined = platingPaid(server);
        long past = (long) (HEAVY_BLOW - ArmorBalance.PLATING_THRESHOLD);
        expect(bare == past * ArmorBalance.PLATING_DRAIN_PER_POINT && lined == past * ArmorBalance.LINED_PLATING_DRAIN_PER_POINT,
                "The plating should pay " + ArmorBalance.PLATING_DRAIN_PER_POINT + " a point bare and " + ArmorBalance.LINED_PLATING_DRAIN_PER_POINT
                + " lined, paid " + bare + " and " + lined + " for " + past + " points");
        fill(server);
    }

    /** What the plating pays for a heavy blow already past the armour, put straight to it. */
    private static long platingPaid(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            long before = ArmorWear.charge(player);
            float left = AblativePlating.absorb(player, level.damageSources().generic(), HEAVY_BLOW);
            expect(Math.abs(left - ArmorBalance.PLATING_THRESHOLD) < 0.01F, "The plating should leave the wearer its threshold, left " + left);
            return before - ArmorWear.charge(player);
        });
    }

    private static void underframe(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> ArmorWear.setCharge(player(minecraft), 0));
        dress(server, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE);
        context.waitTicks(3);
        double bare = speedShare(server);
        expect(Math.abs(bare - (1 - ArmorBalance.LIMP_SLOW)) < 0.01, "A bare limp frame should slow its wearer to " + (1 - ArmorBalance.LIMP_SLOW) + ", got " + bare);
        expect(server.computeOnServer(minecraft -> ArmorWear.holdsBackSprint(player(minecraft))), "A bare limp frame should hold back a sprint");
        dress(server, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE, UnderFrame.Seat.CHTHONIAN, UnderFrame.Seat.CHTHONIAN);
        context.waitTicks(3);
        double carried = speedShare(server);
        expect(Math.abs(carried - (1 - ArmorBalance.UNDERFRAME_LIMP_SLOW)) < 0.01,
                "On Chthonian legs a limp frame should slow its wearer only to " + (1 - ArmorBalance.UNDERFRAME_LIMP_SLOW) + ", got " + carried);
        expect(!server.computeOnServer(minecraft -> ArmorWear.holdsBackSprint(player(minecraft))), "On Chthonian legs a limp frame should still sprint");
        fill(server);
        context.waitTicks(3);
    }

    private static double speedShare(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var speed = player(minecraft).getAttribute(Attributes.MOVEMENT_SPEED);
            return speed.getValue() / speed.getBaseValue();
        });
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, true);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        dressAll(server, UnderFrame.Seat.CHTHONIAN);
        context.waitTicks(10);
        context.takeScreenshot("void-armor-under-chthonian");
        dressAll(server, UnderFrame.Seat.FIRMAMENT);
        context.waitTicks(10);
        context.takeScreenshot("void-armor-under-firmament");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(5);
        context.takeScreenshot("void-armor-under-firmament-back");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        dress(server, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.CHTHONIAN, UnderFrame.Seat.NONE, UnderFrame.Seat.FIRMAMENT);
        context.waitTicks(10);
        context.takeScreenshot("void-armor-under-mixed");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, false);
    }

    /** An awake Automaton turns on a bare wearer, takes one on a full Chthonian set for a walker, and turns on them once they strike it. */
    private static void gait(ClientGameTestContext context, TestServerContext server)
    {
        dressAll(server, UnderFrame.Seat.NONE);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var unit = VoidHeartEntities.AUTOMATON.create(level, EntitySpawnReason.COMMAND);
            unit.snapTo(STAND.x, STAND.y, STAND.z + 7, 180, 0);
            unit.setYBodyRot(180);
            unit.setYHeadRot(180);
            automaton = unit.getUUID();
            level.addFreshEntity(unit);
        });
        waitFor(context, server, Automaton.WAKE_TICKS * 2 + 40, "The Automaton should wake and turn on a bare wearer in sight",
                minecraft -> staged(minecraft).isUnderPressure() && staged(minecraft).getTarget() == player(minecraft));

        dressAll(server, UnderFrame.Seat.CHTHONIAN);
        server.runOnServer(minecraft ->
        {
            WalkersGait.forget(player(minecraft));
            staged(minecraft).setTarget(null);
        });
        int[] stood = new int[1];
        waitFor(context, server, UNSEEN_TICKS + SETTLE_TICKS, "The Automaton should take a wearer on a full Chthonian set for a walker", minecraft ->
        {
            var unit = staged(minecraft);
            expect(unit.getTarget() == null, "The Automaton turned on the wearer on a full Chthonian set");
            expect(UnderwayShots.nearestSeen(minecraft.overworld(), unit, unit.getEyePosition(), 16) == null,
                    "A unit's sight should pass over a wearer on a full Chthonian set");
            return ++stood[0] >= UNSEEN_TICKS;
        });
        server.runOnServer(minecraft ->
        {
            var head = VoidHeartEntities.STOKER.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            expect(!WalkersGait.fools(head, player(minecraft)), "No head unit should be fooled by the Walker's gait");
            var unit = staged(minecraft);
            unit.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 1);
        });
        waitFor(context, server, TURN_TICKS, "Struck, the Automaton should see the wearer for what they are and turn on them",
                minecraft -> staged(minecraft).getTarget() == player(minecraft));
        server.runOnServer(minecraft -> staged(minecraft).discard());
    }

    private static Automaton staged(MinecraftServer minecraft)
    {
        return (Automaton) minecraft.overworld().getEntity(automaton);
    }

    // Firmament

    private static void wings(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> ArmorWear.stepOut(player(minecraft)));
        server.runCommand("kill @e[type=voidheart:parked_void_armor]");
        context.waitTicks(5);
        server.runCommand("tp @a " + STAND.x + " " + STAND.y + " " + STAND.z + " 180 15");
        stepIn(context, server, frame(true));
        dressAll(server, UnderFrame.Seat.FIRMAMENT);
        waitFor(context, server, 20, "Worn with wings, the frame should allow flight", minecraft -> player(minecraft).getAbilities().mayfly);
        server.runCommand("tp @a " + STAND.x + " " + (STAND.y + 4) + " " + STAND.z + " 180 15");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        hideGui(context, true);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        waitForClient(context, 60, "In flight over full Firmament, the wings should open",
                minecraft -> net.voxelindustry.voidheart.client.armor.ArmorWings.of(minecraft.player, 1).open() >= 0.99F);
        // Mid-pulse and between pulses
        context.waitTicks(2);
        context.takeScreenshot("void-armor-under-heartline-wings");
        context.waitTicks(30);
        context.takeScreenshot("void-armor-under-heartline-wings-rest");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        server.runCommand("tp @a " + STAND.x + " " + STAND.y + " " + STAND.z + " 0 0");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, false);
        context.waitTicks(10);
    }

    /** A Firmament chestplate keeps the frame's charge through a death. */
    private static void keptCharge(ClientGameTestContext context, TestServerContext server)
    {
        dress(server, UnderFrame.Seat.NONE, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE);
        long charge = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            ArmorWear.setCharge(player, 123_456);
            player.removeEffect(MobEffects.RESISTANCE);
            player.hurtServer(minecraft.overworld(), player.damageSources().genericKill(), 1000);
            expect(player.isDeadOrDying(), "Expected the player to die");
            var worn = player.getAttached(ArmorWear.WORN);
            return worn == null ? -1L : worn.charge();
        });
        expect(charge == 123_456, "The frame should keep its charge through a death in a Firmament chestplate, kept " + charge);
        waitFor(context, server, 100, "Expected the player to respawn", minecraft -> player(minecraft).isAlive());
        context.waitTicks(SETTLE_TICKS);
        server.runCommand("kill @e[type=voidheart:parked_void_armor]");
        server.runOnServer(minecraft -> player(minecraft).removeAttached(ArmorWear.WORN));
    }

    /** The base's screen shows the viewer's pieces on the stats tablet's lip. */
    private static void screen(ClientGameTestContext context, TestServerContext server)
    {
        var base = BlockPos.containing(STAND).offset(0, 0, 2);
        server.runOnServer(minecraft -> VoidArmorBaseBlock.build(minecraft.overworld(), base, Direction.NORTH));
        double pitch = -Math.toDegrees(Math.atan2(0.25 - 1.62, 2));
        server.runCommand("tp @a " + STAND.x + " " + STAND.y + " " + STAND.z + " 0 " + pitch);
        dress(server, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.CHTHONIAN, UnderFrame.Seat.NONE, UnderFrame.Seat.FIRMAMENT);
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.setItem(0, frame(false));
            inventory.setItem(1, ItemStack.EMPTY);
            inventory.setSelectedSlot(0);
        });
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyUse);
        waitFor(context, server, 20, "The frame used on the empty base should dock there",
                minecraft -> minecraft.overworld().getBlockEntity(base) instanceof VoidArmorBaseTile tile && tile.hasFrame());
        server.runOnServer(minecraft -> player(minecraft).getInventory().setSelectedSlot(1));
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        waitForClient(context, 20, "A use on the docked base should open its screen", minecraft -> minecraft.gui.screen() instanceof VoidArmorScreen);
        context.getInput().setCursorPos(10, 10);
        context.waitTicks(2);
        context.takeScreenshot("void-armor-under-screen");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        server.runCommand("fill " + (base.getX() - 2) + " " + base.getY() + " " + (base.getZ() - 2) + " "
                + (base.getX() + 2) + " " + (base.getY() + 4) + " " + (base.getZ() + 2) + " air");
        dress(server, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE, UnderFrame.Seat.NONE);
    }

    private static void shores(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("voidheart shores weep calm 600");
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runCommand("voidheart curse stop @a");
        server.runCommand("voidheart corruption set 0 @a");
        server.runCommand("voidheart shores tide rising");
        var landing = VoidShores.landing(DOMINION);
        double x = landing.getX() + 0.5;
        String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
        server.runCommand(in + aimedPose(x, landing.getY() + 4, -ShoresTerrain.TIDE / 2.0, x, landing.getY(), 0));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        // A little in from where the strand's flat top begins, which the rising tide soon covers
        double z = server.computeOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            for (int inland = 0; inland < ShoresTerrain.TIDE / 2; inland++)
            {
                boolean flat = true;
                for (int step = 0; step <= INLAND && flat; step++)
                    flat = level.getHeight(Heightmap.Types.WORLD_SURFACE, (int) Math.floor(x), -(inland + step)) == VoidShores.STRAND_Y;
                if (flat)
                    return -(inland + INLAND) + 0.5;
            }
            return Double.NaN;
        });
        expect(!Double.isNaN(z), "The strand should have a flat top in the tide zone at x " + x);

        // Wading the rising tide on Firmament legs: unhurt, undrawn and paying for it
        stand(server, in, x, z);
        server.runCommand("gamemode survival @a");
        stepIn(context, server, frame(false));
        dress(server, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.CHTHONIAN, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.FIRMAMENT);
        stand(server, in, x, z);
        waitFor(context, server, ShoresTide.RISE / 2, () -> "The rising tide should come in over the wader, " + server.computeOnServer(minecraft ->
                "at " + player(minecraft).position() + ", the tide's line " + ShoresTide.line(ShoresClocks.tideTime(player(minecraft).level())) + " in, phase "
                + ShoresTide.phase((long) ShoresClocks.tideTime(player(minecraft).level()))), minecraft ->
        {
            var player = player(minecraft);
            return ShoresTide.inTide(ShoresClocks.tideTime(player.level()), player.getY(), player.getZ());
        });
        String where = server.computeOnServer(minecraft -> "at " + player(minecraft).position() + ", the tide " + TideStride.reachOver(player(minecraft))
                                                             + " in");
        expect(server.computeOnServer(minecraft -> TideStride.wading(player(minecraft))), "On Firmament legs the frame should wade the rising tide, " + where);
        double[] start = exposed(server);
        long before = server.computeOnServer(minecraft -> ArmorWear.charge(player(minecraft)));
        wade(context, server);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() >= player.getMaxHealth() - 0.01F, "The rising tide should not hurt a frame wading it, left " + player.getHealth());
            expect(Math.abs(player.getZ() - start[0]) < UNDRAWN_MOST, "The rising tide should not draw a frame wading it, moved from " + start[0] + " to "
                                                                       + player.getZ());
            long spent = before - ArmorWear.charge(player);
            expect(spent >= WADE_TICKS * (ArmorBalance.STANDING_DRAIN + ArmorBalance.STRIDE_DRAIN) * 9 / 10,
                    "Wading should cost the frame its stride on top of standing, spent " + spent);
        });
        expectClient(context, "The client should know its frame wades", minecraft -> TideStride.wading(minecraft.player));

        // At high water the tide takes the frame as it takes anyone
        server.runCommand("voidheart shores tide high");
        context.waitTicks(5);
        exposed(server);
        expect(!server.computeOnServer(minecraft -> TideStride.wading(player(minecraft))), "The frame should not wade the tide at high water");
        wade(context, server);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() < player(minecraft).getMaxHealth(),
                "The high tide should hurt a frame standing in it"));
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            player(minecraft).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 10, 4));
        });

        // Ashore, a full Firmament set breathes the void into the frame
        server.runCommand("voidheart shores tide low");
        server.runCommand(in + aimedPose(x, landing.getY(), landing.getZ() + 0.5, x, landing.getY(), landing.getZ() + 6));
        server.runOnServer(minecraft -> ArmorWear.setCharge(player(minecraft), ArmorWear.charge(player(minecraft)) / 2));
        dress(server, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.CHTHONIAN);
        context.waitTicks(SETTLE_TICKS + 5);
        double without = drainPerTick(context, server);
        dressAll(server, UnderFrame.Seat.FIRMAMENT);
        context.waitTicks(SETTLE_TICKS + 5);
        double breathing = drainPerTick(context, server);
        expect(without - breathing >= ArmorBalance.INTAKE_PER_TICK * 0.9,
                "A full Firmament set should breathe the void into the frame as an intake, drained " + without + " without and " + breathing + " with");

        // A Firmament helmet's sights see through the Weeping, a Chthonian one's don't
        hideGui(context, true);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var worn = ArmorWear.worn(player);
            if (worn == null || !worn.on().contains(NIGHT_VISION))
                expect(ArmorWear.toggle(player, NIGHT_VISION), "The frame's night vision should switch on");
        });
        server.runCommand("voidheart shores weep " + DOMINION);
        context.waitTicks(ShoresWeeping.EASE + SETTLE_TICKS);
        server.runCommand(in + aimedPose(x, landing.getY(), landing.getZ() + 0.5, x, landing.getY() + 1, landing.getZ() - 30));
        context.waitTicks(SETTLE_TICKS);
        expectClient(context, "A Firmament helmet's sights should see through the Weeping", minecraft -> ArmorSight.clearSight(1) > 0.99F);
        context.takeScreenshot("void-armor-under-weeping-clear");
        dress(server, UnderFrame.Seat.CHTHONIAN, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.FIRMAMENT, UnderFrame.Seat.FIRMAMENT);
        context.waitTicks(SETTLE_TICKS);
        expectClient(context, "A Chthonian helmet's sights should not see through the Weeping", minecraft -> ArmorSight.clearSight(1) <= 0);
        context.takeScreenshot("void-armor-under-weeping-bare");
        server.runCommand("voidheart shores weep stop " + DOMINION);
        hideGui(context, false);
        server.runCommand("gamemode spectator @a");
    }

    /** Stands the player on the strand's top at that place, facing the sea. */
    private static void stand(TestServerContext server, String in, double x, double z)
    {
        int ground = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, (int) Math.floor(x),
                (int) Math.floor(z)));
        server.runCommand(in + aimedPose(x, ground, z, x, ground, z + 6));
    }

    /** Takes away what keeps the player from harm and heals them, and tells where they stand along the coast. */
    private static double[] exposed(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.removeEffect(MobEffects.RESISTANCE);
            heal(minecraft);
            return new double[] { player.getZ() };
        });
    }

    /** Leaves the player standing in the tide, with no Backwash near them to knock them about. */
    private static void wade(ClientGameTestContext context, TestServerContext server)
    {
        int[] stood = new int[1];
        waitFor(context, server, WADE_TICKS + SETTLE_TICKS, "The player should be left standing in the tide", minecraft ->
        {
            var player = player(minecraft);
            for (var backwash : VoidShores.level(minecraft).getEntitiesOfClass(Backwash.class, player.getBoundingBox().inflate(24)))
                backwash.discard();
            return ++stood[0] >= WADE_TICKS;
        });
    }
}
