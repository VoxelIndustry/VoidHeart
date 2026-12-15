package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.api.essence.Essence;
import net.voxelindustry.voidheart.api.essence.EssenceIcon;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * An essence, the mod's own or an addon's, in {@link EssenceRegistry}.
 *
 * @param consumables blocks a collector attuned to it harvests, null when it is not gathered from blocks
 * @param catalysts   items attuning a collector to it, empty when no collector can be attuned to it by an item
 * @param catalystTag items attuning a collector to it, for an addon's essence whose items may not be registered yet when it is
 * @param colour      its beams, streams and fill in the world
 * @param textColour  its amounts and names on screens, lighter where the world colour is too dark to read
 * @param icon        a glyph drawn before its name, or null for none
 */
public record EssenceType(Identifier identifier, String translatableName, @Nullable TagKey<Block> consumables, List<Item> catalysts,
                          @Nullable TagKey<Item> catalystTag, int colour, int textColour, @Nullable EssenceIcon icon) implements Essence
{
    /** Its colours when none are given, which an essence made only for a test may leave out. */
    public static final int PLAIN_COLOUR = 0x5EF2A6;
    public static final int PLAIN_TEXT   = 0x999999;

    public EssenceType
    {
        catalysts = catalysts == null ? List.of() : List.copyOf(catalysts);
    }

    public EssenceType(Identifier identifier, String translatableName, @Nullable TagKey<Block> consumables, List<Item> catalysts)
    {
        this(identifier, translatableName, consumables, catalysts, null, PLAIN_COLOUR, PLAIN_TEXT, null);
    }

    @Override
    public Identifier id()
    {
        return identifier;
    }

    @Override
    public String translationKey()
    {
        return translatableName;
    }

    /**
     * Whether this item attunes a collector to it.
     */
    public boolean attunedBy(ItemStack stack)
    {
        return catalysts.stream().anyMatch(stack::is) || catalystTag != null && stack.is(catalystTag);
    }

    /**
     * The essence's icon as a glyph in its font, or null for one without an icon such as the empty essence. Measure and draw it through {@link #iconText()}
     * when its font may not be the default one.
     */
    public @Nullable String glyph()
    {
        return icon == null ? null : icon.glyph();
    }

    /**
     * The icon as text in its own font, white whatever style it is set beside, or null for none.
     */
    public @Nullable MutableComponent iconText()
    {
        if (icon == null)
            return null;
        return Component.literal(icon.glyph()).withStyle(style -> style.withFont(new FontDescription.Resource(icon.font())).withColor(0xFFFFFF).withItalic(false)
                .withBold(false).withoutShadow());
    }

    /**
     * The essence's name with its icon before it. The icon keeps its own colours whatever style the name is given.
     */
    public MutableComponent named()
    {
        return beside(Component.translatable(translatableName));
    }

    /**
     * The name an essence was sent under, as {@link #translatableName}, with its icon before it
     */
    public static MutableComponent named(String translatableName)
    {
        var type = EssenceRegistry.ESSENCE_REGISTRY.stream().filter(candidate -> candidate.translatableName().equals(translatableName)).findFirst();
        return type.map(EssenceType::named).orElseGet(() -> Component.translatable(translatableName));
    }

    /**
     * A line of text with the essence's icon before it, for a line naming the essence some other way
     */
    public MutableComponent beside(Component line)
    {
        var icon = iconText();
        if (icon == null)
            return line.copy();
        return Component.empty().append(icon).append(Component.literal(" ").withStyle(style -> style.withItalic(false).withBold(false))).append(line);
    }
}
