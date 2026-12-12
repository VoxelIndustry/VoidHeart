package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth;

/**
 * When a breach's gorgers may spin cocoons: once every rib of it stands, while fewer than {@link InvasionBalance#COCOON_NEST} cocoons stand round it, and
 * for a shoggoth's, while fewer than that many cocoons and shoggoths do. Shoggoths left standing never keep spreaders from being spun, so a breach left to
 * itself still seeds infestations.
 */
public final class Cocoons
{
    // How far past its reach a breach still counts its cocoons and shoggoths
    private static final int NEST_MARGIN = 16;
    // How far from the core a gorger may spin, every way, up and down too: it feeds within GRAZE_RANGE of it, chewing from a few blocks off what it
    // eats, and a spreader's cocoon hangs from a wall a little further off
    private static final int CHEW_STANDOFF = 3;
    private static final int SPUN_REACH    = InvasionBalance.GRAZE_RANGE + CHEW_STANDOFF + InvasionBalance.SPREADER_WALL_REACH;

    private Cocoons()
    {
    }

    public static boolean nestHasRoom(ServerLevel level, long node, boolean spreader)
    {
        var breach = BreachState.get(level).breach(node);
        if (breach == null || !breach.isFormed() || breach.ribs() < InvasionBalance.RIBS)
            return false;
        return (spreader ? cocoons(level, breach) : nested(level, breach)) < InvasionBalance.COCOON_NEST;
    }

    private static int cocoons(ServerLevel level, Breach breach)
    {
        return level.getEntitiesOfClass(BreachCocoon.class, area(breach), cocoon -> cocoon.isAlive()).size();
    }

    /**
     * Whether a cocoon at a spot would count in its breach's nest, so none is spun where the nest can't see it, such as down a cave far under.
     */
    public static boolean counted(ServerLevel level, long node, Vec3 at)
    {
        var breach = BreachState.get(level).breach(node);
        return breach != null && area(breach).contains(at);
    }

    private static AABB area(Breach breach)
    {
        double reach = Math.max(BreachGrowth.reach(breach.ribs()) + NEST_MARGIN, SPUN_REACH);
        var middle = Vec3.atBottomCenterOf(breach.core());
        return new AABB(middle, middle).inflate(reach, SPUN_REACH, reach);
    }

    /**
     * How many cocoons, roe, shoggoths and skates stand round a breach.
     */
    public static int nested(ServerLevel level, Breach breach)
    {
        return level.getEntitiesOfClass(Mob.class, area(breach), mob -> mob.isAlive() && (mob instanceof BreachCocoon || mob instanceof LesserShoggoth || mob instanceof Skate)).size();
    }
}
