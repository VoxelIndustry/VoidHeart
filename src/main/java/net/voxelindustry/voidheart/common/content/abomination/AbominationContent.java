package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile;
import net.voxelindustry.voidheart.common.content.abomination.graven.GravenHide;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.Indwelling;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.IndwellingGanglionItem;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.jar.LostJars;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.voxelindustry.voidheart.common.content.abomination.wraith.PalatineGlimpse;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganFontBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganOpening;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipes;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.EnumMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Abominations' organ, frames, reagents, jars, wind chimes and creatures, registered once at startup.
 */
public final class AbominationContent
{
    public static Block AMALGAMATION_ORGAN;
    public static Block ORGAN_PIPE;
    public static Block SINEWED_ORGAN_PIPE;
    public static Block MARROWED_ORGAN_PIPE;
    public static Block KNITTED_FLESH_BLOCK;
    public static Block KNEADED_EARTH_BLOCK;
    public static Block ORGAN_FONT;
    public static Block WIND_CHIME;

    public static BlockEntityType<AmalgamationOrganTile>                 AMALGAMATION_ORGAN_TILE;
    public static ExtendedMenuType<AmalgamationOrganMenu, OrganOpening>  AMALGAMATION_ORGAN_MENU;
    public static BlockEntityType<WindChimeTile>                         WIND_CHIME_TILE;

    public static Item LISTLESS_LEAD_NUGGET;
    public static Item HOLLOW_FEMUR;
    public static Item SEVERED_CHELA;
    public static Item GHOUL_JAW;
    public static Item ALMS_SAC;
    public static Item CLUTCHING_HAND;
    public static Item HOOKED_DACTYL;
    public static Item FANNED_CIRRUS;
    public static Item FLITTING_MEMBRANE;
    public static Item WRAITH_WITHERS;
    public static Item KNURLED_HORN;
    public static Item BARBED_ELYTRON;
    public static Item ACRID_GLAND;
    public static Item UNLIDDED_EYE;
    public static Item WHORLED_COCHLEA;
    public static Item BELLOWING_LARYNX;
    public static Item TARNISHED_SCUTE;
    public static Item KNITTED_FLESH;
    public static Item KNEADED_EARTH;
    public static Item VOID_CLOT;
    public static Item GILDED_CLOT;
    public static Item PERENNIAL_SEED;
    public static Block PERENNIAL_CABBAGE;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageTile> PERENNIAL_CABBAGE_TILE;
    public static Item TENTACLE_TISSUE;
    public static Item QUICKENED_BLOOD;
    public static Item ICHOR;
    public static GlassJarItem GLASS_JAR;
    public static net.voxelindustry.voidheart.common.content.abomination.bell.TendingBellItem TENDING_BELL;
    public static IndwellingGanglionItem INDWELLING_GANGLION;

    /** Every frame, by size then form. */
    public static final Map<FrameSize, Map<FrameForm, FrameItem>> FRAMES = new EnumMap<>(FrameSize.class);

    public static EntityType<Abomination> SMALL_ABOMINATION;
    public static EntityType<Abomination> MEDIUM_ABOMINATION;
    public static EntityType<Abomination> LARGE_ABOMINATION;
    public static EntityType<AcidGob>     ACID_GOB;

    public static SimpleParticleType ORGAN_BREATH;
    public static SimpleParticleType ORGAN_GLINT;
    public static SimpleParticleType FONT_RIPPLE;

    private AbominationContent()
    {
    }

