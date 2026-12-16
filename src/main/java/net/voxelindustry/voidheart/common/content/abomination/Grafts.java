package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFeeds;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTempers;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

/**
 * What a creature's graft does while its feed is met where it stands: its temper is the creature's trait. Snaring and Soporific ride its blows, Thorned
 * pricks whatever touches it, Nourishing mends its maker's side round it now and then, and Hungry eats the loot lying round it and mends it by each kill.
 * The feed is looked at about once a second; a Void feed draws on the fields round the creature each time.
 */
public final class Grafts
{
    private Grafts()
    {
    }

    /** Looks at the feed now and then and works the temper's standing effects; called each server tick of a grafted body. */
    static void tick(ServerLevel level, Abomination body)
    {
        var graft = body.design().graft();
        if (graft == null)
            return;
        if (body.tickCount % AbominationBalance.GRAFT_FEED_TICKS == 0)
            body.setGraftFed(GlebeFeeds.met(level, body, graft.expressed(Locus.FEED)));
        if (!body.graftFed())
            return;
        var temper = graft.expressed(Locus.TEMPER);
        switch (temper)
        {
            case THORNED ->
            {
                if (body.tickCount % AbominationBalance.GRAFT_THORN_TICKS == 0)
                    for (var touching : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(AbominationBalance.GRAFT_THORN_REACH),
                            living -> living != body && living.isAlive()))
                        GlebeTempers.affect(level, body.makerId(), Allele.THORNED, touching, true);
            }
            case NOURISHING ->
            {
                if (body.tickCount % AbominationBalance.GRAFT_NOURISH_TICKS == 0)
                    for (var near : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(AbominationBalance.GRAFT_NOURISH_REACH),
                            LivingEntity::isAlive))
                        GlebeTempers.affect(level, body.makerId(), Allele.NOURISHING, near, false);
            }
            case HUNGRY ->
            {
                // A labourer hauls the loot round its chime, so it leaves it be
                if (body.tickCount % AbominationBalance.GRAFT_FEED_TICKS == 0 && body.design().calling() != Calling.LABOURER)
                    for (var item : level.getEntitiesOfClass(ItemEntity.class, body.getBoundingBox().inflate(AbominationBalance.GRAFT_HUNGRY_REACH),
                            Grafts::edible))
                        item.discard();
            }
            default ->
            {
            }
        }
    }

    /** Only loot no one threw down, and never a filled jar, whose creature it would kill. */
    private static boolean edible(ItemEntity item)
    {
        return item.isAlive() && item.getOwner() == null
               && !(item.getItem().getItem() instanceof net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem);
    }

    /** What its blow lays on what it struck. */
    static void struck(ServerLevel level, Abomination body, LivingEntity target)
    {
        var graft = body.design().graft();
        if (graft == null || !body.graftFed())
            return;
        switch (graft.expressed(Locus.TEMPER))
        {
            case SNARING -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, AbominationBalance.GRAFT_SNARE_TICKS, 1), body);
            case SOPORIFIC ->
            {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, AbominationBalance.GRAFT_SOPOR_TICKS, 0), body);
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, AbominationBalance.GRAFT_SOPOR_TICKS, 0), body);
            }
            default ->
            {
            }
        }
    }

    /** A Hungry graft mends its body by a share of its health for each kill. */
    static void killed(Abomination body)
    {
        var graft = body.design().graft();
        if (graft != null && body.graftFed() && graft.expressed(Locus.TEMPER) == Allele.HUNGRY)
            body.heal(body.getMaxHealth() * AbominationBalance.GRAFT_HUNGRY_MEND);
    }
}
