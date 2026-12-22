package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PalatinePostsTest
{
    private static final long KEY = Palatine.key(20_261_222L);

    @Test
    void keepersAreFewAndEachHasRoomToStandAndToWalk()
    {
        int cells = 0, posts = 0, vergers = 0, roosts = 0;
        for (int j = -2; j <= 2; j++)
        {
            for (int i = -2; i <= 2; i++)
            {
                var node = new NodePos(i, j);
                cells++;
                var ground = PalatinePosts.ground(PalatinePlans.get(KEY, node));
                long hung = PalatinePosts.of(KEY, node).stream().filter(post -> post.kind() == PalatinePosts.Kind.NIGHTJAR).count();
                assertTrue(hung == 0 || hung == NightjarBalance.ROOST, hung + " in a roost at " + node);
                for (var post : PalatinePosts.of(KEY, node))
                {
                    assertEquals(node, NodePos.containing(post.x(), post.z()));
                    if (post.kind() == PalatinePosts.Kind.VERGER)
                    {
                        vergers++;
                        var pier = Pier.at(ground, post.x(), post.z(), post.y());
                        assertNotNull(pier, post + " has no pier to hold");
                        assertEquals(post.y(), pier.base());
                        assertTrue(pier.onFloor(ground) && post.run() > 0, post + " can't be walked up to or has nowhere to go over to");
                        // Wherever its head has wound to by the time it is roused
                        for (double along = 0; along < pier.track().length(); along += 12)
                            assertTrue(waysOver(ground, node, pier, along) > 0, post + " has nowhere to go over to from " + along);
                        continue;
                    }
                    if (post.kind() == PalatinePosts.Kind.NIGHTJAR)
                    {
                        int vault = post.y() + NightjarBalance.HANG;
                        assertTrue(NightjarRoost.holds(ground, post.x(), vault, post.z()), post + " has no vault to hang from");
                        assertEquals(vault, NightjarRoost.vaultOver(ground, post.x(), post.y(), post.z(), NightjarBalance.HANG));
                        if (post.run() > 0)
                        {
                            roosts++;
                            assertFalse(ground.solid(post.x(), post.y() - post.run(), post.z()), post + " has no floor to be seen from");
                            assertTrue(ground.solid(post.x(), post.y() - post.run() - 1, post.z()), post + " has no floor to be seen from");
                        }
                        continue;
                    }
                    posts++;
                    for (int run = 0; run <= post.run(); run += 4)
                    {
                        var at = PallbearerGait.place(post.x() + 0.5, post.z() + 0.5, post.yaw(), run, 0);
                        assertTrue(PallbearerBody.fits(ground, at[0], post.y(), at[1], post.yaw()), post + " has no room " + run + " blocks on");
                    }
                }
            }
        }
        System.out.println("PALLBEARERS " + posts + " in " + cells + " cells, " + vergers + " vergers, " + roosts + " roosts");
        assertTrue(roosts >= cells / 5 && roosts <= cells * 7 / 10, roosts + " roosts in " + cells + " cells");
        assertTrue(vergers >= cells / 12 && vergers <= cells * 2 / 5, vergers + " vergers in " + cells + " cells");
        assertTrue(posts >= cells / 10 && posts <= cells * 2 / 5, posts + " in " + cells + " cells");
    }

    private static int waysOver(HallGround ground, NodePos node, Pier pier, double along)
    {
        int ways = 0;
        for (var side : Pier.SIDES)
        {
            int x = pier.x() + side[0] * Palatine.DECK_PIER_GRID, z = pier.z() + side[1] * Palatine.DECK_PIER_GRID;
            // Its plan alone says what is round it only well inside its cell
            if (x < node.minX() + 20 || x > node.maxX() - 20 || z < node.minZ() + 20 || z > node.maxZ() - 20)
                continue;
            var to = Pier.at(ground, x, z, pier.base());
            if (to != null && pier.levelWith(to) && PierCrossing.find(ground, pier.track(), along, to.track(), to.base() + VergerBalance.BAR_HEIGHT) != null)
                ways++;
        }
        return ways;
    }
}
