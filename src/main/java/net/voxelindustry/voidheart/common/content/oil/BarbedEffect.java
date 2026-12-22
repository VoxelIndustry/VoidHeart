package net.voxelindustry.voidheart.common.content.oil;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTempers;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Barbed, by Barbed Oil: thorns left in the wound, which work in deeper each half second their bearer has moved, through armour, and do nothing to one that
 * stands still. The half seconds run on however often the effect is renewed, so quick blows prick no more often than slow ones.
 */
public class BarbedEffect extends MobEffect
{
    /** What the thorns take each time, how many ticks apart, and how far their bearer must have gone meanwhile. */
    public static final float  PRICK       = 1;
    public static final int    PRICK_EVERY = 10;
    public static final double MOVED       = 0.1;

    /** Where the bearer stood when the thorns were last weighed, and when they are next. Never saved. */
    private record Barbs(Vec3 from, long next)
    {
    }

    private static final AttachmentType<Barbs> BARBS = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "oil_barbs"));

    public BarbedEffect(int color)
    {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier)
    {
        long now = level.getGameTime();
        var barbs = entity.getAttached(BARBS);
        if (barbs != null && now < barbs.next())
            return true;
        // Barbs weighed longer ago than the last tick are from an earlier wound
        boolean pricks = barbs != null && now == barbs.next() && entity.position().distanceToSqr(barbs.from()) >= MOVED * MOVED;
        entity.setAttached(BARBS, new Barbs(entity.position(), now + PRICK_EVERY));
        if (pricks)
            GlebeTempers.take(level, entity, PRICK);
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier)
    {
        return true;
    }
}
