package net.voxelindustry.voidheart.common.content.chthonian;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SmithingTemplateItem;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The armour past netherite. Chthonian armour is netherite raised at the smithing table with a template and a plate made from what the Underway's walkers
 * leave; Firmament armour is Chthonian raised at the altar with the Shores' matter. Both keep everything set in the piece they are made from.
 */
public final class ChthonianContent
{
    public static final ResourceKey<EquipmentAsset> CHTHONIAN_ASSET = asset("chthonian");
    public static final ResourceKey<EquipmentAsset> FIRMAMENT_ASSET = asset("firmament");

    public static final TagKey<Item> REPAIRS_CHTHONIAN_ARMOR = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "repairs_chthonian_armor"));

    public static final ArmorMaterial CHTHONIAN = material(CHTHONIAN_ASSET);
    public static final ArmorMaterial FIRMAMENT = material(FIRMAMENT_ASSET);

    /** The pieces in the order of their slots, head first. */
    public static final List<ArmorType> PIECES = List.of(ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS);

    public static final Map<ArmorType, Item> CHTHONIAN_ARMOR = new EnumMap<>(ArmorType.class);
    public static final Map<ArmorType, Item> FIRMAMENT_ARMOR = new EnumMap<>(ArmorType.class);

    public static Item SALVAGED_PLATING;
    public static Item CHTHONIAN_PLATE;
    public static Item CHTHONIAN_UPGRADE_SMITHING_TEMPLATE;

    private ChthonianContent()
    {
    }

    public static void registerItems()
    {
        SALVAGED_PLATING = VoidHeartItems.registerItem("salvaged_plating", Item::new);
        CHTHONIAN_PLATE = VoidHeartItems.registerItem("chthonian_plate", properties -> new Item(properties.rarity(Rarity.UNCOMMON)));
        CHTHONIAN_UPGRADE_SMITHING_TEMPLATE = VoidHeartItems.registerItem("chthonian_upgrade_smithing_template", ChthonianContent::template);

        for (var type : PIECES)
            CHTHONIAN_ARMOR.put(type, VoidHeartItems.registerItem("chthonian_" + type.getName(),
                    properties -> new ChthonianArmorItem(properties.humanoidArmor(CHTHONIAN, type).fireResistant().rarity(Rarity.RARE))));
        for (var type : PIECES)
            FIRMAMENT_ARMOR.put(type, VoidHeartItems.registerItem("firmament_" + type.getName(),
                    properties -> new LoreItem(properties.humanoidArmor(FIRMAMENT, type).fireResistant().rarity(Rarity.EPIC)
                            .component(DataComponents.UNBREAKABLE, Unit.INSTANCE), MODID + ".firmament_armor.lore")));
    }

    /** Whether the stack is a Chthonian piece, which wears down to nothing and stays rather than break. */
    public static boolean isChthonian(ItemStack stack)
    {
        return CHTHONIAN_ARMOR.containsValue(stack.getItem());
    }

    /**
     * Whether the stack is a Chthonian piece worn to nothing. It guards nothing, as vanilla leaves a broken piece's attributes off its wearer, and its
     * enchantments and rune sleep, until it is mended.
     */
    public static boolean wornOut(ItemStack stack)
    {
        return isChthonian(stack) && stack.isBroken();
    }

    /** Whether the stack is a Firmament piece. */
    public static boolean isFirmament(ItemStack stack)
    {
        return FIRMAMENT_ARMOR.containsValue(stack.getItem());
    }

    /** The Firmament piece worn in a slot, or null. */
    public static @Nullable ArmorType firmamentType(ItemStack stack)
    {
        for (var entry : FIRMAMENT_ARMOR.entrySet())
            if (stack.is(entry.getValue()))
                return entry.getKey();
        return null;
    }

    private static SmithingTemplateItem template(Item.Properties properties)
    {
        var prefix = "item." + MODID + ".smithing_template.chthonian_upgrade.";
        return new SmithingTemplateItem(
                Component.translatable(prefix + "applies_to").withStyle(ChatFormatting.BLUE),
                Component.translatable(prefix + "ingredients").withStyle(ChatFormatting.BLUE),
                Component.translatable(prefix + "base_slot_description"),
                Component.translatable(prefix + "additions_slot_description"),
                List.of(Identifier.withDefaultNamespace("container/slot/helmet"), Identifier.withDefaultNamespace("container/slot/chestplate"),
                        Identifier.withDefaultNamespace("container/slot/leggings"), Identifier.withDefaultNamespace("container/slot/boots")),
                List.of(Identifier.withDefaultNamespace("container/slot/ingot")),
                properties.rarity(Rarity.UNCOMMON));
    }

    private static ArmorMaterial material(ResourceKey<EquipmentAsset> asset)
    {
        return new ArmorMaterial(ChthonianBalance.DURABILITY,
                ArmorMaterials.makeDefense(ChthonianBalance.BOOTS_ARMOR, ChthonianBalance.LEGGINGS_ARMOR, ChthonianBalance.CHESTPLATE_ARMOR,
                        ChthonianBalance.HELMET_ARMOR, ChthonianBalance.CHESTPLATE_ARMOR * 2),
                ChthonianBalance.ENCHANTABILITY, SoundEvents.ARMOR_EQUIP_NETHERITE, ChthonianBalance.TOUGHNESS, ChthonianBalance.KNOCKBACK_RESISTANCE,
                REPAIRS_CHTHONIAN_ARMOR, asset);
    }

    private static ResourceKey<EquipmentAsset> asset(String name)
    {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(MODID, name));
    }
}
