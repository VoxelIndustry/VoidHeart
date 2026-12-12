package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ContravoidFieldTest
{
    private static final ContravoidField FIELD = new ContravoidField(0, 0, 0, 16);

    @Test
    void aFieldReachesItsSphereAndAMarginPastIt()
    {
        assertThat(FIELD.reaches(15, 0, 0, 0)).isTrue();
        assertThat(FIELD.reaches(10, 10, 10, 0)).isFalse();
        assertThat(FIELD.reaches(18, 0, 0, 0)).isFalse();
        assertThat(FIELD.reaches(18, 0, 0, 3)).isTrue();
        assertThat(new ContravoidField(0, 0, 0, 0).reaches(0, 0, 0, 5)).isFalse();
    }

    @Test
    void aStepIsWalledOnlyIfItClosesOnAFieldWithinTheMargin()
    {
        var fields = List.of(FIELD);
        assertThat(ContravoidField.walls(fields, 30, 0, 29, 0, 0, 4)).isFalse();
        assertThat(ContravoidField.walls(fields, 20.5, 0, 19.5, 0, 0, 4)).isTrue();
        // A field that grew to its head lets it back away, never on
        assertThat(ContravoidField.walls(fields, 18, 0, 19, 0, 0, 4)).isFalse();
        assertThat(ContravoidField.walls(fields, 18, 0, 17.5, 0, 0, 4)).isTrue();
        assertThat(ContravoidField.walls(List.of(), 0, 0, 1, 0, 0, 4)).isFalse();
    }

    @Test
    void theGapIsMeasuredToTheNearestEdge()
    {
        var fields = List.of(FIELD, new ContravoidField(100, 0, 0, 8));
        assertThat(ContravoidField.gap(fields, 20, 0, 0)).isEqualTo(4);
        assertThat(ContravoidField.gap(fields, 90, 0, 0)).isEqualTo(2);
        assertThat(ContravoidField.gap(fields, 0, 0, 0)).isEqualTo(-16);
    }
}
