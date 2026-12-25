package net.voxelindustry.voidheart.common.content.rune.face;

import com.google.gson.JsonParser;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RuneWaitTest
{
    @Test
    void everyReasonAndTriggerIsTold() throws IOException
    {
        var texts = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        var wanted = new ArrayList<String>();
        for (var wait : RuneWait.values())
            wanted.add(wait.key());
        for (var trigger : List.of(Glyph.TREAD, Glyph.APPROACH, Glyph.GAZE, Glyph.HARM, Glyph.SIGNAL, Glyph.TIDE, Glyph.REST, Glyph.CHANGE, Glyph.TILTH, Glyph.ANSWER,
                Glyph.CONCORD, Glyph.CAST))
            for (boolean onWorld : new boolean[] {true, false})
                for (boolean gives : new boolean[] {true, false})
                    wanted.add(RuneWait.trigger(trigger, onWorld, gives));
        assertThat(wanted).allSatisfy(key -> assertThat(texts.has(key)).as(key).isTrue());
    }

    @Test
    void aRuneActingOnCreaturesSaysWhoseSideItAnswers()
    {
        assertThat(RuneWait.trigger(Glyph.TREAD, false, false)).endsWith("tread.foe");
        assertThat(RuneWait.trigger(Glyph.TREAD, false, true)).endsWith("tread.friend");
        assertThat(RuneWait.trigger(Glyph.TREAD, true, false)).endsWith("tread");
        assertThat(RuneWait.trigger(Glyph.SIGNAL, false, false)).endsWith("signal");
    }

    /** An empty reach or container is only idleness until the rune tried, while a full store holds it back whatever wakes it. */
    @Test
    void onlyWhatHoldsTheRuneBackIsToldBeforeItTried()
    {
        assertThat(RuneWait.values()).filteredOn(RuneWait::standing).containsExactly(RuneWait.FULL, RuneWait.REFUSED, RuneWait.BLOCKED);
    }
}
