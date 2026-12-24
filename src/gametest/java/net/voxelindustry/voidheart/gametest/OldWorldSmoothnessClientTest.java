package net.voxelindustry.voidheart.gametest;

import com.geckolib.animatable.GeoBlockEntity;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.RavenousRelayRender;
import net.voxelindustry.voidheart.common.content.atelier.AtelierMachineTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * In a world played for hundreds of hours a float no longer tells the parts of a tick apart, so whatever a block entity's renderer moves within a tick
 * of a fresh world must still move within one of an old world. Then a relay link is watched carrying essence at such an age, and the blocks GeckoLib
 * animates playing their animations.
 */
public class OldWorldSmoothnessClientTest implements FabricClientGameTest
{
    /** Some 210 hours of play, where a float holds only whole ticks. */
    private static final long OLD = 15_120_000;

    /** The ticks after each age the renderers are read over and how far apart, so one resting at a moment is caught moving at another. */
    private static final int FIRST_MOMENT = 1_000, LAST_MOMENT = 1_300, MOMENT_STEP = 7;

    /** Two parts of one tick, both nearest its start, which a float too coarse for them takes for one moment. */
    private static final float EARLY = 0.1F, LATER = 0.4F;

    /** Fewer renderers moving than this means the test no longer reads them. */
    private static final int LEAST_MOVING = 20;

