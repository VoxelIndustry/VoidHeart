package net.voxelindustry.voidheart.common.content.glassed;

import net.voxelindustry.voidheart.common.content.glassed.SandcladShell.Source;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SandcladShellTest
{
    @Test
    void everyBlowShedsAPlate_untilItIsBare()
    {
        var shell = new SandcladShell();
        for (int blow = 1; blow < SandcladShell.PLATES; blow++)
        {
            assertThat(shell.struck()).isEqualTo(1);
            assertThat(shell.isBare()).as("bare after %d blows", blow).isFalse();
        }
        assertThat(shell.struck()).isEqualTo(1);
        assertThat(shell.isBare()).isTrue();
        assertThat(shell.plates()).isZero();
        assertThat(shell.struck()).as("nothing left to shed").isZero();
    }

    @Test
    void bare_takesDoubleDamage_andLeavesGlassAlone()
    {
        var shell = new SandcladShell();
        assertThat(shell.damageFactor()).isEqualTo(1);
        assertThat(shell.breaksGlass()).isTrue();
        var bare = new SandcladShell(0, true);
        assertThat(bare.damageFactor()).isEqualTo(2);
        assertThat(bare.breaksGlass()).isFalse();
    }

    @Test
    void staysBare_untilTheWholeCoatIsBack()
    {
        var shell = new SandcladShell(0, true);
        int ticks = 0;
        while (shell.plates() < SandcladShell.PLATES - 1)
        {
            shell.gather(Source.DUNE);
            ticks++;
        }
        assertThat(shell.isBare()).as("bare with one plate missing").isTrue();
        while (shell.isBare())
        {
            shell.gather(Source.DUNE);
            ticks++;
        }
        assertThat(ticks).isEqualTo(SandcladShell.PLATES * SandcladShell.DUNE_TICKS);
        assertThat(shell.plates()).isEqualTo(SandcladShell.PLATES);
    }

    @Test
    void sandfalls_cladFasterThanSinkingSand_fasterThanDunes()
    {
        assertThat(ticksToClad(Source.SANDFALL)).isLessThan(ticksToClad(Source.SINKING));
        assertThat(ticksToClad(Source.SINKING)).isLessThan(ticksToClad(Source.DUNE));
    }

    private static int ticksToClad(Source source)
    {
        var shell = new SandcladShell(0, true);
        int ticks = 0;
        while (shell.isBare())
        {
            shell.gather(source);
            ticks++;
        }
        return ticks;
    }

    @Test
    void leavingTheSand_losesWhatHadNotSettled()
    {
        var shell = new SandcladShell(0, true);
        for (int tick = 0; tick < SandcladShell.DUNE_TICKS - 1; tick++)
            shell.gather(Source.DUNE);
        shell.gather(Source.NONE);
        assertThat(shell.gather(Source.DUNE)).isFalse();
        assertThat(shell.plates()).isZero();
    }

    @Test
    void aBlowWhileGathering_knocksOffAPlateBeforeItSettles()
    {
        var shell = new SandcladShell(3, true);
        for (int tick = 0; tick < SandcladShell.DUNE_TICKS - 1; tick++)
            shell.gather(Source.DUNE);
        assertThat(shell.struck()).as("a plate gathered back knocked off").isEqualTo(1);
        assertThat(shell.plates()).isEqualTo(2);
        assertThat(shell.isBare()).isTrue();
        assertThat(shell.gather(Source.DUNE)).as("the half-settled plate was lost").isFalse();
    }

    @Test
    void set_neverLeavesAWholeCoatBare_norAnEmptyOneClad()
    {
        assertThat(new SandcladShell(SandcladShell.PLATES, true).isBare()).isFalse();
        assertThat(new SandcladShell(0, false).isBare()).isTrue();
        assertThat(new SandcladShell(4, true).isBare()).isTrue();
        assertThat(new SandcladShell(4, false).isBare()).isFalse();
    }

    @Test
    void heavyLanding_shedsPlates_onlyClad()
    {
        var shell = new SandcladShell();
        assertThat(shell.landed(0.5)).isZero();
        assertThat(shell.landed(1)).isEqualTo(SandcladShell.LANDING_SHED);
        assertThat(shell.plates()).isEqualTo(SandcladShell.PLATES - SandcladShell.LANDING_SHED);
        assertThat(new SandcladShell(0, true).landed(5)).isZero();
    }

    @Test
    void lunge_reachesFromAFewBlocks_atASpeedThatCarriesIt()
    {
        assertThat(SandcladShell.canLunge(2)).isFalse();
        assertThat(SandcladShell.canLunge(5)).isTrue();
        assertThat(SandcladShell.canLunge(9)).isFalse();
        assertThat(SandcladShell.lungeSpeed(4)).isLessThan(SandcladShell.lungeSpeed(6));
        assertThat(SandcladShell.lungeSpeed(30)).isEqualTo(SandcladShell.LUNGE_MAX_SPEED);
    }

    @Test
    void sweep_catchesWhatIsBeforeIt_notBehind()
    {
        // Yaw 0 faces south, +z
        assertThat(SandcladShell.inSweep(0, 2.5, 0)).isTrue();
        assertThat(SandcladShell.inSweep(1.5, 1.5, 0)).isTrue();
        assertThat(SandcladShell.inSweep(0, -2, 0)).isFalse();
        assertThat(SandcladShell.inSweep(2.5, 0, 0)).as("beside it, outside the arc").isFalse();
        assertThat(SandcladShell.inSweep(0, 4, 0)).as("past its reach").isFalse();
    }
}
