package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.conquest.ConquestRewards;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylight;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.CommandingSkull;
import net.voxelindustry.voidheart.common.content.conquest.muster.Crossings;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape.Trouble;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Holds a ring open onto a world: passes the essence its land drinks, gives out the {@link Hold} that land pays into, and throws back whoever isn't of the
 * army. The war itself is kept by {@link Wars}, may have other portals onto it and goes on without this one.
 */
public class ConquestCoreTile extends TileBase implements WorldlyContainer, IEssenceReceiver, Daylit
{
    private static final int    CHECKS_EVERY = 10, SETTLES_EVERY = 20, HEARD_EVERY = 12, SETTLES_IN = 200;
    private static final float  REACH        = 8;
    /** How near what flies is watched, and how near the plane whoever walks at it is thrown back. */
    private static final double WATCHES = 6, TOUCHES = ConquestVeilBlock.HALF + 0.08, CLEARS = 0.3;
    private static final double THROWN = 0.55, LIFTED = 0.18, BOUNCED = 0.6, NUDGED = 0.2;

    private static final int[] SLOTS = IntStream.range(0, GateBalance.HOLD).toArray();

    /** The number of what it gives out. */
    private long                hold    = Holds.NONE;
    private @Nullable GateShape shape;
    private Trouble             trouble = Trouble.NONE;
    private @Nullable UUID      setter;
    /** Whose war is fought through it. */
    private @Nullable UUID      wager;
    private GateLook            look    = GateLook.DARK;
    private int                 daylight;

    /** As what it gives out last was when whatever reads how full it is was told. */
    private int                      version;
    private final Map<Integer, Long> heard = new HashMap<>();
    private @Nullable UUID           struckBy;
    private long                     struckAt;

    public ConquestCoreTile(BlockPos pos, BlockState state)
    {
        super(GateContent.CORE_TILE, pos, state);
    }

    public @Nullable GateShape shape()
    {
        return shape;
    }

    public GateLook look()
    {
        return look;
    }

    public Trouble trouble()
    {
        return trouble;
    }

    @Nullable UUID setter()
    {
        return setter;
    }

    public @Nullable UUID wager()
    {
        return wager;
    }

    void set(GateShape shape, @Nullable UUID setter)
    {
        this.shape = shape;
        this.setter = setter;
        changed();
    }

    @Override
    public Betterment betterment()
    {
        return Betterment.CORE;
    }

    @Override
    public int daylight()
    {
        return daylight;
    }

    @Override
    public void setDaylight(int daylight)
    {
        this.daylight = betterment().clamp(daylight);
        var waged = waged();
        if (waged != null)
            waged.deepen(here(), bettered());
        changed();
    }

    /** The block before the lowest of its opening, by which it is found. */
    public BlockPos foot()
    {
        return shape == null ? worldPosition : BlockPos.containing(shape.at(shape.wide() / 2D, 0.5, 0));
    }

    // Its war ---------------------------------------------------------------------------------------------------------

    public @Nullable Waged waged()
    {
        return wager == null || level == null ? null : Wars.at(wager, here());
    }

    public boolean fought()
    {
        var waged = waged();
        return waged != null && waged.fought();
    }

    public boolean won()
    {
        var waged = waged();
        return waged != null && waged.war().outcome() == War.Outcome.WON;
    }

    /** What room there is beyond it, in the width of a Small body. */
    public int room()
    {
        var waged = waged();
        return waged == null ? 0 : waged.room();
    }

