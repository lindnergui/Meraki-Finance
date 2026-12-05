package com.meraki.financas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.labelRes

@Composable
fun LanguagePickerDialog(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MerakiSurface,
        titleContentColor = MerakiTextPrimary,
        textContentColor = MerakiTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.language_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.language_dialog_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
                AppLanguage.entries.forEach { option ->
                    val isSelected = option == selectedLanguage
                    Surface(
                        onClick = { onSelectLanguage(option) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MerakiAcidLime.copy(alpha = 0.14f) else MerakiSurfaceElevated,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) MerakiAcidLime else MerakiBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(option.labelRes()),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MerakiAcidLime else MerakiTextPrimary
                                )
                                if (option != AppLanguage.SYSTEM && option.nativeName != stringResource(option.labelRes())) {
                                    Text(
                                        text = option.nativeName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MerakiTextSecondary
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = stringResource(R.string.common_selected),
                                    tint = MerakiAcidLime,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.common_close),
                    color = MerakiAcidLime
                )
            }
        }
    )
}
