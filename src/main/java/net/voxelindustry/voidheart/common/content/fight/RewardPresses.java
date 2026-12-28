package net.voxelindustry.voidheart.common.content.fight;

import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Tells a new press of the use key on a reward from the same press still held, which repeats every few ticks and would otherwise carry off every
 * mate's share at once. Not saved.
 */
public final class RewardPresses
{
    /** Uses this close together are one press, or one double click. */
    private static final int SAME_PRESS_TICKS = 10;

    private static final Map<UUID, Long> LAST = new HashMap<>();

    private RewardPresses()
    {
    }

    /**
     * Notes this use of a reward.
     *
     * @param owner whose share it would take
     * @return whether it would take another's share without a press of its own
     */
    public static boolean heldOver(Player player, Optional<UUID> owner)
    {
        long now = player.level().getGameTime();
        var last = LAST.put(player.getUUID(), now);
        // A time ahead of now was noted in another world
        boolean held = last != null && now >= last && now - last < SAME_PRESS_TICKS;
        return held && owner.isPresent() && !owner.get().equals(player.getUUID());
    }
}
