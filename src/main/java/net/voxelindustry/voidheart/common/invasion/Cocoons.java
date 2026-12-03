package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth;

/**
 * When a breach's gorgers may spin cocoons: once every rib of it stands, while fewer than {@link InvasionBalance#COCOON_NEST} cocoons and shoggoths stand
 * round it.
 */
public final class Cocoons
{
    // How far past its reach a breach still counts its cocoons and shoggoths
    private static final int NEST_MARGIN = 16;

    private Cocoons()
    {
    }

    public static boolean nestHasRoom(ServerLevel level, long node)
    {
        var breach = BreachState.get(level).breach(node);
        if (breach == null || !breach.isFormed() || breach.ribs() < InvasionBalance.RIBS)
            return false;
        return nested(level, breach) < InvasionBalance.COCOON_NEST;
    }

    /**
     * How many cocoons and shoggoths stand round a breach.
     */
    public static int nested(ServerLevel level, Breach breach)
    {
        double reach = BreachGrowth.reach(breach.ribs()) + NEST_MARGIN;
        var middle = Vec3.atBottomCenterOf(breach.core());
        var around = new AABB(middle, middle).inflate(reach, 32, reach);
        return level.getEntitiesOfClass(Mob.class, around, mob -> mob.isAlive() && (mob instanceof BreachCocoon || mob instanceof LesserShoggoth)).size();
    }
}
