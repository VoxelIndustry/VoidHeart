package net.voxelindustry.voidheart.client.armor;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.armor.ArmorKeys.Capability;
import net.voxelindustry.voidheart.common.content.armor.ArmorModuleItem;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;

/**
 * How one of the frame's capabilities shows on a key, the same on the hotbar, the base's key row and the inventory's hotbar row: its module's item, and
 * for a mount a line under it in its rune's element, so two mounts tell apart.
 */
public final class ArmorKeyPlates
{
    private ArmorKeyPlates()
    {
    }

    public static ItemStack icon(Capability capability)
    {
        var mount = capability.mount();
        return mount != null ? ArmorModuleItem.stackOf(mount) : new ItemStack(VoidArmorContent.MODULES.get(capability.module()));
    }

    /**
     * The capability's icon with its top left corner at the given point, as an item draws.
     */
    public static void extract(GuiGraphicsExtractor graphics, Capability capability, int x, int y)
    {
        graphics.item(icon(capability), x, y);
        var mount = capability.mount();
        var element = mount == null || mount.rune() == null ? null : mount.rune().single(GlyphRole.ELEMENT).orElse(null);
        if (element != null)
            graphics.fill(x + 1, y + 15, x + 15, y + 16, 0xFF000000 | RuneCasting.rgb(element));
    }
}
