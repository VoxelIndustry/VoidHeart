package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateLook;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Whoever of the army is seen beyond a portal. One that goes through walks on to a place by the camp's fires; once each is taken, whoever has stood longest
 * leaves by the gap in the stakes and is lost to sight on the way up to the town. Pure and unit tested.
 */
final class Ghosts
{
    static final float PACE = 0.105F;
    /** How far one of each size reaches to its sides. */
    private static final float[]   HALVES = { 0.45F, 0.7F, 1.15F };
    private static final int       FALLS_EVERY = 12;
    /** Where the camp's places are, and which way each looks, 180 being away from the portal. */
    private static final float[][] PLACES = { { -6.3F, -9.4F, 150 }, { 6.2F, -9.2F, 205 }, { -3.1F, -10.6F, 185 }, { 3.2F, -10.8F, 170 }, { -7.7F, -6.4F, 70 }, { 7.5F, -6.2F, 290 } };
    /** By where each place is reached, and left again, clear of the braziers. */
    private static final float[][] BY = { { -2.4F, -10.2F }, { 2.4F, -10.2F }, { -1.6F, -8 }, { 1.6F, -8 }, { -2, -5.4F }, { 2, -5.4F } };
    /** Where each stands across the way in once somebody comes for the camp. */
    private static final float[][] RANKS = { { -3.5F, -9.9F }, { 3.5F, -9.9F }, { -1.2F, -10.6F }, { 1.2F, -10.6F }, { -2.2F, -7.7F }, { 2.2F, -7.7F } };
    private static final float     ASIDE = 3, COMES_WITHIN = 3;
    private static final float     LEAVES_BY = -FarLanding.CAMP_DEEP - 1.5F, GONE_AT = -40, STRIDES = 4;

    static final class Ghost extends Fighter
    {
        final Crosser crosser;
        final int     number;
        private final List<float[]> way = new ArrayList<>();
        int     place;
        boolean gone, ranked;
        @Nullable Fighter faces;

        private final float stands;

        private Ghost(Crosser crosser, int number, int place, float x, float z, float yaw)
        {
            super(crosser.design() == null ? 0.5F : HALVES[crosser.design().size().ordinal()], x, z, yaw);
            this.crosser = crosser;
            this.number = number;
            this.place = place;
            stands = PLACES[place][2];
        }

        private void tick()
        {
            begin();
            float toward = down() ? yaw : faces != null ? bearing(faces.x, faces.z) : ranked ? 180 : stands;
            if (!way.isEmpty() && !down())
            {
                float[] next = way.getFirst();
                toward = bearing(next[0], next[1]);
                if (walk(next[0], next[1], PACE))
                    way.removeFirst();
            }
            end(toward);
            gone = z < GONE_AT || buried();
        }

        private void settle()
        {
            way.add(BY[place]);
            way.add(ranked ? RANKS[place] : new float[] { PLACES[place][0], PLACES[place][1] });
        }
    }

    final List<Ghost>         all  = new ArrayList<>();
    /** The middle of the track up to the town so far out, once the landing is known. */
    DoubleUnaryOperator       road = z -> 0;
    private int               numbers, over;
    private boolean           ranked;

    /** Stands whoever is told of about the camp, when the portal is first seen. */
    void settle(GateLook look)
    {
        all.clear();
        for (var crosser : look.garrison().subList(0, Math.min(PLACES.length, look.garrison().size())))
        {
            int place = all.size();
            all.add(new Ghost(crosser, numbers++, place, PLACES[place][0], PLACES[place][1], PLACES[place][2]));
        }
    }

    /** @param x how far to the right of its middle they came through, as they saw it */
    void enter(Crosser crosser, float x, float z)
    {
        int place = free();
        if (place < 0)
        {
            var longest = all.stream().filter(ghost -> ghost.place >= 0).findFirst().orElseThrow();
            place = longest.place;
            longest.place = -1;
            longest.way.clear();
            longest.way.add(BY[place]);
            longest.way.add(new float[] { 0, -11.4F });
            for (float out = LEAVES_BY; out > GONE_AT - STRIDES; out -= STRIDES)
                longest.way.add(new float[] { (float) road.applyAsDouble(out), out });
        }
        var ghost = new Ghost(crosser, numbers++, place, x, z, 180);
        ghost.way.add(new float[] { Math.clamp(x * 0.6F, -COMES_WITHIN, COMES_WITHIN), -3.2F });
        ghost.ranked = ranked;
        ghost.settle();
        all.add(ghost);
    }

    /** They come in from past the frame, having gone through another portal onto the same landing. */
    void arrive(Crosser crosser, float half)
    {
        enter(crosser, Math.min(half + ASIDE, FarLanding.CAMP_WIDE - 1.5F), -0.6F);
    }

    private int free()
    {
        for (int place = 0; place < PLACES.length; place++)
        {
            int looked = place;
            if (all.stream().noneMatch(ghost -> ghost.place == looked))
                return place;
        }
        return -1;
    }

    List<Ghost> standing()
    {
        return all.stream().filter(ghost -> ghost.place >= 0).toList();
    }

    /** Has them stand across the way in, or go back to their places. */
    void rank(boolean closed)
    {
        ranked = closed;
        for (var ghost : standing())
            if (ghost.ranked != closed)
            {
                ghost.ranked = closed;
                ghost.way.clear();
                ghost.settle();
            }
    }

    /** Has one fall after another while more are seen than are left, whoever was struck last first. */
    void lose(int left)
    {
        var standing = standing();
        over = standing.size() > left ? over + 1 : 0;
        if (over < FALLS_EVERY)
            return;
        over = 0;
        var falls = standing.stream().filter(Fighter::flinches).findFirst().orElse(standing.getFirst());
        falls.place = -1;
        falls.fall();
    }

    void tick()
    {
        all.forEach(Ghost::tick);
        all.removeIf(ghost -> ghost.gone);
    }
}
