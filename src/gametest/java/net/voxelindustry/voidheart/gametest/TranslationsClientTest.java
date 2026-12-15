package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.apparatus.ApparatusGrid;
import net.voxelindustry.voidheart.common.content.apparatus.BreakEffect;
import net.voxelindustry.voidheart.common.content.apparatus.GrudgeWard;
import net.voxelindustry.voidheart.common.content.apparatus.WardKind;
import net.voxelindustry.voidheart.common.content.armillary.ConnectionTimeline;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation;
import net.voxelindustry.voidheart.common.content.oil.OilType;
import net.voxelindustry.voidheart.common.content.oil.SinVessel;
import net.voxelindustry.voidheart.common.content.permeablebarrier.BarrierConfig;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.GoldenPath;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeMath;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.VentricleCeremony;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.energy.pearl.PearlGrowth;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every name the mod shows that is worked out from content rather than written in place: registered things, keys, sounds, damage, researches,
 * discoveries, litanies, and the keys built from an enum's names. A missing one shows its raw key in play, so all of them are gathered and reported at once.
 */
public class TranslationsClientTest implements FabricClientGameTest
{
    /** The highest danger an armillary bubble can show. */
    private static final int MAX_DANGER = 5;

    private final TreeMap<String, String> missing = new TreeMap<>();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            context.waitTicks(20);
            context.runOnClient(this::audit);
        }
        if (!missing.isEmpty())
        {
            var report = new StringBuilder(missing.size() + " missing translations:");
            missing.forEach((key, where) -> report.append("\n  ").append(key).append("  (").append(where).append(')'));
            throw new AssertionError(report.toString());
        }
    }

    private void audit(Minecraft client)
    {
        BuiltInRegistries.BLOCK.listElements().filter(entry -> ours(entry.key().identifier()))
                .forEach(entry -> check(entry.value().getDescriptionId(), "block " + entry.key().identifier()));
        BuiltInRegistries.ITEM.listElements().filter(entry -> ours(entry.key().identifier()))
                .forEach(entry -> check(new ItemStack(entry.value()).getHoverName(), "item " + entry.key().identifier()));
        BuiltInRegistries.ENTITY_TYPE.listElements().filter(entry -> ours(entry.key().identifier()))
                .forEach(entry -> check(entry.value().getDescriptionId(), "entity " + entry.key().identifier()));
        BuiltInRegistries.MOB_EFFECT.listElements().filter(entry -> ours(entry.key().identifier()))
                .forEach(entry -> check(entry.value().getDescriptionId(), "effect " + entry.key().identifier()));
        BuiltInRegistries.ATTRIBUTE.listElements().filter(entry -> ours(entry.key().identifier()))
                .forEach(entry -> check(entry.value().getDescriptionId(), "attribute " + entry.key().identifier()));
        BuiltInRegistries.CREATIVE_MODE_TAB.listElements().filter(entry -> ours(entry.key().identifier()))
                .forEach(entry -> check(entry.value().getDisplayName(), "creative tab " + entry.key().identifier()));
        BuiltInRegistries.SOUND_EVENT.listElements().filter(entry -> ours(entry.key().identifier())).forEach(entry ->
        {
            var sound = client.getSoundManager().getSoundEvent(entry.key().identifier());
            if (sound != null && sound.getSubtitle() != null)
                check(sound.getSubtitle(), "subtitle of " + entry.key().identifier());
        });

        for (var mapping : client.options.keyMappings)
        {
            if (!mapping.getName().contains(MODID))
                continue;
            check(mapping.getName(), "key binding");
            check(mapping.getCategory().label(), "key category of " + mapping.getName());
        }

        var registries = client.level.registryAccess();
        // The .player and .item forms depend on how each source is made, with or without an entity, so only the plain one is required of all
        registries.lookupOrThrow(Registries.DAMAGE_TYPE).listElements().filter(entry -> ours(entry.key().identifier()))
                .forEach(entry -> check("death.attack." + entry.value().msgId(), "damage " + entry.key().identifier()));
        registries.lookupOrThrow(Registries.ENCHANTMENT).listElements().filter(entry -> ours(entry.key().identifier()))
                .forEach(entry -> check(entry.value().description(), "enchantment " + entry.key().identifier()));

        Knowledge.tree(registries).forEach((id, research) ->
        {
            check(Research.nameKey(id), "research");
            check(Research.descriptionKey(id), "research");
        });
        Discoveries.all(registries).forEach((id, discovery) -> check(Discoveries.nameOf(id, discovery), "discovery " + id));
        registries.lookup(Litanies.REGISTRY).ifPresent(lookup -> lookup.listElements()
                .forEach(entry -> check(Litanies.name(entry.key().identifier()), "litany " + entry.key().identifier())));

        Knowledge.tree(registries).values().stream().map(Research::constellation).distinct()
                .forEach(constellation -> check(constellation.nameKey(), "constellation " + constellation));
        each(DungeonTheme.values(), theme -> "voidheart.armillary.bubble.theme." + theme.getSerializedName(), "armillary bubble");
        each(DungeonSize.values(), size -> "voidheart.armillary.bubble.size." + size.getSerializedName(), "armillary bubble");
        for (int danger = 1; danger <= MAX_DANGER; danger++)
            check("voidheart.armillary.bubble.danger." + danger, "armillary bubble");
        each(ConnectionTimeline.Stage.values(), stage -> "voidheart.armillary.screen.connected." + lower(stage), "armillary connection");
        each(Glyph.values(), glyph -> glyph.translationKey(), "glyph");
        each(Sin.values(), Sin::translationKey, "sin");
        each(SinVessel.values(), SinVessel::traitKey, "sin vessel");
        each(OilType.values(), OilType::nameKey, "oil");
        each(CrystalHabit.values(), habit -> habit == CrystalHabit.NONE ? null : habit.translationKey(), "crystal habit");
        each(FormationError.values(), FormationError::translationKey, "beam formation");
        each(GoldenPath.Place.values(), GoldenPath.Place::key, "golden path");
        each(KnowledgeMath.Exhaustion.values(), exhaustion -> "voidheart.knowledge.exhaustion." + lower(exhaustion), "knowledge feed");
        for (int momentum = 1; momentum <= 3; momentum++)
            check("voidheart.research.momentum." + momentum, "research card");
        each(BarrierConfig.Flag.values(), flag -> "gui.voidheart.permeable_barrier.flag." + lower(flag), "permeable barrier");
        each(WardKind.values(), ward -> "voidheart.apparatus_screen.ward." + lower(ward), "apparatus");
        each(BreakEffect.values(), effect -> "voidheart.apparatus_screen.core." + lower(effect), "apparatus");
        each(ApparatusGrid.Refusal.values(), refusal -> "voidheart.apparatus_screen.refusal." + lower(refusal), "apparatus");
        each(DragoonAdaptation.Kind.values(), kind -> "voidheart.grudge.kind." + GrudgeWard.name(kind), "grudge ward");
        each(VentricleCeremony.Ingredient.values(), ingredient -> "voidheart.heart_cradle.ingredient." + lower(ingredient), "heart cradle");
        // A mature pearl drops as the pearl itself, so no seed ever reads as mature
        each(PearlGrowth.Stage.values(), stage -> stage == PearlGrowth.Stage.MATURE ? null : "voidheart.kindled_fractal_seed.grown." + lower(stage), "kindled seed");
        each(RuneOutcome.Then.values(), then -> MODID + ".foretell.effect.hurt." + lower(then), "rune foretelling");
        each(RuneOutcome.Who.values(), who -> who == RuneOutcome.Who.ANY ? null : MODID + ".foretell.effect.only." + lower(who), "rune foretelling");
        for (var holds : Set.of("both", "oils", "drinks"))
            check("voidheart.rei.refinement.holds_" + holds, "REI refinement");
    }

    private static boolean ours(Identifier id)
    {
        return id.getNamespace().equals(MODID);
    }

    private static String lower(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private <E> void each(E[] values, Function<E, String> key, String where)
    {
        for (var value : values)
        {
            var built = key.apply(value);
            if (built != null)
                check(built, where);
        }
    }

    private void check(Component name, String where)
    {
        if (name.getContents() instanceof TranslatableContents translatable)
            check(translatable.getKey(), where);
    }

    private void check(String key, String where)
    {
        if (!Language.getInstance().has(key))
            missing.putIfAbsent(key, where);
    }
}
