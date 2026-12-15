package net.voxelindustry.voidheart.api.essence;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * What an addon gives to register an essence, see {@link net.voxelindustry.voidheart.api.VoidHeartRegistrar#essence}.
 * <p>
 * An essence must never turn back into more void energy than it took to make, by any path, VoidHeart's or another addon's: the mod's economy rests on it.
 *
 * @param translationKey the translation key of its name
 * @param colour         its colour in the world, as 0xRRGGBB
 * @param textColour     its colour on screens, as 0xRRGGBB
 * @param consumables    blocks a collector attuned to it eats to gather it, a fluid only at its source; null when no block gives it
 * @param catalysts      items a collector is attuned to it with; null when none attunes one, so it is gathered some other way or not at all
 * @param icon           the glyph drawn before its name, or null for none
 */
@ApiStatus.Experimental
public record EssenceDefinition(String translationKey, int colour, int textColour, @Nullable TagKey<Block> consumables, @Nullable TagKey<Item> catalysts,
                                @Nullable EssenceIcon icon)
{
}
