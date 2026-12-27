package net.voxelindustry.voidheart.common.content.scorpion;

import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ScorpionBookTest
{
    private static final UUID OWNER = new UUID(1, 1), MATE = new UUID(1, 2), BODY = new UUID(2, 1), OTHER = new UUID(2, 2);

    private final ScorpionBook book = new ScorpionBook(List.of());

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static GlobalPos dock(int x)
    {
        return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld")), new BlockPos(x, 64, 0));
    }

    @Test
    void onlyItsLatestBodyIsIt()
    {
        book.embody(OWNER, BODY);
        assertThat(book.isCurrent(OWNER, BODY)).isTrue();
        book.embody(OWNER, OTHER);
        assertThat(book.isCurrent(OWNER, BODY)).isFalse();
        assertThat(book.isCurrent(OWNER, OTHER)).isTrue();
        assertThat(book.isCurrent(MATE, OTHER)).isFalse();
        assertThat(book.all()).hasSize(1);
    }

    @Test
    void itsHomeIsTheLastDockItStoodOnWhateverItsBody()
    {
        book.embody(OWNER, BODY);
        assertThat(book.settle(OWNER, BODY, dock(0))).isTrue();
        assertThat(book.settle(OWNER, BODY, dock(0))).as("already home").isFalse();
        assertThat(book.settle(OWNER, BODY, dock(9))).isTrue();
        book.embody(OWNER, OTHER);
        assertThat(book.of(OWNER).dock()).contains(dock(9));
        assertThat(book.settle(OWNER, BODY, dock(0))).as("a body it left").isFalse();
    }

    @Test
    void lostItWaitsForItsDock()
    {
        book.embody(OWNER, BODY);
        book.settle(OWNER, BODY, dock(0));
        assertThat(book.lose(OWNER, OTHER)).as("a body it left").isFalse();
        assertThat(book.lose(OWNER, BODY)).isTrue();
        assertThat(book.lose(OWNER, BODY)).as("lost already").isFalse();
        assertThat(book.isCurrent(OWNER, BODY)).isFalse();
        assertThat(book.awaited(dock(9))).isEmpty();
        assertThat(book.awaited(dock(0))).extracting(ScorpionBook.Kept::owner).containsExactly(OWNER);
        assertThat(book.docked(OWNER, dock(9))).as("its own still stands").isFalse();
        book.embody(OWNER, OTHER);
        assertThat(book.awaited(dock(0))).isEmpty();
    }

    @Test
    void lostWithNoDockItWaitsForTheNextItsOwnerSetsDown()
    {
        book.embody(OWNER, BODY);
        book.settle(OWNER, BODY, dock(0));
        book.lose(OWNER, BODY);
        assertThat(book.undocked(dock(9))).isFalse();
        assertThat(book.undocked(dock(0))).isTrue();
        assertThat(book.awaited(dock(0))).isEmpty();
        assertThat(book.docked(MATE, dock(9))).isFalse();
        assertThat(book.docked(OWNER, dock(9))).isTrue();
        assertThat(book.awaited(dock(9))).hasSize(1);
    }

    @Test
    void aDockSetDownMeansNothingToOneThatStands()
    {
        book.embody(OWNER, BODY);
        assertThat(book.docked(OWNER, dock(0))).isFalse();
        assertThat(book.of(OWNER).dock()).isEmpty();
    }

    @Test
    void aDockCallsWhatLivesThereAndOnesOwnWithNoHome()
    {
        assertThat(book.called(dock(0), OWNER, MATE::equals)).isNull();
        book.embody(OWNER, BODY);
        assertThat(book.called(dock(0), OWNER, MATE::equals).owner()).isEqualTo(OWNER);
        assertThat(book.called(dock(0), MATE, OWNER::equals)).as("a mate's with no home").isNull();
        book.settle(OWNER, BODY, dock(9));
        assertThat(book.called(dock(0), OWNER, MATE::equals)).as("it lives elsewhere").isNull();
        assertThat(book.called(dock(9), MATE, OWNER::equals).owner()).isEqualTo(OWNER);
        assertThat(book.called(dock(9), MATE, who -> false)).as("a stranger's").isNull();
        book.embody(MATE, OTHER);
        assertThat(book.called(dock(9), MATE, OWNER::equals).owner()).as("one's own first").isEqualTo(MATE);
    }

    @Test
    void itIsKeptWholeOnDisk()
    {
        book.embody(OWNER, BODY);
        book.settle(OWNER, BODY, dock(9));
        book.lose(OWNER, BODY);
        book.embody(MATE, OTHER);
        var codec = ScorpionBook.Kept.CODEC.listOf();
        var saved = codec.encodeStart(JsonOps.INSTANCE, book.all()).getOrThrow();
        assertThat(codec.parse(JsonOps.INSTANCE, saved).getOrThrow()).isEqualTo(book.all());
        assertThat(book.forget(OWNER)).isTrue();
        assertThat(book.forget(OWNER)).isFalse();
    }
}
