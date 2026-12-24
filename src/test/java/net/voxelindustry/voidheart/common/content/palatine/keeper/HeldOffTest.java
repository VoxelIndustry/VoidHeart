package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class HeldOffTest
{
    private static final long KEY = Palatine.key(20_261_222L);
    private static final int CELLS = 3;

    /** No servant of the halls is posted in a disruption field, and Footmen stand along the edges of most, turned to the pylon with it in their sight. */
    @Test
    void servantsKeepOutAndWatchFromTheEdge()
    {
        var sites = new HashSet<Long>();
        var watched = new HashSet<Long>();
        int watchers = 0;
        for (int j = -CELLS; j <= CELLS; j++)
        {
            for (int i = -CELLS; i <= CELLS; i++)
            {
                var node = new NodePos(i, j);
                var plan = PalatinePlans.get(KEY, node);
                plan.sites.stream().filter(site -> NodePos.containing(site.pylons().getFirst().x(), site.pylons().getFirst().z()).equals(node)).forEach(site -> sites.add(site.id()));
                for (var post : PalatinePosts.of(KEY, node))
                {
                    for (var site : plan.sites)
                        assertFalse(site.holds(post.x(), post.y(), post.z()), post + " stands in a field of " + site.id());
                }
                for (var post : HeldOff.watch(KEY, node))
                {
                    watchers++;
                    // Vanilla's yaw 0 looks south, turning toward the west
                    double yaw = Math.toRadians(post.yaw());
                    var pylon = plan.sites.stream().flatMap(site -> site.pylons().stream()).filter(one -> Math.abs(away(one, post) - WreckSite.Pylon.REACH - 2.5) < 2)
                            .filter(one -> -Math.sin(yaw) * (one.x() - post.x()) + Math.cos(yaw) * (one.z() - post.z()) > 0.9 * Math.hypot(one.x() - post.x(), one.z() - post.z()))
                            .findFirst().orElse(null);
                    assertNotNull(pylon, post + " should stand at the edge of a pylon's field, turned to it");
                    plan.sites.stream().filter(site -> site.pylons().contains(pylon)).forEach(site -> watched.add(site.id()));
                }
            }
        }
        // A pylon's own cell may lie past those looked at, though its field reaches into one
        watched.retainAll(sites);
        System.out.printf("%d watchers round %d of %d sites%n", watchers, watched.size(), sites.size());
        assertFalse(sites.isEmpty(), "There should be sites to hold them off");
        assertTrue(watched.size() * 2 >= sites.size(), "Most sites should be watched, " + watched.size() + " of " + sites.size() + " are");
    }

    private static double away(WreckSite.Pylon pylon, PalatinePosts.Post post)
    {
        double dx = post.x() - pylon.x(), dy = post.y() - pylon.y() - WreckSite.Pylon.CORE, dz = post.z() - pylon.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
