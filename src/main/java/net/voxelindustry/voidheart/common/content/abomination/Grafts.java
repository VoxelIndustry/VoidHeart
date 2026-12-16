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
 * <p>
 * Its yield is a side gift, also while fed: Fruit and Sap ripen on its back and are taken by hand or with a bottle, Glow sheds light, Spores puff the
 * temper over what struck it, Shade hides it from all but the bosses beyond a few blocks, as the Lamplighter's Snuffer hides its carrier, and Essence
 * pours into a receiver beside it while it keeps to its chime.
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
        yieldTick(level, body, graft.expressed(Locus.YIELD), graft.expressed(Locus.FEED));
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

    private static void yieldTick(ServerLevel level, Abomination body, Allele yield, Allele feed)
    {
        switch (yield)
        {
            case FRUIT, SAP ->
            {
                if (!body.graftRipe() && body.ripenGraft() >= AbominationBalance.GRAFT_RIPEN_TICKS)
                    body.setGraftRipe(true);
            }
            case ESSENCE ->
            {
                if (body.tickCount % AbominationBalance.GRAFT_ESSENCE_TICKS == 0 && body.keepsHome())
                    pour(level, body, net.voxelindustry.voidheart.common.content.glebe.GlebeYields.essenceOf(feed));
            }
            default ->
            {
            }
        }
    }

    /** Pours into the first receiver with room beside where it stands. */
    private static void pour(ServerLevel level, Abomination body, net.voxelindustry.voidheart.common.content.essence.EssenceType essence)
    {
        var feet = body.blockPosition();
        var probe = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int dy = 0; dy <= 1; dy++)
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
            {
                probe.setWithOffset(feet.above(dy), side);
                var receiver = net.voxelindustry.voidheart.common.content.essence.EssenceReceivers.at(level, probe);
                if (receiver != null && receiver.spaceFor(essence) > 0)
                {
                    receiver.receive(essence, Math.min(AbominationBalance.GRAFT_ESSENCE, receiver.spaceFor(essence)));
                    return;
                }
            }
    }

    /** Takes its ripe fruit by hand, or its sap with a glass bottle; whether it gave anything. */
    static boolean take(Abomination body, net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack held)
    {
        var graft = body.design().graft();
        if (graft == null || !body.graftRipe())
            return false;
        var yield = graft.expressed(Locus.YIELD);
        net.minecraft.world.item.ItemStack given;
        if (yield == Allele.FRUIT && held.isEmpty())
            given = net.voxelindustry.voidheart.common.content.glebe.GlebeFruitItem.of(graft);
        else if (yield == Allele.SAP && held.is(net.minecraft.world.item.Items.GLASS_BOTTLE))
        {
            held.consume(1, player);
            given = new net.minecraft.world.item.ItemStack(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_SAP);
        }
        else
            return false;
        if (!player.level().isClientSide())
        {
            body.setGraftRipe(false);
            if (!player.getInventory().add(given))
                player.spawnAtLocation((ServerLevel) player.level(), given);
            body.playSound(yield == Allele.FRUIT ? net.minecraft.sounds.SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES : net.minecraft.sounds.SoundEvents.BOTTLE_FILL, 1, 1);
        }
        return true;
    }

    /** A Spores graft puffs its temper over what stands round its body when it is struck. */
    static void struckBy(ServerLevel level, Abomination body)
    {
        var graft = body.design().graft();
        if (graft == null || !body.graftFed() || graft.expressed(Locus.YIELD) != Allele.SPORES)
            return;
        var temper = graft.expressed(Locus.TEMPER);
        for (var near : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(AbominationBalance.GRAFT_SPORE_REACH),
                living -> living != body && living.isAlive()))
            GlebeTempers.affect(level, body.makerId(), temper, near, false);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR, body.getX(), body.getY() + body.getBbHeight() * 0.7, body.getZ(), 24,
                body.getBbWidth() * 0.6, body.getBbHeight() * 0.3, body.getBbWidth() * 0.6, 0.02);
    }

    /** How visible a fed Shade graft's body is to a looker past what the game worked out: a mob, bosses aside, sees it only from a few blocks. */
    public static double visibility(LivingEntity target, net.minecraft.world.entity.@org.jspecify.annotations.Nullable Entity looker)
    {
        if (!(target instanceof Abomination body) || !(looker instanceof net.minecraft.world.entity.Mob mob) || !body.graftFed()
            || mob.getType().builtInRegistryHolder().is(net.voxelindustry.voidheart.common.setup.VoidHeartTags.SHRUGS_OFF_CREATURES))
            return 1;
        var graft = body.design().graft();
        if (graft == null || graft.expressed(Locus.YIELD) != Allele.SHADE)
            return 1;
        return net.voxelindustry.voidheart.common.content.shores.pilgrim.SnufferShade.visibility(mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE));
    }
}
