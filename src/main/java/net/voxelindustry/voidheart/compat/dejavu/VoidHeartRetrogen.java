package net.voxelindustry.voidheart.compat.dejavu;

import dev.dejavuthischunk.api.DejaVuThisChunkEntrypoint;
import dev.dejavuthischunk.api.FeatureTarget;
import dev.dejavuthischunk.api.RetrogenRegistrar;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.setup.VoidHeartWorld;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Lays VoidHeart's worldgen in chunks made before it, when DejaVuThisChunk is installed. Only DejaVuThisChunk loads this class, so the mod runs without it.
 * <p>
 * Raising a target's version lays it again everywhere, on top of what is there, so add a new target for new content instead.
 */
public final class VoidHeartRetrogen implements DejaVuThisChunkEntrypoint
{
    /**
     * Time players spent in a chunk past which it counts as lived in: half an hour.
     */
    private static final long INHABITED_TICKS = 20 * 60 * 30;

    @Override
    public void registerRetrogenTargets(RetrogenRegistrar registrar)
    {
        // Veins replace any stone, a player's own walls included, so chunks lived in are left alone
        registrar.register(FeatureTarget.builder(Identifier.fromNamespaceAndPath(MODID, "ley_veins"))
                .feature(VoidHeartWorld.LEY_VEINS)
                .step(VoidHeartWorld.LEY_VEINS_STEP)
                .dimensions(Level.OVERWORLD)
                .skipInhabitedChunks(INHABITED_TICKS)
                .build());
    }
}
