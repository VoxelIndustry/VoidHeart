package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Shatter Forge whose collectors hold nothing draws its whole craft from what their relays reach: one track fed by a storage, one fed by another
 * collector with no storage on its network, then two tracks merged by a focus, each collector's relays reaching a storage of its own aspect only.
 */
public class ForgeRelaySupplyClientTest implements FabricClientGameTest
{
    private static final int FEET = FLAT_FEET;
    private static final int HELD = 8_000;

    // One track of two pairs, its far pair crowned by an empty Fiery collector
    private static final BlockPos  LONE_FORGE     = new BlockPos(0, FEET, 40);
    private static final BlockPos  LONE_SOURCE    = ShatterForgeLayout.endSlot(LONE_FORGE, Direction.NORTH, 2);
    private static final BlockPos  LONE_COLLECTOR = ShatterForgeLayout.optionalCollectors(LONE_FORGE, Direction.NORTH, 2).get(1);
    private static final BlockPos  LONE_RELAY     = LONE_COLLECTOR.offset(5, 0, 0);
    private static final BlockPos  LONE_STORAGE   = LONE_RELAY.offset(5, -3, 0);

    // One track whose relay reaches no storage, only a collector elsewhere holding the essence
    private static final BlockPos  REMOTE_FORGE     = new BlockPos(120, FEET, 40);
    private static final BlockPos  REMOTE_SOURCE    = ShatterForgeLayout.endSlot(REMOTE_FORGE, Direction.NORTH, 2);
    private static final BlockPos  REMOTE_COLLECTOR = ShatterForgeLayout.optionalCollectors(REMOTE_FORGE, Direction.NORTH, 2).get(1);
    private static final BlockPos  REMOTE_RELAY     = REMOTE_COLLECTOR.offset(5, 0, 0);
    private static final BlockPos  FAR_COLLECTOR    = REMOTE_RELAY.offset(5, -3, 0);

    // A forge, one pair, then a focus merging a Fiery track carrying the item and a Stillness track ending on its collector
    private static final BlockPos FORGE        = new BlockPos(60, FEET, 40);
    private static final BlockPos FOCUS        = FORGE.relative(Direction.NORTH, 4);
    private static final BlockPos SOURCE       = at(FOCUS, Direction.NORTH, 7, 0, 0);
    private static final BlockPos FIERY        = at(FOCUS, Direction.NORTH, 6, 0, 3);
    private static final BlockPos STILL        = at(FOCUS, Direction.WEST, 7, 0, 1);
    private static final BlockPos FIERY_RELAY  = FIERY.offset(5, 0, 0);
    private static final BlockPos FIERY_STORE  = FIERY_RELAY.offset(5, -3, 0);
    private static final BlockPos STILL_RELAY  = STILL.offset(0, 0, 5);
    private static final BlockPos STILL_STORE  = STILL_RELAY.offset(0, -1, 5);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            tp(server, 30, FEET, 50);
            context.waitTicks(20);

