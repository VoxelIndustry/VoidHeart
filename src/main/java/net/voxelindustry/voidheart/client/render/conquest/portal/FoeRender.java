package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HoglinRenderState;
import net.minecraft.client.renderer.entity.state.HorseRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PhantomRenderState;
import net.minecraft.client.renderer.entity.state.RavagerRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.Variant;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.voxelindustry.voidheart.client.render.RetypingCollector;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws those who come for a landing at full size, on the game's own bodies: people in the gear of their world's colours, riders, beasts and golems in skins of
 * their own. Each body is a stand-in that is in no level, posed as its {@link Fray.Foe} is.
 */
final class FoeRender
{
    private static final Identifier GOLEM  = Identifier.withDefaultNamespace("textures/entity/iron_golem/iron_golem.png");
    private static final Identifier WINGED = Identifier.withDefaultNamespace("textures/entity/phantom/phantom.png");
    private static final Identifier BRASS  = own("automaton"), GIANT = own("giant"), OLDEST = own("oldest"), FEATHERED = own("flier");

    private static final String[]  WOLVES = { "woods", "ashen", "black", "rusty" };
    private static final Variant[] HORSES = { Variant.BROWN, Variant.DARK_BROWN, Variant.CHESTNUT, Variant.BLACK };
    /** What a world's levies and riders wear, a colour a world. */
    private static final int[]     COLOURS = { 0xA8322A, 0x2F5C9C, 0x3E7A46, 0xB8862C, 0x6A3C86, 0x2E7C80 };
    private static final int       WHITE = 0xEFE8D8, FOREST = 0x5C7A44, EMBER = 0x8C3B26, DUSK = 0x3C5C9C, HEALS = 0x7FC46A;

    private static final float SADDLE = 0.84F, AUTOMATON_TALL = 0.75F, GIANT_TALL = 2.2F, OLDEST_TALL = 3, BRUTE_TALL = 1.5F, ELDEST_TALL = 2, KING_TALL = 1.35F, SAINT_TALL = 1.5F;
    private static final float HOVERS = 0.45F, BOBS = 0.12F, LUNGES = 0.45F, SINKS = 1.4F, GOLEM_BLOW = 10;

    /** @param colour of a world's people */
    private record Kind(Breed breed, int colour, int variant)
    {
    }

    private static final Map<Kind, LivingEntity>          BODIES = new HashMap<>();
    private static final Map<EntityType<?>, LivingEntity> MOUNTS = new HashMap<>();
    private static @Nullable ClientLevel                  level;

    private FoeRender()
    {
    }

    private static Identifier own(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/conquest/" + name + ".png");
    }

    static void clear()
    {
        BODIES.clear();
        MOUNTS.clear();
        level = null;
    }

    static void submit(Fray fray, Door.Seen seen, FarLanding landing, int slot, SubmitNodeCollector root, CameraRenderState camera, float partial)
    {
        if (fray.foes.isEmpty() && fray.flying.isEmpty())
            return;
        var minecraft = Minecraft.getInstance();
        if (level != minecraft.level)
        {
            clear();
            level = minecraft.level;
        }
        int colour = COLOURS[Math.floorMod(Long.hashCode(landing.spec.seed() * 31), COLOURS.length)];
        float time = minecraft.level.getGameTime() % 24_000 + partial;
        for (var foe : fray.foes)
            foe(foe, seen, landing, new Drawn(root, slot, camera, time, colour), partial);
        for (var shot : fray.flying)
            shot(shot, seen, landing, retyped(root, slot, null, null), partial);
    }

    private record Drawn(SubmitNodeCollector root, int slot, CameraRenderState camera, float time, int colour)
    {
        void body(LivingEntityRenderState state, PoseStack poseStack, @Nullable Identifier from, @Nullable Identifier to)
        {
            Minecraft.getInstance().getEntityRenderDispatcher().submit(state, camera, 0, 0, 0, poseStack, retyped(root, slot, from, to));
        }
    }

    /** With one texture laid in another's place, and what else that body wears left out. */
    private static SubmitNodeCollector retyped(SubmitNodeCollector root, int slot, @Nullable Identifier from, @Nullable Identifier to)
    {
        return new RetypingCollector(root, true, type ->
        {
            var texture = RetypingCollector.textureOf(type);
            return from == null ? GatePipelines.body(texture, slot) : from.equals(texture) ? GatePipelines.body(to, slot) : null;
        });
    }

