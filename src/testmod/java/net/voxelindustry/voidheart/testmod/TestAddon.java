package net.voxelindustry.voidheart.testmod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.voxelindustry.voidheart.api.VoidHeartAddon;
import net.voxelindustry.voidheart.api.VoidHeartRegistrar;
import net.voxelindustry.voidheart.api.essence.Essence;
import net.voxelindustry.voidheart.api.essence.EssenceDefinition;
import net.voxelindustry.voidheart.api.essence.EssenceIcon;
import net.voxelindustry.voidheart.api.rune.ElementGlyph;
import net.voxelindustry.voidheart.api.rune.FormDelivery;
import net.voxelindustry.voidheart.api.rune.FormGlyph;
import net.voxelindustry.voidheart.api.rune.GlyphDefinition;
import net.voxelindustry.voidheart.api.rune.RuneEffect;
import net.voxelindustry.voidheart.api.rune.RuneEffectHandler;
import net.voxelindustry.voidheart.api.rune.Tempering;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * An addon built only against the API, as an outside mod would be, for the game tests to check the API against and for addon authors to read. It may use
 * nothing of VoidHeart's outside the api package, which ApiBoundaryTest checks.
 * <p>
 * Its constellation and researches are data alone, under data/voidheart_testmod/voidheart. Its essence, Brine, is registered here: a collector attuned with
 * a prismarine shard eats wet sponges for it, both named by tags, since an addon's own blocks and items may not be registered yet when this runs.
 * <p>
 * Its glyphs, taught by Deep Husk: Brine, an element graved with Brine that soaks what it reaches, an effect of its own, and slows it; and Harpoon, a form
 * carried as a Bolt that reaches twice as far and drags what it strikes back toward its caster.
 */
public class TestAddon implements VoidHeartAddon
{
    public static final String MOD_ID = "voidheart_testmod";

    /** The id the registrar named, once VoidHeart has called this addon. */
    public static volatile String registeredAs;

    /** The tag a soaked creature carries, for the game tests to find. */
    public static final String SOAKED = MOD_ID + ".soaked";

    public static Essence brine;
    public static Identifier brineGlyph;
    public static Identifier harpoonGlyph;
    public static Identifier soak;

    @Override
    public void register(VoidHeartRegistrar registrar)
    {
        registeredAs = registrar.addonId();
        brine = registrar.essence("brine", new EssenceDefinition(MOD_ID + ".essence.brine", 0x3FA7A0, 0x7FD8D0,
                TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "brine_sources")),
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "brine_catalysts")),
                new EssenceIcon("≈", EssenceIcon.DEFAULT_FONT)));

        soak = registrar.runeEffect("soak", new RuneEffectHandler()
        {
            @Override
            public void apply(Landing landing, CompoundTag args)
            {
                var target = landing.target();
                target.clearFire();
                target.addTag(SOAKED);
            }

            @Override
            public Component describe(CompoundTag args)
            {
                return Component.translatable(MOD_ID + ".rune.effect.soak");
            }
        });
        brineGlyph = registrar.glyph("brine", GlyphDefinition.element(5, new Brine(), ".#.", "###"));
        harpoonGlyph = registrar.glyph("harpoon", GlyphDefinition.form(5, FormDelivery.BOLT, new Harpoon(), "#..", ".##"));
    }

    private static final class Brine implements ElementGlyph
    {
        @Override
        public Essence essence()
        {
            return brine;
        }

        @Override
        public List<RuneEffect> landing(FormDelivery delivery, Tempering tempering, int link)
        {
            return List.of(new RuneEffect.Custom(soak, new CompoundTag()),
                    new RuneEffect.Afflict(RuneEffect.Status.SLOWNESS, tempering.ticks(delivery == FormDelivery.BEAM ? 60 : 100), 1, RuneEffect.Who.ANY));
        }

        @Override
        public List<RuneEffect> pulse(Tempering tempering)
        {
            return List.of(new RuneEffect.Custom(soak, new CompoundTag()));
        }

        @Override
        public boolean undo(LivingEntity target)
        {
            return target.removeTag(SOAKED);
        }
    }

    private static final class Harpoon implements FormGlyph
    {
        @Override
        public Tempering temper(Tempering tempering)
        {
            return tempering.withRange(tempering.range() * 2);
        }

        @Override
        public List<RuneEffect> amend(List<RuneEffect> effects)
        {
            var amended = new ArrayList<>(effects);
            amended.add(new RuneEffect.Push(-0.8));
            return amended;
        }
    }
}