    private GlobalPos here()
    {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    private Waged.Gate gate(int number)
    {
        return new Waged.Gate(here(), shape.blocks(), number, Optional.ofNullable(setter), bettered());
    }

    /** Whether it could be opened onto a world now. */
    boolean waits()
    {
        return shape != null && trouble == Trouble.NONE && wager == null;
    }

    public void open(ServerLevel level, UUID wager, Adrift.Drifting world)
    {
        if (shape == null)
            return;
        var kept = hold();
        if (kept == null || !kept.only(here()))
        {
            leaveHold(level);
            hold = Holds.open(level.getServer(), here());
        }
        else
            kept.setHauled(false);
        Wars.start(wager, world, gate(world.number()), hold);
        ConquestRewards.begun(level.getServer(), wager, (int) Wars.allOf(wager).stream().filter(Waged::fought).count());
        stand(level, wager, GateLook.onto(world.world(), level.getGameTime()));
    }

    /** Opens it onto a war already on, whose hold it gives out from then on with whatever lay in its own. */
    void join(ServerLevel level, Waged waged)
    {
        if (shape == null)
            return;
        var shared = Holds.of(level.getServer(), waged.hold());
        // A war with no hold has nowhere to take in what lay in this one
        if (shared == null)
            leaveHold(level);
        var left = Holds.leave(level.getServer(), hold, here());
        hold = waged.hold();
        if (shared != null)
            shared.join(here());
        if (shared != null && left != null)
        {
            left.shares().forEach(shared::share);
            shared.bring(left.empty());
        }
        Wars.join(level.getServer(), waged, gate(waged.number()));
        stand(level, waged.owner(), seen(level, waged, GateLook.onto(waged.war().plan().spec(), level.getGameTime())));
    }

    private void stand(ServerLevel level, UUID wager, GateLook onto)
    {
        this.wager = wager;
        look = onto;
        light(level, true);
        veil(level);
        sound(VoidHeartSounds.GATE_OPEN, 1.2F, 1);
        changed();
    }

    /** Shuts it while the war beyond goes on through others. Whoever was partway through is beyond by now. */
    private void part(ServerLevel level, Waged waged)
    {
        Crossings.cut(level, worldPosition, waged);
        leaveHold(level);
        shut(level, false);
    }

    /** What nobody else holds of its hold falls at its foot. */
    private void leaveHold(ServerLevel level)
    {
        var left = Holds.leave(level.getServer(), hold, here());
        hold = Holds.NONE;
        if (left == null)
            return;
        var fallen = left.empty();
        left.shares().forEach(player -> fallen.addAll(Homecoming.champion(level)));
        fallen.forEach(stack -> Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack));
    }

    /** Shuts it, the world beyond gone from it. What lies in its hold stays. */
    private void shut(ServerLevel level, boolean fell)
    {
        wager = null;
        look = look.shut(level.getGameTime(), fell);
        for (var pos : shape == null ? List.<BlockPos>of() : shape.opening())
            if (level.getBlockState(pos).getBlock() instanceof ConquestVeilBlock)
                level.removeBlock(pos, false);
        light(level, false);
        sound(fell ? VoidHeartSounds.GATE_SHATTER : VoidHeartSounds.GATE_SHUT, 1.2F, 1);
        changed();
    }

    /** Calls for its world to be hauled in, which is once all its land still owes lies in its hold. */
    public boolean haul()
    {
        var waged = waged();
        return level instanceof ServerLevel server && waged != null && Wars.haul(server.getServer(), waged);
    }

    /** Its world has given in, and it stands open on nothing. */
    public void hauled()
    {
        wager = null;
        look = look.hauled(HaulBalance.SECONDS);
        if (level instanceof ServerLevel server && shape != null)
            veil(server);
        changed();
    }

    /** Whether a player's blow is their second on it, close after the first. */
    boolean sure(ServerLevel level, Player player)
    {
        boolean sure = player.getUUID().equals(struckBy) && level.getGameTime() - struckAt < GateBalance.SURE_WITHIN_TICKS;
        struckBy = player.getUUID();
        struckAt = level.getGameTime();
        return sure;
    }

    // Working ---------------------------------------------------------------------------------------------------------

    static void tick(Level level, BlockPos pos, BlockState state, ConquestCoreTile core)
    {
        if (level instanceof ServerLevel server)
            core.work(server);
    }

    private void work(ServerLevel level)
    {
        Gates.here(level, this);
        long now = level.getGameTime();
        if (look.open() && shape != null)
            keep(level, shape);
        if (Math.floorMod(now + worldPosition.asLong(), CHECKS_EVERY) == 0)
            check(level);
        var hold = hold();
        if (hold == null)
            return;
        if (Math.floorMod(now + worldPosition.asLong(), SETTLES_EVERY) == 0)
            hold.settle();
        if (hold.version() != version)
            setChanged();
        version = hold.version();
    }