    private static final BlockPos ORIGIN    = new BlockPos(0, FLAT_FEET, 0);
    private static final BlockPos COLLECTOR = new BlockPos(0, FLAT_FEET, 6);
    private static final BlockPos RELAY     = COLLECTOR.east(4);
    private static final BlockPos STORAGE   = RELAY.east(4);
    private static final BlockPos BOTTLE    = COLLECTOR.west(2);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "midnight");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            context.runOnClient(OldWorldSmoothnessClientTest::renderersMoveWithinOldTicks);

            server.runOnServer(minecraft ->
            {
                minecraft.getWorldData().overworldData().setGameTime(OLD);
                var level = minecraft.overworld();
                level.setBlockAndUpdate(COLLECTOR, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
                var collector = (RavenousCollectorTile) level.getBlockEntity(COLLECTOR);
                collector.storage().attune(EssenceRegistry.FIERY);
                collector.storage().fill(EssenceRegistry.FIERY, RavenousCollectorTile.CAPACITY);
                level.setBlockAndUpdate(BOTTLE, VoidHeartBlocks.EYE_BOTTLE.defaultBlockState());
                level.setBlockAndUpdate(RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
                var storage = VoidHeartBlocks.RAVENOUS_STORAGE;
                level.setBlockAndUpdate(STORAGE, storage.defaultBlockState());
                storage.setPlacedBy(level, STORAGE, storage.defaultBlockState(), null, new ItemStack(storage));
            });
            waitForClient(context, 100, "the client's clock did not age with the world", minecraft -> minecraft.level.getGameTime() >= OLD);
            waitFor(context, server, 300, "the relay carried no essence into the storage", minecraft ->
                    ((RavenousStorageTile) minecraft.overworld().getBlockEntity(STORAGE)).storage().amount() > 0);

            waitForClient(context, 100, "the relay draws no beam", minecraft -> minecraft.level.getBlockEntity(RELAY) != null
                    && !((RavenousRelayRender.State) extract(minecraft, minecraft.level.getBlockEntity(RELAY), 0)).beams.isEmpty());

            context.runOnClient(minecraft ->
            {
                var relay = minecraft.level.getBlockEntity(RELAY);
                float last = Float.NEGATIVE_INFINITY;
                for (int part = 0; part < 8; part++)
                {
                    var state = (RavenousRelayRender.State) extract(minecraft, relay, part / 8F);
                    expect(state.time > last, "the relay's beam stands still within a tick, at " + state.time);
                    last = state.time;
                }
            });

            // The collector only plays its animation while it takes essence in, and to the end of the cycle after
            server.runOnServer(minecraft -> expect(((RavenousCollectorTile) minecraft.overworld().getBlockEntity(COLLECTOR))
                    .draw(EssenceRegistry.FIERY, RavenousCollectorTile.CAPACITY, BOTTLE) > 0, "the collector had no room to take essence in"));
            waitForClient(context, 100, "the client's collector takes nothing in", minecraft ->
                    minecraft.level.getBlockEntity(COLLECTOR) instanceof RavenousCollectorTile collector && collector.isDrawing());
            waitForClient(context, 100, "the client has no eye in a bottle", minecraft -> minecraft.level.getBlockEntity(BOTTLE) != null);
            context.runOnClient(minecraft ->
            {
                animationMovesWithinTick(minecraft, COLLECTOR);
                animationMovesWithinTick(minecraft, BOTTLE);
            });

            context.getInput().pressKey(InputConstants.KEY_F1);
            for (int frame = 0; frame < 4; frame++)
            {
                aimFrom(context, server, 4.5, FLAT_FEET + 1.6, 1.5, 4.5, FLAT_FEET + 0.5, 6.5, frame == 0 ? 10 : 2);
                context.takeScreenshot("old-world-relay-" + frame);
            }
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** Reads the animation itself, over the next tick so that nothing drawn before this has already passed it. */
    private static void animationMovesWithinTick(Minecraft minecraft, BlockPos pos)
    {
        var tile = minecraft.level.getBlockEntity(pos);
        // The first look only starts the animation when the block has not been drawn yet
        extract(minecraft, tile, 1.01F);
        var manager = ((GeoBlockEntity) tile).getAnimatableInstanceCache().getManagerForId(pos.hashCode());
        var moments = new TreeSet<Double>();
        for (int part = 1; part <= 8; part++)
        {
            extract(minecraft, tile, 1 + part / 10F);
            moments.add(manager.getAnimationControllers().get("main").getCurrentTimelineTime());
        }
        VoidHeart.LOGGER.info("OLD WORLD " + tile.getClass().getSimpleName() + " animation within a tick: "
                + moments.stream().map(String::valueOf).collect(Collectors.joining(", ")));
        expect(moments.size() == 8, tile.getClass().getSimpleName() + "'s animation stands still within a tick, at " + moments);
    }

    private static void renderersMoveWithinOldTicks(Minecraft minecraft)
    {
        var level = minecraft.level;
        long now = level.getGameTime();
        List<String> movers = new ArrayList<>();
        List<String> still = new ArrayList<>();
        List<String> unread = new ArrayList<>();
        for (var block : BuiltInRegistries.BLOCK)
        {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(VoidHeart.MODID) || !(block instanceof EntityBlock made))
                continue;
            try
            {
                var fresh = movingFields(minecraft, made, block, 0);
                if (fresh.isEmpty())
                    continue;
                movers.add(id.getPath());
                fresh.removeAll(movingFields(minecraft, made, block, OLD));
                if (!fresh.isEmpty())
                    still.add(id.getPath() + " " + fresh);
            }
            catch (RuntimeException exception)
            {
                // A tile that can't be drawn away from its structure, unless it was drawn in a fresh world and only fails in an old one
                (movers.contains(id.getPath()) ? still : unread).add(id.getPath() + " " + exception);
            }
        }
        level.getLevelData().setGameTime(now);
        VoidHeart.LOGGER.info("OLD WORLD " + movers.size() + " block entities move within a tick, " + unread.size() + " could not be read: " + unread + ", moving: " + movers);
        expect(still.isEmpty(), "in an old world these no longer move within a tick: " + still);
        expect(movers.size() >= LEAST_MOVING, "only " + movers.size() + " block entities move within a tick");
    }

    /** The numbers of a block entity's render state that change between two parts of a tick, at any of the moments after an age. */
    private static TreeSet<String> movingFields(Minecraft minecraft, EntityBlock made, net.minecraft.world.level.block.Block block, long age)
    {
        var moving = new TreeSet<String>();
        for (int moment = FIRST_MOMENT; moment < LAST_MOMENT; moment += MOMENT_STEP)
        {
            minecraft.level.getLevelData().setGameTime(age + moment);
            var tile = made.newBlockEntity(ORIGIN, block.defaultBlockState());
            if (tile == null)
                return moving;
            tile.setLevel(minecraft.level);
            // What turns for as long as it is awake has turned since the world was young
            if (tile instanceof AtelierMachineTile machine)
                machine.wake(0);
            var early = extract(minecraft, tile, EARLY);
            if (early == null)
                return moving;
            var before = numbers(early);
            numbers(extract(minecraft, tile, LATER)).forEach((name, value) ->
            {
                if (!value.equals(before.get(name)))
                    moving.add(name);
            });
        }
        return moving;
    }

    @SuppressWarnings("unchecked")
    private static BlockEntityRenderState extract(Minecraft minecraft, BlockEntity tile, float partialTicks)
    {
        var renderer = (BlockEntityRenderer<BlockEntity, BlockEntityRenderState>) (Object) minecraft.getBlockEntityRenderDispatcher().getRenderer(tile);
        if (renderer == null)
            return null;
        var state = renderer.createRenderState();
        renderer.extractRenderState(tile, state, partialTicks, Vec3.atCenterOf(tile.getBlockPos()).add(3, 2, 3), null);
        return state;
    }

    private static Map<String, Number> numbers(Object state)
    {
        var numbers = new LinkedHashMap<String, Number>();
        for (Class<?> type = state.getClass(); type != null && type.getName().startsWith("net.voxelindustry"); type = type.getSuperclass())
            for (var field : type.getDeclaredFields())
            {
                if (Modifier.isStatic(field.getModifiers()) || field.getType() != float.class && field.getType() != double.class)
                    continue;
                try
                {
                    field.setAccessible(true);
                    numbers.put(field.getName(), (Number) field.get(state));
                }
                catch (IllegalAccessException exception)
                {
                    throw new IllegalStateException(exception);
                }
            }
        return numbers;
    }
}
