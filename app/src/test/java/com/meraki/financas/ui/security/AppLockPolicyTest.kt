package com.meraki.financas.ui.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockPolicyTest {

    @Test
    fun `cold start bloqueia apenas quando ativado e dispositivo suporta autenticacao`() {
        assertTrue(AppLockPolicy.shouldLockOnColdStart(biometricLockEnabled = true, deviceSupportsAuth = true))
        assertFalse(AppLockPolicy.shouldLockOnColdStart(biometricLockEnabled = false, deviceSupportsAuth = true))
        assertFalse(AppLockPolicy.shouldLockOnColdStart(biometricLockEnabled = true, deviceSupportsAuth = false))
    }

    @Test
    fun `timeout imediato bloqueia ao voltar do background quando habilitado`() {
        assertTrue(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = true,
                isAlreadyLocked = false,
                suppressNextBackgroundLock = false,
                lastBackgroundElapsedRealtimeMs = 1_000L,
                nowElapsedRealtimeMs = 1_500L,
                lockTimeoutSeconds = 0
            )
        )
    }

    @Test
    fun `respeita janela de timeout de 60s e 300s antes de bloquear`() {
        // 59 segundos decorridos para timeout de 60s -> nao bloqueia
        assertFalse(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = true,
                isAlreadyLocked = false,
                suppressNextBackgroundLock = false,
                lastBackgroundElapsedRealtimeMs = 10_000L,
                nowElapsedRealtimeMs = 69_000L,
                lockTimeoutSeconds = 60
            )
        )

        // 60 segundos exatos para timeout de 60s -> bloqueia
        assertTrue(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = true,
                isAlreadyLocked = false,
                suppressNextBackgroundLock = false,
                lastBackgroundElapsedRealtimeMs = 10_000L,
                nowElapsedRealtimeMs = 70_000L,
                lockTimeoutSeconds = 60
            )
        )

        // 4m59s decorridos para timeout de 5 min (300s) -> nao bloqueia
        assertFalse(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = true,
                isAlreadyLocked = false,
                suppressNextBackgroundLock = false,
                lastBackgroundElapsedRealtimeMs = 0L,
                nowElapsedRealtimeMs = 299_999L,
                lockTimeoutSeconds = 300
            )
        )

        // 5 min exatos -> bloqueia
        assertTrue(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = true,
                isAlreadyLocked = false,
                suppressNextBackgroundLock = false,
                lastBackgroundElapsedRealtimeMs = 0L,
                nowElapsedRealtimeMs = 300_000L,
                lockTimeoutSeconds = 300
            )
        )
    }

    @Test
    fun `suprime bloqueio em fluxos internos e ignora quando desabilitado ou ja bloqueado`() {
        assertFalse(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = true,
                isAlreadyLocked = false,
                suppressNextBackgroundLock = true,
                lastBackgroundElapsedRealtimeMs = 0L,
                nowElapsedRealtimeMs = 500_000L,
                lockTimeoutSeconds = 0
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = true,
                isAlreadyLocked = true,
                suppressNextBackgroundLock = false,
                lastBackgroundElapsedRealtimeMs = 0L,
                nowElapsedRealtimeMs = 500_000L,
                lockTimeoutSeconds = 0
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = false,
                isAlreadyLocked = false,
                suppressNextBackgroundLock = false,
                lastBackgroundElapsedRealtimeMs = 0L,
                nowElapsedRealtimeMs = 500_000L,
                lockTimeoutSeconds = 0
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnForeground(
                biometricLockEnabled = true,
                deviceSupportsAuth = true,
                isAlreadyLocked = false,
                suppressNextBackgroundLock = false,
                lastBackgroundElapsedRealtimeMs = null,
                nowElapsedRealtimeMs = 500_000L,
                lockTimeoutSeconds = 0
            )
        )
    }
}
