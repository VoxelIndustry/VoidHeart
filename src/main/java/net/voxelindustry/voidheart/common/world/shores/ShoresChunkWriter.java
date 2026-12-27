package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.stainedglass.HungGlass;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.content.shores.BledAshlarBlock;
import net.voxelindustry.voidheart.common.content.shores.CoursedBlock;
import net.voxelindustry.voidheart.common.content.shores.FelledMessBlock;
import net.voxelindustry.voidheart.common.content.shores.ImpactAshlarBlock;
import net.voxelindustry.voidheart.common.content.shores.PaleNicheBlock;
import net.voxelindustry.voidheart.common.content.shores.PaleReliefBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;

import java.util.EnumSet;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * Writes the coast's land straight into a chunk's sections at the terrain step, column by column from {@link ShoresTerrain}: its ground over its rock down to
 * its underside, levelled where a muster, way or citadel stands, and then what the pilgrims built from {@link ShoresMuster} and {@link ShoresCitadel}. A
 * column's neighbours are worked out too, a block round the chunk, so bare rock shows where the land climbs steeply.
 */
final class ShoresChunkWriter
{
    private static final int SECTION = 16;
    private static final int SPAN = SECTION + 2;
    private static final int[][] NEIGHBOURS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    /** Under glass the strand's sand runs on this far before the rock. */
    private static final int SAND_UNDER_GLASS = 3;

    private ShoresChunkWriter()
    {
    }

    static void write(ChunkAccess chunk, long seed)
    {
        var plan = ShoresPlan.of(seed);
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        var tops = new int[SPAN * SPAN];
        var lands = new int[SECTION * SECTION];
        boolean any = false;
        for (int dz = -1; dz <= SECTION; dz++)
        {
            for (int dx = -1; dx <= SECTION; dx++)
            {
                int x = minX + dx;
                int z = minZ + dz;
                int land = ShoresTerrain.top(plan, x, z);
                int top = ShoresTerrain.graded(plan, x, z, land);
                tops[(dz + 1) * SPAN + dx + 1] = top;
                boolean inside = dx >= 0 && dx < SECTION && dz >= 0 && dz < SECTION;
                if (inside)
                    lands[dz * SECTION + dx] = land;
                any |= top != NONE && inside;
            }
        }
        if (!any)
        {
            // Out over the sea a chunk holds nothing but the moorings' chains and the worlds they hold, and past the ends the islets' snapped chains
            int dominion = ShoresTerrain.dominionNear(minX + SECTION / 2);
            int maxX = minX + SECTION - 1;
            int maxZ = minZ + SECTION - 1;
            var islet = maxX < ShoresTerrain.WEST ? plan.isletTower(true) : minX >= ShoresTerrain.EAST ? plan.isletTower(false) : null;
            if (plan.moorings(dominion).touches(minX, minZ, maxX, maxZ) || islet != null && islet.touches(minX, minZ, maxX, maxZ))
            {
                build(chunk, plan, lands);
                Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
            }
            return;
        }

        var sand = ShoresContent.BONE_SAND.defaultBlockState();
        var glass = ShoresContent.BLACK_GLASS.defaultBlockState();
        var ash = ShoresContent.ASH_SOIL.defaultBlockState();
        var rock = ShoresContent.SHORE_ROCK.defaultBlockState();
        var sections = chunk.getSections();
        int minY = chunk.getMinY();
        int maxY = chunk.getMaxY();
        for (int dz = 0; dz < SECTION; dz++)
        {
            for (int dx = 0; dx < SECTION; dx++)
            {
                int top = tops[(dz + 1) * SPAN + dx + 1];
                if (top == NONE)
                    continue;
                int steep = 0;
                for (var offset : NEIGHBOURS)
                {
                    int other = tops[(dz + 1 + offset[1]) * SPAN + dx + 1 + offset[0]];
                    if (other != NONE)
                        steep = Math.max(steep, Math.abs(other - top));
                }
                int x = minX + dx;
                int z = minZ + dz;
                var ground = ShoresTerrain.ground(seed, x, z, steep);
                BlockState surface = switch (ground)
                {
                    case BONE_SAND -> sand;
                    case BLACK_GLASS -> glass;
                    case ASH -> ash;
                    case ROCK -> rock;
                };
                int bottom = Math.max(minY, ShoresTerrain.bottom(seed, x, z, top));
                for (int y = bottom; y <= Math.min(top, maxY); y++)
                {
                    int depth = top - y;
                    var state = depth < ground.depth ? surface
                                : ground == ShoresTerrain.Ground.BLACK_GLASS && depth < ground.depth + SAND_UNDER_GLASS ? sand
                                : rock;
                    sections[chunk.getSectionIndex(y)].setBlockState(dx, y & (SECTION - 1), dz, state, false);
                }
                sprout(chunk, plan, x, z, top, ground);
            }
        }
        build(chunk, plan, lands);
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
    }

