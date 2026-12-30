package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryCoreBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarBlock;
import net.voxelindustry.voidheart.common.content.athanor.AthanorBlock;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.beam.BeamFocusBlock;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusStrongboxBlock;
import net.voxelindustry.voidheart.common.content.shroud.ShroudAltarBlock;
import net.voxelindustry.voidheart.common.ley.anchor.WroughtAnchorBlock;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockBlock;
import net.voxelindustry.voidheart.common.content.beholder.BeholderBlock;
import net.voxelindustry.voidheart.common.content.beholder.BeholderTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameBlock;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile;
import net.voxelindustry.voidheart.common.content.essence.GreatRavenousStorageBlock;
import net.voxelindustry.voidheart.common.content.essence.GreatRavenousStorageTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock;
import net.voxelindustry.voidheart.common.content.research.CogitantTile;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnTile;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryBlock;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableBlock;
import net.voxelindustry.voidheart.common.content.research.MeatProxyTile;
import net.voxelindustry.voidheart.common.content.research.RepositoryUpgradeBlock;
import net.voxelindustry.voidheart.common.content.research.VoidLoomTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarBlock;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeBlock;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.content.tormenter.MalignantTormenterBlock;
import net.voxelindustry.voidheart.common.content.tormenter.MalignantTormenterTile;
import net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterFlower;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBud;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBudHead;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;
import net.voxelindustry.voidheart.common.invasion.overgrowth.RunnerStretch;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SleeperPod;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;

import java.util.List;

public class VoidHeartJadePlugin implements IWailaPlugin
{
    /** What an overgrowth's lines are asked of: any creature may be walked by a strain. */
    private static final List<Class<? extends Entity>> OVERGROWN = List.of(Mob.class, GardenBud.class, GardenBudHead.class, Monstrance.class, SleeperPod.class, DaughterFlower.class,
            RunnerStretch.class);

    private final ShatterForgeProvider shatterForgeProvider = new ShatterForgeProvider();
    private final EssenceStorageProvider ravenousCollectorProvider = new EssenceStorageProvider("ravenous_collector",
            tile -> tile instanceof RavenousCollectorTile collector ? collector.storage() : null);
    private final EssenceStorageProvider ravenousStorageProvider = new EssenceStorageProvider("ravenous_storage",
            tile -> tile instanceof RavenousStorageTile storage ? storage.storage() : null);
    private final EssenceStorageProvider greatRavenousStorageProvider = new EssenceStorageProvider("great_ravenous_storage",
            tile -> tile instanceof GreatRavenousStorageTile storage ? storage.held() : null);
    private final RavenousStorageMatrixProvider ravenousStorageMatrixProvider = new RavenousStorageMatrixProvider();
    private final RavenousRelayProvider ravenousRelayProvider = new RavenousRelayProvider();
    private final KnowledgeColumnProvider knowledgeColumnProvider = new KnowledgeColumnProvider();
    private final RepositoryUpgradeProvider repositoryUpgradeProvider = new RepositoryUpgradeProvider();
    private final MalignantTormenterProvider malignantTormenterProvider = new MalignantTormenterProvider();
    private final ArmillaryProvider armillaryProvider = new ArmillaryProvider();
    private final AthanorProvider athanorProvider = new AthanorProvider();
    private final PortalCoreProvider portalCoreProvider = new PortalCoreProvider();
    private final BeholderProvider beholderProvider = new BeholderProvider();
    private final AmalgamationOrganProvider amalgamationOrganProvider = new AmalgamationOrganProvider();
    private final WindChimeProvider windChimeProvider = new WindChimeProvider();
    private final PerennialCabbageProvider perennialCabbageProvider = new PerennialCabbageProvider();
    private final GraftingBenchProvider graftingBenchProvider = new GraftingBenchProvider();
    private final GlebeCellProvider.Data glebeCellData = new GlebeCellProvider.Data();
    private final RunePedestalProvider runePedestalProvider = new RunePedestalProvider();
    private final AbominationProvider abominationProvider = new AbominationProvider();
    private final GlebePotProvider glebePotProvider = new GlebePotProvider();
    private final OvergrowthProvider overgrowthProvider = new OvergrowthProvider();

