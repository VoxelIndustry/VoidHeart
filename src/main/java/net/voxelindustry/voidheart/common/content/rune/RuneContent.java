package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.rune.face.BloodInking;
import net.voxelindustry.voidheart.common.content.rune.face.RuneKeying;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarkItem;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Runes: the Graving Table, the slates and ink it works with, the Rune Staff, the Graven Mark a slate becomes for the flesh, the Rune Pedestal that
 * charges what carries a rune, what runes leave in the world, and the carvings in ruins glyphs are read from, registered once at startup.
 */
public final class RuneContent
{
    public static Block GRAVING_TABLE;

    public static BlockEntityType<GravingTableTile> GRAVING_TABLE_TILE;

    public static Block RUNE_PEDESTAL;

    public static BlockEntityType<RunePedestalTile> RUNE_PEDESTAL_TILE;

    public static ExtendedMenuType<GravingMenu, BlockPos> GRAVING_MENU;

    public static EntityType<RuneBolt> RUNE_BOLT;

    public static EntityType<RuneWard> RUNE_WARD;

    public static ParticleType<RuneGlyphParticleOptions> GLYPH_PARTICLE;

    private static final int STILLNESS_COLOR = 0x7FB8FF;
    private static final int SUFFERING_COLOR = 0xC0182F;
    private static final int VOID_COLOR      = 0x7A4FE0;

    /** Stillness's Touch: no jump, no sprint, a slower step. */
    public static Holder<MobEffect> STILLED;
    /** A Stillness Bolt: held in place. */
    public static Holder<MobEffect> PINNED;
    /** Suffering's Touch: an open wound that bleeds while it moves. */
    public static Holder<MobEffect> BLEEDING;
    /** Void's Touch: folded out of step, it can't move or strike. */
    public static Holder<MobEffect> FOLDED;

    public static Item LESSER_SLATE;
    public static Item GREATER_SLATE;
    public static Item SUPREME_SLATE;
    public static Item GRAVING_INK;
    public static Item RUNE_STAFF;
    public static Item GRAVEN_MARK;
    public static Item GRAVEN_TABLET;

    private RuneContent()
    {
    }

    public static void register()
    {
        GRAVING_TABLE = VoidHeartBlocks.registerBlock("graving_table", GravingTableBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6F)
                .sound(SoundType.STONE), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".graving_table.lore"));
        VoidHeartTiles.registerTile(GRAVING_TABLE_TILE = FabricBlockEntityTypeBuilder.create(GravingTableTile::new, GRAVING_TABLE).build(), "graving_table");

        RUNE_PEDESTAL = VoidHeartBlocks.registerBlock("rune_pedestal", RunePedestalBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6F)
                .noOcclusion()
                .sound(SoundType.STONE), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".rune_pedestal.lore"));
        VoidHeartTiles.registerTile(RUNE_PEDESTAL_TILE = FabricBlockEntityTypeBuilder.create(RunePedestalTile::new, RUNE_PEDESTAL).build(), "rune_pedestal");

        LESSER_SLATE = VoidHeartItems.registerItem("lesser_slate", properties -> new RuneSlateItem(properties, SlateSize.LESSER));
        GREATER_SLATE = VoidHeartItems.registerItem("greater_slate", properties -> new RuneSlateItem(properties.rarity(Rarity.UNCOMMON), SlateSize.GREATER));
        SUPREME_SLATE = VoidHeartItems.registerItem("supreme_slate", properties -> new RuneSlateItem(properties.rarity(Rarity.RARE), SlateSize.SUPREME));
        GRAVING_INK = VoidHeartItems.registerItem("graving_ink", properties -> new LoreItem(properties, MODID + ".graving_ink.lore"));
        RUNE_STAFF = VoidHeartItems.registerItem("rune_staff", RuneStaffItem::new);
        GRAVEN_MARK = VoidHeartItems.registerItem("graven_mark", GravenMarkItem::new);
        GRAVEN_TABLET = VoidHeartItems.registerItem("graven_tablet", properties -> new GravenTabletItem(properties.rarity(Rarity.UNCOMMON)));

        var boltKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "rune_bolt"));
        RUNE_BOLT = Registry.register(BuiltInRegistries.ENTITY_TYPE, boltKey, EntityType.Builder.<RuneBolt>of(RuneBolt::new, MobCategory.MISC)
                .sized(0.3F, 0.3F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable()
                .build(boltKey));

        var wardKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "rune_ward"));
        RUNE_WARD = Registry.register(BuiltInRegistries.ENTITY_TYPE, wardKey, EntityType.Builder.<RuneWard>of(RuneWard::new, MobCategory.MISC)
                .sized(0.5F, 0.25F)
                .clientTrackingRange(8)
                .updateInterval(10)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable()
                .build(wardKey));

        GLYPH_PARTICLE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, "rune_glyph"),
                FabricParticleTypes.complex(true, RuneGlyphParticleOptions.CODEC, RuneGlyphParticleOptions.STREAM_CODEC));

        STILLED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Identifier.fromNamespaceAndPath(MODID, "stilled"), new StillnessEffect(STILLNESS_COLOR)
                .addAttributeModifier(Attributes.JUMP_STRENGTH, Identifier.fromNamespaceAndPath(MODID, "stilled_jump"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, Identifier.fromNamespaceAndPath(MODID, "stilled_step"), -0.25,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        PINNED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Identifier.fromNamespaceAndPath(MODID, "pinned"), new StillnessEffect(STILLNESS_COLOR)
                .addAttributeModifier(Attributes.JUMP_STRENGTH, Identifier.fromNamespaceAndPath(MODID, "pinned_jump"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, Identifier.fromNamespaceAndPath(MODID, "pinned_step"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

        BLEEDING = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Identifier.fromNamespaceAndPath(MODID, "bleeding"), new BleedingEffect(SUFFERING_COLOR));
        FOLDED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Identifier.fromNamespaceAndPath(MODID, "folded"), new FoldedEffect(VOID_COLOR)
                .addAttributeModifier(Attributes.JUMP_STRENGTH, Identifier.fromNamespaceAndPath(MODID, "folded_jump"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, Identifier.fromNamespaceAndPath(MODID, "folded_step"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.ATTACK_DAMAGE, Identifier.fromNamespaceAndPath(MODID, "folded_blow"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        FoldedEffect.register();

        GRAVING_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "graving_table"),
                new ExtendedMenuType<>(GravingMenu::new, BlockPos.STREAM_CODEC));
        GravingMenu.registerEdits();

        GlyphReading.register();
        RuneKeying.register();
        BloodInking.register();
        GravenMarks.register();
        BossLitanies.register();
        FoughtLitanies.register();
        RuneTethers.register();
        ScouredTaint.register();
        RuneStrainSync.register();
        RuneWaits.register();
        net.voxelindustry.voidheart.common.content.rune.face.HeldFalls.register();
    }

    public static Item slate(SlateSize size)
    {
        return switch (size)
        {
            case LESSER -> LESSER_SLATE;
            case GREATER -> GREATER_SLATE;
            case SUPREME -> SUPREME_SLATE;
        };
    }
}
