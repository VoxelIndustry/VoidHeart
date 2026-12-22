package net.voxelindustry.voidheart.common.addon;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.api.glebe.TemperDefinition;
import net.voxelindustry.voidheart.api.glebe.YieldDefinition;
import net.voxelindustry.voidheart.common.content.glebe.AddonGene;
import net.voxelindustry.voidheart.common.content.glebe.Alleles;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

/** Turns an addon's Glebe genes, given in the API's terms, into the mod's own alleles. */
public final class AddonGenes
{
    private AddonGenes()
    {
    }

    public static void register(Identifier id, TemperDefinition definition)
    {
        Alleles.registerAddon(id, Locus.TEMPER, definition.weight(),
                new AddonGene(definition.research(), definition.mutagens(), definition.colour(), definition.effect(), null));
    }

    public static void register(Identifier id, YieldDefinition definition)
    {
        Alleles.registerAddon(id, Locus.YIELD, definition.weight(),
                new AddonGene(definition.research(), definition.mutagens(), definition.colour(), null, definition.abilities()));
    }
}
