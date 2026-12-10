package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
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
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.jar.LostJars;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganFontBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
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
    public static Block ORGAN_FONT;
    public static Block WIND_CHIME;

    public static BlockEntityType<AmalgamationOrganTile>                 AMALGAMATION_ORGAN_TILE;
    public static ExtendedMenuType<AmalgamationOrganMenu, BlockPos>      AMALGAMATION_ORGAN_MENU;
    public static BlockEntityType<WindChimeTile>                         WIND_CHIME_TILE;

    public static Item LISTLESS_LEAD_NUGGET;
    public static Item HOLLOW_FEMUR;
    public static Item SEVERED_CHELA;
    public static Item GHOUL_JAW;
    public static Item ALMS_SAC;
    public static Item CLUTCHING_HAND;
    public static GlassJarItem GLASS_JAR;

    /** The frames registered so far, by size then form; Medium and Large come with the organ's later ranks. */
    public static final Map<FrameSize, Map<FrameForm, FrameItem>> FRAMES = new EnumMap<>(FrameSize.class);

    public static EntityType<Abomination> SMALL_ABOMINATION;
    public static EntityType<Abomination> MEDIUM_ABOMINATION;
    public static EntityType<Abomination> LARGE_ABOMINATION;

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
        ORGAN_FONT = VoidHeartBlocks.registerBlock("organ_font", OrganFontBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3.5F, 9F)
                .sound(SoundType.STONE)
                .noOcclusion(), true);

        WIND_CHIME = VoidHeartBlocks.registerBlock("wind_chime", WindChimeBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BROWN)
                .strength(1.5F, 3F)
                .sound(SoundType.WOOD)
                .noOcclusion()
                .ignitedByLava(), true);

        VoidHeartTiles.registerTile(WIND_CHIME_TILE = FabricBlockEntityTypeBuilder.create(WindChimeTile::new, WIND_CHIME).build(), "wind_chime");
        VoidHeartTiles.registerTile(AMALGAMATION_ORGAN_TILE = FabricBlockEntityTypeBuilder.create(AmalgamationOrganTile::new, AMALGAMATION_ORGAN).build(),
                "amalgamation_organ");
        AMALGAMATION_ORGAN_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "amalgamation_organ"),
                new ExtendedMenuType<>(AmalgamationOrganMenu::new, BlockPos.STREAM_CODEC));

        LISTLESS_LEAD_NUGGET = VoidHeartItems.registerItem("listless_lead_nugget", Item::new);
        HOLLOW_FEMUR = VoidHeartItems.registerItem("hollow_femur", properties -> new ReagentItem(properties, AbominationPart.LEGS));
        SEVERED_CHELA = VoidHeartItems.registerItem("severed_chela", properties -> new ReagentItem(properties, AbominationPart.CLAWS));
        GHOUL_JAW = VoidHeartItems.registerItem("ghoul_jaw", properties -> new ReagentItem(properties, AbominationPart.MAW));
        ALMS_SAC = VoidHeartItems.registerItem("alms_sac", properties -> new ReagentItem(properties, AbominationPart.POUCH));
        CLUTCHING_HAND = VoidHeartItems.registerItem("clutching_hand", properties -> new ReagentItem(properties, AbominationPart.ARMS));
        GLASS_JAR = VoidHeartItems.registerItem("glass_jar", GlassJarItem::new);
        for (var form : FrameForm.values())
            frame(FrameSize.SMALL, form);

        SMALL_ABOMINATION = entity("small_abomination", 0.7F, 0.7F);
        MEDIUM_ABOMINATION = entity("medium_abomination", 1.1F, 1.1F);
        LARGE_ABOMINATION = entity("large_abomination", 1.7F, 1.6F);

        LostJars.register();
        Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, Identifier.fromNamespaceAndPath(MODID, "knows_research"), KnowsResearchCondition.MAP_CODEC);
    }

    private static void frame(FrameSize size, FrameForm form)
    {
        var name = size.getSerializedName() + "_" + form.getSerializedName() + "_frame";
        var item = VoidHeartItems.registerItem(name, properties -> new FrameItem(properties, size, form));
        FRAMES.computeIfAbsent(size, key -> new EnumMap<>(FrameForm.class)).put(form, item);
    }

    public static FrameItem frameItem(FrameSize size, FrameForm form)
    {
        return FRAMES.get(size).get(form);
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
