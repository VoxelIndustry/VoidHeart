package net.voxelindustry.voidheart.common.content.rune;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GlazeCellsTest
{
    @Test
    void itRunsAheadOfTheCasterAndWidens()
    {
        // Facing south, +z
        var columns = GlazeCells.columns(0);
        assertThat(columns).allSatisfy(column -> assertThat(column.dz()).isBetween(1, GlazeCells.LENGTH));
        assertThat(columns).noneMatch(column -> column.dx() == 0 && column.dz() == 0);
        long near = columns.stream().filter(column -> column.dz() == 1).count();
        long far = columns.stream().filter(column -> column.dz() == GlazeCells.LENGTH).count();
        assertThat(near).isEqualTo(1);
        assertThat(far).isEqualTo(5);
    }

    @Test
    void itTurnsWithItsHeading()
    {
        // Facing west, -x
        assertThat(GlazeCells.columns(90)).allSatisfy(column -> assertThat(column.dx()).isBetween(-GlazeCells.LENGTH, -1));
    }

    @Test
    void itCracksFromTheEdgesAndTheFarEnd()
    {
        var columns = GlazeCells.columns(0);
        var near = columns.stream().filter(column -> column.dx() == 0 && column.dz() == 1).findFirst().orElseThrow();
        var edge = columns.stream().filter(column -> column.dx() != 0 && column.dz() == 7).findFirst().orElseThrow();
        assertThat(near.rank()).isLessThan(edge.rank());
        assertThat(GlazeCells.holds(edge.rank(), 0)).isTrue();
        assertThat(GlazeCells.holds(edge.rank(), 0.2F)).isFalse();
        assertThat(GlazeCells.holds(near.rank(), 0.2F)).isTrue();
        assertThat(columns).allSatisfy(column -> assertThat(GlazeCells.holds(column.rank(), 1)).isFalse());
    }
}
