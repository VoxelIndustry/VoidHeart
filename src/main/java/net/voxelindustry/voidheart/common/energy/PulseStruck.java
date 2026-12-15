package net.voxelindustry.voidheart.common.energy;

/**
 * A machine whose work in progress a failed reactor's pulse undoes. It keeps its inputs and starts its current work over once it has power again.
 */
public interface PulseStruck
{
    void struckByPulse();
}
