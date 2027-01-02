package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.Losses;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Seek;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MusterRulesTest
{
    private static AbominationDesign design(long seed, AbominationPart... parts)
    {
        return new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(parts), Set.of(), Calling.SOLDIER, seed);
    }

    private static final AbominationDesign ONE = design(1, AbominationPart.CLAWS, AbominationPart.HORNS), OTHER = design(2), THIRD = design(3);

    @Test
    void anEmptySkullLeadsTheFewestAndAFullOneTheMost()
    {
        assertThat(MusterBalance.experience(MusterBalance.LEAST)).isZero();
        assertThat(MusterBalance.experience(MusterBalance.MOST)).isEqualTo(ExperienceSkullTile.MAX_EXPERIENCE);
        for (int size = MusterBalance.LEAST; size < MusterBalance.MOST; size++)
            assertThat(MusterBalance.experience(size)).isLessThan(MusterBalance.experience(size + 1));
        int offering = 0;
        for (int piece = 0; piece < MusterBalance.PIECES; piece++)
            offering += MusterBalance.offering(piece);
        assertThat(offering).isEqualTo(MusterBalance.OFFERING);
        assertThat(MusterBalance.pieces(4, 8)).isEqualTo(4);
        assertThat(MusterBalance.pieces(11, 12)).isLessThan(MusterBalance.PIECES);
        assertThat(MusterBalance.pieces(12, 12)).isEqualTo(MusterBalance.PIECES);
    }

    @Test
    void aRollNeverHoldsMoreThanASquad()
    {
        var roll = Roll.NONE.with(ONE, 5, MusterBalance.MOST).with(OTHER, 4, MusterBalance.MOST).with(ONE, 1, MusterBalance.MOST).with(THIRD, 9, MusterBalance.MOST);
        assertThat(roll.total()).isEqualTo(MusterBalance.MOST);
        assertThat(roll.count(ONE)).isEqualTo(6);
        assertThat(roll.count(THIRD)).isEqualTo(2);
        assertThat(roll.at(5)).isEqualTo(ONE);
        assertThat(roll.at(6)).isEqualTo(OTHER);
        assertThat(roll.at(12)).isNull();
        assertThat(roll.with(OTHER, -9, MusterBalance.MOST).entries()).hasSize(2);
        assertThat(roll.with(design(4), 1, MusterBalance.MOST)).as("a fourth score has no place").isEqualTo(roll);
    }

    @Test
    void aBetteredPerchLeadsSixteen()
    {
        var roll = Roll.NONE.with(ONE, 12, MusterBalance.GREATER).with(OTHER, 9, MusterBalance.GREATER);
        assertThat(roll.total()).isEqualTo(MusterBalance.GREATER).isEqualTo(16);
        assertThat(roll.count(OTHER)).isEqualTo(4);
        assertThat(roll.with(ONE, 1, MusterBalance.MOST)).as("once its daylight is gone it grows no more").isEqualTo(roll);
    }

    @Test
    void theOrderItsPartsWereSewnInTellsNothingOfABody()
    {
        assertThat(Roll.same(ONE, design(1, AbominationPart.HORNS, AbominationPart.CLAWS))).isTrue();
        assertThat(Roll.same(ONE, design(1, AbominationPart.CLAWS))).isFalse();
        assertThat(Roll.same(ONE, design(9, AbominationPart.CLAWS, AbominationPart.HORNS))).isFalse();
    }

    @Test
    void aDrumMakesWhatIsLackedFirstThenOneSquadAheadAndNoMore()
    {
        var next = List.of(ONE, OTHER, OTHER);
        var demand = new Demand(List.of(OTHER), next);
        assertThat(demand.pick(Arrays.asList(ONE, OTHER, null), List.of(), 0)).isEqualTo(1);
        assertThat(demand.pick(Arrays.asList(ONE, OTHER, null), List.of(OTHER), 0)).isEqualTo(0);
        assertThat(demand.pick(Arrays.asList(ONE, OTHER, null), List.of(OTHER, ONE), 0)).isEqualTo(1);
        assertThat(demand.pick(Arrays.asList(ONE, OTHER, null), List.of(OTHER, ONE, OTHER, OTHER), 0)).isEqualTo(-1);
        assertThat(demand.pick(Collections.nCopies(3, null), List.of(), 0)).isEqualTo(-1);
        assertThat(demand.pick(Arrays.asList(THIRD, null, null), List.of(), 0)).as("nobody asks for it").isEqualTo(-1);
    }

    @Test
    void itLeavesInOrder()
    {
        assertThat(Departure.bared(0)).isZero();
        assertThat(Departure.bared(Departure.HOOD)).isEqualTo(1);
        assertThat(Departure.lit(Departure.HOOD - 1)).isFalse();
        assertThat(Departure.risen(Departure.HOOD)).isZero();
        assertThat(Departure.risen(Departure.MARCH)).isEqualTo(1);
        assertThat(new int[] { Departure.HOOD, Departure.EYES, Departure.RISEN, Departure.STAMP, Departure.PRESENT, Departure.ORDER, Departure.TURN, Departure.MARCH }).isSorted();
        for (int age = 0; age < Departure.MARCH; age++)
            assertThat(Departure.presents(age) && Departure.turned(age)).isFalse();
    }

    @Test
    void itsCardsSayWhatItWasTold()
    {
        var roll = Roll.NONE.with(ONE, 8, MusterBalance.MOST);
        var cards = new HashSet<Long>();
        for (var role : Role.values())
            for (var seek : Seek.values())
                for (var losses : Losses.values())
                {
                    cards.add(PunchCard.punch(new Doctrine(role, seek, losses, null), roll, 1));
                    for (var backs : Role.values())
                        cards.add(PunchCard.punch(new Doctrine(role, seek, losses, backs), roll, 1));
                }
        assertThat(cards).hasSize(Role.values().length * Seek.values().length * Losses.values().length * (Role.values().length + 1));
        var plain = new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null);
        long first = PunchCard.punch(plain, roll, 1), second = PunchCard.punch(plain, roll, 2);
        assertThat(first).isNotEqualTo(second);
        assertThat(first & 0xFFFFFFFFL).isEqualTo(second & 0xFFFFFFFFL);
        for (int row = 0; row < 4; row++)
        {
            int at = row;
            assertThat(java.util.stream.IntStream.range(0, PunchCard.ACROSS).anyMatch(across -> PunchCard.hole(first, at, across))).isTrue();
        }
    }
}
