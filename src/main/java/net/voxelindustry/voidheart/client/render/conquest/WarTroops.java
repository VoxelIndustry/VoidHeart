package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.IntPredicate;

/**
 * Everybody on both sides of a war, one body each: the server only tells of squads, so where each body of them stands, walks and falls is worked out here.
 * Places are in cells.
 */
final class WarTroops
{
    private static final float SLOWEST      = 0.05F;
    private static final float CATCHING_UP  = 0.14F;
    private static final float LEAP         = 40;
    private static final float FILE_GAP     = 0.7F;
    private static final int   FALLING      = 16;
    private static final int   MUSTERING    = 12;
    /** For whoever died there to climb back out under a rite of Offering, once the candles are lit. */
    private static final int   RISING       = 40;
    private static final int   RISES_AFTER  = 24;
    private static final float CLIMB        = 0.35F;
    private static final int   LEAST_SPARKS = 2;
    private static final int   MOST_SPARKS  = 4;
    private static final int   SPARK_WAIT   = 10;
    private static final int   MOST_FLYING  = 160;

    static final class Body
    {
        final String  kind;
        final boolean army;
        /** Whether it is the world's champion itself, and not one of those who walk with it. */
        final boolean champion;
        final int     size;
        /** From 0 to 1, what sets it apart from the others of its squad. */
        final float   own;
        float x;
        float y;
        float z;
        float wasX;
        float wasY;
        float wasZ;
        float turn;
        float wasTurn;
        float walked;
        boolean fighting;
        int   age;
        int   fallen;
        boolean raised;

        private Body(String kind, boolean army, boolean champion, int size, float own)
        {
            this.kind = kind;
            this.army = army;
            this.champion = champion;
            this.size = size;
            this.own = own;
        }

        private void hold()
        {
            age++;
            fighting = false;
            wasX = x;
            wasY = y;
            wasZ = z;
            wasTurn = turn;
        }

        /** How much of it is there, from 0 to 1, as it comes up out of the ground or goes down into it. */
        float there(float partial)
        {
            return Math.clamp(Math.min((age + partial) / (raised ? RISING : MUSTERING), fallen == 0 ? 1 : 1 - (fallen + partial) / FALLING), 0, 1);
        }
    }

    static final class Spark
    {
        float x;
        float y;
        float z;
        float speedX;
        float speedY;
        float speedZ;
        int   age;
        int   life;
        boolean ours;
    }

    private final Map<Integer, List<Body>> squads  = new HashMap<>();
    private final Map<Integer, Float>      along   = new HashMap<>();
    private final List<Body>               falling = new ArrayList<>();
    private final List<Spark>              sparks  = new ArrayList<>();
    private final Map<Integer, Integer>    strikes = new HashMap<>();
    private final SplittableRandom         random  = new SplittableRandom();

    private Map<Integer, List<Musters.@Nullable Spot>> spots = Map.of();
    private boolean told;
    private boolean begun;

    void hear(WarSight sight)
    {
        told = true;
        for (var host : sight.hosts())
            if (!host.marching())
                along.remove(host.id());
    }

    Iterable<List<Body>> squads()
    {
        return squads.values();
    }

    @Nullable Body champion()
    {
        for (var squad : squads.values())
            for (var body : squad)
                if (body.champion)
                    return body;
        return null;
    }

    List<Body> falling()
    {
        return falling;
    }

    List<Spark> sparks()
    {
        return sparks;
    }

    /** @param still the territories nobody moves in */
    void tick(WarLand land, WarSight sight, int pace, IntPredicate still)
    {
        if (told)
        {
            spots = Musters.of(land, sight);
            recruit(land, sight);
            told = false;
            begun = true;
        }
        for (var host : sight.hosts())
            move(land, host, sight.outcome() == War.Outcome.FOUGHT ? pace : 0, still);
        falling.removeIf(body -> ++body.fallen >= FALLING);
        strike(land, sight);
        fly(land);
    }

