package com.meraki.financas.ui.pending

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.onboarding.OnboardingUiState
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulateNotificationDialog(
    onSimulate: (packageName: String, title: String, text: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var selectedPackage by remember { mutableStateOf("com.nu.production") }
    var customTitle by remember { mutableStateOf(context.getString(R.string.simulator_default_title)) }
    var customText by remember {
        mutableStateOf(context.getString(R.string.simulator_default_body))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MerakiSurface,
        contentColor = MerakiTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.simulator_title),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )
            Text(
                text = stringResource(R.string.simulator_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MerakiTextSecondary
            )

            PendingUiState.SIMULATION_PRESETS.forEach { preset ->
                MerakiCard(
                    onClick = { onSimulate(preset.packageName, preset.title, preset.text) },
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(preset.labelRes),
                            style = MaterialTheme.typography.titleSmall,
                            color = MerakiTextPrimary
                        )
                        Surface(
                            shape = CircleShape,
                            color = MerakiAcidLime.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = preset.bankLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MerakiAcidLime,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = preset.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary,
                        maxLines = 2
                    )
                }
            }

            HorizontalDivider(color = MerakiBorder, modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = stringResource(R.string.simulator_custom_section_title),
                style = MaterialTheme.typography.titleSmall,
                color = MerakiTextPrimary
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(OnboardingUiState.BANK_OPTIONS, key = { it.id }) { option ->
                    val isSelected = selectedPackage in option.packages
                    Surface(
                        onClick = { selectedPackage = option.primaryPackage },
                        shape = CircleShape,
                        color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                        border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                    ) {
                        Text(
                            text = option.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = customTitle,
                onValueChange = { customTitle = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.simulator_custom_title_label)) },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MerakiSurfaceElevated,
                    unfocusedContainerColor = MerakiSurfaceElevated,
                    focusedBorderColor = MerakiAcidLime,
                    unfocusedBorderColor = MerakiBorder,
                    focusedTextColor = MerakiTextPrimary,
                    unfocusedTextColor = MerakiTextPrimary,
                    focusedLabelColor = MerakiAcidLime,
                    unfocusedLabelColor = MerakiTextSecondary,
                    cursorColor = MerakiAcidLime
                )
            )

            OutlinedTextField(
                value = customText,
                onValueChange = { customText = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 3,
                label = { Text(stringResource(R.string.simulator_custom_body_label)) },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MerakiSurfaceElevated,
                    unfocusedContainerColor = MerakiSurfaceElevated,
                    focusedBorderColor = MerakiAcidLime,
                    unfocusedBorderColor = MerakiBorder,
                    focusedTextColor = MerakiTextPrimary,
                    unfocusedTextColor = MerakiTextPrimary,
                    focusedLabelColor = MerakiAcidLime,
                    unfocusedLabelColor = MerakiTextSecondary,
                    cursorColor = MerakiAcidLime
                )
            )

            MerakiPillButton(
                text = stringResource(R.string.simulator_custom_submit),
                enabled = customText.isNotBlank(),
                onClick = { onSimulate(selectedPackage, customTitle, customText) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