    public static void register()
    {
        AMALGAMATION_ORGAN = VoidHeartBlocks.registerBlock("amalgamation_organ", AmalgamationOrganBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BROWN)
                .instrument(NoteBlockInstrument.BASS)
                .strength(2.5F, 6F)
                .sound(SoundType.WOOD)
                .ignitedByLava(), true);
        ORGAN_PIPE = VoidHeartBlocks.registerBlock("organ_pipe", properties -> new OrganPipeBlock(properties, 1), BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_ORANGE)
                .requiresCorrectToolForDrops()
                .strength(3F, 6F)
                .sound(SoundType.COPPER)
                .noOcclusion(), true);
        // Each later rank's pipes are bound in more flesh
        SINEWED_ORGAN_PIPE = VoidHeartBlocks.registerBlock("sinewed_organ_pipe", properties -> new OrganPipeBlock(properties, 2), BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_RED)
                .requiresCorrectToolForDrops()
                .strength(3F, 6F)
                .sound(SoundType.COPPER)
                .noOcclusion(), true);
        MARROWED_ORGAN_PIPE = VoidHeartBlocks.registerBlock("marrowed_organ_pipe", properties -> new OrganPipeBlock(properties, 3), BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_STEM)
                .requiresCorrectToolForDrops()
                .strength(3.5F, 6F)
                .sound(SoundType.BONE_BLOCK)
                .noOcclusion(), true);
        KNITTED_FLESH_BLOCK = VoidHeartBlocks.registerBlock("knitted_flesh_block", net.minecraft.world.level.block.Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_RED)
                .strength(0.8F)
                .sound(SoundType.SLIME_BLOCK), true);
        KNEADED_EARTH_BLOCK = VoidHeartBlocks.registerBlock("kneaded_earth_block", net.minecraft.world.level.block.Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .instrument(NoteBlockInstrument.FLUTE)
                .strength(0.6F)
                .sound(SoundType.GRAVEL), true);
        ORGAN_FONT = VoidHeartBlocks.registerBlock("organ_font", OrganFontBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3.5F, 9F)
                .sound(SoundType.STONE)
                .lightLevel(OrganFontBlock::light)
                .noOcclusion(), true);

        WIND_CHIME = VoidHeartBlocks.registerBlock("wind_chime", WindChimeBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BROWN)
                .strength(1.5F, 3F)
                .sound(SoundType.WOOD)
                .noOcclusion()
                .ignitedByLava(), true);

        VoidHeartTiles.registerTile(WIND_CHIME_TILE = FabricBlockEntityTypeBuilder.create(WindChimeTile::new, WIND_CHIME).build(), "wind_chime");
        // No item: a cabbage is only ever grown from a seed
        var cabbageId = net.minecraft.resources.Identifier.fromNamespaceAndPath(net.voxelindustry.voidheart.VoidHeart.MODID, "perennial_cabbage");
        PERENNIAL_CABBAGE = net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK, cabbageId,
                new net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.PLANT)
                        .strength(0.8F, 1200F)
                        .noOcclusion()
                        .noLootTable()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)
                        .sound(SoundType.WET_GRASS)
                        .setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK, cabbageId))));
        VoidHeartTiles.registerTile(PERENNIAL_CABBAGE_TILE = FabricBlockEntityTypeBuilder.create(
                net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageTile::new, PERENNIAL_CABBAGE).build(), "perennial_cabbage");
        VoidHeartTiles.registerTile(AMALGAMATION_ORGAN_TILE = FabricBlockEntityTypeBuilder.create(AmalgamationOrganTile::new, AMALGAMATION_ORGAN).build(),
                "amalgamation_organ");
        AMALGAMATION_ORGAN_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "amalgamation_organ"),
                new ExtendedMenuType<>(AmalgamationOrganMenu::new, OrganOpening.STREAM_CODEC));

        LISTLESS_LEAD_NUGGET = VoidHeartItems.registerItem("listless_lead_nugget", Item::new);
        HOLLOW_FEMUR = VoidHeartItems.registerItem("hollow_femur", properties -> new ReagentItem(properties, AbominationPart.LEGS));
        SEVERED_CHELA = VoidHeartItems.registerItem("severed_chela", properties -> new ReagentItem(properties, AbominationPart.CLAWS));
        GHOUL_JAW = VoidHeartItems.registerItem("ghoul_jaw", properties -> new ReagentItem(properties, AbominationPart.MAW));
        ALMS_SAC = VoidHeartItems.registerItem("alms_sac", properties -> new ReagentItem(properties, AbominationPart.POUCH));
        CLUTCHING_HAND = VoidHeartItems.registerItem("clutching_hand", properties -> new ReagentItem(properties, AbominationPart.ARMS));
        HOOKED_DACTYL = VoidHeartItems.registerItem("hooked_dactyl", properties -> new ReagentItem(properties, AbominationPart.HOOKED_LEGS));
        FANNED_CIRRUS = VoidHeartItems.registerItem("fanned_cirrus", properties -> new ReagentItem(properties, AbominationPart.FINS));
        FLITTING_MEMBRANE = VoidHeartItems.registerItem("flitting_membrane", properties -> new ReagentItem(properties, AbominationPart.WINGS));
        WRAITH_WITHERS = VoidHeartItems.registerItem("wraith_withers", properties -> new ReagentItem(properties, AbominationPart.SADDLE_BACK));
        KNURLED_HORN = VoidHeartItems.registerItem("knurled_horn", properties -> new ReagentItem(properties, AbominationPart.HORNS));
        BARBED_ELYTRON = VoidHeartItems.registerItem("barbed_elytron", properties -> new ReagentItem(properties, AbominationPart.SPINES));
        TENTACLE_TISSUE = VoidHeartItems.registerItem("tentacle_tissue", properties -> new ReagentItem(properties, AbominationPart.FEEDING_MOUTH));
        ACRID_GLAND = VoidHeartItems.registerItem("acrid_gland", properties -> new ReagentItem(properties, AbominationPart.SPIT));
        UNLIDDED_EYE = VoidHeartItems.registerItem("unlidded_eye", properties -> new ReagentItem(properties, AbominationPart.EYES));
        WHORLED_COCHLEA = VoidHeartItems.registerItem("whorled_cochlea", properties -> new ReagentItem(properties, AbominationPart.EARS));
        TARNISHED_SCUTE = VoidHeartItems.registerItem("tarnished_scute", properties -> new ReagentItem(properties, AbominationPart.CARAPACE));
        BELLOWING_LARYNX = VoidHeartItems.registerItem("bellowing_larynx", properties -> new ReagentItem(properties, AbominationPart.BELLOWS));
        KNITTED_FLESH = VoidHeartItems.registerItem("knitted_flesh", Item::new);
        KNEADED_EARTH = VoidHeartItems.registerItem("kneaded_earth", Item::new);
        VOID_CLOT = VoidHeartItems.registerItem("void_clot", Item::new);
        GILDED_CLOT = VoidHeartItems.registerItem("gilded_clot", properties -> new Item(properties.fireResistant()));
        PERENNIAL_SEED = VoidHeartItems.registerItem("perennial_seed", net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialSeedItem::new);
        QUICKENED_BLOOD = VoidHeartItems.registerItem("quickened_blood", properties -> new BloodBottleItem(properties.stacksTo(16), BloodTier.QUICKENED));
        ICHOR = VoidHeartItems.registerItem("ichor", properties -> new BloodBottleItem(properties.stacksTo(16), BloodTier.ICHOR));
        GLASS_JAR = VoidHeartItems.registerItem("glass_jar", GlassJarItem::new);
        TENDING_BELL = VoidHeartItems.registerItem("tending_bell", net.voxelindustry.voidheart.common.content.abomination.bell.TendingBellItem::new);
        INDWELLING_GANGLION = VoidHeartItems.registerItem("indwelling_ganglion", IndwellingGanglionItem::new);
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
                frame(size, form);

        SMALL_ABOMINATION = entity("small_abomination", 0.7F, 0.7F);
        MEDIUM_ABOMINATION = entity("medium_abomination", 1.1F, 1.1F);
        LARGE_ABOMINATION = entity("large_abomination", 1.7F, 1.6F);
        var gob = Identifier.fromNamespaceAndPath(MODID, "acid_gob");
        ACID_GOB = Registry.register(BuiltInRegistries.ENTITY_TYPE, gob, EntityType.Builder.<AcidGob>of(AcidGob::new, MobCategory.MISC)
                .sized(0.3F, 0.3F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .noSave()
                .noSummon()
                .build(ResourceKey.create(Registries.ENTITY_TYPE, gob)));
        CreatureSenses.register();
        OrganPipes.register();

        ORGAN_BREATH = particle("organ_breath");
        ORGAN_GLINT = particle("organ_glint");
        FONT_RIPPLE = particle("font_ripple");

        LostJars.register();
        BloodClots.register();
        AbominationTravel.register();
        Abomination.watchMakers();
        PalatineGlimpse.register();
        ImpureReincarnation.register();
        GravenHide.register();
        Indwelling.register();
        Grafts.register();
        BipedArms.register();
        Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, Identifier.fromNamespaceAndPath(MODID, "knows_research"), KnowsResearchCondition.MAP_CODEC);
    }

    private static SimpleParticleType particle(String name)
    {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, name), FabricParticleTypes.simple(false));
    }

    /** Registers a frame of that size and form, in the form's own namespace. */
    static void frame(FrameSize size, FrameForm form)
    {
        var name = size.getSerializedName() + "_" + form.id().getPath() + "_frame";
        var item = VoidHeartItems.registerItem(Identifier.fromNamespaceAndPath(form.id().getNamespace(), name), properties -> new FrameItem(properties, size, form));
        FRAMES.computeIfAbsent(size, key -> new java.util.LinkedHashMap<>()).put(form, item);
    }

    public static FrameItem frameItem(FrameSize size, FrameForm form)
    {
        return FRAMES.get(size).get(form);
    }

    /** The pipe of a rank's own grade: plain, Sinewed or Marrowed. */
    public static Block organPipe(int grade)
    {
        return switch (grade)
        {
            case 1 -> ORGAN_PIPE;
            case 2 -> SINEWED_ORGAN_PIPE;
            default -> MARROWED_ORGAN_PIPE;
        };
    }

    private static EntityType<Abomination> entity(String name, float width, float height)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        var type = Registry.register(BuiltInRegistries.ENTITY_TYPE, id, EntityType.Builder.<Abomination>of(Abomination::new, MobCategory.MISC)
                .sized(width, height)
                .clientTrackingRange(10)
                .updateInterval(3)
                .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
        FabricDefaultAttributeRegistry.register(type, Abomination.createAttributes());
        return type;
    }
}
