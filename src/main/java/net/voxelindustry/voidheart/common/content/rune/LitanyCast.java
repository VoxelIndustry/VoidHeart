package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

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
     * Casts it, once paid, from the carrier held in that hand.
     */
    void cast(ServerLevel level, Player caster, InteractionHand hand);
}
