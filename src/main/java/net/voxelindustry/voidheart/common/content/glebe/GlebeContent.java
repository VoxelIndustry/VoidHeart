package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Startup registrar for the Glebe: its cells, the weeds strains are cut from, the sickle, scions and the Trellis, and the clock glebes grow on. */
public final class GlebeContent
{
    /** Ground a glebe grows on without a Trellis: natural soil and stone, never built materials. */
    public static final TagKey<Block> GLEBE_GROUND = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "glebe_ground"));

    /** The research that shows a strain's hidden genes at the bench. */
    public static final Identifier HIDDEN_SEED = Identifier.fromNamespaceAndPath(MODID, "the_hidden_seed");

    /** The research a head mob's seed waits on before it falls. */
    public static final Identifier FIRST_FURROW = Identifier.fromNamespaceAndPath(MODID, "first_furrow");

    /** The researches the border tempers and rivalries wait on. */
    public static final Identifier ROGATION = GlebeStudies.ROGATION;
    public static final Identifier TARES = GlebeStudies.TARES;
    public static final Identifier HUNGRY_GROUND = GlebeStudies.HUNGRY_GROUND;

    /** The research Sap, Essence and Spores yields wait on before a scion of them takes. */
    public static final Identifier LAMMAS = GlebeStudies.LAMMAS;

    /** The research every habit but the carpet's, and spores and rhizomes, wait on before a scion of them takes. */
    public static final Identifier CLIMBING_THINGS = GlebeStudies.CLIMBING_THINGS;

    /** The research mutagens and the Wild steadiness wait on. */
    public static final Identifier SPORT = GlebeStudies.SPORT;

    public static DataComponentType<Genome> GENOME;
    public static Block                     GLEBE_CARPET;
    public static Block                     GLEBE_STALK;
    public static Block                     GLEBE_CREEPER;
    public static Block                     GLEBE_CANOPY;
    public static Block                     GLEBE_ROOT;
    public static Block                     GLEBE_TRUNK;
    /** What an Armed root's head throws up in a foe's way. */
    public static Block                     GLEBE_THICKET;
    public static BlockEntityType<GlebeThicketTile> GLEBE_THICKET_TILE;
    /** A potted plant's pot, which its entity draws; it never stands in the world. */
    public static Block                     GLEBE_POT_BLOCK;
    public static Item                      GLEBE_POT;
    /** What a Glebe Pot holds of the strain it was filled from. */
    public static DataComponentType<PottedCutting> POTTED;
    public static Block                     VOID_WEED;
    public static Block                     HEDGE_CROSS;
    /** Each far place's wild growth. */
    public static final java.util.Map<PlaceGrowth, Block> PLACE_GROWTHS = new java.util.EnumMap<>(PlaceGrowth.class);
    public static Block                     TRELLIS;
    public static Item                      SCION;
    public static Item                      SICKLE;
    /** The book a gardener reads what they grew and met in. */
    public static Item                      HERBAL;
    public static Item                      GLEBE_FRUIT;
    /** What a Glebe Fruit keeps of the strain it was picked from. */
    public static DataComponentType<FruitTaste> FRUIT_TASTE;
    public static Item                      GLEBE_SAP;
    public static DataComponentType<SapTemper> SAP_TEMPER;
    public static Item                      ROGATION_ASH;
    public static Item                      SOUR_SAP;
    /** Salt gone through with Contravoid: the one mutagen that makes a child Barren. */
    public static Item                      FALLOW_SALT;
    public static Block                     GRAFTING_BENCH;
    public static BlockEntityType<GraftingBenchTile> GRAFTING_BENCH_TILE;
    public static ExtendedMenuType<GraftingBenchMenu, BlockPos> GRAFTING_BENCH_MENU;

    private GlebeContent()
    {
    }

    public static void register()
    {
        Alleles.register();
        CellTempers.Attached.register();
        LeaningPatches.Attached.register();
        GENOME = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "genome"),
                DataComponentType.<Genome>builder()
                        .persistent(GlebeCodecs.GENOME)
                        .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(GlebeCodecs.GENOME))
                        .build());

        GLEBE_CARPET = registerBare("glebe_carpet", GlebeCellBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .lightLevel(GlebeContent::light)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.MOSS_CARPET));
        GLEBE_STALK = registerBare("glebe_stalk", GlebeStalkBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .lightLevel(GlebeContent::light)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.BAMBOO_SAPLING));
        GLEBE_CREEPER = registerBare("glebe_creeper", GlebeCreeperBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .lightLevel(GlebeContent::light)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.VINE));
        GLEBE_CANOPY = registerBare("glebe_canopy", GlebeCanopyBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .lightLevel(GlebeContent::light)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.AZALEA_LEAVES));
        GLEBE_ROOT = registerBare("glebe_root", GlebeRootBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .lightLevel(GlebeContent::light)
                .strength(0.5F)
                // Pushed, a root would leave its saved cell behind, so it breaks instead, letting the cell go
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.ROOTED_DIRT));
        GLEBE_TRUNK = registerBare("glebe_trunk", GlebeTrunkBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .strength(0.8F)
                .noLootTable()
                .sound(SoundType.STEM));
        GLEBE_THICKET = registerBare("glebe_thicket", GlebeThicketBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .strength(1.5F)
                .noOcclusion()
                // Its planter's side stands in it unharmed, and sees out of it
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false)
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.MANGROVE_ROOTS));
        VoidHeartTiles.registerTile(GLEBE_THICKET_TILE = FabricBlockEntityTypeBuilder.create(GlebeThicketTile::new, GLEBE_THICKET).build(), "glebe_thicket");
        GLEBE_POT_BLOCK = registerBare("glebe_pot", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .noLootTable()
                .sound(SoundType.DECORATED_POT));
        VOID_WEED = registerBare("void_weed", VoidWeedBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .replaceable()
                .noLootTable()
                .offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.GRASS));
        HEDGE_CROSS = registerBare("hedge_cross", HedgeCrossBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.AZALEA));
        for (var growth : PlaceGrowth.values())
            PLACE_GROWTHS.put(growth, registerBare(growth.id, properties -> new PlaceGrowthBlock(growth, properties), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .noCollision()
                    .noOcclusion()
                    .instabreak()
                    .replaceable()
                    .noLootTable()
                    .pushReaction(PushReaction.POPPED)
                    .sound(SoundType.GLOW_LICHEN)));
        TRELLIS = VoidHeartBlocks.registerBlock("trellis", TrellisBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(0.5F)
                .noOcclusion()
                .ignitedByLava()
                // Who set it is kept by where it stands, so pistons can't move it
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.BAMBOO_WOOD), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".trellis.lore", "block." + MODID + ".trellis.usage"));

        GRAFTING_BENCH = VoidHeartBlocks.registerBlock("grafting_bench", GraftingBenchBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(2.5F, 6F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".grafting_bench.lore"));
        VoidHeartTiles.registerTile(GRAFTING_BENCH_TILE = FabricBlockEntityTypeBuilder.create(GraftingBenchTile::new, GRAFTING_BENCH).build(), "grafting_bench");
        GRAFTING_BENCH_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "grafting_bench"),
                new ExtendedMenuType<>(GraftingBenchMenu::new, BlockPos.STREAM_CODEC));

        SCION = VoidHeartItems.registerItem("scion", properties -> new ScionItem(properties.component(GENOME, WildStock.PLAIN)));
        POTTED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "potted_cutting"),
                DataComponentType.<PottedCutting>builder()
                        .persistent(PottedCutting.CODEC)
                        .networkSynchronized(ByteBufCodecs.fromCodec(PottedCutting.CODEC))
                        .build());
        GLEBE_POT = VoidHeartItems.registerItem("glebe_pot", properties -> new GlebePotItem(properties.stacksTo(1)));
        HERBAL = VoidHeartItems.registerItem("herbal", HerbalItem::new);
        SICKLE = VoidHeartItems.registerItem("sickle", properties -> new SickleItem(properties.durability(250), MODID + ".sickle.lore"));

        FRUIT_TASTE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "fruit_taste"),
                DataComponentType.<FruitTaste>builder()
                        .persistent(FruitTaste.CODEC)
                        .networkSynchronized(ByteBufCodecs.fromCodec(FruitTaste.CODEC))
                        .build());
        GLEBE_FRUIT = VoidHeartItems.registerItem("glebe_fruit", properties -> new GlebeFruitItem(properties
                .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(3).saturationModifier(0.4F).build())));
        GlebeFruitItem.register();
        net.voxelindustry.voidheart.common.content.covenant.Covenants.onParting(GlebeState::parted);
        Herbals.register();
        SickleSight.register();
        BowerRests.register();
        GlebeStrikePayload.register();
        FruitBurstPayload.register();
        FruitBursts.register();
        SAP_TEMPER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "sap_temper"),
                DataComponentType.<SapTemper>builder()
                        .persistent(SapTemper.CODEC)
                        .networkSynchronized(ByteBufCodecs.fromCodec(SapTemper.CODEC))
                        .build());
        GLEBE_SAP = VoidHeartItems.registerItem("glebe_sap", properties -> new GlebeSapItem(properties.stacksTo(16)));
        ROGATION_ASH = VoidHeartItems.registerItem("rogation_ash", Item::new);
        SOUR_SAP = VoidHeartItems.registerItem("sour_sap", properties -> new Item(properties.stacksTo(16)));
        FALLOW_SALT = VoidHeartItems.registerItem("fallow_salt", Item::new);

        net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> GlebeShade.chunkLoaded(level, chunk));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> GlebeState.chunkLoaded(level, chunk));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_UNLOAD.register(GlebeShade::chunkUnloaded);
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
        {
            if (entity.level() instanceof net.minecraft.server.level.ServerLevel level && GlebeState.growsIn(level))
                GlebeTempers.beforeDeath(level, entity);
            return true;
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            if (!(entity.level() instanceof net.minecraft.server.level.ServerLevel level) || entity instanceof GapingBait)
                return;
            // A carried strain feeds on carrion in any level
            GlebeFeeds.died(level, entity.blockPosition());
            if (!(entity instanceof GlebePot))
                GlebePot.died(level, entity.blockPosition());
            if (GlebeState.growsIn(level))
            {
                GlebeState.get(level).died(level, entity.blockPosition());
                GlebeState.get(level).fell(level, entity.blockPosition());
                // Its loot already lies there, dropped before this event; eaten now, before any head seed falls, so the seed is never eaten
                if (!(entity instanceof net.minecraft.world.entity.player.Player))
                    GlebeTempers.eatCorpse(level, entity);
            }
            dropHeadSeed(level, entity);
        });

        // What a canopy bearing fruit or sap gathers is drawn out of its trunk, from any side of any of its segments
        ItemStorage.SIDED.registerForBlocks((level, pos, state, tile, side) -> level instanceof net.minecraft.server.level.ServerLevel server && GlebeState.growsIn(server)
                ? GlebeState.get(server).larder(server, pos) : null, GLEBE_TRUNK);

        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (GlebeState.growsIn(level))
                GlebeState.get(level).tick(level);
            GlebeStrikes.land(level);
            GlebeThickets.tick(level);
            FruitBursts.tick(level);
            WeedSprouting.tick(level);
        });
    }

    /** The wild growth a sickle cuts a scion from, or null for anything else. */
    public static WildStock.@org.jspecify.annotations.Nullable Source wildSource(BlockState state)
    {
        if (state.is(VOID_WEED))
            return state.getValue(VoidWeedBlock.CHARGED) ? WildStock.Source.CHARGED_WEED : WildStock.Source.WEED;
        if (state.getBlock() instanceof PlaceGrowthBlock growth)
            return growth.growth.source;
        if (state.is(net.voxelindustry.voidheart.common.content.forest.ForestContent.SNARE_ROOT))
            return WildStock.Source.SNARE_ROOT;
        if (state.is(net.voxelindustry.voidheart.common.content.mycosis.MycosisContent.EMBER_MYCELIUM))
            return WildStock.Source.EMBER_MYCELIUM;
        if (state.is(net.voxelindustry.voidheart.common.content.mycosis.MycosisContent.SPORE_PUFFBALL))
            return WildStock.Source.SPORE_PUFFBALL;
        if (state.is(VoidHeartBlocks.STILL_KELP))
            return WildStock.Source.STILL_KELP;
        if (state.is(VoidHeartBlocks.DRIFT_ALGAE))
            return WildStock.Source.DRIFT_ALGAE;
        if (state.is(VoidHeartBlocks.STILL_ANEMONE))
            return WildStock.Source.STILL_ANEMONE;
        if (state.is(VoidHeartBlocks.GIANT_TUBE_WORMS))
            return WildStock.Source.TUBE_WORMS;
        if (state.is(VoidHeartBlocks.GLOW_ALGAE))
            return WildStock.Source.GLOW_ALGAE;
        if (state.is(VoidHeartBlocks.LUMEN_CORAL))
            return WildStock.Source.LUMEN_CORAL;
        if (state.is(VoidHeartBlocks.daedalusProp(net.voxelindustry.voidheart.common.world.daedalus.DaedalusProp.GROWTH)))
            return WildStock.Source.WRITHING_GROWTH;
        return null;
    }

    /** Now and then a head mob slain by a player who knows First Furrow leaves a seed of a strain carrying its rare gene. */
    private static void dropHeadSeed(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LivingEntity entity)
    {
        var seed = HeadSeed.of(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        if (seed == null || !(entity.getLastHurtByPlayer() instanceof net.minecraft.server.level.ServerPlayer player))
            return;
        // A colony is one head however many bells it hangs, so only its last leaves a seed
        if (entity instanceof net.voxelindustry.voidheart.common.content.depths.ColonyBell bell && !bell.isLastOfColony())
            return;
        if (!net.voxelindustry.voidheart.common.content.research.Knowledge.of(level.getServer(), player.getUUID()).getCompleted().contains(FIRST_FURROW))
            return;
        if (level.getRandom().nextDouble() >= GlebeBalance.HEAD_SEED_ODDS)
            return;
        var genome = WildStock.seed(seed.gene, new java.util.SplittableRandom(level.getRandom().nextLong()));
        entity.spawnAtLocation(level, ScionItem.of(genome));
    }

    /** A block set only by the world, with no item. */
    private static Block registerBare(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties)
    {
        var identifier = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.BLOCK, identifier, factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, identifier))));
    }

    /** The block a habit's cells are. */
    public static Block blockFor(Allele habit)
    {
        return switch (habit.kind())
        {
            case STALK -> GLEBE_STALK;
            case CREEPER -> GLEBE_CREEPER;
            case CANOPY -> GLEBE_CANOPY;
            case ROOT -> GLEBE_ROOT;
            default -> GLEBE_CARPET;
        };
    }

    /** The cell a strain stands as here, or null when a creeper has nothing left to cling to. */
    public static @org.jspecify.annotations.Nullable BlockState cellState(net.minecraft.world.level.BlockGetter level, BlockPos pos, Genome genome, Glebe.Stage stage)
    {
        return cellState(level, pos, genome, stage, false, false);
    }

    /** The cell a strain stands as here, a great plant's head or not, and one a sport sprang from or not. */
    static @org.jspecify.annotations.Nullable BlockState cellState(net.minecraft.world.level.BlockGetter level, BlockPos pos, Genome genome, Glebe.Stage stage,
                                                                  boolean great, boolean odd)
    {
        var state = blockFor(genome.expressed(Locus.HABIT)).defaultBlockState().setValue(GlebeCellBlock.STAGE, stage.ordinal())
                .setValue(GlebeCellBlock.ODD, odd)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(genome.expressed(Locus.FEED)))
                .setValue(GlebeCellBlock.YIELD, GlebeCellBlock.yieldValue(genome.expressed(Locus.YIELD), great));
        state = GlebeCellBlock.withUndergrowth(state, level, pos);
        if (state.getBlock() instanceof GlebeStalkBlock)
            return GlebeStalkBlock.topped(state, level, pos);
        return state.getBlock() instanceof GlebeCreeperBlock ? GlebeCreeperBlock.clinging(state, level, pos) : state;
    }

    private static int light(BlockState state)
    {
        return GlebeCellBlock.glows(state) ? GlebeBalance.GLOW_LIGHT : 0;
    }

    public static boolean isCell(BlockState state)
    {
        return state.getBlock() instanceof GlebeCellBlock;
    }

    /** What a cell leaves behind when it goes: the dirt a root grew through, or air. */
    public static BlockState emptyState(BlockState cell)
    {
        return cell.is(GLEBE_ROOT) ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    /**
     * Whether a cell of the habit could take this block's place: a root only natural soil or a root, anything else what is replaceable and dry or a cell
     * standing in the open.
     */
    public static boolean roomFor(Allele habit, BlockState state)
    {
        if (habit == Allele.ROOT)
            return state.is(GLEBE_ROOT) || state.is(BlockTags.SUBSTRATE_OVERWORLD);
        if (isCell(state))
            return !state.is(GLEBE_ROOT);
        return state.canBeReplaced() && state.getFluidState().isEmpty();
    }
}
