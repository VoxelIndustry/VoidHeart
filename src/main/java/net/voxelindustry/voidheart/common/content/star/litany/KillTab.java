package net.voxelindustry.voidheart.common.content.star.litany;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/** What one cast's kills give its caster and its star back, the star never more in all than the cast drew. */
final class KillTab
{
    private final Player caster;
    private final UUID   star;
    private final float  mends;
    private final double givesBack;
    private final double draws;
    private double       given;

    KillTab(Player caster, UUID star, float mends, double givesBack, double draws)
    {
        this.caster = caster;
        this.star = star;
        this.mends = mends;
        this.givesBack = givesBack;
        this.draws = draws;
    }

    void killed(ServerLevel level)
    {
        if (mends > 0 && caster.isAlive())
            caster.heal(mends);
        double back = Math.min(givesBack, draws - given);
        if (back <= 0 || caster.hasInfiniteMaterials())
            return;
        given += back;
        StarDraw.giveBack(level.getServer(), star, back);
    }
}
