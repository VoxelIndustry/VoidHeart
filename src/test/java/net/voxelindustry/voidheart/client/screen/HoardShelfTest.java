package net.voxelindustry.voidheart.client.screen;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HoardShelfTest
{
    private static final int CELL = HoardFrame.CELL;

    @Test
    void smallestScreenKeepsTheOldSlab()
    {
        var frame = new HoardFrame().fit(200, 220, 0);
        assertThat(frame.columns()).isEqualTo(HoardFrame.MIN_COLUMNS);
        assertThat(frame.rows()).isEqualTo(HoardFrame.MIN_ROWS);
        assertThat(frame.panelHeight()).isEqualTo(225);
        assertThat(frame.inventoryX()).isEqualTo(9);
        assertThat(frame.inventoryY()).isEqualTo(141);
    }

    @Test
    void largeScreenGrowsToTheCap()
    {
        var frame = new HoardFrame().fit(960, 540, 0);
        assertThat(frame.columns()).isEqualTo(HoardFrame.MAX_COLUMNS);
        assertThat(frame.rows()).isEqualTo(HoardFrame.MAX_ROWS);
        assertThat(frame.panelWidth()).isLessThanOrEqualTo(960 - 2 * HoardFrame.MARGIN);
        assertThat(frame.panelHeight()).isLessThanOrEqualTo(540 - 2 * HoardFrame.MARGIN);
    }

    @Test
    void slabFitsTheScreenItWasCutFor()
    {
        for (int[] screen : new int[][] { { 480, 270 }, { 640, 360 }, { 427, 240 }, { 400, 250 } })
            for (int besides : new int[] { 0, 131 })
            {
                var frame = new HoardFrame().fit(screen[0], screen[1], besides);
                if (frame.rows() > HoardFrame.MIN_ROWS)
                    assertThat(frame.panelHeight()).isLessThanOrEqualTo(screen[1] - 2 * HoardFrame.MARGIN);
                if (frame.columns() > HoardFrame.MIN_COLUMNS)
                    assertThat(frame.panelWidth() + besides).isLessThanOrEqualTo(screen[0] - 2 * HoardFrame.MARGIN);
                // The inventory lies under the plates and the whisper, inside the slab
                assertThat(frame.inventoryY() - 1).isGreaterThanOrEqualTo(frame.whisperY() + 9 + 3);
                assertThat(frame.inventoryX() - 1 + HoardFrame.INVENTORY_W).isLessThanOrEqualTo(frame.panelWidth() - HoardFrame.PAD);
                assertThat(frame.worksWhisperY() + 9).isLessThan(frame.panelHeight());
            }
    }

    @Test
    void bandsStackUnderTheirEyebrows()
    {
        var bands = HoardShelf.bands(new int[] { 10, 3 }, 9);
        assertThat(bands).hasSize(2);
        assertThat(bands.get(0).top()).isZero();
        assertThat(bands.get(0).bottom()).isEqualTo(HoardShelf.EYEBROW_H + 2 * CELL);
        assertThat(bands.get(1).top()).isEqualTo(bands.get(0).bottom() + HoardShelf.GAP);
        assertThat(HoardShelf.height(bands)).isEqualTo(bands.get(1).bottom());
    }

    @Test
    void emptyBandKeepsOneRowAndMissingSectionNone()
    {
        var bands = HoardShelf.bands(new int[] { 0, -1 }, 9);
        assertThat(bands).hasSize(1);
        assertThat(bands.getFirst().bottom()).isEqualTo(HoardShelf.EYEBROW_H + CELL);
        assertThat(HoardShelf.plateAt(bands, 4, HoardShelf.EYEBROW_H + 4, 0)).isEqualTo(-1);
    }

    @Test
    void platesAreFoundInTheirBand()
    {
        var bands = HoardShelf.bands(new int[] { 10, 3 }, 9);
        assertThat(HoardShelf.plateAt(bands, 1, HoardShelf.EYEBROW_H + 1, 0)).isZero();
        assertThat(HoardShelf.plateAt(bands, 1, HoardShelf.EYEBROW_H + CELL + 1, 0)).isEqualTo(9);
        // Past the last plate of a row, and on an eyebrow, there is none
        assertThat(HoardShelf.plateAt(bands, CELL + 1, HoardShelf.EYEBROW_H + CELL + 1, 0)).isEqualTo(-1);
        assertThat(HoardShelf.plateAt(bands, 1, 2, 0)).isEqualTo(-1);
        var second = bands.get(1);
        assertThat(HoardShelf.plateAt(bands, 2 * CELL + 1, second.platesTop() + 1, 0)).isEqualTo(2);
        assertThat(HoardShelf.bandAt(bands, second.platesTop() + 1)).isEqualTo(second);
        assertThat(HoardShelf.bandAt(bands, 10_000)).isEqualTo(second);
    }

    @Test
    void eyebrowStaysPinnedUntilTheNextBandPushesIt()
    {
        var bands = HoardShelf.bands(new int[] { 45, 9 }, 9);
        var first = bands.getFirst();
        assertThat(HoardShelf.pinned(bands, 0)).isNull();
        assertThat(HoardShelf.pinned(bands, CELL)).isEqualTo(first);
        assertThat(HoardShelf.pinnedTop(first, CELL)).isEqualTo(CELL);
        // Under the pinned eyebrow no plate answers
        assertThat(HoardShelf.plateAt(bands, 1, CELL + 2, CELL)).isEqualTo(-1);
        int nearEnd = first.bottom() - 4;
        assertThat(HoardShelf.pinnedTop(first, nearEnd)).isEqualTo(first.bottom() - HoardShelf.EYEBROW_H);
        assertThat(HoardShelf.maxScroll(bands, 4 * CELL)).isEqualTo(HoardShelf.height(bands) - 4 * CELL);
    }

    @Test
    void aReserveStripSitsBetweenTheEyebrowAndThePlates_wrappingItsChips()
    {
        // Nine columns hold four chips a row, so seven chips take two rows
        var bands = HoardShelf.bands(new int[] { 10, 3 }, new int[] { 7, 0 }, 9);
        var personal = bands.getFirst();
        assertThat(personal.chipsPerRow()).isEqualTo(4);
        assertThat(personal.stripHeight()).isEqualTo(2 * HoardShelf.CHIP_H + HoardShelf.STRIP_PAD);
        assertThat(personal.platesTop()).isEqualTo(HoardShelf.EYEBROW_H + personal.stripHeight());
        assertThat(bands.get(1).stripHeight()).isZero();
        assertThat(bands.get(1).platesTop()).isEqualTo(bands.get(1).top() + HoardShelf.EYEBROW_H);

        assertThat(personal.chipAt(0, HoardShelf.EYEBROW_H)).isZero();
        assertThat(personal.chipAt(HoardShelf.CHIP_W * 3 + 1, HoardShelf.EYEBROW_H + 1)).isEqualTo(3);
        assertThat(personal.chipAt(HoardShelf.CHIP_W * 2, HoardShelf.EYEBROW_H + HoardShelf.CHIP_H)).isEqualTo(6);
        assertThat(personal.chipAt(HoardShelf.CHIP_W * 3, HoardShelf.EYEBROW_H + HoardShelf.CHIP_H)).as("past the last chip").isEqualTo(-1);
        assertThat(personal.chipAt(0, HoardShelf.EYEBROW_H - 1)).as("on the eyebrow").isEqualTo(-1);
        // No plate is found on the strip
        assertThat(HoardShelf.plateAt(bands, 1, HoardShelf.EYEBROW_H + 1, 0)).isEqualTo(-1);
        assertThat(HoardShelf.plateAt(bands, 1, personal.platesTop() + 1, 0)).isZero();
    }
}
