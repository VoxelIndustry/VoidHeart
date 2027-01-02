package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class FarLandingTest
{
    private static final int   MOST_QUADS = 80_000, MOST_WHOLE = 90_000;
    private static final float EYE        = 1.62F;

    private static WorldSpec spec(long seed, Land land, People people)
    {
        return WorldSpec.of(seed, WorldSize.MIDDLING, land, people);
    }

    private static FarLanding landing(WorldSpec spec)
    {
        return new FarLanding(spec, 2, 4);
    }

    @Test
    void theSameWorldLiesTheSame()
    {
        var spec = spec(7, Land.VERDANT, People.FEUDAL);
        assertThat(landing(spec).mesh()).isEqualTo(landing(spec).mesh());
    }

    @ParameterizedTest
    @EnumSource(Land.class)
    void groundMeetsTheSillAndTheCampStandsLevel(Land land)
    {
        for (long seed = 1; seed <= 6; seed++)
        {
            var landing = landing(spec(seed, land, People.HOLY));
            for (int x = -8; x < 8; x++)
                for (int z = -1; z >= -8; z--)
                {
                    assertThat(landing.height(x + 0.5, z + 0.5)).as("%s %d at %d %d", land, seed, x, z).isZero();
                    assertThat(landing.grid.empty(x, 0, z) && landing.grid.empty(x, 1, z) && landing.grid.empty(x, 2, z)).as("%s %d clear at %d %d", land, seed, x, z).isTrue();
                }
        }
    }

    @ParameterizedTest
    @EnumSource(Land.class)
    void theWayUpToTheTownIsClear(Land land)
    {
        for (long seed = 1; seed <= 6; seed++)
        {
            var landing = landing(spec(seed, land, People.FEUDAL));
            for (int z = -9; z >= -36; z--)
                for (int up = 0; up < 3; up++)
                {
                    int x = (int) Math.floor(landing.track(z + 0.5));
                    assertThat(landing.grid.empty(x, landing.height(x + 0.5, z + 0.5) + up, z)).as("%s %d at z %d, %d up", land, seed, z, up).isTrue();
                }
        }
    }

    @Test
    void itsTownIsSeenFromTheDoor()
    {
        var hidden = new ArrayList<String>();
        for (var land : Land.values())
            for (var people : People.values())
                for (long seed = 1; seed <= 4; seed++)
                {
                    var landing = landing(spec(seed * 31, land, people));
                    if (seen(landing) < 12)
                        hidden.add(land + " " + people + " " + seed + ": " + seen(landing));
                }
        assertThat(hidden).isEmpty();
    }

    /** How many of its town's blocks somebody a few steps before the door sees. */
    private static int seen(FarLanding landing)
    {
        int seen = 0;
        for (int x = landing.townX - 14; x < landing.townX + 14; x++)
            for (int z = landing.townZ - 14; z < landing.townZ + 14; z++)
                for (int y = landing.townFloor + 1; y < landing.townFloor + 24; y += 2)
                {
                    var stuff = landing.grid.at(x, y, z);
                    if (stuff != null && (stuff.kind == FarStuff.Kind.BUILT || stuff.kind == FarStuff.Kind.WINDOW)
                            && landing.grid.empty(x, y, z + 1) && landing.grid.sees(0, EYE, 4, x + 0.5, y + 0.5, z + 1.05))
                        seen++;
                }
        return seen;
    }

    @ParameterizedTest
    @EnumSource(Land.class)
    void itIsLaidWithinItsBounds(Land land)
    {
        for (var people : People.values())
        {
            var landing = landing(spec(3, land, people));
            int quads = landing.mesh().length / FarMesh.PER_QUAD;
            assertThat(quads).as("%s %s", land, people).isBetween(5_000, MOST_QUADS);
        }
    }

    @ParameterizedTest
    @EnumSource(Land.class)
    void aSmallerDoorShowsLessOfIt(Land land)
    {
        var spec = spec(3, land, People.FEUDAL);
        int widest = new FarLanding(spec, FarGrid.OPENS, 16).mesh().length;
        assertThat(widest / FarMesh.PER_QUAD).isLessThan(MOST_QUADS);
        assertThat(landing(spec).mesh().length).isLessThan(widest);
    }

    @ParameterizedTest
    @EnumSource(Land.class)
    void allOfItIsStillFewEnoughToDrawWhileItFolds(Land land)
    {
        assertThat(FarLanding.whole(spec(3, land, People.HOLY)).mesh().length / FarMesh.PER_QUAD).isBetween(20_000, MOST_WHOLE);
    }

    /** Culling is off, but what looks away from the door is wasted all the same. */
    @Test
    void topsLieUnderTheEyeInOrder()
    {
        int[] mesh = landing(spec(5, Land.HIGHLAND, People.GIANTS)).mesh();
        for (int quad = 0; quad < mesh.length; quad += FarMesh.PER_QUAD)
        {
            int looks = mesh[quad + 4] >> 8 & 0xFF, kind = mesh[quad + 4] & 0xFF;
            if (kind == FarStuff.Kind.PUFF.ordinal() || looks != FarMesh.LEVEL || (mesh[quad + 4] >> 16 & 1) == 1)
                continue;
            float[] a = at(mesh, quad, 0), b = at(mesh, quad, 1), c = at(mesh, quad, 2);
            float up = (b[2] - a[2]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[2] - a[2]);
            assertThat(up).isPositive();
        }
    }

    private static float[] at(int[] mesh, int quad, int corner)
    {
        int from = quad + corner * FarMesh.INTS;
        return new float[] { Float.intBitsToFloat(mesh[from]), Float.intBitsToFloat(mesh[from + 1]), Float.intBitsToFloat(mesh[from + 2]) };
    }
}
