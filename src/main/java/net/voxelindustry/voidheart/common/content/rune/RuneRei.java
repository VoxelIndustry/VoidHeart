package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.essence.OfferingHarvest;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexFiring;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexRules;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules;

import java.util.ArrayList;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.amount;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.line;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.page;

/**
 * The numbers of the rune system, which tooltips keep to words, written out on REI pages. Only loaded when REI is present.
 */
public final class RuneRei
{
    private RuneRei()
    {
    }

    public static void registerDisplays()
    {
        var table = new ArrayList<Component>();
        table.add(line("rune.table_tanks", amount(RuneBalance.TABLE_TANK)));
        table.add(line("rune.table_prices", RuneBalance.ELEMENT_ESSENCE));
        for (var role : GlyphRole.values())
            table.add(weights(role));
        page(RuneContent.GRAVING_TABLE, "ley_glyphs", table.toArray(Component[]::new));

        page(RuneContent.RUNE_STAFF, "ley_glyphs",
                line("rune.staff_charge", amount(RuneBalance.STAFF_CHARGE), RuneBalance.STAFF_CASTS),
                line("rune.staff_cast", RuneBalance.CAST_BASE, RuneBalance.CAST_PER_WEIGHT, RuneBalance.CAST_WINDUP),
                line("rune.staff_rest", RuneBalance.COOLDOWN_BASE, RuneBalance.COOLDOWN_PER_WEIGHT),
                line("rune.fouled", RuneBalance.FOULED_CORRUPTION, RuneBalance.PROFANE_CORRUPTION, RuneBalance.PROFANE_LAYING));

        page(RuneContent.RUNE_PEDESTAL, "ley_glyphs",
                line("rune.pedestal", amount(RuneBalance.PEDESTAL_TANK), RuneBalance.PEDESTAL_POUR, RuneBalance.PEDESTAL_POUR_TICKS),
                line("rune.pedestal_void", RuneBalance.PEDESTAL_VOID_PER_CHARGE),
                line("rune.gear_charge", RuneBalance.WEAPON_CHARGE, RuneBalance.WEAPON_ANSWERS, RuneBalance.ARMOR_CHARGE,
                        RuneBalance.ARMOR_ANSWERS,RuneBalance.GEAR_MEMORIAM, RuneBalance.GEAR_INK));

        for (var size : SlateSize.values())
            page(RuneContent.slate(size), size == SlateSize.LESSER ? "ley_glyphs" : size.getSerializedName() + "_glyphs", line("rune.slate", size.grid(), size.grid()));

        page(RuneContent.GRAVING_INK, "ley_glyphs",
                line("rune.face", RuneBalance.FACE_INK, RuneBalance.FACE_CHARGE, RuneBalance.FACE_START_CHARGE),
                line("rune.face_refill", RuneBalance.FACE_LEY_CHARGE, RuneBalance.FACE_REFILL_TICKS, RuneBalance.FACE_VOID_POUR, OfferingHarvest.PER_POINT));

        page(VoidArmorContent.MODULES.get(ArmorModule.RUNE_MOUNT), "greater_glyphs",
                line("rune.mount", ArmorBalance.RUNE_DRAIN_PER_CHARGE));
        page(VoidArmorContent.MODULES.get(ArmorModule.ASSAULT_STAFF), "assault_staff",
                line("rune.assault_staff", ArmorBalance.ASSAULT_WINDUP, Math.round(ArmorBalance.ASSAULT_DISCOUNT * 100), ArmorBalance.RUNE_DRAIN_PER_CHARGE));

        page(RuneContent.GRAVEN_MARK, "graven_flesh",
                line("rune.mark_room", MarkRules.room(VoidGrafts.VEIN), MarkRules.MOST),
                line("rune.mark_hunger", number(MarkRules.EXHAUSTION_PER_CHARGE), RuneBalance.CAST_BASE, RuneBalance.CAST_PER_WEIGHT),
                line("rune.mark_void", number(VoidGrafts.hungerFactor(VoidGrafts.VEIN, true)), number(VoidGrafts.hungerFactor(VoidGrafts.VEIN, false))),
                line("rune.mark_scour", MarkRules.SCOUR_SALT, number(MarkRules.SCOUR_BURN)));

        var sizes = new ArrayList<Component>();
        for (var step : ComplexRules.SIZES)
            sizes.add(line("rune.tablet_size", step.nodes(), researchNames(step)));
        sizes.add(line("rune.tablet_price", RuneBalance.TABLET_NODE_MEMORIAM, RuneBalance.TABLET_NODE_INK, RuneBalance.FACE_INK, RuneBalance.EDGE_INK,
                RuneBalance.EDGE_WEIGHT));
        sizes.add(line("rune.tablet_laying", RuneBalance.CONFIRM_TICKS));
        sizes.add(line("rune.tablet_messages", number(ComplexFiring.MESSAGE_SPEED), number(ComplexFiring.SEND_DELAY), RuneBalance.CONCORD_WINDOW,
                RuneBalance.TIDE_TICKS, RuneBalance.OUTPUT_PULSE_TICKS));
        sizes.add(line("rune.tablet_budget", RuneBalance.COMPLEX_TICK_BUDGET, RuneBalance.COMPLEX_LOOK_COST, RuneBalance.COMPLEX_ACT_COST));
        page(RuneContent.GRAVEN_TABLET, "woven_runes", sizes.toArray(Component[]::new));
    }

    /**
     * What each glyph of a role weighs, in one line: "Forms: Touch 0, Bolt 5, ...".
     */
    private static Component weights(GlyphRole role)
    {
        var list = Component.empty();
        boolean first = true;
        for (var glyph : Glyph.values())
        {
            if (glyph.role() != role)
                continue;
            if (!first)
                list.append(", ");
            list.append(Component.translatable(glyph.translationKey())).append(" " + glyph.weight());
            first = false;
        }
        return line("rune.weights", Component.translatable(MODID + ".rei.rune.role." + role.name().toLowerCase(Locale.ROOT)), list);
    }

    /** The research a complex size waits on, joined: "Knotted Runes and Supreme Glyphs". */
    private static Component researchNames(ComplexRules.Step step)
    {
        var names = Component.empty();
        for (int i = 0; i < step.research().size(); i++)
        {
            if (i > 0)
                names.append(Component.translatable(MODID + ".rei.rune.and"));
            var id = step.research().get(i);
            names.append(Component.translatable("research." + id.getNamespace() + "." + id.getPath()));
        }
        return names;
    }

    private static String number(float value)
    {
        return value == Math.round(value) ? String.valueOf(Math.round(value)) : String.valueOf(value);
    }
}
