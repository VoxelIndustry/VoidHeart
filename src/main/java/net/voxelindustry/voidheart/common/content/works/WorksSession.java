package net.voxelindustry.voidheart.common.content.works;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.recipe.AthanorRecipe;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.shatterforge.ForgeFaultText;
import net.voxelindustry.voidheart.common.content.shatterforge.ForgeLack;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The server side of one open Reckoning: it sends what the owner's stations can make and their orders whenever these change, and answers plans asked
 * for, orders begun and cancelled, levels to keep, and ways of making a kind set aside. In a covenant of two or more it shows the covenant's works
 * instead, unless the owner turned it to their own: what the Officiants widened to the covenant can make from its hoard with the owner's research, and
 * every member's orders.
 */
public final class WorksSession
{
    private static final int REFRESH_TICKS = 20;

    private final ServerPlayer player;
    private final UUID owner;
    private final int containerId;
    private int sentMakeable;
    private int sentJobs;
    private int sentRoster;
    @org.jetbrains.annotations.Nullable
    private WorksPayloads.Scope sentScope;

    public WorksSession(ServerPlayer player, UUID owner, int containerId)
    {
        this.player = player;
        this.owner = owner;
        this.containerId = containerId;
        sentMakeable = 1;
        sentJobs = 1;
    }

    /**
     * @return the covenant the owner may order for, being in one of two or more
     */
    private java.util.Optional<UUID> covenant()
    {
        return Covenants.of(player.level().getServer(), owner).filter(found -> found.members().size() >= 2).map(found -> found.id());
    }

    /**
     * @return whether the owner may turn it to the covenant's works, which the covenant's owner lets them as they let them invite
     */
    private boolean mayDraw()
    {
        return covenant().isPresent() && Drawing.drawnBy(player.level().getServer(), owner).isPresent();
    }

    /**
     * @return whose works it shows and orders into: the covenant's when the owner may draw on it and hasn't turned it to their own
     */
    HoardKey scope()
    {
        var covenant = covenant();
        if (covenant.isPresent() && mayDraw() && WorksState.get(player.level().getServer()).prefersCovenant(owner))
            return HoardKey.covenant(covenant.get());
        return HoardKey.personal(owner);
    }

    /**
     * @return the covenant whose works it shows, empty when it shows the owner's own
     */
    private java.util.Optional<UUID> shown()
    {
        var scope = scope();
        return scope.isCovenant() ? java.util.Optional.of(scope.id()) : java.util.Optional.empty();
    }

    private PocketHoard.Hoard hoard()
    {
        return PocketHoard.get(player.level().getServer()).of(scope());
    }

    private WorksCatalogue catalogue()
    {
        return WorksCatalogues.of(player.level().getServer(), scope(), owner, hoard());
    }

    public void broadcast(boolean first)
    {
        var server = player.level().getServer();
        if (!first && server.getTickCount() % REFRESH_TICKS != 0)
            return;

        // Turned to other works, everything is sent again for them
        var scope = new WorksPayloads.Scope(containerId, covenant().isPresent(), !mayDraw(), shown());
        if (!scope.equals(sentScope))
        {
            first = true;
            sentScope = scope;
            ServerPlayNetworking.send(player, scope);
        }

        var makeable = offers(catalogue());
        if (first || makeable.hashCode() != sentMakeable)
        {
            sentMakeable = makeable.hashCode();
            var pages = Math.max(1, (makeable.size() + WorksPayloads.PAGE_SIZE - 1) / WorksPayloads.PAGE_SIZE);
            for (int page = 0; page < pages; page++)
            {
                var from = page * WorksPayloads.PAGE_SIZE;
                ServerPlayNetworking.send(player, new WorksPayloads.Makeable(containerId, page, pages,
                        List.copyOf(makeable.subList(from, Math.min(makeable.size(), from + WorksPayloads.PAGE_SIZE)))));
            }
        }

        var jobs = jobs();
        if (first || jobs.hashCode() != sentJobs)
        {
            sentJobs = jobs.hashCode();
            ServerPlayNetworking.send(player, jobs);
        }

        var roster = roster();
        if (first || roster.hashCode() != sentRoster)
        {
            sentRoster = roster.hashCode();
            ServerPlayNetworking.send(player, roster);
        }
    }

    /**
     * What the stations can make by name, then by name what the owner knows how to make but no station can now.
     */
    private static List<WorksPayloads.Offer> offers(WorksCatalogue catalogue)
    {
        var offers = new ArrayList<WorksPayloads.Offer>();
        catalogue.outputs().forEach(item -> offers.add(new WorksPayloads.Offer(item, -1, "")));
        catalogue.blocked().forEach((item, blocked) -> offers.add(new WorksPayloads.Offer(item, blocked.station().ordinal(), blocked.recipe())));
        var names = new java.util.HashMap<ItemVariant, String>();
        offers.forEach(offer -> names.put(offer.item(), offer.item().toStack().getHoverName().getString()));
        offers.sort(java.util.Comparator.comparing(WorksPayloads.Offer::isBlocked).thenComparing(offer -> names.get(offer.item())));
        return offers;
    }

