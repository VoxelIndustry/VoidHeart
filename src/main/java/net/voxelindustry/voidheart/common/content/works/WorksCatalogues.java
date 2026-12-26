package net.voxelindustry.voidheart.common.content.works;

import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

/**
 * Each owner's catalogue, kept while the hoards it draws on, stations and recipes set aside stay as they were, since building one reads every crafting
 * recipe. A covenant has one per member who orders from it: the stations are those of the Officiants widened to it, and the research and recipes set
 * aside are the member's. Either way it draws on what the member's crafts may take from: their own hoard, and the covenant's if they may draw on it.
 */
public final class WorksCatalogues
{
    /** Ticks a catalogue stays good for, so research done and forges rebuilt show up. */
    private static final long MAX_AGE = 200;

    private record Cached(WorksCatalogue catalogue, long hoardVersion, int stations, java.util.List<String> setAside, long builtAt)
    {
    }

    /** Whose hoard and whose research a catalogue was built for. */
    private record Key(HoardKey scope, UUID researcher)
    {
    }

    private static final Map<Key, Cached> CACHE = new HashMap<>();

    private WorksCatalogues()
    {
    }

    /**
     * @return the game time the catalogue for that hoard and researcher was last built, for tests; Long.MIN_VALUE when none is cached
     */
    public static long builtAt(HoardKey scope, UUID researcher)
    {
        var cached = CACHE.get(new Key(scope, researcher));
        return cached == null ? Long.MIN_VALUE : cached.builtAt();
    }

    public static WorksCatalogue of(MinecraftServer server, UUID owner, PocketHoard.Hoard hoard)
    {
        return of(server, HoardKey.personal(owner), owner, hoard);
    }

    /**
     * @param scope      the hoard crafted from and into, which sets the stations: a player's own Officiants, or those widened to the covenant
     * @param researcher who orders, whose research and recipes set aside it holds to
     */
    public static WorksCatalogue of(MinecraftServer server, HoardKey scope, UUID researcher, PocketHoard.Hoard hoard)
    {
        var officiants = scope.isCovenant() ? OfficiantTile.loadedFor(scope.id()) : OfficiantTile.loadedOf(scope.id());
        var kinds = EnumSet.noneOf(StationKind.class);
        var forgeRecipes = new HashSet<ShatterForgeRecipe>();
        var athanors = new HashSet<AthanorTile>();
        for (var officiant : officiants)
        {
            var kind = officiant.stationKind();
            if (kind != null)
                kinds.add(kind);
            var athanor = kind == StationKind.ATHANOR ? officiant.athanor() : null;
            if (athanor != null)
                athanors.add(athanor);
            if (kind == StationKind.FORGE)
                officiant.forgeRecipes().stream().filter(recipe -> Knowledge.canUse(server, researcher, recipe.getId())).forEach(forgeRecipes::add);
        }
        var crucibles = Stations.mostCrucibles(athanors);
        // The recipes themselves, not how many: a forge rebuilt may run as many others
        var stations = kinds.hashCode() * 31 + forgeRecipes.stream().map(ShatterForgeRecipe::getId).collect(java.util.stream.Collectors.toSet()).hashCode() + crucibles * 961;
        var now = server.overworld().getGameTime();
        var setAside = java.util.List.copyOf(WorksState.get(server).owner(researcher).setAside());

        // Its crafts may take from the researcher's own hoard and the covenant's they may draw on, whichever they craft into, so a rite whose catalyst
        // only one of them holds is offered either way
        var hoards = PocketHoard.get(server);
        var drawn = Drawing.drawnBy(server, researcher).flatMap(hoards::findCovenant);
        var version = (hoard.version() * 31 + hoards.of(researcher).version()) * 31 + drawn.map(PocketHoard.Hoard::version).orElse(-1L);

        var key = new Key(scope, researcher);
        var cached = CACHE.get(key);
        if (cached != null && cached.hoardVersion() == version && cached.stations() == stations && cached.setAside().equals(setAside) && now - cached.builtAt() < MAX_AGE)
            return cached.catalogue();

        var stock = Drawing.stock(server, scope, researcher);
        var view = stock == null ? hoard.view() : stock.view();
        var idleForge = ShatterForgeTile.everyRecipe().stream()
                .filter(recipe -> !forgeRecipes.contains(recipe) && Knowledge.canUse(server, researcher, recipe.getId())).toList();
        var catalogue = WorksCatalogue.of(server, researcher, kinds, forgeRecipes, idleForge, crucibles, view,
                new java.util.LinkedHashSet<>(setAside));
        CACHE.put(key, new Cached(catalogue, version, stations, setAside, now));
        return catalogue;
    }
}
