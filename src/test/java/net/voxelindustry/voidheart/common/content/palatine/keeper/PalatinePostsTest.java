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
        int cells = 0, posts = 0, vergers = 0;
        for (int j = -2; j <= 2; j++)
        {
            for (int i = -2; i <= 2; i++)
            {
                var node = new NodePos(i, j);
                cells++;
                var ground = PalatinePosts.ground(PalatinePlans.get(KEY, node));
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
        System.out.println("PALLBEARERS " + posts + " in " + cells + " cells, " + vergers + " vergers");
        assertTrue(vergers >= cells / 12 && vergers <= cells * 2 / 5, vergers + " vergers in " + cells + " cells");
        assertTrue(posts >= cells / 10 && posts <= cells * 2 / 5, posts + " in " + cells + " cells");
    }
}
