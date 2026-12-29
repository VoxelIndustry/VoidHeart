package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.oil.BarbedEffect;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.content.sin.SinBalance;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.ArrayList;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.line;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.page;

/**
 * The Glebe's numbers, which a scion's lore keeps to words, written out on REI pages, and the genes each wild growth gives the sickle. Only loaded when REI
 * is present.
 */
public final class GlebeRei
{
    private GlebeRei()
    {
    }

    public static void registerDisplays()
    {
        page(GlebeContent.SCION, "first_furrow",
                line("glebe.clock", GlebeBalance.STEP_TICKS / 20, GlebeBalance.GROWN_STEPS, GlebeBalance.RIPE_STEPS),
                line("glebe.reach", GlebeBalance.FULL_REACH, GlebeBalance.LIGHT_WEIGHT, number(GlebeBalance.HALVING_WEIGHT), GlebeBalance.LEAST_REACH),
                line("glebe.feeds", LevelGlebeGround.LIGHT_FEED, LevelGlebeGround.DARK_FEED, LevelGlebeGround.WATER_REACH, GlebeBalance.CARRION_REACH,
                        GlebeBalance.CARRION_TICKS / 20),
                line("glebe.blood", GlebeBalance.BLOOD_POOL_REACH, GlebeBalance.BLOOD_REACH, GlebeBalance.BLOOD_TICKS / 1200),
                line("glebe.grower"),
                line("glebe.reclaim", Math.round(GlebeBalance.RECLAIM_ODDS * 100)),
                line("glebe.storeys", GlebeBalance.ROOT_CARRY, GlebeBalance.ROOT_LENDS, GlebeBalance.SHADE_DEPTH, GlebeBalance.CREEPER_HOLD),
                line("glebe.harmonies", number(GlebeBalance.LURE_REACH), GlebeBalance.GLOW_LIGHT - 1, number(GlebeBalance.WIND_REACH)),
                line("glebe.trunk", GlebeBalance.LARDER_HOLDS, Math.round(GlebeBalance.STEP_TICKS / GlebeBalance.LARDER_ODDS / 1200),
                        GlebeBalance.LARDER_BOTTLES),
                line("glebe.bloom", GlebeBalance.SESSILE_CELLS, GlebeBalance.ESSENCE_PER_STEP),
                line("glebe.spread", GlebeBalance.SPORE_RADIUS, GlebeBalance.RHIZOME_RADIUS, Math.round(GlebeBalance.CONTEST_ODDS * 100)),
                line("glebe.sports", number(GlebeBalance.DRIFT_SPORT_ODDS * 100), number(GlebeBalance.WILD_SPORT_ODDS * 100), GlebeBalance.SPORT_RIPE_CELLS,
                        GlebeBalance.LONE_SPORTS),
                line("glebe.pressed", Math.round(GlebeBalance.PRESSED_SHARE * 100)),
                line("glebe.genes", GlebeBalance.SESSILE_CELLS, GlebeBalance.SESSILE_HOLD, Math.round(GlebeBalance.RHIZOME_REGROW_ODDS * 100),
                        GlebeBalance.SYMBIONT_HOLD, Math.round(GlebeBalance.PARASITE_ODDS * 100)),
                line("glebe.touch", number(GlebeBalance.THORN_PRICK), number(GlebeBalance.THORN_PRICK_RIPE), number(20.0 / GlebeBalance.PRICK_EVERY),
                        number(GlebeBalance.GNAW), GlebeBalance.GNAW_EVERY / 20, number(GlebeBalance.DROWSY_SIGHT)),
                line("glebe.touched", Math.round(GlebeBalance.STRIKE_BOSS_SHARE * 100)));

        page(GlebeContent.SCION, "thorns_and_thistles",
                line("glebe.armed.heads", GlebeBalance.ARMED_SPACING + 1,
                        (GlebeBalance.RIPE_STEPS - GlebeBalance.GROWN_STEPS) * GlebeBalance.STEP_TICKS / 20),
                line("glebe.armed.habits", number(GlebeBalance.CARPET_STRIKE_REACH), number(GlebeBalance.STALK_STRIKE_REACH),
                        number(GlebeBalance.CREEPER_STRIKE_REACH), GlebeBalance.CANOPY_DROP, number(GlebeBalance.CANOPY_STRIKE_REACH),
                        number(GlebeBalance.ROOT_STRIKE_REACH), GlebeBalance.THICKET_TICKS / 20),
                line("glebe.armed.tempers", number(GlebeBalance.STRIKE_THORNED), number(GlebeBalance.STRIKE_HUNGRY), Math.round(GlebeBalance.DEVOUR_BELOW * 100),
                        GlebeBalance.STRIKE_ROOT_TICKS / 20, GlebeBalance.STRIKE_LULL_TICKS / 20, number(GlebeBalance.STRIKE_MEND)),
                line("glebe.armed.great", GlebeBalance.GREAT_CELLS, number(GlebeBalance.GREAT_STRENGTH), number(GlebeBalance.GREAT_REACH)),
                line("glebe.armed.foes", Math.round(GlebeBalance.STRIKE_BOSS_SHARE * 100)),
                line("glebe.armed.invaders", number(KeepBalance.HEW_RANGE), KeepBalance.HEW_TICKS / 20, GlebeBalance.RIPE_STEPS * GlebeBalance.STEP_TICKS / 20));

        page(GlebeContent.GLEBE_POT, "walking_garden",
                line("glebe.pot.cut", GlebeBalance.POT_STRIKES_PER_HEAD, GlebeBalance.POT_STRIKES),
                line("glebe.pot.set", GlebeBalance.POT_ROOT_TICKS / 20, GlebeBalance.POT_STRIKE_TICKS / 20,
                        number(GlebeBalance.POT_STRIKE_TICKS / 20.0 / GlebeBalance.POT_FED_PACE), GlebeBalance.CARRION_REACH),
                line("glebe.pot.stand", GlebeBalance.POTS_STANDING, number(GlebeBalance.POT_HEALTH)));

        var cuts = new ArrayList<Component>();
        cuts.add(line("glebe.weeds"));
        cuts.add(line("glebe.hedge", Math.round(GlebeBalance.STEP_TICKS / GlebeBalance.HEDGE_ODDS / 1200)));
        for (var source : WildStock.Source.values())
        {
            if (source == WildStock.Source.WEED)
                continue;
            var genes = Component.empty();
            boolean first = true;
            for (var allele : source.signature().values())
            {
                if (!first)
                    genes.append(", ");
                genes.append(Component.translatable(allele.nameKey()));
                first = false;
            }
            var name = Component.translatable(MODID + ".rei.glebe.source." + source.name().toLowerCase(Locale.ROOT));
            if (source.rare)
                cuts.add(line("glebe.rare_cut", name));
            else if (source.carriedRarely != null)
                cuts.add(line("glebe.place_cut", name, genes, allele(source.carriedRarely), Math.round(GlebeBalance.PLACE_CARRY_ODDS * 100)));
            else
                cuts.add(line("glebe.cut", name, genes));
        }
        var seeds = Component.empty();
        for (var seed : HeadSeed.values())
        {
            if (seed.ordinal() > 0)
                seeds.append(", ");
            seeds.append(Component.translatable("entity." + MODID + "." + seed.name().toLowerCase(Locale.ROOT))).append(" ").append(allele(seed.gene));
        }
        cuts.add(line("glebe.head_seeds", Math.round(GlebeBalance.HEAD_SEED_ODDS * 100), seeds));
        page(GlebeContent.SICKLE, "first_furrow", cuts.toArray(Component[]::new));

        page(GlebeContent.GLEBE_FRUIT, "lammas",
                line("glebe.fruit.thrown", GlebeBalance.FRUIT_STACK, GlebeBalance.FRUIT_REST_TICKS / 20, GlebeBalance.BAIT_REST_TICKS / 20),
                line("glebe.fruit.bursts", number(GlebeBalance.FRUIT_THORNS), number(GlebeBalance.FRUIT_THORNS_REACH), number(GlebeBalance.FRUIT_RUNNERS_REACH),
                        number(GlebeBalance.FRUIT_SPORES_REACH), GlebeBalance.FRUIT_STAYS_TICKS / 20),
                line("glebe.fruit.bait", number(GlebeBalance.BAIT_REACH), GlebeBalance.BAIT_TICKS / 20, number(GlebeBalance.BAIT_HEALTH)));
        page(GlebeContent.GLEBE_SAP, "lammas", line("glebe.sap"),
                line("glebe.sap.uses", Math.round(AppetiteBalance.SAP_EXHAUSTION / SinBalance.DIGGING_EXHAUSTION_PER_HARDNESS / Blocks.STONE.defaultDestroyTime() / 100) * 100,
                        Math.round(GlebeBalance.SAP_MEND * 100)));
        page(VoidHeartItems.BARBED_OIL, "rooting_oil", line("glebe.oil.barbed", number(BarbedEffect.PRICK), number(BarbedEffect.PRICK_EVERY / 20.0),
                number(OilCoating.SAP_TICKS / 20.0), number(OilCoating.STRONG_SAP_TICKS / 20.0)));
        page(VoidHeartItems.LULLING_OIL, "rooting_oil", line("glebe.oil.lulling", number(OilCoating.SAP_TICKS / 20.0), number(OilCoating.STRONG_SAP_TICKS / 20.0),
                number(GlebeBalance.DROWSY_SIGHT)));
        page(GlebeContent.GRAFTING_BENCH, "grafting", line("glebe.graft", GlebeBalance.GRAFT_TICKS / 20, GlebeBalance.GRAFT_OFFERING, GlebeBalance.GRAFT_TANK),
                line("glebe.graft_mutagen"));
        page(GlebeContent.TRELLIS, "first_furrow", line("glebe.trellis", GlebeBalance.TRELLIS_REACH),
                line("glebe.trellis.trains", Math.round(GlebeBalance.STEP_TICKS / GlebeBalance.HEDGE_TRAINED_ODDS / 1200)));

        page(GlebeContent.TRELLIS, "the_bower", line("glebe.bower.forms", GlebeBalance.BOWER_FLOOR, GlebeBalance.BOWER_STALKS, GlebeBalance.BOWER_CREEPERS),
                line("glebe.bower.feed", GlebeBalance.BOWER_FLOOR, GlebeBalance.BOWER_VOID_DRAW),
                line("glebe.bower.rests", GlebeBalance.REST_AFTER_BLOW / 20, number(GlebeBalance.LENT_FADE), GlebeBalance.HARVEST_HOME_TICKS / 20,
                        GlebeBalance.HARVEST_HOME_HEARTS),
                line("glebe.bower.dew", GlebeBalance.DEW_TICKS / 1200, GlebeBalance.DEW_HOLDS, GlebeBalance.DEW_REACH));

        // Each mutagen's push, and how often it misses on a heavy child
        var miss = line("glebe.mutagen_miss", number(GlebeBalance.MUTAGEN_MISS_PER_WEIGHT * 100), GlebeBalance.LIGHT_WEIGHT,
                number(GlebeBalance.MUTAGEN_MISS_MOST * 100));
        for (var push : GlebeMutagens.pushes().entrySet())
            page(push.getKey(), GlebeMutagens.isSure(push.getKey().getDefaultInstance()) ? "fallow_ground" : "sport", line("glebe.mutagen", Component.translatable(locus(push.getValue().locus)), allele(push.getValue())),
                    GlebeMutagens.isSure(push.getKey().getDefaultInstance()) ? line("glebe.mutagen_sure") : miss);
        page(net.voxelindustry.voidheart.common.content.creation.CreationContent.STRAND_OF_CREATION, "sport", line("glebe.mutagen_strand"));
        page(GlebeContent.ROGATION_ASH, "sport", line("glebe.rogation_ash"));
        page(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.PERENNIAL_SEED, "perennial", line("glebe.perennial_cut"),
                line("glebe.perennial_grow",
                        net.voxelindustry.voidheart.common.content.abomination.AbominationBalance.perennialTicks(net.voxelindustry.voidheart.common.content.abomination.FrameSize.SMALL) / 1200,
                        net.voxelindustry.voidheart.common.content.abomination.AbominationBalance.perennialTicks(net.voxelindustry.voidheart.common.content.abomination.FrameSize.MEDIUM) / 1200,
                        net.voxelindustry.voidheart.common.content.abomination.AbominationBalance.perennialTicks(net.voxelindustry.voidheart.common.content.abomination.FrameSize.LARGE) / 1200),
                line("glebe.perennial_feed"), line("glebe.perennial_open"));
    }

    private static String locus(Locus locus)
    {
        return MODID + ".glebe.locus." + locus.name().toLowerCase(Locale.ROOT);
    }

    private static Component allele(Allele allele)
    {
        return Component.translatable(allele.nameKey());
    }

    private static String number(double value)
    {
        return value == Math.round(value) ? String.valueOf(Math.round(value)) : String.valueOf(value);
    }
}
