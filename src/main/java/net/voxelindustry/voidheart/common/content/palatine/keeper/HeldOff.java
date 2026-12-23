package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * What the machines' disruption fields do to the posts of the halls' servants: none is posted where one bars it, and Footmen stand along the edge of each,
 * turned in to the pylon they can't come to. Pure and unit tested with the rest of the posts.
 */
final class HeldOff
{
    /** How far past a field's edge the great ones keep, whose offices take them about, and the rest. */
    private static final int GREAT = 9, SMALL = 4;
    /** How far out from the core a watcher stands, how many ways round are tried and the most of them round one site. */
    private static final double WATCH = WreckSite.Pylon.REACH + 2.5;
    private static final int WAYS = 40, MOST = 10;
    /** How far below and above a pylon's own floor its watchers stand, a storey at a time, and how near two of them come. */
    private static final int[] STOREYS = { 0, 1, -1, 2, 3 };
    private static final double APART = 6;

    private HeldOff()
    {
    }

    /** Takes out every post a field holds, both of two Gisants and the whole of a company if it holds any of them. */
    static void leaveOut(long key, NodePos node, List<PalatinePosts.Post> posts)
    {
        var sites = PalatinePlans.get(key, node).sites;
        if (sites.isEmpty())
            return;
        var kinds = new HashSet<PalatinePosts.Kind>();
        var barred = new HashSet<PalatinePosts.Post>();
        for (int i = 0; i < posts.size(); i++)
        {
            var post = posts.get(i);
            boolean great = post.kind() == PalatinePosts.Kind.PALLBEARER || post.kind() == PalatinePosts.Kind.VERGER;
            if (sites.stream().noneMatch(site -> near(site, post.x(), post.y(), post.z(), great ? GREAT : SMALL)))
                continue;
            barred.add(post);
            if (post.kind() == PalatinePosts.Kind.FOOTMAN || post.kind() == PalatinePosts.Kind.NIGHTJAR)
                kinds.add(post.kind());
            // The first of two carries 1 and the second follows it
            if (post.kind() == PalatinePosts.Kind.GISANT)
                barred.add(posts.get(post.run() > 0 ? i + 1 : i - 1));
        }
        posts.removeIf(post -> barred.contains(post) || kinds.contains(post.kind()));
    }

    private static boolean near(WreckSite site, int x, int y, int z, double margin)
    {
        double reach = WreckSite.Pylon.REACH + margin;
        return site.pylons().stream().anyMatch(pylon -> away(pylon, x, y, z) <= reach);
    }

    private static double away(WreckSite.Pylon pylon, double x, double y, double z)
    {
        double dx = x - pylon.x(), dy = y - pylon.y() - WreckSite.Pylon.CORE, dz = z - pylon.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Footmen along the edges of the fields near a cell, those of them that stand in it, spread evenly round where there is ground and a clear sight of the core. */
    static List<PalatinePosts.Post> watch(long key, NodePos node)
    {
        var plan = PalatinePlans.get(key, node);
        var ground = PalatinePosts.ground(plan);
        var posts = new ArrayList<PalatinePosts.Post>();
        for (var site : plan.sites)
        {
            var round = new ArrayList<PalatinePosts.Post>();
            for (var pylon : site.pylons())
            {
                for (int storey : STOREYS)
                {
                    int y = pylon.y() + storey * Palatine.STOREY;
                    double high = y - pylon.y() - WreckSite.Pylon.CORE;
                    double across = Math.sqrt(Math.max(0, WATCH * WATCH - high * high));
                    if (across < 8)
                        continue;
                    // A few ways at a time, so that those there is room for don't crowd one side
                    for (int n = 0; n < WAYS && round.size() < MOST; n++)
                    {
                        double angle = n * 7 % WAYS * 2 * Math.PI / WAYS;
                        int x = (int) Math.floor(pylon.x() + 0.5 + Math.cos(angle) * across), z = (int) Math.floor(pylon.z() + 0.5 + Math.sin(angle) * across);
                        if (!PalatinePosts.inside(node, x, z, 1) || !FootmanCompanies.stands(ground, node, x, y, z) || near(site, x, y, z, 1)
                                || plan.sites.stream().anyMatch(other -> other != site && near(other, x, y, z, 1)) || PalatinePosts.isArrival(key, plan, x, y, z)
                                || round.stream().anyMatch(post -> Math.hypot(post.x() - x, post.z() - z) < APART && Math.abs(post.y() - y) < Palatine.STOREY)
                                || !sees(key, x, y, z, pylon))
                            continue;
                        round.add(new PalatinePosts.Post(PalatinePosts.Kind.FOOTMAN, x, y, z, (float) Math.toDegrees(Math.atan2(x + 0.5 - pylon.x() - 0.5, pylon.z() - z)), -1));
                    }
                }
            }
            posts.addAll(round);
        }
        return posts;
    }

    /** Whether nothing but glass stands between a watcher's eyes and a pylon's core, but for the pylon's own mast. */
    private static boolean sees(long key, int x, int y, int z, WreckSite.Pylon pylon)
    {
        double fromX = x + 0.5, fromY = y + 1.7, fromZ = z + 0.5;
        double toX = pylon.x() + 0.5, toY = pylon.y() + WreckSite.Pylon.CORE + 0.5, toZ = pylon.z() + 0.5;
        for (double t = 0; t < 0.97; t += 0.01)
        {
            if (PalatinePlans.materialAt(key, (int) Math.floor(fromX + (toX - fromX) * t), (int) Math.floor(fromY + (toY - fromY) * t), (int) Math.floor(fromZ + (toZ - fromZ) * t)).isOpaque())
                return false;
        }
        return true;
    }
}
