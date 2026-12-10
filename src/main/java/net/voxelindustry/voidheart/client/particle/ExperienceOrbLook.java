package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Look of an experience orb on a particle: one of the smaller orbs of the vanilla orb sheet, which is grey so a tint gives its colour.
 */
final class ExperienceOrbLook
{
    static final int FULL_BRIGHT = 15728880;

    // The orb sheet holds 4 by 4 orbs, from the smallest to the largest
    private static final int SHEET_SIZE = 4;
    private static final int MAX_ICON   = 6;

    private final int   icon;
    private final float colorOffset;

    /**
     * @param largest the largest orb of the sheet it may take, from 0 for the smallest
     */
    ExperienceOrbLook(RandomSource random, int largest)
    {
        icon = random.nextInt(Math.min(largest, MAX_ICON) + 1);
        colorOffset = random.nextFloat() * Mth.TWO_PI;
    }

    float quadSize()
    {
        return 0.07F + 0.015F * icon;
    }

    /**
     * Shimmers between two colours at the pace of an experience orb's shimmer.
     */
    void applyColor(SingleQuadParticle particle, int age, int dim, int bright)
    {
        float shade = (Mth.sin((age + colorOffset) / 2F) + 1) * 0.5F;
        particle.setColor(Mth.lerp(shade, (dim >> 16 & 0xFF) / 255F, (bright >> 16 & 0xFF) / 255F),
                Mth.lerp(shade, (dim >> 8 & 0xFF) / 255F, (bright >> 8 & 0xFF) / 255F),
                Mth.lerp(shade, (dim & 0xFF) / 255F, (bright & 0xFF) / 255F));
    }

    float u0(TextureAtlasSprite sprite)
    {
        return Mth.lerp((icon % SHEET_SIZE) / (float) SHEET_SIZE, sprite.getU0(), sprite.getU1());
    }

    float u1(TextureAtlasSprite sprite)
    {
        return Mth.lerp((icon % SHEET_SIZE + 1) / (float) SHEET_SIZE, sprite.getU0(), sprite.getU1());
    }

    float v0(TextureAtlasSprite sprite)
    {
        return Mth.lerp((icon / SHEET_SIZE) / (float) SHEET_SIZE, sprite.getV0(), sprite.getV1());
    }

    float v1(TextureAtlasSprite sprite)
    {
        return Mth.lerp((icon / SHEET_SIZE + 1) / (float) SHEET_SIZE, sprite.getV0(), sprite.getV1());
    }
}