    private void recruit(WarLand land, WarSight sight)
    {
        var heard = new HashMap<Integer, List<Body>>();
        for (var host : sight.hosts())
        {
            var had = squads.remove(host.id());
            var bodies = new ArrayList<Body>();
            int place = 0;
            for (var kind : host.bodies())
            {
                for (int one = 0; one < kind.count(); one++, place++)
                {
                    var body = takeOne(had, kind.kind());
                    if (body == null)
                    {
                        body = new Body(kind.kind(), host.army(), host.champion() && place == 0, Musters.size(kind.width()), (float) random.nextDouble());
                        var start = begun && host.army() && host.at() == land.plan.landing() ? new float[] { land.portal[0], land.portal[2] } : seat(land,
                                host, place);
                        settle(land, body, start[0], start[1]);
                        body.raised = begun && had != null && host.army() && raises(sight, host.at());
                        body.age = body.raised ? -RISES_AFTER : begun ? 0 : MUSTERING;
                    }
                    bodies.add(body);
                }
            }
            if (had != null)
                falling.addAll(had);
            heard.put(host.id(), bodies);
        }
        squads.values().forEach(falling::addAll);
        squads.clear();
        squads.putAll(heard);
    }

    private static boolean raises(WarSight sight, int territory)
    {
        return sight.fields().get(territory).rite().filter(rite -> rite.aid() == Aid.OFFERING && rite.left() > 0).isPresent();
    }

    private static @Nullable Body takeOne(@Nullable List<Body> from, String kind)
    {
        if (from == null)
            return null;
        for (Iterator<Body> bodies = from.iterator(); bodies.hasNext(); )
        {
            var body = bodies.next();
            if (!body.kind.equals(kind))
                continue;
            bodies.remove();
            return body;
        }
        return null;
    }

    private static void settle(WarLand land, Body body, float x, float z)
    {
        body.x = body.wasX = x;
        body.z = body.wasZ = z;
        body.y = body.wasY = Math.max(0, land.top((int) x, (int) z));
    }

    private float[] seat(WarLand land, WarSight.Host host, int place)
    {
        if (host.marching())
            return onRoad(land, host, place, host.along());
        var spot = spot(host, place);
        var middle = land.plan.territory(host.at());
        return spot == null ? new float[] { middle.x() + 0.5F, middle.z() + 0.5F } : new float[] { spot.x(), spot.z() };
    }

    private Musters.@Nullable Spot spot(WarSight.Host host, int place)
    {
        var own = spots.get(host.id());
        return own == null || place >= own.size() ? null : own.get(place);
    }

    /** Two abreast, the first at the head, each pair a little behind the one before. */
    private float[] onRoad(WarLand land, WarSight.Host host, int place, float share)
    {
        var road = land.roads.between(host.at(), host.bound());
        float back = 0;
        int before = 0;
        for (var kind : host.bodies())
        {
            float step = Musters.size(kind.width()) + FILE_GAP;
            int pairs = Math.min(place - before, kind.count()) / 2;
            back += pairs * step;
            before += kind.count();
            if (place < before)
            {
                float aside = (place % 2 == 0 ? -0.5F : 0.5F) * step;
                float walked = Math.max(0, share * road.length() - back);
                var at = road.at(walked);
                var ahead = road.at(walked + 1);
                var behind = road.at(Math.max(0, walked - 1));
                float wayX = ahead[0] - behind[0];
                float wayZ = ahead[1] - behind[1];
                float length = Math.max(0.01F, (float) Math.hypot(wayX, wayZ));
                return new float[] { at[0] - wayZ / length * aside, at[1] + wayX / length * aside, wayX / length, wayZ / length };
            }
        }
        return road.at(0);
    }

    private void move(WarLand land, WarSight.Host host, int pace, IntPredicate still)
    {
        var bodies = squads.get(host.id());
        if (bodies == null)
            return;
        if (!host.marching() && still.test(host.at()))
        {
            bodies.forEach(Body::hold);
            return;
        }
        float share = 0;
        float marching = 0;
        if (host.marching())
        {
            float before = along.getOrDefault(host.id(), host.along());
            float step = pace / 20F / Math.max(1, host.crossing());
            // Told once a second: between tellings it goes on by itself, drawn back to what was told
            share = Math.clamp(before + step + (host.along() - before) * 0.05F, 0, 1);
            if (still.test(host.bound()))
                share = Math.min(share, Math.max(before, border(land, host)));
            along.put(host.id(), share);
            marching = step * land.roads.between(host.at(), host.bound()).length();
        }
        for (int place = 0; place < bodies.size(); place++)
        {
            var body = bodies.get(place);
            body.age++;
            var spot = host.marching() ? null : spot(host, place);
            float[] goal = host.marching() ? onRoad(land, host, place, share) : seat(land, host, place);
            body.fighting = spot != null && spot.fighting();
            float turned = host.marching() && goal.length > 2 ? angle(goal[2], goal[3]) : spot == null ? body.turn : angle(spot.facingX(), spot.facingZ());
            step(land, body, goal[0], goal[1], turned, Math.max(SLOWEST * Math.max(1, pace / 4F), marching * 2.5F));
        }
    }

