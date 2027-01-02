package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.portal.Storming;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Predicate;

/**
 * Those who come for a landing as they are seen beyond its portal. They gather on the track short of the camp while the rest are on their way, pour in by the
 * gap in its stakes, fight whoever stands there and fall as the war's own numbers do. With nobody left before them they beat on the portal, which they never
 * come through; beaten, those left run. Pure and unit tested.
 */
final class Fray
{
    /** Where they first come into sight, where the foremost wait, the gap in the stakes, and how near the portal anybody comes. */
    static final float COMES_FROM = -46, GATHERS = -20.5F, GAP = -12.4F, SHY = 0.3F;

    private static final int   FALLS_EVERY = 5, CLOSES_FOR = 160, SETS_OFF_IN = 26, RESTS_LEAST = 12, RESTS_MORE = 22;
    private static final float WALKS = 0.115F, ROAD_WIDE = 7.8F, LOOSE = 1.1F, TIGHT = 0.45F, GAP_WIDE = 3.3F, HELD_BACK = -14.6F;
    private static final float ARMS = 0.55F, SPREAD_ABOUT = 2.6F, CROWDS = 0.85F, SHOVED = 0.09F;
    private static final float SOARS = 4.2F, CIRCLES = 2.6F, STOOPS = 1.5F;

    enum Doing
    {
        COMES,
        CHARGES,
        FLEES
    }

    static final class Foe extends Fighter
    {
        final Breed breed;
        final int   number;
        /** Its own draw from 0 to 1. */
        final float own;
        Doing       doing = Doing.COMES;

        private int     late, age;
        private float   lift, wasLift;
        private Place   place = Place.FIRST;
        private boolean gone;

        private Foe(Breed breed, int number, float own, float x, float z)
        {
            super(breed.half, x, z, 0);
            this.breed = breed;
            this.number = number;
            this.own = own;
            lift = wasLift = breed == Breed.FLIER ? SOARS : 0;
        }

        float lift(float partial)
        {
            return wasLift + (lift - wasLift) * partial;
        }
    }

    /** Where one stands in its company: how far to the side of its middle, how far behind its front, and in which row. */
    record Place(float aside, float behind, int row)
    {
        static final Place FIRST = new Place(0, 0, 0);
    }

    /** Something shot, on its way from one place to another. */
    static final class Flying
    {
        final Breed.Shot shot;
        final float      fromX, fromY, fromZ, toX, toY, toZ;
        private final Fighter at;
        private final float   ticks;
        private int           age;

        private Flying(Foe from, Fighter at)
        {
            shot = from.breed.shoots;
            fromX = from.x;
            fromY = 0.8F + from.half;
            fromZ = from.z;
            toX = at.x;
            toY = 0.5F + at.half;
            toZ = at.z;
            this.at = at;
            ticks = Math.max(1, from.far(at.x, at.z) / shot.speed);
        }

        float along(float partial)
        {
            return Math.clamp((age - 1 + partial) / ticks, 0, 1);
        }
    }

    /** A blow on the portal itself. */
    record Beating(float x, float y)
    {
    }

    final List<Foe>     foes     = new ArrayList<>();
    final List<Flying>  flying   = new ArrayList<>();
    /** What came down this tick: blows on the portal, and how many on somebody. */
    final List<Beating> beatings = new ArrayList<>();
    int                 blows;

    private final SplittableRandom random;
    private boolean                seen, met;
    private int                    numbers, sinceFall, here;

    Fray(long seed)
    {
        random = new SplittableRandom(seed);
    }

    /** Whether they are on the landing but still running at ours: nobody falls before the first blow, unless it is long in coming. */
    boolean closes()
    {
        return here > 0 && !met && here < CLOSES_FOR;
    }

    /** Nothing more is struck on a portal once it shuts, and whoever was seen is gone with the last of it. */
    void shut(boolean gone)
    {
        beatings.clear();
        blows = 0;
        if (gone)
            clear();
    }

