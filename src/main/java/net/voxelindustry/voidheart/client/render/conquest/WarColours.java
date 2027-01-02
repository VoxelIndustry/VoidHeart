package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.client.render.conquest.Voxels.Stuff;
import net.voxelindustry.voidheart.common.content.conquest.world.Ground;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;

import static net.voxelindustry.voidheart.client.render.conquest.WarLand.mix;
import static net.voxelindustry.voidheart.client.render.conquest.WarLand.shade;

/** What each kind of land is coloured and wooded with. */
final class WarColours
{
    private static final int STRATUM = 3;

    private WarColours()
    {
    }

    static int ground(Land land, Ground ground, boolean steep, boolean high)
    {
        int plain = plain(land);
        if (high && (land == Land.FROZEN || land == Land.HIGHLAND))
            return 0xEEF2F6;
        if (steep)
            return mix(plain, rock(land), 0.7);
        return switch (ground)
        {
            case PLAIN, WATER -> plain;
            case COAST -> mix(plain, 0xE6D9A6, 0.55);
            case FOREST -> mix(plain, land == Land.VOLCANIC ? 0x3A3230 : 0x3E6B38, 0.42);
            case HILLS -> mix(plain, rock(land), 0.45);
            case PASS -> mix(plain, rock(land), 0.7);
            case MARSH -> mix(plain, 0x4C6A55, 0.6);
        };
    }

    private static int plain(Land land)
    {
        return switch (land)
        {
            case FROZEN -> 0xD3DEE6;
            case VOLCANIC -> 0x5A4B48;
            case DROWNED -> 0x86A57E;
            case VERDANT -> 0x79AE52;
            case HIGHLAND -> 0x9BA768;
            case ARID -> 0xDABB78;
        };
    }

    private static int rock(Land land)
    {
        return switch (land)
        {
            case FROZEN -> 0x8894A2;
            case VOLCANIC -> 0x3B3336;
            case DROWNED -> 0x7C8378;
            case VERDANT -> 0x8B8078;
            case HIGHLAND -> 0x77706E;
            case ARID -> 0xB5764A;
        };
    }

    static int rock(Land land, int y, double chance)
    {
        double band = Math.floorMod(y, 2 * STRATUM) < STRATUM ? 0.74 : 0.62;
        return shade(rock(land), band + 0.12 * chance);
    }

    static int water(Land land, Ground ground)
    {
        if (land == Land.VOLCANIC)
            return 0xE2611F;
        if (ground == Ground.MARSH)
            return 0x46664F;
        return land == Land.FROZEN ? 0x7FB0CC : land == Land.DROWNED ? 0x3F8C96 : 0x3E78B4;
    }

    static int road(Land land)
    {
        return switch (land)
        {
            case FROZEN -> 0xA39A92;
            case VOLCANIC -> 0x857468;
            case ARID -> 0xB99461;
            default -> 0xB09A72;
        };
    }

    /** How likely each cell is to bear a tree, before the woods thicken and thin. */
    static double trees(Land land, Ground ground)
    {
        double wooded = switch (ground)
        {
            case FOREST -> 0.24;
            case PLAIN, HILLS -> 0.025;
            case MARSH -> 0.05;
            default -> 0.008;
        };
        return land == Land.ARID ? wooded * 0.35 : land == Land.VOLCANIC ? wooded * 0.5 : wooded;
    }

    static void tree(Voxels voxels, Land land, int x, int y, int z, double grown)
    {
        int tall = grown > 0.6 ? 3 : 2;
        double shade = 0.85 + 0.3 * grown;
        switch (land)
        {
            case ARID ->
            {
                voxels.box(x, y, z, 1, tall, 1, shade(0x5E8A46, shade), Stuff.LEAF);
                if (tall == 3)
                    voxels.set(x + 1, y + 1, z, shade(0x5E8A46, shade), Stuff.LEAF);
            }
            case VOLCANIC -> voxels.box(x, y, z, 1, tall + 1, 1, shade(0x2B2223, shade), Stuff.LEAF);
            case FROZEN ->
            {
                voxels.set(x, y, z, 0x4A3524, Stuff.LEAF);
                voxels.box(x, y + 1, z, 1, tall, 1, shade(0x3D6A5C, shade), Stuff.LEAF);
                voxels.set(x, y + 1 + tall, z, 0xEEF3F7, Stuff.LEAF);
            }
            default ->
            {
                int leaf = shade(land == Land.DROWNED ? 0x4E7A4A : land == Land.HIGHLAND ? 0x42693C : 0x2F6A35, shade);
                voxels.set(x, y, z, 0x4A3524, Stuff.LEAF);
                voxels.box(x, y + 1, z, 1, tall, 1, leaf, Stuff.LEAF);
                if (grown > 0.85)
                    voxels.box(x, y + 2, z, 2, 2, 2, leaf, Stuff.LEAF);
            }
        }
    }
}
