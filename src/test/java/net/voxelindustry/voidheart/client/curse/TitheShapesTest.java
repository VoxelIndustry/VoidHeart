package net.voxelindustry.voidheart.client.curse;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;

import static net.voxelindustry.voidheart.client.curse.TitheCanvas.PIXELS_PER_BLOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TitheShapesTest
{
    @Test
    void pointsFallAlongTheLightByTheirHeight()
    {
        var ground = TitheGround.fromLight(-1, 1, 0, 0, 64);

        assertThat(ground.alongX()).isCloseTo(1, within(1.0E-9));
        assertThat(ground.run()).isCloseTo(1, within(1.0E-9));
        assertThat(ground.groundX(10, 66)).isCloseTo(12, within(1.0E-9));
        assertThat(ground.groundZ(5, 66)).isCloseTo(5, within(1.0E-9));
        assertThat(ground.groundX(10, 64)).isCloseTo(10, within(1.0E-9));
        assertThat(ground.past(13, 0, 10, 0)).isCloseTo(3, within(1.0E-9));
    }

    @Test
    void lightIsKeptBetweenLowAndHighElevations()
    {
        var grazing = TitheGround.fromLight(10, 0.1, 0, 0, 0);
        var overhead = TitheGround.fromLight(0.1, 10, 0, 0, 0);

        assertThat(grazing.run()).isCloseTo(1 / Math.tan(TitheGround.MIN_ELEVATION), within(1.0E-9));
        assertThat(overhead.run()).isCloseTo(1 / Math.tan(TitheGround.MAX_ELEVATION), within(1.0E-9));
    }

    @Test
    void lightStraightAboveCastsTheWayTheBearerFaces()
    {
        // Yaw 0 faces south, +Z
        var ground = TitheGround.fromLight(0, 5, 0, 0, 0);

        assertThat(ground.alongX()).isCloseTo(0, within(1.0E-6));
        assertThat(ground.alongZ()).isCloseTo(1, within(1.0E-6));
    }

    @Test
    void shadowTurnsRoundToALightOnTheFarSide()
    {
        var east = TitheGround.fromLight(1, 1, 0, 0, 0);
        var west = TitheGround.fromLight(-1, 1, 0, 0, 0);
        var ground = east;
        for (int tick = 0; tick < 60; tick++)
            ground = ground.approach(west, 0.08);

        assertThat(ground.alongX()).as("falling east, away from the light now west").isGreaterThan(0.95);
        assertThat(Math.hypot(ground.alongX(), ground.alongZ())).isCloseTo(1, within(1.0E-9));
    }

    @Test
    void hullFillsThePixelsWhoseCentresItCovers()
    {
        var canvas = new TitheCanvas();
        canvas.reset(-8, -8, 48, 48);
        canvas.fillHull(new double[] {0, 1, 1, 0, 0.5}, new double[] {0, 0, 1, 1, 0.5}, 5);

        assertThat(canvas.filledCount()).isEqualTo(PIXELS_PER_BLOCK * PIXELS_PER_BLOCK);
        assertThat(canvas.filled(0, 0)).isTrue();
        assertThat(canvas.filled(15, 15)).isTrue();
        assertThat(canvas.filled(16, 0)).isFalse();
        assertThat(canvas.filled(-1, 0)).isFalse();
    }

    @Test
    void overlappingShapesCoverOnce()
    {
        var canvas = new TitheCanvas();
        canvas.reset(-8, -8, 64, 64);
        canvas.fillHull(new double[] {0, 1, 1, 0}, new double[] {0, 0, 1, 1}, 4);
        canvas.fillHull(new double[] {0.5, 1.5, 1.5, 0.5}, new double[] {0, 0, 1, 1}, 4);

        assertThat(canvas.filledCount()).isEqualTo(24 * 16);
    }

    @Test
    void borderStaysClearWhatSpillsPastTheWindow()
    {
        var canvas = new TitheCanvas();
        canvas.reset(0, 0, 32, 32);
        canvas.fillHull(new double[] {-5, 5, 5, -5}, new double[] {-5, -5, 5, 5}, 4);

        for (int i = 0; i < 32; i++)
        {
            assertThat(canvas.filled(i, 0)).isFalse();
            assertThat(canvas.filled(0, i)).isFalse();
            assertThat(canvas.filled(i, 31)).isFalse();
            assertThat(canvas.filled(31, i)).isFalse();
        }
        assertThat(canvas.filledCount()).isEqualTo(30 * 30);
    }

    @Test
    void edgesAndDarkenedMarksTakeTheirAlpha()
    {
        var canvas = new TitheCanvas();
        canvas.reset(0, 0, 16, 16);
        canvas.fillHull(new double[] {1 / 16.0, 15 / 16.0, 15 / 16.0, 1 / 16.0}, new double[] {1 / 16.0, 1 / 16.0, 15 / 16.0, 15 / 16.0}, 4);
        canvas.light(8, 8, TitheMarks.TOOTH);
        canvas.darken(8, 8);
        canvas.light(8, 8, TitheMarks.EYE);

        var alpha = canvas.shadeAlpha(200, 100);
        assertThat(canvas.markAt(8, 8)).as("nothing lights a darkened pixel").isZero();
        assertThat(alpha[8 * 16 + 8]).isEqualTo(200);
        assertThat(alpha[1 * 16 + 5]).as("on the edge").isEqualTo(100);
        assertThat(alpha[4 * 16 + 4]).as("inside").isEqualTo(200);
    }

    @Test
    void timelineGrowsInOrderAndSnapsBack()
    {
        assertThat(TitheTimeline.stretch(TitheTimeline.STRETCH_START)).isZero();
        assertThat(TitheTimeline.stretch(TitheTimeline.STRETCH_END)).isEqualTo(1);
        assertThat(TitheTimeline.hornPixels(TitheTimeline.GROWTH_START - 1)).isZero();
        assertThat(TitheTimeline.hornPixels(TitheTimeline.GROWTH_END)).isEqualTo(TitheTimeline.HORN_PIXELS);
        assertThat(TitheTimeline.clawPixels(TitheTimeline.GROWTH_END)).isEqualTo(TitheTimeline.CLAW_PIXELS);
        assertThat(TitheTimeline.eyesOpen(TitheTimeline.EYES_OPEN - 1, 1)).isFalse();
        assertThat(TitheTimeline.eyesOpen(TitheTimeline.EYES_OPEN, 1)).isTrue();
        assertThat(TitheTimeline.grinPixels(TitheTimeline.GRIN_START)).isZero();
        assertThat(TitheTimeline.grinPixels(TitheTimeline.GRIN_END)).isEqualTo(TitheTimeline.GRIN_PIXELS);
        assertThat(TitheTimeline.reaching(TitheTimeline.REACH_START - 1)).isFalse();
        assertThat(TitheTimeline.reaching(TitheTimeline.REACH_START)).isTrue();

        int snap = TitheTimeline.SNAP;
        assertThat(TitheTimeline.stretch(snap)).isZero();
        assertThat(TitheTimeline.hornPixels(snap)).isZero();
        assertThat(TitheTimeline.clawPixels(snap)).isZero();
        assertThat(TitheTimeline.eyesOpen(snap, 1)).isFalse();
        assertThat(TitheTimeline.grinPixels(snap)).isZero();
        assertThat(TitheTimeline.reaching(snap)).isFalse();
        assertThat(TitheTimeline.presence(snap)).isEqualTo(1);
    }

    @Test
    void growthNeverShrinksBeforeTheSnap()
    {
        int horns = 0;
        int claws = 0;
        int grin = 0;
        for (int age = 0; age < TitheTimeline.SNAP; age++)
        {
            assertThat(TitheTimeline.hornPixels(age)).isGreaterThanOrEqualTo(horns);
            assertThat(TitheTimeline.clawPixels(age)).isGreaterThanOrEqualTo(claws);
            assertThat(TitheTimeline.grinPixels(age)).isGreaterThanOrEqualTo(grin);
            horns = TitheTimeline.hornPixels(age);
            claws = TitheTimeline.clawPixels(age);
            grin = TitheTimeline.grinPixels(age);
        }
    }

    @Test
    void presenceComesAndGoesInFlatSteps()
    {
        var levels = new HashSet<Float>();
        for (int age = 0; age <= TitheTimeline.DURATION; age++)
            levels.add(TitheTimeline.presence(age));

        assertThat(levels).containsExactlyInAnyOrder(0F, 1 / 3F, 2 / 3F, 1F);
        assertThat(TitheTimeline.presence(0)).isPositive();
        assertThat(TitheTimeline.presence(TitheTimeline.DURATION)).isZero();
    }

    @Test
    void eyesBlinkBrieflyAndRarely()
    {
        var random = new Random(3);
        for (int i = 0; i < 50; i++)
        {
            long seed = random.nextLong();
            int open = 0;
            int closed = 0;
            for (int age = TitheTimeline.EYES_OPEN; age < TitheTimeline.SNAP; age++)
            {
                if (TitheTimeline.eyesOpen(age, seed))
                    open++;
                else
                    closed++;
            }
            int periods = (TitheTimeline.SNAP - TitheTimeline.EYES_OPEN) / TitheTimeline.BLINK_EVERY;
            assertThat(closed).isBetween((periods - 2) * TitheTimeline.BLINK_TICKS, periods * TitheTimeline.BLINK_TICKS);
            assertThat(open).isGreaterThan(closed * 10);
        }
    }

    @Test
    void armCreepsToStopShortOfTheFeet()
    {
        var reach = new TitheGesture();
        double previous = 0;
        for (int tick = 0; tick < 200; tick++)
        {
            reach.tick(true, 0, 0, 6, 0);
            assertThat(reach.length() - previous).isLessThanOrEqualTo(TitheGesture.EXTEND_PER_TICK + 1.0E-9);
            previous = reach.length();
        }
        assertThat(reach.length()).isCloseTo(6 - TitheGesture.STOP_SHORT, within(1.0E-9));
        assertThat(reach.replacesArm()).isTrue();

        for (int tick = 0; tick < 40; tick++)
            reach.tick(false, 0, 0, 0, 0);
        assertThat(reach.length()).isZero();
    }

    @Test
    void handTouchesOnlyOnceItArrives()
    {
        var reach = new TitheGesture();
        reach.tick(true, 0, 0, 6, 0);
        assertThat(reach.touching()).isFalse();
        for (int tick = 0; tick < 200; tick++)
            reach.tick(true, 0, 0, 6, 0);
        assertThat(reach.touching()).isTrue();

        reach.tick(true, 0, 0, 9, 0);
        assertThat(reach.touching()).as("left behind when they step away").isFalse();
        reach.tick(false, 0, 0, 0, 0);
        assertThat(reach.touching()).isFalse();
    }

    @Test
    void chewsInBurstsEndingInASwallowWhileTouching()
    {
        var rhythm = new TitheRhythm();
        var random = RandomSource.create(5);
        int bites = 0;
        int swallows = 0;
        int bitesSinceSwallow = 0;
        int lastBeat = -100;
        for (int tick = 0; tick < 600; tick++)
        {
            var beat = rhythm.tick(true, random);
            if (beat == TitheRhythm.Beat.NONE)
                continue;
            assertThat(tick - lastBeat).as("beats never pile up").isGreaterThan(TitheRhythm.BITE_GAP_MIN);
            lastBeat = tick;
            if (beat == TitheRhythm.Beat.CHEW)
            {
                bites++;
                bitesSinceSwallow++;
            }
            else
            {
                assertThat(bitesSinceSwallow).isBetween(TitheRhythm.BITES_MIN, TitheRhythm.BITES_MIN + TitheRhythm.BITES_MORE);
                bitesSinceSwallow = 0;
                swallows++;
            }
        }
        assertThat(bites).isGreaterThan(40);
        assertThat(swallows).isGreaterThan(8);

        for (int tick = 0; tick < 100; tick++)
            assertThat(rhythm.tick(false, random)).isEqualTo(TitheRhythm.Beat.NONE);
        assertThat(rhythm.tick(true, random)).as("a new hold starts with a bite").isEqualTo(TitheRhythm.Beat.CHEW);
    }

    @Test
    void armIsOneUnbrokenShapeFromShoulderToClaws()
    {
        var reach = new TitheGesture();
        for (int tick = 0; tick < 200; tick++)
            reach.tick(true, 0, 0, 5, 3);

        for (int time = 0; time < 120; time += 7)
        {
            var canvas = new TitheCanvas();
            canvas.reset(-48, -48, 192, 160);
            reach.draw(canvas, 0, 0, time % 2 == 0 ? 1 : -1, time, 99);

            assertThat(canvas.filled(0, 0)).isTrue();
            assertThat(connected(canvas, 0, 0)).as("pixels joined to the shoulder at time " + time).isEqualTo(canvas.filledCount());
            int tipX = (int) Math.floor(reach.palmX(0) * PIXELS_PER_BLOCK);
            int tipZ = (int) Math.floor(reach.palmZ(0) * PIXELS_PER_BLOCK);
            assertThat(nearestFilled(canvas, tipX, tipZ)).as("the hand ends the arm").isZero();
        }
    }

    @Test
    void eyesLightAboveTheMiddle()
    {
        var canvas = new TitheCanvas();
        canvas.reset(-32, -32, 64, 64);
        double pixel = 1 / 16.0;
        TitheMarks.eyes(canvas, 0, 0, 0, -pixel, pixel, 0);

        int left = 0;
        int right = 0;
        for (int z = -8; z <= 8; z++)
            for (int x = -8; x <= 8; x++)
            {
                if (canvas.markAt(x, z) != TitheMarks.EYE)
                    continue;
                assertThat(z).as("above the middle, up being -Z here").isNegative();
                if (x < 0)
                    left++;
                else
                    right++;
            }
        assertThat(left).isEqualTo(2);
        assertThat(right).isEqualTo(2);
    }

    @Test
    void grinIsTwoRowsOfTeethWiderThanTheHeadClimbingAtTheCorners()
    {
        var canvas = new TitheCanvas();
        canvas.reset(-64, -64, 128, 128);
        // Two ground pixels to each pixel of the head, as a stretched shadow gives
        double pixel = 2 / 16.0;
        int full = TitheTimeline.GRIN_PIXELS;
        TitheMarks.grin(canvas, full, full, 0, 0, 0, -pixel, pixel, 0);

        assertThat(canvas.markCount(TitheMarks.TOOTH)).isGreaterThan(full * 2);
        assertThat(canvas.markCount(TitheMarks.TOOTH_SHADE)).isGreaterThan(full * 2);
        boolean gap = false;
        for (int z = -16; z <= 16; z++)
            gap |= canvas.filled(0, z) && canvas.markAt(0, z) == 0 && canvas.markAt(0, z - 1) >= TitheMarks.TOOTH_SHADE
                    && canvas.markAt(0, z + 1) >= TitheMarks.TOOTH_SHADE;
        assertThat(gap).as("a dark line between the rows").isTrue();

        int widest = 0;
        int middleRow = Integer.MAX_VALUE;
        int cornerRow = Integer.MAX_VALUE;
        for (int z = -32; z <= 32; z++)
            for (int x = -32; x <= 32; x++)
            {
                if (canvas.markAt(x, z) < TitheMarks.TOOTH_SHADE)
                    continue;
                widest = Math.max(widest, Math.abs(x));
                if (x == 0)
                    middleRow = Math.min(middleRow, z);
                if (Math.abs(x) >= full * 2 - 2)
                    cornerRow = Math.min(cornerRow, z);
            }
        assertThat(widest).as("past the head's four pixels").isGreaterThan(4 * 2);
        assertThat(cornerRow).as("corners higher than the middle, up being -Z").isLessThan(middleRow - 1);

        var opening = new TitheCanvas();
        opening.reset(-64, -64, 128, 128);
        TitheMarks.grin(opening, 1, full, 0, 0, 0, -pixel, pixel, 0);
        assertThat(opening.markCount(TitheMarks.TOOTH) + opening.markCount(TitheMarks.TOOTH_SHADE))
                .as("it opens from the middle")
                .isLessThan(canvas.markCount(TitheMarks.TOOTH) + canvas.markCount(TitheMarks.TOOTH_SHADE));
    }

    @Test
    void hornsRiseAllTheWay()
    {
        for (long seed = 0; seed < TitheFigure.HORN_STYLES * 128L; seed += 128)
        {
            var horns = TitheFigure.horns(seed, TitheTimeline.HORN_PIXELS, TitheTimeline.HORN_PIXELS);
            for (int side = 0; side < 2; side++)
                for (int i = 1; i < TitheTimeline.HORN_PIXELS; i++)
                {
                    var below = horns.get(side * TitheTimeline.HORN_PIXELS + i - 1);
                    var above = horns.get(side * TitheTimeline.HORN_PIXELS + i);
                    assertThat(above[1] + above[4]).as("style " + TitheFigure.hornStyle(seed) + " box " + i + " higher than the last").isLessThan(below[1] + below[4]);
                }
        }
    }

    @Test
    void hornsGrowFromTheTopOfTheHeadOutward()
    {
        for (long seed = 0; seed < TitheFigure.HORN_STYLES * 128L; seed += 128)
        {
            var horns = TitheFigure.horns(seed, TitheTimeline.HORN_PIXELS, TitheTimeline.HORN_PIXELS);
            assertThat(horns).hasSize(TitheTimeline.HORN_PIXELS * 2);
            for (var box : horns)
            {
                assertThat(box[1]).as("above the head's top, up being -Y").isLessThan(-7);
                assertThat(Math.abs(box[0] + box[3]) / 2).as("off to a side").isGreaterThan(1.5F);
            }
        }
        assertThat(TitheFigure.horns(1, 0, TitheTimeline.HORN_PIXELS)).isEmpty();
    }

    @Test
    void hornTipsFoldInward()
    {
        for (long seed = 0; seed < TitheFigure.HORN_STYLES * 128L; seed += 128)
        {
            var horns = TitheFigure.horns(seed, TitheTimeline.HORN_PIXELS, TitheTimeline.HORN_PIXELS);
            for (int side = 0; side < 2; side++)
            {
                float widest = 0;
                for (int i = 0; i < TitheTimeline.HORN_PIXELS; i++)
                {
                    var box = horns.get(side * TitheTimeline.HORN_PIXELS + i);
                    widest = Math.max(widest, Math.abs(box[0] + box[3]) / 2);
                }
                var tip = horns.get(side * TitheTimeline.HORN_PIXELS + TitheTimeline.HORN_PIXELS - 1);
                float tipOut = Math.abs(tip[0] + tip[3]) / 2;
                assertThat(tipOut).as("style " + TitheFigure.hornStyle(seed) + " tip leans back in").isLessThan(widest - 0.5F);
                assertThat(tipOut).as("but stays off the middle").isGreaterThan(2);
                assertThat(tip[1]).as("and stands tall above the head's top at -8").isLessThan(-18);
            }
        }
    }

    private static int connected(TitheCanvas canvas, int fromX, int fromZ)
    {
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<long[]>();
        queue.add(new long[] {fromX, fromZ});
        seen.add(key(fromX, fromZ));
        while (!queue.isEmpty())
        {
            var at = queue.poll();
            for (int[] step : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            {
                int x = (int) at[0] + step[0];
                int z = (int) at[1] + step[1];
                if (canvas.filled(x, z) && seen.add(key(x, z)))
                    queue.add(new long[] {x, z});
            }
        }
        return seen.size();
    }

    private static int nearestFilled(TitheCanvas canvas, int x, int z)
    {
        for (int radius = 0; radius < 16; radius++)
            for (int dz = -radius; dz <= radius; dz++)
                for (int dx = -radius; dx <= radius; dx++)
                    if (canvas.filled(x + dx, z + dz))
                        return radius;
        return Integer.MAX_VALUE;
    }

    private static long key(int x, int z)
    {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }
}
