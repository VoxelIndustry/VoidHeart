package net.voxelindustry.voidheart.common.content.conquest.daylight;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class BettermentTest
{
    @Test
    void aStepIsReachedOnceAllItAsksIsSet()
    {
        assertThat(Betterment.DRUM.reached(3)).isZero();
        assertThat(Betterment.DRUM.reached(4)).isOne();
        assertThat(Betterment.DRUM.lacks(1)).isEqualTo(3);
        assertThat(Betterment.DRUM.lacks(4)).isZero();
        assertThat(Betterment.DRUM.clamp(9)).isEqualTo(4);
    }

    @Test
    void aLensAsksForItsSecondStepOnTopOfItsFirst()
    {
        assertThat(Betterment.LENS.steps()).isEqualTo(2);
        assertThat(Betterment.LENS.lacks(0)).isEqualTo(8);
        assertThat(Betterment.LENS.lacks(8)).isEqualTo(16);
        assertThat(Betterment.LENS.reached(23)).isOne();
        assertThat(Betterment.LENS.reached(24)).isEqualTo(2);
        assertThat(Betterment.LENS.paid(23)).isEqualTo(8);
        assertThat(Betterment.LENS.paid(7)).isZero();
        assertThat(Betterment.LENS.next(24)).isEqualTo(24);
    }

    @ParameterizedTest
    @EnumSource(Betterment.class)
    void everyStepIsWorded(Betterment betterment) throws IOException
    {
        var words = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        for (int step = 1; step <= betterment.steps(); step++)
        {
            assertThat(words.has(Daylight.key(betterment, step))).as(Daylight.key(betterment, step)).isTrue();
            assertThat(words.has(Daylight.key(betterment, step) + ".once")).isTrue();
        }
    }

    @Test
    void whatIsToldTurnsOnWhatIsSetAndWhatIsHeld()
    {
        assertThat(Daylight.told(Betterment.CORE, 0, false)).as("nothing set, none in hand").isEmpty();
        assertThat(Daylight.told(Betterment.CORE, 0, true)).as("what it would do").isPresent();
        assertThat(Daylight.told(Betterment.CORE, 2, false)).as("what is still missing").isPresent();
        assertThat(Daylight.told(Betterment.LENS, 8, false)).isNotEqualTo(Daylight.told(Betterment.LENS, 8, true));
        assertThat(Daylight.told(Betterment.LENS, 24, false)).isEqualTo(Daylight.told(Betterment.LENS, 24, true));
    }
}
