package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.Sleeper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PalatinePostsTest
{
    private static final long KEY = Palatine.key(20_261_222L);

    @Test
    void keepersAreFewAndEachHasRoomToStandAndToWalk()
    {
        int cells = 0, posts = 0, vergers = 0, roosts = 0, court = 0, guards = 0, maidens = 0, companies = 0, most = 0;
        var ways = new java.util.TreeMap<String, Integer>();
        for (int j = -2; j <= 2; j++)
        {
            for (int i = -2; i <= 2; i++)
            {
                var node = new NodePos(i, j);
                cells++;
                var ground = PalatinePosts.ground(PalatinePlans.get(KEY, node));
                long hung = PalatinePosts.of(KEY, node).stream().filter(post -> post.kind() == PalatinePosts.Kind.NIGHTJAR).count();
                assertTrue(hung == 0 || hung == NightjarBalance.ROOST, hung + " in a roost at " + node);
                var gisants = PalatinePosts.of(KEY, node).stream().filter(post -> post.kind() == PalatinePosts.Kind.GISANT).toList();
                for (int n = 0; n < gisants.size(); n += 2)
                {
                    // Two and two, each for a figure standing whole
                    var first = figure(node, gisants.get(n));
                    var second = figure(node, gisants.get(n + 1));
                    assertEquals(1, gisants.get(n).run());
                    assertEquals(0, gisants.get(n + 1).run());
                    assertNotEquals(first, second);
                    assertEquals(first.door(), second.door());
                    assertEquals(first.yaw(), second.yaw());
                    if (first.door())
                        guards++;
                    else
                        court++;
                }
                // Those watching a disruption field from its edge stand in no company
                var company = PalatinePosts.of(KEY, node).stream().filter(post -> post.kind() == PalatinePosts.Kind.FOOTMAN && post.run() >= 0).toList();
                if (!company.isEmpty())
                {
                    companies++;
                    most = Math.max(most, company.size());
                    company(ground, company);
                    var first = company.getFirst();
                    PalatinePlans.get(KEY, node).spots.stream().filter(spot -> spot.y() == first.y()).min(java.util.Comparator.comparingDouble(spot -> Math.hypot(spot.x() - first.x(), spot.z() - first.z())))
                            .ifPresent(spot -> ways.merge(spot.kindOf(), 1, Integer::sum));
                }
                for (var post : PalatinePosts.of(KEY, node))
                {
                    if (post.kind() == PalatinePosts.Kind.GISANT || post.kind() == PalatinePosts.Kind.FOOTMAN)
                        continue;
                    assertEquals(node, NodePos.containing(post.x(), post.z()));
                    if (post.kind() == PalatinePosts.Kind.HANDMAIDEN)
                    {
                        maidens++;
                        var seat = HandmaidenSeat.inWall(new BlockPos(post.x(), post.y(), post.z()), Direction.fromYRot(post.yaw()));
                        assertTrue(seat.faced(ground, 0, 0) && seat.room(ground) >= 0.95, post + " has no whole wall to be in");
                        assertTrue(seat.inReach(ground), post + " hangs its mask out of reach");
                        for (int hand = 0; hand < HandmaidenBalance.HANDS; hand++)
                            assertTrue(Math.abs(HandmaidenArms.rest(ground, seat, hand).x) > 2, post + " has no stone under hand " + hand);
                        continue;
                    }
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
        System.out.println("PALLBEARERS " + posts + " in " + cells + " cells, " + vergers + " vergers, " + roosts + " roosts, " + court + " pairs among sleepers, " + guards + " by doors, " + maidens + " handmaidens");
        System.out.println("FOOTMEN " + companies + " companies of up to " + most + ", by " + ways);
        assertTrue(companies >= cells / 3 && companies <= cells * 3 / 4, companies + " companies in " + cells + " cells");
        assertTrue(maidens >= cells / 5 && maidens <= cells * 3 / 5, maidens + " handmaidens in " + cells + " cells");
        assertTrue(court > 0 && court <= cells && guards > 0 && guards <= cells, court + " pairs among sleepers and " + guards + " by doors in " + cells + " cells");
        assertTrue(roosts >= cells / 5 && roosts <= cells * 7 / 10, roosts + " roosts in " + cells + " cells");
        assertTrue(vergers >= cells / 12 && vergers <= cells * 2 / 5, vergers + " vergers in " + cells + " cells");
        assertTrue(posts >= cells / 10 && posts <= cells * 2 / 5, posts + " in " + cells + " cells");
    }

    /** Two files of a company, across from one another, each with ground under them and room over it. */
    private static void company(HallGround ground, java.util.List<PalatinePosts.Post> company)
    {
        assertTrue(company.size() >= 8 && company.size() <= 24 && company.size() % 2 == 0, company.size() + " in a company");
        assertEquals(1, company.stream().filter(post -> post.run() > 0).count());
        assertEquals(company.size(), company.stream().distinct().count());
        int half = company.getFirst().run();
        assertTrue(half > 0);
        for (var post : company)
        {
            assertEquals(company.getFirst().y(), post.y());
            assertTrue(ground.solid(post.x(), post.y() - 1, post.z()), post + " has no ground");
            for (int up = 0; up < 3; up++)
                assertFalse(ground.solid(post.x(), post.y() + up, post.z()), post + " stands in the stone");
            // Facing another across the way, who faces them
            double yaw = Math.toRadians(post.yaw());
            int x = post.x() - (int) Math.round(Math.sin(yaw)) * half * 2, z = post.z() + (int) Math.round(Math.cos(yaw)) * half * 2;
            assertTrue(company.stream().anyMatch(other -> other.x() == x && other.z() == z && Math.abs(net.minecraft.util.Mth.wrapDegrees(other.yaw() - post.yaw())) == 180), post + " faces nobody");
        }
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

    private static Sleeper figure(NodePos node, PalatinePosts.Post post)
    {
        var plan = PalatinePlans.get(KEY, node);
        var found = plan.sleepers.stream().filter(sleeper -> sleeper.x() == post.x() && sleeper.y() == post.y() && sleeper.z() == post.z()).findFirst().orElse(null);
        assertNotNull(found, post + " stands for no figure");
        assertEquals(found.yaw(), post.yaw());
        return found;
    }
}
