package com.meraki.financas.domain.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * Fornecedor reativo da data real do aparelho.
 * Atualizado no ciclo de vida do app ([refreshIfNeeded]) para que a virada do dia
 * atualize ciclo financeiro, ritmo do mês, despesas recorrentes e widgets sem reiniciar o app.
 */
class CurrentDateProvider(
    private val clock: () -> LocalDate = { LocalDate.now() }
) {
    private val _currentDate = MutableStateFlow(clock())
    val currentDate: StateFlow<LocalDate> = _currentDate.asStateFlow()

    fun today(): LocalDate = _currentDate.value

    /**
     * Compara a data atual do relógio com o último valor emitido.
     * Retorna `true` apenas quando houve mudança de dia e o estado foi atualizado.
     */
    fun refreshIfNeeded(): Boolean {
        val now = clock()
        if (_currentDate.value != now) {
            _currentDate.value = now
            return true
        }
        return false
    }
}
