package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.DEPLOY;
import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.FALL;
import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.FOLD;
import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.RADIUS;
import static org.assertj.core.api.Assertions.assertThat;

class PylonRiseTest
{
    @Test
    void itDeploysInTenSecondsOfMetDraw()
    {
        var rise = new PylonRise();
        for (int tick = 1; tick < DEPLOY; tick++)
            assertThat(rise.tick(true)).isEqualTo(PylonRise.Stage.DEPLOYING);
        assertThat(rise.tick(true)).isEqualTo(PylonRise.Stage.UP);
        assertThat(rise.radius()).isEqualTo(RADIUS);
        assertThat(DEPLOY).isEqualTo(200);
    }

    @Test
    void withoutPowerItNeverDeploysNorHoldsAField()
    {
        var rise = new PylonRise();
        for (int tick = 0; tick < DEPLOY * 2; tick++)
            rise.tick(false);
        assertThat(rise.stage()).isEqualTo(PylonRise.Stage.DEPLOYING);
        assertThat(rise.radius()).isZero();
        assertThat(rise.draws()).isTrue();
    }

    @Test
    void aStandingFieldFallsWithinASecondOfItsDrawGoingUnmetAndComesBack()
    {
        var rise = new PylonRise(DEPLOY, FALL, false);
        for (int tick = 0; tick < FALL; tick++)
            rise.tick(false);
        assertThat(rise.radius()).isZero();
        assertThat(rise.stage()).isEqualTo(PylonRise.Stage.UP);
        for (int tick = 0; tick < FALL; tick++)
            rise.tick(true);
        assertThat(rise.radius()).isEqualTo(RADIUS);
    }

    @Test
    void foldingTakesAsLongAsDeployingWhateverItsPowerAndItsFieldFadesWithIt()
    {
        var rise = new PylonRise(DEPLOY, FALL, false);
        rise.toggleFold();
        double last = rise.radius();
        for (int tick = 1; tick < FOLD; tick++)
        {
            assertThat(rise.tick(true)).isEqualTo(PylonRise.Stage.FOLDING);
            assertThat(rise.radius()).isLessThan(last);
            last = rise.radius();
        }
        assertThat(rise.tick(true)).isEqualTo(PylonRise.Stage.FOLDED);
        assertThat(rise.radius()).isZero();
        assertThat(rise.draws()).isFalse();

        var unfed = new PylonRise(DEPLOY, FALL, false);
        unfed.toggleFold();
        for (int tick = 1; tick < FOLD; tick++)
            unfed.tick(false);
        assertThat(unfed.tick(false)).isEqualTo(PylonRise.Stage.FOLDED);
    }

    @Test
    void foldingCanBeTakenBackAndItDeploysOnFromWhereTheFoldGotTo()
    {
        var rise = new PylonRise(DEPLOY, FALL, false);
        rise.toggleFold();
        for (int tick = 0; tick < 50; tick++)
            rise.tick(true);
        rise.toggleFold();
        assertThat(rise.stage()).isEqualTo(PylonRise.Stage.DEPLOYING);
        for (int tick = 1; tick < 50; tick++)
            rise.tick(true);
        assertThat(rise.tick(true)).isEqualTo(PylonRise.Stage.UP);
    }

    @Test
    void savedStateOutOfBoundsIsHeldToIt()
    {
        var rise = new PylonRise(DEPLOY * 5, -3, false);
        assertThat(rise.rise()).isEqualTo(DEPLOY);
        assertThat(rise.charge()).isZero();
    }
}
