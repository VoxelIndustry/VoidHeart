package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.voxelindustry.voidheart.api.glebe.TemperContact;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFeeds;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTempers;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.TemperTouch;

/**
 * What a creature's graft does while its feed is met where it stands: its temper is the creature's trait. Snaring and Soporific ride its blows, Thorned
 * pricks whatever touches it, Nourishing mends its maker's side round it now and then, and Hungry eats the loot lying round it and mends it by each kill.
 * The feed is looked at about once a second; a Void feed draws on the fields round the creature each time.
 * <p>
 * Its yield is a side gift, also while fed: Fruit and Sap ripen on its back and are taken by hand or with a bottle, Glow sheds light, Spores puff the
 * temper over what struck it, Shade hides it from all but the bosses beyond a few blocks, as the Lamplighter's Snuffer hides its carrier, and Essence
 * pours into a receiver beside it while it keeps to its chime.
 * <p>
 * A labourer whose graft spreads by Runner or Spore sows its strain round its chime as it works: a Runner leaves a cell where it walks now and then, a
 * Spore drops one a few blocks off now and then. Every cell it sows is one planting under its maker, sharing the scion's reach, so it stops once that is
 * filled and never creeps without end; only within its chime's ring, only where a glebe may grow and hold, and only where the strain is fed. The planting
 * outlives it as an ordinary glebe.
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
        sow(level, body, graft);
        var temper = graft.expressed(Locus.TEMPER);
        switch (temper.kind())
        {
            case THORNED ->
            {
                if (body.tickCount % AbominationBalance.GRAFT_THORN_TICKS == 0)
                    for (var touching : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(AbominationBalance.GRAFT_THORN_REACH),
                            living -> living != body && living.isAlive()))
                        if (GlebeTempers.harms(level, body.makerId(), touching))
                            touching.hurtServer(level, level.damageSources().sweetBerryBush(), AbominationBalance.GRAFT_THORN_DAMAGE);
            }
            case NOURISHING ->
            {
                if (body.tickCount % AbominationBalance.GRAFT_NOURISH_TICKS == 0)
                    for (var near : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(AbominationBalance.GRAFT_NOURISH_REACH),
                            LivingEntity::isAlive))
                        GlebeTempers.lay(level, body.makerId(), TemperTouch.grown(Allele.NOURISHING, false), near);
            }
            case HUNGRY ->
            {
                // A labourer hauls the loot round its chime, so it leaves it be
                if (body.tickCount % AbominationBalance.GRAFT_FEED_TICKS == 0 && body.design().calling() != Calling.LABOURER)
                    for (var item : level.getEntitiesOfClass(ItemEntity.class, body.getBoundingBox().inflate(AbominationBalance.GRAFT_HUNGRY_REACH),
                            item -> edible(level, item)))
                        item.discard();
            }
            case null, default ->
            {
            }
        }
    }

    /**
     * Marks what a player dropped dying as theirs to come back for, never loot. Kept on the item itself and saved with it, so it holds over a restart for
     * the item's whole life, whatever else dies meanwhile.
     */
    private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Boolean> SPARED =
            net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(net.voxelindustry.voidheart.VoidHeart.MODID, "spared_by_grafts"),
                    builder -> builder.persistent(com.mojang.serialization.Codec.BOOL));
    /** How far round a player's death their belongings are marked: further than they scatter on the tick they fall. */
    private static final double SPARED_REACH = 8;

    static void register()
    {
        // Fired once the player's belongings lie on the ground, before any has had a tick to fly off
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            if (entity instanceof net.minecraft.world.entity.player.Player && entity.level() instanceof ServerLevel level)
                for (var item : level.getEntitiesOfClass(ItemEntity.class, entity.getBoundingBox().inflate(SPARED_REACH), item -> item.tickCount == 0))
                    item.setAttached(SPARED, true);
        });
    }

    /** Only loot no one threw down or dropped dying, and never a filled jar, whose creature it would kill. */
    private static boolean edible(ServerLevel level, ItemEntity item)
    {
        return item.isAlive() && item.getOwner() == null && !item.hasAttached(SPARED)
               && !(item.getItem().getItem() instanceof net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem);
    }

    /** What its blow lays on what it struck. */
    static void struck(ServerLevel level, Abomination body, LivingEntity target)
    {
        var graft = body.design().graft();
        if (graft == null || !body.graftFed())
            return;
        switch (graft.expressed(Locus.TEMPER).kind())
        {
            case SNARING -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, AbominationBalance.GRAFT_SNARE_TICKS, 1), body);
            case SOPORIFIC ->
            {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, AbominationBalance.GRAFT_SOPOR_TICKS, 0), body);
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, AbominationBalance.GRAFT_SOPOR_TICKS, 0), body);
            }
            case null, default -> GlebeTempers.brought(level, body.makerId(), TemperTouch.grown(graft.expressed(Locus.TEMPER), false), target,
                    TemperContact.Source.GRAFT);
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
        switch (yield.kind())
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
            case null, default ->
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
        var bottle = net.minecraft.world.item.ItemStack.EMPTY;
        if (yield == Allele.FRUIT && held.isEmpty())
            given = net.voxelindustry.voidheart.common.content.glebe.GlebeFruitItem.of(graft);
        else if (yield == Allele.SAP && !(bottle = bottle(player, held)).isEmpty())
            given = net.voxelindustry.voidheart.common.content.glebe.GlebeSapItem.of(graft);
        else
            return false;
        if (!player.level().isClientSide())
        {
            if (!bottle.isEmpty())
                bottle.consume(1, player);
            body.setGraftRipe(false);
            body.remember(AbominationMemoir.Moment.PICKED);
            if (!player.getInventory().add(given))
                player.spawnAtLocation((ServerLevel) player.level(), given);
            body.playSound(yield == Allele.FRUIT ? net.minecraft.sounds.SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES : net.minecraft.sounds.SoundEvents.BOTTLE_FILL, 1, 1);
        }
        return true;
    }

    /** The bottle sap is taken in: the one held, or one from a Void Armor wearer's pack, since their hands hold only its racks. */
    private static net.minecraft.world.item.ItemStack bottle(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack held)
    {
        return held.is(net.minecraft.world.item.Items.GLASS_BOTTLE) ? held
                : net.voxelindustry.voidheart.common.content.armor.ArmorHotbar.fromPack(player, carried -> carried.is(net.minecraft.world.item.Items.GLASS_BOTTLE));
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
        {
            var touch = TemperTouch.grown(temper, net.voxelindustry.voidheart.common.content.fight.TerrainFire.shrugsOff(near));
            GlebeTempers.lay(level, body.makerId(), touch, near);
            GlebeTempers.brought(level, body.makerId(), touch, near, TemperContact.Source.SPORES);
        }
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

    /** Sows the strain about a labourer's chime, by its spread's way and pace. */
    private static void sow(ServerLevel level, Abomination body, net.voxelindustry.voidheart.common.content.glebe.Genome graft)
    {
        var spread = graft.expressed(Locus.SPREAD);
        int every = spread == Allele.RUNNER ? AbominationBalance.GRAFT_RUNNER_TICKS : spread == Allele.SPORE ? AbominationBalance.GRAFT_SPORE_TICKS : 0;
        if (every == 0 || body.tickCount % every != 0 || body.design().calling() != Calling.LABOURER)
            return;
        var home = body.home();
        if (body.chime() == null || home == null || !net.voxelindustry.voidheart.common.content.glebe.GlebeState.growsIn(level))
            return;
        var feet = body.blockPosition();
        if (spread == Allele.SPORE)
        {
            double angle = body.getRandom().nextDouble() * Math.PI * 2;
            double far = AbominationBalance.GRAFT_SPORE_LEAST + body.getRandom().nextDouble() * (AbominationBalance.GRAFT_SPORE_MOST - AbominationBalance.GRAFT_SPORE_LEAST);
            feet = surface(level, feet.offset((int) Math.round(Math.cos(angle) * far), 0, (int) Math.round(Math.sin(angle) * far)));
            if (feet == null)
                return;
        }
        var habit = graft.expressed(Locus.HABIT);
        var at = habit == Allele.ROOT ? feet.below() : habit == Allele.CANOPY ? feet.above(2) : feet;
        // Only within the ring the labourer works, measured as its labour measures it
        double dx = at.getX() + 0.5 - home.x;
        double dz = at.getZ() + 0.5 - home.z;
        if (dx * dx + dz * dz > body.ring() * body.ring())
            return;
        var maker = body.makerId();
        var state = net.voxelindustry.voidheart.common.content.glebe.GlebeState.get(level);
        if (state.glebe().cell(at.asLong()) != null || !state.mayHold(level, at, graft, maker))
            return;
        // Planting numbers are each level's own: only sow on into one that is still its maker's of this very strain, never a stranger's that took its number
        int planting = body.graftPlanting();
        var sownInto = planting >= 0 ? state.glebe().planting(planting) : null;
        if (sownInto != null && java.util.Objects.equals(state.ownerOf(sownInto.lineage()), maker) && sownInto.genome().equals(graft))
            state.sow(level, planting, at);
        else
            body.setGraftPlanting(state.plant(level, graft, at, maker).id());
    }

    /** The open feet over ground in the column, within a couple of blocks of the height given, or null. */
    private static net.minecraft.core.@org.jspecify.annotations.Nullable BlockPos surface(ServerLevel level, net.minecraft.core.BlockPos near)
    {
        for (int dy = 2; dy >= -2; dy--)
        {
            var pos = near.above(dy);
            if (level.getBlockState(pos).canBeReplaced() && !level.getBlockState(pos.below()).canBeReplaced())
                return pos;
        }
        return null;
    }
}
