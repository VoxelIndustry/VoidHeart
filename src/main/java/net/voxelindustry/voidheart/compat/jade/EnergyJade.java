package net.voxelindustry.voidheart.compat.jade;

import net.voxelindustry.voidheart.common.content.crystal.CrystalJade;
import net.voxelindustry.voidheart.common.content.hoard.HoardJade;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorJade;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.TwinVentricleJade;
import net.voxelindustry.voidheart.common.energy.gnawer.GnawerJade;
import net.voxelindustry.voidheart.common.energy.pearl.PearlJade;
import net.voxelindustry.voidheart.common.energy.engine.RavenousEngineJade;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridJade;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneJade;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorJade;
import net.voxelindustry.voidheart.common.energy.siphon.DeepSiphonJade;
import net.voxelindustry.voidheart.common.energy.spike.LeySpikeJade;
import net.voxelindustry.voidheart.common.energy.storage.RubrumJade;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureJade;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;

/**
 * VoidHeartJadePlugin's one call into the energy system, handing off to each package.
 */
public final class EnergyJade
{
    private EnergyJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        HoardJade.register(registration);
        net.voxelindustry.voidheart.common.content.works.WorksJade.register(registration);
        VoidGridJade.register(registration);
        RubrumJade.register(registration);
        LeyStoneJade.register(registration);
        RavenousEngineJade.register(registration);
        LeySpikeJade.register(registration);
        VoidFissureJade.register(registration);
        ContravoidReactorJade.register(registration);
        DeepSiphonJade.register(registration);
        TwinVentricleJade.register(registration);
        net.voxelindustry.voidheart.common.content.scorpion.ScorpionJade.register(registration);
        GnawerJade.register(registration);
        net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonJade.register(registration);
        net.voxelindustry.voidheart.common.energy.fold.FoldJade.register(registration);
        net.voxelindustry.voidheart.common.invasion.cannon.CannonJade.register(registration);
        net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceJade.register(registration);
        net.voxelindustry.voidheart.common.energy.distil.DistilJade.register(registration);
        net.voxelindustry.voidheart.common.content.trawler.TrawlerJade.register(registration);
        net.voxelindustry.voidheart.common.content.creation.StasisFieldJade.register(registration);
        net.voxelindustry.voidheart.common.content.abysswell.WellJade.register(registration);
        net.voxelindustry.voidheart.common.content.star.nursery.NurseryJade.register(registration);
        net.voxelindustry.voidheart.common.content.conquest.factory.FactoryJade.register(registration);
        net.voxelindustry.voidheart.common.content.conquest.muster.MusterJade.register(registration);
        net.voxelindustry.voidheart.common.content.conquest.portal.GateJade.register(registration);
        PearlJade.register(registration);
        CrystalJade.register(registration);
        // The altar's client part is registered by the plugin, which reads why its item waits from this
        registration.registerBlockDataProvider(new AltarProvider.Server(), net.voxelindustry.voidheart.common.content.altar.VoidAltarTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        VoidGridJade.registerClient(registration);
        RubrumJade.registerClient(registration);
        LeyStoneJade.registerClient(registration);
        RavenousEngineJade.registerClient(registration);
        LeySpikeJade.registerClient(registration);
        VoidFissureJade.registerClient(registration);
        ContravoidReactorJade.registerClient(registration);
        DeepSiphonJade.registerClient(registration);
        TwinVentricleJade.registerClient(registration);
        VoidArmorJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.scorpion.ScorpionJade.registerClient(registration);
        GnawerJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonJade.registerClient(registration);
        net.voxelindustry.voidheart.common.energy.fold.FoldJade.registerClient(registration);
        net.voxelindustry.voidheart.common.invasion.cannon.CannonJade.registerClient(registration);
        net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceJade.registerClient(registration);
        net.voxelindustry.voidheart.common.energy.distil.DistilJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.trawler.TrawlerJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.creation.StasisFieldJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.abysswell.WellJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.star.nursery.NurseryJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.conquest.factory.FactoryJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.conquest.muster.MusterJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.conquest.portal.GateJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.conquest.daylight.DaylightJade.registerClient(registration);
        PearlJade.registerClient(registration);
        CrystalJade.registerClient(registration);
        HoardJade.registerClient(registration);
        net.voxelindustry.voidheart.common.content.works.WorksJade.registerClient(registration);
    }
}
