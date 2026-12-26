package net.voxelindustry.voidheart.common.config;

import dev.isxander.yacl3.config.v2.api.ConfigClassHandler;
import dev.isxander.yacl3.config.v2.api.SerialEntry;
import dev.isxander.yacl3.config.v2.api.autogen.AutoGen;
import dev.isxander.yacl3.config.v2.api.autogen.FloatSlider;
import dev.isxander.yacl3.config.v2.api.autogen.IntSlider;
import dev.isxander.yacl3.config.v2.api.autogen.TickBox;
import dev.isxander.yacl3.config.v2.api.serializer.GsonConfigSerializerBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartConfig
{
    private static final int CONFIG_VERSION = 3;

    public static final ConfigClassHandler<VoidHeartConfig> HANDLER = ConfigClassHandler.createBuilder(VoidHeartConfig.class)
            .id(Identifier.fromNamespaceAndPath(MODID, "config"))
            .serializer(config -> GsonConfigSerializerBuilder.create(config)
                    .setPath(FabricLoader.getInstance().getConfigDir().resolve(MODID + ".json5"))
                    .setJson5(true)
                    .build())
            .build();

    private static final String LEY_LINES = "ley_lines";
    private static final String OCULUS_TABLE = "oculus_table";
    private static final String BEHOLDER = "beholder";
    private static final String SHOULDER_EYE = "shoulder_eye";
    private static final String AVENGING_REACH = "avenging_reach";
    private static final String KLEIN_STAR = "klein_star";
    private static final String RESEARCH = "research";
    private static final String ARMILLARY = "armillary";

    @AutoGen(category = LEY_LINES)
    @TickBox
    @SerialEntry(value = "ley_line_travel_anchor_generate", comment = "Generate Old Anchors on well connected ley nodes")
    public boolean leyLineTravelAnchorGenerate = true;

    @AutoGen(category = LEY_LINES)
    @FloatSlider(min = 0, max = 1, step = 0.05F, format = "%.2f")
    @SerialEntry(value = "ley_line_travel_anchor_dormant_rate", comment = "Rate of Old Anchors found dormant, from 0 to 1")
    public float leyLineTravelAnchorInactiveRate = 0.8F;

    @AutoGen(category = LEY_LINES)
    @TickBox
    @SerialEntry(value = "ley_menhirs_generate", comment = "Raise standing stones on seared ground along ley lines in newly generated land")
    public boolean leyMenhirsGenerate = true;

    @AutoGen(category = OCULUS_TABLE)
    @IntSlider(min = 16, max = 512, step = 16)
    @SerialEntry(value = "oculus_table_follow_range", comment = "Horizontal distance from an Oculus Table within which players can be followed")
    public int oculusTableFollowRange = 128;

    @AutoGen(category = OCULUS_TABLE)
    @IntSlider(min = 0, max = 64, step = 4)
    @SerialEntry(value = "oculus_table_sight_range", comment = "Horizontal distance around an Oculus Table it sees by itself, at low resolution")
    public int oculusTableSightRange = 16;

    @AutoGen(category = OCULUS_TABLE)
    @IntSlider(min = 0, max = 30, step = 1)
    @SerialEntry(value = "oculus_table_mixed_seconds", comment = "Seconds an Oculus Table following a player shows both the surface and the hollows before settling on one, as they go under cover or come out")
    public int oculusTableMixedSeconds = 4;

    @AutoGen(category = BEHOLDER)
    @IntSlider(min = 16, max = 256, step = 8)
    @SerialEntry(value = "beholder_low_range", comment = "Horizontal distance within which a Beholder sees land and anonymous entities")
    public int beholderLowRange = 64;

    @AutoGen(category = BEHOLDER)
    @IntSlider(min = 8, max = 256, step = 8)
    @SerialEntry(value = "beholder_high_range", comment = "Horizontal distance within which a Beholder makes out player names and mob types")
    public int beholderHighRange = 32;

    @AutoGen(category = SHOULDER_EYE)
    @FloatSlider(min = 0, max = 20, step = 0.5F, format = "%.1f")
    @SerialEntry(value = "shoulder_eye_beam_damage", comment = "Damage dealt by each beam of a Shoulder Eye")
    public float shoulderEyeBeamDamage = 4;

    @AutoGen(category = SHOULDER_EYE)
    @IntSlider(min = 4, max = 32, step = 1)
    @SerialEntry(value = "shoulder_eye_range", comment = "Distance from its owner within which a Shoulder Eye fires at enemies")
    public int shoulderEyeRange = 16;

    @AutoGen(category = SHOULDER_EYE)
    @IntSlider(min = 5, max = 600, step = 5)
    @SerialEntry(value = "shoulder_eye_regen_seconds", comment = "Seconds a slain Shoulder Eye takes to grow back before returning to its owner")
    public int shoulderEyeRegenSeconds = 60;

    @AutoGen(category = AVENGING_REACH)
    @FloatSlider(min = 0, max = 20, step = 0.5F, format = "%.1f")
    @SerialEntry(value = "avenging_reach_damage", comment = "Damage dealt by each void arm of the Avenging Reach, an iron sword's by default")
    public float avengingReachDamage = 6;

    @AutoGen(category = AVENGING_REACH)
    @FloatSlider(min = 0.5F, max = 30, step = 0.5F, format = "%.1f")
    @SerialEntry(value = "avenging_reach_cooldown_seconds", comment = "Seconds each void arm of the Avenging Reach takes to recharge after striking")
    public float avengingReachCooldownSeconds = 3;

    @AutoGen(category = AVENGING_REACH)
    @FloatSlider(min = 0, max = 3, step = 0.1F, format = "%.1f")
    @SerialEntry(value = "avenging_reach_knockback", comment = "How far a void arm of the Avenging Reach throws back what it strikes, on top of the knockback of any hit")
    public float avengingReachKnockback = 0.6F;

    @AutoGen(category = KLEIN_STAR)
    @FloatSlider(min = 0, max = 200, step = 1, format = "%.0f")
    @SerialEntry(value = "klein_star_damage", comment = "Damage a Klein Star deals at the middle of its blast, falling to half at its edge")
    public float kleinStarDamage = 60;

    @AutoGen(category = KLEIN_STAR)
    @FloatSlider(min = 2, max = 12, step = 0.5F, format = "%.1f")
    @SerialEntry(value = "klein_star_radius", comment = "Blocks a Klein Star's blast reaches, and within which it lights the blocks facing it")
    public float kleinStarRadius = 6;

    @AutoGen(category = KLEIN_STAR)
    @FloatSlider(min = 0, max = 120, step = 1, format = "%.0f")
    @SerialEntry(value = "klein_star_cooldown_seconds", comment = "Seconds before another Klein Star can be called")
    public float kleinStarCooldownSeconds = 10;

    @AutoGen(category = KLEIN_STAR)
    @IntSlider(min = 0, max = 4000, step = 50)
    @SerialEntry(value = "klein_star_contravoid_cost", comment = "Contravoid each Klein Star burns. A Rune Staff holding the litany keeps twelve stars' worth")
    public int kleinStarContravoidCost = 500;

    @AutoGen(category = RESEARCH)
    @TickBox
    @SerialEntry(value = "research_gating", comment = "Refuse the recipes named by research until that research is done")
    public boolean researchGating = true;

    @AutoGen(category = RESEARCH)
    @TickBox
    @SerialEntry(value = "research_read_hint", comment = "Remind, at the foot of the tooltip of each item the research describes, which key reads its page")
    public boolean researchReadHint = true;

    @SerialEntry(value = "research_pinned_page", comment = "The item whose research page is pinned to the screen, set from the page itself, empty for none")
    public String researchPinnedPage = "";

    @SerialEntry(value = "research_pinned_litany", comment = "The litany whose research page is pinned to the screen, set from the page itself, empty for none")
    public String researchPinnedLitany = "";

    @SerialEntry(value = "research_pinned_guide", comment = "The research guide pinned to the screen, set from the guide itself, empty for none")
    public String researchPinnedGuide = "";

    @SerialEntry(value = "research_pinned_pattern", comment = "The rune pattern pinned to the screen, set at the Graving Table or from its research, empty for none")
    public String researchPinnedPattern = "";

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0.01F, max = 5, step = 0.01F, format = "%.2f")
    @SerialEntry(value = "knowledge_base_rate", comment = "Knowledge per second a repository gathers, before research")
    public float knowledgeBaseRate = 0.1F;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 10, max = 1000, step = 10)
    @SerialEntry(value = "knowledge_base_cap", comment = "Knowledge a player can hold, before research")
    public int knowledgeBaseCap = 30;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 2, max = 16, step = 1)
    @SerialEntry(value = "knowledge_column_radius", comment = "How many blocks from a repository, in every direction, its Knowledge Columns count")
    public int knowledgeColumnRadius = 8;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 0, max = 256, step = 1)
    @SerialEntry(value = "knowledge_column_limit", comment = "How many plain Knowledge Columns around a repository count at most; 0 leaves it to the archives researched")
    public int knowledgeColumnLimit = 0;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 1, max = 100, step = 1, format = "%.0f")
    @SerialEntry(value = "insight_base_cost", comment = "Knowledge the first insight costs")
    public float insightBaseCost = 10;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 2, step = 0.01F, format = "%.2f")
    @SerialEntry(value = "insight_cost_step", comment = "Share of the first insight's price each insight bought adds to the next, so prices climb in a straight line")
    public float insightCostStep = 0.4F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 1, step = 0.01F, format = "%.2f")
    @SerialEntry(value = "knowledge_first_tablet_chance", comment = "Chance for a broken monolith block to drop a Knowledge Tablet, until the player has held one")
    public float knowledgeFirstTabletChance = 0.3F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 1, step = 0.01F, format = "%.2f")
    @SerialEntry(value = "knowledge_tablet_chance", comment = "Chance for a broken monolith block to drop a Knowledge Tablet, once the player has held one")
    public float knowledgeTabletChance = 0.05F;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 0, max = 64, step = 1)
    @SerialEntry(value = "cogitant_limit", comment = "How many Cogitants around a repository count at most")
    public int cogitantLimit = 12;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 1, step = 0.01F, format = "%.2f")
    @SerialEntry(value = "void_loom_cut", comment = "Share of the growth of insight prices a Void Loom takes away")
    public float voidLoomCut = 0.25F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 0.2F, step = 0.005F, format = "%.3f")
    @SerialEntry(value = "resonance_per_research", comment = "Share of a research's insight price each finished research of its constellation takes away")
    public float resonancePerResearch = 0.04F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 1, step = 0.05F, format = "%.2f")
    @SerialEntry(value = "resonance_floor", comment = "Share of its insight price a research never falls below, however much of its constellation is finished")
    public float resonanceFloor = 0.5F;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 0, max = 1000, step = 10)
    @SerialEntry(value = "discovery_knowledge_per_worth", comment = "Knowledge a discovery pays for each insight it is worth, on top of the insights. Overworld discoveries pay insights alone")
    public int discoveryKnowledgePerWorth = 200;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 0, max = 16, step = 1)
    @SerialEntry(value = "boundless_column_limit", comment = "How many boundless Knowledge Columns around a repository count at most")
    public int boundlessColumnLimit = 4;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 1, max = 50, step = 1)
    @SerialEntry(value = "meat_proxy_strain", comment = "Strain each Meat Proxy bears for its owner")
    public int meatProxyStrain = 10;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 1, max = 240, step = 1)
    @SerialEntry(value = "meat_proxy_minutes", comment = "Minutes of research a Meat Proxy bears strain for before it gives out")
    public int meatProxyMinutes = 40;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 0, max = 12, step = 1)
    @SerialEntry(value = "meat_proxy_limit", comment = "How many Meat Proxies around a repository count at most")
    public int meatProxyLimit = 3;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 10, step = 0.1F, format = "%.1f")
    @SerialEntry(value = "meat_proxy_insights_per_hour", comment = "Insights each counted Meat Proxy makes in an hour")
    public float meatProxyInsightsPerHour = 1.5F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 1, max = 600, step = 1, format = "%.0f")
    @SerialEntry(value = "feed_recovery_minutes", comment = "Minutes of play time for something fed to the repository to recover one step of what it gives")
    public float feedRecoveryMinutes = 40F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 10, max = 1440, step = 10, format = "%.0f")
    @SerialEntry(value = "variety_window_minutes", comment = "Minutes of play time the different things fed count toward the variety Cogitants think on")
    public float varietyWindowMinutes = 360F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 1, step = 0.01F, format = "%.2f")
    @SerialEntry(value = "cogitant_variety_step", comment = "Share each different thing fed within the window adds to what a Cogitant gathers")
    public float cogitantVarietyStep = 0.1F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 10, step = 0.1F, format = "%.1f")
    @SerialEntry(value = "cogitant_variety_max", comment = "Most that variety adds to what a Cogitant gathers, as a share of its rate")
    public float cogitantVarietyMax = 2F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 0.1F, step = 0.001F, format = "%.3f")
    @SerialEntry(value = "steady_mind_per_research", comment = "Share of all knowledge gathered that Steady Mind adds for each finished research")
    public float steadyMindPerResearch = 0.015F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 0.1F, step = 0.001F, format = "%.3f")
    @SerialEntry(value = "outside_thought_per_discovery", comment = "Share of all knowledge gathered that Thought from Outside adds for each discovery made")
    public float outsideThoughtPerDiscovery = 0.01F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 1, max = 120, step = 1, format = "%.0f")
    @SerialEntry(value = "momentum_step_minutes", comment = "Minutes of play time a research must run for its momentum to rise one step")
    public float momentumStepMinutes = 15F;

    @AutoGen(category = RESEARCH)
    @FloatSlider(min = 0, max = 1, step = 0.01F, format = "%.2f")
    @SerialEntry(value = "momentum_per_step", comment = "Share of progress speed each step of momentum adds")
    public float momentumPerStep = 0.1F;

    @AutoGen(category = RESEARCH)
    @IntSlider(min = 0, max = 10, step = 1)
    @SerialEntry(value = "momentum_steps", comment = "Most steps momentum rises to")
    public int momentumSteps = 3;

    /** Which changes of defaults a saved file has been brought through, so a default that moved also moves in files still holding the old one. */
    @SerialEntry(value = "config_version", comment = "Which default changes this file has been brought through, leave it be")
    public int configVersion = 0;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 60, step = 1)
    @SerialEntry(value = "armillary_scan_minutes", comment = "Minutes an armillary takes to find each new bubble, while its chunk is loaded")
    public int armillaryScanMinutes = 5;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 10, step = 1)
    @SerialEntry(value = "armillary_max_bubbles", comment = "How many bubbles an armillary can hold on its chart at once")
    public int armillaryMaxBubbles = 5;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 240, step = 1)
    @SerialEntry(value = "armillary_bubble_fade_minutes", comment = "Minutes a bubble nobody targets stays on the chart")
    public int armillaryBubbleFadeMinutes = 30;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 60, step = 1)
    @SerialEntry(value = "armillary_search_min_minutes", comment = "Minutes the search for a path takes at the shallowest depth")
    public int armillarySearchMinMinutes = 2;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 60, step = 1)
    @SerialEntry(value = "armillary_search_max_minutes", comment = "Minutes the search for a path takes at the deepest depth")
    public int armillarySearchMaxMinutes = 8;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 240, step = 1)
    @SerialEntry(value = "armillary_connection_min_minutes", comment = "Minutes a connection to the smallest, shallowest dungeon holds; larger and deeper ones hold longer, and each newcomer after the first shortens it")
    public int armillaryConnectionMinMinutes = 12;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 240, step = 1)
    @SerialEntry(value = "armillary_connection_max_minutes", comment = "Minutes a connection to the largest, deepest dungeon holds")
    public int armillaryConnectionMaxMinutes = 30;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 10, step = 1)
    @SerialEntry(value = "armillary_openings_per_depth", comment = "Bubbles a player must open at the deepest depth their armillaries reach before they feel the next one, and past the deepest, the Daedalus")
    public int armillaryOpeningsPerDepth = 2;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 60, step = 1)
    @SerialEntry(value = "armillary_daedalus_search_minutes", comment = "Minutes the search for a path down to the Daedalus takes")
    public int armillaryDaedalusSearchMinutes = 10;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 0, max = 64, step = 1)
    @SerialEntry(value = "armillary_daedalus_pearls", comment = "Void pearls it takes to open the way into the Daedalus")
    public int armillaryDaedalusPearls = 8;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 1, max = 60, step = 1)
    @SerialEntry(value = "armillary_shores_search_minutes", comment = "Minutes the search for a path down to the Shores takes")
    public int armillaryShoresSearchMinutes = 10;

    @AutoGen(category = ARMILLARY)
    @IntSlider(min = 0, max = 64, step = 1)
    @SerialEntry(value = "armillary_shores_pearls", comment = "Void pearls it takes to open the way onto the Shores")
    public int armillaryShoresPearls = 12;

    @AutoGen(category = ARMILLARY)
    @TickBox
    @SerialEntry(value = "armillary_camera_shake", comment = "Shake the camera while a connection collapses")
    public boolean armillaryCameraShake = true;

    /**
     * Brings a saved file through the default changes it has not seen yet. A value someone set themselves is left as it is: only the old default moves.
     */
    private static void migrate()
    {
        var config = get();
        if (config.configVersion >= CONFIG_VERSION)
            return;
        // Version 1: Meat Proxies think slower, so the whole research tree is paced by play rather than by waiting
        if (config.configVersion < 1 && config.meatProxyInsightsPerHour == 2)
            config.meatProxyInsightsPerHour = 1.5F;
        // Version 2: connections hold by their bubble's size and depth, from the smallest and shallowest to the largest and deepest
        if (config.configVersion < 2 && config.armillaryConnectionMinMinutes == 30)
            config.armillaryConnectionMinMinutes = 12;
        if (config.configVersion < 2 && config.armillaryConnectionMaxMinutes == 40)
            config.armillaryConnectionMaxMinutes = 30;
        // Version 3: the Klein Star passes armour, and strikes hard enough to matter against the Daedalus' garrisons
        if (config.configVersion < 3 && config.kleinStarDamage == 40)
            config.kleinStarDamage = 60;
        config.configVersion = CONFIG_VERSION;
        HANDLER.save();
    }

    public static void load()
    {
        HANDLER.load();
        migrate();
        get().knowledgeBaseRate = Mth.clamp(get().knowledgeBaseRate, 0.01F, 5);
        get().knowledgeBaseCap = Mth.clamp(get().knowledgeBaseCap, 10, 1000);
        get().knowledgeColumnRadius = Mth.clamp(get().knowledgeColumnRadius, 2, 16);
        get().insightBaseCost = Mth.clamp(get().insightBaseCost, 1, 100);
        get().insightCostStep = Mth.clamp(get().insightCostStep, 0, 2);
        get().knowledgeFirstTabletChance = Mth.clamp(get().knowledgeFirstTabletChance, 0, 1);
        get().knowledgeTabletChance = Mth.clamp(get().knowledgeTabletChance, 0, 1);
        get().cogitantLimit = Mth.clamp(get().cogitantLimit, 0, 64);
        get().voidLoomCut = Mth.clamp(get().voidLoomCut, 0, 1);
        get().resonancePerResearch = Mth.clamp(get().resonancePerResearch, 0, 0.2F);
        get().resonanceFloor = Mth.clamp(get().resonanceFloor, 0, 1);
        get().discoveryKnowledgePerWorth = Mth.clamp(get().discoveryKnowledgePerWorth, 0, 1000);
        get().boundlessColumnLimit = Mth.clamp(get().boundlessColumnLimit, 0, 16);
        get().meatProxyStrain = Mth.clamp(get().meatProxyStrain, 1, 50);
        get().meatProxyMinutes = Mth.clamp(get().meatProxyMinutes, 1, 240);
        get().meatProxyLimit = Mth.clamp(get().meatProxyLimit, 0, 12);
        get().meatProxyInsightsPerHour = Mth.clamp(get().meatProxyInsightsPerHour, 0, 10);
        get().knowledgeColumnLimit = Mth.clamp(get().knowledgeColumnLimit, 0, 256);
        get().feedRecoveryMinutes = Mth.clamp(get().feedRecoveryMinutes, 1F, 600F);
        get().varietyWindowMinutes = Mth.clamp(get().varietyWindowMinutes, 10F, 1440F);
        get().cogitantVarietyStep = Mth.clamp(get().cogitantVarietyStep, 0F, 1F);
        get().cogitantVarietyMax = Mth.clamp(get().cogitantVarietyMax, 0F, 10F);
        get().steadyMindPerResearch = Mth.clamp(get().steadyMindPerResearch, 0F, 0.1F);
        get().outsideThoughtPerDiscovery = Mth.clamp(get().outsideThoughtPerDiscovery, 0F, 0.1F);
        get().momentumStepMinutes = Mth.clamp(get().momentumStepMinutes, 1F, 120F);
        get().momentumPerStep = Mth.clamp(get().momentumPerStep, 0F, 1F);
        get().momentumSteps = Mth.clamp(get().momentumSteps, 0, 10);
        get().armillaryScanMinutes = Mth.clamp(get().armillaryScanMinutes, 1, 60);
        get().armillaryMaxBubbles = Mth.clamp(get().armillaryMaxBubbles, 1, 10);
        get().armillaryBubbleFadeMinutes = Mth.clamp(get().armillaryBubbleFadeMinutes, 1, 240);
        get().armillarySearchMinMinutes = Mth.clamp(get().armillarySearchMinMinutes, 1, 60);
        get().armillarySearchMaxMinutes = Mth.clamp(get().armillarySearchMaxMinutes, 1, 60);
        get().armillaryConnectionMinMinutes = Mth.clamp(get().armillaryConnectionMinMinutes, 1, 240);
        get().armillaryConnectionMaxMinutes = Mth.clamp(get().armillaryConnectionMaxMinutes, 1, 240);
        get().armillaryOpeningsPerDepth = Mth.clamp(get().armillaryOpeningsPerDepth, 1, 10);
        get().armillaryDaedalusSearchMinutes = Mth.clamp(get().armillaryDaedalusSearchMinutes, 1, 60);
        get().armillaryDaedalusPearls = Mth.clamp(get().armillaryDaedalusPearls, 0, 64);
        get().armillaryShoresSearchMinutes = Mth.clamp(get().armillaryShoresSearchMinutes, 1, 60);
        get().armillaryShoresPearls = Mth.clamp(get().armillaryShoresPearls, 0, 64);
        get().leyLineTravelAnchorInactiveRate = Mth.clamp(get().leyLineTravelAnchorInactiveRate, 0, 1);
        get().oculusTableFollowRange = Mth.clamp(get().oculusTableFollowRange, 16, 512);
        get().oculusTableSightRange = Mth.clamp(get().oculusTableSightRange, 0, 64);
        get().oculusTableMixedSeconds = Mth.clamp(get().oculusTableMixedSeconds, 0, 30);
        get().beholderLowRange = Mth.clamp(get().beholderLowRange, 16, 256);
        get().beholderHighRange = Mth.clamp(get().beholderHighRange, 8, get().beholderLowRange);
        get().shoulderEyeBeamDamage = Mth.clamp(get().shoulderEyeBeamDamage, 0, 20);
        get().shoulderEyeRange = Mth.clamp(get().shoulderEyeRange, 4, 32);
        get().shoulderEyeRegenSeconds = Mth.clamp(get().shoulderEyeRegenSeconds, 5, 600);
        get().avengingReachDamage = Mth.clamp(get().avengingReachDamage, 0, 20);
        get().avengingReachCooldownSeconds = Mth.clamp(get().avengingReachCooldownSeconds, 0.5F, 30);
        get().avengingReachKnockback = Mth.clamp(get().avengingReachKnockback, 0, 3);
        get().kleinStarDamage = Mth.clamp(get().kleinStarDamage, 0, 200);
        get().kleinStarRadius = Mth.clamp(get().kleinStarRadius, 2, 12);
        get().kleinStarCooldownSeconds = Mth.clamp(get().kleinStarCooldownSeconds, 0, 120);
        get().kleinStarContravoidCost = Mth.clamp(get().kleinStarContravoidCost, 0, 4000);
    }

    public static VoidHeartConfig get()
    {
        return HANDLER.instance();
    }
}
