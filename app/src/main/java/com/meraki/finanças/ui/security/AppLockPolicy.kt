package com.meraki.financas.ui.security

/**
 * Regras puras para decidir quando bloquear o aplicativo por biometria/PIN.
 */
object AppLockPolicy {

    fun shouldLockOnColdStart(
        biometricLockEnabled: Boolean,
        deviceSupportsAuth: Boolean
    ): Boolean = biometricLockEnabled && deviceSupportsAuth

    fun shouldLockOnForeground(
        biometricLockEnabled: Boolean,
        deviceSupportsAuth: Boolean,
        isAlreadyLocked: Boolean,
        suppressNextBackgroundLock: Boolean,
        lastBackgroundElapsedRealtimeMs: Long?,
        nowElapsedRealtimeMs: Long,
        lockTimeoutSeconds: Int
    ): Boolean {
        if (!biometricLockEnabled || !deviceSupportsAuth) return false
        if (isAlreadyLocked || suppressNextBackgroundLock) return false
        val backgroundedAt = lastBackgroundElapsedRealtimeMs ?: return false
        if (lockTimeoutSeconds <= 0) return true
        val elapsedMs = (nowElapsedRealtimeMs - backgroundedAt).coerceAtLeast(0L)
        return elapsedMs >= lockTimeoutSeconds * 1000L
    }
}
