package net.voxelindustry.voidheart.common.content.covenant;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook.Outcome;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CovenantBookTest
{
    private final UUID ada  = UUID.randomUUID();
    private final UUID ben  = UUID.randomUUID();
    private final UUID cleo = UUID.randomUUID();
    private final UUID dan  = UUID.randomUUID();

    private final CovenantBook book = new CovenantBook();

    @Test
    void aLonePlayerIsAlliedOnlyWithThemselves()
    {
        assertThat(book.of(ada)).isEmpty();
        assertThat(book.allied(ada, ada)).isTrue();
        assertThat(book.allied(ada, ben)).isFalse();
    }

    @Test
    void theFirstAcceptedInvitationFoundsACovenantOwnedByTheInviter()
    {
        assertThat(book.invite(ada, ben)).isEqualTo(Outcome.DONE);
        assertThat(book.of(ada)).as("nothing is founded before the invitation is accepted").isEmpty();

        assertThat(book.accept(ben, ada)).isEqualTo(Outcome.DONE);

        var covenant = book.of(ada).orElseThrow();
        assertThat(covenant.owner()).isEqualTo(ada);
        assertThat(covenant.members()).containsExactly(ada, ben);
        assertThat(book.allied(ada, ben)).isTrue();
        assertThat(book.matesOf(ben)).containsExactly(ada);
        assertThat(book.invitationsTo(ben)).isEmpty();
    }

    @Test
    void aDeclinedOrWithdrawnInvitationLeavesNothingBehind()
    {
        book.invite(ada, ben);
        assertThat(book.decline(ben, ada)).isEqualTo(Outcome.DONE);
        book.invite(ada, cleo);
        assertThat(book.withdraw(ada, cleo)).isEqualTo(Outcome.DONE);

        assertThat(book.of(ada)).isEmpty();
        assertThat(book.covenants()).isEmpty();
        assertThat(book.accept(ben, ada)).isEqualTo(Outcome.NO_INVITATION);
    }

    @Test
    void onlyTheOwnerAndThoseTheyAllowInvite()
    {
        found(ada, ben);
        assertThat(book.invite(ben, cleo)).as("off by default").isEqualTo(Outcome.NOT_ALLOWED);

        assertThat(book.allowInvites(ada, ben, true)).isEqualTo(Outcome.DONE);
        assertThat(book.invite(ben, cleo)).isEqualTo(Outcome.DONE);
        assertThat(book.accept(cleo, ben)).isEqualTo(Outcome.DONE);
        assertThat(book.of(cleo).orElseThrow().owner()).as("joining through a member joins the owner's covenant").isEqualTo(ada);

        assertThat(book.allowInvites(ben, cleo, true)).as("only the owner hands out the right").isEqualTo(Outcome.NOT_ALLOWED);
    }

    @Test
    void takingBackTheRightToInviteVoidsTheInvitationsSent()
    {
        found(ada, ben);
        book.allowInvites(ada, ben, true);
        book.invite(ben, cleo);

        book.allowInvites(ada, ben, false);

        assertThat(book.invitationsTo(cleo)).isEmpty();
        assertThat(book.invite(ben, dan)).isEqualTo(Outcome.NOT_ALLOWED);
    }

    @Test
    void anInvitationFromSomeoneWhoLostTheRightIsVoidWhenAccepted()
    {
        book.invite(ben, cleo);
        // Ben joins Ada's covenant, where he may not invite: the invitation he sent alone no longer stands
        found(ada, ben);

        assertThat(book.accept(cleo, ben)).isEqualTo(Outcome.NOT_ALLOWED);
        assertThat(book.of(cleo)).isEmpty();
    }

    @Test
    void theOwnerEjectsMembersButNotThemselves()
    {
        found(ada, ben, cleo);
        assertThat(book.eject(ben, cleo)).isEqualTo(Outcome.NOT_ALLOWED);
        assertThat(book.eject(ada, ada)).isEqualTo(Outcome.SELF);
        assertThat(book.eject(ada, dan)).isEqualTo(Outcome.NOT_MEMBER);

        assertThat(book.eject(ada, ben)).isEqualTo(Outcome.DONE);

        assertThat(book.of(ben)).isEmpty();
        assertThat(book.allied(ada, ben)).isFalse();
        assertThat(book.allied(ada, cleo)).isTrue();
    }

    @Test
    void aMemberLeavesAndTheCovenantStays()
    {
        found(ada, ben, cleo);
        assertThat(book.leave(ben)).isEqualTo(Outcome.DONE);

        assertThat(book.of(ben)).isEmpty();
        assertThat(book.of(cleo).orElseThrow().members()).containsExactly(ada, cleo);
    }

    @Test
    void theOwnerLeavingDissolvesTheCovenant()
    {
        found(ada, ben, cleo);
        book.invite(ada, dan);

        assertThat(book.leave(ada)).isEqualTo(Outcome.DONE);

        assertThat(book.covenants()).isEmpty();
        assertThat(book.allied(ben, cleo)).isFalse();
        assertThat(book.invitationsTo(dan)).as("its invitations would found a covenant nobody asked for").isEmpty();
        assertThat(book.leave(ben)).isEqualTo(Outcome.NO_COVENANT);
    }

    @Test
    void acceptingAnotherInvitationLeavesTheOldCovenant()
    {
        found(ada, ben);
        found(cleo, dan);
        book.invite(cleo, ben);

        assertThat(book.accept(ben, cleo)).isEqualTo(Outcome.DONE);

        assertThat(book.of(ben).orElseThrow().owner()).isEqualTo(cleo);
        assertThat(book.of(ada).orElseThrow().members()).containsExactly(ada);
    }

    @Test
    void anOwnerJoiningAnotherCovenantDissolvesTheirs()
    {
        found(ada, ben);
        book.invite(cleo, ada);

        book.accept(ada, cleo);

        assertThat(book.of(ben)).isEmpty();
        assertThat(book.allied(ada, cleo)).isTrue();
    }

    @Test
    void noOneInvitesThemselvesOrAMateOrTwice()
    {
        found(ada, ben);
        assertThat(book.invite(ada, ada)).isEqualTo(Outcome.SELF);
        assertThat(book.invite(ada, ben)).isEqualTo(Outcome.ALREADY_MEMBER);
        assertThat(book.invite(ada, cleo)).isEqualTo(Outcome.DONE);
        assertThat(book.invite(ada, cleo)).isEqualTo(Outcome.ALREADY_INVITED);
    }

    @Test
    void theOwnerNamesTheCovenant()
    {
        found(ada, ben);
        assertThat(book.rename(ben, "Mutiny")).isEqualTo(Outcome.NOT_ALLOWED);
        assertThat(book.rename(ada, "  The Hollow Choir  ")).isEqualTo(Outcome.DONE);
        assertThat(book.of(ben).orElseThrow().name()).contains("The Hollow Choir");

        assertThat(book.rename(ada, "x".repeat(CovenantBook.MAX_NAME_LENGTH + 1))).isEqualTo(Outcome.BAD_NAME);
        assertThat(book.rename(ada, "bad\nname")).isEqualTo(Outcome.BAD_NAME);
        assertThat(book.rename(ada, " ")).isEqualTo(Outcome.DONE);
        assertThat(book.of(ada).orElseThrow().name()).isEmpty();
    }

    @Test
    void survivesASaveAndLoad()
    {
        found(ada, ben, cleo);
        book.allowInvites(ada, ben, true);
        book.rename(ada, "Choir");
        book.invite(ben, dan);

        var saved = CovenantBook.CODEC.encodeStart(JsonOps.INSTANCE, book).getOrThrow();
        var loaded = CovenantBook.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();

        var covenant = loaded.of(cleo).orElseThrow();
        assertThat(covenant.owner()).isEqualTo(ada);
        assertThat(covenant.name()).contains("Choir");
        assertThat(covenant.members()).containsExactly(ada, ben, cleo);
        assertThat(covenant.inviters()).containsExactly(ben);
        assertThat(loaded.invitationsTo(dan)).extracting(CovenantBook.Invitation::from).containsExactly(ben);
        assertThat(loaded.accept(dan, ben)).isEqualTo(Outcome.DONE);
    }

    /** Founds a covenant owned by the first player, with the others accepting its invitations. */
    private void found(UUID owner, UUID... members)
    {
        for (var member : members)
        {
            assertThat(book.invite(owner, member)).isEqualTo(Outcome.DONE);
            assertThat(book.accept(member, owner)).isEqualTo(Outcome.DONE);
        }
    }

    @Test
    void onlyTheOwnerLetsAMemberDrawAndANewMemberStartsWithout()
    {
        book.invite(ada, ben);
        book.accept(ben, ada);
        book.invite(ada, cleo);
        book.accept(cleo, ada);
        var covenant = book.of(ada).orElseThrow();
        assertThat(covenant.mayDraw(ada)).as("the owner always draws").isTrue();
        assertThat(covenant.mayDraw(ben)).as("a new member starts without drawing").isFalse();

        assertThat(book.allowDrawing(ben, cleo, true)).as("only the owner hands out the right").isEqualTo(Outcome.NOT_ALLOWED);
        assertThat(book.allowDrawing(ada, ada, true)).isEqualTo(Outcome.SELF);
        assertThat(book.allowDrawing(ada, ben, true)).isEqualTo(Outcome.DONE);
        assertThat(book.of(ada).orElseThrow().mayDraw(ben)).isTrue();
        assertThat(book.allowDrawing(ada, ben, false)).isEqualTo(Outcome.DONE);
        assertThat(book.of(ada).orElseThrow().mayDraw(ben)).isFalse();
    }

    @Test
    void aMemberWhoLeavesAndComesBackNoLongerDraws()
    {
        book.invite(ada, ben);
        book.accept(ben, ada);
        book.allowDrawing(ada, ben, true);
        book.leave(ben);
        book.invite(ada, ben);
        book.accept(ben, ada);

        assertThat(book.of(ada).orElseThrow().mayDraw(ben)).isFalse();
    }

    @Test
    void partingsSince_givenAMemberLeavingAndOneEjected_thenNamesBothAndKeepsTheCovenant()
    {
        found(ada, ben, cleo, dan);
        var before = book.rolls();

        book.leave(ben);
        book.eject(ada, cleo);

        var partings = book.partingsSince(before);
        assertThat(partings).hasSize(1);
        var parting = partings.getFirst();
        assertThat(parting.dissolved()).isFalse();
        assertThat(parting.owner()).isEqualTo(ada);
        assertThat(parting.left()).containsExactlyInAnyOrder(ben, cleo);
    }

    @Test
    void partingsSince_givenTheOwnerLeaving_thenTheCovenantDissolvesWithEveryMember()
    {
        found(ada, ben, cleo);
        var id = book.of(ada).orElseThrow().id();
        var before = book.rolls();

        book.leave(ada);

        assertThat(book.partingsSince(before)).containsExactly(new CovenantBook.Parting(id, ada, java.util.Set.of(ada, ben, cleo), true));
    }

    @Test
    void partingsSince_givenAnOwnerAcceptingAnotherInvitation_thenTheirCovenantDissolves()
    {
        found(ada, ben);
        var id = book.of(ada).orElseThrow().id();
        book.invite(cleo, ada);
        var before = book.rolls();

        book.accept(ada, cleo);

        var partings = book.partingsSince(before);
        assertThat(partings).extracting(CovenantBook.Parting::covenant, CovenantBook.Parting::dissolved)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(id, true));
    }

    @Test
    void partingsSince_givenOnlyNewMembers_thenNamesNoParting()
    {
        found(ada, ben);
        var before = book.rolls();

        found(ada, cleo);
        book.rename(ada, "Lantern Court");

        assertThat(book.partingsSince(before)).isEmpty();
    }
}
