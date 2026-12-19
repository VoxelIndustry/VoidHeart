package net.voxelindustry.voidheart.common.content.underway;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JamFieldTest
{
    private final JamField field = new JamField(0, 0, 0, 8, 100);

    @Test
    void itCoversItsBallUntilItSettles()
    {
        assertThat(field.covers(7.9, 0, 0, 0)).isTrue();
        assertThat(field.covers(6, 6, 0, 0)).as("8.5 out").isFalse();
        assertThat(field.covers(0, 0, 0, 99)).isTrue();
        assertThat(field.covers(0, 0, 0, 100)).as("settled").isFalse();
    }

    @Test
    void itBlindsASightPassingThroughIt()
    {
        assertThat(field.blinds(-20, 0, 0, 20, 0, 0, 0)).as("straight through").isTrue();
        assertThat(field.blinds(-20, 9, 0, 20, 9, 0, 0)).as("passing over it").isFalse();
        assertThat(field.blinds(3, 0, 0, 30, 0, 0, 0)).as("from inside it").isTrue();
        assertThat(field.blinds(20, 0, 0, 30, 0, 0, 0)).as("both ends beyond it, on one side").isFalse();
        assertThat(field.blinds(-20, 0, 0, 20, 0, 0, 100)).as("settled").isFalse();
    }
}
