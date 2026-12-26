package net.voxelindustry.voidheart.api.rune;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * What a litany does when a Rune Staff or a Void Armor's Assault Staff casts it, in place of what its glyphs would. Register it with
 * {@link net.voxelindustry.voidheart.api.VoidHeartRegistrar#litanyCast} under the id of the litany's arrangement, which the addon ships as data in
 * {@code data/<namespace>/voidheart/litany/<path>.json}: the glyphs it holds, by id, and which of them touch. A research teaches it by listing it in
 * {@code litanies}; to anyone who doesn't know it, the rune stays an ordinary one.
 * <p>
 * Its name is the translation key {@code litany.<namespace>.<path>}, what its research page says it does {@code <namespace>.page.litany.<path>} and what
 * the Graving Table foretells {@code <namespace>.foretell.litany.does.<path>}. If two litanies share an arrangement, VoidHeart's own answer first, then by
 * id, and a warning is logged.
 */
public interface LitanyCast
{
    /** Charge of the rune's element one cast draws from the staff; the staff holds more to fit it. */
    int cost();

    /** Ticks before the staff casts again. */
    int cooldown();

    /** Casts it, once paid, from the staff held in that hand. An Assault Staff is held in neither: it passes the main hand, whatever that holds. */
    void cast(ServerLevel level, Player caster, InteractionHand hand);

    /** Why it won't answer the caster now, told to them before anything is paid, or null when it will. */
    default @Nullable Component refusal(ServerLevel level, Player caster)
    {
        return null;
    }
}
