package net.voxelindustry.voidheart.client.render.conquest;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.client.screen.WarLeanScreen;
import net.voxelindustry.voidheart.common.content.conquest.ConquestRewards;
import net.voxelindustry.voidheart.common.content.conquest.lens.DominionTable;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.WarPayloads;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Chronicle;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;

/**
 * A player leaning over the table a war is shown on: their own view glides above it and back again, while they stand where they stood. All of it is on
 * their client alone.
 */
public final class WarLean
{
    private static final float  LEAN_TICKS   = 15;
    private static final float  LIGHT_TICKS  = 4;
    private static final double REACH        = 6;
    /** How far they may be pushed before they lose the table. */
    private static final double HELD_WITHIN  = 1;
    /** What of the land's height is kept in view, in cells. */
    private static final int    LOW_CELLS    = 3;
    private static final int    HIGH_CELLS   = 15;
    private static final double OVERHEAD     = 0.35;
    private static final int    LIT_EDGE     = 0xFFEDB8;
    /** Round a territory that won't take the rite in hand. */
    private static final int    UNTAKEN_EDGE = 0x6A6472;

    private static @Nullable WarLean leaned;

    private final BlockPos     anchor;
    private final Vec3         stood;
    private @Nullable LeanView view;
    private float              lean;
    private float              wasLean;
    private boolean            leaving;
    private int                lit    = WorldPlan.OUTSIDE;
    private int                wasLit = WorldPlan.OUTSIDE;
    private float              light;
    private float              wasLight;
    private @Nullable Aid      hand;
    /** The war whose land the view was taken for. */
    private long               war;
    private FrontRow           row    = FrontRow.NONE;
    private long               pointed = DominionTable.DRIFT;

    /** What the shader is told: the territory lit and how much, the one lit before and how much is left of that, and the colour of their edges. */
    record Lit(int now, float light, int was, float left, int edge)
    {
        static final Lit NONE = new Lit(WorldPlan.OUTSIDE, 0, WorldPlan.OUTSIDE, 0, LIT_EDGE);
    }

    public record View(Vec3 at, float yaw, float pitch)
    {
    }

    private WarLean(BlockPos anchor, Vec3 stood)
    {
        this.anchor = anchor;
        this.stood = stood;
    }

