package net.voxelindustry.voidheart.common.content.star;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StarsTest
{
    private static final UUID OWNER = new UUID(1, 2);
    private static final UUID OTHER = new UUID(3, 4);

    @Test
    void aPlayerHasOneStar()
    {
        var stars = new Stars();
        assertThat(stars.of(OWNER)).isNull();
        assertThat(stars.of(null)).isNull();
        assertThat(stars.seed(OWNER)).isTrue();
        assertThat(stars.seed(OWNER)).isFalse();
        assertThat(stars.seed(OTHER)).isTrue();
        assertThat(stars.of(OWNER)).isNotNull().isNotSameAs(stars.of(OTHER));
        assertThat(stars.forget(OWNER)).isTrue();
        assertThat(stars.forget(OWNER)).isFalse();
        assertThat(stars.of(OWNER)).isNull();
    }

    @Test
    void everyStarIsKeptAsItWas()
    {
        var stars = new Stars();
        stars.seed(OWNER);
        stars.seed(OTHER);
        stars.of(OWNER).kindleTo(0.25, 0);
        stars.of(OTHER).kindleTo(1, 100);
        stars.of(OTHER).setTrait(StarTrait.VOICE, -0.7);

        var saved = Stars.CODEC.encodeStart(JsonOps.INSTANCE, stars).getOrThrow();
        var read = Stars.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertThat(read.of(OWNER).lit()).isFalse();
        assertThat(read.of(OWNER).kindled()).isEqualTo(0.25);
        assertThat(read.of(OTHER).lit()).isTrue();
        assertThat(read.of(OTHER).way(StarTrait.VOICE)).isEqualTo(-1);
        assertThat(read.openedTo(OWNER)).isNull();
    }

    @Test
    void oneLanceTendsASeedUntilItLetsGo()
    {
        var stars = new Stars();
        var first = "first";
        var second = "second";
        assertThat(stars.claim(OWNER, first, true, 100)).isTrue();
        assertThat(stars.claim(OWNER, second, true, 101)).isFalse();
        assertThat(stars.claim(OTHER, second, true, 101)).isTrue();
        assertThat(stars.claim(OWNER, first, true, 110)).isTrue();
        assertThat(stars.claim(OWNER, second, true, 129)).isFalse();
        assertThat(stars.claim(OWNER, second, true, 130)).isTrue();
        assertThat(stars.claim(OWNER, first, true, 131)).isFalse();
    }

    @Test
    void aLanceWithNoNurseryNeverKeepsASeedFromOneThatHasOne()
    {
        var stars = new Stars();
        var spare = "spare";
        var hung = "hung";
        assertThat(stars.claim(OWNER, spare, false, 100)).isFalse();
        assertThat(stars.claim(OWNER, hung, true, 101)).isTrue();
        assertThat(stars.claim(OWNER, spare, false, 500)).isFalse();
        // Its nursery broken, a lance goes on letting its seed falter until another takes it up
        assertThat(stars.claim(OWNER, hung, false, 600)).isTrue();
        assertThat(stars.claim(OWNER, spare, true, 601)).isTrue();
        assertThat(stars.claim(OWNER, hung, false, 602)).isFalse();
    }
}
