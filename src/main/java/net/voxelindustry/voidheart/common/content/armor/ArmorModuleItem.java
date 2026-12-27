package net.voxelindustry.voidheart.common.content.armor;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A module set in one of the Void Armor's grids on its base. A Rune Mount or Assault Staff is given its slate at the Graving Table, and keeps the rune on the
 * frame while set.
 */
public class ArmorModuleItem extends Item
{
    private final ArmorModule module;

    public ArmorModuleItem(Properties properties, ArmorModule module)
    {
        super(properties.stacksTo(16));
        this.module = module;
    }

    public ArmorModule module()
    {
        return module;
    }

    /**
     * The rune of the slate set in a Rune Mount, or null for any other module and for a mount with none.
     */
    public static @Nullable Rune runeOf(ItemStack stack)
    {
        return stack.getItem() instanceof ArmorModuleItem item && item.module.holdsSlate() ? stack.get(VoidHeartDataComponents.RUNE) : null;
    }

    /**
     * The piece a module is set as, keeping a mount's rune and an Assault Staff's star on the frame.
     */
    public static Placement placement(ItemStack stack, ArmorModule module, int x, int y, int rotation)
    {
        return new Placement(module, x, y, rotation, module.holdsSlate() ? runeOf(stack) : null,
                module == ArmorModule.ASSAULT_STAFF ? stack.get(VoidHeartDataComponents.STAR_LINK) : null);
    }

    /**
     * The module a piece in a grid comes back out as, a mount with its rune and an Assault Staff with its star.
     */
    public static ItemStack stackOf(Placement placement)
    {
        var stack = new ItemStack(VoidArmorContent.MODULES.get(placement.module()));
        if (placement.module().holdsSlate() && placement.rune() != null)
            stack.set(VoidHeartDataComponents.RUNE, placement.rune());
        if (placement.star() != null)
            stack.set(VoidHeartDataComponents.STAR_LINK, placement.star());
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".armor_module.lore").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        tooltip.accept(Component.translatable(MODID + ".armor_module." + module.getSerializedName() + ".gives").withStyle(ChatFormatting.AQUA));
        if (module.holdsSlate())
        {
            var rune = runeOf(stack);
            if (rune == null)
                tooltip.accept(Component.translatable(MODID + ".armor_module." + module.getSerializedName() + ".blank").withStyle(ChatFormatting.DARK_GRAY));
            else
            {
                var litany = module == ArmorModule.ASSAULT_STAFF ? Litanies.shownName(rune, RuneCarrier.ASSAULT_STAFF) : null;
                if (litany != null)
                    tooltip.accept(Component.translatable(MODID + ".rune.litany", litany).withStyle(ChatFormatting.GOLD));
                RuneText.tooltip(rune, module == ArmorModule.ASSAULT_STAFF ? RuneCarrier.ASSAULT_STAFF : RuneCarrier.VOID_ARMOR, tooltip);
            }
            RuneText.starLine(stack, tooltip);
        }
        var support = module.restsOn();
        if (support != null)
            tooltip.accept(Component.translatable(MODID + ".armor_module.rests_on",
                    Component.translatable("item." + MODID + "." + support.itemName())).withStyle(ChatFormatting.GOLD));
        if (module.unique())
            tooltip.accept(Component.translatable(MODID + ".armor_module.unique").withStyle(ChatFormatting.DARK_GRAY));
        else if (module.limited())
            tooltip.accept(Component.translatable(MODID + ".armor_module.limit", module.limit()).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable(MODID + ".armor_module.fits." + (module.grids().size() == ArmorGridKind.values().length
                ? "any" : module.grids().iterator().next().key())).withStyle(ChatFormatting.GRAY));

        var shape = module.shape();
        for (int y = 0; y < shape.height(); y++)
        {
            var row = new StringBuilder();
            for (int x = 0; x < shape.width(); x++)
            {
                int cellX = x;
                int cellY = y;
                row.append(shape.cells().stream().anyMatch(cell -> cell.x() == cellX && cell.y() == cellY) ? "■" : "□");
            }
            tooltip.accept(Component.literal(row.toString()).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
