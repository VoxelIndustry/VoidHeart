package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class GhostsTest
{
    private static final Crosser SOMEBODY = new Crosser(null, HeldArms.NONE);

    @Test
    void walksOnToAPlaceOfItsOwnAndStands()
    {
        var ghosts = new Ghosts();
        ghosts.enter(SOMEBODY, 0.5F, -0.2F);
        ghosts.enter(SOMEBODY, -0.5F, -0.2F);
        float farthest = 0;
        for (int tick = 0; tick < 400; tick++)
        {
            float x = ghosts.all.getFirst().x, z = ghosts.all.getFirst().z;
            ghosts.tick();
            farthest = Math.max(farthest, (float) Math.hypot(ghosts.all.getFirst().x - x, ghosts.all.getFirst().z - z));
        }
        assertThat(farthest).isLessThanOrEqualTo(Ghosts.PACE + 1.0E-4F);
        var one = ghosts.all.get(0);
        var other = ghosts.all.get(1);
        assertThat(Math.hypot(one.x - other.x, one.z - other.z)).isGreaterThan(3);
        assertThat(one.z).isLessThan(-5);
        assertThat(one.stride).isLessThan(0.01F);
    }

    @Test
    void comesInFromPastTheFrameAfterAnotherPortal()
    {
        var ghosts = new Ghosts();
        ghosts.arrive(SOMEBODY, 2);
        assertThat(ghosts.all.getFirst().x).isGreaterThan(2);
        for (int tick = 0; tick < 400; tick++)
            ghosts.tick();
        assertThat(ghosts.standing()).singleElement().satisfies(ghost -> assertThat(ghost.z).isLessThan(-5));
    }

    @Test
    void theOneThatStoodLongestLeavesAsMoreCome()
    {
        var ghosts = new Ghosts();
        for (int crosser = 0; crosser < 20; crosser++)
        {
            ghosts.enter(SOMEBODY, crosser % 2 - 0.5F, -0.2F);
            for (int tick = 0; tick < 60; tick++)
                ghosts.tick();
            assertThat(ghosts.all.stream().filter(ghost -> ghost.place >= 0).map(ghost -> ghost.place)).doesNotHaveDuplicates().hasSizeLessThanOrEqualTo(6);
        }
        for (int tick = 0; tick < 1200; tick++)
            ghosts.tick();
        assertThat(ghosts.all).hasSize(6);
    }

    /** Nobody walks through a brazier or the stakes, by whichever portal they came. */
    @ParameterizedTest
    @ValueSource(floats = { 1, 2, 4, 8 })
    void keepsClearOfTheCamp(float half)
    {
        var ghosts = new Ghosts();
        for (int crosser = 0; crosser < 28; crosser++)
        {
            if (crosser % 2 == 0)
                ghosts.enter(SOMEBODY, (crosser / 2 % 4 - 1.5F) * half * 0.6F, -0.2F);
            else
                ghosts.arrive(SOMEBODY, half);
            for (int tick = 0; tick < 240; tick++)
            {
                ghosts.tick();
                for (var ghost : ghosts.all)
                    for (var brazier : FarLanding.BRAZIERS)
                        assertThat(Math.hypot(ghost.x - brazier[0], ghost.z - brazier[1])).as("%d at %.1f %.1f", ghost.number, ghost.x, ghost.z).isGreaterThan(0.8);
            }
        }
    }
}
