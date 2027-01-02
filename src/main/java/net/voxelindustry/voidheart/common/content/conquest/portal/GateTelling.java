package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape.Trouble;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a portal says of itself. */
public final class GateTelling
{
    /** What it is at or waits for, those that keep it from working troubled. */
    public enum State
    {
        RING_BROKEN(true), BARRED(true), NO_WORLD(false), EMPTIED(false), FELL(true), LACKS(true), FULL(true), EMPTY(false), FOUGHT(false),
        ASKS(false), READY(false), PAYS(false), HAULED(false);

        private final boolean troubled;

        State(boolean troubled)
        {
            this.troubled = troubled;
        }

        public boolean troubled()
        {
            return troubled;
        }

        String key()
        {
            return "state." + name().toLowerCase(Locale.ROOT);
        }
    }

    private GateTelling()
    {
    }

    public static State state(ConquestCoreTile core)
    {
        var waged = core.waged();
        if (core.trouble() == Trouble.OPEN || core.shape() == null)
            return State.RING_BROKEN;
        if (waged == null)
            return core.trouble() == Trouble.BLOCKED ? State.BARRED : core.look().emptied() ? State.EMPTIED : core.look().fell() ? State.FELL : State.NO_WORLD;
        if (core.full())
            return State.FULL;
        if (waged.war().outcome() == War.Outcome.WON)
            return switch (waged.haulSight().orElseThrow().stage())
            {
                case ASKS -> State.ASKS;
                case READY -> State.READY;
                case PAYS, FULL -> State.PAYS;
                case PULLS, SNAGGED, GONE -> State.HAULED;
            };
        return !starving(waged).isEmpty() ? State.LACKS : waged.war().bodies() == 0 ? State.EMPTY : State.FOUGHT;
    }

    public static Component told(ConquestCoreTile core)
    {
        var state = state(core);
        if (state != State.LACKS)
            return Gates.told(state.key());
        var lacks = starving(core.waged());
        var first = Component.translatable(lacks.getFirst().translationKey());
        return lacks.size() == 1 ? Component.translatable(MODID + ".gate." + state.key(), first)
                : Component.translatable(MODID + ".gate." + state.key() + ".both", first, Component.translatable(lacks.getLast().translationKey()));
    }

    /** The essences it hasn't a second's worth of. */
    private static List<EssenceType> starving(Waged waged)
    {
        double pour = waged.pours();
        var store = waged.store();
        var lacks = waged.war().plan().spec().land().lacks();
        return !store.starves(true, pour) ? store.starves(false, pour) ? List.of(lacks) : List.of()
                : store.starves(false, pour) ? List.of(EssenceRegistry.VOID, lacks) : List.of(EssenceRegistry.VOID);
    }

    static GateSight sight(ConquestCoreTile core, ServerPlayer viewer)
    {
        var state = state(core);
        var waged = core.waged();
        var server = viewer.level().getServer();
        if (waged == null)
        {
            var joins = Gates.joinable(viewer, core).stream().limit(GateMenu.JOINS).map(war -> new GateSight.Joinable(war.id(),
                    war.owner().equals(viewer.getUUID()) ? "" : CovenantPayloads.nameOf(server, war.owner()), war.war().plan().spec())).toList();
            return new GateSight(Optional.empty(), 0, 0, 0, false, Optional.empty(), told(core), state.troubled(), 0, joins);
        }
        var store = waged.store();
        boolean allied = core.wager() != null && Covenants.allied(server, viewer.getUUID(), core.wager());
        return new GateSight(Optional.of(waged.war().plan().spec()), store.held(true), store.held(false), waged.won() ? 0 : store.room(), allied,
                waged.haulSight(), told(core), state.troubled(), waged.gates().size(), List.of());
    }
}
