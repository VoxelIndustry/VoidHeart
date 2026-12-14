package net.voxelindustry.voidheart.common.energy.distil;

import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.ley.flow.LeyFlowBalance;

import java.util.ArrayList;
import java.util.Locale;

import static net.voxelindustry.voidheart.compat.rei.EnergyRei.line;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.page;

/**
 * REI hand-off for the Distilling Pit, called through EnergyRei from the client plugin: the Head's page gives each rung's band, input and void energy,
 * then its paces and catalysts; the coil and tap each have their own. Only loaded when REI is present.
 */
public final class DistilRei
{
    private DistilRei()
    {
    }

    private static String number(double value)
    {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "");
    }

    public static void registerDisplays(DisplayRegistry registry)
    {
        var head = new ArrayList<Component>();
        head.add(line("pit_head.shape", DistillBalance.BAND_HEIGHT, DistillBalance.MAX_BANDS));
        for (var rung : DistillRung.values())
        {
            var essence = DistilKinds.essence(rung).named();
            var above = rung.above();
            if (above == null)
                head.add(line("pit_head.rung.first", rung.band() + 1, essence, number(rung.energy())));
            else
                head.add(line(rung.tainting() ? "pit_head.rung.contrary" : "pit_head.rung", rung.band() + 1, essence, rung.input(),
                        DistilKinds.essence(above).named(), number(rung.energy()), number(rung.totalEnergy())));
        }
        head.add(line("pit_head.contrary", net.voxelindustry.voidheart.common.energy.FoundationBalance.NODE_REACH, (int) LeyFlowBalance.TAINTED_FROM,
                (int) LeyFlowBalance.FESTERING_FROM));
        for (var pace : DistillPace.values())
            head.add(line("pit_head.pace", Component.translatable("voidheart.pit.pace." + pace.name().toLowerCase(Locale.ROOT)), number(pace.speed()),
                    number(pace.cost())));
        for (var catalyst : DistillCatalyst.values())
            head.add(line("pit_head.catalyst", Component.translatable("voidheart.jade.pit.catalyst." + catalyst.name().toLowerCase(Locale.ROOT)),
                    Math.round(catalyst.saving() * 100), catalyst.ticks() / 1200));
        page(DistilContent.PIT_HEAD, "distilling_pit", head.toArray(Component[]::new));

        page(DistilContent.CONDENSING_COIL, "distilling_pit",
                line("condensing_coil", number(DistillBalance.COIL_ENERGY), DistillBalance.MAX_COILS, number(DistillBalance.CONTRAVOID_COIL_ENERGY)));
        page(DistilContent.PIT_TAP, "distilling_pit", line("pit_tap"));
        page(DistilContent.PIT_CURB, "distilling_pit", line("pit_curb"));
    }
}
