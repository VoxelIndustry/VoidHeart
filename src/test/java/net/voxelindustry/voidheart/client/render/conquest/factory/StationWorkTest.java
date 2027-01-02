package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineVoices.Voice;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The press, the vat and the kiln: each beat takes up where the last left off, and nothing goes through anything else. */
class StationWorkTest
{
    private static final Offset<Float> JOINED = Offset.offset(0.002F);
    private static final int           PRESSED = 30, BLED = 30;

    @Test
    void thePressGoesOnFromEachBeatToTheNext()
    {
        for (int number = 0; number < 40; number++)
            for (int beat = 0; beat <= PRESSED; beat++)
            {
                assertThat(PressWork.leaf(beat, Beat.LENGTH)).isCloseTo(PressWork.leaf(beat + 1, 0), JOINED);
                assertThat(PressWork.ram(number, beat, Beat.LENGTH)).as("beat %d", beat).isCloseTo(PressWork.ram(number, beat + 1, 0), JOINED);
            }
        assertThat(PressWork.leaf(0, 0)).isEqualTo(1);
        assertThat(PressWork.leaf(PRESSED, Beat.LENGTH)).isEqualTo(1);
    }

    @Test
    void aBodyOnlyTakesShapeWhereNobodyCanSeeIt()
    {
        assertThat(PressWork.pressed(PressWork.PART)).isTrue();
        assertThat(PressWork.pressed(PressWork.PART - 1)).isFalse();
        assertThat(PressWork.leaf(PressWork.PART, 0)).isZero();
        assertThat(PressWork.ram(3, PressWork.PART, 0)).isEqualTo(1);
    }

    @Test
    void theVatGoesOnFromEachBeatToTheNext()
    {
        for (int beat = 0; beat <= BLED; beat++)
        {
            assertThat(VatWork.down(beat, Beat.LENGTH)).as("beat %d", beat).isCloseTo(VatWork.down(beat + 1, 0), JOINED);
            assertThat(VatWork.soaked(beat, Beat.LENGTH)).isCloseTo(VatWork.soaked(beat + 1, 0), JOINED);
        }
        assertThat(VatWork.down(BLED, Beat.LENGTH)).isZero();
        assertThat(VatWork.soaked(VatWork.DOWN, Beat.LENGTH)).isZero();
        assertThat(VatWork.soaked(VatWork.LIFT, 0)).isEqualTo(1);
    }

    @Test
    void theNotchesOpenForALowBodyAsItComesAndGoesAndNeverWhileItIsBled()
    {
        var coming = body(HungBody.Stage.PRESSED);
        assertThat(VatWork.opens(coming, -4)).isFalse();
        assertThat(VatWork.opens(coming, -1)).isTrue();
        assertThat(VatWork.opens(coming, 0)).isFalse();
        assertThat(VatWork.opens(body(HungBody.Stage.BLED), 0)).isTrue();
        assertThat(VatWork.opens(body(HungBody.Stage.BLED), 2)).isTrue();
        assertThat(VatWork.opens(body(HungBody.Stage.BLED), 3)).isFalse();
        assertThat(VatWork.blood(1) * 16).isLessThanOrEqualTo(StationGeometry.SILL);
        assertThat(VatWork.low(1.62F)).isFalse();
        assertThat(VatWork.low(1.2F)).isTrue();
    }

    @Test
    void aDoorOverlapsItsLeavesAndClearsTheMouth()
    {
        assertThat(KilnWork.door(true, 0)).isZero();
        assertThat(KilnWork.door(true, 40)).isEqualTo(1);
        assertThat(KilnWork.door(false, 0)).isEqualTo(1);
        assertThat(KilnWork.door(false, 40)).isCloseTo(0, JOINED);
        for (float up = 0; up <= 1; up += 0.05F)
            for (int leaf = 1; leaf < KilnWork.LEAVES; leaf++)
                assertThat(KilnWork.leaf(leaf, up)).isBetween(KilnWork.leaf(leaf - 1, up), KilnWork.leaf(leaf - 1, up) + KilnWork.tall());
        assertThat(KilnWork.leaf(0, 0)).isEqualTo(StationGeometry.HEARTH);
        assertThat(KilnWork.leaf(KilnWork.LEAVES - 1, 0) + KilnWork.tall()).isCloseTo(StationGeometry.LINTEL, JOINED);
        assertThat(KilnWork.leaf(0, 1)).isGreaterThan(StationGeometry.LINTEL - 4);
    }

    @Test
    void aDiesFaceIsAllItsHollowLeaves()
    {
        for (var size : FrameSize.values())
            for (long seed = 0; seed < 12; seed++)
                for (boolean east : new boolean[] { true, false })
                {
                    var design = new AbominationDesign(size, FrameForm.EARTH, BloodTier.QUICKENED, List.of(), Set.of(), Calling.GUARDIAN, seed);
                    var hollow = Mould.hollow(design, east);
                    var covered = new boolean[Mould.TALL][Mould.WIDE];
                    for (var block : Mould.of(design, east).proud())
                        for (int y = block.y0() / Mould.CELL; y < block.y1() / Mould.CELL; y++)
                            for (int x = block.x0() / Mould.CELL; x < block.x1() / Mould.CELL; x++)
                            {
                                assertThat(covered[y][x] || hollow[y][x]).isFalse();
                                covered[y][x] = true;
                            }
                    int cut = 0;
                    for (int y = 0; y < Mould.TALL; y++)
                        for (int x = 0; x < Mould.WIDE; x++)
                        {
                            assertThat(covered[y][x]).isNotEqualTo(hollow[y][x]);
                            cut += hollow[y][x] ? 1 : 0;
                        }
                    assertThat(cut).as("%s %d", size, seed).isGreaterThan(25);
                }
    }

    @Test
    void eachMomentIsHeardOnce()
    {
        var heard = new EnumMap<Voice, Integer>(Voice.class);
        for (var station : Station.values())
            for (int beat = 1; beat <= 40; beat++)
                for (int tick = 0; tick < 20; tick++)
                    if (LineVoices.at(station, 5, beat, tick) instanceof Voice voice)
                        heard.merge(voice, 1, Integer::sum);
        for (var once : List.of(Voice.HEAVE, Voice.SHUT, Voice.PART, Voice.FALL, Voice.DIP, Voice.LIFT, Voice.DOOR))
            assertThat(heard).containsEntry(once, 1);
        assertThat(heard).containsKeys(Voice.values());
        // The weapon drawn and closed on, then the shield
        assertThat(heard).containsEntry(Voice.TAKE, 2).containsEntry(Voice.CLASP, 4);
        assertThat(heard.get(Voice.RAM)).isBetween(10, 14);
    }

    private static HungBody body(HungBody.Stage stage)
    {
        var design = new AbominationDesign(FrameSize.LARGE, FrameForm.FLESH, BloodTier.QUICKENED, List.of(), Set.of(), Calling.GUARDIAN, 1);
        return new HungBody(0, design, stage, 0, BlockPos.ZERO, BlockPos.ZERO, 0);
    }
}
