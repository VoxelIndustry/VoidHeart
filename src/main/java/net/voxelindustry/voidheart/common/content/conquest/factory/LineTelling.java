package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a line's screen and Jade say of it, worked out on the server only when somebody looks. */
public final class LineTelling
{
    private LineTelling()
    {
    }

    static LineSight sight(ServerLevel level, StationTile opened)
    {
        var drum = opened.drum();
        if (drum == null)
            return new LineSight(false, List.of(stop(level, null, new LinePath.Stop(opened.station(), 0, opened.getBlockPos()))), List.of(), List.of());
        var stops = new ArrayList<LineSight.Stop>();
        for (var stop : stops(opened))
            stops.add(stop(level, drum, stop));
        var bodies = drum.run().bodies().stream().map(body -> new LineSight.Hung(drum.path().place(body.at()), body.stage())).filter(body -> body.cell() >= 0).toList();
        var troubles = new ArrayList<Component>();
        for (int slot = 0; slot < ScoreDrumTile.SCORES; slot++)
        {
            var score = SoldierScoreItem.written(drum.getItem(slot));
            troubles.add(score == null ? Component.empty() : trouble(drum, score).orElse(Component.empty()));
        }
        return new LineSight(true, stops, bodies, troubles);
    }

    /** The drum of a station's line and all that stands along it, or the station alone. */
    static List<LinePath.Stop> stops(StationTile opened)
    {
        var drum = opened.drum();
        if (drum == null)
            return List.of(new LinePath.Stop(opened.station(), 0, opened.getBlockPos()));
        var stops = new ArrayList<LinePath.Stop>();
        stops.add(new LinePath.Stop(Station.DRUM, 0, drum.getBlockPos()));
        stops.addAll(drum.path().stops());
        return stops;
    }

    private static LineSight.Stop stop(ServerLevel level, @Nullable ScoreDrumTile drum, LinePath.Stop stop)
    {
        var station = level.getBlockEntity(stop.foot()) instanceof StationTile tile ? tile : null;
        var body = station == null ? null : station.hung();
        int worked = body != null && drum != null && LinePath.fits(stop, body, drum) ? body.worked() : -1;
        var kiln = station instanceof KilnTile tile ? tile : null;
        return new LineSight.Stop(stop.station(), stop.cell(), stop.foot(), worked, Optional.ofNullable(station == null || drum == null ? null : lack(level, drum, stop, station)),
                station == null ? Map.of() : station.essence(), kiln == null ? 0 : kiln.charge(), kiln == null ? 0 : kiln.room());
    }

    /** What keeps a station from the body hung in it, or else from the next it would be brought. */
    private static @Nullable Component lack(ServerLevel level, ScoreDrumTile drum, LinePath.Stop stop, StationTile station)
    {
        var hung = station.hung();
        if (hung != null && LinePath.fits(stop, hung, drum))
            return lack(level, drum, stop, station, hung);
        // A line that can make nothing yet is being set up, so each of its stations says what it will want
        var made = drum.scores().stream().filter(score -> drum.unmet(score) == null).toList();
        if (station.station() == Station.ARMOURY && !drum.scores().isEmpty())
        {
            boolean bled = drum.isFree() || drum.path().stops().stream().anyMatch(before -> before.station() == Station.VAT && before.cell() < stop.cell());
            if (!bled || drum.scores().stream().noneMatch(AbominationDesign::biped))
                return Component.translatable(MODID + ".line.lack." + (bled ? "beasts" : "early"));
        }
        for (var score : made.isEmpty() ? drum.scores() : made)
        {
            if (station.station() == Station.ARMS && score.parts().isEmpty() || station.station() == Station.ARMOURY && !score.biped())
                continue;
            var lack = lack(level, drum, stop, station, new HungBody(0, score, HungBody.Stage.HOOKS, 0, stop.foot(), stop.foot(), 0));
            if (lack != null)
                return lack;
        }
        return null;
    }

    private static @Nullable Component lack(ServerLevel level, ScoreDrumTile drum, LinePath.Stop stop, StationTile station, HungBody body)
    {
        var lack = drum.isFree() ? null : station.lack(level, body, drum.path().way(stop.cell()));
        if (lack == null)
            return null;
        var key = MODID + ".line.lack." + lack.key();
        return switch (lack)
        {
            case ESSENCE -> Component.translatable(key, Component.translatable(StationStock.essence(station.station(), body.design()).translationKey()));
            case STUFF -> Component.translatable(key, StationStock.stuffFor(station.station(), body.design()),
                    new ItemStack(StationStock.stuff(station.station(), body.design())).getHoverName());
            case WEAPON, ENERGY, RANKS -> Component.translatable(key);
        };
    }

    /** Why a line can't make a score, empty when it can. */
    static Optional<Component> trouble(ScoreDrumTile drum, AbominationDesign score)
    {
        var left = drum.isFree() ? null : drum.unmet(score);
        if (left == null)
            return Optional.empty();
        var needed = left.needs();
        boolean stands = drum.path().stops().stream().anyMatch(stop -> stop.station() == needed);
        var culture = StationStock.culture(score.blood());
        if (stands && needed == Station.VAT && culture != null)
            return Optional.of(Component.translatable(MODID + ".line.trouble.culture", new ItemStack(culture).getHoverName()));
        if (stands && needed == Station.ARMS)
        {
            var part = left.design().parts().get(left.parts());
            return Optional.of(Component.translatable(MODID + ".line.trouble.mould", MakingIngredients.reagent(left.design(), part).getHoverName()));
        }
        return Optional.of(Component.translatable(MODID + ".line.trouble." + (stands ? "order" : "none"), FactoryContent.block(needed).getName()));
    }

    /** What Jade says of a station: what it is at, what it lacks and what it holds. */
    static List<Component> told(ServerLevel level, StationTile station)
    {
        var told = new ArrayList<Component>();
        var drum = station.drum();
        if (drum == null)
            told.add(Component.translatable(MODID + ".line.alone").withStyle(ChatFormatting.YELLOW));
        else if (station == drum)
        {
            told.add(Component.translatable(MODID + (drum.scores().isEmpty() ? ".line.no_score" : ".line.bodies"), drum.run().bodies().size()).withStyle(ChatFormatting.GRAY));
            for (var score : drum.scores())
            {
                told.add(SoldierScoreItem.kind(score).copy().withStyle(ChatFormatting.GRAY));
                trouble(drum, score).ifPresent(trouble -> told.add(trouble.copy().withStyle(ChatFormatting.RED)));
            }
        }
        else
        {
            var stop = drum.path().stopAtFoot(station.getBlockPos());
            var body = station.hung();
            var lack = lack(level, drum, stop, station);
            told.add(body != null && LinePath.fits(stop, body, drum)
                    ? Component.translatable(MODID + ".line." + (body.worked() == 0 && lack != null ? "for" : "at." + station.station().key()),
                            SoldierScoreItem.kind(body.design())).withStyle(ChatFormatting.GRAY)
                    : Component.translatable(MODID + ".line.idle").withStyle(ChatFormatting.GRAY));
            if (lack != null)
                told.add(lack.copy().withStyle(ChatFormatting.RED));
        }
        station.essence().forEach((type, held) -> told.add(Component.translatable(MODID + ".line.holds", Component.translatable(type.translationKey()), held, LineBalance.TANK)
                .withColor(type.textColour())));
        if (station instanceof KilnTile kiln && kiln.room() > 0)
            told.add(Component.translatable(MODID + ".line.energy", kiln.charge(), kiln.room()).withStyle(ChatFormatting.AQUA));
        return told;
    }
}
