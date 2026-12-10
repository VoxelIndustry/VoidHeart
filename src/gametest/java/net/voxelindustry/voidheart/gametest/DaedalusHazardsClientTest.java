package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarBlock;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile;
import net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeTile;
import net.voxelindustry.voidheart.common.content.daedalus.RollingStacksTile;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornBlock;
import net.voxelindustry.voidheart.common.content.daedalus.StackEndBlock;
import net.voxelindustry.voidheart.common.content.daedalus.StackRailBlock;
import net.voxelindustry.voidheart.common.content.daedalus.FlightTurntableBlock;
import net.voxelindustry.voidheart.common.content.daedalus.SwingingFlightTile;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornTile;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHorns;
import net.voxelindustry.voidheart.common.content.daedalus.WrithingWalls;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusArcs;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusStacks;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusFlights;
import net.voxelindustry.voidheart.common.world.daedalus.FlightCycle;
import net.voxelindustry.voidheart.common.world.daedalus.StackCycle;
import net.voxelindustry.voidheart.common.world.daedalus.HornNetwork;
import net.voxelindustry.voidheart.common.world.daedalus.IntakeCycle;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.daedalus.WrithingGrip;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Daedalus's hazards in generated districts. A cistern's intake rests dark, stirs with a glow and bubbles, then draws: a mob and a player swimming
 * over it are pulled down against its grate. A warren's speaking horns stay silent for a player walking or sneaking, but sprinting, a blow or a block
 * broken near one sounds every horn within reach, and the creatures near them come to the noise. A gallery's collared columns charge, then arc across
 * the aisle: what stands in it is struck and slowed, metal beside it draws a fork, and a Legionary is overloaded. All of them only come away whole under
 * silk touch. A writhing's living walls ripple toward what stays against them and swallow it: a zombie is held still and spat out unhurt, a wraith
 * slips them, and a player is held, hurt, and torn free by blows on the wall, then slips it a while. An archive's rolling stacks warn, then roll their
 * carriages across, on the clients too: what is caught in the closing aisle, a zombie or a player, is crushed and pushed out at its nearer end, and a
 * block wedged in the aisle jams it. A stairwell's swinging flight shudders, then is taken up from under a zombie and a player standing on it, so both
 * fall, and drawn turning a quarter round onto its other way, where it is set down with its stairs climbing away from its new low end, the rails it
 * left closed and the ones it reached open. A block wedged where it would land jams it.
 */