            loneTrack(context, server);
            collectorOnly(context, server);
            mergedTracks(context, server);
        }
    }

    private static void loneTrack(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            grant(minecraft, "shatterforge/iron_ingot_from_raw_iron");
            forge(level, LONE_FORGE);
            for (var expected : ShatterForgeLayout.expected(LONE_FORGE, Direction.NORTH, 2))
                level.setBlockAndUpdate(expected.pos(), switch (expected.part())
                {
                    case CONDUIT -> VoidHeartBlocks.VOID_CONDUIT.defaultBlockState();
                    case PILLAR -> VoidHeartBlocks.VOID_PILLAR.defaultBlockState();
                    default -> VoidHeartBlocks.VOID_MONOLITH.defaultBlockState();
                });
            collector(level, LONE_COLLECTOR, EssenceRegistry.FIERY);
            level.setBlockAndUpdate(LONE_RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            storage(level, LONE_STORAGE, EssenceRegistry.FIERY, HELD);
        });
        // Long enough for the relay to scan what it links
        context.waitTicks(60);
        server.runOnServer(minecraft ->
                ((VoidPillarTile) minecraft.overworld().getBlockEntity(LONE_SOURCE)).setStack(new ItemStack(Items.RAW_IRON), player(minecraft).getUUID()));

        waitFor(context, server, 600, () -> "the lone forge made nothing from its relay's storage: " + describe(server, LONE_FORGE),
                minecraft -> forgeAt(minecraft, LONE_FORGE).getStack().is(Items.IRON_INGOT));
        server.runOnServer(minecraft ->
        {
            var left = minecraft.overworld().getBlockEntity(LONE_STORAGE) instanceof RavenousStorageTile store ? store.amountOf(EssenceRegistry.FIERY) : -1;
            expect(left < HELD, "the lone forge's storage still holds " + left);
        });
    }

    /**
     * No storage on the network: the forge draws what its collector lacks from another collector its relay reaches.
     */
    private static void collectorOnly(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            forge(level, REMOTE_FORGE);
            for (var expected : ShatterForgeLayout.expected(REMOTE_FORGE, Direction.NORTH, 2))
                level.setBlockAndUpdate(expected.pos(), switch (expected.part())
                {
                    case CONDUIT -> VoidHeartBlocks.VOID_CONDUIT.defaultBlockState();
                    case PILLAR -> VoidHeartBlocks.VOID_PILLAR.defaultBlockState();
                    default -> VoidHeartBlocks.VOID_MONOLITH.defaultBlockState();
                });
            collector(level, REMOTE_COLLECTOR, EssenceRegistry.FIERY);
            level.setBlockAndUpdate(REMOTE_RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            collector(level, FAR_COLLECTOR, EssenceRegistry.FIERY);
            ((RavenousCollectorTile) level.getBlockEntity(FAR_COLLECTOR)).storage().fill(EssenceRegistry.FIERY, HELD);
        });
        context.waitTicks(60);
        server.runOnServer(minecraft ->
                ((VoidPillarTile) minecraft.overworld().getBlockEntity(REMOTE_SOURCE)).setStack(new ItemStack(Items.RAW_IRON), player(minecraft).getUUID()));

        waitFor(context, server, 600, () -> "the forge made nothing from the collector its relay reaches: " + describe(server, REMOTE_FORGE),
                minecraft -> forgeAt(minecraft, REMOTE_FORGE).getStack().is(Items.IRON_INGOT));
        server.runOnServer(minecraft ->
        {
            var left = ((RavenousCollectorTile) minecraft.overworld().getBlockEntity(FAR_COLLECTOR)).storage().amount();
            expect(left < HELD, "the far collector still holds " + left);
        });
    }

    private static void mergedTracks(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            grant(minecraft, "shatterforge/echo_shard_from_diamond");
            forge(level, FORGE);
            // The forge's own pair, then one pair to the focus
            for (var expected : ShatterForgeLayout.expected(FORGE, Direction.NORTH, 1))
            {
                if (expected.part() == ShatterForgeLayout.Part.PILLAR)
                    continue;
                level.setBlockAndUpdate(expected.pos(), expected.part() == ShatterForgeLayout.Part.CONDUIT
                        ? VoidHeartBlocks.VOID_CONDUIT.defaultBlockState() : VoidHeartBlocks.VOID_MONOLITH.defaultBlockState());
            }
            level.setBlockAndUpdate(FOCUS, VoidHeartBlocks.BEAM_FOCUS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
            track(level, FOCUS, Direction.NORTH, 2);
            track(level, FOCUS, Direction.WEST, 2);
            level.setBlockAndUpdate(SOURCE, VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            collector(level, FIERY, EssenceRegistry.FIERY);
            collector(level, STILL, EssenceRegistry.STILLNESS);

            level.setBlockAndUpdate(FIERY_RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            storage(level, FIERY_STORE, EssenceRegistry.FIERY, HELD);
            level.setBlockAndUpdate(STILL_RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            storage(level, STILL_STORE, EssenceRegistry.STILLNESS, HELD);
        });
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(RelayNetwork.suppliers(level, FIERY, EssenceRegistry.STILLNESS).isEmpty(),
                    "the Fiery collector's relays reach Stillness too, the case is not split");
            expect(RelayNetwork.suppliers(level, STILL, EssenceRegistry.FIERY).isEmpty(),
                    "the Stillness collector's relays reach Fiery too, the case is not split");
            ((VoidPillarTile) level.getBlockEntity(SOURCE)).setStack(new ItemStack(Items.DIAMOND), player(minecraft).getUUID());
        });

        waitFor(context, server, 900, () -> "the merged forge made nothing from its two networks: " + describe(server, FORGE),
                minecraft -> forgeAt(minecraft, FORGE).getStack().is(Items.ECHO_SHARD));
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var fiery = ((RavenousStorageTile) level.getBlockEntity(FIERY_STORE)).amountOf(EssenceRegistry.FIERY);
            var still = ((RavenousStorageTile) level.getBlockEntity(STILL_STORE)).amountOf(EssenceRegistry.STILLNESS);
            expect(fiery < HELD && still < HELD, "the storages hold Fiery " + fiery + " and Stillness " + still + " after the craft");
        });
    }

    private static String describe(TestServerContext server, BlockPos pos)
    {
        var out = new StringBuilder[]{new StringBuilder()};
        server.runOnServer(minecraft ->
        {
            var forge = forgeAt(minecraft, pos);
            out[0].append("crafting ").append(forge.isCrafting()).append(", error ").append(forge.getFormationError())
                    .append(", beam ").append(forge.getBeamComposition()).append(", output ").append(forge.getStack());
        });
        return out[0].toString();
    }

    private static ShatterForgeTile forgeAt(MinecraftServer minecraft, BlockPos pos)
    {
        return (ShatterForgeTile) minecraft.overworld().getBlockEntity(pos);
    }

    private static void grant(MinecraftServer minecraft, String recipe)
    {
        Knowledge.lockOf(minecraft.registryAccess(), id(recipe)).ifPresent(knowledge(minecraft)::grant);
    }

    private static void forge(ServerLevel level, BlockPos pos)
    {
        level.setBlockAndUpdate(pos, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
    }

    /**
     * Conduits and monolith pairs of a track leaving a focus, as the forge's own are laid.
     */
    private static void track(ServerLevel level, BlockPos origin, Direction d, int pairs)
    {
        for (var i = 0; i < pairs; i++)
        {
            level.setBlockAndUpdate(at(origin, d, 3 * i + 1, 0, -1), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
            level.setBlockAndUpdate(at(origin, d, 3 * i + 2, 0, -1), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
            for (var r = -2; r <= 2; r++)
                level.setBlockAndUpdate(at(origin, d, 3 * i + 3, r, -1), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
            for (var y = 0; y <= 2; y++)
            {
                level.setBlockAndUpdate(at(origin, d, 3 * i + 3, -2, y), VoidHeartBlocks.VOID_MONOLITH.defaultBlockState());
                level.setBlockAndUpdate(at(origin, d, 3 * i + 3, 2, y), VoidHeartBlocks.VOID_MONOLITH.defaultBlockState());
            }
        }
    }

    private static BlockPos at(BlockPos origin, Direction d, int f, int r, int y)
    {
        return origin.relative(d, f).relative(d.getClockWise(), r).above(y);
    }

    private static void collector(ServerLevel level, BlockPos pos, EssenceType aspect)
    {
        level.setBlockAndUpdate(pos, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
        ((RavenousCollectorTile) level.getBlockEntity(pos)).storage().attune(aspect);
    }

    private static void storage(ServerLevel level, BlockPos pos, EssenceType aspect, int amount)
    {
        var stack = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
        var stored = new EssenceStorage(aspect, RavenousStorageTile.CAPACITY);
        stored.fill(aspect, amount);
        stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, stored);
        level.setBlockAndUpdate(pos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
        VoidHeartBlocks.RAVENOUS_STORAGE.setPlacedBy(level, pos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState(), null, stack);
    }
}
