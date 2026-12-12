package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.machine.DrawCredit;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.*;

/**
 * Draws from the grid from the moment it is set down, deploys while that draw is met and holds its field up while it stands, filing it in
 * {@link ContravoidFields} for the convoy to keep out of. Monsters in the field fall sick.
 */
public class ContravoidPylonTile extends TileBase
{
    /** How often the field's reach is sent to clients while it changes. */
    private static final int SYNC_EVERY = 10;

    private final DrawCredit credit = new DrawCredit();
    private PylonRise    rise  = new PylonRise();
    private MachinePower power = MachinePower.IDLE;

    public ContravoidPylonTile(BlockPos pos, BlockState state)
    {
        super(PylonContent.CONTRAVOID_PYLON_TILE, pos, state);
    }

    public static void tickServer(Level level, BlockPos pos, BlockState state, ContravoidPylonTile pylon)
    {
        if (level instanceof ServerLevel server)
            pylon.tick(server);
    }

    private void tick(ServerLevel level)
    {
        var pos = getBlockPos();
        var before = rise.stage();
        double radiusBefore = rise.radius();
        boolean powered = rise.draws() && credit.pay(DRAW, amount -> VoidEnergy.draw(level, pos, amount));
        power = rise.draws() ? MachinePower.of(DRAW, powered ? DRAW : credit.lastDrawn()) : MachinePower.IDLE;
        var stage = rise.tick(powered);

        if (stage == PylonRise.Stage.FOLDED)
        {
            ContravoidFields.drop(level, pos);
            level.removeBlock(pos, false);
            Block.popResource(level, pos, new ItemStack(PylonContent.CONTRAVOID_PYLON));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1, 0.7F);
            return;
        }
        ContravoidFields.file(level, pos, rise.radius());
        if (stage == PylonRise.Stage.UP && before == PylonRise.Stage.DEPLOYING)
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, 0.6F);
        if (rise.radius() > 0 && level.getGameTime() % SICKNESS_EVERY == 0)
            sicken(level);
        if (stage != before || (rise.radius() != radiusBefore && level.getGameTime() % SYNC_EVERY == 0))
        {
            setChanged();
            sync();
        }
    }

    /** Every monster in the field wastes while it stays, save those the tag says resist it. */
    private void sicken(ServerLevel level)
    {
        double radius = rise.radius();
        var middle = net.minecraft.world.phys.Vec3.atCenterOf(getBlockPos());
        for (var mob : level.getEntitiesOfClass(Mob.class, new AABB(middle, middle).inflate(radius),
                mob -> mob instanceof Enemy && mob.isAlive() && !mob.getType().builtInRegistryHolder().is(VoidHeartTags.RESISTS_VOID_SICKNESS)
                       && mob.distanceToSqr(middle) <= radius * radius))
            mob.addEffect(new MobEffectInstance(VoidHeartEffects.VOID_SICKNESS, SICKNESS_TICKS, 0, true, true));
    }

    /** Starts folding it up, or sets it deploying again while it folds. */
    public void toggleFold()
    {
        rise.toggleFold();
        setChanged();
        sync();
    }

    public PylonRise rise()
    {
        return rise;
    }

    public MachinePower power()
    {
        return power;
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        if (getLevel() instanceof ServerLevel server)
            ContravoidFields.drop(server, getBlockPos());
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        rise = new PylonRise(input.getIntOr("rise", 0), input.getIntOr("charge", 0), input.getBooleanOr("folding", false));
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putInt("rise", rise.rise());
        output.putInt("charge", rise.charge());
        output.putBoolean("folding", rise.folding());
    }
}
