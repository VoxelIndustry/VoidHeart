package net.voxelindustry.voidheart.client.render.star;

import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.star.KindlingBeam;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShownBeamTest
{
    private static void follow(StarMouthRender.Shown shown, boolean beam, double time)
    {
        shown.follow(null, beam, corner -> EssenceRegistry.EMPTY, corner -> 0, time);
    }

    @Test
    void aBeamCutAsItFormsLetsGoFromAsFarAsItCame()
    {
        var shown = new StarMouthRender.Shown();
        follow(shown, false, 0);
        follow(shown, true, 1);
        follow(shown, true, 6);
        follow(shown, false, 11);
        double later = KindlingBeam.SPUTTERS + 1;
        follow(shown, false, 11 + later);
        assertThat(shown.beam()).isEqualTo(KindlingBeam.cut(later, KindlingBeam.up(10).to(), true));
    }

    @Test
    void aWholeBeamLetsGoWhole()
    {
        var shown = new StarMouthRender.Shown();
        follow(shown, false, 0);
        follow(shown, true, 1);
        for (int time = 6; time <= 1 + KindlingBeam.FORMS + 10; time += 5)
            follow(shown, true, time);
        follow(shown, false, KindlingBeam.FORMS + 14);
        follow(shown, false, KindlingBeam.FORMS + 14 + KindlingBeam.SPUTTERS + 1);
        assertThat(shown.beam().to()).isEqualTo(1);
    }
}
