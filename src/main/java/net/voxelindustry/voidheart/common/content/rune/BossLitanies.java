package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The litanies taken from the void's bosses, each a fight's signature attack turned to a staff and taught by a blueprint from a Blessed Contraption: the green
 * fire of the Maleficent Wisps, the bile of the Sanctum and the Dragoon's void fire beam.
 */
public final class BossLitanies
{
    public static final Identifier FUNERARY_FLAME = Identifier.fromNamespaceAndPath(MODID, "funerary_flame");
    public static final Identifier BILE           = Identifier.fromNamespaceAndPath(MODID, "bile");
    public static final Identifier DRAGOON_BEAM   = Identifier.fromNamespaceAndPath(MODID, "dragoon_beam");

    private BossLitanies()
    {
    }

    public static void register()
    {
        Litanies.cast(FUNERARY_FLAME, FuneraryFlameLitany.INSTANCE);
        Litanies.cast(BILE, BileLitany.INSTANCE);
        Litanies.cast(DRAGOON_BEAM, DragoonBeamLitany.INSTANCE);
        DragoonBeamLitany.register();
    }

    /**
     * The rune graven on the staff in that hand, or on the Assault Staff firing now, read as its element and form would have it, for a litany that leans on the plain grammar for whom it reaches.
     */
    public static @Nullable RuneAct act(ServerLevel level, Player caster, InteractionHand hand)
    {
        var firing = AssaultStaff.firing(caster);
        var staff = firing != null ? firing : caster.getItemInHand(hand);
        var rune = RuneHolders.rune(staff);
        var cast = rune == null ? null : RuneEffects.resolve(rune, firing != null ? RuneCarrier.ASSAULT_STAFF : RuneCarrier.STAFF);
        return cast == null ? null : RuneAct.of(level, cast, caster, staff, RuneColour.PLAIN);
    }

    /**
     * What the caster looks at within reach.
     */
    static RuneCasting.Sight sight(ServerLevel level, Player caster, double reach)
    {
        return RuneCasting.sight(level, caster, caster.getEyePosition(), caster.getLookAngle(), reach);
    }

    /**
     * Glyphs of the script lit along a line in a colour of the litany's own, burning out.
     */
    static void drawLine(ServerLevel level, int rgb, Vec3 from, Vec3 to, double step, float size, int lifetime)
    {
        var line = to.subtract(from);
        int steps = Math.max(1, (int) Math.ceil(line.length() / step));
        var random = level.getRandom();
        for (int i = 0; i <= steps; i++)
        {
            var at = from.add(line.scale(i / (double) steps));
            var options = new RuneGlyphParticleOptions(random.nextInt(RuneScript.CHARACTERS), rgb, size, lifetime, RuneGlyphParticleOptions.FACING_CAMERA);
            level.sendParticles(options, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }
}
