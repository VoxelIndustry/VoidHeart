package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.palatine.GlyphBlock;
import net.voxelindustry.voidheart.common.content.palatine.JoiningBlock;
import net.voxelindustry.voidheart.common.content.palatine.ModuleBlock;
import net.voxelindustry.voidheart.common.content.palatine.PalatineLeafBlock;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent;

/**
 * Turns what a plan writes into the halls' blocks. Patterned stone takes its part of the pattern from where it stands, and carved bands, glyphs and
 * light strips join their neighbours as the plan has them, so the halls written, knitted and laid by hand all join alike.
 */
public final class PalatineBlocks
{
    /** What the plan holds at another place, for the blocks that join their neighbours. */
    @FunctionalInterface
    public interface Neighbours
    {
        PalatineMaterial at(int x, int y, int z);
    }

    private static BlockState[] ashlar;
    private static BlockState[] veins;
    private static BlockState[] panels;
    private static BlockState[] hull;
    private static volatile BlockState[] byMaterial;

    private PalatineBlocks()
    {
    }

    /** The block for a material that joins nothing; carved bands, glyphs and light strips come out unjoined. */
    public static BlockState state(PalatineMaterial material, int x, int y, int z)
    {
        if (byMaterial == null)
            build();
        return switch (material)
        {
            case STONE -> ashlar[index(ModuleBlock.ASHLAR, x, y, z)];
            case GREEN -> veins[index(ModuleBlock.VEINS, x, y, z)];
            case SCRIPT -> GlyphBlock.scrolling(byMaterial[material.ordinal()], x, y, z);
            case METAL -> panels[index(ModuleBlock.PANELS, x, y, z)];
            case PLATE -> hull[index(ModuleBlock.HULL, x, y, z)];
            case WICKET_NORTH, FALSE_NORTH -> PalatineLeafBlock.closed(Direction.NORTH, material.isWicket(), x, y, z);
            case WICKET_EAST, FALSE_EAST -> PalatineLeafBlock.closed(Direction.EAST, material.isWicket(), x, y, z);
            case WICKET_SOUTH, FALSE_SOUTH -> PalatineLeafBlock.closed(Direction.SOUTH, material.isWicket(), x, y, z);
            case WICKET_WEST, FALSE_WEST -> PalatineLeafBlock.closed(Direction.WEST, material.isWicket(), x, y, z);
            default -> byMaterial[material.ordinal()];
        };
    }

    public static BlockState state(PalatineMaterial material, int x, int y, int z, Neighbours neighbours)
    {
        var state = state(material, x, y, z);
        return switch (material)
        {
            case CARVED, CARVED_DARK -> JoiningBlock.joined(state, direction -> carved(neighbours.at(x + direction.getStepX(), y + direction.getStepY(), z + direction.getStepZ())));
            case LIGHT, LIGHT_DEAD -> JoiningBlock.joined(state, direction -> strip(neighbours.at(x + direction.getStepX(), y + direction.getStepY(), z + direction.getStepZ())));
            case GLYPH, GLYPH_DEAD -> GlyphBlock.oriented(state, direction -> glyph(neighbours.at(x + direction.getStepX(), y + direction.getStepY(), z + direction.getStepZ())));
            default -> state;
        };
    }

    /** Whether a material's block depends on its neighbours. */
    public static boolean joins(PalatineMaterial material)
    {
        return carved(material) || glyph(material) || strip(material);
    }

    /** Those gone dark join those still lit, across the edge of a pylon's field. */
    private static boolean strip(PalatineMaterial material)
    {
        return material == PalatineMaterial.LIGHT || material == PalatineMaterial.LIGHT_DEAD;
    }

    private static boolean glyph(PalatineMaterial material)
    {
        return material == PalatineMaterial.GLYPH || material == PalatineMaterial.GLYPH_DEAD;
    }

    /** Lit and dark bands join each other, so a band may run on dark where the light stops. */
    private static boolean carved(PalatineMaterial material)
    {
        return material == PalatineMaterial.CARVED || material == PalatineMaterial.CARVED_DARK;
    }

    private static int index(ModuleBlock.Module module, int x, int y, int z)
    {
        return (Math.floorMod(x, module.sizeX()) * module.sizeY() + Math.floorMod(y, module.sizeY())) * module.sizeZ() + Math.floorMod(z, module.sizeZ());
    }

