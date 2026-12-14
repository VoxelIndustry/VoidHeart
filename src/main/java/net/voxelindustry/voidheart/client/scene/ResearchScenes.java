package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.ArmillaryPortalRender;
import net.voxelindustry.voidheart.client.render.ForgePreviewRender;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryCoreBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryLayout;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryMotion;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The scenes a finished research can show. The scripts name real blocks and a real recipe: the Shatter Forge item at the altar, and gold ingots at the forge.
 * They are built on first use since blocks only exist once the game has registered them. Those of the energy system are in EnergyScenes, and those of
 * what is set down in the land in LandScenes, the Twin Ventricle's in SecondHeartScenes, the Underway key's in UnderwayScenes, what rune complexes
 * can run unattended in ComplexScenes, how the advanced crystals are made in CrystalScenes, a Ravenous tool's outer appetites in
 * AppetiteScenes, and Abominations in AbominationScenes.
 */
public final class ResearchScenes
{
    public static final List<BlockPos> ALTAR_PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(3, 0, 1), new BlockPos(3, 0, -1),
            new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));

    public static final int FORGE_TRACK_PAIRS = 2;

    /** Where the armillary scene's pylon stands, its small bundle's field reaching the core with room to spare. */
    public static final BlockPos ARMILLARY_PYLON = new BlockPos(-4, 0, 2);

    // Not a block of the mod: pale, so that the void's dark stone and what floats above it stand out from the ground
    static final Block FLOOR = Blocks.SMOOTH_STONE;

    private static final Map<Identifier, List<Supplier<Scene>>> SCRIPTS = new LinkedHashMap<>();
    // The research whose scene shows an item at work, by the item's path
    private static final Map<String, Identifier>          ITEMS   = new HashMap<>();

    static
    {
        script("altar_rite", ResearchScenes::altar, "void_altar");
        // The forge's parts are shown in the forge's scene, whichever research teaches them
        scripts("shatter_forge", List.of(ResearchScenes::forge, ResearchScenes::focus), "shatter_forge", "void_monolith", "void_conduit", "beam_focus");
        script("tria_prima", ResearchScenes::athanor, "athanor", "alembic", "crucible", "aspect_intake");
        script("armillary", ResearchScenes::armillary, "armillary_core");
        script("void_energy", EnergyScenes::grid, "azurium_pylon", "ravenous_engine", "rubrum_construct_core", "rubrum_construct_frame");
        script("contravoid_reactor", EnergyScenes::reactor, "contravoid_reactor_core", "reactor_containment", "reactor_intake");
        script("ley_conversion", EnergyScenes::spike, "azurium_spike");
        script("void_fissure", EnergyScenes::fissure, "fissure_seed");
        script("distilling_pit", EnergyScenes::pit, "pit_head", "pit_curb", "condensing_coil", "pit_tap");
        script("ley_sense", LandScenes::stones, "ley_stone", "ley_ward", "ley_grower");
        script("portal_flexion", LandScenes::portal, "portal_core");
        script("permeable_barrier", LandScenes::barrier, "permeable_barrier_item");
        script("void_door", DoorScenes::voidDoor, "void_door", "void_key");
        script("rift_key", DoorScenes::riftKey, "rift_key");
        script("underway_key", UnderwayScenes::key, "underway_key");
        script("second_heart", SecondHeartScenes::ventricle, "heart_cradle", "ventricle_basin", "rubrum_veined_voidstone", "azurium_veined_voidstone",
                "ravenous_gold_valve");
        scripts("woven_runes", List.of(ComplexScenes::treeFarm, ComplexScenes::quarry), "graven_tablet");
        script("boundless_archive", CrystalScenes::boundless, "boundless_memoriam", "boundless_knowledge_column");
        script("rubrum_pearls", CrystalScenes::pearls, "fractal_rubrum_seed", "kindled_fractal_seed", "collapsing_rubrum_pearl");
        script("superfluid_azurium", CrystalScenes::superfluid, "tesseract");
        script("coalescence", CrystalScenes::coalescence, "boundless_vessel", "coalesced_stillness", "coalesced_fiery", "coalesced_suffering");
        scripts("loyal_tools", AppetiteScenes.scripts());
        scripts("maker_of_life", List.of(AbominationScenes::organ, AbominationScenes::chime), "amalgamation_organ", "organ_pipe", "organ_font", "glass_jar",
                "wind_chime");
        script("burden_and_hand", AbominationScenes::labourer, "alms_sac", "clutching_hand");
    }

    private static final float ITEM_HEIGHT = 1.25F;
    private static final Vec3  ALTAR_TOP   = new Vec3(0.5, 1.25, 0.5);
    private static final Vec3  ABOVE_ALTAR = new Vec3(0.5, 2.3, 0.5);
    private static final Vec3  ALTAR_VOID  = new Vec3(0.5, 3, 0.5);

    // When the scene's altar starts on its offerings, and how long it gives each
    private static final int ALTAR_CONSUME_FROM  = 45;
    private static final int ALTAR_CONSUME_EVERY = 16;
    private static final int ALTAR_CONSUME_TICKS = 14;

    private static final Map<Identifier, List<Scene>> BUILT = new HashMap<>();

    private ResearchScenes()
    {
    }

    private static void script(String research, Supplier<Scene> script, String... items)
    {
        scripts(research, List.of(script), items);
    }

    /** A research shown in several scenes, each on a tab of its own, in this order. */
    private static void scripts(String research, List<Supplier<Scene>> scripts, String... items)
    {
        SCRIPTS.put(id(research), List.copyOf(scripts));
        for (var item : items)
            ITEMS.put(item, id(research));
    }

    public static boolean has(Identifier research)
    {
        return SCRIPTS.containsKey(research);
    }

    /**
     * Every research that has a scene, in the order they were written.
     */
    public static Set<Identifier> researches()
    {
        return SCRIPTS.keySet();
    }

    /**
     * The research whose scene shows this item at work.
     */
    public static Optional<Identifier> forItem(Identifier item)
    {
        return item.getNamespace().equals(MODID) ? Optional.ofNullable(ITEMS.get(item.getPath())) : Optional.empty();
    }

    /** The research's first scene. */
    public static Optional<Scene> of(Identifier research)
    {
        return all(research).stream().findFirst();
    }

    /** Every scene of the research, in the order its tabs show them, none when it has no scene. */
    public static List<Scene> all(Identifier research)
    {
        var scripts = SCRIPTS.get(research);
        if (scripts == null)
            return List.of();

        var built = BUILT.get(research);
        if (built == null)
        {
            built = scripts.stream().map(Supplier::get).toList();
            BUILT.put(research, built);
        }
        return built;
    }

    static BlockState lit(BlockState state)
    {
        return state.hasProperty(BlockStateProperties.LIT) ? state.setValue(BlockStateProperties.LIT, true) : state;
    }

    static Vec3 above(BlockPos pos, float height)
    {
        return new Vec3(pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5);
    }

    static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    private static Scene altar()
    {
        var altar = BlockPos.ZERO;
        var altarState = VoidHeartBlocks.VOID_ALTAR.defaultBlockState();
        var pillarState = VoidHeartBlocks.VOID_PILLAR.defaultBlockState();

        var close = new SceneView(35, 32, 5.5F, 0.5F, 0.6F, 0.5F);
        var whole = new SceneView(35, 36, 11, 0.5F, 0.4F, 0.5F);
        var rite = new SceneView(62, 26, 11, 0.5F, 1.2F, 0.5F);

        var scene = Scene.builder(id("void_altar"))
                .floor(-4, -4, 4, 4, -1, FLOOR.defaultBlockState());

        scene.step("altar", 50, close, above(altar, 1));
        scene.place(10, altar, altarState);

        scene.step("pillars", 90, whole, above(ALTAR_PILLARS.get(3), 1));
        for (int index = 0; index < ALTAR_PILLARS.size(); index++)
        {
            scene.place(14 + index * 7, ALTAR_PILLARS.get(index), pillarState);
            scene.highlight(14 + index * 7, scene.next(), ALTAR_PILLARS.get(index));
        }

        scene.use("offerings", 90, whole, above(ALTAR_PILLARS.get(3), 1.2F));
        var offerings = new Item[] { VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.ENDER_SHARD,
                VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.ENDER_SHARD };
        var riteStep = new Scene.Moment(4, 0);
        for (int index = 0; index < ALTAR_PILLARS.size(); index++)
        {
            var pillar = ALTAR_PILLARS.get(index);
            // Each lies on its pillar until the altar has drawn the last of it in
            var drawn = new Scene.Moment(4, ALTAR_CONSUME_FROM + index * ALTAR_CONSUME_EVERY + ALTAR_CONSUME_TICKS);
            scene.flight(10 + index * 8, 10, drawn, new ItemStack(offerings[index]), above(pillar, 2.2F), above(pillar, ITEM_HEIGHT));
        }

        scene.use("catalyst", 70, close, ABOVE_ALTAR);
        var doneStep = new Scene.Moment(5, 0);
        scene.flight(14, 14, doneStep, new ItemStack(Items.ANVIL), new Vec3(0.5, 3, 0.5), ALTAR_TOP);

        scene.step("rite", 190, rite, new Vec3(0.5, 3, 0.5));
        scene.place(0, altar, lit(altarState));
        ALTAR_PILLARS.forEach(pillar -> scene.place(0, pillar, lit(pillarState)));
        scene.voidCube(0, doneStep);
        // The void gathers while the altar warms, then runs down onto what lies on it for as long as the rite lasts
        scene.particles(0, scene.at(VoidAltarTile.WARMING_TIME), SceneFx.voidGather(ALTAR_VOID));
        scene.particles(VoidAltarTile.WARMING_TIME, doneStep, SceneFx.voidThread(ALTAR_VOID, ALTAR_TOP));
        for (int index = 0; index < ALTAR_PILLARS.size(); index++)
        {
            int from = ALTAR_CONSUME_FROM + index * ALTAR_CONSUME_EVERY;
            scene.particles(from, scene.at(from + ALTAR_CONSUME_TICKS),
                    SceneFx.crumbs(new ItemStack(offerings[index]), above(ALTAR_PILLARS.get(index), ITEM_HEIGHT), ALTAR_TOP));
        }

        scene.step("result", 80, close, ABOVE_ALTAR);
        scene.place(0, altar, altarState);
        ALTAR_PILLARS.forEach(pillar -> scene.place(0, pillar, pillarState));
        // Let go as the void finishes shrinking, when the game throws it
        scene.puff(VoidAltarTile.COOLING_TIME - 1, SceneFx.voidBurst(ALTAR_VOID));
        scene.flight(30, 25, Scene.Moment.NEVER, new ItemStack(VoidHeartBlocks.SHATTER_FORGE), new Vec3(0.5, 3, 0.5), ALTAR_TOP);

        return scene.build();
    }

    private static Scene forge()
    {
        var forge = BlockPos.ZERO;
        var track = Direction.NORTH;
        var forgeState = VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z);
        var expected = ShatterForgeLayout.expected(forge, track, FORGE_TRACK_PAIRS);

        var conduits = new HashSet<BlockPos>();
        expected.stream().filter(block -> block.part() == ShatterForgeLayout.Part.CONDUIT).forEach(block -> conduits.add(block.pos()));

        var source = ShatterForgeLayout.endSlot(forge, track, FORGE_TRACK_PAIRS);

        var close = new SceneView(158, 34, 6, 0.5F, 0.7F, 0.5F);
        var whole = new SceneView(158, 38, 12, 0.5F, 0.4F, -3F);
        var craft = new SceneView(172, 36, 11, 0.5F, 0.8F, -3F);
        var end = new SceneView(158, 34, 6, 0.5F, 1, 0.5F);

        var scene = Scene.builder(id("shatter_forge"))
                .floor(-3, -8, 3, 1, -2, FLOOR.defaultBlockState());

        scene.step("forge", 50, close, above(forge, 0.9F));
        scene.place(10, forge, forgeState);

        scene.use("preview", 110, whole, above(forge, 0.9F));
        expected.forEach(block -> scene.ghost(20, scene.next(), block.pos(), ForgePreviewRender.ghostState(block, conduits)));

        scene.step("conduits", 110, whole, new Vec3(2.5, 0, -2.5));
        int conduitIndex = 0;
        for (var block : expected)
        {
            if (block.part() == ShatterForgeLayout.Part.CONDUIT)
                scene.place(10 + conduitIndex++ * 4, block.pos(), ForgePreviewRender.ghostState(block, conduits));
        }

        scene.step("monoliths", 110, whole, new Vec3(2.5, 3, -6 + 0.5));
        int monolithIndex = 0;
        for (var block : expected)
        {
            if (block.part() != ShatterForgeLayout.Part.CONDUIT && block.part() != ShatterForgeLayout.Part.PILLAR)
                scene.place(10 + monolithIndex++ * 5, block.pos(), ForgePreviewRender.ghostState(block, conduits));
        }

        scene.step("source", 50, whole, above(source, 1));
        scene.place(8, source, VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
        scene.highlight(8, scene.next(), source);

        scene.use("craft", 180, craft, above(source, 1.2F));
        var carried = scene.at(150);
        scene.flight(10, 12, carried, new ItemStack(Items.GOLD_INGOT), above(source, 2.4F), above(source, 1.2F));
        scene.place(30, forge, lit(forgeState));
        scene.place(30, source, lit(VoidHeartBlocks.VOID_PILLAR.defaultBlockState()));
        expected.stream().filter(block -> block.part() == ShatterForgeLayout.Part.CONDUIT)
                .forEach(block -> scene.place(30, block.pos(), lit(ForgePreviewRender.ghostState(block, conduits))));
        scene.beam(30, new Scene.Moment(6, 0), forge);
        // What the beam carries leaves as gold and arrives as what the forge makes of it
        scene.particles(60, carried, SceneFx.beamCrumbs(new ItemStack(Items.GOLD_INGOT), new ItemStack(VoidHeartItems.RAVENOUS_GOLD_INGOT),
                new Vec3(source.getX() + 0.5, forge.getY() + ShatterForgeTile.BEAM_HEIGHT, source.getZ() + 0.5), above(forge, ShatterForgeTile.BEAM_HEIGHT)));

        scene.step("result", 90, end, above(forge, 1.35F));
        scene.place(0, forge, forgeState);
        scene.place(0, source, VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
        expected.stream().filter(block -> block.part() == ShatterForgeLayout.Part.CONDUIT)
                .forEach(block -> scene.place(0, block.pos(), ForgePreviewRender.ghostState(block, conduits)));
        scene.flight(25, 0, Scene.Moment.NEVER, new ItemStack(VoidHeartItems.RAVENOUS_GOLD_INGOT), above(forge, 1.35F), above(forge, 1.35F));

        return scene.build();
    }

    /**
     * Joins two branches at a Beam Focus to make an echo shard, which asks for two Fiery and two Stillness: one branch starts at a Fiery collector, the
     * other carries the item from its pillar and is retuned to Stillness by a collector over its pair. The focus sends both on side by side, and the
     * pair on the forge's own track adds one plain part. The beam is resolved by the forge's rules, so the colours each run shows are the ones the game would give it.
     */
    private static Scene focus()
    {
        var forge = BlockPos.ZERO;
        var forgeState = VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z);
        // The forge's own track holds one pair, and the focus stands where its pillar would
        var main = ShatterForgeLayout.expected(forge, Direction.NORTH, 1);
        var focus = ShatterForgeLayout.endSlot(forge, Direction.NORTH, 1);
        var focusState = VoidHeartBlocks.BEAM_FOCUS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);

        // Each branch is a forge's track as seen from the focus, without the pair a forge keeps for itself
        var fiery = branch(focus, Direction.EAST);
        var still = branch(focus, Direction.WEST);
        var fieryCollector = ShatterForgeLayout.endSlot(focus, Direction.EAST, BRANCH_PAIRS).above();
        var retuner = ShatterForgeLayout.optionalCollectors(focus, Direction.WEST, BRANCH_PAIRS).getFirst();
        var source = ShatterForgeLayout.endSlot(focus, Direction.WEST, BRANCH_PAIRS);

        var trackConduits = Stream.of(main, fiery, still).flatMap(List::stream)
                .filter(block -> block.part() == ShatterForgeLayout.Part.CONDUIT).toList();
        var conduits = new HashSet<BlockPos>();
        trackConduits.forEach(block -> conduits.add(block.pos()));

        var close = new SceneView(165, 34, 7, 0.5F, 0.8F, -3.5F);
        var whole = new SceneView(168, 42, 17, 0.5F, 0.5F, -3.5F);
        var east = new SceneView(140, 36, 10, 5, 1.2F, -4);
        var west = new SceneView(205, 36, 10, -4.5F, 1.6F, -4);
        var end = new SceneView(158, 34, 6, 0.5F, 1, 0.5F);
        // From high enough to see between the monoliths, where each run shows its colours
        var above = new SceneView(172, 62, 12, 0.5F, 0.5F, -3F);

        var mergeStep = new Scene.Moment(6, 0);
        var scene = Scene.builder(id("beam_focus"))
                .floor(-8, -8, 8, 1, -2, FLOOR.defaultBlockState());

        scene.step("track", 70, whole, above(forge, 0.9F));
        scene.place(6, forge, forgeState);
        int index = 0;
        for (var block : main)
        {
            if (block.part() != ShatterForgeLayout.Part.PILLAR)
                scene.place(14 + index++, block.pos(), ForgePreviewRender.ghostState(block, conduits));
        }

        scene.step("focus", 60, close, above(focus, 0.8F));
        scene.place(10, focus, focusState);
        scene.highlight(10, scene.next(), focus);

        scene.step("branches", 110, whole, above(focus, 0.5F));
        index = 0;
        for (var block : fiery)
            scene.place(10 + index++ * 2, block.pos(), ForgePreviewRender.ghostState(block, conduits));
        index = 0;
        for (var block : still)
            scene.place(10 + index++ * 2, block.pos(), ForgePreviewRender.ghostState(block, conduits));

        scene.use("collector", 100, east, above(fieryCollector, 0.5F));
        scene.place(10, fieryCollector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
        scene.actor(10, Scene.Moment.NEVER, fieryCollector, Scene.Role.COLLECTOR);
        scene.attune(fieryCollector, EssenceRegistry.FIERY);
        scene.flight(22, 12, scene.at(46), new ItemStack(Items.LAVA_BUCKET), above(fieryCollector, 2.6F), above(fieryCollector, 1.4F));
        scene.click(34, above(fieryCollector, 1));
        scene.label(46, mergeStep, above(fieryCollector, 1.6F), Component.translatable(EssenceRegistry.FIERY.translatableName()).withColor(EnergyScenes.FIERY));

        scene.use("retune", 100, west, above(retuner, 0));
        scene.place(10, retuner, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
        scene.actor(10, Scene.Moment.NEVER, retuner, Scene.Role.COLLECTOR);
        scene.attune(retuner, EssenceRegistry.STILLNESS);
        scene.flight(22, 12, scene.at(46), new ItemStack(Items.WATER_BUCKET), above(retuner, 2.6F), above(retuner, 1.4F));
        scene.click(34, above(retuner, 1));
        scene.label(46, mergeStep, above(retuner, 1.6F), Component.translatable(EssenceRegistry.STILLNESS.translatableName()).withColor(EnergyScenes.STILLNESS));

        scene.step("source", 50, west, above(source, 1));
        scene.place(8, source, VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
        scene.highlight(8, scene.next(), source);

        var resultStep = new Scene.Moment(7, 0);
        scene.use("merge", 240, above, above(focus, 1));
        var carried = scene.at(190);
        scene.flight(10, 12, carried, new ItemStack(Items.DIAMOND), above(source, 2.4F), above(source, 1.2F));
        scene.place(30, forge, lit(forgeState));
        scene.place(30, source, lit(VoidHeartBlocks.VOID_PILLAR.defaultBlockState()));
        for (var block : trackConduits)
            scene.place(30, block.pos(), lit(ForgePreviewRender.ghostState(block, conduits)));
        scene.beam(30, resultStep, forge);
        // What each run carries, once the beam has reached it: the branches apart, then side by side past the focus
        var beamY = forge.getY() + ShatterForgeTile.BEAM_HEIGHT;
        var fieryParts = parts(2, EssenceRegistry.FIERY, EnergyScenes.FIERY);
        var stillParts = parts(2, EssenceRegistry.STILLNESS, EnergyScenes.STILLNESS);
        scene.label(70, resultStep, new Vec3(focus.getX() + 4.5, beamY + 0.6, focus.getZ() + 0.5), fieryParts.copy());
        scene.label(70, resultStep, new Vec3(focus.getX() - 1, beamY + 0.6, focus.getZ() + 0.5), stillParts.copy());
        scene.label(100, resultStep, new Vec3(0.5, beamY + 0.6, -1.5), Component.empty().append(fieryParts).append(" + ").append(stillParts).append(" + ")
                .append(Component.translatable("voidheart.scene.beam_focus.plain", 1).withColor(VoidBeamRender.UNATTUNED_COLOR)));
        // The diamond rides its own branch to the focus, then the joined beam to the forge, which makes an echo shard of it
        var atFocus = new Vec3(focus.getX() + 0.5, beamY, focus.getZ() + 0.5);
        scene.particles(70, carried, SceneFx.beamCrumbs(new ItemStack(Items.DIAMOND), new ItemStack(Items.DIAMOND),
                new Vec3(source.getX() + 0.5, beamY, source.getZ() + 0.5), atFocus));
        scene.particles(70, carried, SceneFx.beamCrumbs(new ItemStack(Items.DIAMOND), new ItemStack(Items.ECHO_SHARD), atFocus, above(forge, ShatterForgeTile.BEAM_HEIGHT)));

        scene.step("result", 80, end, above(forge, 1.35F));
        scene.place(0, forge, forgeState);
        scene.place(0, source, VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
        for (var block : trackConduits)
            scene.place(0, block.pos(), ForgePreviewRender.ghostState(block, conduits));
        scene.flight(25, 0, Scene.Moment.NEVER, new ItemStack(Items.ECHO_SHARD), above(forge, 1.35F), above(forge, 1.35F));

        return scene.build();
    }

    private static final int BRANCH_PAIRS = 2;

    private static Component parts(int amount, EssenceType aspect, int rgb)
    {
        return Component.translatable("voidheart.scene.beam_focus.parts", amount, Component.translatable(aspect.translatableName())).withColor(rgb);
    }

    /** A branch's conduits and monolith pairs, running from a focus along d, as many pairs as a forge's track of BRANCH_PAIRS holds past its own. */
    private static List<ShatterForgeLayout.Expected> branch(BlockPos focus, Direction d)
    {
        var forgePair = new HashSet<>(ShatterForgeLayout.expected(focus, d, 0));
        return ShatterForgeLayout.expected(focus, d, BRANCH_PAIRS).stream()
                .filter(block -> !forgePair.contains(block) && block.part() != ShatterForgeLayout.Part.PILLAR)
                .toList();
    }

    /**
     * Brews searing oil: the glass bottle in the mouth, sulfur and quicksilver in two crucibles, and the fiery aspect drawn up through the intake.
     * The intake sits in a gap of the floor so that the athanor and its crucibles stand on the ground, and is set first since the athanor then hides it.
     */
    private static Scene athanor()
    {
        var athanor = BlockPos.ZERO;
        var alembic = athanor.above();
        var intake = athanor.below();
        var crucibles = List.of(athanor.east(), athanor.west());
        var reagents = new Item[] { Items.SULFUR, VoidHeartItems.QUICKSILVER };

        var athanorState = VoidHeartBlocks.ATHANOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        var alembicState = VoidHeartBlocks.ALEMBIC.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        var crucibleState = VoidHeartBlocks.CRUCIBLE.defaultBlockState();

        var mouth = new Vec3(0.5, 0.45, 1.15);
        var close = new SceneView(165, 30, 5, 0.5F, 0.8F, 0.5F);
        var whole = new SceneView(160, 36, 6.5F, 0.5F, 0.6F, 0.5F);
        var below = new SceneView(160, 45, 6, 0.5F, 0, 0.5F);
        var brew = new SceneView(190, 32, 6, 0.5F, 0.7F, 0.5F);

        var scene = Scene.builder(id("athanor"))
                .floor(-3, -3, 3, -1, -1, FLOOR.defaultBlockState())
                .floor(-3, 1, 3, 3, -1, FLOOR.defaultBlockState())
                .floor(-3, 0, -1, 0, -1, FLOOR.defaultBlockState())
                .floor(1, 0, 3, 0, -1, FLOOR.defaultBlockState());

        scene.step("intake", 70, below, above(intake, 1));
        scene.place(10, intake, VoidHeartBlocks.ASPECT_INTAKE.defaultBlockState());
        scene.highlight(10, scene.next(), intake);

        scene.step("athanor", 50, close, above(athanor, 1));
        scene.place(10, athanor, athanorState);

        scene.step("alembic", 50, close, above(alembic, 1));
        scene.place(10, alembic, alembicState);
        scene.highlight(10, scene.next(), alembic);

        scene.step("crucibles", 70, whole, above(crucibles.getFirst(), 0.7F));
        for (int index = 0; index < crucibles.size(); index++)
        {
            scene.place(10 + index * 12, crucibles.get(index), crucibleState);
            scene.highlight(10 + index * 12, scene.next(), crucibles.get(index));
        }

        var brewStep = new Scene.Moment(6, 0);
        var resultStep = new Scene.Moment(7, 0);

        scene.use("base", 50, close, mouth);
        scene.flight(10, 14, resultStep, new ItemStack(Items.GLASS_BOTTLE), mouth.add(0, 1.2, 0.6), mouth);

        scene.use("reagents", 70, whole, above(crucibles.getFirst(), 0.85F));
        for (int index = 0; index < crucibles.size(); index++)
        {
            var crucible = crucibles.get(index);
            scene.flight(10 + index * 16, 12, resultStep, new ItemStack(reagents[index]), above(crucible, 2), above(crucible, 0.85F));
        }

        scene.step("brew", 160, brew, above(alembic, 1));
        scene.place(20, athanor, lit(athanorState));
        // The fire in its belly and the smoke off the alembic, where the game shows them
        scene.particles(20, resultStep, SceneFx.flame(above(athanor, 0.2F), 0.12));
        scene.particles(30, resultStep, SceneFx.smoke(above(athanor, 2)));

        scene.step("result", 80, close, mouth);
        scene.place(0, athanor, athanorState);
        scene.puff(0, SceneFx.puff(above(athanor, 2)));
        scene.flight(10, 0, Scene.Moment.NEVER, new ItemStack(VoidHeartItems.SEARING_OIL), mouth, mouth);

        return scene.build();
    }

    /**
     * Assembles an armillary from its core and base, lets its rings rise, powers it from a pylon, then searches, opens a dungeon and lets the connection fail.
     * The chart itself is a screen of its own, so the scene only shows what the rings do while it is used.
     */
    private static Scene armillary()
    {
        var core = BlockPos.ZERO;
        var base = ArmillaryLayout.base(core);
        var coreState = VoidHeartBlocks.ARMILLARY_CORE.defaultBlockState();
        var hub = new Vec3(0.5, 2.5, 0.5);

        var close = new SceneView(35, 30, 5, 0.5F, 0.5F, 0.5F);
        var whole = new SceneView(35, 38, 7.5F, 0.5F, 0.3F, 0.5F);
        var risen = new SceneView(35, 22, 7, 0.5F, 1.6F, 0.5F);
        var powered = new SceneView(35, 34, 10, -1.2F, 1, 1.2F);
        var portal = new SceneView(25, 12, 5, 0.5F, 2.2F, 0.5F);

        var scene = Scene.builder(id("armillary"))
                .floor(-5, -4, 4, 4, -1, FLOOR.defaultBlockState());

        scene.step("core", 50, close, above(core, 1));
        scene.place(10, core, coreState);

        scene.use("preview", 110, whole, above(core, 1));
        base.forEach(part -> scene.ghost(20, scene.next(), part.pos(), part.block().defaultBlockState()));

        scene.step("sides", 90, whole, above(base.getFirst().pos(), 1));
        int sides = 0;
        for (var part : base)
        {
            if (part.block() != VoidHeartBlocks.CUT_RAVENOUS_GOLD)
                continue;
            scene.place(10 + sides * 8, part.pos(), part.block().defaultBlockState());
            scene.highlight(10 + sides++ * 8, scene.next(), part.pos());
        }

        scene.step("corners", 90, whole, above(base.get(1).pos(), 1));
        int corners = 0;
        for (var part : base)
        {
            if (part.block() != VoidHeartBlocks.VOIDSTONE_CHISELED)
                continue;
            scene.place(10 + corners * 8, part.pos(), part.block().defaultBlockState());
            scene.highlight(10 + corners++ * 8, scene.next(), part.pos());
        }

        scene.step("rings", 130, risen, hub);
        scene.place(10, core, coreState.setValue(ArmillaryCoreBlock.FORMED, true));
        base.forEach(part -> scene.place(10, part.pos(), part.formed()));
        // As wide as the game scatters it, which is past the edge of the dais
        scene.puff(10, SceneFx.reshape(above(core, 0.8F), new Vec3(1.5, 0.35, 1.5)));
        scene.rings(10, core);

        scene.step("power", 110, powered, above(ARMILLARY_PYLON, 1.5F));
        scene.place(10, ARMILLARY_PYLON, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
        scene.place(30, ARMILLARY_PYLON.above(), VoidHeartBlocks.SMALL_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        scene.highlight(30, scene.next(), ARMILLARY_PYLON.above());

        scene.use("chart", 150, risen, hub);
        scene.spin(10, ArmillaryMotion.SEARCHING_SPIN, 1);

        scene.use("open", 130, risen, hub);
        scene.spin(0, ArmillaryMotion.REACHED_SPIN, 1);
        for (int pearl = 0; pearl < 3; pearl++)
            scene.flight(14 + pearl * 10, 16, scene.at(70), new ItemStack(VoidHeartItems.VOID_PEARL), new Vec3(0.5 + (pearl - 1) * 0.9, 4.2, 0.5), hub);
        scene.portal(70, ArmillaryPortalRender.themeColor(DungeonTheme.TEMPLE));
        scene.spin(70, ArmillaryMotion.STEADY_SPIN, 1);

        scene.use("cross", 90, portal, hub);

        scene.step("decay", 190, risen, hub);
        scene.falter(10, scene.at(150));

        return scene.build();
    }
}
