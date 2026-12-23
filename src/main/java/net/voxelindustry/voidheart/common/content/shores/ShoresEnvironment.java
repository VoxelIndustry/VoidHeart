package net.voxelindustry.voidheart.common.content.shores;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.shores.mark.AvenueLamps;
import net.voxelindustry.voidheart.common.content.shores.mark.TallyFields;
import net.voxelindustry.voidheart.common.content.shores.mark.BarqueHolds;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Shores' weather and watch: the tide, the Weeping and throne sight, each run from {@link ShoresClocks}, the musters' waves that answer it, the
 * Gleaners' watch over the wrecks and the Backwashes the high tide raises.
 */
public final class ShoresEnvironment
{
    /** The Weeping's splash where it strikes the ground, the rain's own splash darkened. */
    public static SimpleParticleType WEEPING_SPLASH;
    /** A black tear the Weeper's menhirs shed from their eyes while the Weeping falls. */
    public static SimpleParticleType WEEPING_TEAR;

    private ShoresEnvironment()
    {
    }

    public static void register()
    {
        ShoresClocks.register();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> ShoresPlan.clear());
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            ShoresPlan.clear();
            net.voxelindustry.voidheart.common.content.shores.mark.WeepingTarns.reset();
        });
        ServerTickEvents.END_SERVER_TICK.register(ShoresTideEffects::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(ShoresWeepingEffects::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.shores.mark.WeepingTarns::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(BarqueHolds::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(AvenueLamps::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(TallyFields::tickServer);
        net.voxelindustry.voidheart.common.content.shores.mark.BellTolls.register();
        ThroneWatch.register();
        ServerTickEvents.END_SERVER_TICK.register(ThroneWatch::tickServer);
        net.voxelindustry.voidheart.common.content.shores.army.MusterWaves.register();
        net.voxelindustry.voidheart.common.content.shores.army.Coffles.register();
        net.voxelindustry.voidheart.common.content.shores.army.MusterStirring.register();
        net.voxelindustry.voidheart.common.content.shores.natives.Gleaner.register();
        FolioSites.register();
        net.voxelindustry.voidheart.common.content.shores.natives.BackwashSurf.register();
        net.voxelindustry.voidheart.common.content.shores.natives.GullFlocks.register();
        net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.register();
        net.voxelindustry.voidheart.common.content.shores.dredge.Dredging.register();
        net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.register();
        net.voxelindustry.voidheart.common.content.shores.transport.VaultDread.register();
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimHalls::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorGate::tickServer);
        net.voxelindustry.voidheart.common.content.shores.pilgrim.WeepersVeil.register();
        net.voxelindustry.voidheart.common.content.shores.pilgrim.LamplightersSnuffer.register();
        net.voxelindustry.voidheart.common.content.shores.pilgrim.TallymansLedger.register();
        net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonersPurse.register();
        net.voxelindustry.voidheart.common.content.shores.pilgrim.ThurifersCenser.register();
        net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorsBaton.register();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server ->
        {
            net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimHalls.reset();
            net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorGate.reset();
        });
        WEEPING_SPLASH = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, "weeping_splash"), FabricParticleTypes.simple(false));
        WEEPING_TEAR = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, "weeping_tear"), FabricParticleTypes.simple(false));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ShoresClocks.sendTo(handler.getPlayer()));
    }
}