    private void check(ServerLevel level)
    {
        if (shape == null)
            return;
        var before = trouble;
        boolean ringed = shape.ringed(pos -> level.isLoaded(pos) && (pos.equals(worldPosition) || isRing(level, pos)));
        boolean clear = shape.opening().stream().allMatch(pos -> level.isEmptyBlock(pos) || level.getBlockState(pos).getBlock() instanceof ConquestVeilBlock);
        if (!shape.ring().stream().allMatch(level::isLoaded))
            return;
        trouble = !ringed ? Trouble.OPEN : !clear ? Trouble.BLOCKED : Trouble.NONE;
        if (ringed)
            dress(level);
        if (wager != null)
            follow(level, wager, ringed);
        else if (look.emptied() && !ringed)
            shut(level, false);
        if (before != trouble)
            changed();
    }

    /** Keeps up with its war, which may have ended while it wasn't loaded. */
    private void follow(ServerLevel level, UUID wager, boolean ringed)
    {
        var waged = waged();
        var others = waged == null ? hold == Holds.NONE ? null : Wars.payingInto(wager, hold) : !ringed && waged.counts() && waged.gates().size() > 1 ? waged : null;
        if (others != null)
        {
            if (waged != null)
                Wars.part(level.getServer(), waged, here());
            part(level, others);
            return;
        }
        var kept = hold();
        if (waged == null && kept != null && kept.hauled())
        {
            hauled();
            return;
        }
        if (waged != null && waged.fought() && !ringed)
            Wars.lose(level.getServer(), waged);
        if (waged == null || waged.war().outcome() == War.Outcome.LOST)
        {
            shut(level, true);
            return;
        }
        if (waged.hold() == Holds.NONE)
        {
            hold = Holds.open(level.getServer(), here());
            waged.setHold(hold);
        }
        waged.haul().snag(!ringed);
        waged.deepen(here(), bettered());
        var now = seen(level, waged, look);
        if (!now.equals(look))
        {
            look = now;
            changed();
        }
        veil(level);
    }

    private static GateLook seen(ServerLevel level, Waged waged, GateLook look)
    {
        var war = waged.war();
        int landing = war.plan().landing();
        var beyond = waged.beyond();
        var storming = beyond.storm().show(war.storm(), war.fought(landing), WarSight.comers(war, landing));
        beyond.leave(beyond.storm().left(beyond.garrison().size(), WarSight.standing(war, landing), storming.here(), beyond.settled(level.getGameTime(), SETTLES_IN)));
        return look.at(war.steeped(landing), war.steepedShare(), storming, beyond.garrison()).hauled(waged.haul().pulled());
    }

    private static boolean isRing(Level level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof ConquestFrameBlock || state.is(VoidHeartBlocks.VOIDSTONE_BRICKS);
    }

    private void dress(ServerLevel level)
    {
        for (var pos : shape.ring())
            if (level.getBlockState(pos).is(VoidHeartBlocks.VOIDSTONE_BRICKS))
                level.setBlock(pos, GateContent.FRAME.defaultBlockState().setValue(ConquestFrameBlock.INWARD, shape.inward(pos))
                        .setValue(ConquestFrameBlock.LIT, look.open()), Block.UPDATE_ALL);
    }