public class DaedalusHazardsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int ARRIVAL_TICKS = 40;
    private static final String WITNESS = "intake_witness";

    private record Intake(int x, int y, int z, int surface)
    {
        BlockPos pos()
        {
            return new BlockPos(x, y, z);
        }
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                checkIntake(context, world, server);
                server.runCommand("execute as @a run voidheart daedalus leave");
                context.waitTicks(10);
                checkHornArena(context, server);
                checkWarrenHorns(context, world, server);
                checkArcs(context, world, server);
                checkStacks(context, world, server);
                checkFlights(context, world, server);
                checkWrithing(context, world, server);

                server.runCommand("execute as @a run voidheart daedalus leave");
                context.waitTicks(10);
            }
            finally
            {
                GameTestKit.restoreClient(context, server, saved);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // A cistern's intake
    // ---------------------------------------------------------------------------------------------

    private static void checkIntake(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus visit cistern");
        context.waitTicks(ARRIVAL_TICKS);
        server.runCommand("execute as @a run voidheart daedalus hazard intake");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var found = server.computeOnServer(minecraft -> VoidDaedalus.nearestIntake(player(minecraft)));
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The intake should be loaded", minecraft ->
                VoidDaedalus.level(minecraft).getBlockEntity(new BlockPos(found.x(), found.y(), found.z())) instanceof CisternIntakeTile);
        var intake = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var at = new BlockPos(found.x(), found.y() + 1, found.z()).mutable();
            while (level.getFluidState(at.above()).is(FluidTags.WATER))
                at.move(0, 1, 0);
            return new Intake(found.x(), found.y(), found.z(), at.getY());
        });
        server.runOnServer(minecraft -> expect(intake.surface() - intake.y() >= 6, "An intake should lie under deep water, found " + (intake.surface() - intake.y()) + " blocks"));
        // The garrisons stand where they were placed; none may wander into the shots
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,distance=..64]");

        setPhase(context, server, intake, IntakeCycle.Phase.REST);
        server.runOnServer(minecraft -> expect(state(minecraft, intake).getLightEmission() == 0, "A resting intake should be dark"));
        context.takeScreenshot("daedalus-intake-rest-walkway");
        lookUnder(context, server, intake);
        context.takeScreenshot("daedalus-intake-rest");

        setPhase(context, server, intake, IntakeCycle.Phase.STIR);
        server.runOnServer(minecraft -> expect(state(minecraft, intake).getLightEmission() > 0, "A stirring intake should glow"));
        context.waitTicks(20);
        context.takeScreenshot("daedalus-intake-stir");

        setPhase(context, server, intake, IntakeCycle.Phase.DRAW);
        server.runOnServer(minecraft -> expect(state(minecraft, intake).getLightEmission() > CisternIntakeBlock.light(state(minecraft, intake).setValue(CisternIntakeBlock.PHASE,
                IntakeCycle.Phase.STIR)), "A drawing intake should glow brighter than a stirring one"));
        context.waitTicks(20);
        context.takeScreenshot("daedalus-intake-draw");
        lookAcross(context, server, intake);
        context.waitTicks(10);
        context.takeScreenshot("daedalus-intake-draw-surface");

        checkMobDrawn(context, server, intake);
        checkPlayerDrawn(context, server, intake);
        checkDrops(server, intake);
    }

    private static net.minecraft.world.level.block.state.BlockState state(MinecraftServer minecraft, Intake intake)
    {
        return VoidDaedalus.level(minecraft).getBlockState(intake.pos());
    }

    private static void setPhase(ClientGameTestContext context, TestServerContext server, Intake intake, IntakeCycle.Phase phase)
    {
        server.runCommand("execute as @a run voidheart daedalus hazard intake " + phase.getSerializedName());
        waitFor(context, server, 20, () -> "The intake should show " + phase, minecraft -> state(minecraft, intake).getValue(CisternIntakeBlock.PHASE) == phase);
        context.waitTicks(2);
    }

    private static void fly(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }

    /** Down in the water beside the grate, looking at it, where flying keeps the camera out of its draw. */
    private static void lookUnder(ClientGameTestContext context, TestServerContext server, Intake intake)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(intake.x() + 3.5, intake.y() + 3, intake.z() + 0.5,
                intake.x() + 0.5, intake.y() + 1, intake.z() + 0.5));
        fly(server);
        context.waitTicks(5);
    }

    /** Just over the surface, a few blocks off, looking down across the water over the grate. */
    private static void lookAcross(ClientGameTestContext context, TestServerContext server, Intake intake)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(intake.x() + 4.5, intake.surface() + 2.5, intake.z() + 0.5,
                intake.x() + 0.5, intake.surface() + 0.5, intake.z() + 0.5));
        fly(server);
        context.waitTicks(5);
    }

    private static double across(double x, double z, Intake intake)
    {
        return Math.hypot(x - intake.x() - 0.5, z - intake.z() - 0.5);
    }

    /** A pig floats, so it is the draw alone that takes it down; it can't walk off, so it is the draw that brings it in. */
    private static void checkMobDrawn(ClientGameTestContext context, TestServerContext server, Intake intake)
    {
        setPhase(context, server, intake, IntakeCycle.Phase.DRAW);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.snapTo(intake.x() + 3.0, intake.surface(), intake.z() + 0.5, 0, 0);
            pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            pig.setPersistenceRequired();
            pig.addTag(WITNESS);
            level.addFreshEntity(pig);
        });
        waitFor(context, server, 100, () -> "The intake should draw the pig down onto its grate", minecraft ->
        {
            var pig = witness(minecraft, intake);
            return pig != null && across(pig.getX(), pig.getZ(), intake) < 1.2 && pig.getY() - (intake.y() + 1) < IntakeCycle.HOLD;
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var pig = witness(minecraft, intake);
            expect(pig != null && pig.getY() - (intake.y() + 1) < IntakeCycle.HOLD, "The pig should be held against the grate, not float back up");
        });
        lookUnder(context, server, intake);
        context.takeScreenshot("daedalus-intake-held");
        server.runCommand("kill @e[tag=" + WITNESS + "]");
    }

    private static Mob witness(MinecraftServer minecraft, Intake intake)
    {
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(Mob.class, new AABB(intake.pos()).inflate(8, 12, 8),
                mob -> mob.isAlive() && mob.entityTags().contains(WITNESS));
        return found.isEmpty() ? null : found.getFirst();
    }

    /** A player swimming over the grate is drawn down by their own client. */
    private static void checkPlayerDrawn(ClientGameTestContext context, TestServerContext server, Intake intake)
    {
        setPhase(context, server, intake, IntakeCycle.Phase.REST);
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a resistance infinite 4 true");
        server.runCommand("effect give @a water_breathing infinite 0 true");
        server.runCommand("execute in voidheart:daedalus run tp @a " + (intake.x() + 2.5) + " " + intake.surface() + " " + (intake.z() + 0.5) + " 90 0");
        context.waitTicks(10);
        setPhase(context, server, intake, IntakeCycle.Phase.DRAW);
        waitForClient(context, 120, "The intake should draw the player down onto its grate", minecraft ->
                across(minecraft.player.getX(), minecraft.player.getZ(), intake) < 1.2 && minecraft.player.getY() - (intake.y() + 1) < IntakeCycle.HOLD);
        context.waitTicks(20);
        expectClient(context, "The player should be held against the grate", minecraft -> minecraft.player.getY() - (intake.y() + 1) < IntakeCycle.HOLD);
        context.takeScreenshot("daedalus-intake-player-held");

        // Once it rests, the player swims free
        setPhase(context, server, intake, IntakeCycle.Phase.REST);
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }

    private static void checkDrops(TestServerContext server, Intake intake)
    {
        server.runOnServer(minecraft -> expect(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(state(minecraft, intake)), "A pickaxe should break an intake"));
        checkSilkTouch(server, intake.pos(), VoidHeartBlocks.CISTERN_INTAKE);
    }

    /** It breaks to nothing under a plain pickaxe, and comes away whole under silk touch through a real survival break. */
    private static void checkSilkTouch(TestServerContext server, BlockPos pos, Block block)
    {
        server.runOnServer(minecraft ->
        {
            var level = (net.minecraft.server.level.ServerLevel) player(minecraft).level();
            var player = player(minecraft);
            var state = level.getBlockState(pos);
            expect(state.is(block), "Expected " + block + " at " + pos + ", found " + state);
            var plain = new ItemStack(Items.IRON_PICKAXE);
            var silk = new ItemStack(Items.IRON_PICKAXE);
            silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
            expect(Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, plain).isEmpty(), block + " should break to nothing without silk touch");
            var drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, silk);
            expect(drops.size() == 1 && drops.getFirst().is(block.asItem()), "Silk touch should keep " + block + ", dropped " + drops);

            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, silk);
            expect(player.gameMode.destroyBlock(pos), "The player should break " + block);
            var items = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), item -> item.getItem().is(block.asItem()));
            expect(items.size() == 1, "Breaking " + block + " under silk touch should drop it, found " + items.size());
            items.forEach(item -> item.discard());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        });
    }

    // ---------------------------------------------------------------------------------------------
    // Speaking horns, on a runway built for them
    // ---------------------------------------------------------------------------------------------

    private static final int ARENA_Y = 120;
    private static final BlockPos HORN_NEAR = new BlockPos(4, ARENA_Y + 2, 4);
    private static final BlockPos HORN_FAR = new BlockPos(28, ARENA_Y + 2, 4);
    private static final String CALLED = "horn_called";
    private static final String STRUCK = "horn_struck";

    private static boolean sounding(MinecraftServer minecraft, BlockPos pos)
    {
        var state = minecraft.overworld().getBlockState(pos);
        return state.is(VoidHeartBlocks.SPEAKING_HORN) && state.getValue(SpeakingHornBlock.SOUNDING);
    }

    private static Mob tagged(MinecraftServer minecraft, String tag)
    {
        var found = minecraft.overworld().getEntitiesOfClass(Mob.class, new AABB(0, ARENA_Y - 4, -10, 40, ARENA_Y + 10, 10), mob -> mob.isAlive() && mob.entityTags().contains(tag));
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Back at the runway's start, on its floor, facing along it. */
    private static void toStart(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute in minecraft:overworld run tp @a 1.5 " + (ARENA_Y + 1) + " 0.5 -90 10");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
    }

    private static void move(ClientGameTestContext context, int ticks, boolean sneak, boolean sprint)
    {
        var input = context.getInput();
        if (sneak)
            input.holdKey(options -> options.keyShift);
        if (sprint)
            input.holdKey(options -> options.keySprint);
        input.holdKeyFor(options -> options.keyUp, ticks);
        if (sneak)
            input.releaseKey(options -> options.keyShift);
        if (sprint)
            input.releaseKey(options -> options.keySprint);
        context.waitTicks(3);
    }

    private static void checkHornArena(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute in minecraft:overworld run fill -2 " + ARENA_Y + " -4 40 " + ARENA_Y + " 3 minecraft:stone");
        server.runCommand("execute in minecraft:overworld run fill -2 " + (ARENA_Y + 1) + " -4 40 " + (ARENA_Y + 6) + " 3 minecraft:air");
        server.runCommand("execute in minecraft:overworld run setblock " + HORN_NEAR.getX() + " " + HORN_NEAR.getY() + " " + HORN_NEAR.getZ() + " voidheart:speaking_horn[facing=north]");
        server.runCommand("execute in minecraft:overworld run setblock " + HORN_FAR.getX() + " " + HORN_FAR.getY() + " " + HORN_FAR.getZ() + " voidheart:speaking_horn[facing=north]");
        server.runCommand("gamemode creative @a");
        // A husk out of the sun's reach of harm, by the far horn and out of the near one's call
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            husk.snapTo(HORN_FAR.getX() + 2.5, ARENA_Y + 1, 0.5, 90, 0);
            husk.setPersistenceRequired();
            husk.addTag(CALLED);
            level.addFreshEntity(husk);
        });
        toStart(context, server);
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(SpeakingHorns.loaded(minecraft.overworld()).containsAll(java.util.List.of(HORN_NEAR, HORN_FAR)),
                "Both horns should be listening, loaded: " + SpeakingHorns.loaded(minecraft.overworld())));

        // Sneaking and walking past a horn stay unheard
        move(context, 30, true, false);
        toStart(context, server);
        move(context, 16, false, false);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            expect(!sounding(minecraft, HORN_NEAR) && !sounding(minecraft, HORN_FAR), "Walking and sneaking past a horn should stay unheard");
            expect(!SpeakingHorns.isCalled(tagged(minecraft, CALLED)), "Nothing should be called by a quiet walk");
        });

        // Sprinting past one sounds both, the far one after the near
        toStart(context, server);
        var heardAt = context.computeOnClient(minecraft -> minecraft.player.position());
        context.getInput().holdKey(options -> options.keySprint);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 30, "Sprinting past a horn should sound it", minecraft -> sounding(minecraft, HORN_NEAR));
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);
        context.runOnClient(minecraft -> minecraft.player.setSprinting(false));
        waitFor(context, server, 20, "The noise should run down the tubes to the far horn", minecraft -> sounding(minecraft, HORN_FAR));
        server.runCommand("execute in minecraft:overworld run tp @a " + aimedPose(HORN_NEAR.getX() + 0.5, ARENA_Y + 1, 1.5, HORN_NEAR.getX() + 0.5, HORN_NEAR.getY() + 0.5, HORN_NEAR.getZ() + 0.5));
        context.waitTicks(2);
        context.takeScreenshot("daedalus-horn-sounding-close");
        server.runOnServer(minecraft ->
        {
            var husk = tagged(minecraft, CALLED);
            expect(husk != null && SpeakingHorns.isCalled(husk), "The far horn should call the husk beside it");
        });
        waitFor(context, server, 400, () -> "The husk should come to where the noise was made", minecraft ->
        {
            var husk = tagged(minecraft, CALLED);
            return husk != null && husk.position().distanceTo(heardAt) < 7;
        });
        waitFor(context, server, HornNetwork.SOUNDING_TICKS + 5, "A horn's throat should go dark again", minecraft -> !sounding(minecraft, HORN_NEAR) && !sounding(minecraft, HORN_FAR));

        // A blow landing near it, once it has kept quiet a while
        server.runCommand("kill @e[tag=" + CALLED + "]");
        context.waitTicks(HornNetwork.QUIET_TICKS);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            husk.snapTo(HORN_NEAR.getX() + 1.5, ARENA_Y + 1, 0.5, 0, 0);
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            husk.addTag(STRUCK);
            level.addFreshEntity(husk);
            husk.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 1);
        });
        waitFor(context, server, 20, "A blow landing near a horn should sound it", minecraft -> sounding(minecraft, HORN_NEAR));
        server.runCommand("kill @e[tag=" + STRUCK + "]");

        // A block broken near it
        context.waitTicks(HornNetwork.QUIET_TICKS);
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(new BlockPos(HORN_NEAR.getX() + 2, ARENA_Y, 1), false, player(minecraft)));
        waitFor(context, server, 20, "A block broken near a horn should sound it", minecraft -> sounding(minecraft, HORN_NEAR));

        checkSilkTouch(server, HORN_FAR, VoidHeartBlocks.SPEAKING_HORN);
        server.runCommand("execute in minecraft:overworld run fill -2 " + ARENA_Y + " -4 40 " + (ARENA_Y + 6) + " 4 minecraft:air");
    }

    // ---------------------------------------------------------------------------------------------
    // Speaking horns in a generated warren
    // ---------------------------------------------------------------------------------------------

    /** From a little way down the passage, looking back at the horn in its wall. */
    private static void lookAlong(ClientGameTestContext context, TestServerContext server, BlockPos horn)
    {
        var facing = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(horn).getValue(SpeakingHornBlock.FACING));
        var along = facing.getClockWise();
        double x = horn.getX() + 0.5 + facing.getStepX() * 1.5 + along.getStepX() * 2;
        double z = horn.getZ() + 0.5 + facing.getStepZ() * 1.5 + along.getStepZ() * 2;
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(x, horn.getY() - 0.6, z, horn.getX() + 0.5, horn.getY() + 0.5, horn.getZ() + 0.5));
        fly(server);
        context.waitTicks(5);
    }

    private static void checkWarrenHorns(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus visit warren");
        context.waitTicks(ARRIVAL_TICKS);
        server.runCommand("execute as @a run voidheart daedalus hazard horn");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var horn = server.computeOnServer(minecraft ->
        {
            var found = VoidDaedalus.nearestHorn(player(minecraft));
            return new BlockPos(found.x(), found.y(), found.z());
        });
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The horn should be loaded", minecraft -> VoidDaedalus.level(minecraft).getBlockEntity(horn) instanceof SpeakingHornTile);
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,distance=..64]");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
        context.takeScreenshot("daedalus-horn");
        lookAlong(context, server, horn);
        context.takeScreenshot("daedalus-horn-along");

        server.runCommand("execute as @a run voidheart daedalus hazard horn sound");
        waitFor(context, server, 10, "The horn should sound", minecraft -> VoidDaedalus.level(minecraft).getBlockState(horn).getValue(SpeakingHornBlock.SOUNDING));
        waitForClient(context, 20, "The client should see the horn sound", minecraft -> minecraft.level.getBlockState(horn).getValue(SpeakingHornBlock.SOUNDING));
        // The chunk is rebuilt a frame or two after the state arrives
        context.waitTicks(3);
        context.takeScreenshot("daedalus-horn-sounding-along");
        server.runCommand("execute as @a run voidheart daedalus hazard horn");
        context.waitTicks(3);
        context.takeScreenshot("daedalus-horn-sounding");
        waitFor(context, server, 20, "The noise should run on to the horns around it", minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            return SpeakingHorns.loaded(level).stream().filter(pos -> !pos.equals(horn))
                    .anyMatch(pos -> level.getBlockState(pos).is(VoidHeartBlocks.SPEAKING_HORN) && level.getBlockState(pos).getValue(SpeakingHornBlock.SOUNDING));
        });
    }

    // ---------------------------------------------------------------------------------------------
    // A gallery's arc colonnade
    // ---------------------------------------------------------------------------------------------

    private static final String ARC_WITNESS = "arc_witness";

    private static BlockPos lead(DaedalusArcs.Pair pair)
    {
        return new BlockPos(pair.x(), pair.y(), pair.z());
    }

    private static void setArc(ClientGameTestContext context, TestServerContext server, DaedalusArcs.Pair pair, ArcCycle.Phase phase)
    {
        server.runCommand("execute as @a run voidheart daedalus hazard arc " + phase.getSerializedName());
        waitFor(context, server, 20, () -> "The arc pair should show " + phase, minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            boolean[] all = { true };
            pair.forEachCollar((x, y, z, lead) -> all[0] &= level.getBlockState(new BlockPos(x, y, z)).getValue(ArcCollarBlock.PHASE) == phase);
            return all[0];
        });
        waitForClient(context, 20, "The client should see the collars " + phase, minecraft -> minecraft.level.getBlockState(lead(pair)).getValue(ArcCollarBlock.PHASE) == phase);
        context.waitTicks(3);
    }

    /** Spawns a witness at a point on the aisle's floor, kept still. */
    private static void witness(TestServerContext server, net.minecraft.world.entity.EntityType<? extends Mob> type, double x, double y, double z, boolean ironClad)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var mob = type.create(level, EntitySpawnReason.COMMAND);
            mob.snapTo(x, y, z, 0, 0);
            mob.setNoAi(true);
            mob.setPersistenceRequired();
            mob.addTag(ARC_WITNESS);
            if (ironClad)
                mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            level.addFreshEntity(mob);
        });
    }

    private static java.util.List<Mob> witnesses(MinecraftServer minecraft, DaedalusArcs.Pair pair)
    {
        return VoidDaedalus.level(minecraft).getEntitiesOfClass(Mob.class, new AABB(lead(pair)).inflate(12), mob -> mob.entityTags().contains(ARC_WITNESS));
    }

    private static void checkArcs(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus visit gallery");
        context.waitTicks(ARRIVAL_TICKS);
        server.runCommand("execute as @a run voidheart daedalus hazard arc");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var pair = server.computeOnServer(minecraft -> VoidDaedalus.nearestArc(player(minecraft)));
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The leading collar should be loaded", minecraft -> VoidDaedalus.level(minecraft).getBlockEntity(lead(pair)) instanceof ArcCollarTile);
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,distance=..64]");
        var middle = VoidDaedalus.arcMiddle(pair);
        // Looking along the hall at the pair from beside it, a little raised
        double sideX = pair.alongX() ? 0 : -5, sideZ = pair.alongX() ? -5 : 0;
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(middle.x + sideX - (pair.alongX() ? 1.5 : 0), middle.y + 1.2, middle.z + sideZ - (pair.alongX() ? 0 : 1.5),
                middle.x, middle.y + 1.2, middle.z));
        fly(server);
        context.waitTicks(5);

        setArc(context, server, pair, ArcCycle.Phase.REST);
        server.runOnServer(minecraft -> expect(VoidDaedalus.level(minecraft).getBlockState(lead(pair)).getLightEmission() == 0, "Resting collars should be dark"));
        context.takeScreenshot("daedalus-arc-rest");

        setArc(context, server, pair, ArcCycle.Phase.CHARGE);
        context.waitTicks(30);
        context.takeScreenshot("daedalus-arc-charge");

        // What stands in the aisle and what stands in metal beside it
        double floor = middle.y;
        double besideX = pair.alongX() ? middle.x - 1.5 : middle.x + 2.0;
        double besideZ = pair.alongX() ? middle.z + 2.0 : middle.z - 1.5;
        double plainX = pair.alongX() ? middle.x + 1.5 : middle.x - 2.0;
        double plainZ = pair.alongX() ? middle.z - 2.0 : middle.z + 1.5;
        setArc(context, server, pair, ArcCycle.Phase.REST);
        witness(server, EntityTypes.PIG, middle.x + (pair.alongX() ? 1.5 : 0), floor, middle.z + (pair.alongX() ? 0 : 1.5), false);
        witness(server, VoidHeartEntities.LEGIONARY, middle.x - (pair.alongX() ? 1.5 : 0), floor, middle.z - (pair.alongX() ? 0 : 1.5), false);
        witness(server, EntityTypes.ZOMBIE, besideX, floor, besideZ, true);
        witness(server, EntityTypes.ZOMBIE, plainX, floor, plainZ, false);
        context.waitTicks(5);

        setArc(context, server, pair, ArcCycle.Phase.ARC);
        context.takeScreenshot("daedalus-arc");
        var legionary = server.computeOnServer(minecraft ->
        {
            var mobs = witnesses(minecraft, pair);
            expect(mobs.size() == 4, "All four witnesses should stand by the arc, found " + mobs.size());
            var automata = mobs.stream().filter(mob -> mob instanceof net.voxelindustry.voidheart.common.content.mob.Automaton).toList();
            expect(automata.size() == 1, "The Legionary should stand in the aisle among the witnesses");
            return automata.getFirst().getUUID();
        });
        server.runOnServer(minecraft ->
        {
            for (var mob : witnesses(minecraft, pair))
            {
                boolean metal = mob.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE);
                boolean inAisle = !(mob instanceof net.minecraft.world.entity.monster.zombie.Zombie);
                boolean struck = mob.getHealth() < mob.getMaxHealth();
                var name = net.minecraft.world.entity.EntityType.getKey(mob.getType()).getPath() + (metal ? " in iron" : "");
                if (inAisle || metal)
                {
                    expect(struck, "The arc should strike the " + name + " at " + mob.position());
                    expect(mob.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "The arc should slow the " + name);
                }
                else
                    expect(!struck, "The arc should pass the plain " + name + " beside the aisle, at " + mob.position());
                if (mob instanceof net.voxelindustry.voidheart.common.content.mob.Automaton automaton)
                    expect(automaton.isOverloaded(), "The arc should overload the Legionary");
            }
        });

        // Frozen mid arc, the camera swept close past it
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            double along = (step - 2.5) * 0.25;
            double px = middle.x + (pair.alongX() ? along : -3.2), pz = middle.z + (pair.alongX() ? -3.2 : along);
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(px, middle.y + 1.6, pz, middle.x, middle.y + 1.5, middle.z));
            context.waitTicks(2);
            context.takeScreenshot("daedalus-arc-sweep-" + step);
        }
        server.runCommand("tick unfreeze");

        context.waitTicks(ArcCycle.OVERLOAD_TICKS + 5);
        server.runOnServer(minecraft ->
        {
            var entity = VoidDaedalus.level(minecraft).getEntity(legionary);
            expect(entity instanceof net.voxelindustry.voidheart.common.content.mob.Automaton automaton && automaton.isAlive() && !automaton.isOverloaded(),
                    "The Legionary the arc struck should come back to itself once the charge runs out, found " + entity);
        });
        server.runCommand("kill @e[tag=" + ARC_WITNESS + "]");

        // A player caught in the aisle
        setArc(context, server, pair, ArcCycle.Phase.REST);
        server.runCommand("gamemode survival @a");
        server.runCommand("execute in voidheart:daedalus run tp @a " + middle.x + " " + floor + " " + middle.z);
        context.waitTicks(5);
        setArc(context, server, pair, ArcCycle.Phase.ARC);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() < player.getMaxHealth(), "The arc should strike a player standing in the aisle");
            expect(player.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "The arc should slow a player it strikes");
        });
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));
        setArc(context, server, pair, ArcCycle.Phase.REST);

        // A collar taken off either face leaves the pair dark
        var face = new BlockPos(pair.partnerX(), pair.y(), pair.partnerZ());
        server.runCommand("execute in voidheart:daedalus run tp @a " + (face.getX() + (pair.alongX() ? 0.5 : -1.5)) + " " + floor + " " + (face.getZ() + (pair.alongX() ? -1.5 : 0.5)));
        context.waitTicks(3);
        checkSilkTouch(server, face, VoidHeartBlocks.ARC_COLLAR);
        server.runCommand("execute as @a run voidheart daedalus hazard arc arc");
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(VoidDaedalus.level(minecraft).getBlockState(lead(pair)).getValue(ArcCollarBlock.PHASE) == ArcCycle.Phase.REST,
                "A pair missing a collar should stay dark"));
    }

    // ---------------------------------------------------------------------------------------------
    // An archive's rolling stacks
    // ---------------------------------------------------------------------------------------------

    private static final String STACK_WITNESS = "stack_witness";

    private static BlockPos lead(DaedalusStacks.Bay bay)
    {
        return new BlockPos(bay.leadX(), bay.leadY(), bay.leadZ());
    }

    private static RollingStacksTile stacksTile(MinecraftServer minecraft, DaedalusStacks.Bay bay)
    {
        return VoidDaedalus.level(minecraft).getBlockEntity(lead(bay)) instanceof RollingStacksTile stacks ? stacks : null;
    }

    /** Whether the slab of the bay this far across is full of carriage, or empty of anything, the whole length and height of it. */
    private static boolean slabIs(net.minecraft.world.level.Level level, DaedalusStacks.Bay bay, int across, boolean full)
    {
        for (int along = 0; along < bay.length(); along++)
        {
            for (int up = 0; up < DaedalusStacks.HEIGHT; up++)
            {
                var state = level.getBlockState(new BlockPos(bay.worldX(across, along), bay.y() + up, bay.worldZ(across, along)));
                boolean carriage = !state.isAir() && !state.is(net.minecraft.world.level.block.Blocks.MOVING_PISTON);
                if (carriage != full)
                    return false;
            }
        }
        return true;
    }

    /** Each slab across the bay as it stands: # carriage, . aisle, ~ moving, ? mixed. */
    private static String slabs(net.minecraft.world.level.Level level, DaedalusStacks.Bay bay)
    {
        var read = new StringBuilder();
        for (int across = 0; across < bay.width(); across++)
        {
            boolean full = slabIs(level, bay, across, true), empty = slabIs(level, bay, across, false);
            boolean moving = false;
            for (int along = 0; along < bay.length() && !moving; along++)
                moving = level.getBlockState(new BlockPos(bay.worldX(across, along), bay.y(), bay.worldZ(across, along))).is(net.minecraft.world.level.block.Blocks.MOVING_PISTON);
            read.append(full ? '#' : moving ? '~' : empty ? '.' : '?');
        }
        return read.toString();
    }

    /** Checks every slab across the bay is carriage or aisle, as the open aisle says. */
    private static void expectPacked(MinecraftServer minecraft, DaedalusStacks.Bay bay, int aisle, String when)
    {
        var level = VoidDaedalus.level(minecraft);
        for (int across = 0; across < bay.width(); across++)
        {
            boolean carriage = bay.carriageAt(across, aisle) >= 0;
            if (!slabIs(level, bay, across, carriage))
                throw new AssertionError(when + ": " + (carriage ? "a carriage" : "the open aisle") + " should stand " + across + " across the bay, which reads "
                                         + slabs(level, bay) + " for aisle " + aisle + ", " + stacksTile(minecraft, bay).describe(level));
        }
    }

    private static double alongOf(DaedalusStacks.Bay bay, net.minecraft.world.phys.Vec3 at)
    {
        return bay.alongX() ? at.x - bay.x() : at.z - bay.z();
    }

    /** A point in the middle of an aisle, this far along it. */
    private static net.minecraft.world.phys.Vec3 inAisle(DaedalusStacks.Bay bay, int aisle, double along)
    {
        double across = DaedalusStacks.Bay.aisleAcross(aisle) + DaedalusStacks.AISLE / 2.0;
        return bay.alongX() ? new net.minecraft.world.phys.Vec3(bay.x() + along, bay.y(), bay.z() + across)
                            : new net.minecraft.world.phys.Vec3(bay.x() + across, bay.y(), bay.z() + along);
    }

    /** Warns the bay and waits out its roll, returning the aisle it opened. */
    private static int roll(ClientGameTestContext context, TestServerContext server, DaedalusStacks.Bay bay, String screenshots)
    {
        int from = server.computeOnServer(minecraft -> stacksTile(minecraft, bay).aisle());
        int seen = context.computeOnClient(minecraft -> ((RollingStacksTile) minecraft.level.getBlockEntity(lead(bay))).stepsSeen());
        server.runCommand("execute as @a run voidheart daedalus hazard stacks roll");
        if (screenshots != null)
        {
            context.waitTicks(StackCycle.WARN_TICKS / 2);
            context.takeScreenshot(screenshots + "-warn");
            waitFor(context, server, StackCycle.WARN_TICKS + StackCycle.ROLL_TICKS, () -> "The stacks should start rolling, but are "
                    + server.computeOnServer(minecraft -> stacksTile(minecraft, bay).describe(VoidDaedalus.level(minecraft))),
                    minecraft -> stacksTile(minecraft, bay).aisle() != from || stacksTile(minecraft, bay).describe(VoidDaedalus.level(minecraft)).contains("after 1"));
            // Caught moving if the client keeps pace; a client running behind may roll a block between two looks
            for (int tick = 0; tick < StackCycle.ROLL_TICKS && !context.computeOnClient(minecraft -> moving(minecraft.level, bay)); tick++)
                context.waitTick();
            context.takeScreenshot(screenshots + "-roll");
        }
        waitFor(context, server, StackCycle.WARN_TICKS + StackCycle.ROLL_TICKS + 40, () -> "The stacks should roll from aisle " + from,
                minecraft -> stacksTile(minecraft, bay).aisle() != from && !stacksTile(minecraft, bay).isRolling());
        // The client rolls the blocks itself, so it draws them moving
        waitForClient(context, 20, "The client should roll each block of the roll itself",
                minecraft -> ((RollingStacksTile) minecraft.level.getBlockEntity(lead(bay))).stepsSeen() == seen + DaedalusStacks.AISLE);
        context.waitTicks(5);
        return server.computeOnServer(minecraft -> stacksTile(minecraft, bay).aisle());
    }

    private static boolean moving(net.minecraft.world.level.Level level, DaedalusStacks.Bay bay)
    {
        for (int along = 0; along < bay.length(); along += 3)
        {
            for (int across = 0; across < bay.width(); across++)
            {
                if (level.getBlockEntity(new BlockPos(bay.worldX(across, along), bay.y() + 1, bay.worldZ(across, along))) instanceof net.minecraft.world.level.block.piston.PistonMovingBlockEntity)
                    return true;
            }
        }
        return false;
    }

    private static void checkStacks(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus visit archive");
        context.waitTicks(ARRIVAL_TICKS);
        server.runCommand("execute as @a run voidheart daedalus hazard stacks");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var bay = server.computeOnServer(minecraft -> VoidDaedalus.nearestStacks(player(minecraft)));
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The bay's lead rail should be loaded", minecraft -> stacksTile(minecraft, bay) != null && stacksTile(minecraft, bay).hasBay());
        waitForClient(context, CHUNK_TIMEOUT_TICKS, "The client should know the bay's shape",
                minecraft -> minecraft.level.getBlockEntity(lead(bay)) instanceof RollingStacksTile stacks && stacks.hasBay());
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,distance=..64]");
        server.runCommand("execute as @a run voidheart daedalus hazard stacks");
        context.waitTicks(10);
        // A roll of its own clock the visit came upon runs out first, its last blocks set down
        waitFor(context, server, 2 * StackCycle.WARN_TICKS + StackCycle.ROLL_TICKS + 40, () -> "The stacks should come to rest, but are "
                + server.computeOnServer(minecraft -> stacksTile(minecraft, bay).describe(VoidDaedalus.level(minecraft))),
                minecraft -> !stacksTile(minecraft, bay).isRolling() && slabs(VoidDaedalus.level(minecraft), bay).indexOf('~') < 0);

        // As generated: rails under it, panelled ends, carriages packed round the one aisle
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var rail = level.getBlockState(lead(bay));
            expect(rail.is(VoidHeartBlocks.STACK_RAIL) && rail.getValue(StackRailBlock.LEAD), "The bay's lowest corner should hold its lead rail, found " + rail);
            expect(level.getBlockState(lead(bay).relative(bay.alongX() ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.EAST)).is(VoidHeartBlocks.STACK_RAIL),
                    "Rails should run across the bay");
            var end = level.getBlockState(new BlockPos(bay.x(), bay.y() + 1, bay.z()));
            expect(end.is(VoidHeartBlocks.STACK_END) && end.getValue(StackEndBlock.PART) != StackEndBlock.Part.PLAIN, "The first carriage's end should show its wheel, found " + end);
            expectPacked(minecraft, bay, stacksTile(minecraft, bay).aisle(), "As generated");
        });
        context.takeScreenshot("daedalus-stacks-aisle");

        // A zombie down the aisle is crushed as it closes, and pushed out at the far end
        int first = server.computeOnServer(minecraft -> stacksTile(minecraft, bay).aisle());
        var zombieAt = inAisle(bay, first, bay.length() - 3.5);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.snapTo(zombieAt.x, zombieAt.y, zombieAt.z, 0, 0);
            zombie.setPersistenceRequired();
            zombie.addTag(STACK_WITNESS);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            level.addFreshEntity(zombie);
        });
        context.waitTicks(5);
        int second = roll(context, server, bay, "daedalus-stacks");
        expect(Math.abs(second - first) <= StackCycle.MAX_ROLL && second != first, "The next aisle should open near the last, " + first + " then " + second);
        server.runOnServer(minecraft ->
        {
            expectPacked(minecraft, bay, second, "Rolled");
            var zombies = VoidDaedalus.level(minecraft).getEntitiesOfClass(Mob.class, new AABB(lead(bay)).inflate(40), mob -> mob.entityTags().contains(STACK_WITNESS));
            expect(zombies.size() == 1, "The zombie should still be about, found " + zombies.size());
            var zombie = zombies.getFirst();
            expect(zombie.getHealth() < zombie.getMaxHealth(), "The closing aisle should crush the zombie");
            expect(alongOf(bay, zombie.position()) > bay.length(), "The zombie should be pushed out past the far end, it is " + alongOf(bay, zombie.position()) + " along a bay "
                                                                    + bay.length() + " long");
        });
        context.takeScreenshot("daedalus-stacks-shut");
        server.runCommand("kill @e[tag=" + STACK_WITNESS + "]");

        // A player caught in the open aisle
        server.runCommand("gamemode survival @a");
        var caught = inAisle(bay, second, 3.5);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(caught.x, caught.y, caught.z, caught.x + (bay.alongX() ? 5 : 0), caught.y + 1.6, caught.z + (bay.alongX() ? 0 : 5)));
        context.waitTicks(5);
        int third = roll(context, server, bay, "daedalus-stacks-caught");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() < player.getMaxHealth(), "The closing aisle should crush a player in it");
            expect(alongOf(bay, player.position()) < 0, "The player should be pushed out at the near end, " + alongOf(bay, player.position()) + " along");
        });
        waitForClient(context, 20, "The player's client should be pushed out with them", minecraft -> alongOf(bay, minecraft.player.position()) < 0);
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));

        // A block wedged in the open aisle jams it
        var wedge = inAisle(bay, third, bay.length() / 2.0);
        var wedgePos = BlockPos.containing(wedge.x, wedge.y, wedge.z);
        server.runOnServer(minecraft -> VoidDaedalus.level(minecraft).setBlockAndUpdate(wedgePos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
        server.runCommand("execute as @a run voidheart daedalus hazard stacks roll");
        context.waitTicks(StackCycle.WARN_TICKS + StackCycle.ROLL_TICKS + 20);
        server.runOnServer(minecraft ->
        {
            expect(stacksTile(minecraft, bay).aisle() == third, "A wedged aisle should stay open");
            expect(VoidDaedalus.level(minecraft).getBlockState(wedgePos).is(net.minecraft.world.level.block.Blocks.STONE), "The wedge should hold");
            var level = VoidDaedalus.level(minecraft);
            for (int across = 0; across < bay.width(); across++)
            {
                if (bay.carriageAt(across, third) >= 0)
                    expect(slabIs(level, bay, across, true), "A jammed bay should not move, " + across + " across");
            }
            level.setBlockAndUpdate(wedgePos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });

        // An end panel only comes away whole under silk touch: the first carriage's, which never rolls
        var endPos = new BlockPos(bay.x(), bay.y(), bay.z());
        server.runCommand("execute in voidheart:daedalus run tp @a " + (endPos.getX() + (bay.alongX() ? -1.5 : 0.5)) + " " + bay.y() + " " + (endPos.getZ() + (bay.alongX() ? 0.5 : -1.5)));
        context.waitTicks(3);
        checkSilkTouch(server, endPos, VoidHeartBlocks.STACK_END);
    }

    // ---------------------------------------------------------------------------------------------
    // A stairwell's swinging flight
    // ---------------------------------------------------------------------------------------------

    private static final String FLIGHT_WITNESS = "flight_witness";

    private static BlockPos turntable(DaedalusFlights.Flight flight)
    {
        return new BlockPos(flight.leadX(), flight.turntableY(), flight.leadZ());
    }

    private static SwingingFlightTile flightTile(MinecraftServer minecraft, DaedalusFlights.Flight flight)
    {
        return VoidDaedalus.flightTile(VoidDaedalus.level(minecraft), flight);
    }

    private static SwingingFlightTile clientFlight(net.minecraft.client.Minecraft minecraft, DaedalusFlights.Flight flight)
    {
        return minecraft.level.getBlockEntity(turntable(flight)) instanceof SwingingFlightTile tile && tile.hasFlight() ? tile : null;
    }

    /** The block of its walk this far along and across, laid this way. */
    private static BlockPos walk(DaedalusFlights.Flight flight, int way, int along, int across)
    {
        return new BlockPos(flight.x(way, along, across), flight.heightAt(along), flight.z(way, along, across));
    }

    /** Where something stands in the middle of its walk this far along, laid this way. */
    private static net.minecraft.world.phys.Vec3 onFlight(DaedalusFlights.Flight flight, int way, int along)
    {
        return new net.minecraft.world.phys.Vec3((flight.x(way, along, 0) + flight.x(way, along, 1)) / 2.0 + 0.5, flight.heightAt(along) + 1,
                (flight.z(way, along, 0) + flight.z(way, along, 1)) / 2.0 + 0.5);
    }

    /**
     * Checks the flight lies this way and only this way: its walk laid end to end, each stair climbing away from its low end, the rails open at both of
     * its ends, and its other way empty over the whole height of the flight, but where both cross the turntable, and railed at both ends.
     */
    private static void expectLying(net.minecraft.world.level.Level level, DaedalusFlights.Flight flight, int way, String when)
    {
        int other = flight.other(way);
        for (int along = 0; along < flight.size(); along++)
        {
            for (int across = 0; across < DaedalusFlights.WIDTH; across++)
            {
                var pos = walk(flight, way, along, across);
                var state = level.getBlockState(pos);
                expect(!state.isAir(), when + ": the flight should lie way " + way + " with a block at " + pos);
                if (flight.isStair(along))
                {
                    expect(state.getBlock() instanceof net.minecraft.world.level.block.StairBlock, when + ": a stair should lie at " + pos + ", found " + state);
                    var facing = state.getValue(net.minecraft.world.level.block.StairBlock.FACING);
                    int dx = flight.x(way, along + 1, across) - flight.x(way, along, across);
                    int dz = flight.z(way, along + 1, across) - flight.z(way, along, across);
                    expect(facing.getStepX() == dx && facing.getStepZ() == dz, when + ": the stair at " + pos + " should climb away from the low end, it faces " + facing);
                }
                int x = flight.x(other, along, across);
                int z = flight.z(other, along, across);
                if (flight.isHub(x, z))
                    continue;
                for (int y = flight.floorY(); y <= flight.highY(); y++)
                {
                    var there = level.getBlockState(new BlockPos(x, y, z));
                    expect(there.isAir(), when + ": the flight's other way should be empty, found " + there + " at " + x + " " + y + " " + z);
                }
            }
        }
        for (int end = 0; end < 2; end++)
        {
            boolean high = end == 1;
            int along = high ? flight.size() : -1;
            for (int across = 0; across < DaedalusFlights.WIDTH; across++)
            {
                var open = new BlockPos(flight.x(way, along, across), flight.landingY(high) + 1, flight.z(way, along, across));
                expect(level.getBlockState(open).isAir(), when + ": the rail should be open where the flight reaches the walkway at " + open + ", found " + level.getBlockState(open));
                var shut = new BlockPos(flight.x(other, along, across), flight.landingY(high) + 1, flight.z(other, along, across));
                expect(level.getBlockState(shut).getBlock() instanceof net.minecraft.world.level.block.WallBlock,
                        when + ": the rail should be shut where the flight's other way reaches the walkway at " + shut + ", found " + level.getBlockState(shut));
            }
        }
    }

    /** Hovering in the well over the flight's high deck, looking straight down on it, so which way it turns shows. North is up the screen. */
    private static void overlook(ClientGameTestContext context, TestServerContext server, DaedalusFlights.Flight flight)
    {
        server.runCommand(String.format(java.util.Locale.ROOT, "execute in voidheart:daedalus run tp @a %.5f %d %.5f 180 90", flight.centreX(), flight.highY() + 2, flight.centreZ()));
        fly(server);
        context.waitTicks(5);
    }

    /** Hovering over the walkway the flight's low end lands on, at a corner of the well, looking across at it. */
    private static void beside(ClientGameTestContext context, TestServerContext server, DaedalusFlights.Flight flight)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(flight.wellX() - 2.5, flight.floorY() + 4, flight.wellZ() - 2.5,
                flight.centreX(), flight.floorY() + 3, flight.centreZ()));
        fly(server);
        context.waitTicks(5);
    }

    private static void clearAroundFlight(TestServerContext server)
    {
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,tag=!" + FLIGHT_WITNESS + ",distance=..64]");
    }

    /**
     * Warns the flight and waits out its swing onto its other way, taking screenshots through it under this name if given.
     *
     * @param standing what stood on it, checked to have fallen once it was taken up
     */
    private static void swing(ClientGameTestContext context, TestServerContext server, DaedalusFlights.Flight flight, String screenshots,
                              java.util.function.Predicate<MinecraftServer> standing, String what)
    {
        int from = server.computeOnServer(minecraft -> flightTile(minecraft, flight).way());
        int swings = server.computeOnServer(minecraft -> flightTile(minecraft, flight).swings());
        clearAroundFlight(server);
        server.runCommand("execute as @a run voidheart daedalus hazard flight swing");
        if (screenshots != null)
        {
            context.waitTicks(FlightCycle.WARN_TICKS / 2);
            context.takeScreenshot(screenshots + "-warn");
        }
        waitFor(context, server, FlightCycle.WARN_TICKS + 20, () -> "The flight should be taken up to swing, but is "
                + server.computeOnServer(minecraft -> flightTile(minecraft, flight).describe(VoidDaedalus.level(minecraft))),
                minecraft -> flightTile(minecraft, flight).swings() > swings);
        server.runOnServer(minecraft ->
        {
            var tile = flightTile(minecraft, flight);
            var level = VoidDaedalus.level(minecraft);
            expect(tile.isSwinging() && tile.swingFrom() == from && tile.swingTo() == flight.other(from), "The flight should swing from way " + from + ", " + tile.describe(level));
            expect(!tile.pieces().isEmpty(), "The swinging flight should carry its blocks");
            for (int along = 0; along < flight.size(); along++)
            {
                for (int across = 0; across < DaedalusFlights.WIDTH; across++)
                {
                    var pos = walk(flight, from, along, across);
                    if (!flight.isPivot(pos.getX(), pos.getY(), pos.getZ()))
                        expect(level.getBlockState(pos).isAir(), "The swinging flight should be taken up from under whoever stood on it, found " + level.getBlockState(pos) + " at " + pos);
                }
            }
        });
        if (standing != null)
            waitFor(context, server, FlightCycle.SWING_TICKS / 2, what + " should fall when the flight is taken up from under it", standing);
        if (screenshots != null)
        {
            waitForClient(context, 20, "The client should draw the flight swinging", minecraft -> clientFlight(minecraft, flight) != null && clientFlight(minecraft, flight).isSwinging());
            waitForClient(context, FlightCycle.SWING_TICKS, "A quarter of the swing should pass on the client",
                    minecraft -> clientFlight(minecraft, flight).swingProgress(minecraft.level.getGameTime(), 0) >= 0.25F);
            context.takeScreenshot(screenshots + "-swing-quarter");
            waitForClient(context, FlightCycle.SWING_TICKS, "Half the swing should pass on the client",
                    minecraft -> clientFlight(minecraft, flight).swingProgress(minecraft.level.getGameTime(), 0) >= 0.5F);
            context.takeScreenshot(screenshots + "-swing-half");
        }
        waitFor(context, server, FlightCycle.SWING_TICKS + 40, () -> "The flight should land on way " + flight.other(from) + ", but is "
                + server.computeOnServer(minecraft -> flightTile(minecraft, flight).describe(VoidDaedalus.level(minecraft))),
                minecraft -> !flightTile(minecraft, flight).isSwinging() && flightTile(minecraft, flight).way() == flight.other(from));
        // The client is sent the blocks set down
        var landed = walk(flight, flight.other(from), flight.deck(), 0);
        waitForClient(context, 20, "The client should see the flight set down on its other way",
                minecraft -> !minecraft.level.getBlockState(landed).isAir() && !clientFlight(minecraft, flight).isSwinging());
        context.waitTicks(3);
    }

    private static void checkFlights(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus visit stairwell");
        context.waitTicks(ARRIVAL_TICKS);
        server.runCommand("execute as @a run voidheart daedalus hazard flight");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var flight = server.computeOnServer(minecraft -> VoidDaedalus.nearestFlight(player(minecraft)));
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The flight's turntable should be loaded", minecraft -> flightTile(minecraft, flight) != null);
        waitForClient(context, CHUNK_TIMEOUT_TICKS, "The client should know the flight's shape", minecraft -> clientFlight(minecraft, flight) != null);
        clearAroundFlight(server);
        // It may have been swinging on its own clock as the player came
        waitFor(context, server, FlightCycle.SWING_TICKS + 20, "The flight should come to rest", minecraft -> !flightTile(minecraft, flight).isSwinging());
        server.runCommand("execute as @a run voidheart daedalus hazard flight");
        context.waitTicks(10);

        // As generated: its turntable on its column, the flight lying one of its two ways
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var tile = flightTile(minecraft, flight);
            for (int dz = 0; dz < 2; dz++)
            {
                for (int dx = 0; dx < 2; dx++)
                {
                    var quarter = level.getBlockState(turntable(flight).offset(dx, 0, dz));
                    expect(quarter.is(VoidHeartBlocks.FLIGHT_TURNTABLE) && quarter.getValue(FlightTurntableBlock.LEAD) == (dx == 0 && dz == 0),
                            "The turntable should stand at " + turntable(flight).offset(dx, 0, dz) + ", found " + quarter);
                }
            }
            expect(!level.getBlockState(turntable(flight).below()).isAir(), "The turntable should stand on its column");
            expect(flight.isWay(tile.way()), "The flight should lie one of its ways, " + tile.describe(level));
            expect(tile.swings() > 0 || tile.way() == flight.initial(), "An unswung flight should lie its initial way, " + tile.describe(level));
            expectLying(level, flight, tile.way(), "As generated");
        });
        context.takeScreenshot("daedalus-flight-landing");
        // Lit for review: the Daedalus is too dark to make out a turn in
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        overlook(context, server, flight);
        context.takeScreenshot("daedalus-flight-rest");

        // A zombie on its low deck falls when it is taken up, and it lands on its other way
        int first = server.computeOnServer(minecraft -> flightTile(minecraft, flight).way());
        var zombieAt = onFlight(flight, first, flight.deck() / 2);
        var zombieId = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.snapTo(zombieAt.x, zombieAt.y, zombieAt.z, 0, 0);
            zombie.setPersistenceRequired();
            zombie.addTag(FLIGHT_WITNESS);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            level.addFreshEntity(zombie);
            return zombie.getUUID();
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var zombie = VoidDaedalus.level(minecraft).getEntity(zombieId);
            expect(zombie != null && zombie.isAlive() && zombie.getY() >= flight.floorY(), "The zombie should stand on the flight before it swings, found " + zombie);
        });
        // The same zombie, seen below the walkways while it lives or lies dying
        swing(context, server, flight, "daedalus-flight", minecraft ->
        {
            var zombie = VoidDaedalus.level(minecraft).getEntity(zombieId);
            return zombie != null && zombie.getY() < flight.floorY() - 1;
        }, "The zombie");
        int second = flight.other(first);
        server.runOnServer(minecraft -> expectLying(VoidDaedalus.level(minecraft), flight, second, "Swung"));
        context.takeScreenshot("daedalus-flight-landed");
        server.runCommand("kill @e[tag=" + FLIGHT_WITNESS + "]");

        // A player on its high deck falls too, and it swings back onto its first way
        var standAt = onFlight(flight, second, flight.size() - 2);
        // Looking down it toward its low end
        server.runCommand(String.format(java.util.Locale.ROOT, "execute in voidheart:daedalus run tp @a %.5f %d %.5f %.1f 30", standAt.x, (int) standAt.y, standAt.z,
                net.voxelindustry.voidheart.common.world.daedalus.Compass.yaw(second)));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> player(minecraft).onGround()), "The player should stand on the flight's high deck before it swings");
        swing(context, server, flight, null, minecraft -> player(minecraft).getY() < flight.highY() - 1, "The player");
        waitForClient(context, 20, "The player's client should fall with them", minecraft -> minecraft.player.getY() < flight.highY() - 1);
        server.runOnServer(minecraft -> expectLying(VoidDaedalus.level(minecraft), flight, first, "Swung back"));

        // A block wedged where it would land jams it
        var wedge = walk(flight, second, 1, 0);
        server.runOnServer(minecraft -> VoidDaedalus.level(minecraft).setBlockAndUpdate(wedge, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
        overlook(context, server, flight);
        clearAroundFlight(server);
        server.runCommand("execute as @a run voidheart daedalus hazard flight swing");
        context.waitTicks(FlightCycle.WARN_TICKS + FlightCycle.SWING_TICKS + 20);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var tile = flightTile(minecraft, flight);
            expect(!tile.isSwinging() && tile.way() == first, "A wedged flight should stay where it lies, " + tile.describe(level));
            expect(level.getBlockState(wedge).is(net.minecraft.world.level.block.Blocks.STONE), "The wedge should hold");
            level.setBlockAndUpdate(wedge, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            expectLying(level, flight, first, "Jammed");
        });

        // Seen from beside it, swinging the other way round, with a torch on its low deck that it carries along and never drops
        var torch = walk(flight, first, 0, 0).above();
        server.runOnServer(minecraft -> VoidDaedalus.level(minecraft).setBlockAndUpdate(torch, net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState()));
        beside(context, server, flight);
        context.takeScreenshot("daedalus-flight-side");
        swing(context, server, flight, "daedalus-flight-side", null, null);
        context.takeScreenshot("daedalus-flight-side-landed");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expectLying(level, flight, second, "Swung from beside");
            var carried = walk(flight, second, 0, 0).above();
            expect(level.getBlockState(carried).is(net.minecraft.world.level.block.Blocks.TORCH), "The torch on the low deck should be carried to " + carried + ", found "
                                                                                              + level.getBlockState(carried));
            var dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(flight.centreX(), flight.floorY(), flight.centreZ(), flight.centreX(), flight.highY(), flight.centreZ()).inflate(16));
            expect(dropped.isEmpty(), "A swing should drop nothing it carries, dropped " + dropped);
            level.setBlockAndUpdate(carried, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });
        server.runCommand("effect clear @a minecraft:night_vision");
    }

    // ---------------------------------------------------------------------------------------------
    // A writhing's living walls
    // ---------------------------------------------------------------------------------------------

    private static final String WALL_WITNESS = "wall_witness";

    private static Mob wallWitness(MinecraftServer minecraft, net.minecraft.world.entity.EntityType<?> type)
    {
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(Mob.class, player(minecraft).getBoundingBox().inflate(24),
                mob -> mob.entityTags().contains(WALL_WITNESS) && mob.getType() == type);
        return found.isEmpty() ? null : found.getFirst();
    }

    private static WrithingGrip.Stage stageOf(net.minecraft.world.entity.Entity entity)
    {
        var grip = entity == null ? null : entity.getAttached(WrithingWalls.GRIP);
        return grip == null ? WrithingGrip.Stage.FREE : grip.stage();
    }

    /** A witness standing against the wall, touching it, kept from walking off but thinking as usual. */
    private static void wallWitness(TestServerContext server, net.minecraft.world.entity.EntityType<? extends Mob> type, VoidDaedalus.LivingWall spot, int across)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var mob = type.create(level, EntitySpawnReason.COMMAND);
            var side = spot.face().getClockWise();
            var at = spot.touching(mob.getBbWidth()).add(side.getStepX() * across, 0, side.getStepZ() * across);
            mob.snapTo(at.x, at.y, at.z, spot.face().getOpposite().toYRot(), 0);
            mob.setPersistenceRequired();
            mob.addTag(WALL_WITNESS);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            if (mob.getType() == VoidHeartEntities.WRAITH)
                mob.setNoAi(true);
            level.addFreshEntity(mob);
        });
    }

    private static double gapOf(net.minecraft.world.entity.Entity entity, VoidDaedalus.LivingWall spot)
    {
        var box = entity.getBoundingBox();
        var contact = new WrithingGrip.Contact(spot.wall().getX(), spot.wall().getY(), spot.wall().getZ(), -spot.face().getStepX(), -spot.face().getStepZ());
        return contact.gap(box.minX, box.minZ, box.maxX, box.maxZ);
    }

    /** Stands the player against the wall, facing it, as it lets them be. */
    private static void againstWall(ClientGameTestContext context, TestServerContext server, VoidDaedalus.LivingWall spot)
    {
        var at = spot.touching(0.6);
        server.runCommand(String.format(java.util.Locale.ROOT, "execute in voidheart:daedalus run tp @a %.5f %d %.5f %.1f 0", at.x, spot.wall().getY(), at.z,
                spot.face().getOpposite().toYRot()));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        context.waitTicks(2);
    }

    /** Blows the server has counted on the wall holding the player, all of them once it has torn them free. */
    private static int struck(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        if (stageOf(player) == WrithingGrip.Stage.SPAT)
            return WrithingGrip.STRIKES;
        var hold = player.getAttached(WrithingWalls.HOLD);
        return hold == null ? 0 : hold.strikes();
    }

    /**
     * Strikes the wall with a real click until the server has counted the given blow. The client and server can each run several ticks in a burst,
     * so a click is sometimes lost to the wall's strike spacing or lands before the crosshair settles; such a click is made again, and the failure
     * says where the crosshair stood.
     */
    private static void strikeWall(ClientGameTestContext context, TestServerContext server, int blow)
    {
        for (int attempt = 0; attempt < 3; attempt++)
        {
            context.waitTicks(WrithingGrip.STRIKE_SPACING + 2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            for (int wait = 0; wait < 12; wait++)
            {
                if (server.computeOnServer(minecraft -> struck(minecraft) >= blow))
                    return;
                context.waitTicks(1);
            }
        }
        String aim = context.computeOnClient(minecraft -> minecraft.hitResult instanceof BlockHitResult hit ? hit.getBlockPos() + " " + hit.getDirection()
                                                         : String.valueOf(minecraft.hitResult == null ? null : minecraft.hitResult.getType()));
        throw new AssertionError("Blow " + blow + " should " + (blow < WrithingGrip.STRIKES ? "loosen the wall" : "tear the player free") + ", but the server counts "
                                 + server.computeOnServer(DaedalusHazardsClientTest::struck) + " with the player " + server.computeOnServer(minecraft -> stageOf(player(minecraft)))
                                 + " and the crosshair on " + aim);
    }

    private static void checkWrithing(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus visit writhing");
        context.waitTicks(ARRIVAL_TICKS);
        server.runCommand("execute as @a run voidheart daedalus hazard wall");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,distance=..64]");
        var spot = server.computeOnServer(minecraft -> VoidDaedalus.nearestLivingWall(player(minecraft)));
        if (spot == null)
            throw new AssertionError("The review command should have stood the player before a living wall");
        var side = spot.face().getClockWise();
        var face = spot.face();
        double wallX = spot.wall().getX() + 0.5, wallZ = spot.wall().getZ() + 0.5, floor = spot.wall().getY();

        // A zombie against the wall is rippled toward, then swallowed; a wraith beside it slips the wall
        wallWitness(server, EntityTypes.ZOMBIE, spot, 0);
        wallWitness(server, VoidHeartEntities.WRAITH, spot, -1);
        double eyeX = wallX + face.getStepX() * 3.2 + side.getStepX() * 1.8, eyeZ = wallZ + face.getStepZ() * 3.2 + side.getStepZ() * 1.8;
        var zombieAt = spot.touching(0.6);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(eyeX, floor + 0.2, eyeZ, zombieAt.x, floor + 1, zombieAt.z));
        fly(server);

        waitFor(context, server, WrithingGrip.RIPPLE_AFTER + 20, "The wall should ripple toward the zombie against it",
                minecraft -> stageOf(wallWitness(minecraft, EntityTypes.ZOMBIE)) == WrithingGrip.Stage.RIPPLING);
        long contactFrom = server.computeOnServer(minecraft -> wallWitness(minecraft, EntityTypes.ZOMBIE).getAttached(WrithingWalls.GRIP).since());
        int zombieId = server.computeOnServer(minecraft -> wallWitness(minecraft, EntityTypes.ZOMBIE).getId());
        waitFor(context, server, WrithingGrip.SWALLOW_AFTER, "The ripple should rise", minecraft -> VoidDaedalus.level(minecraft).getGameTime() >= contactFrom + 30);
        server.runCommand("tick freeze");
        waitForClient(context, 60, "The client should see the ripple", minecraft -> stageOf(minecraft.level.getEntity(zombieId)) == WrithingGrip.Stage.RIPPLING
                                                                                   && minecraft.level.getGameTime() >= contactFrom + 29);
        context.waitTicks(3);
        context.takeScreenshot("daedalus-wall-ripple");
        server.runCommand("tick unfreeze");

        waitFor(context, server, WrithingGrip.SWALLOW_AFTER, "The wall should swallow the zombie about two seconds after it came against it",
                minecraft -> stageOf(wallWitness(minecraft, EntityTypes.ZOMBIE)) == WrithingGrip.Stage.SWALLOWED);
        server.runOnServer(minecraft ->
        {
            var zombie = wallWitness(minecraft, EntityTypes.ZOMBIE);
            long took = zombie.getAttached(WrithingWalls.GRIP).since() - contactFrom;
            expect(took >= WrithingGrip.SWALLOW_AFTER - 1 && took <= WrithingGrip.SWALLOW_AFTER + 2, "The zombie should be swallowed " + WrithingGrip.SWALLOW_AFTER
                                                                                                     + " ticks after coming against the wall, not " + took);
            // Pushed and knocked, it goes nowhere
            zombie.setDeltaMovement(face.getStepX() * 0.6, 0.3, face.getStepZ() * 0.6);
            zombie.knockback(1, -face.getStepX(), -face.getStepZ(), VoidDaedalus.level(minecraft).damageSources().generic(), 1, false);
        });
        var heldAt = server.computeOnServer(minecraft -> wallWitness(minecraft, EntityTypes.ZOMBIE).position());
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var zombie = wallWitness(minecraft, EntityTypes.ZOMBIE);
            expect(zombie.position().distanceTo(heldAt) < 1.0E-3, "A swallowed zombie should stay where the wall holds it, not drift to " + zombie.position());
            // Only a wraith still there and against the wall has slipped it
            var wraith = wallWitness(minecraft, VoidHeartEntities.WRAITH);
            expect(wraith != null && wraith.isAlive(), "The wraith should still stand against the wall");
            expect(gapOf(wraith, spot) <= WrithingGrip.LOOSE, "The wraith should touch the wall, " + gapOf(wraith, spot) + " from it");
            expect(stageOf(wraith) == WrithingGrip.Stage.FREE, "A wraith should slip the wall");
        });
        waitForClient(context, 20, "The client should see the zombie swallowed", minecraft -> stageOf(minecraft.level.getEntity(zombieId)) == WrithingGrip.Stage.SWALLOWED);
        context.waitTicks(WrithingGrip.FOLD_TICKS + 3);
        context.takeScreenshot("daedalus-wall-fold");
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(zombieAt.x + face.getStepX() * 1.3 + side.getStepX() * 2.6, floor + 0.3,
                zombieAt.z + face.getStepZ() * 1.3 + side.getStepZ() * 2.6, zombieAt.x, floor + 1, zombieAt.z));
        fly(server);
        context.waitTicks(3);
        context.takeScreenshot("daedalus-wall-fold-side");

        // Frozen while it holds, the camera swept close past the fold
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            double along = 1.2 + step * 0.25;
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(zombieAt.x + face.getStepX() * 2 + side.getStepX() * along, floor + 0.4,
                    zombieAt.z + face.getStepZ() * 2 + side.getStepZ() * along, zombieAt.x, floor + 1, zombieAt.z));
            context.waitTicks(2);
            context.takeScreenshot("daedalus-wall-sweep-" + step);
        }
        server.runCommand("tick unfreeze");

        waitFor(context, server, WrithingGrip.MOB_HOLD + 20, "The wall should spit the zombie out",
                minecraft -> stageOf(wallWitness(minecraft, EntityTypes.ZOMBIE)) == WrithingGrip.Stage.SPAT);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var zombie = wallWitness(minecraft, EntityTypes.ZOMBIE);
            expect(gapOf(zombie, spot) > 0.2, "The spat out zombie should be pushed off the wall, not " + gapOf(zombie, spot) + " from it");
            expect(zombie.getHealth() == zombie.getMaxHealth(), "The wall should hold a mob without hurting it");
        });
        server.runCommand("kill @e[tag=" + WALL_WITNESS + "]");
        // The district's wave stands up out of sight while the player is held, and a Wraith Beast has killed them mid-blow; peaceful keeps it away
        server.runCommand("difficulty peaceful");

        // A player brushing the wall is rippled toward and let be
        server.runCommand("gamemode survival @a");
        againstWall(context, server, spot);
        context.waitTicks(WrithingGrip.RIPPLE_AFTER + 10);
        waitForClient(context, 20, "The client should see the wall ripple toward its player", minecraft -> stageOf(minecraft.player) == WrithingGrip.Stage.RIPPLING);
        server.runCommand(String.format(java.util.Locale.ROOT, "execute in voidheart:daedalus run tp @a %.5f %d %.5f", wallX + face.getStepX() * 2.5, (int) floor,
                wallZ + face.getStepZ() * 2.5));
        context.waitTicks(WrithingGrip.SWALLOW_AFTER);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(stageOf(player) != WrithingGrip.Stage.SWALLOWED, "Brushing past the wall should not be swallowed");
            expect(player.getHealth() == player.getMaxHealth(), "Brushing past the wall should not hurt");
        });

        // Staying against it is swallowed, held and hurt
        againstWall(context, server, spot);
        waitFor(context, server, WrithingGrip.SWALLOW_AFTER + 20, "The wall should swallow a player who stays against it",
                minecraft -> stageOf(player(minecraft)) == WrithingGrip.Stage.SWALLOWED);
        waitForClient(context, 20, "The client should see its player swallowed", minecraft -> stageOf(minecraft.player) == WrithingGrip.Stage.SWALLOWED);
        var held = context.computeOnClient(minecraft -> minecraft.player.position());
        var input = context.getInput();
        input.holdKeyFor(options -> options.keyDown, 10);
        input.holdKeyFor(options -> options.keyJump, 5);
        expectClient(context, "A swallowed player should go nowhere", minecraft -> minecraft.player.position().distanceTo(held) < 0.01);
        context.waitTicks(WrithingGrip.FOLD_TICKS);
        context.takeScreenshot("daedalus-wall-held");
        context.runOnClient(minecraft -> minecraft.player.setYRot(minecraft.player.getYRot() + 75));
        context.waitTicks(2);
        context.takeScreenshot("daedalus-wall-held-along");
        context.runOnClient(minecraft ->
        {
            minecraft.player.setYRot(face.toYRot());
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        context.waitTicks(3);
        context.takeScreenshot("daedalus-wall-held-player");
        context.runOnClient(minecraft ->
        {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.player.setYRot(face.getOpposite().toYRot());
            minecraft.player.setXRot(0);
        });
        waitFor(context, server, WrithingGrip.HURT_EVERY * 2, "A swallowed player should be hurt", minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());

        // Blows on the wall loosen it, and enough tear the player free
        for (int blow = 1; blow < WrithingGrip.STRIKES; blow++)
            strikeWall(context, server, blow);
        int loosened = WrithingGrip.STRIKES - 1;
        waitForClient(context, 10, "The client should see the wall loosened", minecraft -> minecraft.player.getAttached(WrithingWalls.GRIP).strikes() == loosened);
        context.takeScreenshot("daedalus-wall-loosened");
        strikeWall(context, server, WrithingGrip.STRIKES);
        server.runOnServer(minecraft -> expect(VoidDaedalus.level(minecraft).getBlockState(spot.wall().above()).is(VoidHeartTags.ENGULFING),
                "Striking the wall should not mine it"));
        waitForClient(context, 20, "The player should be spat off the wall", minecraft -> minecraft.player.position().distanceTo(held) > 0.3);

        // Spat out, they slip the wall a while, then it takes them again
        againstWall(context, server, spot);
        context.waitTicks(WrithingGrip.SPAT_TICKS - 15);
        server.runOnServer(minecraft -> expect(stageOf(player(minecraft)) == WrithingGrip.Stage.SPAT, "A player just spat out should slip the wall"));
        waitFor(context, server, WrithingGrip.SWALLOW_AFTER + 40, () -> "The wall should take the player again once they have slipped it a while, but they are "
                + server.computeOnServer(minecraft -> stageOf(player(minecraft)) + " " + gapOf(player(minecraft), spot) + " from the wall at " + player(minecraft).position()
                                                      + ", " + player(minecraft).getAttached(WrithingWalls.HOLD)),
                minecraft -> stageOf(player(minecraft)) == WrithingGrip.Stage.SWALLOWED);
        server.runCommand("execute as @a run voidheart daedalus hazard wall free");
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(stageOf(player(minecraft)) == WrithingGrip.Stage.SPAT, "The review command should free the player"));
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));

        // A creative player is let be
        server.runCommand("gamemode creative @a");
        context.waitTicks(WrithingGrip.SPAT_TICKS);
        againstWall(context, server, spot);
        context.waitTicks(WrithingGrip.SWALLOW_AFTER + 10);
        server.runOnServer(minecraft -> expect(stageOf(player(minecraft)) == WrithingGrip.Stage.FREE, "The wall should let a creative player be"));
        server.runCommand("difficulty normal");
    }
}
