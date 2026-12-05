package com.meraki.financas.ui.security

/**
 * Gerencia o estado de bloqueio do aplicativo em memória (cold start e retorno do background).
 */
class AppLockManager {

    private val _isLocked = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isLocked: kotlinx.coroutines.flow.StateFlow<Boolean> = _isLocked

    private var hasInitializedColdStart = false
    private var lastBackgroundElapsedRealtimeMs: Long? = null
    private var suppressNextBackgroundLock = false

    fun initializeColdStart(
        biometricLockEnabled: Boolean,
        deviceSupportsAuth: Boolean
    ) {
        if (hasInitializedColdStart) return
        hasInitializedColdStart = true
        _isLocked.value = AppLockPolicy.shouldLockOnColdStart(
            biometricLockEnabled = biometricLockEnabled,
            deviceSupportsAuth = deviceSupportsAuth
        )
    }

    fun onAppBackgrounded(nowElapsedRealtimeMs: Long) {
        if (!_isLocked.value) {
            lastBackgroundElapsedRealtimeMs = nowElapsedRealtimeMs
        }
    }

    fun onAppForegrounded(
        biometricLockEnabled: Boolean,
        deviceSupportsAuth: Boolean,
        nowElapsedRealtimeMs: Long,
        lockTimeoutSeconds: Int
    ) {
        val shouldLock = AppLockPolicy.shouldLockOnForeground(
            biometricLockEnabled = biometricLockEnabled,
            deviceSupportsAuth = deviceSupportsAuth,
            isAlreadyLocked = _isLocked.value,
            suppressNextBackgroundLock = suppressNextBackgroundLock,
            lastBackgroundElapsedRealtimeMs = lastBackgroundElapsedRealtimeMs,
            nowElapsedRealtimeMs = nowElapsedRealtimeMs,
            lockTimeoutSeconds = lockTimeoutSeconds
        )
        suppressNextBackgroundLock = false
        lastBackgroundElapsedRealtimeMs = null
        if (shouldLock) {
            _isLocked.value = true
        }
    }

    fun suppressNextBackgroundLock() {
        suppressNextBackgroundLock = true
    }

    fun clearBackgroundLockSuppression() {
        suppressNextBackgroundLock = false
    }

    fun unlock() {
        _isLocked.value = false
        lastBackgroundElapsedRealtimeMs = null
        suppressNextBackgroundLock = false
    }

    fun onBiometricLockDisabled() {
        _isLocked.value = false
        lastBackgroundElapsedRealtimeMs = null
        suppressNextBackgroundLock = false
    }
}
