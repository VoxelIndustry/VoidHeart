package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.distil.DistilContent;
import net.voxelindustry.voidheart.common.energy.distil.DistillCatalyst;
import net.voxelindustry.voidheart.common.energy.distil.DistillPace;
import net.voxelindustry.voidheart.common.energy.distil.PitHeadTile;
import net.voxelindustry.voidheart.common.energy.distil.PitTapBlock;
import net.voxelindustry.voidheart.common.energy.distil.DistillRung;
import net.voxelindustry.voidheart.common.energy.distil.DistillStep;
import net.voxelindustry.voidheart.common.energy.distil.DistillBalance;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.energy.distil.DistillTaint;
import net.voxelindustry.voidheart.common.ley.Ley;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A two-band Distilling Pit raised as a tower on a creative well's field: it forms, distils Stillness and passes it down to distil Fiery, which a relay
 * takes from its tap into a storage; water in the shaft breaks it; its pace steps by hand and, set by command, runs the band faster for more void
 * energy; a hopper feeds it Salt and a Fractal Rubrum Seed, each cutting the draw by its saving without slowing it, the seed waiting for the Salt and
 * neither wearing while the pit idles, and black blood gives its bottle back out of the Head's open side; an owner who never studied it leaves its bands cold; and broken it drops itself and its catalysts. A full-depth
 * pit raised on a ley node distils no Contravoid while the node is clean, does once the command taints it, fouls it by what it makes, and sickens
 * whoever stands in its haze; filled by command and coiled in every band it works its whole ladder, captured for review, and asks more than one large
 * pylon passes, which caps it until a second covers it too.
 */
public class DistillingPitClientTest implements FabricClientGameTest
{
    private static final BlockPos WELL    = new BlockPos(0, FLAT_FEET - 3, 0);
    /** The shaft's centre at the curb's height: the pit stands as a tower, since the flat world is too thin to dig. */
    private static final BlockPos CENTRE  = new BlockPos(8, FLAT_FEET + 5, 0);
    private static final BlockPos HEAD    = CENTRE.west(2);
    private static final BlockPos TAP     = CENTRE.offset(2, -3, 0);
    private static final BlockPos RELAY   = CENTRE.offset(4, -3, 0);
    private static final BlockPos STORAGE = CENTRE.offset(4, -3, 2);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart research grant voidheart:distilling_pit");
                context.waitTicks(20);
                context.runOnClient(minecraft ->
                {
                    minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                    if (minecraft.gui.hud.isHidden())
                        minecraft.gui.hud.toggle();
                });

