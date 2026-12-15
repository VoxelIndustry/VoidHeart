package net.voxelindustry.voidheart.api.rune;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.ApiStatus;

/**
 * VoidHeart's own rune carriers an item may be, and the tags that make an item one.
 * <p>
 * An item may also name its carrier in the {@code voidheart:rune_carrier} component, by id, as {@code "weapon"} or {@code "example:conch"}; it is read
 * before the tags. Only the ids below and addons' carriers may be named so.
 */
@ApiStatus.Experimental
public final class VoidHeartCarriers
{
    /** The Rune Staff, cast by hand. Only a Rune Staff casts, so naming it on another item only sets the slate it takes. */
    public static final Identifier STAFF  = id("staff");
    /** A weapon, answering on Strike, Kill and Glut. */
    public static final Identifier WEAPON = id("weapon");
    /** An armor piece, answering on Wound, Brink and Fall. */
    public static final Identifier ARMOR  = id("armor");

    /** Items that carry a rune as a weapon does. */
    public static final TagKey<Item> RUNE_WEAPONS = TagKey.create(Registries.ITEM, id("rune_weapons"));
    /** Items that carry a rune as an armor piece does; worn in an armor slot, as only those are watched. */
    public static final TagKey<Item> RUNE_ARMOR   = TagKey.create(Registries.ITEM, id("rune_armor"));

    private VoidHeartCarriers()
    {
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }
}
