package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.rime.Aurochs;
import net.voxelindustry.voidheart.common.content.rime.AurochsCharge;
import net.voxelindustry.voidheart.common.content.rime.AurochsCharge.Phase;
import net.voxelindustry.voidheart.common.content.rime.FrozenEffigyBlock;
import net.voxelindustry.voidheart.common.content.rime.FrozenEffigyTile;
import net.voxelindustry.voidheart.common.content.rime.LooseIcicle;
import net.voxelindustry.voidheart.common.content.rime.RimeContent;
import net.voxelindustry.voidheart.common.content.rime.RimeIcicleBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Rime Bastion's Aurochs: its poses at ease, pawing, running, braced to stop, stunned against a wall, goring and breathing; a charge striking and
 * throwing what stands in its run, then a wall struck at speed stunning it, dropping the icicles over the hall near it and cracking an effigy beside
 * it; its run sliding far on void-ice where on stone it stops in a few steps; a gore landing; its breath leaving the overworld's floor alone; what one
 * drops when a player kills it; and in a real Rime Bastion, one standing where its plan puts it and its breath glazing the floor before it.
 */
public class AurochsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
    /** A wall's distance from where the Aurochs paws, well past its pawing and inside its run */
    private static final int WALL_AT = 10;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            Runnable waitForChunks = () ->
            {
                context.waitTicks(CHUNK_ARRIVAL_TICKS);
                world.getConnection().waitForChunksRender(true, CHUNK_TIMEOUT_TICKS);
            };
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            server.runCommand("difficulty normal");
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("gamerule spawn_mobs false");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            context.runOnClient(AurochsClientTest::checkSoundsResolve);

            poses(context, server, waitForChunks);
            impact(context, server, waitForChunks);
            slide(context, server, waitForChunks);
            gore(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(VoidHeartSounds.AUROCHS_PAW, VoidHeartSounds.AUROCHS_SNORT, VoidHeartSounds.AUROCHS_CHARGE, VoidHeartSounds.AUROCHS_IMPACT,
                    VoidHeartSounds.AUROCHS_GORE, VoidHeartSounds.AUROCHS_BREATH), "the Aurochs's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inBastion(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.AUROCHS.ambient(), VoidHeartSounds.AUROCHS.hurt(), VoidHeartSounds.AUROCHS.death(), VoidHeartSounds.AUROCHS.step(),
                VoidHeartSounds.AUROCHS_SNORT, VoidHeartSounds.AUROCHS_PAW, VoidHeartSounds.AUROCHS_CHARGE, VoidHeartSounds.AUROCHS_IMPACT,
                VoidHeartSounds.AUROCHS_BREATH, VoidHeartSounds.AUROCHS_GORE);
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(11);
        for (var event : sounds())
        {
            var events = minecraft.getSoundManager().getSoundEvent(event.location());
            if (events == null)
                throw new AssertionError("The client does not know the sound " + event.location());
            var files = new java.util.HashSet<Identifier>();
            for (int draw = 0; draw < SOUND_DRAWS; draw++)
                files.add(events.getSound(random).getPath());
            for (var file : files)
            {
                if (minecraft.getResourceManager().getResource(file).isEmpty())
                    throw new AssertionError(event.location() + " picks the missing file " + file);
            }
        }
    }

    private static void expectHeard(List<SoundEvent> events, String where)
    {
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    // Benches ------------------------------------------------------------------------------------------------------------------------

    /** A lane of floor running south from o, open up to height. */
    private static void lane(ServerLevel level, BlockPos o, int halfWidth, int length, int height, BlockState floor)
    {
        for (int x = -halfWidth; x <= halfWidth; x++)
        {
            for (int z = -4; z <= length; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), floor);
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static void wall(ServerLevel level, BlockPos o, int halfWidth, int z, int height)
    {
        for (int x = -halfWidth; x <= halfWidth; x++)
        {
            for (int y = 0; y < height; y++)
                level.setBlockAndUpdate(o.offset(x, y, z), RimeContent.RIME_STONE_BRICKS.defaultBlockState());
        }
    }

    /** An Aurochs standing at the middle of o's block facing south, that cannot walk but runs its charges. */
    private static Aurochs aurochs(ServerLevel level, BlockPos o)
    {
        var aurochs = VoidHeartEntities.AUROCHS.create(level, EntitySpawnReason.COMMAND);
        if (aurochs == null)
            throw new AssertionError("No Aurochs could be made");
        aurochs.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
        aurochs.setYBodyRot(0);
        aurochs.setYHeadRot(0);
        aurochs.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        aurochs.setPersistenceRequired();
        level.addFreshEntity(aurochs);
        return aurochs;
    }

    private static Aurochs find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Aurochs aurochs))
            throw new AssertionError("The Aurochs " + id + " is gone");
        return aurochs;
    }

    private static Aurochs findOnClient(Minecraft minecraft, int id)
    {
        if (!(minecraft.level.getEntity(id) instanceof Aurochs aurochs))
            throw new AssertionError("The client never saw the Aurochs " + id);
        return aurochs;
    }

    private static int pig(ServerLevel level, double x, double y, double z)
    {
        var pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(x, y, z, 0, 0);
        pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pig.setPersistenceRequired();
        level.addFreshEntity(pig);
        return pig.getId();
    }

    /** Sets it pawing toward the south, as its fight would once it chose to charge. */
    private static void paw(TestServerContext server, int id)
    {
        server.runOnServer(minecraft ->
        {
            var aurochs = find(minecraft, id);
            aurochs.setYRot(0);
            aurochs.setYBodyRot(0);
            aurochs.charge().reset();
            aurochs.charge().paw(0);
        });
    }

    private static void waitForClientPhase(ClientGameTestContext context, int id, Phase phase, float ticks)
    {
        context.waitFor(minecraft ->
        {
            var aurochs = findOnClient(minecraft, id);
            return aurochs.phase() == phase && aurochs.phaseTicks() >= ticks;
        }, WAIT_LIMIT);
    }

    // Poses ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POSES = new BlockPos(500, 150, 0);

    /** One Aurochs through each of its poses: at ease, pawing, running at a wall, stunned against it, goring, breathing and braced to stop. */
    private static void poses(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POSES;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            lane(level, o, 4, 56, 5, Blocks.SMOOTH_STONE.defaultBlockState());
            wall(level, o, 4, WALL_AT, 4);
            return aurochs(level, o).getId();
        });
        Runnable front = () -> look(server, o.getX() + 4.5, o.getY() + 2.2, o.getZ() + 5.5, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 0.8);
        front.run();
        settle(context, waitForChunks);
        context.takeScreenshot("aurochs-at-ease");
        Runnable side = () -> look(server, o.getX() - 5.5, o.getY() + 2.0, o.getZ() + 1.0, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 0.5);
        side.run();
        context.waitTicks(5);
        context.takeScreenshot("aurochs-at-ease-side");

        paw(server, id);
        waitForClientPhase(context, id, Phase.PAW, 2);
        context.takeScreenshot("aurochs-paw-lift");
        waitForClientPhase(context, id, Phase.PAW, 8);
        context.takeScreenshot("aurochs-paw-drag");
        front.run();
        waitForClientPhase(context, id, Phase.PAW, 14);
        context.takeScreenshot("aurochs-paw-front");

        // From the lane's side, toward where it will strike
        look(server, o.getX() - 7.5, o.getY() + 2.4, o.getZ() + 5.5, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 5.5);
        waitForClientPhase(context, id, Phase.RUN, 3);
        context.takeScreenshot("aurochs-run");
        waitForClientPhase(context, id, Phase.STUN, 2);
        context.takeScreenshot("aurochs-stun-recoil");
        look(server, o.getX() - 4.5, o.getY() + 2.2, o.getZ() + 6.0, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 8.5);
        waitForClientPhase(context, id, Phase.STUN, 24);
        context.takeScreenshot("aurochs-stun-sway");

        // Back at the start, goring and breathing
        waitFor(context, server, "the Aurochs to recover", minecraft -> find(minecraft, id).charge().phase() == Phase.ROAM);
        server.runOnServer(minecraft ->
        {
            var aurochs = find(minecraft, id);
            aurochs.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
            aurochs.setYBodyRot(0);
            aurochs.charge().reset();
        });
        side.run();
        context.waitTicks(10);
        server.runOnServer(minecraft -> find(minecraft, id).startGore());
        context.waitFor(minecraft -> findOnClient(minecraft, id).goreTicks() >= Aurochs.GORE_WINDUP - 1, WAIT_LIMIT);
        context.takeScreenshot("aurochs-gore-lowered");
        context.waitFor(minecraft -> findOnClient(minecraft, id).goreTicks() >= Aurochs.GORE_WINDUP + 3, WAIT_LIMIT);
        context.takeScreenshot("aurochs-gore-tossed");
        waitFor(context, server, "the gore to end", minecraft -> find(minecraft, id).goreTicks() == 0);
        front.run();
        context.waitTicks(5);
        server.runOnServer(minecraft -> find(minecraft, id).startBreath());
        context.waitFor(minecraft -> findOnClient(minecraft, id).breathTicks() >= AurochsCharge.BREATH_GLAZE, WAIT_LIMIT);
        context.takeScreenshot("aurochs-breath");
        waitFor(context, server, "the breath to end", minecraft -> find(minecraft, id).breathTicks() == 0);
        boolean glazed = server.computeOnServer(minecraft ->
        {
            for (var pos : BlockPos.betweenClosed(o.offset(-4, -1, -1), o.offset(4, -1, 6)))
            {
                if (minecraft.overworld().getBlockState(pos).is(RimeContent.VOID_ICE))
                    return true;
            }
            return false;
        });
        if (glazed)
            throw new AssertionError("Its breath glazed the overworld's floor, which belongs to no dungeon");

        // Its run with the wall gone, braced at its end
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = -4; x <= 4; x++)
                for (int y = 0; y < 4; y++)
                    level.setBlockAndUpdate(o.offset(x, y, WALL_AT), Blocks.AIR.defaultBlockState());
        });
        paw(server, id);
        waitFor(context, server, "its run to end", minecraft -> find(minecraft, id).charge().phase() == Phase.BRAKE, AurochsCharge.PAW_TICKS + AurochsCharge.RUN_TICKS + 20);
        double z = server.computeOnServer(minecraft -> find(minecraft, id).getZ());
        look(server, o.getX() - 5.0, o.getY() + 2.0, z + 1.5, o.getX() + 0.5, o.getY() + 1.0, z + 0.5);
        context.waitFor(minecraft -> findOnClient(minecraft, id).phase() == Phase.BRAKE || findOnClient(minecraft, id).phase() == Phase.ROAM, WAIT_LIMIT);
        context.takeScreenshot("aurochs-brace");
        server.runOnServer(minecraft -> find(minecraft, id).discard());
    }

    // The charge into a wall ---------------------------------------------------------------------------------------------------------

    private static final BlockPos IMPACT = new BlockPos(560, 150, 0);

    /**
     * A pig in its run is struck and thrown aside; the wall at the run's end stuns it, an icicle hanging over the hall beside it drops, and an effigy in
     * the wall beside where it struck cracks open.
     */
    private static void impact(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = IMPACT;
        arrive(context, server, waitForChunks, o);
        var tip = o.offset(3, 3, 7);
        var effigy = o.offset(-3, 0, WALL_AT - 1);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            lane(level, o, 4, 16, 6, RimeContent.RIME_FLAGSTONES.defaultBlockState());
            wall(level, o, 4, WALL_AT, 4);
            for (int x = 2; x <= 4; x++)
                for (int z = 6; z <= 8; z++)
                    level.setBlockAndUpdate(o.offset(x, 6, z), RimeContent.RIME_STONE_BRICKS.defaultBlockState());
            var icicle = RimeContent.ICICLE.defaultBlockState();
            level.setBlockAndUpdate(tip.above(2), icicle.setValue(RimeIcicleBlock.SEGMENT, RimeIcicleBlock.Segment.BASE));
            level.setBlockAndUpdate(tip.above(), icicle.setValue(RimeIcicleBlock.SEGMENT, RimeIcicleBlock.Segment.MIDDLE));
            level.setBlockAndUpdate(tip, icicle.setValue(RimeIcicleBlock.SEGMENT, RimeIcicleBlock.Segment.TIP));

            var state = RimeContent.FROZEN_EFFIGY.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
            level.setBlockAndUpdate(effigy, state);
            level.setBlockAndUpdate(effigy.above(), state.setValue(FrozenEffigyBlock.HALF, DoubleBlockHalf.UPPER));
            if (level.getBlockEntity(effigy) instanceof FrozenEffigyTile tile)
                tile.hold(DungeonMob.VOID_GHOUL);
            else
                throw new AssertionError("The effigy holds no tile");
            return new int[] { aurochs(level, o).getId(), pig(level, o.getX() + 0.5, o.getY(), o.getZ() + 5.5) };
        });
        int id = ids[0];
        look(server, o.getX() - 7.5, o.getY() + 3.0, o.getZ() + 5.0, o.getX() + 0.5, o.getY() + 1.5, o.getZ() + 7.0);
        settle(context, waitForChunks);
        context.takeScreenshot("aurochs-impact-before");

        paw(server, id);
        waitFor(context, server, "the Aurochs to run", minecraft -> find(minecraft, id).charge().phase() == Phase.RUN, AurochsCharge.PAW_TICKS + 20);
        waitFor(context, server, "the Aurochs to strike the wall", minecraft -> find(minecraft, id).charge().phase() != Phase.RUN, AurochsCharge.RUN_TICKS + 20);
        var after = server.computeOnServer(minecraft ->
        {
            var aurochs = find(minecraft, id);
            var level = minecraft.overworld();
            var pig = level.getEntity(ids[1]) instanceof Pig alive ? alive : null;
            boolean looseNear = !level.getEntitiesOfClass(LooseIcicle.class, new AABB(tip).inflate(2, 6, 2)).isEmpty();
            return new Object[] { aurochs.charge().phase(), aurochs.getZ(), pig == null ? -1F : pig.getHealth(), pig == null ? 0D : Math.abs(pig.getX() - (o.getX() + 0.5)),
                    looseNear || !level.getBlockState(tip).is(RimeContent.ICICLE), !level.getBlockState(effigy).is(RimeContent.FROZEN_EFFIGY) };
        });
        context.waitTicks(2);
        context.takeScreenshot("aurochs-impact");
        System.out.println("[Aurochs] after its run: " + after[0] + " at z " + after[1] + ", the pig at " + after[2] + " health thrown " + after[3]
                + " aside, icicle loosed " + after[4] + ", effigy cracked " + after[5]);
        if (after[0] != Phase.STUN)
            throw new AssertionError("A wall struck at speed should stun the Aurochs, it is " + after[0]);
        double stoppedAt = (double) after[1] - o.getZ();
        if (stoppedAt < WALL_AT - 2.5 || stoppedAt > WALL_AT)
            throw new AssertionError("The Aurochs should stop against the wall, it stands " + stoppedAt + " from its start");
        // A pig gone was killed by the blow
        float pigHealth = (float) after[2];
        if (pigHealth >= 10)
            throw new AssertionError("The pig in its run should be struck");
        if (pigHealth > 0 && (double) after[3] < 1)
            throw new AssertionError("The pig in its run should be thrown aside, it stands " + after[3] + " from the lane's middle");
        if (!(boolean) after[4])
            throw new AssertionError("Striking the wall should drop the icicle hanging near it");
        waitFor(context, server, "the effigy to crack", minecraft -> !minecraft.overworld().getBlockState(effigy).is(RimeContent.FROZEN_EFFIGY), 80);
        context.waitTicks(10);
        context.takeScreenshot("aurochs-impact-after");
        server.runCommand("kill @e[type=!player]");
    }

    // The slide --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos SLIDE = new BlockPos(620, 150, 0);
    private static final int ICE_LANE = 12;

    /** Two Aurochs charge side by side, one on stone and one on void-ice: the first stops in a few steps, the second slides on far past. */
    private static void slide(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = SLIDE;
        arrive(context, server, waitForChunks, o.offset(ICE_LANE / 2, 0, 24));
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            lane(level, o, 3, 70, 4, Blocks.SMOOTH_STONE.defaultBlockState());
            lane(level, o.offset(ICE_LANE, 0, 0), 3, 70, 4, RimeContent.VOID_ICE.defaultBlockState());
            return new int[] { aurochs(level, o).getId(), aurochs(level, o.offset(ICE_LANE, 0, 0)).getId() };
        });
        settle(context, waitForChunks);
        paw(server, ids[0]);
        paw(server, ids[1]);
        double[] braked = new double[2];
        waitFor(context, server, "both runs to end", minecraft ->
        {
            for (int i = 0; i < 2; i++)
            {
                var aurochs = find(minecraft, ids[i]);
                if (braked[i] == 0 && aurochs.charge().phase() == Phase.BRAKE)
                    braked[i] = aurochs.getZ();
            }
            return braked[0] != 0 && braked[1] != 0;
        }, AurochsCharge.PAW_TICKS + AurochsCharge.RUN_TICKS + 40);
        look(server, o.getX() + ICE_LANE / 2.0, o.getY() + 9, braked[1] + 2, o.getX() + ICE_LANE / 2.0, o.getY(), braked[1] + 9);
        context.waitTicks(8);
        context.takeScreenshot("aurochs-slide");
        waitFor(context, server, "both to stop", minecraft -> find(minecraft, ids[0]).charge().phase() == Phase.ROAM
                && find(minecraft, ids[1]).charge().phase() == Phase.ROAM, 200);
        double[] stopped = server.computeOnServer(minecraft -> new double[] { find(minecraft, ids[0]).getZ(), find(minecraft, ids[1]).getZ() });
        double onStone = stopped[0] - braked[0];
        double onIce = stopped[1] - braked[1];
        System.out.println("[Aurochs] braking it slid " + onStone + " on stone and " + onIce + " on void-ice");
        if (onStone > 3)
            throw new AssertionError("On stone it should stop in a few steps, slid " + onStone);
        if (onIce < 8 || onIce < onStone * 4)
            throw new AssertionError("On void-ice it should slide far on, slid " + onIce + " against " + onStone + " on stone");
        server.runCommand("kill @e[type=!player]");
    }

    // The gore -------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos GORE = new BlockPos(700, 150, 0);

    private static void gore(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = GORE;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            lane(level, o, 5, 8, 5, Blocks.SMOOTH_STONE.defaultBlockState());
            return new int[] { aurochs(level, o).getId(), pig(level, o.getX() + 0.5, o.getY(), o.getZ() + 2.3) };
        });
        settle(context, waitForChunks);
        server.runOnServer(minecraft -> find(minecraft, ids[0]).startGore());
        waitFor(context, server, "the gore to end", minecraft -> find(minecraft, ids[0]).goreTicks() == 0);
        float[] pig = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            return level.getEntity(ids[1]) instanceof Pig alive ? new float[] { alive.getHealth(), alive.getMaxHealth() } : new float[] { 0, 1 };
        });
        System.out.println("[Aurochs] its gore left the pig before it at " + pig[0] + " of " + pig[1]);
        if (pig[0] >= pig[1])
            throw new AssertionError("Its gore should strike what stands before it");
        server.runCommand("kill @e[type=!player]");
    }

    // Drops ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(740, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            lane(level, o, 4, 4, 4, Blocks.SMOOTH_STONE.defaultBlockState());
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int leather = 0, ingots = 0, bare = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var aurochs = aurochs(level, o);
                aurochs.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (aurochs.isAlive())
                    throw new AssertionError("An Aurochs struck by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(Items.LEATHER))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.ARROGANT_IRON_INGOT))
                        ingots += stack.getCount();
                    item.discard();
                }
                leather += here;
                if (here == 0)
                    bare++;
            }
            return new int[] { leather, ingots, bare };
        });
        System.out.println("[Aurochs] " + KILLS + " kills dropped " + counts[0] + " leather and " + counts[1] + " arrogant iron ingots");
        if (counts[2] > 0)
            throw new AssertionError(counts[2] + " of " + KILLS + " Aurochs dropped no leather");
        if (counts[1] == 0)
            throw new AssertionError("None of " + KILLS + " Aurochs killed by a player dropped an ingot");
        context.waitTicks(2);
    }

    // The Rime Bastion -----------------------------------------------------------------------------------------------------------------

    private record Herd(DungeonAddress address, BlockPos aurochs) {}

    private static Herd herd(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.RIME, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.AUROCHS)
                    return new Herd(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No Rime Bastion with an Aurochs found");
    }

    private static Aurochs nearest(MinecraftServer minecraft, BlockPos spot)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(Aurochs.class, new AABB(spot).inflate(24));
        if (found.isEmpty())
            throw new AssertionError("No Aurochs stands near " + spot.toShortString());
        return found.stream().min(java.util.Comparator.comparingDouble(aurochs -> aurochs.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot)))).orElseThrow();
    }

    /** One stands where its bastion's plan puts it, and its breath turns the floor before it into void-ice. */
    private static void inBastion(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var herd = herd(seed);
        var spot = herd.aurochs();
        System.out.println("[Aurochs] herding in " + herd.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "an Aurochs to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Aurochs.class, new AABB(spot).inflate(24)).isEmpty());
        var at = server.computeOnServer(minecraft ->
        {
            var aurochs = nearest(minecraft, spot);
            // Held still for the camera
            aurochs.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            return aurochs.position();
        });
        System.out.println("[Aurochs] it stands " + Math.sqrt(at.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot))) + " from its planned spot");
        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, nearest(minecraft, spot)));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, at.x, at.y + 1.0, at.z);
        context.waitTicks(20);
        context.takeScreenshot("aurochs-bastion");

        int before = server.computeOnServer(minecraft ->
        {
            var aurochs = nearest(minecraft, spot);
            int found = voidIceAround(minecraft, aurochs.blockPosition());
            aurochs.startBreath();
            return found;
        });
        waitFor(context, server, "its breath to end", minecraft -> nearest(minecraft, spot).breathTicks() == 0, 60);
        int after = server.computeOnServer(minecraft -> voidIceAround(minecraft, nearest(minecraft, spot).blockPosition()));
        context.waitTicks(5);
        context.takeScreenshot("aurochs-bastion-breath");
        System.out.println("[Aurochs] void-ice around it went from " + before + " to " + after);
        if (after <= before)
            throw new AssertionError("Its breath in a bastion should glaze the floor before it");
    }

    /** An open spot three to six blocks from it, a little over its head, with nothing between, to see it from. */
    private static net.minecraft.world.phys.Vec3 viewpoint(MinecraftServer minecraft, Aurochs aurochs)
    {
        var level = VoidDungeons.level(minecraft);
        var target = aurochs.position().add(0, 1.0, 0);
        for (int reach = 5; reach >= 3; reach--)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = 1.6; up >= 0.6; up -= 0.5)
                {
                    var eye = aurochs.position().add(Math.cos(angle) * reach, up + 0.8, Math.sin(angle) * reach);
                    var feet = BlockPos.containing(eye.x, eye.y - EYE_HEIGHT, eye.z);
                    if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty())
                        continue;
                    var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, target, net.minecraft.world.level.ClipContext.Block.VISUAL,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS)
                        return eye;
                }
            }
        }
        System.out.println("[Aurochs] no clear view of it found, looking from above");
        return aurochs.position().add(0.5, 6, 3.5);
    }

    private static int voidIceAround(MinecraftServer minecraft, BlockPos at)
    {
        var level = VoidDungeons.level(minecraft);
        int found = 0;
        for (var pos : BlockPos.betweenClosed(at.offset(-5, -3, -5), at.offset(5, 0, 5)))
        {
            if (level.getBlockState(pos).is(RimeContent.VOID_ICE))
                found++;
        }
        return found;
    }

    // Helpers --------------------------------------------------------------------------------------------------------------------------

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition)
    {
        waitFor(context, server, what, condition, WAIT_LIMIT);
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition, int limit)
    {
        for (int tick = 0; tick < limit; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    /** Brings the camera over a bench before anything is set there, so its chunks are loaded and what stands on it stays. */
    private static void arrive(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks, BlockPos o)
    {
        look(server, o.getX() + 0.5, o.getY() + 8, o.getZ() + 6.5, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
        settle(context, waitForChunks);
    }

    private static void settle(ClientGameTestContext context, Runnable waitForChunks)
    {
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(SETTLE_TICKS);
    }

    private static void look(TestServerContext server, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        look(server, "minecraft:overworld", x, y, z, targetX, targetY, targetZ);
    }

    // Puts the eye at x y z: tp places the feet, and the eye stands above them
    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