    /** Sprouts the coast's wild growth on a column's top, where no structure stands over it. */
    private static void sprout(ChunkAccess chunk, ShoresPlan plan, int x, int z, int top, ShoresTerrain.Ground ground)
    {
        if (top + 1 > chunk.getMaxY())
            return;
        var growth = ShoresWeeds.at(plan.seed(), x, z, ground);
        if (growth == null)
            return;
        for (var structure : plan.structures(ShoresTerrain.dominionNear(x)))
        {
            if (structure.builtSpan(x, z) != null)
                return;
        }
        var state = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.PLACE_GROWTHS.get(growth).defaultBlockState()
                .setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.DOWN), true);
        chunk.getSections()[chunk.getSectionIndex(top + 1)].setBlockState(x & (SECTION - 1), (top + 1) & (SECTION - 1), z & (SECTION - 1), state, false);
    }

    /** What stands over the land: the musters, the processional ways and the citadels the pilgrims built, and the wrecks of the worlds they took. */
    private static void build(ChunkAccess chunk, ShoresPlan plan, int[] lands)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        var sections = chunk.getSections();
        int minY = chunk.getMinY();
        int maxY = chunk.getMaxY();
        for (int dz = 0; dz < SECTION; dz++)
        {
            for (int dx = 0; dx < SECTION; dx++)
            {
                int x = minX + dx;
                int z = minZ + dz;
                int land = lands[dz * SECTION + dx];
                for (var structure : plan.structures(ShoresTerrain.dominionNear(x)))
                {
                    var span = structure.builtSpan(x, z);
                    if (span == null)
                        continue;
                    boolean sealed = structure.sealed(x, z);
                    for (int y = Math.max(minY, span[0]); y <= Math.min(maxY, span[1]); y++)
                    {
                        var build = structure.at(x, y, z, land);
                        if (build == ShoresBuild.EMPTY)
                            continue;
                        if (build == ShoresBuild.WRECK)
                        {
                            ShoresWreckBlocks.write(chunk, ((ShoresWrecks) structure).wreckAt(x, z), x, y, z, plan.seed());
                            continue;
                        }
                        if (build == ShoresBuild.RELIEF)
                        {
                            var relief = ((ShoresCitadel) structure).reliefAt(x, y, z);
                            sections[chunk.getSectionIndex(y)].setBlockState(dx, y & (SECTION - 1), dz, PaleReliefBlock.of(relief, x, y, z), false);
                            continue;
                        }
                        if (build == ShoresBuild.MOORED)
                        {
                            ShoresWreckBlocks.write(chunk, ((ShoresMoorings) structure).worldAt(x, z), x, y, z, plan.seed());
                            continue;
                        }
                        if (build == ShoresBuild.CHAIN)
                        {
                            var piece = structure instanceof ShoresIsletTower islet ? islet.chainAt(x, y, z) : ((ShoresMoorings) structure).chainAt(x, y, z);
                            sections[chunk.getSectionIndex(y)].setBlockState(dx, y & (SECTION - 1), dz, ShoresContent.MOORING_CHAIN.of(piece), false);
                            continue;
                        }
                        if (build == ShoresBuild.ALLICIUM)
                        {
                            ShoresTombBlocks.writeAllicium(chunk, (ShoresTombs) structure, x, y, z);
                            continue;
                        }
                        if (build == ShoresBuild.SARCOPHAGUS)
                        {
                            ShoresTombBlocks.write(chunk, (ShoresTombs) structure, x, y, z, plan.seed());
                            continue;
                        }
                        if (build == ShoresBuild.MENHIR || build == ShoresBuild.CRUST || build == ShoresBuild.URN || build == ShoresBuild.BARQUE
                            || build == ShoresBuild.AVENUE || build == ShoresBuild.STELA || build == ShoresBuild.ALMS
                            || build == ShoresBuild.CENSER || build == ShoresBuild.BELL)
                        {
                            ShoresMarkBlocks.write(chunk, (ShoresMarks) structure, build, x, y, z, plan.seed());
                            continue;
                        }
                        if (build == ShoresBuild.HOLD)
                        {
                            ShoresHoldBlocks.write(chunk, (ShoresHold) structure, x, y, z);
                            continue;
                        }
                        if (build == ShoresBuild.SURVEY)
                        {
                            ShoresSurveyBlocks.write(chunk, (ShoresSurvey) structure, x, y, z);
                            continue;
                        }
                        if (build == ShoresBuild.CAMP)
                        {
                            ShoresCampBlocks.write(chunk, (ShoresCamp) structure, x, y, z);
                            continue;
                        }
                        if (build == ShoresBuild.TRANSPORT)
                        {
                            ShoresTransportBlocks.write(chunk, (ShoresTransport) structure, x, y, z);
                            continue;
                        }
                        var state = build == ShoresBuild.FELLED ? FelledMessBlock.of(((ShoresCitadel) structure).felledAt(x, y, z))
                                    : build == ShoresBuild.CRACKED ? ImpactAshlarBlock.of(((ShoresCitadel) structure).crackAt(x, y, z))
                                    : build == ShoresBuild.WINDOW ? window((ShoresCitadel) structure, x, y, z)
                                    : state(build, y, sealed);
                        sections[chunk.getSectionIndex(y)].setBlockState(dx, y & (SECTION - 1), dz, state, false);
                        if (state.getBlock() instanceof EntityBlock block)
                        {
                            var pos = new BlockPos(x, y, z);
                            var entity = block.newBlockEntity(pos, state);
                            if (entity != null)
                                chunk.setBlockEntity(entity);
                        }
                    }
                }
            }
        }
    }

    private static BlockState window(ShoresCitadel citadel, int x, int y, int z)
    {
        for (var window : citadel.windows())
        {
            int tile = window.tileAt(x, y, z);
            if (tile != HungGlass.NONE)
                return StainedGlassContent.state(window, window.facing(), tile);
        }
        throw new IllegalStateException("No window of the citadel stands at " + x + ", " + y + ", " + z);
    }

    /**
     * @param sealed whether it is part of a citadel, built of the stone nothing breaks, rather than of the way, which can be quarried
     */
    private static BlockState state(ShoresBuild build, int y, boolean sealed)
    {
        var ashlar = sealed ? ShoresContent.CITADEL_ASHLAR : ShoresContent.PALE_ASHLAR;
        var bled = sealed ? ShoresContent.CITADEL_BLED_ASHLAR : ShoresContent.BLED_ASHLAR;
        var niche = sealed ? ShoresContent.CITADEL_NICHE : ShoresContent.PALE_NICHE;
        return switch (build)
        {
            case EMPTY, AIR, WRECK, CAMP, TRANSPORT, RELIEF, CHAIN, MOORED, SARCOPHAGUS, MENHIR, URN, BARQUE, AVENUE, STELA, ALMS, CENSER, BELL, HOLD, SURVEY, FELLED, CRACKED,
                    WINDOW,
                    ALLICIUM
                    -> Blocks.AIR.defaultBlockState();
            case CRUST -> ShoresContent.TARN_CRUST.defaultBlockState();
            case FILL -> ShoresContent.SHORE_ROCK.defaultBlockState();
            case ASHLAR -> CoursedBlock.at(ashlar.defaultBlockState(), y);
            case BLED -> CoursedBlock.at(bled.defaultBlockState(), y);
            case BLED_END -> CoursedBlock.at(bled.defaultBlockState(), y).setValue(BledAshlarBlock.END, true);
            case RUNE -> (sealed ? ShoresContent.CITADEL_RUNE_ASHLAR : ShoresContent.RUNE_CUT_ASHLAR).defaultBlockState();
            case FLAGSTONE -> (sealed ? ShoresContent.CITADEL_FLAGSTONE : ShoresContent.PALE_FLAGSTONE).defaultBlockState();
            case STAIR -> (sealed ? ShoresContent.CITADEL_ASHLAR_STAIRS : ShoresContent.PALE_ASHLAR_STAIRS).defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.NORTH);
            case STAIR_SOUTH -> (sealed ? ShoresContent.CITADEL_ASHLAR_STAIRS : ShoresContent.PALE_ASHLAR_STAIRS).defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.SOUTH);
            case NICHE_BASE -> niche.defaultBlockState().setValue(PaleNicheBlock.PART, PaleNicheBlock.Part.BASE);
            case NICHE_SHAFT -> niche.defaultBlockState().setValue(PaleNicheBlock.PART, PaleNicheBlock.Part.SHAFT);
            case NICHE_ARCH -> niche.defaultBlockState().setValue(PaleNicheBlock.PART, PaleNicheBlock.Part.ARCH);
            case GLASS -> ShoresContent.CITADEL_GLASS.defaultBlockState();
            case KILN -> ShoresContent.KILN_CRUCIBLE.defaultBlockState();
            case TRACK -> ShoresContent.TRODDEN_ASH.defaultBlockState();
            case LAMP -> ShoresContent.NAVE_LAMP.defaultBlockState();
            case TALLY -> ShoresContent.TALLY_STONE.defaultBlockState();
            case GRILLE -> ShoresContent.PRECENTOR_GRILLE.defaultBlockState();
            case APPARATUS -> ShoresContent.SEALED_APPARATUS.defaultBlockState();
            case LECTERN -> AtelierContent.prop(AtelierProp.CHAINED_LECTERN).defaultBlockState().setValue(AtelierPropBlock.FACING, Direction.SOUTH);
        };
    }
}
