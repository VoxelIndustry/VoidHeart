package net.voxelindustry.voidheart.common.content.hoard.shelf;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a Hoard Shelf fills the places kept for nothing with, each an item tag under {@code voidheart:shelf/}. All a shelf can hold is in
 * {@link #EVERYTHING}'s.
 */
public enum ShelfCategory implements StringRepresentable
{
    /** Nothing: only what is set on it by hand. */
    BY_HAND(false),
    EVERYTHING(true),
    ELIXIRS(true),
    OILS(true),
    FLASKS(true),
    HUMOURS(true);

    public static final Codec<ShelfCategory> CODEC = StringRepresentable.fromEnum(ShelfCategory::values);

    private final @Nullable TagKey<Item> tag;

    ShelfCategory(boolean fills)
    {
        tag = fills ? TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "shelf/" + getSerializedName())) : null;
    }

    /** @return whether a shelf can hold the kind at all */
    public static boolean holds(ItemVariant kind)
    {
        return !kind.isBlank() && EVERYTHING.takes(kind);
    }

    public boolean takes(ItemVariant kind)
    {
        return tag != null && kind.toStack().is(tag);
    }

    /** @return the narrowest category a kind belongs to, to sort by, or {@link #EVERYTHING} */
    public static ShelfCategory of(ItemVariant kind)
    {
        for (var category : values())
            if (category != EVERYTHING && category.takes(kind))
                return category;
        return EVERYTHING;
    }

    public Component label()
    {
        return Component.translatable(MODID + ".hoard_shelf.category." + getSerializedName());
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
