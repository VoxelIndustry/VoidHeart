package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a litany does when cast, in place of what its element and form would. Its cost is drawn from its carrier's charge of the rune's element, as any cast's.
 */
public interface LitanyCast
{
    /**
     * Charge one cast draws, as the server of this level has it.
     */
    int cost(Level level);

    /**
     * Charge one cast draws as far as this side knows, where there is no level to ask: for how much a staff holding it keeps.
     */
    int demand();

    /**
     * Ticks before its carrier answers again.
     */
    int cooldown();

    /**
     * Casts it, once paid, from the carrier held in that hand, or from the Assault Staff while {@link AssaultStaff#firing} names one.
     */
    void cast(ServerLevel level, Player caster, InteractionHand hand);

    /**
     * Why it won't answer the caster now, checked before anything is paid, or null when it will. The key follows {@code voidheart.rune_staff.}.
     */
    default @Nullable String refusal(ServerLevel level, Player caster)
    {
        return null;
    }

    /**
     * What the caster is told when it won't answer, or null when it will. An addon's litany words its own.
     */
    default @Nullable Component refusalMessage(ServerLevel level, Player caster)
    {
        var key = refusal(level, caster);
        return key == null ? null : Component.translatable(MODID + ".rune_staff." + key);
    }

    /**
     * A slate graved with it, for its page to show one way it is laid out, or null for none.
     */
    default @Nullable Rune example()
    {
        return null;
    }
}
