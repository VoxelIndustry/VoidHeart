package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Territory;
import org.jspecify.annotations.Nullable;

final class Front
{
    final Territory land;
    final double    thirst;
    boolean         held;
    boolean         joined;
    boolean         seen;
    /** Whether a scout looks on from beside it, and whether a raider is loose there. */
    boolean         watched;
    boolean         harried;
    /** How many joined territories would be cut off with this one gone. */
    int             behind;
    int             taking;
    int             foughtFor;
    int             razedFor;
    double          steeped;
    /** What it never heals of, left from a war before this one. */
    double          scar;
    double          walls;
    double          works;
    double          levy;
    /** The rite last poured on it, and how long till the land takes another. */
    @Nullable Aid   aid;
    int             aidRest;

    Front(Territory land)
    {
        this.land = land;
        this.thirst = WarBalance.THIRST * land.site().thirst;
    }

    boolean under(Aid rite)
    {
        return aid == rite && rite.works(aidRest);
    }

    boolean spent()
    {
        return steeped >= thirst;
    }

    boolean raisesHosts()
    {
        return !held && razedFor == 0 && land.site().musters();
    }
}