    /**
     * What the forges lack for each recipe none of them can run, told of the forge nearest to running it.
     */
    private static java.util.Map<String, List<Component>> forgeLacks(java.util.Collection<ShatterForgeTile> forges)
    {
        var nearest = new java.util.HashMap<String, List<ForgeLack>>();
        for (var forge : forges)
            forge.lacks().forEach((recipe, lacks) -> nearest.merge(recipe.getId().toString(), lacks,
                    (held, other) -> ForgeLack.NEAREST_FIRST.compare(other, held) < 0 ? other : held));
        var told = new java.util.HashMap<String, List<Component>>();
        nearest.forEach((recipe, lacks) ->
        {
            if (!lacks.isEmpty())
                told.put(recipe, lacks.stream().map(ForgeFaultText::message).toList());
        });
        return told;
    }

    /**
     * What keeps the athanors served from each brew none of them can run: no alembic, or fewer crucibles than it has reagents.
     */
    private static java.util.Map<String, List<Component>> athanorLacks(java.util.Collection<AthanorTile> athanors)
    {
        var told = new java.util.HashMap<String, List<Component>>();
        if (athanors.isEmpty())
            return told;
        int crucibles = Stations.mostCrucibles(athanors);
        var recipes = new ArrayList<AthanorRecipe>(VoidHeartRecipes.ATHANOR_CATEGORY.getVanillaRecipes());
        recipes.addAll(VoidHeartRecipes.ATHANOR_CATEGORY.getRecipes());
        for (var recipe : recipes)
        {
            int needed = recipe.getReagents().size();
            if (crucibles >= needed)
                continue;
            told.put(recipe.getId().toString(), List.of(crucibles < 0 ? Component.translatable(MODID + ".works.athanor_no_alembic")
                    : Component.translatable(MODID + ".works.athanor_crucibles", crucibles, needed)));
        }
        return told;
    }

    /**
     * Each loaded Officiant serving the works shown, nearest first: its station, what it is doing, and for a forge what that build makes.
     */
    private WorksPayloads.Roster roster()
    {
        var scope = scope();
        var catalogue = catalogue();
        var stations = new ArrayList<WorksPayloads.Station>();
        var officiants = new ArrayList<>(scope.isCovenant() ? OfficiantTile.loadedFor(scope.id()) : OfficiantTile.loadedOf(owner));
        officiants.sort(java.util.Comparator.comparing((OfficiantTile officiant) -> officiant.getLevel() != player.level())
                .thenComparingDouble(officiant -> officiant.getBlockPos().distSqr(player.blockPosition())));
        // Several Officiants may serve one forge, each under a source pillar of its own
        var forges = new java.util.LinkedHashSet<ShatterForgeTile>();
        var athanors = new java.util.LinkedHashSet<AthanorTile>();
        for (var officiant : officiants)
        {
            var kind = officiant.stationKind();
            var forge = kind == StationKind.FORGE ? officiant.forge() : null;
            if (forge != null)
                forges.add(forge);
            var athanor = kind == StationKind.ATHANOR ? officiant.athanor() : null;
            if (athanor != null)
                athanors.add(athanor);
            var claim = officiant.getClaim();
            var making = "";
            if (claim != null)
            {
                var recipes = catalogue.byId(claim.recipe());
                making = recipes.isEmpty() ? claim.recipe() : recipes.getFirst().outputs().getFirst().item().toStack().getHoverName().getString();
            }
            int status = claim != null ? officiant.isLaying() ? WorksPayloads.Station.LAYING : WorksPayloads.Station.WORKING
                    : switch (officiant.energy())
                    {
                        case READY -> WorksPayloads.Station.IDLE;
                        case GATHERING -> WorksPayloads.Station.GATHERING;
                        case NO_FIELD -> WorksPayloads.Station.NO_FIELD;
                    };
            var makes = kind == StationKind.FORGE ? officiant.forgeRecipes().stream()
                    .map(recipe -> ItemVariant.of(recipe.getRecipeOutputs(net.minecraft.world.item.ItemStack.class).getFirst().getRaw())).distinct().toList()
                    : List.<ItemVariant>of();
            stations.add(new WorksPayloads.Station(officiant.getBlockPos(), kind == null ? -1 : kind.ordinal(), status, making, makes));
        }
        var lacks = forgeLacks(forges);
        lacks.putAll(athanorLacks(athanors));
        return new WorksPayloads.Roster(containerId, stations, lacks);
    }

    private WorksPayloads.Jobs jobs()
    {
        var works = WorksState.get(player.level().getServer()).works(scope());
        var jobs = new ArrayList<WorksPayloads.Job>();
        for (var job : works.queue().jobs())
            jobs.add(WorksPayloads.Job.of(job, works));
        var keeps = works.keeps().entrySet().stream().map(entry -> new WorksPayloads.Kept(entry.getKey(), entry.getValue())).toList();
        return new WorksPayloads.Jobs(containerId, jobs, keeps);
    }

