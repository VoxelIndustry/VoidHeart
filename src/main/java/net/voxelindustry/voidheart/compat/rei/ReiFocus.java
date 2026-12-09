package net.voxelindustry.voidheart.compat.rei;

import me.shedaniel.math.Point;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

/**
 * What REI's overlay holds under the cursor, for the read key. Only touches REI when it is loaded.
 */
public final class ReiFocus
{
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("roughlyenoughitems");

    private ReiFocus()
    {
    }

    public static ItemStack focused(Screen screen, int mouseX, int mouseY)
    {
        return LOADED ? Rei.focused(screen, mouseX, mouseY) : ItemStack.EMPTY;
    }

    /**
     * Whether REI's search field takes the keyboard, so a held key is typing.
     */
    public static boolean typing()
    {
        return LOADED && Rei.typing();
    }

    private static final class Rei
    {
        static ItemStack focused(Screen screen, int mouseX, int mouseY)
        {
            var entry = ScreenRegistry.getInstance().getFocusedStack(screen, new Point(mouseX, mouseY));
            if (entry == null || entry.isEmpty() || entry.getType() != VanillaEntryTypes.ITEM)
                return ItemStack.EMPTY;
            return entry.castValue();
        }

        static boolean typing()
        {
            var field = REIRuntime.getInstance().getSearchTextField();
            return field != null && field.isFocused();
        }
    }
}