    private void light(ServerLevel level, boolean lit)
    {
        for (var pos : shape == null ? List.<BlockPos>of() : shape.ring())
        {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof ConquestFrameBlock && state.getValue(ConquestFrameBlock.LIT) != lit)
                level.setBlock(pos, state.setValue(ConquestFrameBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private void veil(ServerLevel level)
    {
        var veil = GateContent.VEIL.defaultBlockState().setValue(ConquestVeilBlock.ALONG, shape.along()).setValue(ConquestVeilBlock.LIGHT, look.light(level.getGameTime()));
        for (var pos : shape.opening())
        {
            var stands = level.getBlockState(pos);
            if (stands != veil && (stands.isAir() || stands.getBlock() instanceof ConquestVeilBlock))
                level.setBlock(pos, veil, stands.isAir() ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS);
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch)
    {
        if (level == null)
            return;
        var at = shape == null ? Vec3.atCenterOf(worldPosition) : shape.middle();
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    // Whoever comes to it ---------------------------------------------------------------------------------------------

    private void keep(ServerLevel level, GateShape shape)
    {
        var near = shape.box(TOUCHES);
        for (var entity : level.getEntities((Entity) null, shape.box(WATCHES), entity -> !entity.isSpectator() && entity.isAlive()))
            if (entity instanceof Projectile)
                bounce(level, shape, entity);
            else if (!ConquestVeilBlock.passes(entity) && !(entity instanceof CommandingSkull) && !entity.isPassenger() && entity.getBoundingBox().intersects(near))
                throwBack(level, shape, entity);
    }

    private void bounce(ServerLevel level, GateShape shape, Entity flying)
    {
        var met = shape.crosses(flying.oldPosition(), flying.position());
        if (met == null)
            return;
        var out = shape.outward(shape.out(flying.oldPosition()));
        var speed = flying.getDeltaMovement();
        flying.setPos(met.add(out.scale(CLEARS)));
        push(flying, speed.subtract(out.scale(2 * speed.dot(out))).scale(BOUNCED));
        ripple(level, flying, met);
    }

    private void throwBack(ServerLevel level, GateShape shape, Entity entity)
    {
        var out = shape.outward(shape.out(entity.position()));
        push(entity, entity instanceof Player ? out.scale(THROWN).add(0, LIFTED, 0) : out.scale(NUDGED));
        if (entity instanceof Player player)
            player.sendOverlayMessage(Gates.told("too_weak"));
        ripple(level, entity, entity.position().add(0, entity.getBbHeight() / 2, 0));
    }

    private static void push(Entity entity, Vec3 speed)
    {
        entity.setDeltaMovement(speed);
        entity.needsSync = true;
        if (entity instanceof ServerPlayer player)
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    private void ripple(ServerLevel level, Entity entity, Vec3 at)
    {
        long now = level.getGameTime();
        heard.values().removeIf(last -> now - last > HEARD_EVERY);
        if (heard.putIfAbsent(entity.getId(), now) != null)
            return;
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.GATE_REFUSE, SoundSource.BLOCKS, 0.6F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        GatePayloads.ripple(this, at);
    }

    /** One of the army goes through, seen going on beyond. */
    public void pass(ServerLevel level, Crosser crosser, Vec3 at, float yaw)
    {
        look = look.with(crosser);
        var waged = waged();
        if (waged != null)
        {
            waged.beyond().pass(crosser, level.getGameTime());
            for (var gate : waged.gates())
                if (!gate.core().equals(here()) && Gates.reach(level.getServer(), gate.core()) instanceof ConquestCoreTile other)
                    other.meet(crosser);
        }
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.GATE_CROSS, SoundSource.BLOCKS, 0.6F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        GatePayloads.cross(this, crosser, at, yaw);
        changed();
    }

    /** One of the army came through another portal onto the same landing. */
    private void meet(Crosser crosser)
    {
        look = look.with(crosser);
        GatePayloads.beside(this, crosser);
        changed();
    }

    /**
     * A whole squad is through.
     *
     * @param by whose it is, or nobody's in particular for one of whoever set this portal
     */
    public void arrive(List<Crosser> squad, Doctrine doctrine, String name, @Nullable UUID by)
    {
        var waged = waged();
        if (waged == null || !(level instanceof ServerLevel server))
            return;
        waged.arrive(squad.stream().map(Crosser::troop).toList(), doctrine, name, Optional.ofNullable(by == null ? setter : by));
        if (wager != null)
            ConquestRewards.landed(server.getServer(), wager);
    }

    // What land pays --------------------------------------------------------------------------------------------------

    /** What it gives out, its war's and its other portals' too. */
    public @Nullable Hold hold()
    {
        return level instanceof ServerLevel server ? Holds.of(server.getServer(), hold) : null;
    }

    /** Whether its land waits for room in its hold. */
    public boolean full()
    {
        var hold = hold();
        return hold != null && hold.full();
    }

    // What it passes --------------------------------------------------------------------------------------------------

    @Override
    public int spaceFor(EssenceType type)
    {
        var waged = waged();
        if (waged == null)
            return 0;
        if (type.equals(EssenceRegistry.CONTRAVOID))
            return waged.haulSight().isPresent() ? waged.haul().space(waged.haulAsks()) : 0;
        if (!waged.fought())
            return 0;
        return type.equals(EssenceRegistry.VOID) ? waged.store().space(true) : type.equals(waged.war().plan().spec().land().lacks()) ? waged.store().space(false) : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int room = spaceFor(type);
        if (room > 0 && type.equals(EssenceRegistry.CONTRAVOID))
            return waged().haul().take(amount, waged().haulAsks());
        return room <= 0 ? 0 : waged().store().take(type.equals(EssenceRegistry.VOID), Math.min(room, amount));
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    // Container -------------------------------------------------------------------------------------------------------

    @Override
    public int getContainerSize()
    {
        return SLOTS.length;
    }

    @Override
    public boolean isEmpty()
    {
        var hold = hold();
        return hold == null || hold.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot)
    {
        var hold = hold();
        return hold == null ? ItemStack.EMPTY : hold.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount)
    {
        var hold = hold();
        return hold == null ? ItemStack.EMPTY : hold.take(slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        return removeItem(slot, Integer.MAX_VALUE);
    }

    @Override
    public void setItem(int slot, ItemStack stack)
    {
        if (hold() == null && !stack.isEmpty() && level instanceof ServerLevel server)
            hold = Holds.open(server.getServer(), here());
        var hold = hold();
        if (hold != null)
            hold.set(slot, stack);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        return false;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return Container.stillValidBlockEntity(this, player, REACH);
    }

    @Override
    public void clearContent()
    {
        var hold = hold();
        if (hold != null)
            hold.clear();
    }

    @Override
    public int[] getSlotsForFace(Direction side)
    {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side)
    {
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side)
    {
        return true;
    }

    // Kept ------------------------------------------------------------------------------------------------------------

    private void changed()
    {
        setChanged();
        if (level != null && !level.isClientSide())
            sync();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel server))
            return;
        Gates.gone(level, this);
        if (wager != null)
        {
            var waged = waged();
            boolean others = waged != null && waged.gates().size() > 1, won = waged != null && waged.won();
            if (others)
            {
                Wars.part(server.getServer(), waged, here());
                Crossings.cut(server, pos, waged);
            }
            else if (won)
                Wars.letGo(server.getServer(), waged);
            else if (waged != null)
                Wars.lose(server.getServer(), waged);
            shut(server, !won && !others);
        }
        else if (look.emptied())
            shut(server, false);
        for (var brick : shape == null ? List.<BlockPos>of() : shape.ring())
            if (!brick.equals(pos) && server.getBlockState(brick).getBlock() instanceof ConquestFrameBlock)
                server.setBlock(brick, VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        leaveHold(server);
        Daylight.giveBack(level, pos, daylight);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.putLong("hold", hold);
        tag.storeNullable("shape", GateShape.CODEC, shape);
        tag.putString("trouble", trouble.name());
        tag.storeNullable("setter", UUIDUtil.CODEC, setter);
        tag.storeNullable("wager", UUIDUtil.CODEC, wager);
        tag.store("look", GateLook.CODEC, look);
        tag.putInt("daylight", daylight);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        hold = tag.getLongOr("hold", Holds.NONE);
        shape = tag.read("shape", GateShape.CODEC).orElse(null);
        trouble = Trouble.valueOf(tag.getStringOr("trouble", Trouble.NONE.name()));
        setter = tag.read("setter", UUIDUtil.CODEC).orElse(null);
        wager = tag.read("wager", UUIDUtil.CODEC).orElse(null);
        look = tag.read("look", GateLook.CODEC).orElse(GateLook.DARK);
        daylight = tag.getIntOr("daylight", 0);
    }
}
