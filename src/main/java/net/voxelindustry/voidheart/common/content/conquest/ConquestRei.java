package net.voxelindustry.voidheart.common.content.conquest;

import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineBalance;
import net.voxelindustry.voidheart.common.content.conquest.factory.Ranks;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationStock;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.Roads;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.compat.rei.SoldierLineCategory;
import net.voxelindustry.voidheart.compat.rei.SoldierLineDisplay;
import net.voxelindustry.voidheart.compat.rei.TakenLandCategory;
import net.voxelindustry.voidheart.compat.rei.TakenLandDisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.amount;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.line;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.page;

/** REI hand-off for conquest, called through EnergyRei: the numbers its blocks' lore keeps to words. Only loaded when REI is present. */
public final class ConquestRei
{
    private static final String LINE = "abomination_factory", MUSTER = "the_muster";

    private ConquestRei()
    {
    }

    public static void registerCategories(CategoryRegistry registry)
    {
        registry.add(new SoldierLineCategory());
        registry.add(new TakenLandCategory());
        for (var station : Station.values())
            registry.addWorkstations(SoldierLineDisplay.CATEGORY, EntryStacks.of(FactoryContent.block(station)));
        registry.addWorkstations(TakenLandDisplay.CATEGORY, EntryStacks.of(GateContent.CORE));
    }

    public static void registerDisplays(DisplayRegistry registry)
    {
        SoldierLineDisplay.all().forEach(registry::add);
        stations();
        muster();
        beyond();
    }

    private static void stations()
    {
        page(FactoryContent.SCORE_DRUM, LINE, line("conquest.drum", StationStock.slots(Station.DRUM)), line("conquest.fed"));
        page(FactoryContent.FRAME_PRESS, LINE, line("conquest.press", Station.PRESS.beats()));
        page(FactoryContent.BLOOD_VAT, LINE, line("conquest.vat", Station.VAT.beats()));
        page(FactoryContent.GRAFTING_ARMS, LINE, line("conquest.arms", Station.ARMS.beats()));
        page(FactoryContent.ARMOURY, LINE, line("conquest.armoury", Station.ARMOURY.beats(), StationStock.WEAPONS, StationStock.SHIELDS), line("conquest.armoury.shoots"));
        page(FactoryContent.QUICKENING_KILN, LINE, line("conquest.kiln", Station.KILN.beats(), LineBalance.energy(FrameSize.SMALL), LineBalance.energy(FrameSize.MEDIUM),
                LineBalance.energy(FrameSize.LARGE)), line("conquest.kiln.ranks", Ranks.PLACES));
        page(FactoryContent.HOOK_RAIL, LINE, line("conquest.rail", ScoreDrumTile.BEAT / 20));
    }

    private static void muster()
    {
        page(MusterContent.PERCH, MUSTER, line("conquest.perch", MusterBalance.REACH, MusterBalance.LEAST, MusterBalance.MOST),
                line("conquest.perch.skull", MusterBalance.BONES, MusterBalance.LEADS, MusterBalance.OFFERING, MusterBalance.LEAST, amount(MusterBalance.experience(MusterBalance.MOST))));
        page(MusterContent.WAYMARK, MUSTER, line("conquest.waymark", Roads.REACH));
    }

    private static void beyond()
    {
        page(GateContent.CORE, "conquest_core", line("conquest.core", GateBalance.LEAST_WIDE, GateBalance.LEAST_TALL, GateBalance.ABREAST, GateBalance.TWO_SQUADS),
                line("conquest.core.pours", GateBalance.pour(1)), line("conquest.core.lost"), line("conquest.core.joins"));

        var calls = new ArrayList<Component>();
        calls.add(line("conquest.lens"));
        for (var essence : List.of(EssenceRegistry.FIERY, EssenceRegistry.STILLNESS, EssenceRegistry.SUFFERING, EssenceRegistry.OFFERING))
            calls.add(line("conquest.lens.calls", essence.named(), ComponentUtils.formatList(
                    Land.calledBy(essence).stream().<Component>map(land -> line("conquest.lens.land." + key(land))).toList(), line("conquest.lens.and"))));
        page(ConquestContent.DOMINION_LENS, "worlds_adrift", calls.toArray(Component[]::new));

        var rites = new ArrayList<Component>();
        rites.add(line("conquest.rites", Aid.REST / 60));
        for (var aid : Aid.values())
            rites.add(line("conquest.rites.one", amount(aid.price), aid.essence().named(), Component.translatable(MODID + ".conquest.aid." + key(aid))));
        page(ConquestContent.DOMINION_LENS, "poured_rites", rites.toArray(Component[]::new));

        page(HaulContent.FIRSTLIGHT, "borrowed_daylight", line("conquest.firstlight"), bettered(Betterment.DRUM, 1), bettered(Betterment.PERCH, 1), bettered(Betterment.CORE, 1),
                bettered(Betterment.LENS, 1), bettered(Betterment.LENS, 2));
    }

    private static Component bettered(Betterment what, int step)
    {
        return line("conquest.firstlight." + what.key() + (what.steps() > 1 ? "." + step : ""), what.upTo(step));
    }

    private static String key(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
