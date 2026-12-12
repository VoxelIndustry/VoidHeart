package net.voxelindustry.voidheart.client.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

import static net.voxelindustry.voidheart.client.abomination.organ.OrganMixer.RATE;
import static net.voxelindustry.voidheart.client.abomination.organ.OrganMixer.SAMPLES_A_TICK;

/** With {@code DUNGEON_PREVIEW=true}, writes each hymn as the organ's pipes would sound it into {@code build/organ-preview}, to be listened to. */
class OrganPipesPreview
{
    private static final Path OUT        = Path.of("build", "organ-preview");
    private static final int  TAIL_TICKS = 60;

    @Test
    void writeHymns() throws IOException
    {
        Assumptions.assumeTrue("true".equals(System.getenv("DUNGEON_PREVIEW")));
        Files.createDirectories(OUT);
        for (var form : FrameForm.values())
            for (var size : FrameSize.values())
                write(form.name().toLowerCase() + "_" + size.name().toLowerCase(), form, AbominationBalance.hymnTicks(size), 3);
        write("flesh_medium_one_rank", FrameForm.FLESH, AbominationBalance.hymnTicks(FrameSize.MEDIUM), 1);
        write("seeded_small", null, AbominationBalance.hymnTicks(FrameSize.SMALL), 1);
    }

    private static void write(String name, @Nullable FrameForm form, int total, int ranks) throws IOException
    {
        var mixer = new OrganMixer(() -> 0);
        var samples = new float[(total + TAIL_TICKS) * SAMPLES_A_TICK];
        var chunk = new float[SAMPLES_A_TICK];
        for (int tick = 0; tick < total + TAIL_TICKS; tick++)
        {
            if (tick < total)
                mixer.strike(tick, ranks, OrganHymn.at(tick, total, 0x5EED, ranks, form));
            if (mixer.render(chunk))
                System.arraycopy(chunk, 0, samples, tick * SAMPLES_A_TICK, SAMPLES_A_TICK);
        }

        var wav = ByteBuffer.allocate(44 + samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes()).putInt(36 + samples.length * 2).put("WAVE".getBytes());
        wav.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16);
        wav.put("data".getBytes()).putInt(samples.length * 2);
        for (float sample : samples)
            wav.putShort((short) Math.round(Math.clamp(sample, -1, 1) * Short.MAX_VALUE));
        Files.write(OUT.resolve(name + ".wav"), wav.array());
    }
}
