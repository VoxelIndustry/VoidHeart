package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * @param consumables blocks a collector attuned to it harvests, null when it is not gathered from blocks
 * @param catalysts   items attuning a collector to it, empty when no collector can be attuned to it
 */
public record EssenceType(Identifier identifier, String translatableName, @Nullable TagKey<Block> consumables, List<Item> catalysts)
{
    /**
     * The essences with an icon in the font, in the order of their glyphs from {@link #FIRST_GLYPH}
     * (assets/minecraft/font/default.json, drawn by .claude/tools/essence_icons.lua)
     */
    private static final List<String> WITH_GLYPH = List.of("fiery", "stillness", "suffering", "contravoid", "void", "offering");
    private static final int          FIRST_GLYPH = 0xE10B;

    /**
     * The essence's icon as a font glyph, or null for one without an icon such as the empty essence
     */
    public @Nullable String glyph()
    {
        int index = MODID.equals(identifier.getNamespace()) ? WITH_GLYPH.indexOf(identifier.getPath()) : -1;
        return index < 0 ? null : Character.toString(FIRST_GLYPH + index);
    }

    /**
     * The essence's name with its icon before it. The icon keeps its own colours whatever style the name is given.
     */
    public MutableComponent named()
    {
        return withGlyph(glyph(), Component.translatable(translatableName));
    }

    /**
     * The name an essence was sent under, as {@link #translatableName}, with its icon before it
     */
    public static MutableComponent named(String translatableName)
    {
        var type = EssenceRegistry.ESSENCE_REGISTRY.stream().filter(candidate -> candidate.translatableName().equals(translatableName)).findFirst();
        return withGlyph(type.map(EssenceType::glyph).orElse(null), Component.translatable(translatableName));
    }

    /**
     * A line of text with the essence's icon before it, for a line naming the essence some other way
     */
    public MutableComponent beside(Component line)
    {
        return withGlyph(glyph(), line);
    }

    private static MutableComponent withGlyph(@Nullable String glyph, Component line)
    {
        if (glyph == null)
            return line.copy();
        var icon = Component.literal(glyph + " ").withStyle(style -> style.withColor(0xFFFFFF).withItalic(false).withBold(false).withoutShadow());
        return Component.empty().append(icon).append(line);
    }
}
