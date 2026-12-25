package net.voxelindustry.voidheart.common.world.overworld.ruin;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Rotation;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class RuneRuinPlanTest
{
    private static final int SEEDS = 60;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** However it crumbled and whichever way it is turned, its complex finds room, each rune where the plan puts it, on stone of its own. */
    @ParameterizedTest
    @EnumSource(RuneRuinPlan.Kind.class)
    void complex_liesWhole(RuneRuinPlan.Kind kind)
    {
        for (long seed = 0; seed < SEEDS; seed++)
            for (var turn : Rotation.values())
            {
                var plan = RuneRuinPlan.of(kind, seed).turned(turn);
                var layout = plan.layout();
                var ruin = kind + " " + seed + " " + turn;
                assertThat(layout.complete()).as("%s, %s at %s", ruin, layout.refusal(), layout.stuck()).isTrue();
                assertThat(layout.nodes().getFirst()).contains(plan.start());
                plan.pins().forEach((node, face) -> assertThat(layout.nodes().get(node)).contains(face));
                Stream.concat(layout.nodes().stream(), layout.lines().stream()).flatMap(java.util.List::stream).forEach(face ->
                        assertThat(plan.parts().get(face.block())).as("%s %s", ruin, face).matches(RuneRuinPlan.Part::solid));
            }
    }

    @ParameterizedTest
    @EnumSource(RuneRuinPlan.Kind.class)
    void ruin_staysWithinItsBounds(RuneRuinPlan.Kind kind)
    {
        for (long seed = 0; seed < SEEDS; seed++)
            for (var turn : Rotation.values())
            {
                var plan = RuneRuinPlan.of(kind, seed).turned(turn);
                assertThat(plan.width()).isLessThanOrEqualTo(RuneRuinPlan.MOST).isEqualTo(kind.width(turn));
                assertThat(plan.depth()).isLessThanOrEqualTo(RuneRuinPlan.MOST).isEqualTo(kind.depth(turn));
                assertThat(plan.parts().keySet()).allMatch(pos -> pos.getX() >= 0 && pos.getX() < plan.width() && pos.getZ() >= 0 && pos.getZ() < plan.depth()
                        && pos.getY() >= 0 && pos.getY() <= RuneRuinPlan.HEIGHT);
            }
    }

    /** Water is walled in on every side but the soil it wets, crops stand on soil, and nothing solid stands on it. */
    @ParameterizedTest
    @EnumSource(RuneRuinPlan.Kind.class)
    void ruin_holdsItsWaterAndCrops(RuneRuinPlan.Kind kind)
    {
        for (long seed = 0; seed < SEEDS; seed++)
        {
            var parts = RuneRuinPlan.of(kind, seed).parts();
            parts.forEach((pos, part) ->
            {
                if (part == RuneRuinPlan.Part.WATER)
                    for (var side : Direction.Plane.HORIZONTAL)
                        assertThat(parts).containsKey(pos.relative(side));
                if (part == RuneRuinPlan.Part.CROP)
                    assertThat(parts.get(pos.below())).isEqualTo(RuneRuinPlan.Part.SOIL);
                if (part == RuneRuinPlan.Part.SOIL)
                    assertThat(parts.get(pos.above())).isIn(null, RuneRuinPlan.Part.CROP);
            });
        }
    }

    @ParameterizedTest
    @EnumSource(Rotation.class)
    void turned_keepsEachFaceOnItsBlock(Rotation turn)
    {
        var plan = RuneRuinPlan.of(RuneRuinPlan.Kind.PLOT, 7).turned(turn);

        assertThat(plan.parts().get(plan.start().block())).isEqualTo(RuneRuinPlan.Part.SEEDS);
        assertThat(plan.parts().get(front(plan.start()).below())).isEqualTo(RuneRuinPlan.Part.SOIL);
        assertThat(plan.parts().get(plan.pins().get(2).block())).isEqualTo(RuneRuinPlan.Part.HARVEST);
    }

    private static BlockPos front(RuneFace face)
    {
        return face.block().relative(face.facing());
    }
}
