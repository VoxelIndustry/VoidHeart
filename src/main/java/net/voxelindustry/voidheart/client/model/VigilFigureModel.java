package net.voxelindustry.voidheart.client.model;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.ModelBoxes;
import org.joml.Vector3f;

import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A tall thin hooded figure in a long tattered robe falling straight down, facing -z with the hem at {@link #HEM_Y} and nothing under it. The hood is a
 * real hollow made of separate plates, closing into a point on top and drooping into a tail behind. The same parts draw in several passes, see {@link Pass}.
 * The faces turned toward the hollow are painted black in curse_vigil.png and lit in curse_vigil_glow.png, which has the same layout at four times the
 * resolution. Those are found by texture offset and box size, so a box here can't change either without repainting them.
 */
public class VigilFigureModel extends Model<VigilFigureModel.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "curse_vigil"), "main");

    public static final int   RUNES  = 11;
    // The glyphs are as wide as the narrow chest otherwise, leaving no room for their halo
    private static final float RUNE_SCALE = 0.85F;
    private static final float RUNE_Y     = 7.2F;
    private static final float RUNE_Z     = -3.2F;

    // The veil: its box's corner on the texture, its size, and where it hangs from the cowl
    private static final int   VEIL_U      = 100;
    private static final int   VEIL_V      = 100;
    public static final int    VEIL_WIDTH  = 10;
    public static final int    VEIL_LENGTH = 15;
    private static final float VEIL_TOP    = -8.2F;
    private static final float VEIL_Z      = -6.7F;
    private static final float VEIL_TILT   = -0.08F;
    public static final float HEM_Y  = 36;
    public static final float NECK_Y = 1.6F;

    private static final float SHOULDER_X   = 3.9F;
    private static final float SHOULDER_Y   = 3.4F;
    private static final float UPPER_LENGTH = 6.5F;
    private static final float FORE_LENGTH  = 7.5F;
    private static final float PALM_LENGTH  = 4.6F;
    // The index finger grows from the side of the palm toward the thumb
    private static final float FINGER_INSET = 0.95F;
    public static final float  FINGER_LENGTH = 6.5F;
    public static final float  FINGER_WIDTH  = 1.5F;

    private static final float CUFF_DRAPE_ALONG = 0.6F;
    private static final float CUFF_DRAPE_SCALE = 0.7F;
    private static final float WING_DRAPE_ALONG = 0.4F;
    private static final float WING_REST_SCALE  = 0.25F;
    private static final float DRAPES_SHOW_FROM = 0.02F;

    // Pointing: the upper arm goes out and forward so the arm shows beside the body, then the sleeve comes back toward the player
    private static final float POINT_UPPER_X = 1.05F;
    private static final float POINT_UPPER_Y = 0.02F;
    private static final float POINT_UPPER_Z = -0.4F;
    // Exactly at the eye a finger is a dot. Whatever leans off the line to the eye shows on the player's screen as going in the direction of that lean, whatever
    // the distance, so these say in which direction it shows: the sleeve raised and out, then hand and finger heading in and down toward the player
    private static final float POINT_FORE_IN     = -0.03F;
    private static final float POINT_FORE_DOWN   = -0.05F;
    private static final float POINT_HAND_IN     = 0.03F;
    private static final float POINT_HAND_DOWN   = 0.06F;
    private static final float POINT_FINGER_IN   = 0.28F;
    private static final float POINT_FINGER_DOWN = 0.44F;

    private static final float REST_UPPER_X      = 0.03F;
    private static final float REST_UPPER_Z      = 0.03F;
    private static final float REST_FORE_X       = 0.02F;
    private static final float REST_FORE_Z       = -0.06F;
    private static final float REST_HAND_Z       = -0.05F;
    private static final float REST_FINGER_Y     = 0.82F;
    private static final float REST_FINGER_Z     = 0.57F;

    // The right arm of the leader, holding the baton out in front of it
    private static final float GRIP_UPPER_X = -0.12F;
    private static final float GRIP_UPPER_Y = 0.96F;
    private static final float GRIP_UPPER_Z = 0.22F;
    private static final float GRIP_FORE_X  = -0.02F;
    private static final float GRIP_FORE_Y  = 0.1F;
    private static final float GRIP_FORE_Z  = -0.99F;
    private static final float BATON_X      = -4.85F;
    private static final float BATON_Z      = -8.3F;
    private static final float GRIP_Y       = 9;
    private static final float GRIP_BAND    = 1.05F;
    private static final int   GRIP_BANDS   = 3;
    /** The oar's length past the fist toward its blade's end and back to its handle's knob, and its blade's breadth. */
    public static final float  OAR_REACH    = 58;
    private static final float OAR_HANDLE   = 14;
    private static final float BLADE_LENGTH = 14;
    private static final float BLADE_WIDTH  = 7;
    /** How the lantern, ledger, purse or censer hanging from the fist sways, in radians and radians a tick. */
    private static final float LANTERN_SWAY      = 0.07F;
    private static final float LANTERN_SWAY_RATE = 0.06F;

    private static final float COWL_TILT        = 0.14F;
    // The lower edge of the fold under the chin, from the neck
    private static final float FOLD_BELOW       = 0.8F;
    private static final float FOLD_AHEAD       = 6.2F;
    public static final float  FOLD_HALF_WIDTH  = 3.5F;

    private static final float STRIP_SWAY_SPEED   = 0.05F;
    private static final float STRIP_SWAY_ANGLE   = 0.022F;
    private static final float STRIP_PHASE_SPREAD = 1.37F;
    // Barely any flare: the cloth falls in long straight lines
    private static final float STRIP_FLARE        = 0.025F;
    private static final float STRIP_FRONT_Z      = 3.15F;
    private static final float STRIP_SIDE_X       = 4.4F;

    // Pulled fully apart, in model units and radians: how far each piece is drawn off the body
    public static final float  APART_HEAD         = 7.5F;
    private static final float APART_HEAD_TIP     = -0.3F;
    private static final float APART_HEAD_TILT    = 0.1F;
    public static final float  APART_CHEST        = 3.6F;
    private static final float APART_CHEST_TIP    = -0.07F;
    public static final float  APART_SKIRT        = 3.4F;
    private static final float APART_SKIRT_TURN   = 0.05F;
    public static final float  APART_HEM          = 7;
    private static final float APART_HEM_TURN     = -0.06F;
    private static final float APART_SHOULDER_OUT = 3;
    private static final float APART_ARM_OUT      = 7;
    private static final float APART_ARM_UP       = 1;
    private static final float APART_ARM_SPLAY    = 0.9F;
    private static final float APART_FORE_SPLAY   = 0.4F;
    private static final float APART_JOINT        = 2.2F;
    private static final float APART_STRIP_OUT    = 1.6F;
    private static final float APART_STRIP_STEP   = 0.9F;
    private static final float APART_STRIP_DROP   = 4;
    private static final float APART_STRIP_FLARE  = 0.14F;
    /** How much of the strips' sway stays once apart. */
    private static final float APART_SWAY         = 0.2F;
    private static final float DRIFT              = 0.3F;
    private static final float DRIFT_TURN         = 0.012F;
    private static final float DRIFT_RATE         = 0.035F;
    private static final float DRIFT_SPREAD       = 2.1F;

    /**
     * x, pivot y, flare side (0 front, 1 back, 2 right, 3 left), z along the side, kind of strip
     */
    private static final float[][] STRIPS = {
            {-3.1F, 14, 0, 0, 0},
            {-1.1F, 15.5F, 0, 0, 2},
            {1.2F, 15, 0, 0, 1},
            {3.2F, 16.5F, 0, 0, 2},
            {-3.1F, 11.5F, 1, 0, 0},
            {-1, 16, 1, 0, 1},
            {1.2F, 14, 1, 0, 0},
            {3.2F, 17, 1, 0, 2},
            {0, 14, 2, -1.3F, 0},
            {0, 15, 2, 1.3F, 2},
            {0, 16, 3, -1.3F, 1},
            {0, 12.5F, 3, 1.3F, 0},
    };
    private static final int[][] STRIP_KINDS = {
            // u, v, width, length
            {0, 72, 3, 22},
            {8, 72, 2, 20},
            {14, 72, 3, 18},
            {22, 72, 2, 16},
    };

    private final ModelPart   clothing;
    private final ModelPart   chest;
    private final ModelPart   waist;
    private final ModelPart   skirt;
    private final ModelPart   hem;
    private final ModelPart   shoulderLeft;
    private final ModelPart   shoulderRight;
    private final ModelPart   head;
    private final ModelPart   hoodCore;
    private final ModelPart   hoodHalo;
    private final ModelPart   baton;
    private final ModelPart   oar;
    private final ModelPart   lantern;
    private final ModelPart   lanternFlame;
    private final ModelPart   ledger;
    private final ModelPart   ledgerMarks;
    private final ModelPart   purse;
    private final ModelPart   purseMarks;
    private final ModelPart   censer;
    private final ModelPart   censerEmbers;
    private final ModelPart   veil;
    private final ModelPart   runes;
    private final ModelPart[] runeParts = new ModelPart[RUNES];
    private final ModelPart[] strips    = new ModelPart[STRIPS.length];
    private final Arm         leftArm;
    private final Arm         rightArm;
    private final ModelPart   rightFist;

    private final Vector3f upper = new Vector3f();
    private final Vector3f fore  = new Vector3f();
    private final Vector3f hand  = new Vector3f();
    private final Vector3f goal  = new Vector3f();

    public VigilFigureModel(ModelPart root)
    {
        super(root, RenderTypes::entityCutout);
        clothing = root.getChild("clothing");
        chest = clothing.getChild("chest");
        waist = clothing.getChild("waist");
        skirt = clothing.getChild("skirt");
        hem = clothing.getChild("hem");
        shoulderLeft = clothing.getChild("shoulder_left");
        shoulderRight = clothing.getChild("shoulder_right");
        head = root.getChild("head");
        var cowl = head.getChild("cowl");
        hoodCore = cowl.getChild("hood_core");
        hoodHalo = cowl.getChild("hood_halo");
        baton = root.getChild("baton");
        oar = root.getChild("oar");
        lantern = root.getChild("lantern");
        lanternFlame = lantern.getChild("flame");
        ledger = root.getChild("ledger");
        ledgerMarks = ledger.getChild("marks");
        purse = root.getChild("purse");
        purseMarks = purse.getChild("marks");
        censer = root.getChild("censer");
        censerEmbers = censer.getChild("embers");
        veil = cowl.getChild("veil");
        runes = root.getChild("runes");
        for (int i = 0; i < RUNES; i++)
            runeParts[i] = runes.getChild("rune" + i);
        for (int i = 0; i < STRIPS.length; i++)
            strips[i] = clothing.getChild("strip" + i);
        leftArm = new Arm(clothing, "left", 1);
        rightArm = new Arm(clothing, "right", -1);
        rightFist = clothing.getChild("right_fist");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        var clothing = root.addOrReplaceChild("clothing", CubeListBuilder.create(), PartPose.ZERO);
        clothing.addOrReplaceChild("chest",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, 2, -2.5F, 7, 8, 5)
                        .texOffs(42, 15).addBox(-4, 2, -3, 8, 2, 6)
                        .texOffs(92, 0).addBox(-3.5F, 0.4F, -2.5F, 7, 2, 5),
                PartPose.ZERO);
        clothing.addOrReplaceChild("waist", CubeListBuilder.create().texOffs(28, 0).addBox(-4, 10, -2.5F, 8, 10, 5), PartPose.ZERO);
        clothing.addOrReplaceChild("skirt",
                CubeListBuilder.create().texOffs(60, 0).addBox(-4.5F, 20, -3, 9, 9, 6, new CubeDeformation(-0.2F, 0, -0.2F)), PartPose.ZERO);
        clothing.addOrReplaceChild("hem",
                CubeListBuilder.create().texOffs(0, 14).addBox(-5, 28.5F, -3, 10, 4, 6, new CubeDeformation(-0.5F, 0, 0)), PartPose.ZERO);
        clothing.addOrReplaceChild("shoulder_right",
                CubeListBuilder.create().texOffs(0, 24).addBox(-3, -0.5F, -3, 3, 1, 6, new CubeDeformation(0, 0.3F, 0)),
                PartPose.offsetAndRotation(-2.4F, 1.8F, 0, 0, 0, -0.42F));
        clothing.addOrReplaceChild("shoulder_left",
                CubeListBuilder.create().texOffs(0, 24).addBox(0, -0.5F, -3, 3, 1, 6, new CubeDeformation(0, 0.3F, 0)),
                PartPose.offsetAndRotation(2.4F, 1.8F, 0, 0, 0, 0.42F));

        for (int i = 0; i < STRIPS.length; i++)
        {
            var strip = STRIPS[i];
            var kind = STRIP_KINDS[(int) strip[4]];
            int side = (int) strip[2];
            float x = stripX(strip);
            float z = stripZ(strip);
            float flareX = side == 0 ? -STRIP_FLARE : side == 1 ? STRIP_FLARE : 0;
            float flareZ = side == 2 ? STRIP_FLARE : side == 3 ? -STRIP_FLARE : 0;
            // The strips on the sides hang edge-on to the front
            float turn = side >= 2 ? Mth.HALF_PI : 0;
            clothing.addOrReplaceChild("strip" + i,
                    CubeListBuilder.create().texOffs(kind[0], kind[1]).addBox(-kind[2] / 2F, 0, -0.5F, kind[2], kind[3], 1),
                    PartPose.offsetAndRotation(x, strip[1], z, flareX, turn, flareZ));
        }

        Arm.create(clothing, "left", -1);
        Arm.create(clothing, "right", 1);
        var fist = CubeListBuilder.create().texOffs(64, 70);
        for (int i = 0; i < GRIP_BANDS; i++)
            fist.addBox(-1.5F, i * GRIP_BAND, -1.5F, 3, 1, 3, new CubeDeformation(0.15F, -0.1F, 0.15F));
        clothing.addOrReplaceChild("right_fist", fist, PartPose.offset(BATON_X, GRIP_Y, BATON_Z));

        var head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0, NECK_Y, 0));
        var cowl = head.addOrReplaceChild("cowl",
                CubeListBuilder.create()
                        // Fold under the chin, closing the opening from below
                        .texOffs(104, 36).addBox(-4.5F, -1.2F, -6.2F, 9, 2, 2)
                        // Floor, its top in the black
                        .texOffs(0, 52).addBox(-4.5F, 0.2F, -5, 9, 1, 7)
                        // Back of the hollow, cut to the arch of the roof in the texture
                        .texOffs(36, 52).addBox(-4, -7.5F, 1.4F, 8, 8, 1, Set.of(Direction.NORTH, Direction.SOUTH)),
                PartPose.rotation(COWL_TILT, 0, 0));

        // The shell slopes down toward the back: walls and roof plates leaning in to close over the head, their front edges thickening into the rim,
        // a ridge on top and a fold of cloth drooping over the opening
        var shell = cowl.addOrReplaceChild("shell",
                CubeListBuilder.create()
                        .texOffs(78, 52).addBox(-1, -5.3F, 1.4F, 2, 1, 6, new CubeDeformation(-0.2F, 0, 0))
                        .texOffs(100, 52).addBox(-1.2F, -4.7F, -1.3F, 2.4F, 1.9F, 1),
                PartPose.offsetAndRotation(0, -4.7F, -5.4F, -0.22F, 0, 0));
        shell.addOrReplaceChild("brow",
                CubeListBuilder.create().texOffs(110, 52).addBox(-1, -0.1F, -2.8F, 2, 1, 3, new CubeDeformation(-0.2F, 0, 0)),
                PartPose.offsetAndRotation(0, -5.2F, 1.5F, 0.46F, 0, 0));
        shell.addOrReplaceChild("wall_right",
                CubeListBuilder.create()
                        .texOffs(0, 36).addBox(-0.5F, -5, -5, 1, 5, 7, new CubeDeformation(0, 0, 0.5F))
                        .texOffs(80, 36).addBox(-0.8F, -5, -6, 2, 5, 2),
                PartPose.offsetAndRotation(-4.3F, 4.9F, 5.4F, 0, 0, 0.09F));
        shell.addOrReplaceChild("wall_left",
                CubeListBuilder.create()
                        .texOffs(20, 36).addBox(-0.5F, -5, -5, 1, 5, 7, new CubeDeformation(0, 0, 0.5F))
                        .texOffs(80, 36).addBox(-1.2F, -5, -6, 2, 5, 2),
                PartPose.offsetAndRotation(4.3F, 4.9F, 5.4F, 0, 0, -0.09F));
        shell.addOrReplaceChild("roof_right",
                CubeListBuilder.create()
                        .texOffs(40, 36).addBox(-0.5F, -6, -5, 1, 6.4F, 7)
                        .texOffs(92, 36).addBox(-0.8F, -5.4F, -6, 2, 5.8F, 2),
                PartPose.offsetAndRotation(-3.85F, 0, 5.4F, 0, 0, 0.68F));
        shell.addOrReplaceChild("roof_left",
                CubeListBuilder.create()
                        .texOffs(60, 36).addBox(-0.5F, -6, -5, 1, 6.4F, 7)
                        .texOffs(92, 36).addBox(-1.2F, -5.4F, -6, 2, 5.8F, 2),
                PartPose.offsetAndRotation(3.85F, 0, 5.4F, 0, 0, -0.68F));

        // The point of the hood falling behind it
        var tail = cowl.addOrReplaceChild("tail0",
                CubeListBuilder.create().texOffs(0, 62).addBox(-3, -2.5F, -0.5F, 6, 5, 4),
                PartPose.offsetAndRotation(0, -3.6F, 3.6F, -0.72F, 0, 0));
        tail = tail.addOrReplaceChild("tail1",
                CubeListBuilder.create().texOffs(20, 62).addBox(-1.5F, -1.5F, -0.3F, 3, 3, 4),
                PartPose.offsetAndRotation(0, 0.2F, 3.2F, -0.42F, 0.08F, 0));
        tail.addOrReplaceChild("tail2",
                CubeListBuilder.create().texOffs(34, 62).addBox(-1, -1, -0.2F, 2, 2, 4),
                PartPose.offsetAndRotation(0, 0, 3.4F, -0.38F, 0.1F, 0));

        // Only ever drawn glowing: a light deep in the hollow, and the haze it casts out of the opening
        cowl.addOrReplaceChild("hood_core",
                CubeListBuilder.create().texOffs(84, 72).addBox(-3.5F, -8.5F, 0, 7, 9, 0, Set.of(Direction.NORTH)),
                PartPose.offset(0, 0, 1.2F));
        cowl.addOrReplaceChild("hood_halo",
                CubeListBuilder.create().texOffs(64, 72).addBox(-10, -10, 0, 20, 20, 0, Set.of(Direction.NORTH)),
                PartPose.offset(0, -4, -7));
        // A veil hanging from the brim over the opening, only ever drawn in its own pass, from a texture of its own laid out on this one's free corner
        cowl.addOrReplaceChild("veil",
                CubeListBuilder.create().texOffs(VEIL_U, VEIL_V).addBox(-VEIL_WIDTH / 2F, 0, 0, VEIL_WIDTH, VEIL_LENGTH, 0, Set.of(Direction.NORTH)),
                PartPose.offsetAndRotation(0, VEIL_TOP, VEIL_Z, VEIL_TILT, 0, 0));

        var baton = root.addOrReplaceChild("baton",
                CubeListBuilder.create()
                        .texOffs(96, 64).addBox(-1, 5, -1, 2, 30, 2, new CubeDeformation(-0.2F))
                        .texOffs(108, 64).addBox(-1.5F, 1.5F, -1.5F, 3, 4, 3, new CubeDeformation(-0.1F))
                        .texOffs(108, 72).addBox(-1.5F, 6, -1.5F, 3, 1, 3, new CubeDeformation(-0.25F))
                        .texOffs(108, 78).addBox(-1, -0.3F, -1, 2, 2, 2, new CubeDeformation(-0.35F))
                        .texOffs(118, 78).addBox(-1, 34.5F, -1, 2, 2, 2, new CubeDeformation(-0.05F)),
                PartPose.offset(BATON_X, 0, BATON_Z));
        // Rings where the hand doesn't reach
        baton.addOrReplaceChild("ring",
                CubeListBuilder.create().texOffs(108, 72).addBox(-1.5F, 25, -1.5F, 3, 1, 3, new CubeDeformation(-0.3F)),
                PartPose.ZERO);

        // The oar, turned about the fist: its shaft running toward its blade along +y, the blade thin across x so it cuts edge first when held up and
        // meets the air flat as it sweeps, drawn only in its own pass from a texture of its own
        float bladeFrom = OAR_REACH - BLADE_LENGTH;
        root.addOrReplaceChild("oar",
                CubeListBuilder.create()
                        .texOffs(10, 0).addBox(-1.5F, -OAR_HANDLE - 2, -1.5F, 3, 2, 3, new CubeDeformation(-0.2F))
                        .texOffs(0, 0).addBox(-1, -OAR_HANDLE, -1, 2, OAR_HANDLE + bladeFrom - 4, 2, new CubeDeformation(-0.1F))
                        .texOffs(10, 6).addBox(-1.5F, bladeFrom - 5, -1.5F, 3, 1, 3, new CubeDeformation(-0.15F))
                        .texOffs(24, 0).addBox(-0.5F, bladeFrom - 4, -2, 1, 4, 4, ModelBoxes.SUNK)
                        .texOffs(24, 10).addBox(-0.5F, bladeFrom, -BLADE_WIDTH / 2, 1, BLADE_LENGTH - 1, BLADE_WIDTH)
                        .texOffs(24, 32).addBox(-0.5F, OAR_REACH - 1, -3, 1, 1, 6, ModelBoxes.SUNK),
                PartPose.offset(BATON_X, GRIP_Y + GRIP_BANDS * GRIP_BAND / 2, BATON_Z));

        // The lantern, hanging by its bail from the fist: a cap and roof over four posts, a base under them and the flame between, which is only ever drawn
        // glowing in a pass of its own; all from a texture of its own. The posts are sunk a hair so none of their faces lies on the roof's or the base's
        var lantern = root.addOrReplaceChild("lantern",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-0.5F, -2, -0.5F, 1, 4, 1)
                        .texOffs(8, 0).addBox(-1.5F, 2, -1.5F, 3, 1, 3, ModelBoxes.SUNK)
                        .texOffs(0, 8).addBox(-3, 3, -3, 6, 1, 6)
                        .texOffs(24, 0).addBox(-3, 4, -3, 1, 6, 1, ModelBoxes.SUNK)
                        .texOffs(24, 0).addBox(2, 4, -3, 1, 6, 1, ModelBoxes.SUNK)
                        .texOffs(24, 0).addBox(-3, 4, 2, 1, 6, 1, ModelBoxes.SUNK)
                        .texOffs(24, 0).addBox(2, 4, 2, 1, 6, 1, ModelBoxes.SUNK)
                        .texOffs(0, 16).addBox(-3, 10, -3, 6, 1, 6),
                PartPose.offset(BATON_X, GRIP_Y + GRIP_BANDS * GRIP_BAND, BATON_Z));
        lantern.addOrReplaceChild("flame", CubeListBuilder.create().texOffs(32, 0).addBox(-1, 5.5F, -1, 2, 4, 2), PartPose.ZERO);

        // The ledger, hanging shut by a chain from the fist, its front cover to the fore: two boards over the block of its pages, a spine down its left,
        // and over the front board the tallies cut in it, which are only ever drawn glowing in a pass of their own; all from a texture of its own
        var ledger = root.addOrReplaceChild("ledger",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-0.5F, -2, -0.5F, 1, 5, 1)
                        .texOffs(0, 8).addBox(-4, 3, 1, 8, 11, 1)
                        .texOffs(20, 8).addBox(-3.5F, 3.5F, -1, 7, 10, 2, ModelBoxes.SUNK)
                        .texOffs(0, 24).addBox(-4, 3, -2, 8, 11, 1)
                        .texOffs(40, 8).addBox(-5, 3, -2, 1, 11, 4),
                PartPose.offset(BATON_X, GRIP_Y + GRIP_BANDS * GRIP_BAND, BATON_Z));
        ledger.addOrReplaceChild("marks", CubeListBuilder.create().texOffs(0, 40).addBox(-4, 4, -2.05F, 8, 8, 0, ModelBoxes.FRONT), PartPose.ZERO);

        // The purse, hanging by its cord from the fist: a frill of leather over the neck its drawstring gathers, a belly bulging under it and its bottom
        // drawn in, and over the belly's front the sigil stitched in it, which is only ever drawn glowing in a pass of its own; all from a texture of its own.
        // The cord, neck and the belly's top and bottom are sunk a hair so none of their faces lies on another's
        var purse = root.addOrReplaceChild("purse",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-0.5F, -2, -0.5F, 1, 3, 1, ModelBoxes.SUNK)
                        .texOffs(8, 0).addBox(-2, 1, -2, 4, 1, 4)
                        .texOffs(24, 0).addBox(-1.5F, 2, -1.5F, 3, 1, 3, ModelBoxes.SUNK)
                        .texOffs(0, 8).addBox(-2.5F, 3, -2.5F, 5, 1, 5, ModelBoxes.SUNK)
                        .texOffs(0, 16).addBox(-3.5F, 4, -3.5F, 7, 5, 7)
                        .texOffs(32, 8).addBox(-2.5F, 9, -2.5F, 5, 1, 5, ModelBoxes.SUNK),
                PartPose.offset(BATON_X, GRIP_Y + GRIP_BANDS * GRIP_BAND, BATON_Z));
        purse.addOrReplaceChild("marks", CubeListBuilder.create().texOffs(0, 40).addBox(-2.5F, 4, -3.55F, 5, 5, 0, ModelBoxes.FRONT), PartPose.ZERO);

        // The censer, hanging on its chain from the fist: a finial over its lid, the lid pierced round its band, a bowl under it on a foot, and round the
        // lid's band the embers showing through its piercings, only ever drawn glowing in a pass of their own; all from a texture of its own. The chain,
        // finial, the lid's top and the bowl are sunk a hair so none of their faces lies on another's
        var censer = root.addOrReplaceChild("censer",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-0.5F, -2, -0.5F, 1, 7, 1, ModelBoxes.SUNK)
                        .texOffs(4, 0).addBox(-1, 5, -1, 2, 1, 2, ModelBoxes.SUNK)
                        .texOffs(0, 8).addBox(-2, 6, -2, 4, 1, 4, ModelBoxes.SUNK)
                        .texOffs(0, 16).addBox(-3, 7, -3, 6, 2, 6)
                        .texOffs(0, 26).addBox(-3.5F, 9, -3.5F, 7, 3, 7, ModelBoxes.SUNK)
                        .texOffs(28, 8).addBox(-2, 12, -2, 4, 1, 4),
                PartPose.offset(BATON_X, GRIP_Y + GRIP_BANDS * GRIP_BAND, BATON_Z));
        censer.addOrReplaceChild("embers", CubeListBuilder.create().texOffs(0, 40).addBox(-3, 7, -3, 6, 2, 6, ModelBoxes.PROUD), PartPose.ZERO);

        var runes = root.addOrReplaceChild("runes", CubeListBuilder.create(), PartPose.offset(0, RUNE_Y, RUNE_Z));
        for (int i = 0; i < RUNES; i++)
        {
            runes.addOrReplaceChild("rune" + i,
                    CubeListBuilder.create().texOffs(i % 6 * 16, 96 + i / 6 * 16).addBox(-8, -8, 0, 16, 16, 0, Set.of(Direction.NORTH)),
                    PartPose.ZERO);
        }

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(State state)
    {
        super.setupAnim(state);

        var pose = state.pose;
        var pass = state.pass;

        clothing.visible = pass == Pass.BODY;
        head.visible = pass == Pass.BODY || pass == Pass.HOOD || pass == Pass.EMBLEM && pose.emblem == Emblem.VEIL;
        hoodCore.visible = pass == Pass.HOOD;
        hoodHalo.visible = pass == Pass.HOOD;
        baton.visible = pose.leader && !pose.batonAway && (pass == Pass.BODY || pass == Pass.BATON);
        baton.y -= pose.batonLift;
        runes.visible = pass == Pass.RUNE;
        veil.visible = pass == Pass.EMBLEM && pose.emblem == Emblem.VEIL;
        oar.visible = pass == Pass.EMBLEM && pose.emblem == Emblem.OAR;
        if (oar.visible)
            poseOar(pose);
        lantern.visible = pose.emblem == Emblem.LANTERN && (pass == Pass.EMBLEM || pass == Pass.EMBLEM_LIGHT);
        lantern.skipDraw = pass == Pass.EMBLEM_LIGHT;
        lanternFlame.visible = pass == Pass.EMBLEM_LIGHT;
        if (lantern.visible)
            sway(lantern, pose);
        ledger.visible = pose.emblem == Emblem.LEDGER && (pass == Pass.EMBLEM || pass == Pass.EMBLEM_LIGHT);
        ledger.skipDraw = pass == Pass.EMBLEM_LIGHT;
        ledgerMarks.visible = pass == Pass.EMBLEM_LIGHT;
        if (ledger.visible)
            sway(ledger, pose);
        purse.visible = pose.emblem == Emblem.PURSE && (pass == Pass.EMBLEM || pass == Pass.EMBLEM_LIGHT);
        purse.skipDraw = pass == Pass.EMBLEM_LIGHT;
        purseMarks.visible = pass == Pass.EMBLEM_LIGHT;
        if (purse.visible)
            sway(purse, pose);
        censer.visible = pose.emblem == Emblem.CENSER && (pass == Pass.EMBLEM || pass == Pass.EMBLEM_LIGHT);
        censer.skipDraw = pass == Pass.EMBLEM_LIGHT;
        censerEmbers.visible = pass == Pass.EMBLEM_LIGHT;
        if (censer.visible)
        {
            sway(censer, pose);
            censer.xRot -= pose.swing;
        }

        head.yRot = pose.headYaw;
        head.xRot = pose.headPitch;
        head.zRot = pose.headTilt;

        if (pass == Pass.RUNE)
        {
            runes.x = pose.runeX;
            runes.y = pose.runeY;
            runes.z = pose.runeZ;
            runes.xScale = pose.runeScale;
            runes.yScale = pose.runeScale;
            for (int i = 0; i < RUNES; i++)
                runeParts[i].visible = i == pose.rune;
        }
        if (pass != Pass.BODY)
            return;

        float sway = STRIP_SWAY_ANGLE * Mth.lerp(pose.apart, 1, APART_SWAY);
        for (int i = 0; i < strips.length; i++)
        {
            float phase = pose.time * STRIP_SWAY_SPEED + pose.phase + i * STRIP_PHASE_SPREAD;
            strips[i].xRot += Mth.sin(phase) * sway;
            strips[i].zRot += Mth.cos(phase * 0.8F + i) * sway;
        }

        if (pose.apart > 0)
        {
            poseApart(leftArm, pose);
            poseApart(rightArm, pose);
            rightFist.visible = false;
            pullApart(pose);
            return;
        }
        poseLeft(pose);
        boolean grips = pose.leader || pose.emblem == Emblem.OAR || pose.emblem == Emblem.LANTERN || pose.emblem == Emblem.LEDGER
                        || pose.emblem == Emblem.PURSE || pose.emblem == Emblem.CENSER;
        rightFist.visible = grips;
        if (grips)
            poseGrip(pose.batonLift);
        else
            poseRest(rightArm, pose);
    }

    /** Swings what hangs from the fist a little on its own clock. */
    private static void sway(ModelPart hanging, Pose pose)
    {
        hanging.zRot = Mth.sin(pose.time * LANTERN_SWAY_RATE + pose.phase) * LANTERN_SWAY;
        hanging.xRot = Mth.cos(pose.time * LANTERN_SWAY_RATE * 0.8F + pose.phase) * LANTERN_SWAY * 0.7F;
    }

    /**
     * Where the pointing finger of that pose starts and where it heads, in model space, for tests.
     */
    public void fingerLine(State state, Vector3f base, Vector3f direction)
    {
        setupAnim(state);
        var finger = leftArm.finger;
        base.set(finger.x, finger.y, finger.z);
        float sinX = Mth.sin(finger.xRot);
        direction.set(sinX * Mth.sin(finger.yRot), Mth.cos(finger.xRot), sinX * Mth.cos(finger.yRot));
    }

    public static int stripCount()
    {
        return STRIPS.length;
    }

    /**
     * Where the free end of a strip of the robe hangs, in model space, leaving out its sway.
     */
    public static Vector3f stripEnd(int index, Vector3f out)
    {
        var strip = STRIPS[index];
        return out.set(stripX(strip), strip[1] + STRIP_KINDS[(int) strip[4]][3], stripZ(strip));
    }

    private static float stripX(float[] strip)
    {
        return strip[2] == 2 ? -STRIP_SIDE_X : strip[2] == 3 ? STRIP_SIDE_X : strip[0];
    }

    private static float stripZ(float[] strip)
    {
        return strip[2] == 0 ? -STRIP_FRONT_Z : strip[2] == 1 ? STRIP_FRONT_Z : strip[3];
    }

    /**
     * The middle of the lower edge of the fold under the opening of the hood, in model space, the head pitched that far.
     */
    public static Vector3f hoodFold(float headPitch, Vector3f out)
    {
        float tilt = headPitch + COWL_TILT;
        float cos = Mth.cos(tilt);
        float sin = Mth.sin(tilt);
        return out.set(0, NECK_Y + FOLD_BELOW * cos + FOLD_AHEAD * sin, FOLD_BELOW * sin - FOLD_AHEAD * cos);
    }

    /**
     * The arm chain is a flat list of parts placed in model space, since each segment aims at a point of its own.
     */
    private void poseLeft(Pose pose)
    {
        float raise = pose.raise;
        if (raise <= 0)
        {
            poseRest(leftArm, pose);
            return;
        }

        float side = leftArm.side;
        float x = side * SHOULDER_X;
        float y = SHOULDER_Y;
        float z = 0;

        upper.set(side * (REST_UPPER_X + pose.splay), 1, REST_UPPER_Z).normalize();
        goal.set(side * POINT_UPPER_X, POINT_UPPER_Y, POINT_UPPER_Z).normalize();
        upper.lerp(goal, raise).normalize();
        place(leftArm.upper, x, y, z, upper);
        x += upper.x * UPPER_LENGTH;
        y += upper.y * UPPER_LENGTH;
        z += upper.z * UPPER_LENGTH;

        fore.set(side * REST_FORE_X, 1, REST_FORE_Z).normalize();
        leaningToward(goal, pose, x, y, z, POINT_FORE_IN, POINT_FORE_DOWN);
        fore.lerp(goal, raise).normalize();
        place(leftArm.fore, x, y, z, fore);
        placeDrapes(leftArm, x, y, z, raise, raise);
        x += fore.x * FORE_LENGTH;
        y += fore.y * FORE_LENGTH;
        z += fore.z * FORE_LENGTH;

        hand.set(0, 1, REST_HAND_Z).normalize();
        leaningToward(goal, pose, x, y, z, POINT_HAND_IN, POINT_HAND_DOWN);
        hand.lerp(goal, raise).normalize();
        place(leftArm.hand, x, y, z, hand);
        x += hand.x * PALM_LENGTH - side * FINGER_INSET;
        y += hand.y * PALM_LENGTH;
        z += hand.z * PALM_LENGTH;

        upper.set(0, REST_FINGER_Y, REST_FINGER_Z).normalize();
        leaningToward(goal, pose, x, y, z, POINT_FINGER_IN, POINT_FINGER_DOWN);
        upper.lerp(goal, raise).normalize();
        place(leftArm.finger, x, y, z, upper);
    }

    private void poseRest(Arm arm, Pose pose)
    {
        float side = arm.side;
        float x = side * SHOULDER_X;
        float y = SHOULDER_Y;
        float z = 0;

        upper.set(side * (REST_UPPER_X + pose.splay), 1, REST_UPPER_Z).normalize();
        place(arm.upper, x, y, z, upper);
        x += upper.x * UPPER_LENGTH;
        y += upper.y * UPPER_LENGTH;
        z += upper.z * UPPER_LENGTH;

        fore.set(side * REST_FORE_X, 1, REST_FORE_Z).normalize();
        place(arm.fore, x, y, z, fore);
        placeDrapes(arm, x, y, z, 0, 0);
        x += fore.x * FORE_LENGTH;
        y += fore.y * FORE_LENGTH;
        z += fore.z * FORE_LENGTH;

        hand.set(0, 1, REST_HAND_Z).normalize();
        place(arm.hand, x, y, z, hand);
        x += hand.x * PALM_LENGTH - side * FINGER_INSET;
        y += hand.y * PALM_LENGTH;
        z += hand.z * PALM_LENGTH;

        goal.set(0, REST_FINGER_Y, REST_FINGER_Z).normalize();
        place(arm.finger, x, y, z, goal);
        arm.hand.visible = true;
        arm.finger.visible = true;
    }

    private void pullApart(Pose pose)
    {
        float apart = pose.apart;
        chest.y -= APART_CHEST * apart;
        chest.xRot += APART_CHEST_TIP * apart;
        skirt.y += APART_SKIRT * apart;
        skirt.zRot += APART_SKIRT_TURN * apart;
        hem.y += APART_HEM * apart;
        hem.zRot += APART_HEM_TURN * apart;
        shoulderLeft.x += APART_SHOULDER_OUT * apart;
        shoulderRight.x -= APART_SHOULDER_OUT * apart;
        shoulderLeft.y -= (APART_CHEST + APART_ARM_UP) * apart;
        shoulderRight.y -= (APART_CHEST + APART_ARM_UP) * apart;
        head.y -= APART_HEAD * apart;
        head.xRot += APART_HEAD_TIP * apart;
        head.zRot += APART_HEAD_TILT * apart;
        var pieces = new ModelPart[] { chest, waist, skirt, hem, shoulderLeft, shoulderRight, head };
        for (int i = 0; i < pieces.length; i++)
            drift(pieces[i], i, pose);

        for (int i = 0; i < strips.length; i++)
        {
            var strip = strips[i];
            float out = (APART_STRIP_OUT + i % 3 * APART_STRIP_STEP) * apart;
            float length = Mth.length(strip.x, strip.z);
            strip.x += strip.x / length * out;
            strip.z += strip.z / length * out;
            strip.y += APART_STRIP_DROP * apart;
            if (STRIPS[i][2] < 2)
                strip.xRot += Math.signum(strip.z) * APART_STRIP_FLARE * apart;
            else
                strip.zRot -= Math.signum(strip.x) * APART_STRIP_FLARE * apart;
            drift(strip, pieces.length + i, pose);
        }
    }

    /** An arm pulled off the shoulder and out to the side, each of its joints opened a little. */
    private void poseApart(Arm arm, Pose pose)
    {
        float apart = pose.apart;
        float side = arm.side;
        float x = side * (SHOULDER_X + APART_ARM_OUT * apart);
        float y = SHOULDER_Y - (APART_CHEST + APART_ARM_UP) * apart;
        float z = 0;

        upper.set(side * (REST_UPPER_X + APART_ARM_SPLAY * apart), 1, REST_UPPER_Z).normalize();
        place(arm.upper, x, y, z, upper);
        float reach = UPPER_LENGTH + APART_JOINT * apart;
        x += upper.x * reach;
        y += upper.y * reach;
        z += upper.z * reach;

        fore.set(side * (REST_FORE_X + APART_FORE_SPLAY * apart), 1, REST_FORE_Z).normalize();
        place(arm.fore, x, y, z, fore);
        placeDrapes(arm, x, y, z, 0, 0);
        reach = FORE_LENGTH + APART_JOINT * apart;
        x += fore.x * reach;
        y += fore.y * reach;
        z += fore.z * reach;

        hand.set(0, 1, REST_HAND_Z).normalize();
        place(arm.hand, x, y, z, hand);
        x += hand.x * PALM_LENGTH - side * FINGER_INSET;
        y += hand.y * PALM_LENGTH;
        z += hand.z * PALM_LENGTH;

        goal.set(0, REST_FINGER_Y, REST_FINGER_Z).normalize();
        place(arm.finger, x, y, z, goal);
        arm.hand.visible = true;
        arm.finger.visible = true;
        int piece = side > 0 ? 20 : 24;
        drift(arm.upper, piece, pose);
        drift(arm.fore, piece + 1, pose);
        drift(arm.hand, piece + 2, pose);
        drift(arm.finger, piece + 2, pose);
    }

    /** The middle of a forearm pulled fully apart, in model space; side 1 is the figure's left. */
    public static Vector3f apartForearm(float side, Vector3f out)
    {
        var upper = new Vector3f(side * (REST_UPPER_X + APART_ARM_SPLAY), 1, REST_UPPER_Z).normalize().mul(UPPER_LENGTH + APART_JOINT);
        var fore = new Vector3f(side * (REST_FORE_X + APART_FORE_SPLAY), 1, REST_FORE_Z).normalize().mul(FORE_LENGTH / 2);
        return out.set(side * (SHOULDER_X + APART_ARM_OUT), SHOULDER_Y - APART_CHEST - APART_ARM_UP, 0).add(upper).add(fore);
    }

    /** A piece held apart drifts a hair on its own slow clock. */
    private static void drift(ModelPart part, int piece, Pose pose)
    {
        float t = pose.time * DRIFT_RATE + pose.phase + piece * DRIFT_SPREAD;
        float reach = DRIFT * pose.apart;
        part.x += Mth.sin(t) * reach;
        part.y += Mth.cos(t * 0.73F + piece) * reach;
        part.z += Mth.sin(t * 0.61F + 2 * piece) * reach;
        part.zRot += Mth.sin(t * 0.83F + piece) * DRIFT_TURN * pose.apart;
    }

    /** The right arm held out, its fist lifted that far, in model units, as the leader lifts its baton to strike it down. */
    private void poseGrip(float lift)
    {
        float x = -SHOULDER_X;
        float y = SHOULDER_Y;
        float z = 0;

        upper.set(GRIP_UPPER_X, GRIP_UPPER_Y, GRIP_UPPER_Z).normalize();
        place(rightArm.upper, x, y, z, upper);
        x += upper.x * UPPER_LENGTH;
        y += upper.y * UPPER_LENGTH;
        z += upper.z * UPPER_LENGTH;

        fore.set(GRIP_FORE_X, GRIP_FORE_Y - lift / FORE_LENGTH, GRIP_FORE_Z).normalize();
        rightFist.y -= lift;
        place(rightArm.fore, x, y, z, fore);
        placeDrapes(rightArm, x, y, z, 0, 1);

        rightArm.hand.visible = false;
        rightArm.finger.visible = false;
    }

    /**
     * The oar turns about the fist: its blade heads to the bearing, from straight ahead toward the figure's right, leaning that far from straight up.
     */
    private void poseOar(Pose pose)
    {
        oar.xRot = Mth.PI - pose.oarLean;
        oar.yRot = pose.oarBearing - Mth.PI;
        oar.zRot = 0;
    }

    /**
     * The sleeve keeps hanging straight down from a raised arm: one curtain under the upper arm and a shorter one under the forearm. Both stay out of sight while the arm hangs.
     */
    private void placeDrapes(Arm arm, float elbowX, float elbowY, float elbowZ, float wing, float cuff)
    {
        arm.wing.visible = wing > DRAPES_SHOW_FROM;
        arm.wing.x = elbowX - upper.x * UPPER_LENGTH * (1 - WING_DRAPE_ALONG);
        arm.wing.y = elbowY - upper.y * UPPER_LENGTH * (1 - WING_DRAPE_ALONG);
        arm.wing.z = elbowZ - upper.z * UPPER_LENGTH * (1 - WING_DRAPE_ALONG);
        arm.wing.yRot = (float) Mth.atan2(-upper.z, upper.x);
        arm.wing.yScale = Mth.lerp(wing, WING_REST_SCALE, 1);

        arm.drape.visible = cuff > DRAPES_SHOW_FROM;
        arm.drape.x = elbowX + fore.x * FORE_LENGTH * CUFF_DRAPE_ALONG;
        arm.drape.y = elbowY + fore.y * FORE_LENGTH * CUFF_DRAPE_ALONG;
        arm.drape.z = elbowZ + fore.z * FORE_LENGTH * CUFF_DRAPE_ALONG;
        arm.drape.yRot = (float) Mth.atan2(-fore.z, fore.x);
        arm.drape.yScale = Mth.lerp(cuff, WING_REST_SCALE, CUFF_DRAPE_SCALE);
    }

    private static Vector3f toward(Vector3f out, Pose pose, float x, float y, float z)
    {
        out.set(pose.targetX - x, pose.targetY - y, pose.targetZ - z);
        return out.lengthSquared() < 1.0E-4F ? out.set(0, 0, -1) : out.normalize();
    }

    /**
     * Toward the target of a left arm, leaning off the line to it toward the middle of the body and down.
     */
    private static Vector3f leaningToward(Vector3f out, Pose pose, float x, float y, float z, float in, float down)
    {
        return toward(out, pose, x, y, z).add(-in, down, 0).normalize();
    }

    /**
     * Stands the part at that point with its +y axis along the unit direction.
     */
    private static void place(ModelPart part, float x, float y, float z, Vector3f direction)
    {
        part.x = x;
        part.y = y;
        part.z = z;
        part.xRot = -(float) Math.acos(Mth.clamp(direction.y, -1, 1));
        part.yRot = (float) Mth.atan2(-direction.x, -direction.z);
        part.zRot = 0;
    }

    /**
     * What a pass of the model draws. Sleeves and robe never glow, and the glowing parts each follow their own timing and intensity.
     */
    public enum Pass
    {
        BODY, RUNE, HOOD, BATON, EMBLEM,
        /**
         * What glows of the emblem, only ever drawn glowing: the flame in the Lamplighter's lantern, the tallies on the Tallyman's ledger, the sigil on the
         * Almoner's purse, the embers in the Thurifer's censer.
         */
        EMBLEM_LIGHT
    }

    /** What a figure carries of its own, drawn in the {@link Pass#EMBLEM} pass from its own texture. */
    public enum Emblem
    {
        NONE, VEIL, OAR, LANTERN, LEDGER, PURSE, CENSER
    }

    /**
     * Everything about the pose of one figure this frame, shared by the states of its passes.
     */
    public static final class Pose
    {
        public float time;
        public float phase;
        public float splay;
        public float headYaw;
        public float headPitch;
        public float headTilt;
        public float targetX;
        public float targetY;
        public float targetZ;
        public float raise;
        public boolean leader;
        public int rune;
        /** Where its rune is drawn and how large: on the chest unless moved. */
        public float runeX = 0;
        public float runeY = RUNE_Y;
        public float runeZ = RUNE_Z;
        public float runeScale = RUNE_SCALE;
        public Emblem emblem = Emblem.NONE;
        /** Where its oar's blade heads, a bearing from straight ahead toward its right, and how far it leans from straight up, both in radians. */
        public float oarBearing = Mth.HALF_PI;
        public float oarLean;
        /** How far its censer is swung forward on its chain, in radians. */
        public float swing;
        /** How far the leader lifts its baton and the fist holding it, in model units, and whether it has put its baton away for something else. */
        public float batonLift;
        public boolean batonAway;
        /** How far it is pulled apart into pieces, 0 whole to 1. */
        public float apart;
    }

    public record State(Pose pose, Pass pass)
    {
    }

    private static final class Arm
    {
        private final ModelPart upper;
        private final ModelPart fore;
        private final ModelPart hand;
        private final ModelPart finger;
        private final ModelPart wing;
        private final ModelPart drape;
        private final float     side;

        private Arm(ModelPart clothing, String name, float side)
        {
            upper = clothing.getChild(name + "_upper");
            fore = clothing.getChild(name + "_fore");
            hand = clothing.getChild(name + "_hand");
            finger = clothing.getChild(name + "_finger");
            wing = clothing.getChild(name + "_wing");
            drape = clothing.getChild(name + "_drape");
            this.side = side;
        }

        /**
         * @param thumb the side of the hand the thumb is on, toward the middle of the body
         */
        private static void create(PartDefinition clothing, String name, float thumb)
        {
            clothing.addOrReplaceChild(name + "_upper",
                    CubeListBuilder.create().texOffs(26, 24).addBox(-2, -0.6F, -2, 4, 7, 4, new CubeDeformation(-0.5F, -0.2F, -0.5F)),
                    PartPose.ZERO);
            // The sleeve narrows toward its end, the hand wider than what it comes out of
            clothing.addOrReplaceChild(name + "_fore",
                    CubeListBuilder.create()
                            .texOffs(42, 24).addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(-0.55F, 0, -0.55F))
                            .texOffs(58, 24).addBox(-2.5F, 5.4F, -2.5F, 5, 3, 5, new CubeDeformation(-1.25F, 0, -1.25F)),
                    PartPose.ZERO);
            // A bony wrist, then a long palm with the back of the hand up when pointing, the other fingers folded under its end and a thumb to the side
            clothing.addOrReplaceChild(name + "_hand",
                    CubeListBuilder.create()
                            .texOffs(64, 64).addBox(-0.5F, -0.5F, -0.5F, 1, 3, 1, new CubeDeformation(0.25F, 0, 0.25F))
                            .texOffs(70, 64).addBox(-1, 1.6F, -0.5F, 2, 3, 1, new CubeDeformation(0.9F, 0.75F, 0.45F))
                            .texOffs(84, 64).addBox(-thumb * 0.3F - 1, 5.2F, -0.1F, 2, 1, 1, new CubeDeformation(-0.55F, 0.35F, 0.35F))
                            .texOffs(84, 64).addBox(-thumb * 1.4F - 1, 5.1F, -0.1F, 2, 1, 1, new CubeDeformation(-0.55F, 0.25F, 0.35F))
                            .texOffs(90, 64).addBox(thumb * 2.1F - 0.5F, 1.9F, -0.1F, 1, 2, 1, new CubeDeformation(0.05F, 0.5F, 0.05F)),
                    PartPose.ZERO);
            // Two joints, thinning toward the tip
            clothing.addOrReplaceChild(name + "_finger",
                    CubeListBuilder.create()
                            .texOffs(78, 64).addBox(-0.5F, 0.4F, -0.5F, 1, 3, 1, new CubeDeformation((FINGER_WIDTH - 1) / 2, 0.4F, (FINGER_WIDTH - 1) / 2))
                            .texOffs(78, 64).addBox(-0.5F, 3.5F, -0.5F, 1, 3, 1, new CubeDeformation(0.1F, 0, 0.1F)),
                    PartPose.ZERO);
            clothing.addOrReplaceChild(name + "_wing",
                    CubeListBuilder.create().texOffs(78, 24).addBox(-2.5F, 0, -0.5F, 5, 7, 1, new CubeDeformation(0.9F, 0, -0.1F)),
                    PartPose.ZERO);
            clothing.addOrReplaceChild(name + "_drape",
                    CubeListBuilder.create().texOffs(78, 24).addBox(-2.5F, 0, -0.5F, 5, 7, 1, new CubeDeformation(-0.5F, 0, 0.4F)),
                    PartPose.ZERO);
        }
    }
}