    private static BlockState[] states(Block block, ModuleBlock.Module module)
    {
        var states = new BlockState[module.sizeX() * module.sizeY() * module.sizeZ()];
        for (int x = 0; x < module.sizeX(); x++)
        {
            for (int y = 0; y < module.sizeY(); y++)
            {
                for (int z = 0; z < module.sizeZ(); z++)
                    states[index(module, x, y, z)] = module.at(block.defaultBlockState(), x, y, z);
            }
        }
        return states;
    }

    private static synchronized void build()
    {
        if (byMaterial != null)
            return;
        ashlar = states(PalatineContent.STONE, ModuleBlock.ASHLAR);
        veins = states(PalatineContent.GREEN, ModuleBlock.VEINS);
        panels = states(PalatineContent.METAL, ModuleBlock.PANELS);
        hull = states(WreckContent.PLATE, ModuleBlock.HULL);
        var built = new BlockState[PalatineMaterial.values().length];
        for (var material : PalatineMaterial.values())
        {
            built[material.ordinal()] = switch (material)
            {
                case AIR -> Blocks.AIR.defaultBlockState();
                case STONE -> PalatineContent.STONE.defaultBlockState();
                case GREEN -> PalatineContent.GREEN.defaultBlockState();
                case METAL -> PalatineContent.METAL.defaultBlockState();
                case DECK -> PalatineContent.MOSAIC.defaultBlockState();
                case MOSAIC_SLATE -> PalatineContent.MOSAIC_SLATE.defaultBlockState();
                case MOSAIC_GREEN -> PalatineContent.MOSAIC_GREEN.defaultBlockState();
                case CARVED -> PalatineContent.CARVED.defaultBlockState();
                case CARVED_DARK -> PalatineContent.CARVED_DARK.defaultBlockState();
                case SHARD -> PalatineContent.SHARD.defaultBlockState();
                case GLYPH, SCRIPT -> PalatineContent.GLYPH.defaultBlockState();
                case PASSAGE -> ForgeContent.PASSAGE.defaultBlockState();
                case FIRE -> ForgeContent.FIRE.defaultBlockState();
                case COALS -> ForgeContent.COALS.defaultBlockState();
                case REEDED -> PalatineContent.REEDED.defaultBlockState();
                case GLASS -> PalatineContent.GLASS.defaultBlockState();
                case LIGHT -> PalatineContent.LIGHT.defaultBlockState();
                case SOCKET -> PalatineContent.SOCKET.defaultBlockState();
                case CONDUIT -> PalatineContent.CONDUIT.defaultBlockState();
                case STAIR_NORTH -> stair(Direction.NORTH);
                case STAIR_EAST -> stair(Direction.EAST);
                case STAIR_SOUTH -> stair(Direction.SOUTH);
                case STAIR_WEST -> stair(Direction.WEST);
                case CRACKED -> PalatineContent.CRACKED.defaultBlockState();
                case SCORCHED -> PalatineContent.SCORCHED.defaultBlockState();
                case LIGHT_DEAD -> PalatineContent.LIGHT_DARK.defaultBlockState();
                case GLYPH_DEAD -> PalatineContent.GLYPH_DARK.defaultBlockState();
                case PLATE -> WreckContent.PLATE.defaultBlockState();
                case PLATE_TORN -> WreckContent.PLATE_TORN.defaultBlockState();
                case GIRDER -> WreckContent.GIRDER.defaultBlockState();
                case GRILLE -> WreckContent.GRILLE.defaultBlockState();
                case EYE -> WreckContent.LENS.defaultBlockState();
                case WRECK_STAIR_NORTH -> plate(Direction.NORTH);
                case WRECK_STAIR_EAST -> plate(Direction.EAST);
                case WRECK_STAIR_SOUTH -> plate(Direction.SOUTH);
                case WRECK_STAIR_WEST -> plate(Direction.WEST);
                case WICKET_NORTH, WICKET_EAST, WICKET_SOUTH, WICKET_WEST, FALSE_NORTH, FALSE_EAST, FALSE_SOUTH, FALSE_WEST -> PalatineContent.LEAF.defaultBlockState();
            };
        }
        byMaterial = built;
    }

    private static BlockState plate(Direction climbs)
    {
        return WreckContent.PLATE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, climbs);
    }

    /** A stair whose high side faces the way it climbs. */
    private static BlockState stair(Direction climbs)
    {
        return PalatineContent.STAIRS.defaultBlockState().setValue(StairBlock.FACING, climbs);
    }
}