    void plan(ItemVariant item, long count)
    {
        var hoard = hoard();
        var catalogue = catalogue();
        if (!catalogue.canOrder(item))
            return;
        // Planned against what the owner may draw on: their own hoard first, then the covenant's if they may
        var stock = Drawing.stock(player.level().getServer(), scope(), owner);
        if (stock == null)
            return;
        var plan = WorksPlan.plan(catalogue.lookupFor(item), stock.view(), item, Math.clamp(count, 1, WorksBalance.MAX_ORDER));
        var graph = WorksGraph.of(plan);
        var reserve = new java.util.LinkedHashMap<String, Long>();
        for (var aspect : graph.essence().keySet())
        {
            var key = net.minecraft.resources.Identifier.tryParse(aspect);
            var type = key == null ? null : net.voxelindustry.voidheart.common.content.essence.EssenceRegistry.ESSENCE_REGISTRY.getValue(key);
            reserve.put(aspect, type == null ? 0 : hoard.reserve().amountOf(type));
        }
        var choices = new ArrayList<WorksPayloads.Choice>();
        for (var node : graph.nodes())
        {
            var ways = catalogue.waysFor(node.item());
            if (ways.isChoice())
                choices.add(new WorksPayloads.Choice(node.item(), ways.ids().size(),
                        ways.setAside().stream().map(aside -> new WorksPayloads.Aside(aside.id(), aside.station().ordinal())).toList()));
        }
        var awaits = Optional.ofNullable(catalogue.awaited(item)).map(WorksSession::awaitLine);
        ServerPlayNetworking.send(player, new WorksPayloads.Plan(containerId, item, count, graph, reserve, choices, awaits));
    }

    private static Component awaitLine(WorksCatalogue.Awaited awaited)
    {
        return awaited.recipe().equals(GravenMarks.RECIPE) ? Component.translatable(MODID + ".works.awaits.graven_mark")
                : Component.translatable(MODID + ".works.awaits", awaited.catalyst().getHoverName());
    }

    /**
     * Sets aside the way a plan makes a kind, for good, or brings back the kind's way set aside last. The client asks for the plan again after.
     */
    void setWayAside(ItemVariant item, String recipe, boolean bringBack)
    {
        var server = player.level().getServer();
        var ways = catalogue().waysFor(item);
        if (ways.ids().isEmpty())
            return;
        var state = WorksState.get(server);
        var setAside = state.owner(owner).setAside();
        var turned = bringBack ? SetAside.bringBack(ways.ids(), setAside) : SetAside.setAside(ways.ids(), setAside, recipe);
        setAside.clear();
        setAside.addAll(turned);
        state.setDirty();
    }

    /**
     * @return whether the works the viewer saw when they acted are still those it shows: their scope may have turned since, as when the covenant's owner
     * stopped letting them draw or they were moved to another covenant, and an action meant for one queue must not land in another
     */
    private boolean shows(java.util.Optional<UUID> covenant)
    {
        if (shown().equals(covenant))
            return true;
        broadcast(true);
        return false;
    }

    void begin(java.util.Optional<UUID> covenant, ItemVariant item, long count)
    {
        if (!shows(covenant))
            return;
        WorksContent.order(player.level().getServer(), scope(), owner, item, Math.clamp(count, 1, WorksBalance.MAX_ORDER));
        broadcast(true);
    }

    void cancel(java.util.Optional<UUID> covenant, int job)
    {
        if (!shows(covenant))
            return;
        WorksContent.cancelAsked(player.level().getServer(), scope(), job, player.getUUID());
        broadcast(true);
    }

    /**
     * Turns it to the covenant's works or the owner's own, remembered for the next Reckoning they open.
     */
    void setScope(boolean covenant)
    {
        // Locked to their own works while they may not draw on the covenant's hoard
        if (covenant && !mayDraw())
            return;
        WorksState.get(player.level().getServer()).preferCovenant(owner, covenant);
        broadcast(true);
    }

    void keep(java.util.Optional<UUID> covenant, ItemVariant item, long level)
    {
        if (!shows(covenant))
            return;
        var scope = scope();
        var state = WorksState.get(player.level().getServer());
        var works = state.works(scope);
        if (level <= 0)
        {
            // The order the level placed goes with it, so keeping the item again never orders the same shortfall twice
            works.keeps().remove(item);
            works.keepers().remove(item);
            var job = works.keepJobs().remove(item);
            if (job != null)
                works.queue().cancel(job);
        }
        else if (catalogue().canOrder(item))
        {
            works.keeps().put(item, Math.min(level, WorksBalance.MAX_ORDER));
            // A covenant's level is ordered in the name of whoever set it last, with their research
            if (scope.isCovenant())
                works.keepers().put(item, owner);
        }
        state.setDirty();
        broadcast(true);
    }
}
