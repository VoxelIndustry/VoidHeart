package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.TendingBellScreen;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.MovementStance;
import net.voxelindustry.voidheart.common.content.abomination.bell.BellPayloads;
import net.voxelindustry.voidheart.common.content.abomination.bell.TendingBellItem;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The second and third ranks, and what carries its maker. An organ of three graded ranks counts three, and one plain pipe in the third rank drops it to
 * two; a Large frame laid in it is refused only for the maker's blood. A Medium mount takes its maker on an empty hand, goes where they steer and leaps
 * on their jump, follows unridden and stays when told. Hooked legs climb a wall ridden. Wings fly where the rider looks, rise on jump, hover once let
 * go and glide down unridden without a fall's hurt, and fold in the dungeons, where jump only leaps. Fins swim ridden underwater and keep the rider's
 * breath; a mount without them throws its rider under. Metal without fins sinks and never drowns, finned it floats. A Large mount seats two, the
 * second behind, and no third. The new reagents drop for a killer who knows their research.
 */
public class AbominationMountClientTest implements FabricClientGameTest
{
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);

    private static final double RIDE_X  = 20.5;
    private static final double CLIMB_X = 30.5;
    private static final int    WALL_X  = 34;
    private static final double FLY_Z   = 40.5;

    /** A glass tank of water, its floor at {@link #POOL_FLOOR} and its surface at {@link #POOL_TOP}. */
    private static final int POOL_X     = 49;
    private static final int POOL_Z     = -1;
    private static final int POOL_SIZE  = 13;
    private static final int POOL_FLOOR = FLAT_GROUND - 2;
    private static final int POOL_TOP   = FLAT_GROUND + 7;

    private static final int DUNGEON_SPOT = 3000;
    private static final int DUNGEON_Y    = 200;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keyJump);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode creative @a");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            for (var research : List.of("maker_of_life", "sinew_and_joint", "tooth_and_talon", "second_rank", "third_rank"))
                knowledge.grant(id(research));
        });

        ranks(context, server);
        riding(context, server);
        climbing(context, server);
        flying(context, server);
        folded(context, server);
        swimming(context, server);
        sinking(context, server);
        twoSeats(context, server);
        looks(context, server);
        reagents(context, server);
    }

    /** Three graded ranks count three, a plain pipe in the third drops it to two, and a Large frame is refused only for the maker's blood. */
    private static void ranks(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart abomination organ 3");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var organ = organ(minecraft);
            expect(organ.ranks() == 3, "Expected three graded ranks to count three, got " + organ.ranks());
            expect(level.getBlockState(OrganLayout.rank(CONSOLE, Direction.SOUTH, 2).getFirst()).is(AbominationContent.SINEWED_ORGAN_PIPE),
                    "Expected the second rank built of sinewed pipes");
            expect(level.getBlockState(OrganLayout.rank(CONSOLE, Direction.SOUTH, 3).getFirst()).is(AbominationContent.MARROWED_ORGAN_PIPE),
                    "Expected the third rank built of marrowed pipes");

            var player = player(minecraft);
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.LARGE, FrameForm.FLESH)));
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
            int blood = 1 << MakingRules.Refusal.MAKER_BLOOD_SMALL_ONLY.ordinal();
            expect(organ.refusalsFor(player) == blood, "Expected a Large frame refused only for the maker's blood, refusals " + organ.refusalsFor(player));

            // One plain pipe among the marrowed ones and the third rank no longer counts
            var plain = OrganLayout.rank(CONSOLE, Direction.SOUTH, 3).getFirst();
            var marrowed = level.getBlockState(plain);
            level.setBlockAndUpdate(plain, AbominationContent.ORGAN_PIPE.defaultBlockState().setValue(OrganPipeBlock.AXIS, marrowed.getValue(OrganPipeBlock.AXIS))
                    .setValue(OrganPipeBlock.MOUTH, marrowed.getValue(OrganPipeBlock.MOUTH)));
            organ.survey();
            expect(organ.ranks() == 2, "Expected a plain pipe in the third rank to leave two, got " + organ.ranks());
            int tooFew = 1 << MakingRules.Refusal.TOO_FEW_RANKS.ordinal();
            expect((organ.refusalsFor(player) & tooFew) != 0, "Expected a Large frame refused before two ranks");
            level.setBlockAndUpdate(plain, marrowed);
            organ.survey();
            expect(organ.ranks() == 3, "Expected the marrowed pipe back to count three again");
            organ.setItem(AmalgamationOrganTile.FRAME, ItemStack.EMPTY);
            organ.setItem(AmalgamationOrganTile.JAR, ItemStack.EMPTY);
        });
        aimFrom(context, server, 4.2, FLAT_FEET + 1.4, 0.8, 0.5, FLAT_FEET + 1.6, -4.5, 5);
        context.takeScreenshot("abomination-organ-three-ranks");
        aimFrom(context, server, 0.5, FLAT_FEET + 3.5, -10.5, 0.5, FLAT_FEET + 1.5, -4.5, 5);
        context.takeScreenshot("abomination-organ-pipes-back");
    }

    /** Mounted by a click with an empty hand, steered forward, leaping on jump, then told to stay and to follow. */
    private static void riding(ClientGameTestContext context, TestServerContext server)
    {
        var mount = place(context, server, "medium flesh saddle_back mount", FrameSize.MEDIUM, RIDE_X, FLAT_FEET, 3.5);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            expect(body.isMount() && body.seats() == 1, "Expected a Medium mount with one seat, seats " + body.seats());
        });
        aimFrom(context, server, RIDE_X - 2.2, FLAT_FEET, 3.5, RIDE_X, FLAT_FEET + 0.6, 3.5, 5);
        waitForClient(context, 20, "Expected the crosshair on the mount", minecraft -> minecraft.hitResult instanceof EntityHitResult hit
                                                                                        && hit.getEntity() instanceof Abomination);
        rightClick(context);
        waitFor(context, server, 20, () -> "Expected a click with an empty hand to seat the maker on the mount, mount at " + where(server, FrameSize.MEDIUM)
                                           + ", client sees seats " + context.computeOnClient(minecraft -> clientBody(minecraft, FrameSize.MEDIUM).seats()),
                minecraft -> player(minecraft).getVehicle() == body(minecraft, FrameSize.MEDIUM));

        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        look(context, 0, 10);
        context.waitTicks(5);
        context.takeScreenshot("abomination-mount-ridden");
        double startZ = server.computeOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).getZ());
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 80, () -> "Expected the mount to carry its rider forward, at " + where(server, FrameSize.MEDIUM),
                minecraft -> body(minecraft, FrameSize.MEDIUM).getZ() > startZ + 3);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(10);

        context.getInput().holdKey(options -> options.keyJump);
        waitFor(context, server, 30, () -> "Expected the mount to leap on its rider's jump, at " + where(server, FrameSize.MEDIUM),
                minecraft -> body(minecraft, FrameSize.MEDIUM).getY() > FLAT_FEET + 0.7);
        context.getInput().releaseKey(options -> options.keyJump);
        waitFor(context, server, 40, "Expected the mount back on the ground", minecraft -> body(minecraft, FrameSize.MEDIUM).onGround());
        server.runOnServer(minecraft -> expect(body(minecraft, FrameSize.MEDIUM).getUUID().equals(mount), "Expected the same mount"));

        // Off its back, told to stay on the Tending Bell's ring, and mounting again lets it go
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = body(minecraft, FrameSize.MEDIUM);
            player.stopRiding();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.TENDING_BELL));
            player.setShiftKeyDown(true);
            player.interactOn(body, InteractionHand.MAIN_HAND, body.position());
            player.setShiftKeyDown(false);
            expect(!player.isPassenger(), "Expected a sneaking ring not to mount it");
            TendingBellItem.tend(player, BellPayloads.Tend.movement(body.getId(), MovementStance.STAY));
            expect(body.isStaying(), "Expected Stay picked on the Tending Bell's ring to tell the mount to stay");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.interactOn(body, InteractionHand.MAIN_HAND, body.position());
            expect(player.getVehicle() == body, "Expected a click to mount it again");
            expect(!body.isStaying(), "Expected mounting to let it go");
            player.stopRiding();
            player.teleportTo(RIDE_X, FLAT_FEET, body.getZ() + 12);
        });
        // Rung sneaking at a mount, the bell opened its ring, left closed here as the stance was picked above
        waitForClient(context, 20, "Expected the bell rung at the mount to open its ring", minecraft -> minecraft.gui.screen() instanceof TendingBellScreen);
        context.setScreen(() -> null);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        waitFor(context, server, 300, () -> "Expected the unridden mount to follow its maker, at " + where(server, FrameSize.MEDIUM),
                minecraft -> body(minecraft, FrameSize.MEDIUM).distanceTo(player(minecraft)) < AbominationBalance.FOLLOW_START + 1);
    }

    /** Hooked legs carry a rider up a wall. */
    private static void climbing(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill " + WALL_X + " " + FLAT_FEET + " 14 " + (WALL_X + 1) + " " + (FLAT_FEET + 5) + " 28 minecraft:stone_bricks");
        place(context, server, "medium earth hooked_legs+saddle_back mount", FrameSize.MEDIUM, CLIMB_X + 1, FLAT_FEET, 21.5);
        ride(server, FrameSize.MEDIUM);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        look(context, -90, 0);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 120, () -> "Expected hooked legs to climb the wall, at " + where(server, FrameSize.MEDIUM),
                minecraft -> body(minecraft, FrameSize.MEDIUM).getY() > FLAT_FEET + 2.5);
        context.getInput().releaseKey(options -> options.keyUp);
        look(context, -60, 20);
        context.takeScreenshot("abomination-mount-climbing");
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 120, () -> "Expected hooked legs to reach the wall's top, at " + where(server, FrameSize.MEDIUM),
                minecraft -> body(minecraft, FrameSize.MEDIUM).getY() >= FLAT_FEET + 6 && body(minecraft, FrameSize.MEDIUM).onGround());
        context.getInput().releaseKey(options -> options.keyUp);
        server.runOnServer(minecraft -> player(minecraft).stopRiding());
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
    }

    /** Wings rise on jump, hover once let go, fly where the rider looks, and glide down unridden. */
    private static void flying(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, "medium flesh wings+saddle_back mount", FrameSize.MEDIUM, RIDE_X, FLAT_FEET, FLY_Z);
        ride(server, FrameSize.MEDIUM);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            expect(body.wingsOpen(), "Expected wings open in the overworld");
            // A server without allow-flight kicks the rider of a floating vehicle unless it says it flies
            expect(body.isFlyingVehicle(), "Expected a winged mount to count as a flying vehicle");
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        look(context, 0, 0);
        context.getInput().holdKey(options -> options.keyJump);
        waitFor(context, server, 100, () -> "Expected wings to rise on the rider's jump, at " + where(server, FrameSize.MEDIUM),
                minecraft -> body(minecraft, FrameSize.MEDIUM).getY() > FLAT_FEET + 5);
        context.getInput().releaseKey(options -> options.keyJump);
        // It coasts a little as a happy ghast does, then hangs where it is
        context.waitTicks(40);
        double held = server.computeOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).getY());
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            double drift = body(minecraft, FrameSize.MEDIUM).getY() - held;
            expect(Math.abs(drift) < 0.3, "Expected the flier to hover once its rider let go, drifted " + drift);
        });
        expectClient(context, "Expected its wings spread in flight", minecraft -> clientBody(minecraft, FrameSize.MEDIUM).wingSpread(1) > 0.9F);
        look(context, 20, 15);
        context.waitTicks(3);
        context.takeScreenshot("abomination-mount-flying");

        // Looking down a little, forward carries it forward and down
        look(context, 0, 25);
        var before = server.computeOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).position());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(25);
        context.getInput().releaseKey(options -> options.keyUp);
        server.runOnServer(minecraft ->
        {
            var after = body(minecraft, FrameSize.MEDIUM).position();
            expect(after.z - before.z > 2, "Expected the flier to go where its rider looks, moved " + after.subtract(before));
            expect(after.y < before.y, "Expected looking down to bring it down, moved " + after.subtract(before));
        });

        // With some of its lift stolen it sinks under its rider, and with all of it its wings fold and it falls
        look(context, 0, 0);
        context.getInput().holdKey(options -> options.keyJump);
        waitFor(context, server, 200, () -> "Expected it to rise further, at " + where(server, FrameSize.MEDIUM), minecraft -> body(minecraft, FrameSize.MEDIUM).getY() > FLAT_FEET + 30);
        context.getInput().releaseKey(options -> options.keyJump);
        context.waitTicks(40);
        double high = server.computeOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            body.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.voxelindustry.voidheart.common.setup.VoidHeartEffects.STOLEN_LIFT, 200, 1));
            return body.getY();
        });
        context.waitTicks(20);
        double sunk = high - server.computeOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).getY());
        expect(sunk > 0.5, "Expected a mount with two thirds of its lift gone to sink, sank " + sunk);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            body.removeAllEffects();
            body.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.voxelindustry.voidheart.common.setup.VoidHeartEffects.STOLEN_LIFT, 60, 2));
            expect(!body.wingsOpen(), "Expected its wings folded with its lift gone");
        });
        context.waitTicks(15);
        double fell = high - sunk - server.computeOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).getY());
        System.out.println("Mount sank " + sunk + ", then fell " + fell);
        expect(fell > 4, "Expected a mount with its lift gone to fall, fell " + fell);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            body.removeAllEffects();
            body.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            body.resetFallDistance();
            expect(body.wingsOpen(), "Expected its wings open again with its lift back");
        });

        // Unridden in the air, it glides down and lands unhurt
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = body(minecraft, FrameSize.MEDIUM);
            body.teleportTo(body.getX(), FLAT_FEET + 14, body.getZ());
            player.stopRiding();
            player.teleportTo(body.getX() + 4, FLAT_FEET, body.getZ());
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        double fastest = 0;
        for (int tick = 0; tick < 60; tick++)
        {
            context.waitTicks(1);
            double fall = server.computeOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).getDeltaMovement().y);
            fastest = Math.min(fastest, fall);
        }
        double falling = fastest;
        expect(falling >= -AbominationBalance.GLIDE_FALL - 0.02, "Expected open wings to slow its fall to a glide, fell at " + falling);
        waitFor(context, server, 400, () -> "Expected the glider to land, at " + where(server, FrameSize.MEDIUM),
                minecraft -> body(minecraft, FrameSize.MEDIUM).onGround());
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            expect(body.getHealth() == body.getMaxHealth(), "Expected a glide to land unhurt, health " + body.getHealth() + "/" + body.getMaxHealth());
        });
    }

    /** In the dungeons its wings stay folded: jump only leaps. */
    private static void folded(ClientGameTestContext context, TestServerContext server)
    {
        discardBodies(server);
        server.runCommand("execute in voidheart:dungeons run tp @a " + (DUNGEON_SPOT + 0.5) + " " + (DUNGEON_Y + 1) + " " + (DUNGEON_SPOT + 0.5) + " 0 0");
        context.waitTicks(20);
        int low = DUNGEON_SPOT - 8;
        int high = DUNGEON_SPOT + 8;
        server.runCommand("execute in voidheart:dungeons run fill " + low + " " + DUNGEON_Y + " " + low + " " + high + " " + DUNGEON_Y + " " + high + " minecraft:polished_deepslate");
        server.runCommand("execute in voidheart:dungeons run fill " + low + " " + (DUNGEON_Y + 1) + " " + low + " " + high + " " + (DUNGEON_Y + 8) + " " + high + " minecraft:air");
        context.waitTicks(5);
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh wings+saddle_back mount");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var bodies = level.getEntities(Abomination.typeOf(FrameSize.MEDIUM), Abomination::isAlive);
            expect(bodies.size() == 1, "Expected one mount in the dungeons, found " + bodies.size());
            var body = bodies.getFirst();
            expect(!body.wingsOpen(), "Expected its wings folded in the dungeons");
            expect(!body.isFlyingVehicle(), "Expected folded wings not to count as a flying vehicle");
            body.teleportTo(DUNGEON_SPOT + 0.5, DUNGEON_Y + 1, DUNGEON_SPOT + 3.5);
        });
        var platform = new BlockPos(DUNGEON_SPOT, DUNGEON_Y, DUNGEON_SPOT + 3);
        waitForClient(context, 100, "Expected the client to see the platform and the mount on it in the dungeons",
                minecraft -> minecraft.level.getBlockState(platform).is(net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE)
                             && clientBody(minecraft, FrameSize.MEDIUM).position().distanceTo(new Vec3(DUNGEON_SPOT + 0.5, DUNGEON_Y + 1, DUNGEON_SPOT + 3.5)) < 0.6);
        server.runOnServer(minecraft ->
        {
            var body = VoidDungeons.level(minecraft).getEntities(Abomination.typeOf(FrameSize.MEDIUM), Abomination::isAlive).getFirst();
            player(minecraft).startRiding(body);
            expect(player(minecraft).getVehicle() == body, "Expected the player seated in the dungeons");
        });
        context.waitTicks(5);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        look(context, 30, 10);
        context.getInput().holdKey(options -> options.keyJump);
        double highest = 0;
        for (int tick = 0; tick < 40; tick++)
        {
            context.waitTicks(1);
            double y = server.computeOnServer(minecraft -> player(minecraft).getVehicle() instanceof Abomination body ? Double.valueOf(body.getY()) : Double.valueOf(0));
            highest = Math.max(highest, y);
            if (tick == 6)
                context.takeScreenshot("abomination-mount-folded");
        }
        context.getInput().releaseKey(options -> options.keyJump);
        double rose = highest - (DUNGEON_Y + 1);
        expect(rose > 0.5, "Expected a folded mount to leap on jump, rose " + rose);
        expect(rose < 3, "Expected folded wings not to fly, rose " + rose);
        expectClient(context, "Expected its wings to stay folded", minecraft -> minecraft.player.getVehicle() instanceof Abomination body && body.wingSpread(1) < 0.05F);

        server.runOnServer(minecraft ->
        {
            player(minecraft).stopRiding();
            for (var body : VoidDungeons.level(minecraft).getEntities(Abomination.typeOf(FrameSize.MEDIUM), Abomination::isAlive))
                body.discard();
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("execute in minecraft:overworld run tp @a 55.5 " + (POOL_TOP + 1) + " -4.5 0 30");
        context.waitTicks(20);
    }

    /** Ridden underwater, fins swim where the rider looks and keep the rider's breath; a mount without them throws its rider under. */
    private static void swimming(ClientGameTestContext context, TestServerContext server)
    {
        int end = POOL_SIZE - 1;
        server.runCommand("fill " + POOL_X + " " + POOL_FLOOR + " " + POOL_Z + " " + (POOL_X + end) + " " + POOL_TOP + " " + (POOL_Z + end) + " minecraft:glass");
        server.runCommand("fill " + (POOL_X + 1) + " " + POOL_FLOOR + " " + (POOL_Z + 1) + " " + (POOL_X + end - 1) + " " + POOL_TOP + " " + (POOL_Z + end - 1)
                          + " minecraft:water");
        context.waitTicks(5);

        place(context, server, "medium flesh fins+saddle_back mount", FrameSize.MEDIUM, 55.5, POOL_FLOOR + 2, 3.5);
        ride(server, FrameSize.MEDIUM);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        look(context, 0, 10);
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getVehicle() == body(minecraft, FrameSize.MEDIUM), "Expected the finned mount to keep its rider underwater");
            expect(player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER), "Expected the rider's head under water");
            expect(player.hasEffect(MobEffects.BREATH_OF_THE_NAUTILUS), "Expected the rider to keep their breath on a finned mount");
            expect(player.getAirSupply() == player.getMaxAirSupply(), "Expected the rider's air untouched, " + player.getAirSupply() + "/" + player.getMaxAirSupply());
        });
        var before = server.computeOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).position());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(20);
        context.getInput().releaseKey(options -> options.keyUp);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            var moved = body.position().subtract(before);
            expect(moved.z > 2, "Expected the finned mount to swim where its rider looks, moved " + moved);
            expect(body.getAirSupply() == body.getMaxAirSupply(), "Expected a finned body never to run short of air");
        });
        context.waitTicks(30);
        double settled = server.computeOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).getY());
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            double drift = body(minecraft, FrameSize.MEDIUM).getY() - settled;
            expect(Math.abs(drift) < 0.5, "Expected a ridden finned mount neither to sink nor rise on its own, drifted " + drift);
        });
        look(context, 160, 15);
        context.waitTicks(3);
        context.takeScreenshot("abomination-mount-swimming");
        server.runOnServer(minecraft -> player(minecraft).stopRiding());

        // Without fins it throws its rider once their head goes under
        place(context, server, "medium flesh saddle_back mount", FrameSize.MEDIUM, 55.5, POOL_FLOOR, 7.5);
        ride(server, FrameSize.MEDIUM);
        waitFor(context, server, 60, "Expected a mount without fins to throw its rider under water", minecraft -> !player(minecraft).isPassenger());
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
    }

    /** Metal without fins sinks to the floor and never drowns; finned Metal floats. */
    private static void sinking(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, "medium metal none", FrameSize.MEDIUM, 53.5, POOL_TOP - 1, 4.5);
        place(context, server, "small metal fins", FrameSize.SMALL, 57.5, POOL_TOP - 1, 4.5);
        server.runOnServer(minecraft ->
        {
            body(minecraft, FrameSize.MEDIUM).setStaying(true);
            body(minecraft, FrameSize.SMALL).setStaying(true);
            player(minecraft).teleportTo(55.5, POOL_TOP + 1, POOL_Z - 2.5);
        });
        waitFor(context, server, 200, () -> "Expected Metal without fins to sink to the floor, at " + where(server, FrameSize.MEDIUM),
                minecraft -> body(minecraft, FrameSize.MEDIUM).getY() < POOL_FLOOR + 0.5 && body(minecraft, FrameSize.MEDIUM).onGround());
        context.waitTicks(200);
        server.runOnServer(minecraft ->
        {
            var sunk = body(minecraft, FrameSize.MEDIUM);
            expect(sunk.getY() < POOL_FLOOR + 0.5, "Expected sunk Metal to stay on the floor, at " + sunk.getY());
            expect(sunk.getAirSupply() == sunk.getMaxAirSupply() && sunk.getHealth() == sunk.getMaxHealth(),
                    "Expected sunk Metal never to drown, air " + sunk.getAirSupply() + " health " + sunk.getHealth());
            var finned = body(minecraft, FrameSize.SMALL);
            expect(finned.getY() > POOL_TOP - 2, "Expected finned Metal to keep to the surface, at " + finned.getY());
        });
        aimFrom(context, server, POOL_X - 1.5, FLAT_FEET, 4.5, 53.5, POOL_FLOOR + 0.6, 4.5, 10);
        context.takeScreenshot("abomination-metal-sunk");
        discardBodies(server);
    }

    /** A Large mount seats its maker and one more behind, and no third. */
    private static void twoSeats(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, "large flesh saddle_back mount", FrameSize.LARGE, 80.5, FLAT_FEET, 3.5);
        aimFrom(context, server, 77.6, FLAT_FEET, 3.5, 80.5, FLAT_FEET + 0.8, 3.5, 5);
        rightClick(context);
        waitFor(context, server, 20, "Expected a click to seat the maker on the Large mount",
                minecraft -> player(minecraft).getVehicle() == body(minecraft, FrameSize.LARGE));
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.LARGE);
            expect(body.seats() == 2, "Expected a Large mount to seat two, seats " + body.seats());
            var second = spawn(minecraft, EntityTypes.HUSK, 80.5, FLAT_FEET, 6.5);
            second.setNoAi(true);
            expect(second.startRiding(body), "Expected a second rider to take the Large mount's back seat");
            var third = spawn(minecraft, EntityTypes.HUSK, 80.5, FLAT_FEET, 8.5);
            third.setNoAi(true);
            expect(!third.startRiding(body), "Expected no third seat on a Large mount");
            third.discard();
            expect(body.getControllingPassenger() == player(minecraft), "Expected the maker in front to steer");
        });
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.LARGE);
            var forward = Vec3.directionFromRotation(0, body.getYRot());
            var front = player(minecraft).position();
            var back = body.getPassengers().get(1).position();
            double ahead = front.subtract(back).dot(forward);
            expect(ahead > 0.4, "Expected the second rider behind the first, ahead by " + ahead);
        });
        // Seen from the front, the maker sits ahead of the second rider
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        look(context, 0, 15);
        context.waitTicks(5);
        context.takeScreenshot("abomination-mount-large");
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.LARGE);
            for (var passenger : List.copyOf(body.getPassengers()))
            {
                passenger.stopRiding();
                if (passenger instanceof Mob)
                    passenger.discard();
            }
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        discardBodies(server);
    }

    /** Every movement part at once, on a Medium and a Large body, held still for review. */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, "medium earth hooked_legs+fins+wings+saddle_back mount", FrameSize.MEDIUM, 90.5, FLAT_FEET, 20.5);
        place(context, server, "large metal hooked_legs+fins+wings+saddle_back mount", FrameSize.LARGE, 98.5, FLAT_FEET, 20.5);
        server.runOnServer(minecraft ->
        {
            for (var size : List.of(FrameSize.MEDIUM, FrameSize.LARGE))
            {
                var body = body(minecraft, size);
                body.setNoAi(true);
                body.snapTo(body.getX(), body.getY(), body.getZ(), 90, 0);
                body.setYHeadRot(90);
                body.setYBodyRot(90);
            }
        });
        context.waitTicks(5);
        // On the ground, wings folded along the flanks
        aimFrom(context, server, 90.5, FLAT_FEET - 0.3, 22.4, 90.5, FLAT_FEET + 0.55, 20.5, 5);
        context.takeScreenshot("abomination-medium-movers-side");
        aimFrom(context, server, 92.2, FLAT_FEET + 0.6, 21.9, 90.5, FLAT_FEET + 0.6, 20.5, 5);
        context.takeScreenshot("abomination-medium-movers-back");
        aimFrom(context, server, 98.5, FLAT_FEET - 0.1, 23.6, 98.5, FLAT_FEET + 0.8, 20.5, 5);
        context.takeScreenshot("abomination-large-movers-side");
        aimFrom(context, server, 101.0, FLAT_FEET + 1.0, 22.4, 98.5, FLAT_FEET + 0.9, 20.5, 5);
        context.takeScreenshot("abomination-large-movers-back");

        // Held off the ground, the wings spread
        server.runOnServer(minecraft ->
        {
            for (var size : List.of(FrameSize.MEDIUM, FrameSize.LARGE))
            {
                var body = body(minecraft, size);
                body.teleportTo(body.getX(), FLAT_FEET + 2.5, body.getZ());
                body.setOnGround(false);
            }
        });
        waitForClient(context, 40, "Expected the wings of bodies held off the ground to spread",
                minecraft -> clientBody(minecraft, FrameSize.MEDIUM).wingSpread(1) > 0.95F && clientBody(minecraft, FrameSize.LARGE).wingSpread(1) > 0.95F);
        aimFrom(context, server, 92.6, FLAT_FEET + 2.6, 22.3, 90.5, FLAT_FEET + 3.0, 20.5, 5);
        context.takeScreenshot("abomination-medium-wings-spread");
        aimFrom(context, server, 101.6, FLAT_FEET + 3.4, 23.2, 98.5, FLAT_FEET + 3.3, 20.5, 5);
        context.takeScreenshot("abomination-large-wings-spread");
        discardBodies(server);
    }

    /**
     * For a killer who knows Sinew and Joint, the Lammergeier always gives up a Flitting Membrane, the Undertow and the Diver a Fanned Cirrus, and
     * medium crabs now and then a Hooked Dactyl; for one who knows the Second Rank, a Wraith Beast now and then gives up its Withers.
     */
    private static void reagents(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.teleportTo(120.5, FLAT_FEET, 100.5);
            var at = new BlockPos(130, FLAT_FEET, 100);
            always(minecraft, level, player, VoidHeartEntities.LAMMERGEIER, at, AbominationContent.FLITTING_MEMBRANE);
            always(minecraft, level, player, VoidHeartEntities.UNDERTOW, at, AbominationContent.FANNED_CIRRUS);
            always(minecraft, level, player, VoidHeartEntities.DIVER, at, AbominationContent.FANNED_CIRRUS);
            int dactyls = sometimes(minecraft, level, player, VoidHeartEntities.CORRUPTED_CRAB_MEDIUM, at, AbominationContent.HOOKED_DACTYL, 40);
            expect(dactyls > 0 && dactyls < 40, "Expected medium crabs to give up a Hooked Dactyl now and then, gave " + dactyls + " from 40");
            int withers = sometimes(minecraft, level, player, VoidHeartEntities.WRAITH_BEAST, at, AbominationContent.WRAITH_WITHERS, 30);
            expect(withers > 0 && withers < 30, "Expected Wraith Beasts to give up their Withers now and then, gave " + withers + " from 30");
        });
    }

    private static void always(MinecraftServer minecraft, ServerLevel level, net.minecraft.server.level.ServerPlayer player, EntityType<? extends Mob> type,
                               BlockPos at, Item reagent)
    {
        slay(level, player, spawn(minecraft, type, at.getX() + 0.5, at.getY(), at.getZ() + 0.5));
        int count = dropped(level, at, reagent);
        expect(count == 1, "Expected " + type.getDescriptionId() + " always to give up one " + reagent + ", gave " + count);
        clearItems(level, at);
    }

    private static int sometimes(MinecraftServer minecraft, ServerLevel level, net.minecraft.server.level.ServerPlayer player, EntityType<? extends Mob> type,
                                 BlockPos at, Item reagent, int kills)
    {
        int count = 0;
        for (int kill = 0; kill < kills; kill++)
        {
            slay(level, player, spawn(minecraft, type, at.getX() + 0.5, at.getY(), at.getZ() + 0.5));
            count += dropped(level, at, reagent);
            clearItems(level, at);
        }
        return count;
    }

    /** Kills a mob as the player, through whatever keeps blows off it. */
    private static void slay(ServerLevel level, net.minecraft.server.level.ServerPlayer player, LivingEntity mob)
    {
        var source = level.damageSources().source(DamageTypes.GENERIC_KILL, player);
        for (int blow = 0; blow < 20 && mob.isAlive(); blow++)
        {
            mob.setInvulnerableTime(0);
            mob.hurtServer(level, source, 100_000);
        }
        expect(!mob.isAlive(), "Expected " + mob.getType().getDescriptionId() + " to die");
    }

    private static int dropped(ServerLevel level, BlockPos at, Item item)
    {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6), entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static void clearItems(ServerLevel level, BlockPos at)
    {
        for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6)))
            item.discard();
    }

    // Helpers ---------------------------------------------------------------------------------------------------------

    /** Forms a creature by command and sets it staying at a point, facing south. Any body of the same size the player kept is replaced. */
    private static java.util.UUID place(ClientGameTestContext context, TestServerContext server, String design, FrameSize size, double x, double y, double z)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.stopRiding();
            for (var old : minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive))
                old.discard();
        });
        server.runCommand("execute as @a at @a run voidheart abomination spawn " + design);
        context.waitTicks(2);
        var id = server.computeOnServer(minecraft ->
        {
            var body = body(minecraft, size);
            // Told to stay, so it doesn't walk off to its maker before the test begins
            body.setStaying(true);
            body.teleportTo(x, y, z);
            body.setYRot(0);
            body.setYHeadRot(0);
            body.setYBodyRot(0);
            return body.getUUID();
        });
        // A ridden body moves as its rider's client has it, so the client must see it where it was set first
        waitForClient(context, 40, "Expected the client to see the " + size + " body where it was set",
                minecraft -> clientBody(minecraft, size).position().distanceTo(new Vec3(x, y, z)) < 0.6);
        return id;
    }

    private static void ride(TestServerContext server, FrameSize size)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = body(minecraft, size);
            expect(player.startRiding(body), "Expected the player seated on the " + size + " body");
        });
    }

    /** Turns the rider on their own client, which steers a ridden mount. */
    private static void look(ClientGameTestContext context, float yaw, float pitch)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.player.setYRot(yaw);
            minecraft.player.setXRot(pitch);
            minecraft.player.yRotO = yaw;
            minecraft.player.xRotO = pitch;
        });
    }

    private static void discardBodies(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).stopRiding();
            for (var size : FrameSize.values())
                for (var body : minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive))
                    body.discard();
        });
    }

    private static Abomination body(MinecraftServer minecraft, FrameSize size)
    {
        var bodies = new ArrayList<>(minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive));
        if (bodies.size() != 1)
            throw new AssertionError("Expected one " + size + " body in the overworld, found " + bodies.size());
        return bodies.getFirst();
    }

    private static Abomination clientBody(net.minecraft.client.Minecraft minecraft, FrameSize size)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof Abomination body && body.getType() == Abomination.typeOf(size))
                return body;
        throw new AssertionError("Expected a " + size + " body on the client");
    }

    private static String where(TestServerContext server, FrameSize size)
    {
        return server.computeOnServer(minecraft ->
        {
            var body = body(minecraft, size);
            return String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f ground=%s ridden=%s", body.getX(), body.getY(), body.getZ(), body.onGround(), body.isVehicle());
        });
    }

    private static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected an organ at " + CONSOLE);
    }
}
