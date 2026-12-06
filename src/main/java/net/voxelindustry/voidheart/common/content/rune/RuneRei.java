package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;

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
        table.add(line("rune.table_prices", RuneBalance.ELEMENT_ESSENCE, RuneBalance.ELEMENT_EXPERIENCE));
        for (var role : GlyphRole.values())
            table.add(weights(role));
        page(RuneContent.GRAVING_TABLE, "ley_glyphs", table.toArray(Component[]::new));

        page(RuneContent.RUNE_STAFF, "ley_glyphs",
                line("rune.staff_charge", amount(RuneBalance.STAFF_CHARGE), RuneBalance.STAFF_CASTS),
                line("rune.staff_cast", RuneBalance.CAST_BASE, RuneBalance.CAST_PER_WEIGHT, RuneBalance.CAST_WINDUP),
                line("rune.staff_rest", RuneBalance.COOLDOWN_BASE, RuneBalance.COOLDOWN_PER_WEIGHT, number(RuneBalance.SEARING_REST)),
                line("rune.offering", number(RuneBalance.OFFERING_POINTS_PER_CHARGE), RuneBalance.OFFERING_SKULL_RADIUS),
                line("rune.fouled", RuneBalance.FOULED_CORRUPTION, RuneBalance.PROFANE_CORRUPTION, RuneBalance.PROFANE_LAYING));

        page(RuneContent.RUNE_PEDESTAL, "ley_glyphs",
                line("rune.pedestal", amount(RuneBalance.PEDESTAL_TANK), RuneBalance.PEDESTAL_POUR, RuneBalance.PEDESTAL_POUR_TICKS),
                line("rune.pedestal_void", RuneBalance.PEDESTAL_VOID_PER_CHARGE),
                line("rune.gear_charge", RuneBalance.WEAPON_CHARGE, RuneBalance.ARMOR_CHARGE, RuneBalance.GEAR_MEMORIAM, RuneBalance.GEAR_INK));

        for (var size : SlateSize.values())
            page(RuneContent.slate(size), size == SlateSize.LESSER ? "ley_glyphs" : size.getSerializedName() + "_glyphs", line("rune.slate", size.grid(), size.grid()));

        page(RuneContent.GRAVING_INK, "ley_glyphs",
                line("rune.face", RuneBalance.FACE_INK, RuneBalance.FACE_CHARGE, RuneBalance.FACE_START_CHARGE),
                line("rune.face_refill", RuneBalance.FACE_LEY_CHARGE, RuneBalance.FACE_REFILL_TICKS, RuneBalance.FACE_VOID_POUR));

        page(VoidArmorContent.MODULES.get(ArmorModule.RUNE_MOUNT), "greater_glyphs",
                line("rune.mount", ArmorBalance.RUNE_DRAIN_PER_CHARGE));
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
            list.append(Component.translatable(MODID + ".glyph." + glyph.getSerializedName())).append(" " + glyph.weight());
            first = false;
        }
        return line("rune.weights", Component.translatable(MODID + ".rei.rune.role." + role.name().toLowerCase(Locale.ROOT)), list);
    }

    private static String number(float value)
    {
        return value == Math.round(value) ? String.valueOf(Math.round(value)) : String.valueOf(value);
    }
}
