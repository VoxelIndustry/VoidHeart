package net.voxelindustry.voidheart.common.content.conquest.lens;

import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarLoads;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.LongStream;

/** What wars cost a server: a second of one, its saving and its telling. Run with {@code CONQUEST_SWEEP=true}, the report goes to build/conquest-preview/load.txt. */
@EnabledIfEnvironmentVariable(named = "CONQUEST_SWEEP", matches = "true")
class WarLoadSweep
{
    private static final int WARS = 12;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void sweep() throws IOException
    {
        var report = new StringBuilder();
        for (var size : WorldSize.values())
        {
            for (int warming = 0; warming < 4; warming++)
                WarLoads.wage(size, warming, war -> {});
            var steps = LongStream.empty();
            var told = new Telling();
            for (int seed = 0; seed < WARS; seed++)
                steps = LongStream.concat(steps, Arrays.stream(WarLoads.wage(size, 100 + seed, told::tell)));
            var sorted = steps.sorted().toArray();
            DoubleUnaryOperator at = share -> sorted[(int) ((sorted.length - 1) * share)] / 1e6;
            report.append(String.format("%-8s a second: mean %.3f ms, half %.3f, 99%% %.3f, 99.9%% %.3f, worst %.3f; saved %d bytes in %.2f ms; told %d bytes in %.3f ms%n", size,
                    Arrays.stream(sorted).average().orElse(0) / 1e6, at.applyAsDouble(0.5), at.applyAsDouble(0.99), at.applyAsDouble(0.999), at.applyAsDouble(1),
                    told.saved, told.saving / 1e6 / told.times, told.sent, told.sending / 1e6 / told.times));
        }
        var file = Path.of("build/conquest-preview/load.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
        System.out.print(report);
    }

    private static final class Telling
    {
        private int  times;
        private int  saved;
        private int  sent;
        private long saving;
        private long sending;

        private void tell(War war)
        {
            times++;
            long from = System.nanoTime();
            var tag = (CompoundTag) War.CODEC.encodeStart(NbtOps.INSTANCE, war).getOrThrow();
            saving += System.nanoTime() - from;
            saved = Math.max(saved, written(tag));
            from = System.nanoTime();
            var buffer = Unpooled.buffer();
            WarPayloads.Shown.CODEC.encode(buffer, new WarPayloads.Shown(BlockPos.ZERO, 1, 1, Optional.of(WarSight.of(war)), List.of(), Optional.empty()));
            sending += System.nanoTime() - from;
            sent = Math.max(sent, buffer.readableBytes());
        }
    }

    private static int written(CompoundTag tag)
    {
        var bytes = new ByteArrayOutputStream();
        try
        {
            NbtIo.writeCompressed(tag, bytes);
        }
        catch (IOException broken)
        {
            throw new UncheckedIOException(broken);
        }
        return bytes.size();
    }
}
