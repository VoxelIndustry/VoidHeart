package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.conquest.muster.Departure;
import net.voxelindustry.voidheart.common.content.conquest.muster.MarchWay;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterRanks;
import net.voxelindustry.voidheart.common.content.conquest.muster.Musters;
import net.voxelindustry.voidheart.common.content.conquest.muster.Trail;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * A squad's way from its ranks along a road, each of it where a real one's march would have them, once held up on the way. Pure and unit tested.
 *
 * @param road    where it goes from its perch on, straight from point to point
 * @param halts   how far along the head is held up
 * @param departs when its skull is finished, and {@code resumes} when whatever held it up is gone
 */
record StagedMarch(BlockPos perch, Direction front, int size, List<Vec3> road, double halts, Moment departs, Moment resumes)
{
    private static final double LEADS_OVER = 2.5, SAME = 1.0E-6;

    StagedMarch
    {
        road = List.copyOf(road);
    }

    /** Where the skull lies before it lifts. */
    Vec3 perched()
    {
        return Vec3.atBottomCenterOf(perch).add(0, Musters.PERCHED, 0);
    }

    List<Leg> head()
    {
        var legs = new ArrayList<Leg>();
        double forms = MusterRanks.formsAt(size, true);
        legs.add(new Leg(after(departs, Departure.HOOD), Vec3.atBottomCenterOf(perch).add(0, LEADS_OVER, 0), Departure.RISEN - Departure.HOOD));
        legs.add(new Leg(after(departs, Departure.RISEN), along(forms, 0).add(0, LEADS_OVER, 0), Departure.MARCH - Departure.RISEN));
        walk(legs, forms, 0, 0, LEADS_OVER);
        return legs;
    }

    List<Leg> soldier(int place)
    {
        var slot = MusterRanks.slot(place, size, true);
        var legs = new ArrayList<Leg>();
        walk(legs, MusterRanks.ahead(place), slot.behind(), slot.side() * MarchWay.FILE, 0);
        return legs;
    }

    /** How long after the head has set out somebody so far behind it comes to a place on the road. */
    int reaches(double along, double behind)
    {
        return (int) Math.round((along + behind - MusterRanks.formsAt(size, true)) / Trail.PACE);
    }

    private void walk(List<Leg> legs, double from, double behind, double aside, double over)
    {
        var turns = new TreeSet<Double>();
        double gone = 0;
        for (int i = 1; i < road.size(); i++)
        {
            gone += road.get(i).distanceTo(road.get(i - 1));
            turns.add(gone - (i == road.size() - 1 ? behind : 0));
        }
        turns.add(halts - behind);
        double at = from;
        for (double to : turns)
        {
            if (to <= at + SAME)
                continue;
            int sets = reaches(at, behind), comes = reaches(to, behind);
            boolean held = at + behind >= halts - SAME;
            var moment = held ? after(resumes, sets - reaches(halts, 0)) : after(departs, Departure.MARCH + sets);
            legs.add(new Leg(moment, along(to, aside).add(0, over, 0), Math.max(1, comes - sets)));
            at = to;
        }
    }

    /** A place on the road, so far to the right of its middle and out round its corners. */
    Vec3 along(double far, double aside)
    {
        double left = far;
        for (int i = 1; i < road.size(); i++)
        {
            var step = road.get(i).subtract(road.get(i - 1));
            double length = step.length();
            if (left > length + SAME && i < road.size() - 1)
            {
                left -= length;
                continue;
            }
            var way = step.scale(1 / length);
            var at = road.get(i - 1).add(way.scale(left));
            var next = i < road.size() - 1 && left > length - SAME ? road.get(i + 1).subtract(road.get(i)).normalize() : way;
            var out = right(way).add(right(next));
            return at.add(out.scale(2 * aside / out.lengthSqr()));
        }
        return road.getLast();
    }

    private static Vec3 right(Vec3 way)
    {
        return new Vec3(-way.z, 0, way.x);
    }

    private static Moment after(Moment moment, int ticks)
    {
        return new Moment(moment.step(), moment.offset() + ticks);
    }
}
