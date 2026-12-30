package net.voxelindustry.voidheart.common.content.abomination.jar;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Watch;
import net.voxelindustry.voidheart.common.content.abomination.Wounds;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A glass jar to carry a creature in. Laid in the organ's jar slot, the making fills it; emptied on a block, it lets its creature out and stays in the hand,
 * and held to a creature it takes it back in. Only its maker and their covenant's mates may do either. A filled jar holds one, never burns and never
 * despawns; broken anyway, its creature dies with it, and its creature dismissed from the organ, it empties of dust.
 */
public class GlassJarItem extends Item
{
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Ticks between looks at whether a carried jar's creature was dismissed. */
    private static final int DISMISSAL_CHECK_INTERVAL = 20;

    public GlassJarItem(Properties properties)
    {
        super(properties.stacksTo(16).fireResistant());
    }

    public static @Nullable JarredAbomination jarred(ItemStack stack)
    {
        return stack.get(VoidHeartDataComponents.JARRED);
    }

    /** A jar drawn with a creature of this design stirring in it, for a scene or a page: it holds no body, so nothing comes out of it. */
    public static ItemStack picturing(AbominationDesign design)
    {
        var stack = new ItemStack(AbominationContent.GLASS_JAR);
        var id = new UUID(0, design.seed());
        stack.set(VoidHeartDataComponents.JARRED, new JarredAbomination(design, id, id, CustomData.EMPTY));
        return stack;
    }

    /** The whole of a creature as it stands, saved as a jar keeps it, to bring it back as it was. */
    public static CustomData wholeOf(Abomination body)
    {
        try (var reporter = new ProblemReporter.ScopedCollector(body.problemPath(), LOGGER))
        {
            var output = TagValueOutput.createWithContext(reporter, body.registryAccess());
            body.saveWithoutId(output);
            return CustomData.of(output.buildResult());
        }
    }

    /** A jar holding this creature, as it stands; the creature itself is left in the world. */
    public static ItemStack holding(Abomination body)
    {
        var stack = new ItemStack(AbominationContent.GLASS_JAR);
        try (var reporter = new ProblemReporter.ScopedCollector(body.problemPath(), LOGGER))
        {
            var output = TagValueOutput.createWithContext(reporter, body.registryAccess());
            body.saveWithoutId(output);
            var makerId = body.makerId();
            stack.set(VoidHeartDataComponents.JARRED, new JarredAbomination(body.design(), makerId == null ? body.getUUID() : makerId, body.getUUID(),
                    CustomData.of(output.buildResult()), Optional.ofNullable(body.getCustomName()).map(Component::getString)));
        }
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        return stack;
    }