    /** How far along its way a host comes to the land it is bound for. */
    private static float border(WarLand land, WarSight.Host host)
    {
        var road = land.roads.between(host.at(), host.bound());
        for (float walked = 0; walked < road.length(); walked++)
        {
            var at = road.at(walked);
            if (land.plan.owner((int) at[0], (int) at[1]) == host.bound())
                return walked / road.length();
        }
        return 1;
    }

    private static float angle(float x, float z)
    {
        return (float) Math.atan2(x, z);
    }

    private static void step(WarLand land, Body body, float goalX, float goalZ, float turned, float pace)
    {
        body.wasX = body.x;
        body.wasY = body.y;
        body.wasZ = body.z;
        body.wasTurn = body.turn;
        float offX = goalX - body.x;
        float offZ = goalZ - body.z;
        float away = (float) Math.hypot(offX, offZ);
        if (away > LEAP)
        {
            settle(land, body, goalX, goalZ);
            return;
        }
        float step = Math.min(away, Math.max(pace, away * CATCHING_UP * 0.2F) * (0.75F + 0.5F * body.own));
        if (away > 0.02F)
        {
            body.x += offX / away * step;
            body.z += offZ / away * step;
            body.walked += step;
            if (away > 1)
                turned = angle(offX, offZ);
        }
        float swing = (float) Math.IEEEremainder(turned - body.turn, 2 * Math.PI);
        body.turn += swing * 0.25F;
        int top = land.top((int) body.x, (int) body.z);
        if (top >= 0)
            body.y += Math.clamp(top - body.y, -CLIMB, CLIMB);
    }

    private void strike(WarLand land, WarSight sight)
    {
        for (int index = 0; index < sight.fields().size(); index++)
        {
            if (!sight.fields().get(index).fought())
            {
                strikes.remove(index);
                continue;
            }
            int wait = strikes.getOrDefault(index, 0);
            strikes.put(index, wait > 0 ? wait - 1 : SPARK_WAIT + random.nextInt(SPARK_WAIT));
            if (wait > 0 || sparks.size() > MOST_FLYING)
                continue;
            var foremost = foremost(sight, index);
            if (foremost.isEmpty())
                continue;
            var struck = foremost.get(random.nextInt(foremost.size()));
            int many = LEAST_SPARKS + random.nextInt(MOST_SPARKS - LEAST_SPARKS + 1);
            for (int one = 0; one < many; one++)
                sparks.add(spark(struck));
        }
    }

    private List<Body> foremost(WarSight sight, int territory)
    {
        var foremost = new ArrayList<Body>();
        for (var host : sight.hosts())
            if (host.at() == territory && !host.marching())
                for (var body : squads.getOrDefault(host.id(), List.of()))
                    if (body.fighting)
                        foremost.add(body);
        return foremost;
    }

    private Spark spark(Body struck)
    {
        var spark = new Spark();
        spark.x = struck.x + (float) Math.sin(struck.turn) * (struck.size / 2F + 0.5F);
        spark.z = struck.z + (float) Math.cos(struck.turn) * (struck.size / 2F + 0.5F);
        spark.y = struck.y + struck.size + 0.5F;
        double way = random.nextDouble(Math.PI * 2);
        float speed = 0.05F + 0.12F * (float) random.nextDouble();
        spark.speedX = (float) Math.cos(way) * speed;
        spark.speedZ = (float) Math.sin(way) * speed;
        spark.speedY = 0.12F + 0.16F * (float) random.nextDouble();
        spark.life = 9 + random.nextInt(9);
        spark.ours = !struck.army && random.nextInt(3) == 0;
        return spark;
    }

    private void fly(WarLand land)
    {
        for (var spark : sparks)
        {
            spark.age++;
            spark.x += spark.speedX;
            spark.y += spark.speedY;
            spark.z += spark.speedZ;
            spark.speedY -= 0.025F;
        }
        sparks.removeIf(spark -> spark.age > spark.life || spark.y < land.top((int) spark.x, (int) spark.z));
    }
}
