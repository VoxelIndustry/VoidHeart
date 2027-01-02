package net.voxelindustry.voidheart.common.content.body;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ExtendedBodyTest
{
    @Test
    void handsAreLetGoFromTheMomentTheyComeOff()
    {
        assertThat(BodyAct.offeredBy(ExtendedBody.PLAIN)).isEmpty();
        var body = ExtendedBody.PLAIN.with(BodyExtension.FAR_HAND);
        assertThat(body.bears(BodyExtension.FAR_HAND)).isTrue();
        assertThat(BodyAct.offeredBy(body)).contains(BodyAct.FAR_HAND);
        assertThat(body.reaching()).isTrue();
        assertThat(body.reaching(false).reaching()).isFalse();
    }

    @Test
    void isSavedWhole()
    {
        for (var extension : BodyExtension.values())
        {
            var body = ExtendedBody.PLAIN.with(extension).reaching(false);
            var saved = ExtendedBody.CODEC.encodeStart(JsonOps.INSTANCE, body).getOrThrow();
            assertThat(ExtendedBody.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()).isEqualTo(body);
        }
    }

    @Test
    void offersWhatItsOrganDoes()
    {
        var body = ExtendedBody.PLAIN.with(BodyExtension.UNFINISHED_FLESH);
        assertThat(BodyAct.offeredBy(body)).isEmpty();
        assertThat(BodyAct.offeredBy(body.growing(Optional.of(Organ.HORNS)))).containsExactly(BodyAct.CHARGE);
        assertThat(BodyAct.offeredBy(body.growing(Optional.of(Organ.GLAND)))).containsExactly(BodyAct.SPIT);
        assertThat(BodyAct.offeredBy(body.growing(Optional.of(Organ.FINS)))).isEmpty();
        for (var organ : Organ.values())
        {
            var grown = body.growing(Optional.of(organ)).with(BodyExtension.FAR_HAND);
            var saved = ExtendedBody.CODEC.encodeStart(JsonOps.INSTANCE, grown).getOrThrow();
            assertThat(ExtendedBody.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()).isEqualTo(grown);
        }
    }
}
