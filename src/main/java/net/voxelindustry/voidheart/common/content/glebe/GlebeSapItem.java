package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Glebe Sap, which keeps its strain's {@link SapTemper} for the oils brewed from one, or for what it does by itself, {@link SapUses}. Whatever asks for sap
 * of no temper takes any.
 */
public class GlebeSapItem extends Item
{
    public GlebeSapItem(Properties properties)
    {
        super(properties);
    }

    /** Sap drawn from this genome. */
    public static ItemStack of(Genome genome)
    {
        return keeping(SapTemper.of(genome));
    }

    /** Sap of a temper, or plain sap for none. */
    public static ItemStack keeping(@Nullable SapTemper temper)
    {
        var stack = new ItemStack(GlebeContent.GLEBE_SAP);
        if (temper != null)
            stack.set(GlebeContent.SAP_TEMPER, temper);
        return stack;
    }

    /** Whether something asking for this takes sap of any temper. */
    public static boolean anyServes(ItemStack wanted)
    {
        return wanted.is(GlebeContent.GLEBE_SAP) && !wanted.has(GlebeContent.SAP_TEMPER);
    }

    /** Every kind of sap, those easiest come by first: the kinds given, then plain sap, then the rest. */
    public static List<ItemStack> all(Collection<ItemStack> first)
    {
        var kinds = new ArrayList<>(first);
        kinds.add(keeping(null));
        for (var temper : SapTemper.values())
            kinds.add(keeping(temper));
        var all = new ArrayList<ItemStack>();
        for (var kind : kinds)
            if (all.stream().noneMatch(listed -> ItemStack.isSameItemSameComponents(listed, kind)))
                all.add(kind);
        return all;
    }

    /** Carried and used on what it is for. */
    @Override
    public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction clickAction, Player player)
    {
        return clickAction == ClickAction.SECONDARY && slot.allowModification(player) && used(self, slot.getItem(), slot, player);
    }

    /** What it is for carried and used on it. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction clickAction, Player player, SlotAccess carriedItem)
    {
        return clickAction == ClickAction.SECONDARY && slot.allowModification(player) && used(self, other, slot, player);
    }

    private static boolean used(ItemStack sap, ItemStack on, Slot slot, Player player)
    {
        if (!SapUses.use(sap, on, player))
            return false;
        slot.setChanged();
        return true;
    }

    @Override
    public Component getName(ItemStack stack)
    {
        var temper = stack.get(GlebeContent.SAP_TEMPER);
        return temper == null ? super.getName(stack) : Component.translatable(getDescriptionId() + "." + temper.getSerializedName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var temper = stack.get(GlebeContent.SAP_TEMPER);
        if (temper != null)
            tooltip.accept(Component.translatable(MODID + ".glebe_sap." + temper.getSerializedName() + ".lore"));
    }
}