    void clear()
    {
        foes.clear();
        flying.clear();
        seen = met = false;
        here = 0;
    }

    /** @param half how far the portal opens to either side of its middle */
    void tick(Storming told, Ghosts ghosts, DoubleUnaryOperator road, float half)
    {
        beatings.clear();
        blows = 0;
        here = told.here() ? here + 1 : 0;
        met &= told.here();
        count(told, road);
        seen = true;
        var ours = ghosts.standing();
        var fighting = foes.stream().filter(foe -> !foe.down() && foe.doing == Doing.CHARGES).toList();
        rank(foe -> foe.doing != Doing.CHARGES, ROAD_WIDE, LOOSE);
        boolean beats = ours.isEmpty() && told.dire();
        rank(foe -> foe.doing == Doing.CHARGES && foe.breed.holdsBack(), ROAD_WIDE, LOOSE);
        rank(foe -> foe.doing == Doing.CHARGES && !foe.breed.holdsBack(), beats ? half * 2 : GAP_WIDE, TIGHT);
        for (var foe : foes)
        {
            foe.begin();
            foe.age++;
            foe.wasLift = foe.lift;
            if (foe.down())
                fallen(foe);
            else
                act(foe, told, ours, fighting, road, half);
        }
        for (var ghost : ours)
            defend(ghost, fighting);
        shoot();
        crowd(ours);
        met |= blows > 0;
        foes.removeIf(foe -> foe.gone || foe.buried());
    }

    // How many there are ----------------------------------------------------------------------------------------------

    /** As many abreast as there is room for, by how wide each is, and the rest behind them. */
    static Map<Foe, Place> drawnUp(List<Foe> company, float wide, float apart)
    {
        var places = new HashMap<Foe, Place>();
        var row = new ArrayList<Foe>();
        float taken = 0, behind = 0;
        int rows = 0;
        for (int next = 0; next <= company.size(); next++)
        {
            var foe = next < company.size() ? company.get(next) : null;
            if (!row.isEmpty() && (foe == null || taken + foe.half * 2 > wide))
            {
                float deep = (float) row.stream().mapToDouble(stood -> stood.half).max().orElseThrow(), aside = -(taken - apart) / 2;
                for (var stood : row)
                {
                    places.put(stood, new Place(aside + stood.half, behind + deep, rows));
                    aside += stood.half * 2 + apart;
                }
                behind += deep * 2 + apart;
                taken = 0;
                rows++;
                row.clear();
            }
            if (foe == null)
                break;
            row.add(foe);
            taken += foe.half * 2 + apart;
        }
        return places;
    }

    private void rank(Predicate<Foe> who, float wide, float apart)
    {
        drawnUp(foes.stream().filter(foe -> !foe.down()).filter(who).toList(), wide, apart).forEach((foe, place) -> foe.place = place);
    }

    private void count(Storming told, DoubleUnaryOperator road)
    {
        int already = foes.size();
        var wanted = new HashMap<Breed, Integer>();
        told.foes().forEach(foe -> wanted.merge(Breed.of(foe.kind()), foe.count(), Integer::sum));
        sinceFall++;
        for (var breed : Breed.values())
        {
            var of = foes.stream().filter(foe -> foe.breed == breed && !foe.down() && foe.doing != Doing.FLEES).toList();
            int more = wanted.getOrDefault(breed, 0) - of.size();
            for (int came = 0; came < more; came++)
                foes.add(new Foe(breed, numbers++, (float) random.nextDouble(), 0, COMES_FROM));
            if (more >= 0)
                continue;
            if (!told.here())
                of.forEach(foe -> foe.doing = Doing.FLEES);
            else if (!closes() && sinceFall >= FALLS_EVERY)
            {
                sinceFall = 0;
                of.stream().max(Comparator.comparing(Fighter::flinches).thenComparing(foe -> foe.z)).orElseThrow().fall();
            }
        }
        if (told.here())
            foes.stream().filter(foe -> foe.doing == Doing.COMES).forEach(foe ->
            {
                foe.doing = Doing.CHARGES;
                foe.late = (int) (foe.own * SETS_OFF_IN) + foe.place.row * 5;
            });
        // A portal come upon mid-fight has them there already
        float front = seen ? COMES_FROM : told.here() ? HELD_BACK - 1 : GATHERS;
        var come = foes.subList(already, foes.size());
        drawnUp(come, ROAD_WIDE, LOOSE).forEach((foe, place) -> foe.stand((float) road.applyAsDouble(front - place.behind) + place.aside, front - place.behind));
    }