    private static void foe(Fray.Foe foe, Door.Seen seen, FarLanding landing, Drawn drawn, float partial)
    {
        float x = foe.x(partial), z = foe.z(partial), yaw = foe.yaw(partial), blow = foe.breed.shoots == null ? foe.blow(partial) : 0;
        boolean lunges = foe.breed == Breed.PACKBEAST || foe.breed == Breed.FLIER || foe.breed == Breed.KNIGHT || foe.breed == Breed.KING;
        float hovers = foe.breed == Breed.SAINT && !foe.down() ? HOVERS + BOBS * (float) Math.sin((drawn.time + foe.own * 60) * 0.09) : 0;

        var poseStack = new PoseStack();
        poseStack.mulPose(seen.fromDoor());
        // By the ground under its fore feet: the step behind them is what it hides from the portal
        poseStack.translate(x, GhostRender.stands(landing, x, z + foe.half * 0.6F) + foe.lift(partial) + hovers - foe.sunk(partial) * SINKS * foe.half, z);
        poseStack.rotateDegrees(Axis.YP, -yaw);
        poseStack.rotateDegrees(Axis.ZP, foe.number % 2 == 0 ? foe.tipped(partial) : -foe.tipped(partial));
        if (lunges)
            poseStack.translate(0, 0, LUNGES * (float) Math.sin(blow * Math.PI));

        if (foe.breed == Breed.GUN || foe.breed == Breed.ENGINE)
        {
            FoeBoxes.machine(foe.breed == Breed.ENGINE, foe.blow(partial), foe.flinches(), poseStack, retyped(drawn.root, drawn.slot, null, null));
            return;
        }
        var state = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(body(foe, drawn.colour), 1);
        if (!(state instanceof LivingEntityRenderState living))
            return;
        pose(living, foe, drawn, partial);
        switch (living)
        {
            case AvatarRenderState person -> person(person, foe, drawn, poseStack, partial);
            case IronGolemRenderState golem ->
            {
                golem.attackTicksRemaining = blow > 0 ? GOLEM_BLOW * (1 - blow) : 0;
                golem.scale = foe.breed == Breed.AUTOMATON ? AUTOMATON_TALL : foe.breed == Breed.GIANT ? GIANT_TALL : OLDEST_TALL;
                drawn.body(golem, poseStack, GOLEM, foe.breed == Breed.AUTOMATON ? BRASS : foe.breed == Breed.GIANT ? GIANT : OLDEST);
            }
            case PhantomRenderState winged ->
            {
                winged.flapTime = drawn.time * 1.6F + foe.own * 90;
                winged.xRot = -8;
                winged.size = 1;
                drawn.body(winged, poseStack, WINGED, FEATHERED);
            }
            case WolfRenderState wolf ->
            {
                wolf.isAngry = true;
                wolf.tailAngle = 1.54F;
                wolf.texture = Identifier.withDefaultNamespace("textures/entity/wolf/wolf_" + WOLVES[foe.number % WOLVES.length] + "_angry.png");
                wolf.scale = 1.15F;
                drawn.body(wolf, poseStack, null, null);
            }
            case HoglinRenderState brute ->
            {
                brute.attackAnimationRemainingTicks = blow > 0 ? Math.round(GOLEM_BLOW * (1 - blow)) : 0;
                brute.scale = BRUTE_TALL;
                drawn.body(brute, poseStack, null, null);
            }
            case RavagerRenderState eldest ->
            {
                eldest.attackTicksRemaining = blow > 0 ? GOLEM_BLOW * (1 - blow) : 0;
                eldest.scale = ELDEST_TALL;
                drawn.body(eldest, poseStack, null, null);
            }
            default -> drawn.body(living, poseStack, null, null);
        }
    }

    /** Turns nothing by itself: the way it faces is laid by whoever draws it. */
    private static void pose(LivingEntityRenderState state, Fighter fighter, Drawn drawn, float partial)
    {
        state.bodyRot = state.yRot = state.xRot = 0;
        state.walkAnimationPos = fighter.strode(partial);
        state.walkAnimationSpeed = Math.min(1, fighter.stride);
        state.ageInTicks = drawn.time + fighter.half * 97;
        state.hasRedOverlay = fighter.flinches();
        state.deathTime = 0;
        state.isInvisible = false;
    }

