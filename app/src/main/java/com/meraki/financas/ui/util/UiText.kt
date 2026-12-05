package com.meraki.financas.ui.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Representa um texto de UI desacoplado de Context, seguro para ViewModels e testes JVM.
 * Suporta aninhamento de outros [UiText] como argumentos de formatação.
 */
sealed interface UiText {
    data class DynamicString(val value: String) : UiText

    data class StringResource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiText {
        constructor(@StringRes resId: Int, vararg formatArgs: Any) : this(
            resId = resId,
            args = formatArgs.toList(),
        )
    }

    fun asString(context: Context): String =
        when (this) {
            is DynamicString -> value
            is StringResource ->
                if (args.isEmpty()) {
                    context.getString(resId)
                } else {
                    val resolved = args.map { arg ->
                        when (arg) {
                            is UiText -> arg.asString(context)
                            else -> arg
                        }
                    }.toTypedArray()
                    context.getString(resId, *resolved)
                }
        }

    @Composable
    fun asString(): String = asString(LocalContext.current)
}
