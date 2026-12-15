package net.voxelindustry.voidheart.common.content.rune;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Glyphs are registered ids now, the mod's own standing behind {@link BuiltInGlyph}: saves written while they were an enum must read back the same.
 */
class GlyphTest
{
    @Test
    void theModsOwnKeepTheirOrderAndNames()
    {
        var builtIn = BuiltInGlyph.values();
        var glyphs = Arrays.stream(Glyph.values()).filter(Glyph::isBuiltIn).toList();
        assertThat(glyphs).hasSize(builtIn.length);
        for (int i = 0; i < builtIn.length; i++)
        {
            var glyph = glyphs.get(i);
            assertThat(glyph.kind()).isSameAs(builtIn[i]);
            assertThat(glyph.index()).isEqualTo(i);
            assertThat(glyph.name()).isEqualTo(builtIn[i].name());
            assertThat(glyph.id()).isEqualTo(Identifier.fromNamespaceAndPath("voidheart", builtIn[i].name().toLowerCase(Locale.ROOT)));
            assertThat(glyph.role()).isEqualTo(builtIn[i].role());
            assertThat(Glyph.of(builtIn[i])).isSameAs(glyph);
        }
    }

    @Test
    void savesWrittenByTheEnumReadBack()
    {
        // As the enum's codec wrote them: the bare lower-case name
        for (var kind : BuiltInGlyph.values())
        {
            var saved = StringTag.valueOf(kind.name().toLowerCase(Locale.ROOT));
            var glyph = Glyph.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            assertThat(glyph).isSameAs(Glyph.of(kind));
            assertThat(Glyph.CODEC.encodeStart(NbtOps.INSTANCE, glyph).getOrThrow()).isEqualTo(saved);
        }
        assertThat(Glyph.CODEC.parse(NbtOps.INSTANCE, StringTag.valueOf("voidheart:hunger")).getOrThrow()).isSameAs(Glyph.HUNGER);
        assertThat(Glyph.CODEC.parse(NbtOps.INSTANCE, StringTag.valueOf("someaddon:hunger")).isError()).isTrue();
        assertThat(Glyph.CODEC.parse(NbtOps.INSTANCE, StringTag.valueOf("nothing")).isError()).isTrue();
    }

    @Test
    void aRuneSavedBeforeReadsBackWhole()
    {
        var placements = new ListTag();
        placements.add(placement("fiery", 0, 0));
        placements.add(placement("bolt", 2, 0));
        placements.add(placement("cast", 0, 2));
        placements.add(placement("teeth", 2, 2));
        var saved = new CompoundTag();
        saved.putString("slate", "supreme");
        saved.put("glyphs", placements);

        var rune = Rune.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertThat(rune.placements().stream().map(Rune.Placement::glyph)).containsExactly(Glyph.FIERY, Glyph.BOLT, Glyph.CAST, Glyph.TEETH);
        var written = (CompoundTag) Rune.CODEC.encodeStart(NbtOps.INSTANCE, rune).getOrThrow();
        assertThat(written.getListOrEmpty("glyphs").getCompoundOrEmpty(3).getStringOr("glyph", "")).isEqualTo("teeth");
    }

    @Test
    void researchDataStillNamesGlyphsBare()
    {
        var json = JsonParser.parseString("[\"hunger\", \"voidheart:gullet\"]");
        assertThat(Glyph.CODEC.listOf().parse(JsonOps.INSTANCE, json).getOrThrow()).containsExactly(Glyph.HUNGER, Glyph.GULLET);
    }

    @Test
    void theProfaneTableIsDeclared()
    {
        assertThat(Glyph.HUNGER.counterpart()).isSameAs(Glyph.SUFFERING);
        assertThat(Glyph.GULLET.counterpart()).isSameAs(Glyph.BURST);
        assertThat(Glyph.GLUT.counterpart()).isSameAs(Glyph.KILL);
        assertThat(Glyph.TEETH.counterpart()).isSameAs(Glyph.SEARING);
        assertThat(Glyph.FOULED.counterpart()).isNull();
        assertThat(Arrays.stream(Glyph.values()).filter(Glyph::profane)).containsExactlyInAnyOrder(Glyph.HUNGER, Glyph.GULLET, Glyph.GLUT, Glyph.TEETH,
                Glyph.FOULED);
    }

    @Test
    void outsideTheGameARawIdIsTheIndex()
    {
        for (var glyph : Glyph.values())
        {
            assertThat(Glyphs.rawId(glyph)).isEqualTo(glyph.index());
            assertThat(Glyphs.byRawId(glyph.index())).isSameAs(glyph);
        }
        assertThat(Glyph.values().length).isLessThanOrEqualTo(Glyphs.MOST);
    }

    @Test
    void anIdIsTakenOnce()
    {
        assertThatThrownBy(() -> Glyph.create(Glyph.FIERY.id(), GlyphRole.ELEMENT, null, ComponentShape.of("#"), null, false, 0, null, net.voxelindustry.voidheart.common.content.rune.behaviour.TriggerBehaviour.NONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Glyph.values()).containsExactlyElementsOf(List.of(Glyph.values()));
    }

    private static CompoundTag placement(String glyph, int x, int y)
    {
        var tag = new CompoundTag();
        tag.putString("glyph", glyph);
        tag.putInt("x", x);
        tag.putInt("y", y);
        return tag;
    }
}
