package net.voxelindustry.voidheart.common.content.palatine.reliquary;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.footman.Footman;
import net.voxelindustry.voidheart.common.world.palatine.Reliquary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * A company of Footmen drawn to a reliquary's lit socket: each runs to ink at its post and rises out of the floor across the way out of the bay, one after
 * another, facing whoever lit it, whom their masks turn on. They keep that place after. Unsaved: those not come yet when the world stops never do.
 */
public final class DrawnFootmen
{
    /** How far off a company feels a socket lit, how near one of its own the others of it stand, and how many come. */
    private static final double FELT = 128, COMPANY = 40;
    private static final int MOST = 8;
    /** Nearer than this to the way out, they are there already and see for themselves. */
    private static final double THERE = 20;
    /** How long after the socket is lit the first rises, and between two. */
    private static final int FIRST = 50, EACH = 4;
    /** Where they stand, out from the case and apart: four to a rank. */
    private static final double OUT = 12, RANK = 2.5, APART = 2.2;
    private static final int ABREAST = 4;

    private record Coming(ServerLevel level, UUID footman, UUID player, Vec3 at, float yaw, long tick)
    {
    }

    private static final List<Coming> COMING = new ArrayList<>();

    private DrawnFootmen()
    {
    }

    static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(DrawnFootmen::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> COMING.clear());
    }

    /** @return how many come */
    public static int draw(ServerLevel level, Reliquary.Site site, ServerPlayer player)
    {
        var mouth = new Vec3(site.x() + 0.5 + site.dx() * OUT, site.floor(), site.z() + 0.5 + site.dz() * OUT);
        var standing = level.getEntitiesOfClass(Footman.class, new AABB(mouth, mouth).inflate(FELT), footman -> footman.isAlive() && !footman.isDormant()
                && footman.phase() == Footman.Phase.POST && footman.distanceToSqr(mouth) > THERE * THERE
                && COMING.stream().noneMatch(coming -> coming.footman().equals(footman.getUUID())));
        var nearest = standing.stream().min(Comparator.comparingDouble(footman -> footman.distanceToSqr(mouth))).orElse(null);
        if (nearest == null)
            return 0;
        var company = standing.stream().filter(footman -> footman.distanceToSqr(nearest) < COMPANY * COMPANY)
                .sorted(Comparator.comparingDouble(footman -> footman.distanceToSqr(nearest))).limit(MOST).toList();
        float yaw = (float) Math.toDegrees(Math.atan2(site.dx(), -site.dz()));
        int come = 0;
        for (int place = 0; place < MOST && come < company.size(); place++)
        {
            double aside = (place % ABREAST - (ABREAST - 1) / 2.0) * APART;
            double out = place / ABREAST * RANK;
            var at = mouth.add(site.dx() * out - site.dz() * aside, 0, site.dz() * out + site.dx() * aside);
            var footman = company.get(come);
            if (!level.noCollision(footman, footman.getType().getDimensions().makeBoundingBox(at).deflate(1.0E-3))
                    || !level.getBlockState(BlockPos.containing(at).below()).isCollisionShapeFullBlock(level, BlockPos.containing(at).below()))
                continue;
            COMING.add(new Coming(level, footman.getUUID(), player.getUUID(), at, yaw, level.getGameTime() + FIRST + (long) come * EACH));
            come++;
        }
        return come;
    }

    private static void tick(ServerLevel level)
    {
        if (COMING.isEmpty())
            return;
        long now = level.getGameTime();
        for (var iterator = COMING.iterator(); iterator.hasNext(); )
        {
            var coming = iterator.next();
            if (coming.level() != level || coming.tick() > now)
                continue;
            iterator.remove();
            if (level.getEntity(coming.footman()) instanceof Footman footman && footman.isAlive() && footman.phase() == Footman.Phase.POST)
                footman.riseAt(level, coming.at(), coming.yaw(), level.getServer().getPlayerList().getPlayer(coming.player()));
        }
    }
}
