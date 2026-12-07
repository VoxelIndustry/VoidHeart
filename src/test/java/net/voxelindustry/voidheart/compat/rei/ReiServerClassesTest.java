package net.voxelindustry.voidheart.compat.rei;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A dedicated server builds REI displays with these classes and can't load a client one: when a display read its category's id, every VoidHeart recipe
 * failed to fill there while singleplayer looked fine. REI isn't on the test classpath, so this reads the compiled classes' names instead of loading them.
 */
class ReiServerClassesTest
{
    private static final List<String> CLIENT_NAMES = List.of("RecipeCategory", "me/shedaniel/rei/api/client/", "net/minecraft/client/",
            "net/voxelindustry/voidheart/client/");

    @ParameterizedTest
    @ValueSource(strings = {"VoidHeartREICommonPlugin", "AltarRecipeDisplay", "ShatterForgeRecipeDisplay", "AthanorRecipeDisplay", "ReiAspects"})
    void serverSideClassNamesNoClientClass(String name) throws IOException, URISyntaxException
    {
        var folder = Path.of(Objects.requireNonNull(getClass().getResource(name + ".class")).toURI()).getParent();
        try (var classes = Files.list(folder))
        {
            var compiled = classes.filter(file -> file.getFileName().toString().matches(name + "(\\$.*)?\\.class")).toList();
            assertThat(compiled).isNotEmpty();
            for (var file : compiled)
            {
                var pool = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
                for (var client : CLIENT_NAMES)
                    assertThat(pool).as("%s names %s", file.getFileName(), client).doesNotContain(client);
            }
        }
    }
}