    // What each does --------------------------------------------------------------------------------------------------

    /** Where it keeps to on its way up or down the track, whoever goes through the gap in the stakes clear of both. */
    private static float on(Foe foe, float z, DoubleUnaryOperator road)
    {
        float free = foe.doing != Doing.COMES && z > GAP - 3 ? Math.max(0, GAP_WIDE / 2 - foe.half) : ROAD_WIDE / 2;
        return (float) road.applyAsDouble(z) + Math.clamp(foe.place.aside, -free, free);
    }

    private static void fallen(Foe foe)
    {
        foe.lift = Math.max(0, foe.lift - 0.35F);
        foe.end(foe.yaw);
    }

    private void act(Foe foe, Storming told, List<Ghosts.Ghost> ours, List<Foe> fighting, DoubleUnaryOperator road, float half)
    {
        float toward = 0;
        if (foe.doing == Doing.FLEES)
        {
            float z = foe.z - 2;
            foe.walk(on(foe, z, road), z, foe.breed.pace);
            foe.lift = foe.breed == Breed.FLIER ? Math.min(SOARS * 2, foe.lift + 0.08F) : 0;
            foe.gone = foe.z < COMES_FROM - 2;
            toward = foe.bearing(on(foe, z, road), z);
        }
        else if (foe.doing == Doing.COMES)
        {
            float z = Math.min(GATHERS - foe.place.behind, foe.z + 1);
            if (!foe.walk(on(foe, z, road), z, WALKS))
                toward = foe.bearing(on(foe, z, road), z);
        }
        else if (foe.late > 0)
            foe.late--;
        else if (foe.breed.shoots != null || foe.breed == Breed.HEALER && fighting.stream().anyMatch(other -> other.breed != Breed.HEALER))
            toward = holdBack(foe, ours, road);
        else if (foe.breed != Breed.FLIER && foe.z < GAP)
        {
            float z = foe.z + 1;
            foe.walk(on(foe, z, road), z, foe.breed.pace);
            toward = foe.bearing(on(foe, z, road), z);
        }
        else if (!ours.isEmpty())
            toward = fight(foe, target(foe, ours, fighting));
        else if (told.dire())
            toward = beat(foe, half);
        foe.end(toward);
    }

    private static Ghosts.Ghost target(Foe foe, List<Ghosts.Ghost> ours, List<Foe> fighting)
    {
        return ours.stream().min(Comparator.comparingDouble(ghost -> foe.far(ghost.x, ghost.z)
                + SPREAD_ABOUT * fighting.stream().filter(other -> other != foe && other.far(ghost.x, ghost.z) < other.half + ghost.half + 1).count())).orElseThrow();
    }

    private float fight(Foe foe, Ghosts.Ghost ghost)
    {
        boolean flies = foe.breed == Breed.FLIER;
        if (flies)
        {
            double round = foe.age * 0.07 + foe.own * Math.PI * 2;
            foe.walk(ghost.x + (float) Math.cos(round) * CIRCLES, ghost.z + (float) Math.sin(round) * CIRCLES, foe.breed.pace);
            foe.lift += ((float) (2.3 + Math.sin(foe.age * 0.11 + foe.own * 9) * 1.4) - foe.lift) * 0.12F;
        }
        else if (foe.far(ghost.x, ghost.z) > foe.half + ghost.half + ARMS)
            foe.walk(ghost.x, ghost.z, foe.breed.pace);
        boolean near = flies ? foe.lift < STOOPS : foe.far(ghost.x, ghost.z) < foe.half + ghost.half + ARMS + 0.3F;
        if (near && foe.rests == 0)
            foe.strike(rests());
        if (near && foe.lands())
            land(ghost);
        return foe.bearing(ghost.x, ghost.z);
    }