                server.runOnServer(DistillingPitClientTest::buildScene);
                checkDistils(context, server);
                checkLook(context, server);
                checkWaterBreaks(context, server);
                checkPace(context, server);
                checkCatalysts(context, server);
                checkUnstudied(context, server);
                checkBreakDrops(context, server);
                checkContravoid(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static PitHeadTile head(MinecraftServer minecraft)
    {
        return (PitHeadTile) minecraft.overworld().getBlockEntity(HEAD);
    }

    private static RavenousStorageTile storage(MinecraftServer minecraft)
    {
        return (RavenousStorageTile) minecraft.overworld().getBlockEntity(STORAGE);
    }

    private static void buildScene(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());

        var stone = VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
            {
                boolean ring = Math.max(Math.abs(dx), Math.abs(dz)) == 2;
                level.setBlockAndUpdate(CENTRE.offset(dx, 0, dz), ring ? DistilContent.PIT_CURB.defaultBlockState() : Blocks.AIR.defaultBlockState());
                for (int dy = -1; dy >= -4; dy--)
                    level.setBlockAndUpdate(CENTRE.offset(dx, dy, dz), ring ? stone : Blocks.AIR.defaultBlockState());
                if (Math.max(Math.abs(dx), Math.abs(dz)) <= 1)
                    level.setBlockAndUpdate(CENTRE.offset(dx, -5, dz), stone);
            }
        // Two coils in each band, a tap in the second facing the shaft
        level.setBlockAndUpdate(CENTRE.offset(-2, -1, -1), DistilContent.CONDENSING_COIL.defaultBlockState());
        level.setBlockAndUpdate(CENTRE.offset(-2, -2, 1), DistilContent.CONDENSING_COIL.defaultBlockState());
        level.setBlockAndUpdate(CENTRE.offset(-1, -3, -2), DistilContent.CONDENSING_COIL.defaultBlockState());
        level.setBlockAndUpdate(CENTRE.offset(1, -4, 2), DistilContent.CONDENSING_COIL.defaultBlockState());
        level.setBlockAndUpdate(TAP, DistilContent.PIT_TAP.defaultBlockState().setValue(PitTapBlock.FACING, Direction.WEST));

        level.setBlockAndUpdate(HEAD, DistilContent.PIT_HEAD.defaultBlockState());
        head(minecraft).setOwner(player(minecraft).getUUID());
        head(minecraft).scan(level);

        level.setBlockAndUpdate(RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        level.setBlockAndUpdate(STORAGE, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
    }

    /**
     * Both bands run, the first passes its Stillness down, and the relay carries the second band's Fiery from the tap into the storage.
     */
    private static void checkDistils(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 200, () -> "the pit never formed: " + server.computeOnServer(minecraft -> head(minecraft).bands().toString()),
                minecraft -> head(minecraft).formed() && head(minecraft).depth() == 2);
        waitFor(context, server, 400, () -> "no Fiery reached the storage; bands " + server.computeOnServer(minecraft ->
                        head(minecraft).state(0) + "/" + head(minecraft).state(1) + ", fiery made " + head(minecraft).output(1)),
                minecraft -> storage(minecraft).amountOf(EssenceRegistry.FIERY) > 0);
        server.runOnServer(minecraft ->
        {
            var pit = head(minecraft);
            expect(pit.state(0) == PitHeadTile.BandState.RUNNING || pit.state(0) == PitHeadTile.BandState.FULL,
                    "the Stillness band was " + pit.state(0));
            expect(pit.state(1) == PitHeadTile.BandState.RUNNING || pit.state(1) == PitHeadTile.BandState.DRY,
                    "the Fiery band was " + pit.state(1));
            expect(pit.output(0) == 0 || pit.input(1) > 0, "the Stillness band kept " + pit.output(0) + " while the band below held none");
            expect(storage(minecraft).amountOf(EssenceRegistry.STILLNESS) == 0, "the storage took Stillness from a tap giving Fiery");
        });
        // About 8 Fiery a tick at two coils, Steady; give it two seconds and check the order of magnitude
        long before = server.computeOnServer(minecraft -> (long) storage(minecraft).amountOf(EssenceRegistry.FIERY) + head(minecraft).output(1));
        context.waitTicks(40);
        long after = server.computeOnServer(minecraft -> (long) storage(minecraft).amountOf(EssenceRegistry.FIERY) + head(minecraft).output(1));
        expect(after - before >= 40 * 8 / 2 && after - before <= 40 * 8 * 2,
                "two coils at Steady made " + (after - before) + " Fiery in 40 ticks, expected about " + 40 * 8);
    }

    private static void checkLook(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, CENTRE.getX() + 6.5, CENTRE.getY() + 3, CENTRE.getZ() - 5.5);
        aimFrom(context, server, CENTRE.getX() + 6.5, CENTRE.getY() + 3, CENTRE.getZ() - 5.5, CENTRE.getX() + 0.5, CENTRE.getY() - 2, CENTRE.getZ() + 0.5);
        hideGui(context, true);
        context.takeScreenshot("distilling-pit-tower");
        hideGui(context, false);

        // Jade on the Head names its pace, each band's state and the draw; on the tap, its band and what it holds
        aimFrom(context, server, HEAD.getX() - 2.5, HEAD.getY() + 1, HEAD.getZ() + 0.5, HEAD.getX() + 0.5, HEAD.getY() + 0.5, HEAD.getZ() + 0.5, 30);
        context.takeScreenshot("distilling-pit-jade-head");
        aimFrom(context, server, TAP.getX() + 2.5, TAP.getY() + 0.6, TAP.getZ() + 0.5, TAP.getX() + 0.5, TAP.getY() + 0.5, TAP.getZ() + 0.5, 30);
        context.takeScreenshot("distilling-pit-jade-tap");
    }

