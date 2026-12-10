package net.voxelindustry.voidheart.client.shores;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.WaterDropParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Vanilla's rain splash, darkened to the Weeping's black blood. */
public class WeepingSplashParticle extends WaterDropParticle
{
    public WeepingSplashParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        setColor(WeepingWeather.SPLASH_RED, WeepingWeather.SPLASH_GREEN, WeepingWeather.SPLASH_BLUE);
    }
}
