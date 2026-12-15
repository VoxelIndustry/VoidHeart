package net.voxelindustry.voidheart.common.energy.reactor;

import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumShade;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureBalance;

import static net.voxelindustry.voidheart.compat.rei.EnergyRei.amount;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.line;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.page;

/**
 * REI hand-off for W10 Contravoid reactor, called through EnergyRei from the client plugin. Only loaded when REI is present.
 */
public final class ContravoidReactorRei
{
    private ContravoidReactorRei()
    {
    }

    public static void registerCategories(CategoryRegistry registry)
    {
    }

    public static void registerDisplays(DisplayRegistry registry)
    {
        var fullest = ReactorBalance.MAX_PAIRS * ReactorBalance.PAIR_ENERGY;
        var woundCost = Math.round(VoidFissureBalance.CLOSE_COST_PER_WIDTH * VoidFissureBalance.WOUND_SIZE);
        page(ContravoidReactorContent.CONTRAVOID_REACTOR_CORE, "contravoid_reactor",
                line("contravoid_reactor_core.burn", Math.round(fullest * ReactorBalance.STILLNESS_FACTOR), Math.round(fullest * ReactorBalance.FIERY_FACTOR),
                        Math.round(fullest * ReactorBalance.SUFFERING_FACTOR)),
                line("contravoid_reactor_core.light", amount(ReactorBalance.IGNITION), Math.round(ReactorBalance.MIN_BURN * 100)),
                line("contravoid_reactor_core.fail", ReactorBalance.COUNTDOWN / 20),
                line("contravoid_reactor_core.dead", Math.round(ReactorBalance.DEAD_ZONE_MIN_RADIUS), Math.round(ReactorBalance.DEAD_ZONE_MAX_RADIUS),
                        ReactorBalance.DEAD_ZONE_MIN_TICKS / 1200, ReactorBalance.DEAD_ZONE_MAX_TICKS / 1200, ReactorBalance.PULSE_STALL_TICKS / 20),
                line("contravoid_reactor_core.aftermath", ReactorBalance.AFTERMATH_MIN_TICKS / 1200, ReactorBalance.AFTERMATH_MAX_TICKS / 1200,
                        Math.round(ReactorBalance.AFTERMATH_RADIUS), ReactorBalance.SCAR_WAVES),
                line("contravoid_reactor_core.ways"),
                line("contravoid_reactor_core.shutdown"),
                line("contravoid_reactor_core.wound", amount(woundCost)));
        page(ContravoidReactorContent.REACTOR_CONTAINMENT, "contravoid_reactor",
                line("reactor_containment.shell"),
                line("reactor_containment.breach"));
        page(ContravoidReactorContent.REACTOR_INTAKE, "contravoid_reactor",
                line("reactor_intake.fuel", amount(ReactorBalance.INTAKE_TANK)),
                line("reactor_intake.allicium", ReactorBalance.INTAKE_SHARDS),
                line("reactor_intake.wound"));

        int shardSeconds = (int) Math.round(ReactorBalance.SHARD_PAIRS / ReactorBalance.MAX_PAIRS / 20);
        page(AlliciumContent.ALLICIUM_SHARD, "allicium_fusion",
                line("allicium_shard.found", BundleSize.SMALL.worth(), BundleSize.MEDIUM.worth(), BundleSize.LARGE.worth()),
                line("allicium_shard.fusion", amount(ReactorEssence.ALLICIUM.fullOutput()), amount(ReactorBalance.FUSION_KINDLING), shardSeconds),
                line("allicium_shard.dry"));
        for (var size : BundleSize.values())
            page(AlliciumContent.bundle(size), null,
                    line("allicium_bundle.dark", AlliciumShade.reach(size)),
                    line("allicium_bundle.shards", size.worth()));
    }
}