    private float holdBack(Foe foe, List<Ghosts.Ghost> ours, DoubleUnaryOperator road)
    {
        float z = HELD_BACK - foe.place.behind;
        if (!foe.walk((float) road.applyAsDouble(z) + foe.place.aside, z, foe.breed.pace) || ours.isEmpty())
            return 0;
        var at = ours.get(foe.number % ours.size());
        if (foe.breed.shoots != null && foe.rests == 0)
            foe.strike(rests() * 2);
        if (foe.breed.shoots != null && foe.lands())
            flying.add(new Flying(foe, at));
        return foe.bearing(at.x, at.z);
    }

    /** Beats on the portal, as many abreast as it is wide and the rest behind them. */
    private float beat(Foe foe, float half)
    {
        float x = foe.place.aside, z = -foe.place.behind - SHY - 0.4F;
        foe.lift = foe.breed == Breed.FLIER ? foe.lift + (1 - foe.lift) * 0.1F : 0;
        boolean there = foe.walk(x, z, foe.breed.pace) || foe.far(x, z) < 0.7F;
        if (there && foe.place.row == 0 && foe.rests == 0)
            foe.strike(rests());
        if (there && foe.lands())
            beatings.add(new Beating(Math.clamp(x + ((float) random.nextDouble() - 0.5F) * (foe.half + 0.25F), 0.3F - half, half - 0.3F), 0.6F + foe.half * 1.1F + (float) random.nextDouble() * 0.5F));
        return 0;
    }

    private void defend(Ghosts.Ghost ghost, List<Foe> fighting)
    {
        var near = fighting.stream().filter(foe -> foe.z > GAP - 2).min(Comparator.comparingDouble(foe -> foe.far(ghost.x, ghost.z))).orElse(null);
        ghost.faces = near;
        if (near == null)
            return;
        boolean reaches = near.far(ghost.x, ghost.z) < near.half + ghost.half + ARMS + 0.5F;
        if (reaches && ghost.rests == 0)
            ghost.strike(rests());
        if (reaches && ghost.lands())
            land(near);
    }

    private void land(Fighter struck)
    {
        struck.flinch();
        blows++;
    }

    private int rests()
    {
        return Fighter.STRIKES_FOR + RESTS_LEAST + random.nextInt(RESTS_MORE);
    }

    private void shoot()
    {
        for (var shot : flying)
            if (++shot.age > shot.ticks && !shot.at.down())
                land(shot.at);
        flying.removeIf(shot -> shot.age > shot.ticks);
    }

    /** Nobody stands in anybody else, in a brazier or past the portal. */
    private void crowd(List<Ghosts.Ghost> ours)
    {
        for (var foe : foes)
        {
            if (foe.down() || foe.breed == Breed.FLIER)
                continue;
            for (var other : foes)
                if (other != foe && !other.down() && other.breed != Breed.FLIER)
                    shove(foe, other.x, other.z, (foe.half + other.half) * CROWDS, SHOVED);
            for (var ghost : ours)
                shove(foe, ghost.x, ghost.z, foe.half + ghost.half + 0.1F, SHOVED * 2);
            for (var brazier : FarLanding.BRAZIERS)
                shove(foe, brazier[0], brazier[1], foe.half + 0.4F, SHOVED * 3);
            foe.z = Math.min(foe.z, -foe.half - SHY);
        }
    }

    private static void shove(Foe foe, float x, float z, float apart, float most)
    {
        float far = foe.far(x, z);
        if (far >= apart)
            return;
        float push = Math.min(most, apart - far) / Math.max(0.05F, far);
        foe.x += far < 0.05F ? most * (foe.number % 2 * 2 - 1) : (foe.x - x) * push;
        foe.z += (foe.z - z) * push;
    }
}
