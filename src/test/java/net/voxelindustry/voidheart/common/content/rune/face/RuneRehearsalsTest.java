package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.RuneTempering;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneRehearsalsTest
{
    private static final Vec3 MIDDLE = new Vec3(0.5, 1, 0.5);
    private static final Vec3 OUT    = new Vec3(0.5, 1.5, 0.5);

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<RuneRehearsals.Mark> marks(Glyph... glyphs)
    {
        var rune = RunePacking.pack(List.of(glyphs), RuneCarrier.FACE, SlateSize.LESSER, RuneCarrier.FACE.largest());
        assertThat(rune).as("%s packs on a face", List.of(glyphs)).isNotNull();
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.FACE);
        assertThat(cast).as("%s reads on a face", List.of(glyphs)).isNotNull();
        return RuneRehearsals.marks(cast, RuneTempering.of(cast, false), rune.single(GlyphRole.TRIGGER).orElse(null), rune.single(GlyphRole.TARGET).orElse(null),
                MIDDLE, OUT);
    }

    private static List<Float> radii(List<RuneRehearsals.Mark> marks, int kind)
    {
        return marks.stream().filter(mark -> mark.kind() == kind).map(RuneRehearsals.Mark::radius).toList();
    }

    @Test
    void approachingTouch_wakesWithinItsRadiusAndActsWithinTouchReach()
    {
        var marks = marks(FIERY, TOUCH, APPROACH);
        assertThat(radii(marks, RuneRehearsals.WAKES)).containsExactly((float) RuneBalance.APPROACH_RADIUS);
        assertThat(radii(marks, RuneRehearsals.ACTS)).containsExactly((float) RuneBalance.FACE_TOUCH_REACH);
        assertThat(marks.stream().filter(mark -> mark.kind() == RuneRehearsals.WAKES).findFirst().orElseThrow().centre()).isEqualTo(MIDDLE);
    }

    @Test
    void treadBurst_showsOnlyHowFarItBursts()
    {
        var marks = marks(STILLNESS, BURST, TREAD);
        assertThat(radii(marks, RuneRehearsals.WAKES)).isEmpty();
        var rune = RunePacking.pack(List.of(STILLNESS, BURST, TREAD), RuneCarrier.FACE, SlateSize.LESSER, RuneCarrier.FACE.largest());
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.FACE);
        assertThat(radii(marks, RuneRehearsals.ACTS)).containsExactly((float) RuneOutcome.reach(cast, RuneTempering.of(cast, false)).radius());
    }

    @Test
    void gazingBolt_wakesFarAndShowsNoActingRing()
    {
        var marks = marks(SUFFERING, BOLT, GAZE);
        assertThat(radii(marks, RuneRehearsals.WAKES)).containsExactly((float) RuneBalance.GAZE_RANGE);
        assertThat(radii(marks, RuneRehearsals.ACTS)).isEmpty();
    }

    @Test
    void blockTarget_showsTheBlocksNotRings()
    {
        assertThat(marks(FIERY, BEAM, SIGNAL, BLOCK)).isEmpty();
    }

    @Test
    void itemTarget_showsTheRoomItGathersFrom()
    {
        assertThat(radii(marks(FIERY, TOUCH, SIGNAL, ITEM), RuneRehearsals.ACTS)).containsExactly((float) RuneBalance.TARGET_ITEM_RADIUS);
    }
}
