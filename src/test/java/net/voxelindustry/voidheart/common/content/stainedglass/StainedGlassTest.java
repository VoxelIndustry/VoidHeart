package net.voxelindustry.voidheart.common.content.stainedglass;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class StainedGlassTest
{
    private static final double NOON = 0, AFTERNOON = Math.toRadians(50), MORNING = Math.toRadians(310), NIGHT = Math.PI;

    @Test
    void everyPictureIsAsLargeAsItsWindow() throws IOException
    {
        for (var glass : StainedGlass.ALL)
        {
            for (var picture : new String[] { "block/stained_glass/" + glass.id(), "misc/stained_glass/" + glass.id(), "misc/stained_glass/" + glass.id() + "_far" })
            {
                var image = ImageIO.read(new File("src/main/resources/assets/voidheart/textures/" + picture + ".png"));
                assertThat(image.getWidth()).as(picture).isEqualTo(glass.width() * 16);
                assertThat(image.getHeight()).as(picture).isEqualTo(glass.height() * 16);
            }
        }
    }

    @Test
    void everyPilgrimButTheSealedOneHasItsWindow()
    {
        var windows = new HashSet<StainedGlass>();
        for (var pilgrim : ShoresPilgrim.values())
        {
            var glass = StainedGlass.of(pilgrim);
            assertThat(glass == null).as("%s", pilgrim).isEqualTo(pilgrim == ShoresPilgrim.SEALED);
            if (glass != null)
                assertThat(windows.add(glass)).isTrue();
        }
    }

    @Test
    void aHungWindowNamesEachOfItsBlocksOnce()
    {
        for (int facing = 0; facing < Compass.COUNT; facing++)
        {
            var hung = new HungGlass(StainedGlass.ARMILLARY, 10, 20, 30, facing);
            var tiles = new HashSet<Integer>();
            hung.forEach((x, y, z, tile) ->
            {
                tiles.add(tile);
                assertThat(hung.tileAt(x, y, z)).isEqualTo(tile);
            });
            assertThat(tiles).hasSize(StainedGlass.ARMILLARY.tiles());
            assertThat(hung.tileAt(10, 19, 30)).isEqualTo(HungGlass.NONE);
            assertThat(hung.tileAt(10 + Compass.dx(facing), 20, 30 + Compass.dz(facing))).isEqualTo(HungGlass.NONE);
        }
        // Looking north at a front facing south, right is east
        assertThat(HungGlass.right(Compass.SOUTH)).isEqualTo(Compass.EAST);
    }

    @Test
    void aMirroredWindowStaysWhole()
    {
        var glass = StainedGlass.PALE_RIDER;
        for (int tile = 0; tile < glass.tiles(); tile++)
        {
            assertThat(glass.mirrored(glass.mirrored(tile))).isEqualTo(tile);
            assertThat(glass.column(glass.mirrored(tile))).isEqualTo(glass.width() - 1 - glass.column(tile));
        }
    }

    /** Whichever block of an opening of its size is clicked, the window drops into it. */
    @Test
    void aWindowDropsIntoAnOpeningOfItsSize()
    {
        for (var glass : StainedGlass.ALL)
        {
            for (int row = 0; row < glass.height(); row++)
            {
                for (int column = 0; column < glass.width(); column++)
                {
                    int left = -column, bottom = -row;
                    var fit = GlassFitting.of(glass, (across, up) -> across >= left && across < left + glass.width() && up >= bottom && up < bottom + glass.height(), false);
                    assertThat(fit).as("%s from %d %d", glass, column, row).isEqualTo(new GlassFitting.Fit(column, row));
                }
            }
        }
    }

    @Test
    void inTheOpenItStandsOnTheBlockClickedByItsMiddle()
    {
        assertThat(GlassFitting.of(StainedGlass.HEART, (across, up) -> up >= 0, false)).isEqualTo(new GlassFitting.Fit(2, 0));
        assertThat(GlassFitting.of(StainedGlass.HEART, (across, up) -> up <= 0, true)).isEqualTo(new GlassFitting.Fit(2, 4));
        assertThat(GlassFitting.of(StainedGlass.HEART, (across, up) -> true, false)).isEqualTo(new GlassFitting.Fit(2, 0));
    }

    @Test
    void itFitsNoOpeningTooSmallForIt()
    {
        assertThat(GlassFitting.of(StainedGlass.WATCHER, (across, up) -> Math.abs(across) <= 1 && up >= 0 && up < 2, false)).isNull();
    }

    /** An opening larger than the window has it in a corner of it rather than floating. */
    @Test
    void itLeansOnWhateverIsThere()
    {
        var fit = GlassFitting.of(StainedGlass.THISTLE, (across, up) -> across >= 0 && across < 6 && up >= 0, false);
        assertThat(fit).isEqualTo(new GlassFitting.Fit(0, 0));
    }

    @Test
    void lightFallsAwayFromTheSun()
    {
        // The sun in the west shines through a window facing east from behind, into the room before it
        assertThat(WindowLight.beam(AFTERNOON, Compass.EAST, 1)).isNotNull();
        assertThat(WindowLight.beam(AFTERNOON, Compass.EAST, -1)).isNull();
        assertThat(WindowLight.beam(MORNING, Compass.EAST, 1)).isNull();
        assertThat(WindowLight.beam(MORNING, Compass.EAST, -1)).isNotNull();
        assertThat(WindowLight.beam(AFTERNOON, Compass.WEST, -1)).isNotNull();
        for (int facing = 0; facing < Compass.COUNT; facing++)
            assertThat(WindowLight.beam(NIGHT, facing, 1)).isNull();
        assertThat(WindowLight.beam(NOON, Compass.EAST, 1)).isNull();
        assertThat(WindowLight.beam(NOON, Compass.SOUTH, 1)).isNotNull();
    }

    /** A north or south window's light swings east as the sun goes west, whichever way its front faces. */
    @Test
    void lightSwingsAcrossANorthernRoomWithTheSun()
    {
        for (int facing : new int[] { Compass.NORTH, Compass.SOUTH })
        {
            double east = Compass.dx(HungGlass.right(facing));
            assertThat(WindowLight.beam(AFTERNOON, facing, 1).drift() * east).isPositive();
            assertThat(WindowLight.beam(MORNING, facing, 1).drift() * east).isNegative();
        }
    }

    @Test
    void theWholePictureLandsOnAWideFloor()
    {
        var glass = StainedGlass.HEART;
        var beam = WindowLight.beam(AFTERNOON, Compass.EAST, 1);
        // A floor three blocks under the window's sill
        double[][] floor = { { -50, -3, 0 }, { 50, -3, 0 }, { 50, -3, 50 }, { -50, -3, 50 } };
        var lit = WindowLight.lit(beam, glass, floor);
        assertThat(lit).hasSize(4);
        assertThat(lit.stream().mapToDouble(point -> point[2]).min().orElseThrow()).isCloseTo(3 / beam.fall(), within(1e-9));
        assertThat(lit.stream().mapToDouble(point -> point[2]).max().orElseThrow()).isCloseTo(8 / beam.fall(), within(1e-9));
        for (var point : lit)
        {
            assertThat(point[3]).isBetween(-1e-9, glass.width() + 1e-9);
            assertThat(point[4]).isBetween(-1e-9, glass.height() + 1e-9);
        }
        assertThat(WindowLight.lit(beam, glass, new double[][] { { 20, -3, 0 }, { 21, -3, 0 }, { 21, -3, 1 }, { 20, -3, 1 } })).isEmpty();
    }
}
