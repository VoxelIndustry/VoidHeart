package net.voxelindustry.voidheart.api.abomination;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.api.essence.Essence;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * What an addon gives to register a frame form, see {@link net.voxelindustry.voidheart.api.VoidHeartRegistrar#frameForm}. VoidHeart registers a frame of
 * it in each size, {@code <namespace>:small_<path>_frame}, {@code medium_} and {@code large_}; the addon gives them their models, names and the altar
 * recipes that bind them. A making of it draws {@code essence} through the organ's relays, and the organ plays its score.
 * <p>
 * Its name is the translation key {@code <namespace>.abomination.form.<path>}. Its skins are {@code <namespace>:textures/entity/abomination/<path>.png}
 * for the maker's blood and {@code <path>_quickened.png} and {@code <path>_ichor.png} for the others, laid out as VoidHeart's own, and its wounds
 * {@code wounds/<path>_1.png} to {@code _3}. The trims along its bodies' backs are a {@link BodyContributor} registered on the client.
 *
 * @param essence the essence a making of it draws
 * @param stats   how it bends its bodies' numbers
 * @param remains what its bodies leave when they die, one to five of them by size
 * @param burst   the block whose shards its body bursts into when it dies in its player's place
 * @param voice   its bodies' sounds
 * @param score   the written piece the organ plays for it, read from {@code data/<namespace>/voidheart/organ_score/<path>.json} in the addon's own jar,
 *                never a datapack; null for the hymn the organ writes from the making's seed
 */
@ApiStatus.Experimental
public record FormDefinition(Essence essence, FormStats stats, Supplier<Item> remains, Supplier<BlockState> burst, FormVoice voice, @Nullable Identifier score)
{
}
