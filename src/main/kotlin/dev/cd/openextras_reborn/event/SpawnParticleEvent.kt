package dev.cd.openextras_reborn.event

import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleType

/**
 * A particle is about to be spawned. 1.8.9 identified particles by a numeric id; 26.3 uses
 * [ParticleOptions], so handlers compare [type] against `ParticleTypes` instead.
 *
 * Ported from OpenExtras event.SpawnParticleEvent.
 */
@Cancelable
class SpawnParticleEvent(
    @JvmField val options: ParticleOptions,
    @JvmField val x: Double,
    @JvmField val y: Double,
    @JvmField val z: Double,
    @JvmField val dx: Double,
    @JvmField val dy: Double,
    @JvmField val dz: Double,
) : Event() {
    val type: ParticleType<*> get() = options.type

    override fun toString() = "SpawnParticleEvent{type=$type, x=$x, y=$y, z=$z, dx=$dx, dy=$dy, dz=$dz}"
}
