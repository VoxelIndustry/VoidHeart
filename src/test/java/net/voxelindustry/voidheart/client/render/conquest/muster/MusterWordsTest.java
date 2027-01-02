package net.voxelindustry.voidheart.client.render.conquest.muster;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterTelling;
import net.voxelindustry.voidheart.common.content.conquest.muster.Wait;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.Losses;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Seek;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class MusterWordsTest
{
    private static JsonObject words() throws IOException
    {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
    }

    @Test
    void everythingAPerchOrASkullMaySayHasWords() throws IOException
    {
        var words = words();
        for (var wait : Wait.values())
            assertThat(words.has("voidheart.muster.wait." + wait.key())).as(wait.key()).isTrue();
        assertThat(words.has("voidheart.muster.wait.leaving")).isTrue();
    }

    @Test
    void everythingADoctrineMaySayHasWordsAndALine() throws IOException
    {
        var words = words();
        Stream.of(Role.values(), Seek.values(), Losses.values()).flatMap(Arrays::stream).map(one -> MusterTelling.key((Enum<?>) one)).forEach(key ->
        {
            assertThat(words.has(key)).as(key).isTrue();
            assertThat(words.has(key + ".desc")).as(key + ".desc").isTrue();
        });
        for (var role : Role.values())
            assertThat(words.has("voidheart.muster.backs." + Doctrine.name(role))).as(role.name()).isTrue();
    }
}
