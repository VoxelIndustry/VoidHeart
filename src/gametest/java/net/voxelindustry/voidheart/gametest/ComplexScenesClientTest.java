package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.ComplexScenes;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;

import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The rune complexes' research scenes, built in a real world as the scenes build them and laid where the scenes lay them, then left to run: what a scene
 * shows a complex doing, the complex does.
 */
public class ComplexScenesClientTest implements FabricClientGameTest
{
    private static final int G = FLAT_GROUND;
    private static final int Y = FLAT_FEET;

    private static final BlockPos FARM   = new BlockPos(300, Y, 0);
    private static final BlockPos QUARRY = new BlockPos(360, Y, 0);
    private static final BlockPos CROPS  = new BlockPos(420, Y, 0);
    private static final BlockPos FORGE  = new BlockPos(480, Y, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                smelter(context, server);
                cropFarm(context, server);
                treeFarm(context, server);
                quarry(context, server);
            }
            finally
            {
                server.runCommand("gamerule random_tick_speed 3");
                restoreClient(context, server, saved);
            }
        }
    }

    private static Scene scene(String research, int index)
    {
        return ResearchScenes.all(net.minecraft.resources.Identifier.fromNamespaceAndPath(MODID, research)).get(index);
    }

    /**
     * The furnace as the scene builds it, each rune with only the charge its slate gives it: a stack dropped on the first turns to ingots at the button's
     * pulse, and the sand set against the second to glass.
     */
    private static void smelter(ClientGameTestContext context, TestServerContext server)
    {
        loaded(context, server, FORGE);
        var runes = scene("graven_faces", 0).cues().stream().filter(Scene.Complex.class::isInstance).map(cue -> ((Scene.Complex) cue).complex()).toList();
        var onItems = FORGE.offset(ComplexScenes.SMELTER_FACE.block()).above();
        var wall = FORGE.offset(ComplexScenes.FIRER_FACE.block());
        var set = wall.relative(ComplexScenes.FIRER_FACE.facing());
        server.runOnServer(minecraft ->
        {
            set(minecraft, wall, Blocks.STONE_BRICKS.defaultBlockState());
            set(minecraft, set, Blocks.SAND.defaultBlockState());
            for (var button : java.util.List.of(ComplexScenes.SMELTER_BUTTON, ComplexScenes.FIRER_BUTTON))
                set(minecraft, FORGE.offset(button), Blocks.STONE_BUTTON.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.ButtonBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
            for (var rune : runes)
                laid(minecraft).lay(minecraft.overworld(), id -> moved(rune, FORGE, id), new FacePower(-1, player(minecraft).getUUID(),
                        Map.of(Glyph.FIERY, net.voxelindustry.voidheart.common.content.rune.RuneBalance.FACE_START_CHARGE)));
            var ore = new ItemEntity(minecraft.overworld(), onItems.getX() + 0.5, Y + 0.1, onItems.getZ() + 0.5, new ItemStack(Items.RAW_IRON, 16));
            ore.setDeltaMovement(Vec3.ZERO);
            minecraft.overworld().addFreshEntity(ore);
        });
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(set).is(Blocks.SAND)), "Nothing should be smelted before a button is pressed");
        expect(server.computeOnServer(minecraft ->
        {
            var lying = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(FORGE).inflate(10), ItemEntity::isAlive);
            return lying.size() == 1 && lying.getFirst().getItem().is(Items.RAW_IRON) && lying.getFirst().getItem().getCount() == 16;
        }), "The stack should lie untouched before its button is pressed");

        server.runOnServer(minecraft ->
        {
            for (var at : java.util.List.of(FORGE.offset(ComplexScenes.SMELTER_BUTTON), FORGE.offset(ComplexScenes.FIRER_BUTTON)))
            {
                var state = minecraft.overworld().getBlockState(at);
                ((net.minecraft.world.level.block.ButtonBlock) state.getBlock()).press(state, minecraft.overworld(), at, null);
            }
        });
        waitFor(context, server, 40, "The button should have the whole stack smelted where it lies", minecraft ->
                minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(onItems), ItemEntity::isAlive).stream()
                        .anyMatch(item -> item.getItem().is(Items.IRON_INGOT) && item.getItem().getCount() == 16));
        waitFor(context, server, 40, "The button should have the sand turned to glass", minecraft -> minecraft.overworld().getBlockState(set).is(Blocks.GLASS));
        aimFrom(context, server, FORGE.getX() + 0.5, Y + 0.5, FORGE.getZ() + 4.5, FORGE.getX() + 0.5, Y, FORGE.getZ() + 0.5, 10);
        context.takeScreenshot("complex-scenes-smelter");
        reset(server, FORGE);
    }

    /**
     * The crop farm as the scene builds it: the row sown from the barrel, only ripe wheat taken, its seeds back in the planter's barrel and the wheat in
     * the store, and the row sown again.
     */
    private static void cropFarm(ClientGameTestContext context, TestServerContext server)
    {
        loaded(context, server, CROPS);
        var complex = shown(scene("woven_runes", 0));
        var input = CROPS.offset(ComplexScenes.SEEDS);
        var store = CROPS.offset(ComplexScenes.CROP_STORE);
        int id = server.computeOnServer(minecraft ->
        {
            ComplexScenes.cropField().forEach((pos, state) -> set(minecraft, CROPS.offset(pos), state));
            ((Container) minecraft.overworld().getBlockEntity(input)).setItem(0, new ItemStack(Items.WHEAT_SEEDS, 16));
            return laid(minecraft).lay(minecraft.overworld(), complexId -> moved(complex, CROPS, complexId),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(2)))).id();
        });
        waitFor(context, server, 800, () -> "The scene's planter should sow the whole row, " + server.computeOnServer(ComplexScenesClientTest::sown) + " sown",
                minecraft ->
                {
                    charge(minecraft, id, 2);
                    return sown(minecraft) == ComplexScenes.ROW;
                });
        expect(server.computeOnServer(minecraft -> contents(minecraft, store)).equals("{}"), "No unripe wheat should be taken");

        int seeds = server.computeOnServer(minecraft -> held(minecraft, input, Items.WHEAT_SEEDS));
        server.runOnServer(minecraft ->
        {
            for (int x : new int[] { 3, 5 })
                set(minecraft, CROPS.offset(x, 0, 0), Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7));
        });
        waitFor(context, server, 600, () -> "Both ripe crops should be reaped, stored and sown again, store " + server.computeOnServer(
                minecraft -> contents(minecraft, store)), minecraft ->
        {
            charge(minecraft, id, 2);
            return held(minecraft, store, Items.WHEAT) == 2 && sown(minecraft) == ComplexScenes.ROW;
        });
        server.runOnServer(minecraft ->
        {
            System.out.println("[complex-scenes] crops seed barrel " + contents(minecraft, input) + "; store " + contents(minecraft, store));
            expect(held(minecraft, store, Items.WHEAT_SEEDS) == 0, "Seeds should go back to the planter's barrel");
            // Each ripe crop drops a seed at least, and each was sown again with one
            expect(held(minecraft, input, Items.WHEAT_SEEDS) >= seeds, "The seeds reaped should pay for sowing again, " + seeds + " before, now " + contents(minecraft, input));
            expect(lying(minecraft, new AABB(CROPS).inflate(10)) == 0, "No drop should be left lying");
        });
        aimFrom(context, server, CROPS.getX() - 1.5, Y + 2, CROPS.getZ() + 6.5, CROPS.getX() + 3, Y, CROPS.getZ() + 0.5, 10);
        context.takeScreenshot("complex-scenes-crop-farm");
        reset(server, CROPS);
    }

    private static int sown(MinecraftServer minecraft)
    {
        int sown = 0;
        for (int x = 0; x < ComplexScenes.ROW; x++)
            if (minecraft.overworld().getBlockState(CROPS.offset(x, 0, 0)).is(Blocks.WHEAT))
                sown++;
        return sown;
    }

    /** The complex the scene ends with, every rune keyed as the scene keys it. */
    private static LaidComplex shown(Scene scene)
    {
        return scene.cues().stream().filter(Scene.Complex.class::isInstance).map(Scene.Complex.class::cast).filter(complex -> !complex.ghost()).toList()
                .getLast().complex();
    }

    private static LaidComplex moved(LaidComplex complex, BlockPos by, int id)
    {
        var nodes = complex.nodes().stream().map(node -> new LaidComplex.Node(node.rune(), node.faces().stream().map(face -> moved(face, by)).toList(), node.key()))
                .toList();
        var lines = complex.lines().stream().map(line -> new LaidComplex.Line(line.from(), line.to(), line.faces().stream().map(face -> moved(face, by)).toList()))
                .toList();
        return new LaidComplex(id, nodes, lines);
    }

    private static RuneFace moved(RuneFace face, BlockPos by)
    {
        return new RuneFace(face.block().offset(by), face.facing());
    }

    private static void loaded(ClientGameTestContext context, TestServerContext server, BlockPos at)
    {
        tp(server, at.getX() + 0.5, Y, at.getZ() + 10.5);
        waitFor(context, server, 200, "The scene's chunks should load", minecraft ->
                minecraft.overworld().isLoaded(at.offset(-20, 0, -20)) && minecraft.overworld().isLoaded(at.offset(20, 0, 20)));
        clearArea(server, at.getX());
    }

    private static void set(MinecraftServer minecraft, BlockPos at, net.minecraft.world.level.block.state.BlockState state)
    {
        minecraft.overworld().setBlockAndUpdate(at, state);
    }

    /**
     * The farm as the scene builds it: planted from the barrel by the spot, grown with its bone meal, felled to the dug-in barrel, and the leaves' drops
     * within the gleaner's reach sorted, saplings back to the planter's barrel; then round again.
     */
    private static void treeFarm(ClientGameTestContext context, TestServerContext server)
    {
        loaded(context, server, FARM);
        var input = FARM.offset(ComplexScenes.INPUT);
        var output = FARM.offset(ComplexScenes.OUTPUT);
        var spot = FARM.offset(ComplexScenes.SPOT);
        var complex = shown(scene("supreme_glyphs", 0));
        int id = server.computeOnServer(minecraft ->
        {
            set(minecraft, output, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, net.minecraft.core.Direction.UP));
            set(minecraft, input, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, net.minecraft.core.Direction.EAST));
            for (var wall : ComplexScenes.WALL)
                set(minecraft, FARM.offset(wall), Blocks.STONE.defaultBlockState());
            var barrel = (Container) minecraft.overworld().getBlockEntity(input);
            barrel.setItem(0, new ItemStack(Items.SPRUCE_SAPLING, 1));
            barrel.setItem(1, new ItemStack(Items.BONE_MEAL, 64));
            return laid(minecraft).lay(minecraft.overworld(), complexId -> moved(complex, FARM, complexId),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(3)))).id();
        });

        waitFor(context, server, 1600, () -> "The scene's farm should plant, grow and fell a spruce, " + server.computeOnServer(minecraft -> held(minecraft, output,
                Items.SPRUCE_LOG)) + " logs stored", minecraft ->
        {
            charge(minecraft, id, 3);
            return held(minecraft, output, Items.SPRUCE_LOG) >= 4 && count(minecraft, Blocks.SPRUCE_LOG) == 0;
        });
        int firstLogs = server.computeOnServer(minecraft -> held(minecraft, output, Items.SPRUCE_LOG));
        expect(server.computeOnServer(minecraft -> held(minecraft, input, Items.BONE_MEAL)) < 64, "Growing the spruce should spend the barrel's bone meal");

        var reach = gleanerReach(complex);
        glean(context, server, id, reach, input, output, 1, true);
        expect(server.computeOnServer(minecraft -> held(minecraft, output, Items.STICK)) >= 3, "The sticks should go to the store's barrel");

        waitFor(context, server, 1600, () -> "The scene's farm should go round again, " + server.computeOnServer(minecraft -> held(minecraft, output,
                Items.SPRUCE_LOG)) + " logs stored", minecraft ->
        {
            charge(minecraft, id, 3);
            return held(minecraft, output, Items.SPRUCE_LOG) > firstLogs && count(minecraft, Blocks.SPRUCE_LOG) == 0;
        });
        glean(context, server, id, reach, input, output, 2, false);
        aimFrom(context, server, FARM.getX() - 3.5, Y + 1, FARM.getZ() + 5.5, FARM.getX() + 0.5, Y, FARM.getZ() + 0.5, 10);
        context.takeScreenshot("complex-scenes-tree-farm");
        // Close by the runes on the barrels and the ground, for flicker in their paintings and rims as the camera moves
        sweep(context, server, "complex-scenes-tree-farm-sweep", FARM.getX() - 2.5, Y + 0.5, FARM.getZ() + 3.5, FARM.getX() + 0.5, Y, FARM.getZ() + 0.5);
        reset(server, spot);
    }

    /**
     * The leaves decay as random ticks would decay them, the first time with a sapling and sticks more thrown in its reach so both kinds surely fall,
     * and the gleaner must carry off every drop, none falling beyond its reach.
     */
    private static void glean(ClientGameTestContext context, TestServerContext server, int id, AABB reach, BlockPos input, BlockPos output, int tree,
                              boolean extra)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var pos : BlockPos.betweenClosed(FARM.offset(-6, 0, -6), FARM.offset(6, 12, 6)))
            {
                var state = level.getBlockState(pos);
                if (state.is(Blocks.SPRUCE_LEAVES))
                {
                    Block.dropResources(state, level, pos);
                    level.removeBlock(pos, false);
                }
            }
            if (extra)
            {
                level.addFreshEntity(new ItemEntity(level, FARM.getX() - 1.2, Y + 0.2, FARM.getZ() - 2.4, new ItemStack(Items.SPRUCE_SAPLING)));
                level.addFreshEntity(new ItemEntity(level, FARM.getX() + 0.6, Y + 0.2, FARM.getZ() - 2.6, new ItemStack(Items.STICK, 3)));
            }
        });
        waitFor(context, server, 400, () -> "The gleaner should carry off every drop in its reach, " + server.computeOnServer(minecraft -> lying(minecraft, reach))
                + " lie there", minecraft ->
        {
            charge(minecraft, id, 3);
            // Drops from the top of the tree fall from above the reach, so wait for every one to come to rest
            return lying(minecraft, reach) == 0 && minecraft.overworld().getEntitiesOfClass(ItemEntity.class, around(), ItemEntity::isAlive).stream()
                    .allMatch(item -> item.onGround());
        });
        server.runOnServer(minecraft ->
        {
            var beyond = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, around(), ItemEntity::isAlive).stream()
                    .map(item -> item.getItem().getCount() + " " + item.getItem().getItem() + " at " + item.position().subtract(Vec3.atLowerCornerOf(FARM)))
                    .toList();
            System.out.println("[complex-scenes] farm spruce " + tree + "; input " + contents(minecraft, input) + "; output " + contents(minecraft, output)
                               + "; drops beyond the gleaner's reach " + beyond.size() + " " + beyond);
            expect(beyond.isEmpty(), "Spruce " + tree + " should drop nothing beyond the gleaner's reach, " + beyond + " lie beyond it");
            expect(held(minecraft, output, Items.SPRUCE_SAPLING) == 0 && held(minecraft, input, Items.STICK) == 0,
                    "Saplings should go to the planter's barrel and nothing else");
        });
    }

    /** Wide enough round the farm to take in every drop of its spruce. */
    private static AABB around()
    {
        return new AABB(FARM).inflate(10, 16, 10);
    }

    /** What a Burst gleaner on items reaches: the blocks in front of its faces, and as far as a Burst on items gathers past them on every side but below. */
    private static AABB gleanerReach(LaidComplex complex)
    {
        AABB front = null;
        for (var face : complex.nodes().get(2).faces())
        {
            var block = new AABB(FARM.offset(face.block().relative(face.facing())));
            front = front == null ? block : front.minmax(block);
        }
        return net.voxelindustry.voidheart.common.content.rune.face.WorldVerbs.burstItemReach(front, net.minecraft.core.Direction.UP);
    }

    /**
     * The quarry as the scene builds it: the stone under the roof dug out layer by layer, every block broken stored in the barrels set in the roof.
     */
    private static void quarry(ClientGameTestContext context, TestServerContext server)
    {
        loaded(context, server, QUARRY);
        var complex = shown(scene("supreme_glyphs", 1));
        server.runCommand("fill " + (QUARRY.getX() - 4) + " " + Y + " " + (QUARRY.getZ() - 3) + " " + (QUARRY.getX() + 5) + " " + (Y + ComplexScenes.LAYERS - 1)
                          + " " + (QUARRY.getZ() + 2) + " stone");
        var storeA = QUARRY.offset(ComplexScenes.STORE_A);
        var storeB = QUARRY.offset(ComplexScenes.STORE_B);
        int id = server.computeOnServer(minecraft ->
        {
            ComplexScenes.quarryRoof().forEach((pos, state) -> set(minecraft, QUARRY.offset(pos), state));
            return laid(minecraft).lay(minecraft.overworld(), complexId -> moved(complex, QUARRY, complexId),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(4)))).id();
        });

        waitFor(context, server, 1200, () -> "The scene's quarry should dig out " + ComplexScenes.LAYERS + " layers, " + server.computeOnServer(
                minecraft -> left(minecraft, complex)) + " blocks left", minecraft ->
        {
            charge(minecraft, id, 4);
            return left(minecraft, complex) == 0;
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            int stored = held(minecraft, storeA, Items.COBBLESTONE) + held(minecraft, storeB, Items.COBBLESTONE);
            System.out.println("[complex-scenes] quarry store A " + contents(minecraft, storeA) + "; store B " + contents(minecraft, storeB));
            expect(stored > 0 && held(minecraft, storeA, Items.COBBLESTONE) > 0, "What the breakers break should go to the first store");
            expect(lying(minecraft, new AABB(QUARRY).inflate(10)) == 0, "No drop should be left lying");
        });
        aimFrom(context, server, QUARRY.getX() - 1.5, Y + 1, QUARRY.getZ() + 9.5, QUARRY.getX() + 0.5, Y, QUARRY.getZ() + 0.5, 10);
        context.takeScreenshot("complex-scenes-quarry");
        // From inside the dug pit, beside the first breaker, up at the runes on the roof's underside
        sweep(context, server, "complex-scenes-quarry-under-sweep", QUARRY.getX() - 0.8, Y, QUARRY.getZ() + 0.5,
                QUARRY.getX() - 1.5, Y + ComplexScenes.ROOF, QUARRY.getZ() + 0.5);
        reset(server, QUARRY);
    }

    private static final double SWEEP_STEP  = 0.12;
    private static final int    SWEEP_SHOTS = 5;

    /**
     * Freezes the game and takes shots from a few places a small step apart, all looking at the same point, then lets the game run again.
     */
    private static void sweep(ClientGameTestContext context, TestServerContext server, String name, double feetX, double feetY, double feetZ, double x,
                              double y, double z)
    {
        server.runCommand("tick freeze");
        try
        {
            for (int step = 0; step < SWEEP_SHOTS; step++)
            {
                aimFrom(context, server, feetX + step * SWEEP_STEP, feetY, feetZ - step * SWEEP_STEP * 0.6, x, y, z, 3);
                context.takeScreenshot(name + "-" + step);
            }
        }
        finally
        {
            server.runCommand("tick unfreeze");
        }
    }

    /** Blocks still standing in the layers the scene shows the breakers taking. */
    private static int left(MinecraftServer minecraft, LaidComplex complex)
    {
        int left = 0;
        for (int breaker = 0; breaker < 2; breaker++)
            for (int y = 0; y < ComplexScenes.LAYERS; y++)
                for (var pos : ComplexScenes.dug(complex.nodes().get(breaker), y))
                    if (!minecraft.overworld().getBlockState(QUARRY.offset(pos)).isAir())
                        left++;
        return left;
    }

    private static void charge(MinecraftServer minecraft, int id, int runes)
    {
        laid(minecraft).power(id).set(Glyph.SUFFERING, FacePower.capacity(runes));
    }

    private static int count(MinecraftServer minecraft, Block block)
    {
        int found = 0;
        for (var pos : BlockPos.betweenClosed(FARM.offset(-6, 0, -6), FARM.offset(6, 14, 6)))
            if (minecraft.overworld().getBlockState(pos).is(block))
                found++;
        return found;
    }

    private static int lying(MinecraftServer minecraft, AABB box)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, box, ItemEntity::isAlive).stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static int held(MinecraftServer minecraft, BlockPos pos, Item item)
    {
        var container = (Container) minecraft.overworld().getBlockEntity(pos);
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++)
            if (container.getItem(slot).is(item))
                count += container.getItem(slot).getCount();
        return count;
    }

    private static String contents(MinecraftServer minecraft, BlockPos pos)
    {
        var container = (Container) minecraft.overworld().getBlockEntity(pos);
        var kinds = new java.util.LinkedHashMap<String, Integer>();
        for (int slot = 0; slot < container.getContainerSize(); slot++)
        {
            var stack = container.getItem(slot);
            if (!stack.isEmpty())
                kinds.merge(stack.getItem().toString(), stack.getCount(), Integer::sum);
        }
        return kinds.toString();
    }

    private static void reset(TestServerContext server, BlockPos around)
    {
        clearScene(server);
        server.runOnServer(minecraft -> laid(minecraft).lift(minecraft.overworld(), around, 32));
    }

    private static LaidComplexes laid(MinecraftServer minecraft)
    {
        return LaidComplexes.get(minecraft.overworld());
    }
}
