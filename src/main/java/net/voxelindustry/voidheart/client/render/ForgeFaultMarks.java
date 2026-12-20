package net.voxelindustry.voidheart.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.beam.FormationFault;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * When a forge marks where its fault lies: while its player looks at the forge or the marked block, and a while after, and a while after the fault
 * changes with them near, so a block set wrong answers at once without turning back to the forge. A forge first seen with a fault, as a world
 * loads, waits to be looked at.
 */
final class ForgeFaultMarks
{
    static final int    LINGER_TICKS = 10 * 20;
    static final double NOTICE_RANGE = 48;

    private static final Map<ShatterForgeTile, Seen> SEEN = new WeakHashMap<>();

    private static final class Seen
    {
        @Nullable
        private List<FormationFault> faults;
        private long                 until = Long.MIN_VALUE;
        /** When the marks last came up, or the faults they show last changed. */
        private long                 since = Long.MIN_VALUE;
        private boolean              showing;
    }

    private ForgeFaultMarks()
    {
    }

    static boolean shows(ShatterForgeTile forge, List<FormationFault> faults, long now)
    {
        var seen = SEEN.get(forge);
        if (seen == null)
        {
            seen = new Seen();
            seen.faults = faults;
            SEEN.put(forge, seen);
        }
        else if (!faults.equals(seen.faults))
        {
            seen.faults = faults;
            seen.since = now;
            if (isNear(forge))
                seen.until = now + LINGER_TICKS;
        }

        var shown = faults.stream().anyMatch(FormationFault::isPlaced);
        if (shown && isLookingAt(forge, faults))
            seen.until = now + LINGER_TICKS;
        shown &= now < seen.until;
        if (shown && !seen.showing)
            seen.since = now;
        seen.showing = shown;
        return shown;
    }

    /**
     * @return the tick the forge's marks came up or last changed, while they show, for what plays from then on
     */
    static long since(ShatterForgeTile forge)
    {
        var seen = SEEN.get(forge);
        return seen == null || !seen.showing ? Long.MIN_VALUE : seen.since;
    }

    private static boolean isNear(ShatterForgeTile forge)
    {
        var player = Minecraft.getInstance().player;
        return player != null && player.position().closerThan(net.minecraft.world.phys.Vec3.atCenterOf(forge.getBlockPos()), NOTICE_RANGE);
    }

    private static boolean isLookingAt(ShatterForgeTile forge, List<FormationFault> faults)
    {
        if (!(Minecraft.getInstance().hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return false;
        var pos = hit.getBlockPos();
        return pos.equals(forge.getBlockPos()) || faults.stream().anyMatch(fault -> pos.equals(fault.at()) || pos.equals(fault.expected()));
    }
}