    /**
     * Water poured into the shaft breaks every band it runs through at the next scan, and they run again once it is gone.
     */
    private static void checkWaterBreaks(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(CENTRE.below(), Blocks.WATER.defaultBlockState()));
        waitFor(context, server, 100, () -> "the bands kept running with water in the shaft: " + server.computeOnServer(minecraft ->
                        head(minecraft).state(0) + "/" + head(minecraft).state(1)),
                minecraft -> head(minecraft).state(0) == PitHeadTile.BandState.BROKEN && head(minecraft).state(1) == PitHeadTile.BandState.BROKEN);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    for (int dy = -4; dy <= -1; dy++)
                        level.setBlockAndUpdate(CENTRE.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
        });
        waitFor(context, server, 100, "the bands did not run again once the water was gone",
                minecraft -> head(minecraft).depth() == 2 && head(minecraft).state(0) != PitHeadTile.BandState.BROKEN && head(minecraft).state(1) != PitHeadTile.BandState.BROKEN);
    }

    /**
     * An empty hand steps the pace up and wraps round.
     */
    private static void checkPace(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(false);
            for (var expected : new DistillPace[]{DistillPace.BRISK, DistillPace.FORCED, DistillPace.FRANTIC, DistillPace.STEADY, DistillPace.BRISK})
            {
                useOn(player, HEAD);
                expect(head(minecraft).pace() == expected, "the pace stepped to " + head(minecraft).pace() + ", expected " + expected);
            }
        });
        // Set by command from here: Brisk runs the Fiery band half again as fast, for its cost on top
        distil(server, "pace steady");
        context.waitTicks(40);
        var steady = measure(context, server, 40);
        distil(server, "pace brisk");
        server.runOnServer(minecraft -> expect(head(minecraft).pace() == DistillPace.BRISK, "the pace command left the pit at " + head(minecraft).pace()));
        context.waitTicks(40);
        var brisk = measure(context, server, 40);
        expect(steady.fieryAsk() == fieryCap(DistillPace.STEADY, null), "the Fiery band asked " + steady.fieryAsk() + " VE a tick at Steady, expected "
                                                                         + fieryCap(DistillPace.STEADY, null));
        expect(brisk.fieryAsk() == fieryCap(DistillPace.BRISK, null), "the Fiery band asked " + brisk.fieryAsk() + " VE a tick at Brisk, expected "
                                                                      + fieryCap(DistillPace.BRISK, null));
        System.out.println("[DistillingPit] steady " + steady + ", brisk " + brisk);
        var speed = brisk.fiery() / steady.fiery();
        expect(Math.abs(speed - DistillPace.BRISK.speed()) <= 0.15 * DistillPace.BRISK.speed(), "Brisk made Fiery " + speed + " times as fast as Steady ("
                                                                                                 + brisk.fiery() + " against " + steady.fiery() + " a tick)");
        distil(server, "pace steady");
    }

    /** Runs /voidheart energy distil as the player, where they stand. */
    private static void distil(TestServerContext server, String arguments)
    {
        server.runCommand("execute as @a at @a run voidheart energy distil " + arguments);
    }

    /** What the Fiery band of the two-band pit asks a tick when nothing holds it back: its two coils' cap at that pace, less a catalyst's saving. */
    private static long fieryCap(DistillPace pace, DistillCatalyst catalyst)
    {
        return (long) Math.ceil(new DistillStep.Band(DistillRung.FIERY, 2, pace, DistillCatalyst.costFactorOf(catalyst), 1).maxDraw() - 1e-9);
    }

    /**
     * @param fieryAsk the most the Fiery band asked in a tick
     * @param fiery    Fiery made a tick, kept or sent to the storage
     * @param drawn    mean void energy the Head drew a tick
     */
    private record Measure(long fieryAsk, double fiery, double drawn)
    {
    }

    private static Measure measure(ClientGameTestContext context, TestServerContext server, int ticks)
    {
        long before = server.computeOnServer(DistillingPitClientTest::fiery);
        long ask = 0;
        long drawn = 0;
        for (int tick = 0; tick < ticks; tick++)
        {
            context.waitTick();
            var sample = server.computeOnServer(minecraft -> new long[]{head(minecraft).ask(1), head(minecraft).drawn()});
            ask = Math.max(ask, sample[0]);
            drawn += sample[1];
        }
        long after = server.computeOnServer(DistillingPitClientTest::fiery);
        return new Measure(ask, (after - before) / (double) ticks, drawn / (double) ticks);
    }

    private static long fiery(MinecraftServer minecraft)
    {
        return (long) storage(minecraft).amountOf(EssenceRegistry.FIERY) + head(minecraft).output(1);
    }

    /**
     * A hopper over the Head feeds it a Salt and a Fractal Rubrum Seed: the Salt starts at once and cuts the Fiery band's draw by its saving, while the
     * seed waits in the slot. Idle, the Salt keeps its time. Run down, it gives way to the seed, which cuts the draw by its own saving. Neither
     * slows the band.
     */
    private static void checkCatalysts(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> expect(head(minecraft).catalyst() == null && head(minecraft).slot().isEmpty(), "the pit already burned "
                                                                                                                         + head(minecraft).catalyst()));
        var bare = measure(context, server, 20);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(HEAD.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
            var hopper = (HopperBlockEntity) level.getBlockEntity(HEAD.above());
            hopper.setItem(0, new ItemStack(VoidHeartItems.SALT));
            hopper.setItem(1, new ItemStack(PearlContent.FRACTAL_RUBRUM_SEED));
        });
        waitFor(context, server, 100, () -> "the Salt did not start with the seed waiting behind it: catalyst " + server.computeOnServer(minecraft ->
                        head(minecraft).catalyst() + ", slot " + head(minecraft).slot()),
                minecraft -> head(minecraft).catalyst() == DistillCatalyst.SALT && head(minecraft).slot().is(PearlContent.FRACTAL_RUBRUM_SEED));
        server.runOnServer(minecraft ->
        {
            var left = head(minecraft).catalystLeft();
            expect(left > 0.9F && left <= 1F, "fresh Salt had " + left + " of its time left");
        });
        context.waitTicks(5);
        var salted = measure(context, server, 20);
        expect(salted.fieryAsk() == fieryCap(DistillPace.STEADY, DistillCatalyst.SALT), "with Salt the Fiery band asked " + salted.fieryAsk()
                                                                                       + " VE a tick, expected " + fieryCap(DistillPace.STEADY, DistillCatalyst.SALT));
        expect(Math.abs(salted.fiery() - bare.fiery()) <= 0.15 * bare.fiery(), "Salt changed the Fiery made from " + bare.fiery() + " to " + salted.fiery() + " a tick");

        // Idle, it keeps its time
        server.runOnServer(minecraft ->
        {
            head(minecraft).setOwner(UUID.randomUUID());
            head(minecraft).scan(minecraft.overworld());
        });
        context.waitTicks(10);
        var idleFrom = server.computeOnServer(minecraft -> head(minecraft).catalystLeft());
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            expect(head(minecraft).drawn() == 0, "the pit drew " + head(minecraft).drawn() + " with its owner unstudied");
            expect(head(minecraft).catalystLeft() == idleFrom, "the Salt wore from " + idleFrom + " to " + head(minecraft).catalystLeft() + " while the pit idled");
            head(minecraft).setOwner(player(minecraft).getUUID());
            head(minecraft).scan(minecraft.overworld());
        });

        // Run down, it gives way to the seed
        distil(server, "catalyst salt 1");
        waitFor(context, server, 100, () -> "the seed never took over from the Salt: catalyst " + server.computeOnServer(minecraft -> head(minecraft).catalyst()),
                minecraft -> head(minecraft).catalyst() == DistillCatalyst.FRACTAL_SEED && head(minecraft).slot().isEmpty());
        context.waitTicks(5);
        var seeded = measure(context, server, 20);
        System.out.println("[DistillingPit] bare " + bare + ", salted " + salted + ", seeded " + seeded);
        expect(seeded.fieryAsk() == fieryCap(DistillPace.STEADY, DistillCatalyst.FRACTAL_SEED), "with the seed the Fiery band asked " + seeded.fieryAsk()
                                                                                               + " VE a tick, expected " + fieryCap(DistillPace.STEADY, DistillCatalyst.FRACTAL_SEED));
        expect(Math.abs(seeded.fiery() - bare.fiery()) <= 0.15 * bare.fiery(), "the seed changed the Fiery made from " + bare.fiery() + " to " + seeded.fiery() + " a tick");

        // Black blood gives back its bottle when it starts burning, out of the Head's open side since the hopper stands on its top
        server.runOnServer(minecraft ->
        {
            expect(head(minecraft).insertCatalyst(new ItemStack(VoidHeartItems.BLACK_BLOOD)) == 1, "the slot refused black blood");
            minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(HEAD).inflate(3, 8, 3)).forEach(ItemEntity::discard);
        });
        distil(server, "catalyst fractal_seed 1");
        waitFor(context, server, 100, () -> "black blood never took over from the seed: catalyst " + server.computeOnServer(minecraft -> head(minecraft).catalyst()),
                minecraft -> head(minecraft).catalyst() == DistillCatalyst.BLACK_BLOOD);
        waitFor(context, server, 20, "burning black blood left no bottle by the Head", minecraft ->
                minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(HEAD).inflate(3, 8, 3)).stream()
                        .anyMatch(item -> item.getItem().is(net.minecraft.world.item.Items.GLASS_BOTTLE)));
        server.runOnServer(minecraft ->
        {
            var hopper = (HopperBlockEntity) minecraft.overworld().getBlockEntity(HEAD.above());
            for (int slot = 0; slot < hopper.getContainerSize(); slot++)
                expect(!hopper.getItem(slot).is(net.minecraft.world.item.Items.GLASS_BOTTLE), "the hopper on the Head took the bottle back in");
            minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(HEAD).inflate(3, 8, 3)).forEach(ItemEntity::discard);
        });

        // Cleared by command, then Salt burning with three more in the slot, for the Head to drop when broken
        distil(server, "catalyst none");
        server.runOnServer(minecraft -> expect(head(minecraft).catalyst() == null, "the catalyst command left " + head(minecraft).catalyst() + " burning"));
        distil(server, "catalyst salt");
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(HEAD.above(), Blocks.AIR.defaultBlockState());
            expect(head(minecraft).catalyst() == DistillCatalyst.SALT, "the catalyst command left " + head(minecraft).catalyst() + " burning, not Salt");
            head(minecraft).insertCatalyst(new ItemStack(VoidHeartItems.SALT, 3));
        });
    }

    /**
     * Set down by someone who never studied it, its bands stay cold.
     */
    private static void checkUnstudied(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            head(minecraft).setOwner(UUID.randomUUID());
            head(minecraft).scan(minecraft.overworld());
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            expect(head(minecraft).state(0) == PitHeadTile.BandState.UNSTUDIED, "an unstudied owner's first band was " + head(minecraft).state(0));
            expect(head(minecraft).state(1) == PitHeadTile.BandState.UNSTUDIED, "an unstudied owner's second band was " + head(minecraft).state(1));
            head(minecraft).setOwner(player(minecraft).getUUID());
            head(minecraft).scan(minecraft.overworld());
        });
    }

    /**
     * Broken, the Head drops itself and the Salt left in its slot.
     */
    private static void checkBreakDrops(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(HEAD, true, player(minecraft)));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var drops = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(HEAD).inflate(2));
            expect(drops.stream().anyMatch(item -> item.getItem().is(DistilContent.PIT_HEAD.asItem())), "the Pit Head did not drop itself");
            expect(drops.stream().anyMatch(item -> item.getItem().is(VoidHeartItems.SALT) && item.getItem().getCount() == 3),
                    "the Pit Head did not drop the Salt in its slot: " + drops.stream().map(item -> item.getItem().toString()).toList());
            drops.forEach(ItemEntity::discard);
        });
        server.runCommand("gamemode creative @a");
    }

    /** The deep pit's Head, stood on the ley node nearest the origin once it is found. */
    private record Deep(long node, BlockPos head)
    {
        BlockPos centre()
        {
            return head.east(2);
        }

        BlockPos tap()
        {
            return centre().offset(2, -11, 0);
        }

        BlockPos voidStore()
        {
            return centre().offset(4, -11, 2);
        }

        BlockPos madeStore()
        {
            return centre().offset(4, -11, -2);
        }
    }

    private static PitHeadTile head(MinecraftServer minecraft, Deep deep)
    {
        return (PitHeadTile) minecraft.overworld().getBlockEntity(deep.head());
    }

    private static long contravoid(MinecraftServer minecraft, Deep deep)
    {
        var store = (RavenousStorageTile) minecraft.overworld().getBlockEntity(deep.madeStore());
        return (long) store.amountOf(EssenceRegistry.CONTRAVOID) + head(minecraft, deep).output(DistillRung.CONTRAVOID.band());
    }

    /**
     * Raises a six-band tower on the nearest ley node, eight coils in the Contravoid band alone and a tap there fed Void from a storage, then checks the
     * band stays cold on a clean node, runs on a tainted one, pushes taint into it by what it makes, and sickens whoever stands in it.
     */
    private static void checkContravoid(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart research grant voidheart:deep_distillation");
        server.runCommand("execute as @a run voidheart research grant voidheart:contrary_distillation");
        var deep = server.computeOnServer(minecraft ->
        {
            var node = LeyTopology.get(minecraft.overworld()).orElseThrow().lattice().nearestNode(0, 0).orElseThrow();
            return new Deep(node.id(), new BlockPos(node.x(), FLAT_FEET + 13, node.z()));
        });
        tp(server, deep.centre().getX() + 8.5, FLAT_FEET, deep.centre().getZ() + 0.5);
        waitFor(context, server, 400, "the ley node's chunks never loaded", minecraft ->
                minecraft.overworld().isLoaded(deep.head()) && minecraft.overworld().isLoaded(deep.madeStore()) && minecraft.overworld().isLoaded(deep.centre().west(4)));

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            LeyTaint.set(level, deep.node(), 0);
            level.setBlockAndUpdate(deep.centre().offset(6, -6, 0), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            var stone = VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState();
            var centre = deep.centre();
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                {
                    boolean ring = Math.max(Math.abs(dx), Math.abs(dz)) == 2;
                    level.setBlockAndUpdate(centre.offset(dx, 0, dz), ring ? DistilContent.PIT_CURB.defaultBlockState() : Blocks.AIR.defaultBlockState());
                    for (int dy = -1; dy >= -12; dy--)
                        level.setBlockAndUpdate(centre.offset(dx, dy, dz), ring ? stone : Blocks.AIR.defaultBlockState());
                    if (!ring)
                        level.setBlockAndUpdate(centre.offset(dx, -13, dz), stone);
                }
            // Eight coils in the deepest band's walls, away from the tap's side
            int[][] coils = {{-2, -1}, {-2, 0}, {-2, 1}, {-1, -2}, {0, -2}, {1, -2}, {-1, 2}, {0, 2}};
            for (int i = 0; i < coils.length; i++)
                level.setBlockAndUpdate(centre.offset(coils[i][0], i % 2 == 0 ? -11 : -12, coils[i][1]), DistilContent.CONDENSING_COIL.defaultBlockState());
            level.setBlockAndUpdate(deep.tap(), DistilContent.PIT_TAP.defaultBlockState().setValue(PitTapBlock.FACING, Direction.WEST));

            level.setBlockAndUpdate(deep.head(), DistilContent.PIT_HEAD.defaultBlockState());
            head(minecraft, deep).setOwner(player(minecraft).getUUID());
            head(minecraft, deep).scan(level);

            level.setBlockAndUpdate(centre.offset(4, -11, 0), VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            level.setBlockAndUpdate(deep.voidStore(), VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            level.setBlockAndUpdate(deep.madeStore(), VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            ((RavenousStorageTile) level.getBlockEntity(deep.voidStore())).receive(EssenceRegistry.VOID, 100_000);
        });

        // Clean: the band stays cold and makes nothing
        waitFor(context, server, 200, () -> "the deep pit never formed six bands: " + server.computeOnServer(minecraft -> String.valueOf(head(minecraft, deep).depth())),
                minecraft -> head(minecraft, deep).depth() == 6);
        context.waitTicks(80);
        server.runOnServer(minecraft ->
        {
            var band = DistillRung.CONTRAVOID.band();
            expect(head(minecraft, deep).state(band) == PitHeadTile.BandState.CLEAN_NODE,
                    "the Contravoid band beside a clean node was " + head(minecraft, deep).state(band));
            expect(contravoid(minecraft, deep) == 0, "the Contravoid band made " + contravoid(minecraft, deep) + " beside a clean node");
        });

        // Tainted: it runs
        float tainted = 45;
        distil(server, "taint " + (int) tainted);
        server.runOnServer(minecraft -> expect(Math.abs(Ley.taint(minecraft.overworld(), deep.node()) - tainted) < 0.01F,
                "the taint command left the node at " + Ley.taint(minecraft.overworld(), deep.node())));
        waitFor(context, server, 200, () -> "no Contravoid was made beside a tainted node; band " + server.computeOnServer(minecraft ->
                        head(minecraft, deep).state(DistillRung.CONTRAVOID.band()) + ", void in " + head(minecraft, deep).input(DistillRung.CONTRAVOID.band())),
                minecraft -> contravoid(minecraft, deep) > 0);

        // What it makes fouls the node: compare the taint over a stretch with the band running and one with it cold, from the same taint
        var running = taintOver(context, server, deep, tainted);
        server.runOnServer(minecraft ->
        {
            head(minecraft, deep).setOwner(UUID.randomUUID());
            head(minecraft, deep).scan(minecraft.overworld());
        });
        var cold = taintOver(context, server, deep, tainted);
        expect(cold[1] == 0, "the band made " + cold[1] + " Contravoid with its owner unstudied");
        var expected = running[1] * DistillTaint.perUnit(DistillPace.STEADY);
        var pushed = running[0] - cold[0];
        expect(running[1] > 50, "the band made only " + running[1] + " Contravoid in 20 seconds at taint " + tainted);
        expect(Math.abs(pushed - expected) <= expected * 0.5, "the band made " + running[1] + " Contravoid, which should foul its node by " + expected
                                                              + ", but the node gained " + pushed + " more than with the band cold");
        server.runOnServer(minecraft ->
        {
            head(minecraft, deep).setOwner(player(minecraft).getUUID());
            head(minecraft, deep).scan(minecraft.overworld());
        });

        // Its haze sickens whoever stands in it while it works, and lapses once they climb out
        server.runOnServer(minecraft -> LeyTaint.set(minecraft.overworld(), deep.node(), tainted));
        tp(server, deep.centre().getX() + 0.5, deep.centre().getY() - 12, deep.centre().getZ() + 0.5);
        waitFor(context, server, 100, "standing in the working Contravoid band never made the player sick",
                minecraft -> player(minecraft).hasEffect(VoidHeartEffects.VOID_SICKNESS));
        tp(server, deep.centre().getX() + 8.5, FLAT_FEET, deep.centre().getZ() + 0.5);
        waitFor(context, server, 200, "the haze's sickness never lapsed once the player climbed out",
                minecraft -> !player(minecraft).hasEffect(VoidHeartEffects.VOID_SICKNESS));
        checkHaze(context, server, deep);
        checkPylons(context, server, deep);
        server.runOnServer(minecraft -> LeyTaint.set(minecraft.overworld(), deep.node(), 0));
    }

    /**
     * Coils every band of the deep pit so the whole ladder works, then captures its haze for review: down the shaft from the rim and from a corner,
     * from inside, under each catalyst, at Frantic, and thinning and gathering again as the bands stop and start.
     */
    private static void checkHaze(ClientGameTestContext context, TestServerContext server, Deep deep)
    {
        var centre = deep.centre();
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int band = 0; band < DistillRung.CONTRAVOID.band(); band++)
            {
                int top = net.voxelindustry.voidheart.common.energy.distil.PitLayout.topLayer(band);
                level.setBlockAndUpdate(centre.offset(2, top, -1), DistilContent.CONDENSING_COIL.defaultBlockState());
                level.setBlockAndUpdate(centre.offset(2, top - 1, 1), DistilContent.CONDENSING_COIL.defaultBlockState());
            }
            head(minecraft, deep).scan(level);
        });
        distil(server, "fill");
        server.runOnServer(minecraft ->
        {
            for (int band = 1; band < head(minecraft, deep).depth(); band++)
                expect(head(minecraft, deep).input(band) > DistillBalance.BAND_TANK / 2, "the fill command left band " + band + " holding "
                                                                                          + head(minecraft, deep).input(band));
        });
        context.waitTicks(300);
        System.out.println("[DistillingPit] haze bands: " + server.computeOnServer(minecraft ->
        {
            var head = head(minecraft, deep);
            var out = new StringBuilder();
            for (int band = 0; band < head.depth(); band++)
                out.append(band).append('=').append(head.state(band)).append(head.working(band) ? "+" : "-").append(' ');
            return out.toString();
        }));

        double cx = centre.getX() + 0.5, cz = centre.getZ() + 0.5, top = centre.getY() + 1;
        hideGui(context, true);
        aimFrom(context, server, cx + 2, top, cz + 0.2, cx - 0.6, centre.getY() - 10, cz, 40);
        context.takeScreenshot("distilling-pit-haze-rim");
        aimFrom(context, server, cx - 2.8, top + 1.5, cz - 2.8, cx + 0.5, centre.getY() - 7, cz + 0.5, 20);
        context.takeScreenshot("distilling-pit-haze-corner");
        aimFrom(context, server, cx - 0.6, centre.getY() - 4.5, cz - 0.6, cx + 0.8, centre.getY() - 11, cz + 0.8, 20);
        context.takeScreenshot("distilling-pit-haze-inside");

        for (var kind : DistillCatalyst.values())
        {
            server.runOnServer(minecraft -> head(minecraft, deep).setCatalyst(kind));
            aimFrom(context, server, cx + 2, top, cz + 0.2, cx - 0.6, centre.getY() - 10, cz, 40);
            context.takeScreenshot("distilling-pit-haze-" + kind.name().toLowerCase());
            if (kind == DistillCatalyst.QUICKSILVER)
            {
                // The glint crosses in four seconds; a second frame a little later catches it elsewhere
                context.waitTicks(25);
                context.takeScreenshot("distilling-pit-haze-quicksilver-later");
            }
        }
        server.runOnServer(minecraft -> head(minecraft, deep).setCatalyst(null));

        distil(server, "pace frantic");
        context.waitTicks(60);
        context.takeScreenshot("distilling-pit-haze-frantic");
        distil(server, "pace steady");

        // Stopped, the strata hold two seconds, then thin over five; started again, they gather over three
        server.runOnServer(minecraft ->
        {
            head(minecraft, deep).setOwner(UUID.randomUUID());
            head(minecraft, deep).scan(minecraft.overworld());
        });
        context.waitTicks(80);
        context.takeScreenshot("distilling-pit-haze-thinning");
        context.waitTicks(100);
        context.takeScreenshot("distilling-pit-haze-gone");
        server.runOnServer(minecraft ->
        {
            head(minecraft, deep).setOwner(player(minecraft).getUUID());
            head(minecraft, deep).scan(minecraft.overworld());
        });
        context.waitTicks(30);
        context.takeScreenshot("distilling-pit-haze-gathering");
        hideGui(context, false);
    }

    /**
     * With the creative well's field taken from the Head, the whole coiled pit asks more than one large pylon passes: one pylon fed by a well out of the
     * Head's reach caps its draw, and a second covering it lets the draw grow past that cap.
     */
    private static void checkPylons(ClientGameTestContext context, TestServerContext server, Deep deep)
    {
        var head = deep.head();
        var farWell = head.offset(22, 0, 0);
        var first = head.offset(11, 0, 5);
        var second = head.offset(11, 0, -5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(deep.centre().offset(6, -6, 0), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(farWell, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            placePylon(minecraft, first);
            head(minecraft, deep).fill();
        });
        waitFor(context, server, 200, () -> "one pylon never came to cover the Head alone: " + server.computeOnServer(minecraft ->
                        VoidGrid.pylonsCovering(minecraft.overworld(), head).size() + " cover it, " + VoidGrid.creativeWellsCovering(minecraft.overworld(), head).size()
                        + " wells"),
                minecraft -> VoidGrid.pylonsCovering(minecraft.overworld(), head).size() == 1 && VoidGrid.creativeWellsCovering(minecraft.overworld(), head).isEmpty());
        context.waitTicks(40);
        var one = drawOver(context, server, deep, 40);
        expect(one[1] > VoidGridBalance.LARGE_CAP, "the coiled pit asked only " + one[1] + " VE a tick, no more than one large pylon passes");
        expect(one[2] <= VoidGridBalance.LARGE_CAP && one[0] > VoidGridBalance.LARGE_CAP * 0.8, "one large pylon should cap the pit near "
                                                                                                + VoidGridBalance.LARGE_CAP + " VE a tick; it drew " + one[0] + " on average, " + one[2] + " at most");

        server.runOnServer(minecraft -> placePylon(minecraft, second));
        waitFor(context, server, 200, "the second pylon never came to cover the Head",
                minecraft -> VoidGrid.pylonsCovering(minecraft.overworld(), head).size() == 2);
        context.waitTicks(40);
        var two = drawOver(context, server, deep, 40);
        System.out.println("[DistillingPit] one pylon " + java.util.Arrays.toString(one) + ", two " + java.util.Arrays.toString(two));
        expect(two[0] > VoidGridBalance.LARGE_CAP * 1.1, "with two large pylons over it the pit drew only " + two[0] + " VE a tick, asking " + two[1]);
    }

    private static void placePylon(MinecraftServer minecraft, BlockPos pylon)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(pylon, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
        level.setBlockAndUpdate(pylon.above(), VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
    }

    /**
     * @return the mean void energy the deep Head drew a tick, the mean it asked over all its bands, and the most it drew in one tick
     */
    private static double[] drawOver(ClientGameTestContext context, TestServerContext server, Deep deep, int ticks)
    {
        double drawn = 0, asked = 0, most = 0;
        for (int tick = 0; tick < ticks; tick++)
        {
            context.waitTick();
            var sample = server.computeOnServer(minecraft ->
            {
                var pit = head(minecraft, deep);
                long ask = 0;
                for (int band = 0; band < pit.depth(); band++)
                    ask += pit.ask(band);
                return new long[]{pit.drawn(), ask};
            });
            drawn += sample[0];
            asked += sample[1];
            most = Math.max(most, sample[0]);
        }
        return new double[]{drawn / ticks, asked / ticks, most};
    }

    /**
     * Sets the node's taint, waits 20 seconds, and returns how much the taint rose and how much Contravoid was made meanwhile.
     */
    private static double[] taintOver(ClientGameTestContext context, TestServerContext server, Deep deep, float from)
    {
        var start = server.computeOnServer(minecraft ->
        {
            LeyTaint.set(minecraft.overworld(), deep.node(), from);
            return contravoid(minecraft, deep);
        });
        context.waitTicks(400);
        return server.computeOnServer(minecraft -> new double[]{Ley.taint(minecraft.overworld(), deep.node()) - from, contravoid(minecraft, deep) - start});
    }
}
