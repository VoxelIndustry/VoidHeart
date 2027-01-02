package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.world.Land;

/** The sky each kind of land hangs under: its colour at the horizon and overhead, and how clouded it is. */
record AdriftSky(int horizon, int zenith, int cloud, int clouds)
{
    static AdriftSky of(Land land)
    {
        return switch (land)
        {
            case FROZEN -> new AdriftSky(0xE9EEF2, 0x9FC3DE, 0xF6F9FC, 8);
            case VOLCANIC -> new AdriftSky(0xE8A46C, 0x8A7F92, 0x8E8088, 6);
            case DROWNED -> new AdriftSky(0xD9E2D6, 0x7FAFBF, 0xE3E9EA, 9);
            case VERDANT -> new AdriftSky(0xEDDCB4, 0x7DB2EA, 0xF6F8FA, 6);
            case HIGHLAND -> new AdriftSky(0xE6DCCB, 0x6C9FE0, 0xF6F8FA, 7);
            case ARID -> new AdriftSky(0xF3D7A0, 0x8FBCE2, 0xF8EFE0, 2);
        };
    }
}
