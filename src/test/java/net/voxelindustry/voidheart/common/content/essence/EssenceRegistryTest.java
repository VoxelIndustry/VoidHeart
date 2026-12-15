package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.voxelindustry.voidheart.api.essence.EssenceDefinition;
import net.voxelindustry.voidheart.api.essence.EssenceIcon;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The mod's essences keep the colours and icons they had when each screen and render held its own, and an addon's essence registers beside them with what
 * it gives.
 */
class EssenceRegistryTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        if (EssenceRegistry.FIERY == null)
            EssenceRegistry.bootstrap();
    }

    @Test
    void builtIns_keepTheirColours()
    {
        assertThat(EssenceRegistry.STILLNESS.colour()).isEqualTo(0x7FB8FF);
        assertThat(EssenceRegistry.SUFFERING.colour()).isEqualTo(0xC0182F);
        assertThat(EssenceRegistry.SUFFERING.textColour()).isEqualTo(0xD8606A);
        assertThat(EssenceRegistry.CONTRAVOID.textColour()).isEqualTo(0xB48CE6);
        assertThat(EssenceRegistry.EMPTY.colour()).isEqualTo(0x5EF2A6);
        assertThat(EssenceRegistry.EMPTY.textColour()).isEqualTo(0x999999);
    }

    @Test
    void builtIns_keepTheirGlyphs_inTheFontsOrder()
    {
        assertThat(EssenceRegistry.FIERY.glyph()).isEqualTo("");
        assertThat(EssenceRegistry.STILLNESS.glyph()).isEqualTo("");
        assertThat(EssenceRegistry.SUFFERING.glyph()).isEqualTo("");
        assertThat(EssenceRegistry.CONTRAVOID.glyph()).isEqualTo("");
        assertThat(EssenceRegistry.VOID.glyph()).isEqualTo("");
        assertThat(EssenceRegistry.OFFERING.glyph()).isEqualTo("");
        assertThat(EssenceRegistry.EMPTY.glyph()).isNull();
        assertThat(EssenceRegistry.EMPTY.iconText()).isNull();
    }

    @Test
    void addonEssence_registersWithWhatItGives_andOnlyOnce()
    {
        var id = Identifier.fromNamespaceAndPath("registry_test", "brine");
        var definition = new EssenceDefinition("registry_test.brine", 0xFF3FA7A0, 0x7FD8D0, TagKey.create(Registries.BLOCK, id),
                TagKey.create(Registries.ITEM, id), new EssenceIcon("~", EssenceIcon.DEFAULT_FONT));
        var brine = EssenceRegistry.registerAddon(id, definition);

        // A registry only binds its values once frozen, which this one, standing outside the game's, never is
        assertThat(EssenceRegistry.ESSENCE_REGISTRY.containsKey(id)).isTrue();
        assertThat(EssenceRegistry.ESSENCE_REGISTRY.getKey(brine)).isEqualTo(id);
        assertThat(brine.colour()).as("alpha dropped").isEqualTo(0x3FA7A0);
        assertThat(brine.textColour()).isEqualTo(0x7FD8D0);
        assertThat(brine.consumables()).isEqualTo(TagKey.create(Registries.BLOCK, id));
        assertThat(brine.catalysts()).isEmpty();
        assertThat(brine.catalystTag()).isEqualTo(TagKey.create(Registries.ITEM, id));
        assertThat(brine.glyph()).isEqualTo("~");
        assertThat(brine.named().getString()).startsWith("~ ");
        assertThatThrownBy(() -> EssenceRegistry.registerAddon(id, definition)).isInstanceOf(IllegalArgumentException.class);
    }
}