    // Taking a creature in -------------------------------------------------------------------------------------------

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand)
    {
        if (jarred(stack) != null || !(target instanceof Abomination body) || !body.isAlive())
            return InteractionResult.PASS;
        var makerId = body.makerId();
        if (makerId == null || !Allies.allied(player, makerId))
        {
            if (!player.level().isClientSide())
                player.sendOverlayMessage(Component.translatable("voidheart.jar.not_yours"));
            return InteractionResult.FAIL;
        }
        if (player.level() instanceof ServerLevel level)
        {
            var filled = holding(body);
            body.enterJar();
            level.playSound(null, body.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1, 0.6F);
            level.playSound(null, body.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.8F, 0.7F);
            // Filled in place: the caller empties the hand when the stack it passed runs out, so a lone jar must not be swapped for another stack.
            // A creative player's stack is a copy, so the filled jar goes to their inventory and the empty one stays.
            if (stack.getCount() == 1 && !player.hasInfiniteMaterials())
                stack.applyComponents(filled.getComponentsPatch());
            else
            {
                if (!player.hasInfiniteMaterials())
                    stack.shrink(1);
                player.getInventory().placeItemBackInInventory(filled, Prediction.SERVER_ONLY);
            }
        }
        return InteractionResult.SUCCESS;
    }

    // Letting it out -------------------------------------------------------------------------------------------------

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var stack = context.getItemInHand();
        var jarred = jarred(stack);
        var player = context.getPlayer();
        if (jarred == null)
            return InteractionResult.PASS;
        if (player != null && !Allies.allied(player, jarred.maker()))
        {
            if (!context.getLevel().isClientSide())
                player.sendOverlayMessage(Component.translatable("voidheart.jar.not_yours"));
            return InteractionResult.FAIL;
        }
        if (!(context.getLevel() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;

        var at = context.getClickedPos().relative(context.getClickedFace());
        var where = Vec3.atBottomCenterOf(at);
        var result = release(level, jarred, where, player == null ? 0 : player.getYRot() + 180, player == null ? null : player.getUUID());
        if (result == Release.BLOCKED)
            return InteractionResult.FAIL;
        if (result == Release.BARRED)
        {
            if (player != null)
                player.sendOverlayMessage(Component.translatable("voidheart.jar.watch"));
            return InteractionResult.FAIL;
        }
        if (player != null)
        {
            if (result == Release.WITHERED)
                player.sendOverlayMessage(Component.translatable("voidheart.jar.withered"));
            else if (result == Release.DISMISSED)
                player.sendOverlayMessage(Component.translatable("voidheart.jar.dismissed"));
            stack.shrink(1);
            var empty = new ItemStack(AbominationContent.GLASS_JAR);
            if (stack.isEmpty())
                player.setItemInHand(context.getHand(), empty);
            else
                player.getInventory().placeItemBackInInventory(empty, Prediction.SERVER_ONLY);
        }
        else
        {
            // Used with no player, the jar empties where it is, or it could let the same creature out again once it dies
            stack.remove(VoidHeartDataComponents.JARRED);
            stack.remove(DataComponents.MAX_STACK_SIZE);
        }
        return InteractionResult.SUCCESS;
    }

    public enum Release
    {
        /** It came out. */
        OUT,
        /** It had no place left: its maker filled every one it could take while it waited. The jar empties of dust. */
        WITHERED,
        /** Its maker dismissed it from the organ. The jar empties of dust. */
        DISMISSED,
        /** It stands in its maker's watch, or would once out, and won't come out in the depths; the jar stays full. */
        BARRED,
        /** It couldn't come out here, or is already out; the jar stays full. */
        BLOCKED
    }

    /** Lets the creature out at this spot, keeping its maker's place for it. */
    public static Release release(ServerLevel level, JarredAbomination jarred, Vec3 where, float yaw)
    {
        return release(level, jarred, where, yaw, null);
    }

    /**
     * Lets the creature out at this spot, keeping its maker's place for it. Let out by a mate, a follower is lent to them until it is jarred again.
     */
    public static Release release(ServerLevel level, JarredAbomination jarred, Vec3 where, float yaw, @Nullable UUID releaser)
    {
        if (jarred.saved().isEmpty())
            return Release.BLOCKED;
        var roster = AbominationRoster.get(level.getServer());
        if (roster.doomed(jarred.body()))
        {
            level.playSound(null, where.x, where.y, where.z, SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.8F, 0.6F);
            return Release.DISMISSED;
        }
        var size = jarred.design().size();
        var held = roster.placeOf(jarred.maker(), jarred.body());
        var open = AbominationRoster.openTo(level.getServer(), jarred.maker());
        // Holding none, it is given one as it comes out
        var place = held.or(() -> roster.placeFor(jarred.maker(), size, jarred.design().calling(), open));
        if (place.isEmpty())
        {
            level.playSound(null, where.x, where.y, where.z, SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.8F, 0.6F);
            return Release.WITHERED;
        }
        if (level.getEntity(jarred.body()) != null)
            return Release.BLOCKED;
        if (Watch.barred(level, place.get()))
            return Release.BARRED;

        var loaded = EntityType.loadEntityRecursive(Abomination.typeOf(size), jarred.saved().copyTag(), level, EntitySpawnReason.BUCKET, entity ->
        {
            entity.snapTo(where.x, where.y, where.z, yaw, 0);
            return entity;
        });
        if (!(loaded instanceof Abomination body))
            return Release.BLOCKED;
        body.setDeltaMovement(Vec3.ZERO);
        body.setTarget(null);
        body.unsettle();
        body.lendTo(releaser);
        if (!level.addFreshEntity(body))
            return Release.BLOCKED;
        if (held.isEmpty())
        {
            roster.claim(jarred.maker(), size, jarred.design().calling(), open, body.getUUID());
            body.sight(false);
        }
        body.settle(level);
        level.playSound(null, where.x, where.y, where.z, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1, 0.6F);
        level.playSound(null, where.x, where.y, where.z, SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.8F, 0.6F);
        return Release.OUT;
    }

    /** A jar whose creature its maker dismissed empties of dust once it is found: carried, or loaded lying on the ground; whether it did. */
    public static boolean emptyIfDismissed(ServerLevel level, ItemStack stack)
    {
        var jarred = jarred(stack);
        if (jarred == null || jarred.saved().isEmpty() || !AbominationRoster.get(level.getServer()).doomed(jarred.body()))
            return false;
        stack.remove(VoidHeartDataComponents.JARRED);
        stack.remove(DataComponents.MAX_STACK_SIZE);
        return true;
    }

    /**
     * A jar whose creature was named from the organ while it rested inside takes up the name it will come out bearing; whether it changed. The name stays
     * in the roster until the creature is let out and takes it itself.
     */
    public static boolean renameIfNamed(ServerLevel level, ItemStack stack)
    {
        var jarred = jarred(stack);
        if (jarred == null || jarred.saved().isEmpty())
            return false;
        var given = AbominationRoster.get(level.getServer()).givenName(jarred.body());
        if (given.isEmpty() || given.filter(name -> !name.isBlank()).equals(jarred.name()))
            return false;
        stack.set(VoidHeartDataComponents.JARRED, jarred.named(given.get()));
        return true;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot)
    {
        if (owner.tickCount % DISMISSAL_CHECK_INTERVAL != 0)
            return;
        if (emptyIfDismissed(level, stack))
            level.playSound(null, owner.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.6F, 0.6F);
        else
            renameIfNamed(level, stack);
    }

    // A jar broken -------------------------------------------------------------------------------------------------------

    /** Burnt it can't be, but struck or blown apart as an item, its creature dies with it. */
    @Override
    public void onDestroyed(ItemEntity entity)
    {
        if (entity.level() instanceof ServerLevel level)
            LostJars.lose(level, entity.getItem());
    }

    // Naming -------------------------------------------------------------------------------------------------------------

    @Override
    public Component getName(ItemStack stack)
    {
        var jarred = jarred(stack);
        if (jarred == null)
            return super.getName(stack);
        return Component.translatable("item.voidheart.glass_jar.filled", jarred.name().<Component>map(Component::literal)
                .orElseGet(() -> Component.translatable(Abomination.typeOf(jarred.design().size()).getDescriptionId())));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var jarred = jarred(stack);
        if (jarred == null)
            return;
        var design = jarred.design();
        tooltip.accept(Component.translatable("voidheart.jar.body",
                Component.translatable(design.form().translationKey()),
                BodyShape.roleOf(design)).withStyle(ChatFormatting.GRAY));
        // Told only while there is something to mend
        int wound = jarred.saved().isEmpty() ? 0 : Wounds.stage(jarred.health(), jarred.mostHealth());
        if (wound > 0)
            tooltip.accept(Component.translatable("voidheart.organ.roster.wound." + wound).withStyle(ChatFormatting.DARK_RED));
        for (var part : design.parts())
            tooltip.accept(Component.translatable(part.translationKey()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
