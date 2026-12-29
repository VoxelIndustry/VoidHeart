package net.voxelindustry.voidheart.client.render;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** A pipeline left out of {@link VoidHeartPipelines} still draws, compiled in the middle of play, so nothing but this would tell. */
class PipelineRegistrationTest
{
    private static final Path SOURCES = Path.of("src/main/java");
    /** Helpers that build a pipeline for their caller count too: called outside the holders, they register it only once it is about to be drawn. */
    private static final Pattern BUILDS         = Pattern.compile("RenderPipeline\\.builder\\(|OitPipelineSet\\.builder\\(|\\blightningOit\\(");
    private static final Pattern PIPELINE_BUILT = Pattern.compile("\\.withLocation\\(");
    private static final Pattern PIPELINE_GIVEN = Pattern.compile("VoidHeartPipelines\\.register\\(");
    private static final Pattern OIT_BUILT      = Pattern.compile("\\bOitPipelineSet\\b[^;]*\\.build\\(\\)");

    @Test
    void everyPipelineIsRegisteredByAHolderLoadedAtStart() throws IOException
    {
        var holders = Files.readString(SOURCES.resolve("net/voxelindustry/voidheart/client/render/VoidHeartPipelines.java"));
        var wrong = new ArrayList<String>();
        int found = 0;
        try (var files = Files.walk(SOURCES))
        {
            for (var file : files.filter(path -> path.toString().endsWith(".java")).toList())
            {
                var source = Files.readString(file);
                if (!BUILDS.matcher(source).find())
                    continue;
                found++;
                var name = file.getFileName().toString().replace(".java", "");
                if (!Pattern.compile("\\b" + name + "\\.class").matcher(holders).find())
                    wrong.add(name + " is not among the holders");
                if (count(PIPELINE_BUILT, source) != count(PIPELINE_GIVEN, source))
                    wrong.add(name + " builds a pipeline it doesn't register");
                for (var statement : source.split(";"))
                    if (OIT_BUILT.matcher(statement).find() && !statement.contains("VoidHeartPipelines.registerOit("))
                        wrong.add(name + " builds OIT pipelines it doesn't register: " + statement.strip());
            }
        }
        assertFalse(found == 0, "no pipeline found under " + SOURCES.toAbsolutePath());
        assertEquals(List.of(), wrong);
    }

    private static long count(Pattern pattern, String source)
    {
        return pattern.matcher(source).results().count();
    }
}