    private static void person(AvatarRenderState state, Fray.Foe foe, Drawn drawn, PoseStack poseStack, float partial)
    {
        state.skin = DefaultPlayerSkin.get(new UUID(foe.number * 0x9E3779B97F4A7C15L, foe.number * 31L));
        float blow = foe.blow(partial);
        state.swingAnimation = blow;
        state.currentSwing = blow > 0 ? new LivingEntity.SwingDescription(InteractionHand.MAIN_HAND, state.rightHandItemStack.getAttackAnimation(), Fighter.STRIKES_FOR) : null;
        if (foe.breed == Breed.BOWMAN && foe.doing == Fray.Doing.CHARGES)
            state.rightArmPose = HumanoidModel.ArmPose.BOW_AND_ARROW;
        boolean king = foe.breed == Breed.KING;
        if (king || foe.breed == Breed.KNIGHT)
        {
            var mount = (HorseRenderState) Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(MOUNTS.computeIfAbsent(EntityTypes.HORSE, FoeRender::raise), 1);
            pose(mount, foe, drawn, partial);
            mount.variant = king ? Variant.WHITE : HORSES[foe.number % HORSES.length];
            mount.bodyArmorItem = new ItemStack(king ? Items.GOLDEN_HORSE_ARMOR : Items.IRON_HORSE_ARMOR);
            mount.saddle = new ItemStack(Items.SADDLE);
            mount.isRidden = true;
            mount.standAnimation = blow > 0 ? (float) Math.sin(blow * Math.PI) * 0.45F : 0;
            mount.scale = king ? KING_TALL : 1;
            drawn.body(mount, poseStack, null, null);
            state.isPassenger = true;
            state.walkAnimationSpeed = 0;
            state.scale = king ? KING_TALL : 1;
            poseStack.translate(0, SADDLE * state.scale + 0.05F * (float) Math.sin(foe.strode(partial) * 0.9) * Math.min(1, foe.stride), 0);
        }
        else if (foe.breed == Breed.SAINT)
            state.scale = SAINT_TALL;
        drawn.body(state, poseStack, null, null);
        if (foe.breed != Breed.SAINT)
            return;
        poseStack.translate(0, 2.05F * SAINT_TALL, 0);
        poseStack.scale(SAINT_TALL, SAINT_TALL, SAINT_TALL);
        FoeBoxes.halo(foe.flinches(), poseStack, retyped(drawn.root, drawn.slot, null, null));
    }

    private static void shot(Fray.Flying shot, Door.Seen seen, FarLanding landing, SubmitNodeCollector collector, float partial)
    {
        float along = shot.along(partial), over = shot.toX - shot.fromX, out = shot.toZ - shot.fromZ, far = (float) Math.hypot(over, out);
        float from = GhostRender.stands(landing, shot.fromX, shot.fromZ) + shot.fromY, rise = GhostRender.stands(landing, shot.toX, shot.toZ) + shot.toY - from;
        float arcs = shot.shot.arcs * far * 4;
        var poseStack = new PoseStack();
        poseStack.mulPose(seen.fromDoor());
        poseStack.translate(shot.fromX + over * along, from + rise * along + arcs * along * (1 - along), shot.fromZ + out * along);
        poseStack.rotateDegrees(Axis.YP, (float) Math.toDegrees(Math.atan2(over, out)));
        poseStack.rotateDegrees(Axis.XP, -(float) Math.toDegrees(Math.atan2(rise + arcs * (1 - 2 * along), far)));
        FoeBoxes.shot(shot.shot, poseStack, collector);
    }

    // Their bodies ----------------------------------------------------------------------------------------------------

    private static LivingEntity body(Fray.Foe foe, int colour)
    {
        return BODIES.computeIfAbsent(new Kind(foe.breed, colour, foe.number % 3), FoeRender::raise);
    }

    private static LivingEntity raise(EntityType<?> type)
    {
        var body = (LivingEntity) type.create(level, EntitySpawnReason.LOAD);
        body.setId(-7100 - BODIES.size() - MOUNTS.size() * 1000);
        return body;
    }

