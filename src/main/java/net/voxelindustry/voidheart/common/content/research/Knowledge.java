package net.voxelindustry.voidheart.common.content.research;

import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Ties the knowledge of players to the running server: settles it as time passes, feeds it, and answers whether a recipe is still locked.
 */
public class Knowledge
{
    public static final ResourceKey<Registry<Research>> REGISTRY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "research"));

    private static final Map<TagKey<Item>, Double> ITEM_VALUES = Map.of(
            VoidHeartTags.KNOWLEDGE_FAINT, 2D,
            VoidHeartTags.KNOWLEDGE_LUCID, 5D,
            VoidHeartTags.KNOWLEDGE_PROFOUND, 15D,
            VoidHeartTags.KNOWLEDGE_TRANSCENDENT, 40D
    );

    /** The research standing alone over the eye, whose finishing turns the repository over onto the star. */
    public static final Identifier RUBICON = Identifier.fromNamespaceAndPath(MODID, "rubicon");

    private static final int SETTLE_INTERVAL = 20;

    /** What each player's client was last told of their finished research. */
    private static final Map<UUID, KnowledgePayloads.Unlocked> SENT_UNLOCKED = new HashMap<>();
    /** How near the repository a player sees its ring flare when a research finishes, and so needs no toast. */
    private static final double REPOSITORY_SIGHT = 16;

    public static void register()
    {
        DynamicRegistries.registerSynced(REGISTRY, Research.CODEC);
        ResearchAddition.register();
        Discoveries.register();
        UseBlockCallback.EVENT.register(KnowledgeRepositoryBlock::corruptLectern);
        UseBlockCallback.EVENT.register(KnowledgeRepositoryBlock::feedStack);
    }

    public static KnowledgeRules rules()
    {
        var config = VoidHeartConfig.get();
        return new KnowledgeRules(config.knowledgeBaseRate, config.knowledgeBaseCap, config.insightBaseCost, config.insightCostStep, config.voidLoomCut,
                config.cogitantLimit, config.meatProxyStrain, config.meatProxyLimit, config.meatProxyInsightsPerHour, config.resonancePerResearch,
                config.resonanceFloor, config.boundlessColumnLimit, new KnowledgeRules.Pace(config.feedRecoveryMinutes, config.varietyWindowMinutes,
                config.cogitantVarietyStep, config.cogitantVarietyMax, config.steadyMindPerResearch, config.outsideThoughtPerDiscovery, config.momentumStepMinutes,
                config.momentumPerStep, config.momentumSteps), config.knowledgeColumnLimit);
    }

    /** How far from a repository its columns count, in every direction. */
    public static int columnRadius()
    {
        return VoidHeartConfig.get().knowledgeColumnRadius;
    }

    /** Seconds of strained research a fresh Meat Proxy bears. */
    public static double proxySeconds()
    {
        return VoidHeartConfig.get().meatProxyMinutes * 60D;
    }

    /** Every research by its id, with what addons add to it, see {@link ResearchAddition}. */
    public static Map<Identifier, Research> tree(RegistryAccess registries)
    {
        var tree = new HashMap<Identifier, Research>();
        registries.lookupOrThrow(REGISTRY).listElements().forEach(holder -> tree.put(holder.key().identifier(), holder.value()));
        ResearchAddition.addTo(tree, ResearchAddition.all(registries).values());
        return tree;
    }

    public static PlayerKnowledge of(MinecraftServer server, UUID player)
    {
        var state = KnowledgeState.get(server);
        var data = state.of(player);
        attuneToHeart(server, player, data);
        refreshMates(server, player, data);
        var tree = tree(server.registryAccess());
        var online = server.getPlayerList().getPlayer(player);
        // Granted once the player is in and can be told, which also covers someone away since before the research existed
        var inherited = new ArrayList<Identifier>();
        if (online != null && online.connection.hasClientLoaded())
            inherited.addAll(ResearchMigration.grantAddedParents(data, tree.keySet()));
        // A moved recipe was usable before the move, so it stays usable for an owner away, such as at an altar they left working
        var moved = ResearchMigration.grantMoved(data, tree.keySet());
        if (online != null && online.connection.hasClientLoaded())
            inherited.addAll(moved);
        var finished = data.settle(server.overworld().getGameTime(), rules(), tree);
        state.setDirty();

        if (online != null)
        {
            inherited.forEach(id -> online.sendSystemMessage(Component.translatable(MODID + ".research.inherited", Component.translatable(Research.nameKey(id)))));
            finished.ifPresent(id -> announceFinished(online, data, tree, id));
        }
        return data;
    }

    /** The heart given to the void is the first step of attunement, also for players who gave it before attunement existed. */
    private static void attuneToHeart(MinecraftServer server, UUID player, PlayerKnowledge data)
    {
        if (data.getAttunement() >= 1 || server.getLevel(VoidHeart.VOID_WORLD_KEY) == null)
            return;
        if (VoidPocketState.getVoidPocketState(server.overworld()).hasPocket(player))
            data.attune(1);
    }

    /**
     * At the repository its own ring flares and the screen blooms the research, so a line and a sound are enough. Away from it the player gets a toast,
     * which brings its own sound.
     */
    private static void announceFinished(ServerPlayer player, PlayerKnowledge data, Map<Identifier, Research> tree, Identifier research)
    {
        Milestone.RESEARCH.reach(player);
        if (research.equals(RUBICON))
            Milestone.RUBICON.reach(player);
        // A research may teach litanies, which the player's client should know at once
        Litanies.tell(player);
        // Pages the research opens must be readable at once, at the repository or away
        STALE.add(player.getUUID());
        player.sendSystemMessage(Component.translatable(MODID + ".research.finished", Component.translatable(Research.nameKey(research))));
        var glyphs = data.glyphsOnlyFrom(research, tree);
        if (isAtRepository(player, data))
        {
            player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.5F, 1.2F);
            // The repository's screen does not name the glyphs, so they come at once in a toast of their own
            KnowledgePayloads.GlyphsGained.send(player, glyphs);
            return;
        }

        // Away, the research's toast brings its glyphs' toast after it
        boolean more = tree.entrySet().stream()
                .anyMatch(entry -> !data.getCompleted().contains(entry.getKey()) && data.isDiscoverable(entry.getValue()));
        if (ServerPlayNetworking.canSend(player, KnowledgePayloads.Finished.TYPE))
            ServerPlayNetworking.send(player, new KnowledgePayloads.Finished(research, more, glyphs));
    }

    /** Reading their own repository, or close enough to its block to see it flare. */
    static boolean isAtRepository(ServerPlayer player, PlayerKnowledge data)
    {
        if (player.containerMenu instanceof KnowledgeRepositoryMenu menu && menu.getVisiting() == null)
            return true;
        return data.getRepository()
                .filter(repository -> repository.dimension().equals(player.level().dimension()))
                .filter(repository -> repository.pos().closerToCenterThan(player.position(), REPOSITORY_SIGHT))
                .isPresent();
    }

    public static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % SETTLE_INTERVAL != 0)
            return;

        for (var player : server.getPlayerList().getPlayers())
        {
            var data = of(server, player.getUUID());
            notice(player, data);
            sendUnlocked(player, data);
            // Whoever visited the Underway before it taught this learns it too, wherever they stand now
            if (data.getDiscovered().contains(DiscoveryPlaces.UNDERWAY))
            {
                BlessedContraptionItem.learn(player, Blueprints.WIDE_COFFERS);
                BlessedContraptionItem.learn(player, Blueprints.IMPURE_REINCARNATION);
                BlessedContraptionItem.learn(player, Blueprints.REVERSE_FIELD_FOLD);
                BlessedContraptionItem.learn(player, Blueprints.CHTHONIAN_ARMOR);
                BlessedContraptionItem.learn(player, Blueprints.EMERGENCY_BACK_PORTAL);
            }
            // As above, for whoever walked the Daedalus before the Deities waited on it
            if (data.getDiscovered().contains(DiscoveryPlaces.DAEDALUS))
                BlessedContraptionItem.learn(player, Blueprints.HUNGER_BENEATH);
            // As above, for whoever stood on the Shores before they revealed what stands over the eye
            if (data.getDiscovered().contains(DiscoveryPlaces.SHORES))
                BlessedContraptionItem.learn(player, Blueprints.RUBICON);
            // Whoever saw the Precentor fall, now or before this waited on it
            if (!data.knowsBlueprint(Blueprints.ABYSS_WELL)
                && net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState.get(server).seen(player.getUUID(), net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim.PRECENTOR)
                && BlessedContraptionItem.learn(player, Blueprints.ABYSS_WELL))
                player.sendSystemMessage(Component.translatable(MODID + ".abyss_well.heard"));
            if (data.knowsBlueprint(Blueprints.ABYSS_WELL) && BlessedContraptionItem.learn(player, Blueprints.WORLDS_ADRIFT))
                player.sendSystemMessage(Component.translatable(MODID + ".worlds_adrift.seen"));
            // Whoever sets foot in the palatine halls, or did before the halls taught this
            if (!data.knowsBlueprint(Blueprints.KERNACIAN_SCORPION)
                && net.voxelindustry.voidheart.common.content.scorpion.Scorpions.knowsTheHalls(player)
                && BlessedContraptionItem.learn(player, Blueprints.KERNACIAN_SCORPION))
                player.sendSystemMessage(Component.translatable(MODID + ".kernacian_scorpion.found"));
            // Whoever saw a world hauled in, theirs or a mate's
            if (!data.knowsBlueprint(Blueprints.SHADOW_FLESH)
                && !net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds.hauls(server, player.getUUID()).lands().isEmpty()
                && BlessedContraptionItem.learn(player, Blueprints.SHADOW_FLESH))
                player.sendSystemMessage(Component.translatable(MODID + ".shadow_flesh.found"));
            if (data.knowsBlueprint(Blueprints.SHADOW_FLESH))
                BlessedContraptionItem.learn(player, Blueprints.FIRSTLIGHT_FLESH);
            // Whoever studied it before it waited on anything keeps it
            if (data.getCompleted().contains(Blueprints.PANTHEON))
                BlessedContraptionItem.learn(player, Blueprints.PANTHEON);
            // Whoever saw any of the pilgrims fall, as above
            if (!data.knowsBlueprint(Blueprints.AD_ASTRA)
                && net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState.get(server).seenMask(player.getUUID()) != 0
                && BlessedContraptionItem.learn(player, Blueprints.AD_ASTRA))
                player.sendSystemMessage(Component.translatable(MODID + ".ad_astra.heard"));
            DiscoveryPlaces.at(player).forEach(place ->
            {
                if (place.equals(DiscoveryPlaces.DAEDALUS) && BlessedContraptionItem.learn(player, Blueprints.HUNGER_BENEATH))
                    // In chat, since the Daedalus' own discovery notice takes the overlay on the same tick
                    player.sendSystemMessage(Component.translatable(MODID + ".hunger_beneath.heard"));
                Discoveries.visit(player, place);
                if (place.equals(DiscoveryPlaces.TEMPLE_BAY))
                    Milestone.TEMPLE_FOUND.reach(player);
                if (place.equals(DiscoveryPlaces.UNDERWAY) && !data.knowsBlueprint(Blueprints.HOARD_BAG)
                    && BlessedContraptionItem.learn(player, Blueprints.HOARD_BAG))
                    // In chat, since the Underway's own discovery notice takes the overlay on the same tick
                    player.sendSystemMessage(Component.translatable(MODID + ".hoard_bag.recalled"));
                if (place.equals(DiscoveryPlaces.SHORES) && BlessedContraptionItem.learn(player, Blueprints.RUBICON))
                    // In chat, since the Shores' own discovery notice takes the overlay on the same tick
                    player.sendSystemMessage(Component.translatable(MODID + ".rubicon.felt"));
                if (place.equals(DiscoveryPlaces.UNDERWAY))
                    net.voxelindustry.voidheart.common.content.sin.appetite.LoyalTools.find(player);
                if (place.equals(DiscoveryPlaces.UNDERWAY))
                    BlessedContraptionItem.learn(player, Blueprints.WIDE_COFFERS);
                if (place.equals(DiscoveryPlaces.UNDERWAY) && BlessedContraptionItem.learn(player, Blueprints.IMPURE_REINCARNATION))
                    player.sendSystemMessage(Component.translatable(MODID + ".impure_reincarnation.found"));
                if (place.equals(DiscoveryPlaces.UNDERWAY) && BlessedContraptionItem.learn(player, Blueprints.REVERSE_FIELD_FOLD))
                    player.sendSystemMessage(Component.translatable(MODID + ".reverse_field_fold.found"));
                if (place.equals(DiscoveryPlaces.UNDERWAY) && BlessedContraptionItem.learn(player, Blueprints.CHTHONIAN_ARMOR))
                    player.sendSystemMessage(Component.translatable(MODID + ".chthonian_armor.found"));
                if (place.equals(DiscoveryPlaces.UNDERWAY) && BlessedContraptionItem.learn(player, Blueprints.EMERGENCY_BACK_PORTAL))
                    player.sendSystemMessage(Component.translatable(MODID + ".emergency_back_portal.found"));
            });
            if (player.containerMenu instanceof KnowledgeRepositoryMenu)
            {
                sendSnapshot(player);
                // Who is online to invite changes as players come and go
                net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.send(player);
            }
            else if (READERS.contains(player.getUUID()) || STALE.contains(player.getUUID()))
                sendSnapshot(player);
        }
    }

    /** Players reading their research away from any repository, whose snapshot is kept current as if they stood at it. */
    private static final java.util.Set<UUID> READERS = new java.util.HashSet<>();
    /**
     * Players whose client holds a snapshot that is no longer theirs as it stands: a mate's tree they visited, or their own before a clue or a finished
     * research changed what they may read. Sent their own once, so pinned cards and pages read later are built from it.
     */
    private static final java.util.Set<UUID> STALE   = new java.util.HashSet<>();

    /** Opening the research screen away from a repository reads it, and nothing more: actions still need a repository's menu. */
    public static void setReading(ServerPlayer player, boolean open)
    {
        if (!open)
        {
            READERS.remove(player.getUUID());
            return;
        }
        READERS.add(player.getUUID());
        sendSnapshot(player);
    }

    public static boolean isReading(ServerPlayer player)
    {
        return READERS.contains(player.getUUID());
    }

    public static void forgetReader(UUID player)
    {
        READERS.remove(player);
        STALE.remove(player);
    }

    public static void clearReaders()
    {
        READERS.clear();
        STALE.clear();
    }

    /** Every recipe sheet an item page may show. They are the same for every player, and only change with the server's data. */
    public static void sendRecipes(ServerPlayer player)
    {
        sendRecipes(List.of(player), RecipeSheet.collect(player.level().getServer()));
    }

    public static void sendRecipes(java.util.Collection<ServerPlayer> players, List<RecipeSheet> sheets)
    {
        var payload = new KnowledgePayloads.Recipes(sheets);
        for (var player : players)
            if (ServerPlayNetworking.canSend(player, KnowledgePayloads.Recipes.TYPE))
                ServerPlayNetworking.send(player, payload);
    }

    /**
     * Remembers every item of the mod the player holds. One that is the clue of a research waiting in sight brings that research into reach, and the
     * player is told, without being told which.
     */
    private static void notice(ServerPlayer player, PlayerKnowledge data)
    {
        var inventory = player.getInventory();
        Map<Identifier, Research> tree = null;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty())
                continue;
            var item = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (data.getNoticed().contains(item))
                continue;
            if (tree == null)
                tree = tree(player.level().getServer().registryAccess());
            notice(player, data, tree, stack);
        }
    }

    /**
     * Remembers one held item: any of the mod's, and any other that a research takes as its clue. Told when it brings research into reach.
     */
    private static void notice(ServerPlayer player, PlayerKnowledge data, Map<Identifier, Research> tree, ItemStack stack)
    {
        var item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (data.getNoticed().contains(item) || !item.getNamespace().equals(MODID) && tree.values().stream().noneMatch(research -> research.guide().clues().contains(item)))
            return;

        var before = tree.values().stream().filter(data::isDiscoverable).count();
        data.notice(item);
        KnowledgeState.get(player.level().getServer()).setDirty();
        // Pages shade ingredients never found, so the client learns of each one found
        STALE.add(player.getUUID());
        if (tree.values().stream().filter(data::isDiscoverable).count() > before)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".research.clue_noticed", stack.getHoverName()));
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.6F, 0.8F);
        }
    }

    /**
     * Remembers a sign that is no item, such as the strata an armillary feels under its deepest bubbles, for a player who may be away. Told, when online,
     * once it brings research into reach.
     */
    public static void noticeSign(MinecraftServer server, UUID player, Identifier sign, Component where)
    {
        var state = KnowledgeState.get(server);
        var data = state.of(player);
        if (data.getNoticed().contains(sign))
            return;

        var tree = tree(server.registryAccess());
        var before = tree.values().stream().filter(data::isDiscoverable).count();
        data.notice(sign);
        state.setDirty();
        var online = server.getPlayerList().getPlayer(player);
        if (online != null)
            STALE.add(player);
        if (online != null && tree.values().stream().filter(data::isDiscoverable).count() > before)
        {
            online.sendOverlayMessage(Component.translatable(MODID + ".research.clue_noticed", where));
            online.level().playSound(null, online.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.6F, 0.8F);
        }
    }

    /**
     * What a player's mates already know, which costs them less, read again from the covenant and the mates' own research. Settles nothing, so it may be
     * called for an absent player.
     */
    public static void refreshMates(MinecraftServer server, UUID player, PlayerKnowledge data)
    {
        var state = KnowledgeState.get(server);
        var mateKnown = new java.util.HashSet<Identifier>();
        for (var mate : net.voxelindustry.voidheart.common.content.covenant.Covenants.matesOf(server, player))
            mateKnown.addAll(state.of(mate).getCompleted());
        data.setMateKnown(mateKnown);
    }

    /**
     * Tells the player's recipe viewer which research they finished, when it changed since last told.
     */
    static void sendUnlocked(ServerPlayer player, PlayerKnowledge data)
    {
        var unlocked = new KnowledgePayloads.Unlocked(VoidHeartConfig.get().researchGating, List.copyOf(new TreeSet<>(data.getCompleted())));
        if (unlocked.equals(SENT_UNLOCKED.get(player.getUUID())) || !ServerPlayNetworking.canSend(player, KnowledgePayloads.Unlocked.TYPE))
            return;
        SENT_UNLOCKED.put(player.getUUID(), unlocked);
        ServerPlayNetworking.send(player, unlocked);
    }

    public static void forgetUnlocked(UUID player)
    {
        SENT_UNLOCKED.remove(player);
    }

    public static void sendSnapshot(ServerPlayer player)
    {
        if (player.containerMenu instanceof KnowledgeRepositoryMenu menu && menu.getVisiting() != null)
        {
            if (net.voxelindustry.voidheart.common.content.covenant.Covenants.allied(player.level().getServer(), menu.getVisiting(), player.getUUID()))
                sendVisit(player, menu.getVisiting());
            else
                player.closeContainer();
            return;
        }

        var server = player.level().getServer();
        var data = of(server, player.getUUID());
        var tree = tree(server.registryAccess());
        var rules = rules();

        sendUnlocked(player, data);
        STALE.remove(player.getUUID());
        ServerPlayNetworking.send(player, KnowledgePayloads.Visit.NONE);
        ServerPlayNetworking.send(player, new KnowledgePayloads.Snapshot(
                data.getKnowledge(),
                data.cap(rules, tree),
                data.rate(rules, tree),
                data.getInsights(),
                new KnowledgePayloads.InsightInfo(data.insightCost(rules), rules.insightIncrement(data.insightCuts()), rules.resonancePerResearch(), rules.resonanceFloor(),
                        List.copyOf(data.getMateKnown()), data.getInsightProgress(), new HashMap<>(data.getAstras())),
                data.getActive(),
                new HashMap<>(data.getProgress()),
                List.copyOf(data.getRevealed()),
                List.copyOf(data.getCompleted()),
                new HashMap<>(data.getFed()),
                new KnowledgePayloads.ColumnInfo(data.getColumns(), data.columnCapacity(tree), columnRadius(), data.countedBoundless(rules), data.boundlessCapacity(tree),
                        rules.boundlessColumns(), data.columnLimit(rules, tree)),
                new KnowledgePayloads.UpgradeInfo(data.getAttunement(), data.tolerance(), Strain.alive(data.getProxies()), rules.proxyStrain(),
                        data.getCogitants(), rules.cogitants(), data.cogitantRate(tree), data.hasLoom(), rules.proxies(), rules.proxyInsightsPerHour(),
                        KnowledgePayloads.PaceInfo.of(data, rules, tree)),
                List.copyOf(data.getBlueprints()),
                new KnowledgePayloads.FoundInfo(List.copyOf(data.getDiscovered()), List.copyOf(data.getNoticed()))));
        ServerPlayNetworking.send(player, new KnowledgePayloads.LearnedGlyphs(List.copyOf(data.getGlyphs())));
    }

    /**
     * A covenant mate reading the owner's repository sees it only as far as their own research reaches: what they finished themselves and what lies one
     * step beyond. What the owner revealed or finished further out is told only as veiled, a dark shape on the map. They hold nothing of the owner's
     * insights, and nothing they feed or discover shows.
     */
    private static void sendVisit(ServerPlayer player, UUID owner)
    {
        STALE.add(player.getUUID());
        var server = player.level().getServer();
        var data = of(server, owner);
        var reader = of(server, player.getUUID());
        var tree = tree(server.registryAccess());
        var rules = rules();

        var reach = new java.util.LinkedHashSet<Identifier>();
        tree.forEach((id, research) ->
        {
            if (reader.getCompleted().contains(id) || reader.isDiscoverable(research))
                reach.add(id);
        });
        var veiled = new java.util.ArrayList<Identifier>();
        for (var id : tree.keySet())
        {
            if (!reach.contains(id) && (data.getCompleted().contains(id) || data.getRevealed().contains(id)))
                veiled.add(id);
        }
        var progress = new HashMap<Identifier, Double>();
        data.getProgress().forEach((id, done) ->
        {
            if (reach.contains(id))
                progress.put(id, done);
        });

        ServerPlayNetworking.send(player, new KnowledgePayloads.Visit(true, nameOf(server, owner), List.copyOf(reach), veiled));
        ServerPlayNetworking.send(player, new KnowledgePayloads.Snapshot(
                data.getKnowledge(),
                data.cap(rules, tree),
                data.rate(rules, tree),
                0,
                new KnowledgePayloads.InsightInfo(data.insightCost(rules), rules.insightIncrement(data.insightCuts()), rules.resonancePerResearch(), rules.resonanceFloor(),
                        List.copyOf(data.getMateKnown()), 0, Map.of()),
                data.getActive().filter(reach::contains),
                progress,
                data.getRevealed().stream().filter(reach::contains).toList(),
                data.getCompleted().stream().filter(reach::contains).toList(),
                Map.of(),
                new KnowledgePayloads.ColumnInfo(data.getColumns(), data.columnCapacity(tree), columnRadius(), data.countedBoundless(rules), data.boundlessCapacity(tree),
                        rules.boundlessColumns(), data.columnLimit(rules, tree)),
                new KnowledgePayloads.UpgradeInfo(data.getAttunement(), data.tolerance(), Strain.alive(data.getProxies()), rules.proxyStrain(),
                        data.getCogitants(), rules.cogitants(), data.cogitantRate(tree), data.hasLoom(), rules.proxies(), rules.proxyInsightsPerHour(),
                        KnowledgePayloads.PaceInfo.of(data, rules, tree)),
                List.copyOf(reader.getBlueprints()),
                new KnowledgePayloads.FoundInfo(List.of(), List.copyOf(reader.getNoticed()))));
    }

    private static String nameOf(MinecraftServer server, UUID player)
    {
        var online = server.getPlayerList().getPlayer(player);
        if (online != null)
            return online.getScoreboardName();
        return server.services().nameToIdCache().get(player).map(net.minecraft.server.players.NameAndId::name).orElse("");
    }

    public static void bind(MinecraftServer server, UUID player, GlobalPos repository)
    {
        // Settled first, so that the time spent unbound does not count as time at the new rate
        of(server, player).bind(Optional.of(repository));
        KnowledgeState.get(server).setDirty();
    }

    public static void unbind(MinecraftServer server, UUID player, GlobalPos repository)
    {
        var data = of(server, player);
        if (data.getRepository().filter(repository::equals).isPresent())
        {
            data.bind(Optional.empty());
            KnowledgeState.get(server).setDirty();
        }
    }

    /**
     * Called by a repository for its owner, and ignored unless that owner is bound to it.
     */
    public static void reportColumns(MinecraftServer server, UUID player, GlobalPos repository, int columns, int boundless)
    {
        var state = KnowledgeState.get(server);
        var data = state.of(player);
        if (data.getColumns() == columns && data.getBoundlessColumns() == boundless || data.getRepository().filter(repository::equals).isEmpty())
            return;

        // Settled first, so that the time already passed does not count with the new capacity
        of(server, player);
        data.setColumns(columns);
        data.setBoundlessColumns(boundless);
        state.setDirty();
    }

    /**
     * Called by a repository for its owner with what else stands around it, and ignored unless that owner is bound to it.
     *
     * @return what each Meat Proxy found has left once the wear of research is applied, empty when ignored
     */
    public static Map<UUID, Double> reportUpgrades(MinecraftServer server, UUID player, GlobalPos repository, int cogitants, boolean loom, Map<UUID, Double> proxies)
    {
        var state = KnowledgeState.get(server);
        var data = state.of(player);
        if (data.getRepository().filter(repository::equals).isEmpty())
            return Map.of();

        // Settled first, so that the time already passed counts with what stood there then
        of(server, player);
        data.setUpgrades(cogitants, loom);
        // A loom lowers the price of the next insight, which what was already poured may now pay
        data.distil(0, rules());
        var left = data.reportProxies(proxies);
        state.setDirty();
        return left;
    }

    /** @return whether that raised the attunement of the player */
    public static boolean attune(MinecraftServer server, UUID player, int level)
    {
        var data = of(server, player);
        if (!data.attune(level))
            return false;
        KnowledgeState.get(server).setDirty();
        return true;
    }

    public static double valueOf(ItemStack stack)
    {
        return ITEM_VALUES.entrySet().stream()
                .filter(entry -> stack.is(entry.getKey()))
                .mapToDouble(Map.Entry::getValue)
                .max()
                .orElse(0);
    }

    /**
     * Feeds a single item of the held stack, or while sneaking as many of it as still give something and fit, stopping at the first that would be wasted.
     *
     * @return whether any was taken
     */
    public static boolean feed(ServerPlayer player, ItemStack stack)
    {
        var server = player.level().getServer();
        var data = of(server, player.getUUID());
        // Fed before the next look through the inventory, a clue must still count as held
        notice(player, data, tree(server.registryAccess()), stack);
        var item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var name = stack.getHoverName();
        double value = valueOf(stack);
        double before = data.getKnowledge();
        double cap = data.cap(rules(), tree(server.registryAccess()));

        int taken = 0;
        var result = PlayerKnowledge.Feed.ACCEPTED;
        while (!stack.isEmpty() && (taken == 0 || player.isShiftKeyDown()))
        {
            result = data.feed(item, value, cap);
            if (result != PlayerKnowledge.Feed.ACCEPTED)
                break;
            stack.consume(1, player);
            taken++;
        }

        switch (taken > 0 ? PlayerKnowledge.Feed.ACCEPTED : result)
        {
            case EXHAUSTED ->
            {
                player.sendOverlayMessage(Component.translatable(MODID + ".knowledge.exhausted", name));
                return false;
            }
            case FULL ->
            {
                player.sendOverlayMessage(Component.translatable(MODID + ".knowledge.full"));
                return false;
            }
            case ACCEPTED ->
            {
                player.sendOverlayMessage(Component.translatable(MODID + ".knowledge.gained", String.format("%.1f", data.getKnowledge() - before), name));
                KnowledgeState.get(server).setDirty();
                sendSnapshot(player);

                var level = player.level();
                level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.3F);
                level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1, player.getZ(), 12, 0.4, 0.4, 0.4, 0.5);
                return true;
            }
        }
        return false;
    }

    /**
     * The research that names a recipe, whether or not locks are turned on.
     */
    static Optional<Identifier> researchNaming(RegistryAccess registries, Identifier recipe)
    {
        return tree(registries).entrySet().stream()
                .filter(entry -> entry.getValue().recipes().contains(recipe))
                .map(Map.Entry::getKey)
                .sorted()
                .findFirst();
    }

    /**
     * The research a recipe waits for. Recipes no research names stay free.
     */
    public static Optional<Identifier> lockOf(RegistryAccess registries, Identifier recipe)
    {
        if (!VoidHeartConfig.get().researchGating)
            return Optional.empty();

        return tree(registries).entrySet().stream()
                .filter(entry -> entry.getValue().recipes().contains(recipe))
                .map(Map.Entry::getKey)
                .sorted()
                .findFirst();
    }

    /**
     * Whether the player may use a recipe, telling them what is missing when not.
     */
    public static boolean canUse(ServerPlayer player, Identifier recipe)
    {
        var server = player.level().getServer();
        if (canUse(server, player.getUUID(), recipe))
            return true;

        lockOf(server.registryAccess(), recipe).ifPresent(lock ->
                player.sendOverlayMessage(Component.translatable(MODID + ".research.locked", Component.translatable(Research.nameKey(lock)))));
        return false;
    }

    /**
     * Whether work done in a player's name, such as a rite they set out, may use a recipe, whether or not they are online.
     */
    public static boolean canUse(MinecraftServer server, UUID player, Identifier recipe)
    {
        var lock = lockOf(server.registryAccess(), recipe);
        return lock.isEmpty() || of(server, player).getCompleted().contains(lock.get());
    }

    /**
     * Whether a player finished a research, always true while research gating is off.
     */
    public static boolean hasCompleted(MinecraftServer server, UUID player, Identifier research)
    {
        return !VoidHeartConfig.get().researchGating || of(server, player).getCompleted().contains(research);
    }

    /**
     * For crafting nobody in particular asked for, such as a crafter fed by hoppers: it never knows a locked recipe.
     */
    public static boolean isLocked(ServerLevel level, Identifier recipe)
    {
        return lockOf(level.registryAccess(), recipe).isPresent();
    }
}