    /**
     * Leans over the table the player looks at, if a war is shown on it and their hand is empty.
     *
     * @return whether they do, so that the use must not reach the world
     */
    public static boolean open()
    {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || leaned != null || player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty())
            return false;
        var eye = player.getEyePosition();
        var hit = client.hitResult;
        double reach = hit == null || hit.getType() == HitResult.Type.MISS ? REACH : hit.getLocation().distanceTo(eye) + 0.01;
        var anchor = WarTables.aimed(eye, eye.add(player.getViewVector(1).scale(Math.min(REACH, reach))));
        if (anchor == null)
            return false;
        leaned = new WarLean(anchor, player.position());
        client.getSoundManager().play(SimpleSoundInstance.forUI(VoidHeartSounds.DOMINION_LENS_LEAN, 1));
        client.gui.setScreen(new WarLeanScreen(leaned));
        return true;
    }

    public static boolean leaning()
    {
        return leaned != null;
    }

    public static void clear()
    {
        leaned = null;
    }

    public static void tick(Minecraft client)
    {
        if (leaned != null)
            leaned.tick(client, client.gui.screen() instanceof WarLeanScreen screen && screen.over(leaned));
    }

    private void tick(Minecraft client, boolean open)
    {
        var player = client.player;
        if (player == null || view == null)
        {
            leaned = null;
            return;
        }
        boolean kept = open && (WarTables.spread(anchor) != null || WarTables.turning(anchor)) && player.position().distanceTo(stood) < HELD_WITHIN && player.isAlive()
                && (player.hurtTime == 0 || player.hurtTime < player.hurtDuration - 1);
        if (open && !kept)
            client.gui.setScreen(null);
        if (!kept && !leaving)
            client.getSoundManager().play(SimpleSoundInstance.forUI(VoidHeartSounds.DOMINION_LENS_RISE, 1));
        leaving |= !kept;
        wasLean = lean;
        lean = Math.clamp(lean + (leaving ? -1 : 1) / LEAN_TICKS, 0, 1);
        view.tick();
        if (leaving)
            lit = WorldPlan.OUTSIDE;
        wasLight = light;
        light = Math.min(1, light + 1 / LIGHT_TICKS);
        if (leaving && wasLean <= 0)
            leaned = null;
    }

    /** Takes the view the whole land is seen in beside what the screen covers on its right. */
    public void fit(double covered)
    {
        var client = Minecraft.getInstance();
        var spread = WarTables.spread(anchor);
        var player = client.player;
        if (spread == null || player == null)
            return;
        war = spread.scene().war;
        var land = spread.land();
        var low = spread.world(land.lowX, LOW_CELLS, land.lowZ);
        var box = new AABB(low, spread.world(land.highX, HIGH_CELLS, land.highZ));
        var toward = box.getCenter().subtract(player.getEyePosition());
        float yaw = toward.horizontalDistance() < 0.5 ? player.getYRot() : (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
        var middle = box.getCenter();
        view = new LeanView(box, yaw, client.options.fov().get(), (double) client.getWindow().getWidth() / client.getWindow().getHeight(), covered,
                from -> client.level.clip(new ClipContext(middle, from.add(from.subtract(middle).normalize().scale(OVERHEAD)), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS);
    }

    /** Whether the table has been turned to another war since its view was taken, whose land is there by now. */
    public boolean turned()
    {
        var spread = WarTables.spread(anchor);
        return spread != null && spread.scene().war != war;
    }

    /** The wars its table can be turned to, the oldest first. */
    public List<FrontPayloads.Front> fronts()
    {
        var fronts = WarTables.fronts(anchor);
        return fronts == null ? List.of() : fronts.fronts();
    }

    public long shown()
    {
        var fronts = WarTables.fronts(anchor);
        return fronts == null ? war : fronts.shown();
    }

    /** Whether whoever leans may turn it to the worlds adrift. */
    public boolean drifts()
    {
        var fronts = WarTables.fronts(anchor);
        return fronts != null && fronts.room() && fronts.yours();
    }

    public void turnTo(long to)
    {
        var fronts = WarTables.fronts(anchor);
        if (fronts != null && fronts.yours() && to != fronts.shown())
            WarTables.turn(anchor, to);
    }

    /** Hangs the globes of its wars where the screen has room for them, the one pointed at coming a little nearer. */
    public void hang(FrontRow row, long pointed)
    {
        this.row = row;
        this.pointed = pointed;
    }

    long pointedFront()
    {
        return pointed;
    }

    /** Visits where each globe hangs before the eye and how large it is, once the view has come to rest. */
    void eachHung(FrontRow.Visitor visitor)
    {
        if (view != null && over())
            row.each(view, visitor);
    }

    private static float share(float partial)
    {
        return leaned == null || leaned.view == null ? 0 : Mth.smoothstep(Mth.lerp(partial, leaned.wasLean, leaned.lean));
    }

    /** Where the player's view is taken from instead of theirs, or null while they don't lean. */
    public static @Nullable View from(Vec3 eye, float yaw, float pitch, float partial)
    {
        float share = share(partial);
        if (share <= 0)
            return null;
        return new View(eye.lerp(leaned.view.from(partial), share), Mth.rotLerp(share, yaw, leaned.view.yaw), Mth.lerp(share, pitch, LeanView.PITCH));
    }

    /** Runs, wings and water change how wide a player sees, but not over the table, where the pointer has to stay true. */
    public static float fov(float fov, float partial)
    {
        float share = share(partial);
        return share <= 0 ? fov : Mth.lerp(share, fov, Minecraft.getInstance().options.fov().get());
    }

    /** Whether the view has come to rest over the table. */
    public boolean over()
    {
        return !leaving && lean >= 1;
    }

    static Lit lit(BlockPos anchor, float partial)
    {
        if (leaned == null || !leaned.anchor.equals(anchor))
            return Lit.NONE;
        float light = Mth.lerp(partial, leaned.wasLight, leaned.light);
        var hand = leaned.hand;
        int edge = hand == null ? LIT_EDGE : leaned.taking(leaned.lit) == Aid.Taking.TAKES ? WarLand.mix(RiteFigures.colour(hand), 0xFFFFFF, 0.25) : UNTAKEN_EDGE;
        return new Lit(leaned.lit, light, leaned.wasLit, 1 - light, edge);
    }

    /** Lights a territory, or none. */
    public void light(int territory)
    {
        if (territory == lit || leaving)
            return;
        wasLit = lit;
        lit = territory;
        wasLight = light = 0;
    }

    private static float partial()
    {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    /** The territory under a place on the screen, whose places are from -1 to 1, right and up. */
    public int territory(double x, double y)
    {
        var spread = WarTables.spread(anchor);
        return spread == null || view == null || spread.scene().pulled() ? WorldPlan.OUTSIDE : LandPick.at(spread.land(), spread.cells(view.from(partial())), view.way(x, y));
    }

    /** Where on the screen the middle of a territory is. */
    public Vec3 seen(int territory)
    {
        return view.seen(WarTables.standing(anchor, territory), view.from(partial()));
    }

    /** The side of the land that is up on the screen, in quarter turns from south by west. */
    public int facing()
    {
        return Math.floorMod(Math.round(view.yaw / 90), 4);
    }

    /** How high in the world whatever is under a place on the screen is, or the table where there is no land. */
    private double height(double x, double y)
    {
        var spread = WarTables.spread(anchor);
        if (spread == null)
            return stood.y;
        var voxel = LandPick.voxel(spread.land(), spread.cells(view.from(partial())), view.way(x, y));
        return spread.world(0, voxel == null ? 0 : voxel.getY() + 1, 0).y;
    }

    public LeanGrip grip(double x, double y)
    {
        return new LeanGrip(view, view.ground(x, y, height(x, y)));
    }

    public void closer(double notches, double x, double y)
    {
        view.closer(notches, x, y, height(x, y));
    }

    public void lookAt(int territory)
    {
        view.lookAt(WarTables.standing(anchor, territory));
    }

    /** Null once the war is gone. */
    public @Nullable WarSight sight()
    {
        var spread = WarTables.spread(anchor);
        return spread == null ? null : spread.scene().sight();
    }

    public @Nullable WorldPlan plan()
    {
        var spread = WarTables.spread(anchor);
        return spread == null ? null : spread.land().plan;
    }

    public Chronicle chronicle()
    {
        var spread = WarTables.spread(anchor);
        return spread == null ? new Chronicle() : spread.scene().chronicle;
    }

    /** What the tables keep for each rite, or nothing for whoever may only watch or hasn't studied them. */
    public List<Integer> kept()
    {
        var spread = WarTables.spread(anchor);
        return spread == null || spread.scene().sight().outcome() != War.Outcome.FOUGHT || !ResearchUnlocks.knows(ConquestRewards.RITES) ? List.of() : spread.scene().kept();
    }

    /** The haul of its world once it is taken. */
    public Optional<HaulSight> haul()
    {
        var spread = WarTables.spread(anchor);
        return spread == null || spread.scene().sight().outcome() != War.Outcome.WON ? Optional.empty() : spread.scene().haul();
    }

    /** Whether whoever leans may have it hauled. */
    public boolean allied()
    {
        var spread = WarTables.spread(anchor);
        return spread != null && !spread.scene().kept().isEmpty();
    }

    public void callHaul()
    {
        var spread = WarTables.spread(anchor);
        if (spread != null)
            ClientPlayNetworking.send(new WarPayloads.CallHaul(anchor, spread.scene().war));
    }

    public @Nullable Aid hand()
    {
        return hand;
    }

    public void take(@Nullable Aid aid)
    {
        hand = aid;
    }

    public Aid.Taking taking(int territory)
    {
        var spread = WarTables.spread(anchor);
        return spread == null || territory < 0 ? Aid.Taking.UNKNOWN : spread.scene().sight().taking(spread.land().plan, territory);
    }

    public void cast(Aid aid, int territory)
    {
        var spread = WarTables.spread(anchor);
        if (spread != null)
            ClientPlayNetworking.send(new WarPayloads.Cast(anchor, spread.scene().war, aid, territory));
    }

    BlockPos anchor()
    {
        return anchor;
    }

    static @Nullable WarLean current()
    {
        return leaned != null && !leaned.leaving ? leaned : null;
    }
}