    private static LivingEntity raise(Kind kind)
    {
        var body = raise(switch (kind.breed)
        {
            case PACKBEAST -> EntityTypes.WOLF;
            case BRUTE -> EntityTypes.HOGLIN;
            case ELDEST -> EntityTypes.RAVAGER;
            case AUTOMATON, GIANT, OLDEST -> EntityTypes.IRON_GOLEM;
            case FLIER -> EntityTypes.PHANTOM;
            default -> EntityTypes.MANNEQUIN;
        });
        var sword = new ItemStack(kind.variant == 0 ? Items.IRON_SPEAR : kind.variant == 1 ? Items.IRON_SWORD : Items.IRON_AXE);
        switch (kind.breed)
        {
            case LEVY -> wear(body, kind.variant == 2 ? new ItemStack(Items.CHAINMAIL_HELMET) : dyed(Items.LEATHER_HELMET, kind.colour), dyed(Items.LEATHER_CHESTPLATE, kind.colour),
                    dyed(Items.LEATHER_LEGGINGS, 0x6E5A44), sword, kind.variant == 0 ? ItemStack.EMPTY : new ItemStack(Items.SHIELD));
            case BOWMAN -> wear(body, dyed(Items.LEATHER_HELMET, FOREST), dyed(Items.LEATHER_CHESTPLATE, FOREST), dyed(Items.LEATHER_LEGGINGS, 0x4E4234), new ItemStack(Items.BOW),
                    ItemStack.EMPTY);
            case KNIGHT -> wear(body, new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), dyed(Items.LEATHER_LEGGINGS, kind.colour), new ItemStack(Items.IRON_SPEAR),
                    new ItemStack(Items.SHIELD));
            case KING -> wear(body, new ItemStack(Items.GOLDEN_HELMET), new ItemStack(Items.GOLDEN_CHESTPLATE), new ItemStack(Items.GOLDEN_LEGGINGS), new ItemStack(Items.GOLDEN_SWORD),
                    ItemStack.EMPTY);
            case ACOLYTE -> wear(body, dyed(Items.LEATHER_HELMET, WHITE), dyed(Items.LEATHER_CHESTPLATE, WHITE), dyed(Items.LEATHER_LEGGINGS, 0xD0A545), new ItemStack(Items.GOLDEN_SPEAR),
                    ItemStack.EMPTY);
            case TEMPLAR -> wear(body, new ItemStack(Items.IRON_HELMET), dyed(Items.LEATHER_CHESTPLATE, WHITE), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_SWORD),
                    new ItemStack(Items.SHIELD));
            case SAINT -> wear(body, ItemStack.EMPTY, new ItemStack(Items.GOLDEN_CHESTPLATE), dyed(Items.LEATHER_LEGGINGS, WHITE), new ItemStack(Items.BREEZE_ROD), ItemStack.EMPTY);
            case HEALER -> wear(body, dyed(Items.LEATHER_HELMET, WHITE), dyed(Items.LEATHER_CHESTPLATE, HEALS), dyed(Items.LEATHER_LEGGINGS, WHITE), new ItemStack(Items.GLOW_BERRIES),
                    ItemStack.EMPTY);
            case FIREBRAND -> wear(body, dyed(Items.LEATHER_HELMET, 0x3A2A24), dyed(Items.LEATHER_CHESTPLATE, EMBER), dyed(Items.LEATHER_LEGGINGS, 0x3A2A24), new ItemStack(Items.TORCH),
                    ItemStack.EMPTY);
            case SORCERER -> wear(body, dyed(Items.LEATHER_HELMET, DUSK), dyed(Items.LEATHER_CHESTPLATE, DUSK), dyed(Items.LEATHER_LEGGINGS, 0x2C3C66), new ItemStack(Items.BLAZE_ROD),
                    ItemStack.EMPTY);
            default ->
            {
            }
        }
        return body;
    }

    private static ItemStack dyed(Item item, int colour)
    {
        var stack = new ItemStack(item);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(colour));
        return stack;
    }

    private static void wear(LivingEntity body, ItemStack head, ItemStack chest, ItemStack legs, ItemStack held, ItemStack other)
    {
        body.setItemSlot(EquipmentSlot.HEAD, head);
        body.setItemSlot(EquipmentSlot.CHEST, chest);
        body.setItemSlot(EquipmentSlot.LEGS, legs);
        body.setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, 0x4A3628));
        body.setItemSlot(EquipmentSlot.MAINHAND, held);
        body.setItemSlot(EquipmentSlot.OFFHAND, other);
    }
}