    @Override
    public void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(shatterForgeProvider, ShatterForgeTile.class);
        registration.registerBlockDataProvider(ravenousCollectorProvider, RavenousCollectorTile.class);

        registration.registerBlockDataProvider(ravenousStorageProvider, RavenousStorageTile.class);
        registration.registerBlockDataProvider(ravenousStorageMatrixProvider, RavenousStorageMatrixTile.class);
        registration.registerBlockDataProvider(greatRavenousStorageProvider, GreatRavenousStorageTile.class);
        registration.registerBlockDataProvider(ravenousRelayProvider, RavenousRelayTile.class);
        registration.registerBlockDataProvider(knowledgeColumnProvider, KnowledgeColumnTile.class);
        registration.registerBlockDataProvider(repositoryUpgradeProvider, CogitantTile.class);
        registration.registerBlockDataProvider(repositoryUpgradeProvider, VoidLoomTile.class);
        registration.registerBlockDataProvider(repositoryUpgradeProvider, MeatProxyTile.class);
        registration.registerBlockDataProvider(malignantTormenterProvider, MalignantTormenterTile.class);
        registration.registerBlockDataProvider(armillaryProvider, ArmillaryTile.class);
        registration.registerBlockDataProvider(athanorProvider, AthanorTile.class);
        registration.registerBlockDataProvider(portalCoreProvider, PortalFrameTile.class);
        registration.registerBlockDataProvider(beholderProvider, BeholderTile.class);
        registration.registerBlockDataProvider(amalgamationOrganProvider, AmalgamationOrganTile.class);
        registration.registerBlockDataProvider(windChimeProvider, WindChimeTile.class);
        registration.registerBlockDataProvider(perennialCabbageProvider, net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageTile.class);
        registration.registerBlockDataProvider(graftingBenchProvider, net.voxelindustry.voidheart.common.content.glebe.GraftingBenchTile.class);
        // A cell has no block entity: Jade finds its server data by its block
        registration.registerBlockDataProvider(glebeCellData, net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.class);
        registration.registerBlockDataProvider(new GlebeTrunkProvider.Data(), net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.class);
        registration.registerBlockDataProvider(new TrellisProvider.Data(), net.voxelindustry.voidheart.common.content.glebe.TrellisBlock.class);
        registration.registerBlockDataProvider(runePedestalProvider, net.voxelindustry.voidheart.common.content.rune.RunePedestalTile.class);
        registration.registerEntityDataProvider(abominationProvider, Abomination.class);
        registration.registerEntityDataProvider(glebePotProvider, net.voxelindustry.voidheart.common.content.glebe.GlebePot.class);
        for (var part : OVERGROWN)
            registration.registerEntityDataProvider(overgrowthProvider, part);
        registration.registerBlockDataProvider(new BreachProvider(), net.voxelindustry.voidheart.common.invasion.BreachCoreTile.class);
        EnergyJade.register(registration);
        HeldItems.register(registration);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new ShatterForgeProvider.Client(shatterForgeProvider), ShatterForgeBlock.class);
        registration.registerBlockComponent(ravenousCollectorProvider.client(), RavenousCollectorBlock.class);

        registration.registerBlockComponent(ravenousStorageProvider.client(), RavenousStorageBlock.class);
        registration.registerBlockComponent(new RavenousStorageMatrixProvider.Client(), RavenousStorageMatrixBlock.class);
        registration.registerBlockComponent(greatRavenousStorageProvider.client(), GreatRavenousStorageBlock.class);
        registration.registerBlockComponent(new RavenousRelayProvider.Client(), RavenousRelayBlock.class);
        registration.registerBlockComponent(new KnowledgeColumnProvider.Client(), KnowledgeColumnBlock.class);
        registration.registerBlockComponent(new RepositoryUpgradeProvider.Client(), RepositoryUpgradeBlock.class);
        registration.registerBlockComponent(new MalignantTormenterProvider.Client(), MalignantTormenterBlock.class);
        registration.registerBlockComponent(new ArmillaryProvider.Client(), ArmillaryCoreBlock.class);
        registration.registerBlockComponent(new AthanorProvider.Client(athanorProvider), AthanorBlock.class);
        registration.registerBlockComponent(new AltarProvider(), VoidAltarBlock.class);
        registration.registerBlockComponent(new PortalCoreProvider.Client(), PortalFrameBlock.class);
        registration.registerBlockComponent(new BeholderProvider.Client(), BeholderBlock.class);
        registration.registerBlockComponent(new AmalgamationOrganProvider.Client(amalgamationOrganProvider), AmalgamationOrganBlock.class);
        registration.registerBlockComponent(new PerennialCabbageProvider.Client(perennialCabbageProvider),
                net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock.class);
        registration.registerBlockComponent(new WindChimeProvider.Client(windChimeProvider), WindChimeBlock.class);
        registration.registerBlockComponent(new GraftingBenchProvider.Client(graftingBenchProvider),
                net.voxelindustry.voidheart.common.content.glebe.GraftingBenchBlock.class);
        registration.registerBlockComponent(new GlebeCellProvider(), net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.class);
        registration.registerBlockComponent(new GlebeTrunkProvider(), net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.class);
        registration.registerBlockComponent(new GlebeThicketProvider(), net.voxelindustry.voidheart.common.content.glebe.GlebeThicketBlock.class);
        registration.registerBlockComponent(new TrellisProvider(), net.voxelindustry.voidheart.common.content.glebe.TrellisBlock.class);
        registration.registerEntityComponent(new AbominationProvider.Client(abominationProvider), Abomination.class);
        registration.registerEntityComponent(new GlebePotProvider.Client(glebePotProvider), net.voxelindustry.voidheart.common.content.glebe.GlebePot.class);
        for (var part : OVERGROWN)
            registration.registerEntityComponent(new OvergrowthProvider.Client(overgrowthProvider), part);

        registration.addRayTraceCallback(new PermeableBarrierDisguise(registration));
        registration.addRayTraceCallback(new DormantTreantDisguise(registration));
        registration.addRayTraceCallback(new MalignantTormenterPartRedirect(registration));
        registration.addRayTraceCallback(new RavenousStoragePartRedirect(registration));
        registration.addRayTraceCallback(new ArmillaryBaseRedirect(registration));
        registration.addRayTraceCallback(JadeRedirects.upperHalves(registration));
        registration.registerBlockComponent(new BeamFocusProvider(), BeamFocusBlock.class);
        registration.registerBlockComponent(new VoidPillarProvider(), VoidPillarBlock.class);
        registration.registerBlockComponent(new ShroudAltarProvider(), ShroudAltarBlock.class);
        registration.registerBlockComponent(new DaedalusStrongboxProvider(), DaedalusStrongboxBlock.class);
        registration.registerBlockComponent(new UnderwayLockerProvider(), net.voxelindustry.voidheart.common.content.underway.UnderwayLockerBlock.class);
        registration.registerBlockComponent(new WroughtAnchorProvider(), WroughtAnchorBlock.class);
        registration.registerBlockComponent(new AtelierLockProvider(), AtelierLockBlock.class);
        registration.registerBlockComponent(new KnowledgeRepositoryProvider(), KnowledgeRepositoryBlock.class);
        registration.registerBlockComponent(new OculusTableProvider(), OculusTableBlock.class);
        registration.registerBlockComponent(new RunePedestalProvider.Client(), net.voxelindustry.voidheart.common.content.rune.RunePedestalBlock.class);
        registration.registerBlockComponent(new MendingAltarProvider(), net.voxelindustry.voidheart.common.content.repair.MendingAltarBlock.class);
        registration.registerBlockComponent(new BreachProvider.Client(), net.voxelindustry.voidheart.common.invasion.BreachCoreBlock.class);
        EnergyJade.registerClient(registration);
        HeldItems.registerClient(registration);
    }
}