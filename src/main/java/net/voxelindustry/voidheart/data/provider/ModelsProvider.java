package net.voxelindustry.voidheart.data.provider;

import net.fabricmc.fabric.api.client.datagen.v1.provider.FabricModelProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.random.Weighted;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.properties.numeric.CrossbowPull;
import net.minecraft.client.renderer.item.properties.select.Charge;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.client.renderer.item.properties.select.ComponentContents;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.body.BodyContent;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.FontBlood;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganFontBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
import net.voxelindustry.voidheart.client.render.abomination.JarredAbominationItemRender;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.crystal.CrystalDatagen;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusStrongboxBlock;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.underway.UnderwayLockerBlock;
import net.voxelindustry.voidheart.common.content.rime.FrozenEffigyBlock;
import net.voxelindustry.voidheart.common.content.rime.RimeContent;
import net.voxelindustry.voidheart.common.content.rime.RimeIcicleBlock;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.BlockFamily;
import net.minecraft.data.BlockFamilies;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import com.geckolib.renderer.internal.GeckolibItemSpecialRenderer;
import net.voxelindustry.voidheart.common.content.depths.StrandPlantBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryCoreBlock;
import net.voxelindustry.voidheart.common.content.mausoleum.SarcophagusBlock;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.client.render.tormenter.MalignantTormenterItemRender;
import net.voxelindustry.voidheart.client.render.blight.BlightEdgeRender;
import net.voxelindustry.voidheart.client.render.blight.BlightSeepRender;
import net.voxelindustry.voidheart.client.render.star.StaffGlintRender;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusProp;
import net.voxelindustry.voidheart.data.VoidHeartDataGenerator;
import net.voxelindustry.voidheart.data.energy.EnergyDatagen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class ModelsProvider extends FabricModelProvider
{
    private static final int FLESH_DRAWINGS = 4;

    /**
     * Items whose model is hand-written in assets/voidheart/models/item.
     */
    private static final List<String> HAND_WRITTEN_ITEM_MODELS = List.of(
            "barnacle_nest", "funerary_orb", "void_skeleton_head", "marionette_soldier_head", "marionette_dancer_head", "marionette_jester_head", "eldritch_voidstone", "ender_shard", "experience_skull", "eye_bottle", "inventory_inserter",
            "obsidian_shard", "pocket_wall", "portal_core", "portal_frame", "portal_frame_core", "portal_interior",
            "shatter_forge", "graven_shatter_forge", "stellar_shatter_forge", "void_altar", "void_amalgam", "void_conduit", "void_heart", "void_heart_block",
            "void_monolith", "void_monolith_cap", "void_pearl", "void_pillar", "voidstone_writhing",
            "voidstone_writhing_blossom", "voidstone_writhing_maw", "void_key", "permeable_barrier_item", "knowledge_tablet", "knowledge_repository", "knowledge_column", "boundless_knowledge_column", "boundless_vessel", "coalesced_stillness", "coalesced_fiery", "coalesced_suffering", "coalesced_contravoid", "coalesced_void", "coalesced_offering", "shoulder_eye", "permeable_barrier", "beam_focus",
            "ravenous_relay", "ravenous_storage", "ravenous_storage_matrix", "cogitant", "meat_proxy", "void_loom",
            "athanor", "alembic", "crucible", "mending_altar", "dormant_treant", "blessed_cradle", "rune_pedestal"
    );

    /**
     * A cube cut to the table height, hand-written in assets/voidheart/models/block.
     */
    // A layer two pixels deep, as vanilla's lowest snow
    private static final ModelTemplate CRUST_TEMPLATE = new ModelTemplate(
            Optional.of(Identifier.withDefaultNamespace("block/snow_height2")), Optional.empty(), TextureSlot.TEXTURE, TextureSlot.PARTICLE);
    private static final ModelTemplate OCULUS_TABLE_TEMPLATE = new ModelTemplate(
            Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_oculus_table")), Optional.empty(),
            TextureSlot.TOP, TextureSlot.SIDE, TextureSlot.BOTTOM);
    private static final ModelTemplate OCULUS_TABLE_BORDER_TEMPLATE = new ModelTemplate(
            Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_oculus_table_border")), Optional.of("_border"),
            TextureSlot.SIDE);
    private static final ModelTemplate OCULUS_TABLE_ITEM_TEMPLATE = new ModelTemplate(
            Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_oculus_table_inventory")), Optional.of("_inventory"),
            TextureSlot.TOP, TextureSlot.SIDE, TextureSlot.BOTTOM);

    private static final TextureSlot GROWTH_PATCH  = TextureSlot.create("patch");
    private static final TextureSlot GROWTH_FRINGE = TextureSlot.create("fringe");
    /** A far place's growth: a sheet against the face it clings to, with two rows of fronds leaning out of it. */
    private static final ModelTemplate PLACE_GROWTH_TEMPLATE = new ModelTemplate(
            Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_place_growth")), Optional.empty(), GROWTH_PATCH, GROWTH_FRINGE);

    /** A stain lying flat against the face it was spilled on. */
    private static final ModelTemplate INK_STAIN_TEMPLATE = new ModelTemplate(
            Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_ink_stain")), Optional.empty(), GROWTH_PATCH);

    /** The faint stains, far out along a trail, give off a little light of their own so the trail's start is not lost in the dark. */
    private static final ModelTemplate GLOWING_INK_STAIN_TEMPLATE = new ModelTemplate(
            Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_ink_stain_glowing")), Optional.empty(), GROWTH_PATCH);
    private static final int INK_STAIN_SHAPES = 4;

    private static final ModelTemplate SURFACE_GROWTH_TEMPLATE = new ModelTemplate(
            Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_surface_growth")), Optional.empty(), TextureSlot.CROSS);

    /**
     * The skin a 3D flask model reads its liquid, glass and cork from, hand-written templates in assets/voidheart/models/item/flask.
     */
    private static final TextureSlot FLASK_SKIN = TextureSlot.create("skin");
    private static final TextureSlot CREEP_STRANDS = TextureSlot.create("creep");
    private static final TextureSlot CREEP_BACK    = TextureSlot.create("back");
    /** The flesh spilled over a pipe block, laid a tenth of a pixel out from its three pipes. */
    private static final ModelTemplate PIPE_CREEP    = new ModelTemplate(Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/organ_pipe_creep")), Optional.empty(),
            CREEP_STRANDS, TextureSlot.PARTICLE);
    private static final ModelTemplate CONSOLE_CREEP = new ModelTemplate(Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/amalgamation_organ_creep")), Optional.empty(),
            TextureSlot.TOP, TextureSlot.SIDE, TextureSlot.FRONT, CREEP_BACK, TextureSlot.PARTICLE);
    private static final int[] PIPE_CREEP_WEIGHTS = { 3, 3, 2 };

    private BlockModelGenerators generator;

    public ModelsProvider(FabricPackOutput output)
    {
        super(output);
    }

    @Override
    public void generateBlockStateModels(BlockModelGenerators generator)
    {
        this.generator = generator;

        BlockFamilies.getAllFamilies().filter(VoidHeartDataGenerator::isVoidHeartFamily).filter(BlockFamily::shouldGenerateModel).forEach(family ->
                generator.family(family.getBaseBlock()).generateFor(family));

        registerPillar(VoidHeartBlocks.VOIDSTONE_PILLAR);
        registerPillarSlab(VoidHeartBlocks.VOIDSTONE_PILLAR, VoidHeartBlocks.VOIDSTONE_PILLAR_SLAB);
        registerPillarStairs(VoidHeartBlocks.VOIDSTONE_PILLAR, VoidHeartBlocks.VOIDSTONE_PILLAR_STAIRS);

        registerPillar(VoidHeartBlocks.VOIDSTONE_WEATHERED_PILLAR);
        registerPillar(VoidHeartBlocks.LEY_MENHIR);
        registerShroudGate();
        registerMausoleum();
        registerSinAnvils();

        CrystalDatagen.bundleModels(generator);
        net.voxelindustry.voidheart.common.content.allicium.AlliciumDatagen.blockModels(generator);

        registerArmillaryCore();
        // GeckoLib draws the collector, its block model only gives the texture its breaking dust is made of
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(VoidHeartBlocks.RAVENOUS_COLLECTOR, plainVariant(
                ModelTemplates.PARTICLE_ONLY.create(VoidHeartBlocks.RAVENOUS_COLLECTOR, TextureMapping.particle(VoidHeartBlocks.RAVENOUS_COLLECTOR), generator.modelOutput))));
        generator.createTrivialCube(VoidHeartBlocks.VOIDSTONE_CHISELED);
        fleshVariants(generator, VoidHeartBlocks.VILE_FLESH);
        fleshVariants(generator, VoidHeartBlocks.VILE_FLESH_BRUISED);
        InvasionDatagen.blockModels(generator);
        registerOculusTable(VoidHeartBlocks.OCULUS_TABLE);
        registerBeholder(VoidHeartBlocks.BEHOLDER);

        registerDepths();
        registerRime();
        MonasteryModels.generate(generator);
        GlassedModels.generate(generator);
        SaltPitsModels.generate(generator);
        ShoresModels.generate(generator);
        PalatineModels.generate(generator);
        GeodeModels.generate(generator);
        TheatreModels.generate(generator);
        FoundryModels.generate(generator);
        PalaceModels.generate(generator);
        DaedalusHazardModels.generate(generator);
        CathedralModels.generate(generator);
        StainedGlassModels.generate(generator);
        VoidTempleModels.generate(generator);
        ForestModels.generate(generator);
        MycosisModels.generate(generator);
        registerAthanor();
        registerAbominations();
        registerDaedalusDecor();
        registerRepairAndDoor();
        EnergyDatagen.blockModels(generator);
        UnderwayPropModels.generate(generator);
        UnderwayTrophyModels.generate(generator);
        AtelierModels.generate(generator);
        OverworldModels.generate(generator);
        AtelierPropModels.generate(generator);
        GreatStorageModels.generate(generator);
    }

    /**
     * The mending altar is the void altar's shape in amber, hand-written as children of its model. The void door is a vanilla door with its own textures.
     */
    private void registerRepairAndDoor()
    {
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(VoidHeartBlocks.MENDING_ALTAR)
                .with(BlockModelGenerators.createBooleanModelDispatch(BlockStateProperties.LIT,
                        plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.MENDING_ALTAR, "_lit")),
                        plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.MENDING_ALTAR)))));
        generator.createDoor(VoidHeartBlocks.VOID_DOOR);
        // The void door's look in see-through violet, its chunk layer is translucent from its textures
        generator.createDoor(VoidHeartBlocks.RIFT_ENTRY);
    }

    private void registerDaedalusDecor()
    {
        generator.createTrivialCube(VoidHeartBlocks.BRONZE_INLAID_VOIDSTONE);
        generator.createTrivialCube(VoidHeartBlocks.IRON_INLAID_VOIDSTONE);
        generator.createTrivialCube(VoidHeartBlocks.VOIDSTONE_ENGRAVED_GEAR);
        generator.createTrivialCube(VoidHeartBlocks.VOIDSTONE_ENGRAVED_EYE);
        generator.createTrivialCube(VoidHeartBlocks.CAGED_LAMP_AMBER);
        generator.createTrivialCube(VoidHeartBlocks.CAGED_LAMP_TEAL);
        generator.createTrivialCube(VoidHeartBlocks.CAGED_LAMP_PALE);

        for (var rug : List.of(VoidHeartBlocks.UMBRAL_RUG, VoidHeartBlocks.VIOLET_RUG, VoidHeartBlocks.TEAL_RUG))
            generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(rug, plainVariant(TexturedModel.CARPET.create(rug, generator.modelOutput))));

        // Shelves end in polished voidstone, as vanilla ones end in planks
        for (var shelf : List.of(VoidHeartBlocks.VOIDSTONE_BOOKSHELF, VoidHeartBlocks.RUINED_VOIDSTONE_BOOKSHELF))
        {
            var textures = TextureMapping.column(TextureMapping.getBlockTexture(shelf), TextureMapping.getBlockTexture(VoidHeartBlocks.VOIDSTONE_POLISHED));
            generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(shelf, plainVariant(ModelTemplates.CUBE_COLUMN.create(shelf, textures, generator.modelOutput))));
        }
    }

    /**
     * Flesh comes in several drawings picked at random, which share their folds so any two meet without a seam. None is turned, since a turned
     * drawing would no longer meet its neighbours.
     */
    private static void fleshVariants(BlockModelGenerators generator, Block block)
    {
        var variants = new ArrayList<Variant>();
        Identifier first = null;
        for (int drawing = 0; drawing < FLESH_DRAWINGS; drawing++)
        {
            var textures = TextureMapping.cube(TextureMapping.getBlockTexture(block, "_" + drawing));
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + drawing, textures, generator.modelOutput);
            if (first == null)
                first = model;
            variants.add(BlockModelGenerators.plainModel(model));
        }
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.variants(variants.toArray(Variant[]::new))));
        generator.registerSimpleItemModel(block, first);
    }

    /**
     * The core and alembic turn to face whoever placed them, the core glowing once lit. Their shapes and the crucible's are hand-written.
     */
    /**
     * The organ's console turns to face whoever placed it. Its pipes run across their row, the lowest of a column showing the mouth, and its font is a
     * plain basin; both shapes are hand-written.
     */
    private void registerAbominations()
    {
        var organ = AbominationContent.AMALGAMATION_ORGAN;
        var console = TexturedModel.ORIENTABLE_ONLY_TOP.create(organ, generator.modelOutput);
        var consoleState = MultiPartGenerator.multiPart(organ);
        for (var facing : net.minecraft.core.Direction.Plane.HORIZONTAL)
            consoleState.with(BlockModelGenerators.condition().term(AmalgamationOrganBlock.FACING, facing), plainVariant(console).with(yRotation(facing)));
        for (int creep = 1; creep <= OrganLayout.MAX_CREEP; creep++)
        {
            var textures = new TextureMapping()
                    .put(TextureSlot.TOP, creepTexture("amalgamation_organ_creep_" + creep + "_top"))
                    .put(TextureSlot.SIDE, creepTexture("amalgamation_organ_creep_" + creep + "_side"))
                    .put(TextureSlot.FRONT, creepTexture("amalgamation_organ_creep_" + creep + "_front"))
                    .put(CREEP_BACK, creepTexture("amalgamation_organ_creep_" + creep + "_back"))
                    .put(TextureSlot.PARTICLE, creepTexture("amalgamation_organ_creep_" + creep + "_side"));
            var overlay = CONSOLE_CREEP.createWithSuffix(organ, "_creep_" + creep, textures, generator.modelOutput);
            for (var facing : net.minecraft.core.Direction.Plane.HORIZONTAL)
                consoleState.with(BlockModelGenerators.condition().term(AmalgamationOrganBlock.FACING, facing).term(AmalgamationOrganBlock.CREEP, creep),
                        plainVariant(overlay).with(yRotation(facing)));
        }
        generator.blockStateOutput.accept(consoleState);
        generator.registerSimpleItemModel(organ, console);

        // Over each grade's hand-written pipe hangs one of a few strand layouts at random, its mouth's slit kept clear
        var creepModels = new java.util.HashMap<String, Identifier>();
        for (int creep = 1; creep <= OrganLayout.MAX_CREEP; creep++)
            for (int variant = 0; variant < PIPE_CREEP_WEIGHTS.length; variant++)
                for (var mouthed : new boolean[] { false, true })
                {
                    var name = "organ_pipe_creep_" + creep + "_" + variant + (mouthed ? "_mouth" : "");
                    var textures = new TextureMapping().put(CREEP_STRANDS, creepTexture(name)).put(TextureSlot.PARTICLE, creepTexture(name));
                    creepModels.put(name, PIPE_CREEP.create(Identifier.fromNamespaceAndPath(MODID, "block/" + name), textures, generator.modelOutput));
                }
        for (var pipe : java.util.List.of(AbominationContent.ORGAN_PIPE, AbominationContent.SINEWED_ORGAN_PIPE, AbominationContent.MARROWED_ORGAN_PIPE))
        {
            var shaft = ModelLocationUtils.getModelLocation(pipe);
            var mouth = ModelLocationUtils.getModelLocation(pipe, "_mouth");
            var state = MultiPartGenerator.multiPart(pipe);
            for (var axis : new net.minecraft.core.Direction.Axis[] { net.minecraft.core.Direction.Axis.X, net.minecraft.core.Direction.Axis.Z })
                for (var mouthed : new boolean[] { false, true })
                {
                    var turn = axis == net.minecraft.core.Direction.Axis.Z ? BlockModelGenerators.Y_ROT_90 : BlockModelGenerators.NOP;
                    state.with(BlockModelGenerators.condition().term(OrganPipeBlock.AXIS, axis).term(OrganPipeBlock.MOUTH, mouthed),
                            plainVariant(mouthed ? mouth : shaft).with(turn));
                    for (int creep = 1; creep <= OrganLayout.MAX_CREEP; creep++)
                    {
                        int level = creep;
                        var strands = new ArrayList<Weighted<Variant>>();
                        for (int variant = 0; variant < PIPE_CREEP_WEIGHTS.length; variant++)
                            strands.add(new Weighted<>(new Variant(creepModels.get("organ_pipe_creep_" + level + "_" + variant + (mouthed ? "_mouth" : ""))),
                                    PIPE_CREEP_WEIGHTS[variant]));
                        state.with(BlockModelGenerators.condition().term(OrganPipeBlock.AXIS, axis).term(OrganPipeBlock.MOUTH, mouthed).term(OrganPipeBlock.CREEP, creep),
                                new MultiVariant(WeightedList.of(strands)).with(turn));
                    }
                }
            registerOrganCase(state);
            generator.blockStateOutput.accept(state);
        }
        generator.createTrivialCube(AbominationContent.KNITTED_FLESH_BLOCK);
        generator.createTrivialCube(AbominationContent.KNEADED_EARTH_BLOCK);

        registerOrganFont();

        // The wind chime's post and crook are hand-written, its ring and tubes drawn by its renderer; its item is a flat picture of the whole
        var chime = AbominationContent.WIND_CHIME;
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(chime)
                .with(PropertyDispatch.initial(WindChimeBlock.HALF)
                        .select(DoubleBlockHalf.LOWER, plainVariant(ModelLocationUtils.getModelLocation(chime, "_lower")))
                        .select(DoubleBlockHalf.UPPER, plainVariant(ModelLocationUtils.getModelLocation(chime, "_upper"))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleFlatItemModel(chime.asItem());

        // A filled jar shows its creature inside the glass
        var jar = itemModel("glass_jar");
        generator.itemModelOutput.accept(AbominationContent.GLASS_JAR, ItemModelUtils.conditional(
                ItemModelUtils.hasComponent(VoidHeartDataComponents.JARRED),
                ItemModelUtils.composite(ItemModelUtils.specialModel(jar, new JarredAbominationItemRender.Unbaked()), ItemModelUtils.plainModel(jar)),
                ItemModelUtils.plainModel(jar)));
    }

    private void registerAthanor()
    {
        var idle = plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.ATHANOR));
        var lit = plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.ATHANOR, "_lit"));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(VoidHeartBlocks.ATHANOR)
                .with(PropertyDispatch.initial(BlockStateProperties.LIT).select(false, idle).select(true, lit))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));

        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(VoidHeartBlocks.ALEMBIC,
                        plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.ALEMBIC)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));

        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(VoidHeartBlocks.CRUCIBLE,
                plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.CRUCIBLE))));

        var intakeTextures = new TextureMapping()
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(VoidHeartBlocks.ASPECT_INTAKE, "_side"))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(VoidHeartBlocks.VOIDSTONE_BRICKS))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(VoidHeartBlocks.ASPECT_INTAKE, "_top"));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(VoidHeartBlocks.ASPECT_INTAKE,
                plainVariant(ModelTemplates.CUBE_BOTTOM_TOP.create(VoidHeartBlocks.ASPECT_INTAKE, intakeTextures, generator.modelOutput))));

        var plinth = net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent.COALESCING_PLINTH;
        var plinthTextures = new TextureMapping()
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(plinth, "_side"))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(VoidHeartBlocks.VOIDSTONE_POLISHED))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(plinth, "_top"));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(plinth,
                plainVariant(ModelTemplates.CUBE_BOTTOM_TOP.create(plinth, plinthTextures, generator.modelOutput))));

        var gravingTextures = new TextureMapping()
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(RuneContent.GRAVING_TABLE, "_side"))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(VoidHeartBlocks.VOIDSTONE_BRICKS))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(RuneContent.GRAVING_TABLE, "_top"));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(RuneContent.GRAVING_TABLE,
                plainVariant(ModelTemplates.CUBE_BOTTOM_TOP.create(RuneContent.GRAVING_TABLE, gravingTextures, generator.modelOutput))));
    }

    /**
     * Alone it's a plain cube, and once formed the middle of the base's hand-written model.
     */
    private void registerArmillaryCore()
    {
        var core = VoidHeartBlocks.ARMILLARY_CORE;
        var idle = plainVariant(TexturedModel.CUBE_BOTTOM_TOP.create(core, generator.modelOutput));
        var formed = plainVariant(ModelLocationUtils.getModelLocation(core, "_formed"));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(core)
                .with(PropertyDispatch.initial(ArmillaryCoreBlock.FORMED).select(false, idle).select(true, formed)));
    }

    private void registerRime()
    {
        generator.createTrivialCube(RimeContent.RIME_STONE);
        generator.createTrivialCube(RimeContent.CHISELED_RIME_STONE);
        generator.createTrivialCube(RimeContent.POLISHED_RIME_STONE);
        generator.createTrivialCube(RimeContent.RIME_FLAGSTONES);
        generator.createTrivialCube(RimeContent.VOID_ICE);
        var frosted = new TextureMapping()
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(RimeContent.FROSTED_RIME_STONE_BRICKS))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(RimeContent.FROSTED_RIME_STONE_BRICKS, "_top"))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(RimeContent.RIME_STONE_BRICKS));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(RimeContent.FROSTED_RIME_STONE_BRICKS,
                plainVariant(ModelTemplates.CUBE_BOTTOM_TOP.create(RimeContent.FROSTED_RIME_STONE_BRICKS, frosted, generator.modelOutput))));
        registerPillar(RimeContent.RIME_STONE_PILLAR);
        var crust = new TextureMapping()
                .put(TextureSlot.TEXTURE, TextureMapping.getBlockTexture(RimeContent.RIME_CRUST))
                .put(TextureSlot.PARTICLE, TextureMapping.getBlockTexture(RimeContent.RIME_CRUST));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(RimeContent.RIME_CRUST,
                plainVariant(CRUST_TEMPLATE.create(RimeContent.RIME_CRUST, crust, generator.modelOutput))));
        registerRimeHazards();
        registerGlebe();
        // A potted plant's pot is hand-written, and drawn by its entity alone
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_POT_BLOCK,
                plainVariant(ModelLocationUtils.getModelLocation(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_POT_BLOCK))));
    }

    /**
     * A glebe's cells, each drawn as its growth in {@link net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage}, in several shapes turned at
     * random: carpets of leaf rosettes over their litter, stalks of cane and fronds crowned at their tops, creepers of vines and leaves on each side they
     * cling to, canopies of fronds over their mat, and roots of threaded soil with a bulb breaking it. Their leaves and bodies are tinted by their feed,
     * what a ripe one yields by its yield; the weed is a cross, and so is the Trellis, a bower's vines and dew hung on it.
     */
    private void registerGlebe()
    {
        var carpet = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_CARPET;
        glebeCells(carpet, yield -> GLEBE_TURNS, (stage, shape, allele, great) ->
        {
            var model = glebeCellModel("voidheart:block/glebe_carpet_" + stage + "_" + (shape % 2), List.of());
            appendFoliage(model, great ? greatOr(allele, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.bloomCarpet(shape), net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.greatCarpet(shape)) : net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.carpet(stage, shape, allele));
            return model;
        }, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::oddCarpet, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::carpetMarks);

        // A stalk's segment by its stage, its yield once ripe and whether it tops its column, its foot undergrown where a carpet borders it
        var stalk = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_STALK;
        var stalkParts = MultiPartGenerator.multiPart(stalk);
        int yields = net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.BLOOM + 1;
        for (boolean top : new boolean[] { false, true })
            for (int stage = 0; stage <= 2; stage++)
                for (int yield = stage < 2 ? -1 : 0; yield < (stage < 2 ? 0 : yields); yield++)
                {
                    int grown = stage;
                    boolean topped = top;
                    var condition = BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.STAGE, stage).term(net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock.TOP, top);
                    if (yield >= 0)
                        condition = condition.term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.YIELD, yield);
                    stalkParts.with(condition, glebeGrowth(stalk, top ? "_top" : "", stage, Math.max(yield, 0), GLEBE_TURNS, (shape, allele, great) ->
                    {
                        var model = glebeCellModel("voidheart:block/glebe_blades", List.of());
                        // A great head its stalk has outgrown juts from its node as any other
                        appendFoliage(model, great && topped ? greatOr(allele, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.bloomStalk(shape), net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.greatStalk(shape)) : net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.stalk(grown, shape, allele, topped));
                        return model;
                    }));
                }
        for (boolean top : new boolean[] { false, true })
            for (int stage = 1; stage <= 2; stage++)
            {
                int grown = stage;
                stalkParts.with(glebeMarked(stage, yield -> true).term(net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock.TOP, top), glebeMarks(stalk, (top ? "_top" : "") + "_marks_" + stage, GLEBE_TURNS,
                        (shape, temper) -> net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.stalkMarks(grown, shape, top, temper)));
            }
        stalkParts.with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.UNDERGROWN, true), undergrowth());
        stalkParts.with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.ODD, true), oddShoot(stalk, "", GLEBE_TURNS, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::oddStalk));
        stalkParts.with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.ODD, true).term(net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock.TOP, true),
                oddShoot(stalk, "_top", GLEBE_TURNS, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::oddStalkTop));
        generator.blockStateOutput.accept(stalkParts);

        var canopy = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_CANOPY;
        // A burr hangs where its strike falls from, so a cell with one is never turned
        glebeCells(canopy, yield -> glebeHeaded(yield) ? List.of(BlockModelGenerators.NOP) : GLEBE_TURNS, (stage, shape, allele, great) ->
        {
            var model = glebeCellModel("voidheart:block/glebe_canopy_" + stage + "_" + (shape % 2), List.of());
            appendFoliage(model, great ? greatOr(allele, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.bloomCanopy(shape), net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.greatCanopy(shape)) : net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.canopy(stage, shape, allele));
            return model;
        }, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::oddCanopy, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::canopyMarks);

        // A root's soil, threaded, with its growth breaking it; the soil's faces cull against what covers them
        var root = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_ROOT;
        glebeCells(root, yield -> GLEBE_TURNS, (stage, shape, allele, great) ->
        {
            int v = shape % 2;
            var layers = List.of(
                    GlebeLayer.cube("voidheart:block/glebe_root_dirt_top_" + v, "voidheart:block/glebe_root_dirt_side_" + v, "minecraft:block/dirt", -1),
                    GlebeLayer.cube("voidheart:block/glebe_root_top_" + stage + "_" + v, "voidheart:block/glebe_root_side_" + stage + "_" + v, null, 0));
            var model = glebeCellModel("voidheart:block/glebe_root_dirt_side_" + v, layers);
            for (var element : model.getAsJsonArray("elements"))
                for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet())
                    face.getValue().getAsJsonObject().addProperty("cullface", face.getKey());
            appendFoliage(model, great ? greatOr(allele, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.bloomRoot(shape), net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.greatRoot(shape)) : net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.rootGrowth(stage, shape, allele));
            return model;
        }, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::oddRoot, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::rootMarks);

        // A creeper's mat on each side it clings to: the wall's drawn on the north wall and turned to the others, the ceiling's of its own
        var creeper = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_CREEPER;
        var creeperParts = MultiPartGenerator.multiPart(creeper);
        int yieldCount = yields;
        for (var face : net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.CLINGS)
        {
            boolean ceiling = face == net.minecraft.core.Direction.UP;
            var turn = switch (face)
            {
                case EAST -> BlockModelGenerators.Y_ROT_90;
                case SOUTH -> BlockModelGenerators.Y_ROT_180;
                case WEST -> BlockModelGenerators.Y_ROT_270;
                default -> BlockModelGenerators.NOP;
            };
            for (int stage = 0; stage <= 2; stage++)
                for (int yield = stage < 2 ? -1 : 0; yield < (stage < 2 ? 0 : yieldCount); yield++)
                {
                    int grown = stage;
                    java.util.function.Supplier<net.minecraft.client.data.models.blockstates.ConditionBuilder> clinging = () -> BlockModelGenerators.condition()
                            .term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.STAGE, grown).term(net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.FACES.get(face), true);
                    GlebeShape growth = (shape, allele, great) ->
                    {
                        var model = glebeCellModel("voidheart:block/glebe_creeper_" + grown + "_" + (shape % 2), List.of());
                        appendFoliage(model, great ? ceiling ? greatOr(allele, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.bloomCreeperCeiling(shape), net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.greatCreeperCeiling(shape))
                                : greatOr(allele, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.bloomCreeperWall(shape), net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.greatCreeperWall(shape))
                                : ceiling ? net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.creeperCeiling(grown, shape, allele) : net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.creeperWall(grown, shape, allele));
                        return model;
                    };
                    var kind = ceiling ? "_ceiling" : "_wall";
                    var grownMat = glebeGrowth(creeper, kind, stage, Math.max(yield, 0), List.of(turn), growth);
                    if (yield < 0)
                        creeperParts.with(clinging.get(), grownMat);
                    else if (!glebeHeaded(yield))
                        creeperParts.with(clinging.get().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.YIELD, yield), grownMat);
                    else
                    {
                        // A head coils on the first side its cell clings to alone, the others bare, so it shows one burr
                        var head = clinging.get().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.YIELD, yield);
                        for (var before : net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.CLINGS)
                        {
                            if (before == face)
                                break;
                            var bare = clinging.get().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.YIELD, yield).term(net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.FACES.get(before), true);
                            for (var earlier : net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.CLINGS)
                            {
                                if (earlier == before)
                                    break;
                                bare = bare.term(net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.FACES.get(earlier), false);
                            }
                            creeperParts.with(bare, glebeGrowth(creeper, kind, stage, 0, List.of(turn), growth));
                            head = head.term(net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.FACES.get(before), false);
                        }
                        creeperParts.with(head, grownMat);
                    }
                }
            for (int stage = 1; stage <= 2; stage++)
            {
                int grown = stage;
                creeperParts.with(glebeMarked(stage, yield -> true).term(net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.FACES.get(face), true),
                        glebeMarks(creeper, (ceiling ? "_ceiling" : "_wall") + "_marks_" + stage, List.of(turn), (shape, temper) -> ceiling
                                ? net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.creeperCeilingMarks(grown, shape, temper) : net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.creeperWallMarks(grown, shape, temper)));
            }
            // A sport's shoot stands on the first side its cell clings to alone, as a head does
            var odd = BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.ODD, true).term(net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.FACES.get(face), true);
            for (var before : net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.CLINGS)
            {
                if (before == face)
                    break;
                odd = odd.term(net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock.FACES.get(before), false);
            }
            creeperParts.with(odd, oddShoot(creeper, ceiling ? "_ceiling" : "_wall", List.of(turn),
                    ceiling ? net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::oddCreeperCeiling : net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage::oddCreeperWall));
        }
        creeperParts.with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.UNDERGROWN, true),
                undergrowth());
        generator.blockStateOutput.accept(creeperParts);

        // The canopy's trunk: a post of pale bark tinted by its feed, its rings showing at its ends, ridged and wound with a root that runs on unbroken from
        // segment to segment, so never turned
        var trunk = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_TRUNK;
        var trunkModel = ModelLocationUtils.getModelLocation(trunk);
        var trunkFaces = new java.util.EnumMap<net.minecraft.core.Direction, String>(net.minecraft.core.Direction.class);
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
            trunkFaces.put(side, "voidheart:block/glebe_trunk_side");
        trunkFaces.put(net.minecraft.core.Direction.UP, "voidheart:block/glebe_trunk_end");
        trunkFaces.put(net.minecraft.core.Direction.DOWN, "voidheart:block/glebe_trunk_end");
        // The top segment's post runs on into the canopy's block, up to the underside of its roof
        var trunkTopModel = ModelLocationUtils.getModelLocation(trunk, "_top");
        var trunkJson = glebeCellModel("voidheart:block/glebe_trunk_side",
                List.of(new GlebeLayer(new float[] { 5, 0, 5 }, new float[] { 11, 16, 11 }, trunkFaces, 0)));
        var trunkSides = new java.util.EnumMap<>(trunkFaces);
        trunkSides.remove(net.minecraft.core.Direction.UP);
        var trunkUpper = new java.util.EnumMap<>(trunkFaces);
        trunkUpper.remove(net.minecraft.core.Direction.DOWN);
        var trunkTopJson = glebeCellModel("voidheart:block/glebe_trunk_side",
                List.of(new GlebeLayer(new float[] { 5, 0, 5 }, new float[] { 11, 16, 11 }, trunkSides, 0),
                        new GlebeLayer(new float[] { 5, 16, 5 }, new float[] { 11, 30, 11 }, trunkUpper, 0)));
        // Above its own block the bark takes the same columns as below and the texture's upper rows, rather than reading off the sprite
        for (var face : trunkTopJson.getAsJsonArray("elements").get(1).getAsJsonObject().getAsJsonObject("faces").entrySet())
        {
            var uv = new com.google.gson.JsonArray();
            boolean end = face.getKey().equals("up");
            for (float value : end ? new float[] { 5, 5, 11, 11 } : new float[] { 5, 2, 11, 16 })
                uv.add(value);
            face.getValue().getAsJsonObject().add("uv", uv);
        }
        appendFoliage(trunkJson, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.trunk());
        appendFoliage(trunkTopJson, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.trunk());
        generator.modelOutput.accept(trunkModel, () -> trunkJson);
        generator.modelOutput.accept(trunkTopModel, () -> trunkTopJson);
        // What its top gathers swells it, over its own post
        var swollenModel = ModelLocationUtils.getModelLocation(trunk, "_swollen");
        var swollenJson = glebeCellModel("voidheart:block/glebe_trunk_side", List.of());
        appendFoliage(swollenJson, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.swollenTrunk());
        generator.modelOutput.accept(swollenModel, () -> swollenJson);
        generator.blockStateOutput.accept(MultiPartGenerator.multiPart(trunk)
                .with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.TOP, false), plainVariant(trunkModel))
                .with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.TOP, true), plainVariant(trunkTopModel))
                .with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.TOP, true)
                        .term(net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.SWOLLEN, true), plainVariant(swollenModel))
                .with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.UNDERGROWN, true), undergrowth()));
        // A thicket's briars are drawn by its tile's renderer; its model only gives it its crumbs
        var thicket = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_THICKET;
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(thicket,
                plainVariant(ModelTemplates.PARTICLE_ONLY.create(thicket, TextureMapping.particle(thicket), generator.modelOutput))));
        // Drawn by VerdureModel, by its strain and what it lies on
        var verdure = net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures.VERDURE;
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(verdure,
                plainVariant(ModelTemplates.PARTICLE_ONLY.create(verdure, TextureMapping.particle(verdure), generator.modelOutput))));
        crossOr(generator, net.voxelindustry.voidheart.common.content.glebe.GlebeContent.VOID_WEED,
                net.voxelindustry.voidheart.common.content.glebe.VoidWeedBlock.CHARGED, "_charged");
        var hedge = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.HEDGE_CROSS;
        var hedges = new ArrayList<Variant>();
        for (int shape = 0; shape < net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.SHAPES; shape++)
        {
            var location = ModelLocationUtils.getModelLocation(hedge, "_" + shape);
            var json = glebeCellModel("voidheart:block/glebe_carpet_2_" + (shape % 2), List.of());
            appendFoliage(json, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.hedgeCross(shape));
            generator.modelOutput.accept(location, () -> json);
            for (var turn : GLEBE_TURNS)
                hedges.add(plainModel(location).with(turn));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(hedge, BlockModelGenerators.variants(hedges.toArray(Variant[]::new))));
        for (var growth : net.voxelindustry.voidheart.common.content.glebe.GlebeContent.PLACE_GROWTHS.values())
        {
            PLACE_GROWTH_TEMPLATE.create(growth, new TextureMapping().put(GROWTH_PATCH, TextureMapping.getBlockTexture(growth))
                    .put(GROWTH_FRINGE, TextureMapping.getBlockTexture(growth, "_fringe")), generator.modelOutput);
            generator.createMultifaceBlockStates(growth);
        }
        for (var stain : List.of(VoidHeartBlocks.INK_STAIN_FAINT, VoidHeartBlocks.INK_STAIN, VoidHeartBlocks.INK_STAIN_POOLED))
            registerInkStain(generator, stain, stain == VoidHeartBlocks.INK_STAIN_FAINT ? GLOWING_INK_STAIN_TEMPLATE : INK_STAIN_TEMPLATE);
        var trellis = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.TRELLIS;
        var bloom = net.voxelindustry.voidheart.common.content.glebe.TrellisBlock.BLOOM;
        var dew = net.voxelindustry.voidheart.common.content.glebe.TrellisBlock.DEW;
        var vines = ModelLocationUtils.getModelLocation(trellis, "_bower");
        var vinesJson = glebeCellModel("voidheart:block/trellis", List.of());
        appendFoliage(vinesJson, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.bowerVines());
        generator.modelOutput.accept(vines, () -> vinesJson);
        var parts = MultiPartGenerator.multiPart(trellis)
                .with(BlockModelGenerators.condition().term(CovenantLook.COVENANT, false),
                        plainVariant(ModelTemplates.CROSS.create(trellis, TextureMapping.cross(trellis), generator.modelOutput)))
                .with(BlockModelGenerators.condition().term(CovenantLook.COVENANT, true), plainVariant(ModelTemplates.CROSS.createWithSuffix(trellis, "_covenant",
                        TextureMapping.cross(TextureMapping.getBlockTexture(trellis, "_covenant")), generator.modelOutput)))
                .with(BlockModelGenerators.condition().negatedTerm(bloom, net.voxelindustry.voidheart.common.content.glebe.BowerBloom.NONE), plainVariant(vines));
        for (int drop = 0; drop < net.voxelindustry.voidheart.common.content.glebe.GlebeBalance.DEW_HOLDS; drop++)
        {
            var hung = ModelLocationUtils.getModelLocation(trellis, "_dew_" + drop);
            var hungJson = glebeCellModel("voidheart:block/trellis", List.of());
            appendFoliage(hungJson, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.bowerDew(drop));
            generator.modelOutput.accept(hung, () -> hungJson);
            int least = drop + 1;
            var held = dew.getPossibleValues().stream().filter(drops -> drops > least).toArray(Integer[]::new);
            parts.with(BlockModelGenerators.condition().term(dew, least, held), plainVariant(hung));
        }
        generator.blockStateOutput.accept(parts);
        generator.registerSimpleFlatItemModel(trellis);

        var bench = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GRAFTING_BENCH;
        var benchTextures = new TextureMapping()
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(bench, "_top"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(bench, "_side"))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(VoidHeartBlocks.VOIDSTONE_POLISHED));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(bench,
                plainVariant(ModelTemplates.CUBE_BOTTOM_TOP.create(bench, benchTextures, generator.modelOutput))));
    }

    /**
     * A stain takes one of its splat shapes on each face it clings to. On a floor or ceiling it is turned any of four ways too, its texture turning
     * with it.
     */
    private static void registerInkStain(BlockModelGenerators generator, Block stain, ModelTemplate template)
    {
        var shapes = new ArrayList<Identifier>();
        for (int shape = 0; shape < INK_STAIN_SHAPES; shape++)
            shapes.add(template.createWithSuffix(stain, "_" + shape,
                    new TextureMapping().put(GROWTH_PATCH, TextureMapping.getBlockTexture(stain, "_" + shape)), generator.modelOutput));

        var parts = MultiPartGenerator.multiPart(stain);
        for (var direction : net.minecraft.core.Direction.values())
        {
            var toFace = switch (direction)
            {
                case NORTH -> BlockModelGenerators.NOP;
                case EAST -> BlockModelGenerators.Y_ROT_90;
                case SOUTH -> BlockModelGenerators.Y_ROT_180;
                case WEST -> BlockModelGenerators.Y_ROT_270;
                case UP -> BlockModelGenerators.X_ROT_270;
                case DOWN -> BlockModelGenerators.X_ROT_90;
            };
            var turns = direction.getAxis().isVertical() ? GLEBE_TURNS : List.of(BlockModelGenerators.NOP);
            var variants = new ArrayList<Variant>();
            for (var shape : shapes)
            {
                for (var turn : turns)
                    variants.add(plainModel(shape).with(toFace).with(turn));
            }
            parts.with(BlockModelGenerators.condition().term(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(direction), true),
                    BlockModelGenerators.variants(variants.toArray(Variant[]::new)));
        }
        generator.blockStateOutput.accept(parts);
    }

    private static final List<VariantMutator> GLEBE_TURNS = List.of(BlockModelGenerators.NOP, BlockModelGenerators.Y_ROT_90,
            BlockModelGenerators.Y_ROT_180, BlockModelGenerators.Y_ROT_270);

    /**
     * A grown habit's models for one stage and yield, one per shape, each turned four ways at random. Below ripeness the yield shows nothing, so those
     * stages share one set of models whatever the yield.
     */
    private MultiVariant glebeGrowth(Block block, String kind, int stage, int yield, List<VariantMutator> turns,
                                     GlebeShape model)
    {
        // Every addon's yield bears the puffballs of a Spores strain, tinted plain
        if (yield == net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.BROUGHT)
            yield = net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.yieldValue(net.voxelindustry.voidheart.common.content.glebe.Allele.SPORES);
        boolean bloom = stage == 2 && yield == net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.BLOOM;
        boolean great = bloom || stage == 2 && yield == net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.GREAT;
        var allele = bloom ? net.voxelindustry.voidheart.common.content.glebe.Allele.ESSENCE : great ? net.voxelindustry.voidheart.common.content.glebe.Allele.ARMED
                : net.voxelindustry.voidheart.common.content.glebe.Allele.of(net.voxelindustry.voidheart.common.content.glebe.Locus.YIELD).get(stage < 2 ? 0 : yield);
        var variants = new ArrayList<Variant>();
        for (int shape = 0; shape < net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.SHAPES; shape++)
        {
            var suffix = kind + (stage < 2 ? "_" + stage + "_" + shape : "_" + stage + "_" + (bloom ? "bloom" : great ? "great" : allele.name().toLowerCase(java.util.Locale.ROOT)) + "_" + shape);
            var location = ModelLocationUtils.getModelLocation(block, suffix);
            if (glebeModels.add(location))
            {
                var json = model.model(shape, allele, great);
                generator.modelOutput.accept(location, () -> json);
            }
            for (var turn : turns)
                variants.add(plainModel(location).with(turn));
        }
        return BlockModelGenerators.variants(variants.toArray(Variant[]::new));
    }

    /** The model of one shape of a habit at a stage, bearing a yield, or that yield's great head: a great plant's burr or a great bloom. */
    private interface GlebeGrowth
    {
        com.google.gson.JsonObject model(int stage, int shape, net.voxelindustry.voidheart.common.content.glebe.Allele yield, boolean great);
    }

    /** The same, of a stage already known. */
    private interface GlebeShape
    {
        com.google.gson.JsonObject model(int shape, net.voxelindustry.voidheart.common.content.glebe.Allele yield, boolean great);
    }

    private static List<net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part> greatOr(net.voxelindustry.voidheart.common.content.glebe.Allele yield,
            List<net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part> bloom, List<net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part> burr)
    {
        return yield == net.voxelindustry.voidheart.common.content.glebe.Allele.ESSENCE ? bloom : burr;
    }

    /**
     * A habit grown the same way wherever it stands: a model by its stage and, once ripe, its yield, turned as that yield lets it be, the marks of its
     * temper and a sport's shoot.
     */
    private void glebeCells(Block block, java.util.function.IntFunction<List<VariantMutator>> ripeTurns, GlebeGrowth growth,
                            java.util.function.IntFunction<List<net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part>> odd, GlebeMarks marks)
    {
        var parts = MultiPartGenerator.multiPart(block);
        for (int stage = 0; stage <= 2; stage++)
        {
            int grown = stage;
            if (stage < 2)
            {
                parts.with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.STAGE, stage),
                        glebeGrowth(block, "", stage, 0, GLEBE_TURNS, (shape, allele, great) -> growth.model(grown, shape, allele, great)));
                continue;
            }
            for (int yield = 0; yield <= net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.BLOOM; yield++)
                parts.with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.STAGE, stage)
                                .term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.YIELD, yield),
                        glebeGrowth(block, "", stage, yield, ripeTurns.apply(yield), (shape, allele, great) -> growth.model(grown, shape, allele, great)));
        }
        parts.with(glebeMarked(1, yield -> true), glebeMarks(block, "_marks_1", GLEBE_TURNS, (shape, temper) -> marks.marks(1, shape, temper)));
        // A cell whose head is never turned keeps its marks as they are laid too, clear of it
        parts.with(glebeMarked(2, yield -> !glebeHeaded(yield)), glebeMarks(block, "_marks_2", GLEBE_TURNS, (shape, temper) -> marks.marks(2, shape, temper)));
        parts.with(glebeMarked(2, ModelsProvider::glebeHeaded), glebeMarks(block, "_marks_2",
                ripeTurns.apply(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.yieldValue(net.voxelindustry.voidheart.common.content.glebe.Allele.ARMED)), (shape, temper) -> marks.marks(2, shape, temper)));
        parts.with(BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.ODD, true), oddShoot(block, "", GLEBE_TURNS, odd));
        generator.blockStateOutput.accept(parts);
    }

    /** The marks of a temper on one shape of a habit at a stage, and of a stage already known. */
    private interface GlebeMarks
    {
        List<net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part> marks(int stage, int shape, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Tint temper);
    }

    private interface GlebeMark
    {
        List<net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part> marks(int shape, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Tint temper);
    }

    /** Whether a cell shows its temper's marks: at a stage, bearing one of some yields once ripe, but never as a great plant's head or bloom, which covers its cell. */
    private static net.minecraft.client.data.models.blockstates.ConditionBuilder glebeMarked(int stage, java.util.function.IntPredicate yields)
    {
        var condition = BlockModelGenerators.condition().term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.STAGE, stage);
        if (stage < 2)
            return condition;
        var shown = java.util.stream.IntStream.rangeClosed(0, net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.BLOOM)
                .filter(yield -> yield != net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.GREAT && yield != net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.BLOOM)
                .filter(yields).boxed().toList();
        return condition.term(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.YIELD, shown.getFirst(), shown.subList(1, shown.size()).toArray(Integer[]::new));
    }

    /**
     * The marks of every temper on a habit, one model per shape bearing all of them, each told apart by its tint: the client draws its own strain's alone,
     * which no block state tells.
     */
    private MultiVariant glebeMarks(Block block, String suffix, List<VariantMutator> turns, GlebeMark marks)
    {
        var variants = new ArrayList<Variant>();
        for (int shape = 0; shape < net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.SHAPES; shape++)
        {
            var location = ModelLocationUtils.getModelLocation(block, suffix + "_" + shape);
            if (glebeModels.add(location))
            {
                var json = glebeCellModel("voidheart:block/" + net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.TEMPERS, List.of());
                for (var temper : net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.MARKS)
                    appendFoliage(json, marks.marks(shape, temper));
                generator.modelOutput.accept(location, () -> json);
            }
            for (var turn : turns)
                variants.add(plainModel(location).with(turn));
        }
        return BlockModelGenerators.variants(variants.toArray(Variant[]::new));
    }

    /** The streaked shoot of a sport on a habit's plant, one model per shape. */
    private MultiVariant oddShoot(Block block, String kind, List<VariantMutator> turns,
                                  java.util.function.IntFunction<List<net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part>> shoot)
    {
        var variants = new ArrayList<Variant>();
        for (int shape = 0; shape < net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.SHAPES; shape++)
        {
            var location = ModelLocationUtils.getModelLocation(block, kind + "_odd_" + shape);
            if (glebeModels.add(location))
            {
                var json = glebeCellModel("voidheart:block/glebe_sport", List.of());
                appendFoliage(json, shoot.apply(shape));
                // As bright from every side, so it stands out under a ceiling or a canopy too
                for (var element : json.getAsJsonArray("elements"))
                    element.getAsJsonObject().addProperty("shade_direction_override", "up");
                generator.modelOutput.accept(location, () -> json);
            }
            for (var turn : turns)
                variants.add(plainModel(location).with(turn));
        }
        return BlockModelGenerators.variants(variants.toArray(Variant[]::new));
    }

    /** Whether a cell bears one head, drawn once and hung where it is, whatever it clings to: a burr, small or great, or a great bloom. */
    private static boolean glebeHeaded(int yield)
    {
        return yield == net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.GREAT || yield == net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.BLOOM || yield == net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.yieldValue(net.voxelindustry.voidheart.common.content.glebe.Allele.ARMED);
    }

    /** The undergrowth a carpet draws round what stands in it, one model per shape, made once and turned four ways at random. */
    private MultiVariant undergrowth()
    {
        var variants = new ArrayList<Variant>();
        for (int shape = 0; shape < net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.SHAPES; shape++)
        {
            var location = Identifier.fromNamespaceAndPath(MODID, "block/glebe_undergrowth_" + shape);
            if (glebeModels.add(location))
            {
                var json = glebeCellModel("voidheart:block/glebe_carpet_1_" + (shape % 2), List.of());
                appendFoliage(json, net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.undergrowth(shape));
                generator.modelOutput.accept(location, () -> json);
            }
            for (var turn : GLEBE_TURNS)
                variants.add(plainModel(location).with(turn));
        }
        return BlockModelGenerators.variants(variants.toArray(Variant[]::new));
    }

    private final java.util.Set<Identifier> glebeModels = new java.util.HashSet<>();

    /**
     * Adds a habit's growth to a cell's model: each part an element turned about its origin, its faces tinted by its strain's feed or yield, lit by
     * itself where it glows. The model is lit flat, as plants are, so leaves reaching past the block take its own light.
     */
    /** A block of crossed planes with another texture, named by the suffix, while the property holds. */
    private static void crossOr(BlockModelGenerators generator, Block block, BooleanProperty property, String suffix)
    {
        var plain = plainVariant(ModelTemplates.CROSS.create(block, TextureMapping.cross(block), generator.modelOutput));
        var other = plainVariant(ModelTemplates.CROSS.createWithSuffix(block, suffix, TextureMapping.cross(TextureMapping.getBlockTexture(block, suffix)), generator.modelOutput));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(BlockModelGenerators.createBooleanModelDispatch(property, other, plain)));
    }

    private static void appendFoliage(com.google.gson.JsonObject model, List<net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part> parts)
    {
        var textures = model.getAsJsonObject("textures");
        var keys = new java.util.HashMap<String, String>();
        for (var entry : textures.entrySet())
            if (!entry.getKey().equals("particle"))
                keys.put(entry.getValue().getAsString(), entry.getKey());
        var elements = model.getAsJsonArray("elements");
        for (var part : parts)
        {
            var element = new com.google.gson.JsonObject();
            element.add("from", glebeVector(part.from()));
            element.add("to", glebeVector(part.to()));
            if (part.pitch() != 0 || part.yaw() != 0 || part.roll() != 0)
            {
                var rotation = new com.google.gson.JsonObject();
                rotation.add("origin", glebeVector(part.origin()));
                rotation.addProperty("x", glebeRound(part.pitch()));
                rotation.addProperty("y", glebeRound(part.yaw()));
                rotation.addProperty("z", glebeRound(part.roll()));
                element.add("rotation", rotation);
            }
            if (part.light() > 0)
                element.addProperty("light_emission", part.light());
            var faces = new com.google.gson.JsonObject();
            for (var entry : part.faces().entrySet())
            {
                var face = entry.getValue();
                var texture = "voidheart:block/" + face.texture();
                var key = keys.computeIfAbsent(texture, made ->
                {
                    var name = "g" + keys.size();
                    textures.addProperty(name, made);
                    return name;
                });
                var quad = new com.google.gson.JsonObject();
                quad.addProperty("texture", "#" + key);
                var uv = new com.google.gson.JsonArray();
                for (float value : new float[] { face.u0(), face.v0(), face.u1(), face.v1() })
                    uv.add(glebeRound(value));
                quad.add("uv", uv);
                if (part.tint().index >= 0)
                    quad.addProperty("tintindex", part.tint().index);
                faces.add(entry.getKey().getSerializedName(), quad);
            }
            element.add("faces", faces);
            elements.add(element);
        }
        model.addProperty("ambientocclusion", false);
    }

    private static com.google.gson.JsonArray glebeVector(float[] vector)
    {
        var json = new com.google.gson.JsonArray();
        for (float value : vector)
            json.add(glebeRound(value));
        return json;
    }

    private static double glebeRound(float value)
    {
        return Math.round(value * 10000.0) / 10000.0;
    }

    private static Variant plainModel(Identifier model)
    {
        return new Variant(model);
    }

    /** One box of a glebe cell's model, its faces showing the textures given per side, tinted by its feed (0), its yield (1) or not at all (-1). */
    private record GlebeLayer(float[] from, float[] to, java.util.Map<net.minecraft.core.Direction, String> faces, int tint)
    {
        /** A full block, its top, sides and bottom each showing a texture or nothing when null. */
        static GlebeLayer cube(@Nullable String top, @Nullable String side, @Nullable String bottom, int tint)
        {
            var faces = new java.util.EnumMap<net.minecraft.core.Direction, String>(net.minecraft.core.Direction.class);
            if (top != null)
                faces.put(net.minecraft.core.Direction.UP, top);
            if (bottom != null)
                faces.put(net.minecraft.core.Direction.DOWN, bottom);
            if (side != null)
                for (var each : net.minecraft.core.Direction.Plane.HORIZONTAL)
                    faces.put(each, side);
            return new GlebeLayer(new float[] { 0, 0, 0 }, new float[] { 16, 16, 16 }, faces, tint);
        }

    }

    private static com.google.gson.JsonObject glebeCellModel(String particle, List<GlebeLayer> layers)
    {
        var textures = new com.google.gson.JsonObject();
        textures.addProperty("particle", particle);
        var keys = new java.util.HashMap<String, String>();
        var elements = new com.google.gson.JsonArray();
        for (var layer : layers)
        {
            var faces = new com.google.gson.JsonObject();
            for (var entry : layer.faces().entrySet())
            {
                var key = keys.computeIfAbsent(entry.getValue(), texture ->
                {
                    var made = "t" + keys.size();
                    textures.addProperty(made, texture);
                    return made;
                });
                var quad = new com.google.gson.JsonObject();
                quad.addProperty("texture", "#" + key);
                if (layer.tint() >= 0)
                    quad.addProperty("tintindex", layer.tint());
                faces.add(entry.getKey().getSerializedName(), quad);
            }
            var element = new com.google.gson.JsonObject();
            var fromJson = new com.google.gson.JsonArray();
            var toJson = new com.google.gson.JsonArray();
            for (int i = 0; i < 3; i++)
            {
                fromJson.add(layer.from()[i]);
                toJson.add(layer.to()[i]);
            }
            element.add("from", fromJson);
            element.add("to", toJson);
            element.add("faces", faces);
            elements.add(element);
        }
        var json = new com.google.gson.JsonObject();
        json.add("textures", textures);
        json.add("elements", elements);
        return json;
    }

    /**
     * The icicle's three segments and the effigy's two halves are hand-written pixel boxes; the breach is rime bricks with its slit facing the way it blows.
     */
    private void registerRimeHazards()
    {
        var icicle = RimeContent.ICICLE;
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(icicle)
                .with(PropertyDispatch.initial(RimeIcicleBlock.SEGMENT)
                        .generate(segment -> plainVariant(ModelLocationUtils.getModelLocation(icicle, "_" + segment.getSerializedName())))));
        generator.registerSimpleItemModel(icicle, ModelLocationUtils.getModelLocation(icicle, "_tip"));

        var breach = RimeContent.BREACH;
        var breachTextures = new TextureMapping()
                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(breach))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(RimeContent.RIME_STONE_BRICKS))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(RimeContent.RIME_STONE_BRICKS));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(breach,
                        plainVariant(ModelTemplates.CUBE_ORIENTABLE.create(breach, breachTextures, generator.modelOutput)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));

        var effigy = RimeContent.FROZEN_EFFIGY;
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(effigy)
                .with(PropertyDispatch.initial(FrozenEffigyBlock.HALF)
                        .generate(half -> plainVariant(ModelLocationUtils.getModelLocation(effigy, "_" + half.getSerializedName()))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(effigy, ModelLocationUtils.getModelLocation(effigy, "_lower"));
    }

    private void registerDepths()
    {
        generator.createTrivialCube(VoidHeartBlocks.ABYSSAL_SILT);
        generator.createTrivialCube(VoidHeartBlocks.SULFIDE_CRUST);
        generator.createTrivialCube(VoidHeartBlocks.PALLID_CORAL_BLOCK);
        generator.createTrivialCube(VoidHeartBlocks.VIOLET_CORAL_BLOCK);
        generator.createTrivialCube(VoidHeartBlocks.LUMEN_CORAL_BLOCK);
        var ventTextures = new TextureMapping()
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(VoidHeartBlocks.SULFIDE_CRUST))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(VoidHeartBlocks.SULFIDE_CRUST))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(VoidHeartBlocks.SMOKER_VENT));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(VoidHeartBlocks.SMOKER_VENT,
                plainVariant(ModelTemplates.CUBE_BOTTOM_TOP.create(VoidHeartBlocks.SMOKER_VENT, ventTextures, generator.modelOutput))));

        registerBundle(VoidHeartBlocks.PALLID_CORAL);
        registerBundle(VoidHeartBlocks.VIOLET_CORAL);
        registerBundle(VoidHeartBlocks.LUMEN_CORAL);
        registerBundle(VoidHeartBlocks.STILL_ANEMONE);
        registerSurfaceGrowth(VoidHeartBlocks.GLOW_ALGAE);
        registerSurfaceGrowth(VoidHeartBlocks.BARNACLE_CRUST);
        registerStrand(VoidHeartBlocks.STILL_KELP);
        registerStrand(VoidHeartBlocks.DRIFT_ALGAE);

        generator.createDoublePlant(VoidHeartBlocks.GIANT_TUBE_WORMS, BlockModelGenerators.PlantType.NOT_TINTED);
        generator.registerSimpleFlatItemModel(VoidHeartBlocks.GIANT_TUBE_WORMS, "_top");
    }

    /**
     * A Perennial Cabbage by form and stage, from hand-written templates of its heart and four leaning leaves. A flesh heart pulses and the last stage
     * shows its creature curled inside, both drawn by its renderer, so their models are hollow; peeling back, it is drawn by its renderer alone.
     */
    private void perennialCabbage()
    {
        var cabbage = AbominationContent.PERENNIAL_CABBAGE;
        var leaf = TextureSlot.create("leaf");
        var heart = TextureSlot.create("heart");
        var dispatch = net.minecraft.client.data.models.blockstates.PropertyDispatch.initial(
                net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock.FLESH,
                net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock.STAGE,
                net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock.PEELING);
        for (boolean flesh : new boolean[] { false, true })
        {
            var form = flesh ? "flesh" : "earth";
            var textures = new TextureMapping()
                    .put(leaf, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(MODID, "block/perennial_leaf_" + form)))
                    .put(heart, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(MODID, "block/perennial_heart_" + form)));
            var peeling = new ModelTemplate(Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_perennial_cabbage_peeling")), Optional.empty(), leaf)
                    .create(Identifier.fromNamespaceAndPath(MODID, "block/perennial_cabbage_" + form + "_peeling"), textures, this.generator.modelOutput);
            for (int stage = 0; stage <= net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageTile.LAST_STAGE; stage++)
            {
                boolean hollow = flesh || stage == net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageTile.LAST_STAGE;
                var template = new ModelTemplate(Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_perennial_cabbage_" + stage + (hollow ? "_hollow" : ""))),
                        Optional.empty(), hollow ? new TextureSlot[] { leaf } : new TextureSlot[] { leaf, heart });
                var model = template.create(Identifier.fromNamespaceAndPath(MODID, "block/perennial_cabbage_" + form + "_" + stage), textures, this.generator.modelOutput);
                dispatch.select(flesh, stage, false, plainVariant(model));
                dispatch.select(flesh, stage, true, plainVariant(peeling));
            }
        }
        this.generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(cabbage).with(dispatch));
    }

    /**
     * Lying flat against the face it grows from, turned the same way a cross is by {@link #registerBundle}.
     */
    private void registerSurfaceGrowth(Block growth)
    {
        var model = plainVariant(SURFACE_GROWTH_TEMPLATE.create(growth, TextureMapping.cross(growth), generator.modelOutput));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(growth, model).with(BlockModelGenerators.ROTATIONS_COLUMN_WITH_FACING));
        generator.registerSimpleFlatItemModel(growth);
    }

    /**
     * A cross per block of the column, with its own texture at the end of it.
     */
    private void registerStrand(Block strand)
    {
        var body = plainVariant(ModelTemplates.CROSS.create(strand, TextureMapping.cross(strand), generator.modelOutput));
        var tip = plainVariant(ModelTemplates.CROSS.createWithSuffix(strand, "_tip", TextureMapping.cross(TextureMapping.getBlockTexture(strand, "_tip")), generator.modelOutput));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(strand)
                .with(PropertyDispatch.initial(StrandPlantBlock.TIP).select(false, body).select(true, tip)));
        generator.registerSimpleFlatItemModel(strand, "_tip");
    }

    /**
     * A cross turned to the face it grows from, shown flat as an item.
     */
    private void registerBundle(Block bundle)
    {
        generator.createAmethystCluster(bundle);
        generator.registerSimpleFlatItemModel(bundle);
    }

    /**
     * The pedestal, its floating eye drawn apart. The hand-written item model holds the eye too.
     */
    private void registerBeholder(Block beholder)
    {
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(beholder, plainVariant(ModelLocationUtils.getModelLocation(beholder))));
        generator.registerSimpleItemModel(beholder, ModelLocationUtils.getModelLocation(beholder, "_inventory"));
    }

    /**
     * The table base, with a border along each side no other table block stands against.
     */
    /**
     * The font's basin, and over it the surface of whatever blood stands in it, hand-written at four heights for each blood: a quarter full and
     * under, then each further quarter.
     */
    private static Material creepTexture(String name)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + name));
    }

    private static net.minecraft.client.renderer.block.dispatch.VariantMutator yRotation(net.minecraft.core.Direction facing)
    {
        return switch (facing)
        {
            case EAST -> BlockModelGenerators.Y_ROT_90;
            case SOUTH -> BlockModelGenerators.Y_ROT_180;
            case WEST -> BlockModelGenerators.Y_ROT_270;
            default -> BlockModelGenerators.NOP;
        };
    }

    /** The hand-written windchest, rails and cheeks that join a pipe to its console. */
    private void registerOrganCase(MultiPartGenerator state)
    {
        for (var axis : new net.minecraft.core.Direction.Axis[] { net.minecraft.core.Direction.Axis.X, net.minecraft.core.Direction.Axis.Z })
        {
            var turn = axis == net.minecraft.core.Direction.Axis.Z ? BlockModelGenerators.Y_ROT_90 : BlockModelGenerators.NOP;
            for (var part : OrganPipeBlock.CasePart.values())
            {
                if (part == OrganPipeBlock.CasePart.NONE)
                    continue;
                var joined = BlockModelGenerators.condition().term(OrganPipeBlock.AXIS, axis).term(OrganPipeBlock.CASE, part);
                var name = part.getSerializedName();
                state.with(joined.term(OrganPipeBlock.FOOT, true), organCase("chest").with(turn));
                state.with(BlockModelGenerators.condition().term(OrganPipeBlock.AXIS, axis).term(OrganPipeBlock.CASE, part).term(OrganPipeBlock.MOUTH, true),
                        organCase("rail_" + name).with(turn));
                if (part == OrganPipeBlock.CasePart.MIDDLE)
                    continue;
                for (var foot : new boolean[] { false, true })
                    state.with(BlockModelGenerators.condition().term(OrganPipeBlock.AXIS, axis).term(OrganPipeBlock.CASE, part).term(OrganPipeBlock.FOOT, foot),
                            organCase("cheek_" + name + (foot ? "_foot" : "")).with(turn));
            }
        }
    }

    private static MultiVariant organCase(String name)
    {
        return plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/organ_case_" + name));
    }

    private void registerOrganFont()
    {
        var font = AbominationContent.ORGAN_FONT;
        var state = MultiPartGenerator.multiPart(font).with(plainVariant(ModelLocationUtils.getModelLocation(font)));
        var perLevel = AbominationBalance.FONT_DRAUGHTS / OrganFontBlock.SURFACE_LEVELS;
        for (var blood : new FontBlood[] { FontBlood.QUICKENED, FontBlood.ICHOR })
            for (var level = 1; level <= OrganFontBlock.SURFACE_LEVELS; level++)
            {
                var draughts = new Integer[perLevel];
                for (var i = 0; i < perLevel; i++)
                    draughts[i] = (level - 1) * perLevel + 1 + i;
                state.with(BlockModelGenerators.condition()
                                .term(OrganFontBlock.BLOOD, blood)
                                .term(OrganFontBlock.DRAUGHTS, draughts[0], Arrays.copyOfRange(draughts, 1, draughts.length)),
                        plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/organ_font_" + blood.getSerializedName() + "_" + level)));
            }
        generator.blockStateOutput.accept(state);
    }

    private void registerOculusTable(Block table)
    {
        var textures = TextureMapping.cubeBottomTop(table).put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(VoidHeartBlocks.VOIDSTONE_POLISHED));
        var base = plainVariant(OCULUS_TABLE_TEMPLATE.create(table, textures, generator.modelOutput));
        var border = plainVariant(OCULUS_TABLE_BORDER_TEMPLATE.create(table, textures, generator.modelOutput));
        var item = OCULUS_TABLE_ITEM_TEMPLATE.create(table, textures, generator.modelOutput);

        generator.blockStateOutput.accept(MultiPartGenerator.multiPart(table)
                .with(base)
                .with(BlockModelGenerators.condition().term(BlockStateProperties.NORTH, false), border)
                .with(BlockModelGenerators.condition().term(BlockStateProperties.EAST, false), border.with(BlockModelGenerators.Y_ROT_90))
                .with(BlockModelGenerators.condition().term(BlockStateProperties.SOUTH, false), border.with(BlockModelGenerators.Y_ROT_180))
                .with(BlockModelGenerators.condition().term(BlockStateProperties.WEST, false), border.with(BlockModelGenerators.Y_ROT_270)));
        generator.registerSimpleItemModel(table, item);
    }

    /**
     * A flask drawn flat in screens and as its 3D shape everywhere else, so it stands in the athanor's mouth and on a block.
     */
    /** A crossbow's states: pulled in three steps while loading, its idle model otherwise, and loaded with an arrow, each drawn as {@code model} makes it. */
    private static ItemModel.Unbaked crossbowStates(java.util.function.Function<Identifier, ItemModel.Unbaked> model, List<Identifier> pulls, ItemModel.Unbaked idle,
                                                    Identifier loaded)
    {
        return ItemModelUtils.select(new Charge(),
                ItemModelUtils.conditional(ItemModelUtils.isUsingItem(),
                        ItemModelUtils.rangeSelect(new CrossbowPull(), model.apply(pulls.get(0)),
                                ItemModelUtils.override(model.apply(pulls.get(1)), 0.58F),
                                ItemModelUtils.override(model.apply(pulls.get(2)), 1.0F)),
                        idle),
                ItemModelUtils.when(CrossbowItem.ChargeType.ARROW, model.apply(loaded)));
    }

    private static void generateFlask(ItemModelGenerators generator, Item item, String shape)
    {
        var flat = ItemModelUtils.plainModel(generator.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        generator.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(), solidFlask(generator, item, "", shape), ItemModelUtils.when(ItemDisplayContext.GUI, flat)));
    }

    /** A flask's 3D shape in the skin named after its item and this suffix. */
    private static ItemModel.Unbaked solidFlask(ItemModelGenerators generator, Item item, String suffix, String shape)
    {
        var template = new ModelTemplate(Optional.of(Identifier.fromNamespaceAndPath(MODID, "item/flask/" + shape)), Optional.of(suffix + "_3d"), FLASK_SKIN);
        var skin = new TextureMapping().put(FLASK_SKIN, new Material(Identifier.fromNamespaceAndPath(MODID, "item/flask/" + BuiltInRegistries.ITEM.getKey(item).getPath() + suffix)));
        return ItemModelUtils.plainModel(template.create(item, skin, generator.modelOutput));
    }

    /** Glebe Sap, drawn as other flasks are, with an icon and a skin for each temper it keeps. */
    private static void generateGlebeSap(ItemModelGenerators generator)
    {
        var sap = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_SAP;
        var flat = byTemper(suffix -> ItemModelUtils.plainModel(suffix.isEmpty() ? generator.createFlatItemModel(sap, ModelTemplates.FLAT_ITEM)
                                                                                 : generator.createFlatItemModel(sap, suffix, ModelTemplates.FLAT_ITEM)));
        var solid = byTemper(suffix -> solidFlask(generator, sap, suffix, "sap"));
        generator.itemModelOutput.accept(sap, ItemModelUtils.select(new DisplayContext(), solid, ItemModelUtils.when(ItemDisplayContext.GUI, flat)));
    }

    private static ItemModel.Unbaked byTemper(java.util.function.Function<String, ItemModel.Unbaked> model)
    {
        return ItemModelUtils.select(
                new net.minecraft.client.renderer.item.properties.select.ComponentContents<>(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.SAP_TEMPER),
                model.apply(""),
                java.util.Arrays.stream(net.voxelindustry.voidheart.common.content.glebe.SapTemper.values())
                        .map(temper -> ItemModelUtils.when(temper, model.apply("_" + temper.getSerializedName())))
                        .toList());
    }

    private static final TextureSlot ANVIL_BODY = TextureSlot.create("body");
    private static final ModelTemplate SIN_ANVIL_TEMPLATE = new ModelTemplate(Optional.of(Identifier.withDefaultNamespace("block/template_anvil")), Optional.empty(),
            TextureSlot.TOP, ANVIL_BODY, TextureSlot.PARTICLE);

    /** Vanilla's anvil shape, its body and worn tops recast in each sin metal. */
    private void registerSinAnvils()
    {
        registerSinAnvil(VoidHeartBlocks.ARROGANT_IRON_ANVIL, "arrogant_iron", "");
        registerSinAnvil(VoidHeartBlocks.CHIPPED_ARROGANT_IRON_ANVIL, "arrogant_iron", "chipped_");
        registerSinAnvil(VoidHeartBlocks.DAMAGED_ARROGANT_IRON_ANVIL, "arrogant_iron", "damaged_");
        registerSinAnvil(VoidHeartBlocks.SEETHING_STEEL_ANVIL, "seething_steel", "");
        registerSinAnvil(VoidHeartBlocks.CHIPPED_SEETHING_STEEL_ANVIL, "seething_steel", "chipped_");
        registerSinAnvil(VoidHeartBlocks.DAMAGED_SEETHING_STEEL_ANVIL, "seething_steel", "damaged_");
    }

    private void registerSinAnvil(Block block, String metal, String wear)
    {
        var body = new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + metal + "_anvil"));
        var mapping = new TextureMapping()
                .put(TextureSlot.TOP, new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + wear + metal + "_anvil_top")))
                .put(ANVIL_BODY, body)
                .put(TextureSlot.PARTICLE, body);
        var model = SIN_ANVIL_TEMPLATE.create(block, mapping, generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(model)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING_ALT));
    }

    @Override
    public void generateItemModels(ItemModelGenerators generator)
    {
        SinInlayModels.generate(generator);
        generator.generateFlatItem(VoidHeartItems.RAVENOUS_GOLD_INGOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.RAVENOUS_GOLD_NUGGET, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.ARROGANT_IRON_INGOT, ModelTemplates.FLAT_ITEM);
        CrystalDatagen.shardModels(generator);
        net.voxelindustry.voidheart.common.content.allicium.AlliciumDatagen.itemModels(generator);
        generator.generateFlatItem(VoidHeartItems.KERNACIAN_CORE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.PORTOLAN, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.WEEPERS_VEIL, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.FERRYMANS_OAR, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.LAMPLIGHTERS_SNUFFER, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.TALLYMANS_LEDGER, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.ALMONERS_PURSE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.THURIFERS_CENSER, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.PRECENTORS_BATON, ModelTemplates.FLAT_ITEM);
        for (var mask : net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask.values())
            generator.generateFlatItem(net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks.item(mask), ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.STUDY_LEAF, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.FOLIO, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.STELE_RUBBING, ModelTemplates.FLAT_ITEM);
        generateFlask(generator, VoidHeartItems.BLACK_BLOOD, "oil");
        // A scion is drawn as its own strain, its flat sprite standing for scions in general, as in the research
        var scion = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.SCION;
        var anyScion = generator.createFlatItemModel(scion, ModelTemplates.FLAT_ITEM);
        generator.itemModelOutput.accept(scion, ItemModelUtils.conditional(
                new net.minecraft.client.renderer.item.properties.conditional.HasComponent(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GENOME, true),
                ItemModelUtils.specialModel(anyScion, new net.voxelindustry.voidheart.client.glebe.ScionItemRender.Unbaked()), ItemModelUtils.plainModel(anyScion)));
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.HERBAL, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.SICKLE, ModelTemplates.FLAT_HANDHELD_ITEM);
        var glebeFruit = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_FRUIT;
        generator.itemModelOutput.accept(glebeFruit, net.minecraft.client.data.models.model.ItemModelUtils.select(
                new net.minecraft.client.renderer.item.properties.select.ComponentContents<>(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.FRUIT_TASTE),
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(generator.createFlatItemModel(glebeFruit, ModelTemplates.FLAT_ITEM)),
                java.util.Arrays.stream(net.voxelindustry.voidheart.common.content.glebe.FruitTaste.values())
                        .filter(net.voxelindustry.voidheart.common.content.glebe.FruitTaste::thrown)
                        .map(taste -> net.minecraft.client.data.models.model.ItemModelUtils.when(taste, net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                                generator.createFlatItemModel(glebeFruit, "_" + taste.getSerializedName(), ModelTemplates.FLAT_ITEM))))
                        .toList()));
        generateGlebeSap(generator);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.ROGATION_ASH, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.FALLOW_SALT, ModelTemplates.FLAT_ITEM);
        generateFlask(generator, net.voxelindustry.voidheart.common.content.glebe.GlebeContent.SOUR_SAP, "sap");
        var glebePot = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_POT;
        generator.itemModelOutput.accept(glebePot, net.minecraft.client.data.models.model.ItemModelUtils.conditional(
                net.minecraft.client.data.models.model.ItemModelUtils.hasComponent(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.POTTED),
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(generator.createFlatItemModel(glebePot, "_planted", ModelTemplates.FLAT_ITEM)),
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(generator.createFlatItemModel(glebePot, ModelTemplates.FLAT_ITEM))));
        generator.generateFlatItem(VoidHeartItems.PILGRIM_CLOTH, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.COVENANT_BANNER, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.TIDE_LENS, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(ConquestContent.DOMINION_LENS, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(ConquestContent.SOLDIER_SCORE, ModelTemplates.FLAT_ITEM);
        net.voxelindustry.voidheart.common.content.conquest.haul.HaulDatagen.itemModels(generator);
        generator.generateFlatItem(VoidHeartItems.DAEDALUS_CARVING_FRAGMENT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.SHORES_MOSAIC_FRAGMENT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.SEETHING_STEEL_INGOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.VOID_HARDENED_PLATE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.VICIOUS_ORICHALCUM_INGOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.COVETOUS_COPPER_INGOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent.COVETOUS_COPPER_NUGGET, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.LISTLESS_LEAD_INGOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.WRIGGLING_BRAIN, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.HEARTWOOD_KNOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.BANKED_EMBER, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.RIFT_KEY, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.SALT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.QUICKSILVER, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.WRAITH_INK, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.UNDERWAY_KEY, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.WRAITH_VEIL, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.WRAITH_PALL, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.LEVITATION_BELT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.hoard.HoardContent.HOARD_BAG, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.hoard.HoardContent.RECKONING_BAG, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(RuneContent.LESSER_SLATE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(RuneContent.GREATER_SLATE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(RuneContent.GRAVEN_TABLET, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(RuneContent.SUPREME_SLATE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(RuneContent.GRAVING_INK, ModelTemplates.FLAT_ITEM);
        // The star it is linked to glints in its head, still in screens
        var runeStaff = generator.createFlatItemModel(RuneContent.RUNE_STAFF, ModelTemplates.FLAT_HANDHELD_ITEM);
        generator.itemModelOutput.accept(RuneContent.RUNE_STAFF, ItemModelUtils.select(new DisplayContext(),
                ItemModelUtils.composite(ItemModelUtils.plainModel(runeStaff), ItemModelUtils.specialModel(runeStaff, new StaffGlintRender.Unbaked(false))),
                ItemModelUtils.when(ItemDisplayContext.GUI,
                        ItemModelUtils.composite(ItemModelUtils.plainModel(runeStaff), ItemModelUtils.specialModel(runeStaff, new StaffGlintRender.Unbaked(true))))));
        generator.generateFlatItem(RuneContent.GRAVEN_MARK, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.LEY_DIVINING_ROD, ModelTemplates.FLAT_HANDHELD_ITEM);
        generator.generateFlatItem(VoidHeartItems.BLESSED_CONTRAPTION, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.DARK_AMALGAM, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.research.BoundlessContent.BOUNDLESS_MEMORIAM, ModelTemplates.FLAT_ITEM);
        // A void blight's black sprite with the shimmer running along its edge, plain in screens
        var rapier = generator.createFlatItemModel(VoidHeartItems.VOID_BLIGHT_RAPIER, ModelTemplates.FLAT_HANDHELD_ITEM);
        generator.itemModelOutput.accept(VoidHeartItems.VOID_BLIGHT_RAPIER, ItemModelUtils.select(new DisplayContext(),
                ItemModelUtils.composite(ItemModelUtils.plainModel(rapier), ItemModelUtils.specialModel(rapier, new BlightEdgeRender.Unbaked("rapier"))),
                ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(rapier))));
        // A warp blight seeps: its edge shimmers as a void blight's and ink lifts off it, and in screens its sprite seeps instead
        var warpRapier = generator.createFlatItemModel(VoidHeartItems.WARP_BLIGHT_RAPIER, ModelTemplates.FLAT_HANDHELD_ITEM);
        var warpRapierSeeping = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(VoidHeartItems.WARP_BLIGHT_RAPIER, "_seeping"),
                TextureMapping.layer0(TextureMapping.getItemTexture(VoidHeartItems.WARP_BLIGHT_RAPIER, "_seeping")), generator.modelOutput);
        generator.itemModelOutput.accept(VoidHeartItems.WARP_BLIGHT_RAPIER, ItemModelUtils.select(new DisplayContext(),
                ItemModelUtils.composite(ItemModelUtils.plainModel(warpRapier), ItemModelUtils.specialModel(warpRapier, new BlightEdgeRender.Unbaked("rapier")),
                        new BlightSeepRender.Unbaked(warpRapier, "rapier")),
                ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(warpRapierSeeping))));
        var warpScythe = generator.createFlatItemModel(VoidHeartItems.WARP_BLIGHT_SCYTHE, ModelTemplates.FLAT_HANDHELD_ITEM);
        var warpScytheSeeping = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(VoidHeartItems.WARP_BLIGHT_SCYTHE, "_seeping"),
                TextureMapping.layer0(TextureMapping.getItemTexture(VoidHeartItems.WARP_BLIGHT_SCYTHE, "_seeping")), generator.modelOutput);
        generator.itemModelOutput.accept(VoidHeartItems.WARP_BLIGHT_SCYTHE, ItemModelUtils.select(new DisplayContext(),
                ItemModelUtils.composite(ItemModelUtils.plainModel(warpScythe), ItemModelUtils.specialModel(warpScythe, new BlightEdgeRender.Unbaked("scythe")),
                        new BlightSeepRender.Unbaked(warpScythe, "scythe")),
                ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(warpScytheSeeping))));
        generator.generateFlatItem(VoidHeartItems.WARP_SHARD, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.DISRUPTION_CORE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.DISRUPTION_SPIKE, ModelTemplates.FLAT_ITEM);
        var scythe = generator.createFlatItemModel(VoidHeartItems.VOID_BLIGHT_SCYTHE, ModelTemplates.FLAT_HANDHELD_ITEM);
        generator.itemModelOutput.accept(VoidHeartItems.VOID_BLIGHT_SCYTHE, ItemModelUtils.select(new DisplayContext(),
                ItemModelUtils.composite(ItemModelUtils.plainModel(scythe), ItemModelUtils.specialModel(scythe, new BlightEdgeRender.Unbaked("scythe"))),
                ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(scythe))));
        // As the netherite spear: its larger sprite held, the flat one in screens and lying about, both with the shimmer on its head but in screens
        var spear = generator.createFlatItemModel(VoidHeartItems.VOID_BLIGHT_SPEAR, ModelTemplates.FLAT_ITEM);
        var spearHeld = ModelTemplates.SPEAR_IN_HAND.create(VoidHeartItems.VOID_BLIGHT_SPEAR,
                TextureMapping.layer0(TextureMapping.getItemTexture(VoidHeartItems.VOID_BLIGHT_SPEAR, "_in_hand")), generator.modelOutput);
        generator.itemModelOutput.accept(VoidHeartItems.VOID_BLIGHT_SPEAR, ItemModelUtils.select(new DisplayContext(),
                ItemModelUtils.composite(ItemModelUtils.plainModel(spearHeld), ItemModelUtils.specialModel(spearHeld, new BlightEdgeRender.Unbaked("spear_in_hand"))),
                ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(spear)),
                ItemModelUtils.when(List.of(ItemDisplayContext.GROUND, ItemDisplayContext.FIXED, ItemDisplayContext.ON_SHELF),
                        ItemModelUtils.composite(ItemModelUtils.plainModel(spear), ItemModelUtils.specialModel(spear, new BlightEdgeRender.Unbaked("spear"))))),
                new ClientItem.Properties(true, false, 1.95F));
        // The warp spear as the void spear, seeping from its head held, and seeping in screens
        var warpSpear = generator.createFlatItemModel(VoidHeartItems.WARP_BLIGHT_SPEAR, ModelTemplates.FLAT_ITEM);
        var warpSpearHeld = ModelTemplates.SPEAR_IN_HAND.create(VoidHeartItems.WARP_BLIGHT_SPEAR,
                TextureMapping.layer0(TextureMapping.getItemTexture(VoidHeartItems.WARP_BLIGHT_SPEAR, "_in_hand")), generator.modelOutput);
        var warpSpearSeeping = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(VoidHeartItems.WARP_BLIGHT_SPEAR, "_seeping"),
                TextureMapping.layer0(TextureMapping.getItemTexture(VoidHeartItems.WARP_BLIGHT_SPEAR, "_seeping")), generator.modelOutput);
        generator.itemModelOutput.accept(VoidHeartItems.WARP_BLIGHT_SPEAR, ItemModelUtils.select(new DisplayContext(),
                ItemModelUtils.composite(ItemModelUtils.plainModel(warpSpearHeld), ItemModelUtils.specialModel(warpSpearHeld, new BlightEdgeRender.Unbaked("spear_in_hand")),
                        new BlightSeepRender.Unbaked(warpSpearHeld, "spear_in_hand")),
                ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(warpSpearSeeping)),
                ItemModelUtils.when(List.of(ItemDisplayContext.GROUND, ItemDisplayContext.FIXED, ItemDisplayContext.ON_SHELF),
                        ItemModelUtils.composite(ItemModelUtils.plainModel(warpSpear), ItemModelUtils.specialModel(warpSpear, new BlightEdgeRender.Unbaked("spear")),
                                new BlightSeepRender.Unbaked(warpSpear, "spear")))),
                new ClientItem.Properties(true, false, 1.95F));
        // As a crossbow, drawn and loaded, but it only ever loads arrows, so it has no rocket model
        var crossbow = VoidHeartItems.VOID_BLIGHT_CROSSBOW;
        var crossbowIdle = ItemModelUtils.plainModel(generator.createFlatItemModel(crossbow, ModelTemplates.CROSSBOW));
        generator.itemModelOutput.accept(crossbow, ItemModelUtils.select(new Charge(),
                ItemModelUtils.conditional(ItemModelUtils.isUsingItem(),
                        ItemModelUtils.rangeSelect(new CrossbowPull(),
                                ItemModelUtils.plainModel(generator.createFlatItemModel(crossbow, "_pulling_0", ModelTemplates.CROSSBOW)),
                                ItemModelUtils.override(ItemModelUtils.plainModel(generator.createFlatItemModel(crossbow, "_pulling_1", ModelTemplates.CROSSBOW)), 0.58F),
                                ItemModelUtils.override(ItemModelUtils.plainModel(generator.createFlatItemModel(crossbow, "_pulling_2", ModelTemplates.CROSSBOW)), 1.0F)),
                        crossbowIdle),
                ItemModelUtils.when(CrossbowItem.ChargeType.ARROW, ItemModelUtils.plainModel(generator.createFlatItemModel(crossbow, "_arrow", ModelTemplates.CROSSBOW)))));
        // Totality as the Eclipse Repeater, seeping from its limbs wherever it is drawn but in screens, where its sprite seeps instead while unloaded
        var warpCrossbow = VoidHeartItems.WARP_BLIGHT_CROSSBOW;
        var warpCrossbowIdle = generator.createFlatItemModel(warpCrossbow, ModelTemplates.CROSSBOW);
        var warpCrossbowPulls = List.of(generator.createFlatItemModel(warpCrossbow, "_pulling_0", ModelTemplates.CROSSBOW),
                generator.createFlatItemModel(warpCrossbow, "_pulling_1", ModelTemplates.CROSSBOW), generator.createFlatItemModel(warpCrossbow, "_pulling_2", ModelTemplates.CROSSBOW));
        var warpCrossbowLoaded = generator.createFlatItemModel(warpCrossbow, "_arrow", ModelTemplates.CROSSBOW);
        var warpCrossbowSeeping = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(warpCrossbow, "_seeping"),
                TextureMapping.layer0(TextureMapping.getItemTexture(warpCrossbow, "_seeping")), generator.modelOutput);
        java.util.function.Function<Identifier, ItemModel.Unbaked> seeping = model -> ItemModelUtils.composite(ItemModelUtils.plainModel(model),
                new BlightSeepRender.Unbaked(model, "crossbow"));
        generator.itemModelOutput.accept(warpCrossbow, ItemModelUtils.select(new DisplayContext(),
                crossbowStates(seeping, warpCrossbowPulls, seeping.apply(warpCrossbowIdle), warpCrossbowLoaded),
                ItemModelUtils.when(ItemDisplayContext.GUI,
                        crossbowStates(ItemModelUtils::plainModel, warpCrossbowPulls, ItemModelUtils.plainModel(warpCrossbowSeeping), warpCrossbowLoaded))));
        generateFlask(generator, VoidHeartItems.SEARING_OIL, "oil");
        generateFlask(generator, VoidHeartItems.ROOTING_OIL, "oil");
        generateFlask(generator, VoidHeartItems.BARBED_OIL, "oil");
        generateFlask(generator, VoidHeartItems.LULLING_OIL, "oil");
        generateFlask(generator, VoidHeartItems.CONCUSSIVE_OIL, "oil");
        generateFlask(generator, VoidHeartItems.ARCANE_OIL, "oil");
        generateFlask(generator, VoidHeartItems.KERNACIAN_OIL, "oil");
        generateFlask(generator, VoidHeartItems.ARROGANT_IRON_FLASK, "round");
        generateFlask(generator, VoidHeartItems.RAVENOUS_GOLD_FLASK, "round");
        generateFlask(generator, VoidHeartItems.SEETHING_STEEL_FLASK, "round");
        generateFlask(generator, VoidHeartItems.COVETOUS_COPPER_FLASK, "round");
        generateFlask(generator, VoidHeartItems.LISTLESS_LEAD_FLASK, "round");
        generateFlask(generator, VoidHeartItems.EMBER_DRAUGHT, "elixir");
        generateFlask(generator, VoidHeartItems.STILLWATER, "elixir");
        generateFlask(generator, VoidHeartItems.BULWARK_ELIXIR, "elixir");
        generateFlask(generator, VoidHeartItems.CLOTTING_DRAUGHT, "elixir");
        generateFlask(generator, VoidHeartItems.INSIGHT_ELIXIR, "elixir");
        generateFlask(generator, VoidHeartItems.CLARITY_DRAUGHT, "elixir");
        generator.generateFlatItem(VoidHeartItems.VOID_VEIN, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.VOID_MARROW, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.SKIN_OF_THE_VOID, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.SHADOW_FLESH, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(BodyContent.FAR_HAND, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(BodyContent.SHED_SKIN, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(BodyContent.BEARING, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(BodyContent.UNFINISHED_FLESH, ModelTemplates.FLAT_ITEM);
        for (var arm : VoidHeartItems.AVENGING_REACH)
            generator.generateFlatItem(arm, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.IDEA_ABOUT_THE_VOID, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.SPARK_OF_UNDERSTANDING, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.LISTLESS_LEAD_NUGGET, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.HOLLOW_FEMUR, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.SEVERED_CHELA, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.GHOUL_JAW, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.TENDING_BELL, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.INDWELLING_GANGLION, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.ALMS_SAC, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.CLUTCHING_HAND, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.HOOKED_DACTYL, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.FANNED_CIRRUS, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.FLITTING_MEMBRANE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.WRAITH_WITHERS, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.KNURLED_HORN, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.BARBED_ELYTRON, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.TENTACLE_TISSUE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.ACRID_GLAND, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.UNLIDDED_EYE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.WHORLED_COCHLEA, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.BELLOWING_LARYNX, ModelTemplates.FLAT_ITEM);

        // The armour past netherite, trimmable like netherite
        var chthonian = net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.CHTHONIAN_ARMOR;
        var firmament = net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.FIRMAMENT_ARMOR;
        generator.generateTrimmableArmorSet(chthonian.get(net.minecraft.world.item.equipment.ArmorType.HELMET), chthonian.get(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE),
                chthonian.get(net.minecraft.world.item.equipment.ArmorType.LEGGINGS), chthonian.get(net.minecraft.world.item.equipment.ArmorType.BOOTS), false, java.util.Map.of());
        generator.generateTrimmableArmorSet(firmament.get(net.minecraft.world.item.equipment.ArmorType.HELMET), firmament.get(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE),
                firmament.get(net.minecraft.world.item.equipment.ArmorType.LEGGINGS), firmament.get(net.minecraft.world.item.equipment.ArmorType.BOOTS), false, java.util.Map.of());
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.SALVAGED_PLATING, ModelTemplates.FLAT_ITEM);
        // Bound to a death, its tear stands open
        var backPortal = net.voxelindustry.voidheart.common.content.backportal.BackPortalContent.EMERGENCY_BACK_PORTAL;
        generator.itemModelOutput.accept(backPortal, net.minecraft.client.data.models.model.ItemModelUtils.conditional(
                net.minecraft.client.data.models.model.ItemModelUtils.hasComponent(VoidHeartDataComponents.BACK_PORTAL_MARK),
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(generator.createFlatItemModel(backPortal, "_bound", ModelTemplates.FLAT_ITEM)),
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(generator.createFlatItemModel(backPortal, ModelTemplates.FLAT_ITEM))));
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.underway.UnderwayTools.BREAKER_FUSE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorContent.TRAVEL_ANCHOR, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.underway.UnderwayTools.JAMMING_SPOOL, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.GRAPNEL, ModelTemplates.FLAT_HANDHELD_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.CHTHONIAN_PLATE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.CHTHONIAN_UPGRADE_SMITHING_TEMPLATE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.TARNISHED_SCUTE, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.KNITTED_FLESH, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.KNEADED_EARTH, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.VOID_CLOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.GILDED_CLOT, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(AbominationContent.PERENNIAL_SEED, ModelTemplates.FLAT_ITEM);
        perennialCabbage();
        generateFlask(generator, AbominationContent.QUICKENED_BLOOD, "elixir");
        generateFlask(generator, AbominationContent.ICHOR, "elixir");
        AbominationContent.FRAMES.values().forEach(forms -> forms.values().forEach(frame -> generator.generateFlatItem(frame, ModelTemplates.FLAT_ITEM)));
        generator.generateFlatItem(VoidHeartItems.EPIPHANY, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.TAINTED_BREAKTHROUGH, ModelTemplates.FLAT_ITEM);
        generateFlask(generator, VoidHeartItems.CONTRAVOID_AMPOULE, "ampoule");
        VoidHeartItems.SPAWN_EGGS.forEach(egg -> generator.generateFlatItem(egg, ModelTemplates.FLAT_ITEM));
        EnergyDatagen.itemModels(generator);
        generator.generateFlatItem(VoidHeartItems.LESSER_SHIELDING_APPARATUS, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.GREATER_SHIELDING_APPARATUS, ModelTemplates.FLAT_ITEM);
        generator.generateFlatItem(VoidHeartItems.SUPREME_SHIELDING_APPARATUS, ModelTemplates.FLAT_ITEM);
        VoidHeartItems.APPARATUS_COMPONENTS.values().forEach(component -> generator.generateFlatItem(component, ModelTemplates.FLAT_ITEM));
        generator.generateFlatItem(VoidHeartItems.STELLAR_CORONA, ModelTemplates.FLAT_ITEM);

        for (var name : HAND_WRITTEN_ITEM_MODELS)
            generator.itemModelOutput.accept(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(MODID, name)), ItemModelUtils.plainModel(itemModel(name)));
        for (var prop : DaedalusProp.values())
            generator.itemModelOutput.accept(VoidHeartBlocks.daedalusProp(prop).asItem(), ItemModelUtils.plainModel(itemModel(prop.id())));

        // Drawn by GeckoLib with the block model, the base model only provides display transforms
        generator.itemModelOutput.accept(VoidHeartBlocks.RAVENOUS_COLLECTOR.asItem(),
                ItemModelUtils.specialModel(itemModel("ravenous_collector"), new GeckolibItemSpecialRenderer.Unbaked<>()));

        // Drawn like the placed block, the base model only provides display transforms
        generator.itemModelOutput.accept(VoidHeartBlocks.MALIGNANT_TORMENTER.asItem(),
                ItemModelUtils.specialModel(itemModel("malignant_tormenter"), new MalignantTormenterItemRender.Unbaked()));

        generator.itemModelOutput.accept(VoidHeartBlocks.VOID_LAMP.asItem(), ItemModelUtils.select(
                new ComponentContents<>(VoidHeartDataComponents.CORRUPTION),
                ItemModelUtils.plainModel(itemModel("void_lamp")),
                ItemModelUtils.when(1, ItemModelUtils.plainModel(itemModel("void_lamp_corrupted1_off"))),
                ItemModelUtils.when(2, ItemModelUtils.plainModel(itemModel("void_lamp_corrupted2_off"))),
                ItemModelUtils.when(3, ItemModelUtils.plainModel(itemModel("void_lamp_corrupted3_off"))),
                ItemModelUtils.when(4, ItemModelUtils.plainModel(itemModel("void_lamp_corrupted4_off"))),
                ItemModelUtils.when(5, ItemModelUtils.plainModel(itemModel("void_lamp_corrupted5"))),
                ItemModelUtils.when(6, ItemModelUtils.plainModel(itemModel("void_lamp_corrupted6")))
        ));
    }

    private static Identifier itemModel(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "item/" + name);
    }

    /**
     * A shroud gate's frame shows its grain along its axis and its ends as a recessed square, its seal is plain, and its altar's shape is hand-written
     * and turns to face the gate.
     */
    private void registerShroudGate()
    {
        var frame = TextureMapping.column(TextureMapping.getBlockTexture(VoidHeartBlocks.SHROUD_FRAME), TextureMapping.getBlockTexture(VoidHeartBlocks.SHROUD_FRAME, "_end"));
        generator.blockStateOutput.accept(BlockModelGenerators.createAxisAlignedPillarBlock(VoidHeartBlocks.SHROUD_FRAME,
                plainVariant(ModelTemplates.CUBE_COLUMN.create(VoidHeartBlocks.SHROUD_FRAME, frame, generator.modelOutput))));
        generator.createTrivialCube(VoidHeartBlocks.SHROUD_SEAL);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(VoidHeartBlocks.SHROUD_ALTAR,
                        plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.SHROUD_ALTAR)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        registerStrongbox();
        registerUnderwayCaches();
    }

    /**
     * A garrison's strongbox shows its lock shut on its front while sealed and drawn back once open, the same sides and lid either way.
     */
    private void registerStrongbox()
    {
        var box = VoidHeartBlocks.DAEDALUS_STRONGBOX;
        var sealed = new TextureMapping()
                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(box, "_front_sealed"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(box, "_side"))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(box, "_top"));
        var open = sealed.copyAndUpdate(TextureSlot.FRONT, TextureMapping.getBlockTexture(box, "_front"));
        var sealedModel = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(box, "_sealed", sealed, generator.modelOutput);
        var openModel = ModelTemplates.CUBE_ORIENTABLE.create(box, open, generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(box)
                .with(BlockModelGenerators.createBooleanModelDispatch(DaedalusStrongboxBlock.SEALED, plainVariant(sealedModel), plainVariant(openModel)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(box, sealedModel);
    }

    /**
     * A section's locker shows its lamp lit and its hasp across while sealed, and both down once open. A supply crate's lid lies on top, its
     * stencilled sides all round.
     */
    private void registerUnderwayCaches()
    {
        var locker = VoidHeartBlocks.UNDERWAY_LOCKER;
        var sealed = new TextureMapping()
                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(locker, "_front_sealed"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(locker, "_side"))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(locker, "_top"));
        var open = sealed.copyAndUpdate(TextureSlot.FRONT, TextureMapping.getBlockTexture(locker, "_front"));
        var sealedModel = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(locker, "_sealed", sealed, generator.modelOutput);
        var openModel = ModelTemplates.CUBE_ORIENTABLE.create(locker, open, generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(locker)
                .with(BlockModelGenerators.createBooleanModelDispatch(UnderwayLockerBlock.SEALED, plainVariant(sealedModel), plainVariant(openModel)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(locker, sealedModel);

        var crate = VoidHeartBlocks.UNDERWAY_CRATE;
        var side = TextureMapping.getBlockTexture(crate, "_side");
        var crateTextures = new TextureMapping()
                .put(TextureSlot.FRONT, side)
                .put(TextureSlot.SIDE, side)
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(crate, "_top"));
        var crateModel = ModelTemplates.CUBE_ORIENTABLE.create(crate, crateTextures, generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(crate, plainVariant(crateModel)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(crate, crateModel);
    }

    private void registerMausoleum()
    {
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(VoidHeartBlocks.FUNERARY_ORB,
                plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.FUNERARY_ORB))));
        // Each part of the sarcophagus has its own hand-written model, drawn with its head to the north
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(VoidHeartBlocks.SARCOPHAGUS)
                .with(PropertyDispatch.initial(SarcophagusBlock.PART).generate(part ->
                        plainVariant(ModelLocationUtils.getModelLocation(VoidHeartBlocks.SARCOPHAGUS, "_" + part.getSerializedName()))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(VoidHeartBlocks.SARCOPHAGUS, ModelLocationUtils.getModelLocation(VoidHeartBlocks.SARCOPHAGUS, "_body"));

        // Three panels of glyphs picked at random, drawn to meet one another on every side
        var glyphs = new ArrayList<Variant>();
        Identifier first = null;
        for (var suffix : new String[] { "", "_2", "_3" })
        {
            var textures = TextureMapping.cube(TextureMapping.getBlockTexture(VoidHeartBlocks.VOIDSTONE_GLYPHS, suffix));
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(VoidHeartBlocks.VOIDSTONE_GLYPHS, suffix, textures, generator.modelOutput);
            if (first == null)
                first = model;
            glyphs.add(BlockModelGenerators.plainModel(model));
        }
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(VoidHeartBlocks.VOIDSTONE_GLYPHS, BlockModelGenerators.variants(glyphs.toArray(Variant[]::new))));
        generator.registerSimpleItemModel(VoidHeartBlocks.VOIDSTONE_GLYPHS, first);
        generator.createTrivialCube(VoidHeartBlocks.VOIDSTONE_STARRED);
    }

    private void registerPillar(Block block)
    {
        var textureMap = TextureMapping.column(block);
        generator.blockStateOutput.accept(BlockModelGenerators.createAxisAlignedPillarBlock(block,
                plainVariant(ModelTemplates.CUBE_COLUMN.create(block, textureMap, generator.modelOutput))));
    }

    private void registerPillarSlab(Block pillar, Block slab)
    {
        var textureMap = TextureMapping.column(pillar);
        var slabModel = ModelTemplates.SLAB_BOTTOM.create(slab, textureMap, generator.modelOutput);
        var slabTopModel = ModelTemplates.SLAB_TOP.create(slab, textureMap, generator.modelOutput);
        var slabDoubleModel = ModelTemplates.CUBE_COLUMN.createWithOverride(slab, "_double", textureMap, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSlab(slab, plainVariant(slabModel), plainVariant(slabTopModel), plainVariant(slabDoubleModel)));
    }

    private void registerPillarStairs(Block pillar, Block stairs)
    {
        var textureMap = TextureMapping.column(pillar);

        var innerStairsModel = ModelTemplates.STAIRS_INNER.create(stairs, textureMap, generator.modelOutput);
        var stairsModel = ModelTemplates.STAIRS_STRAIGHT.create(stairs, textureMap, generator.modelOutput);
        var outerStairsModel = ModelTemplates.STAIRS_OUTER.create(stairs, textureMap, generator.modelOutput);

        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs, plainVariant(innerStairsModel), plainVariant(stairsModel), plainVariant(outerStairsModel)));
        generator.registerSimpleItemModel(stairs, stairsModel);
    }
}
