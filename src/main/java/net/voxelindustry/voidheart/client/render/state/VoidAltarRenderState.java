package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.render.altar.RiftTimeline;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintDraw;

import java.util.ArrayList;
import java.util.List;

public class VoidAltarRenderState extends FloatingItemRenderState
{
    public final List<BlockPos>        missingPillarOffsets = new ArrayList<>();
    public final List<BlockStateModelPart> pillarParts      = new ArrayList<>();

    // The rift: its pose, the runs of its pixels (kind, from, to, row), and the streams, pour and ring as solid and glowing quads of x y z u v color
    public RiftTimeline.Pose riftPose;
    public int               riftColor;
    public int               riftFrame;
    public final IntArrayList   riftRuns    = new IntArrayList();
    public final FloatArrayList riftGlow    = new FloatArrayList();
    public final FloatArrayList riftSolid   = new FloatArrayList();

    // The Accretion Ring over it: how high, or 0 for none, how far its light has turned and its motes have fallen, how awake it is, and the blocks it lacks
    public int   ringHeight;
    public float ringTurn;
    public float ringFall;
    public float ringWake;
    public int   ringColor;
    public final List<HintDraw> ringHints = new ArrayList<>();

    public boolean drinking;
    public float   drinkFill;
    public int     drinkColor;
    public long    seed;
    // The essence a drinking rite lacks, said under its hologram, or null while it lacks none
    public @org.jetbrains.annotations.Nullable net.minecraft.network.chat.Component thirst;

    public final ItemStackRenderState       output    = new ItemStackRenderState();
    public       int                        outputCount;
    public       int                        choices;
    public final List<ItemStackRenderState> toConsume = new ArrayList<>();
}
