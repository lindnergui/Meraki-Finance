package com.meraki.financas.ui.settings

import androidx.compose.ui.res.stringResource
import com.meraki.financas.R
import com.meraki.financas.ui.util.labelRes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.meraki.financas.domain.model.BankCategory
import com.meraki.financas.domain.model.SupportedBankApp
import com.meraki.financas.domain.model.SupportedBankCatalog
import com.meraki.financas.domain.util.TextNormalizer
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageMonitoredAppsSheet(
    monitoredPackages: Set<String>,
    customPackages: Set<String>,
    onToggleBankPackages: (packages: Set<String>, enabled: Boolean) -> Unit,
    onAddCustomPackage: (packageName: String) -> Unit,
    onRemoveCustomPackage: (packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var searchQuery by remember { mutableStateOf("") }
    var customPackageInput by remember { mutableStateOf("") }

    val normalizedQuery = remember(searchQuery) { TextNormalizer.normalize(searchQuery) }

    val filteredGroupedBanks: Map<BankCategory, List<SupportedBankApp>> = remember(normalizedQuery) {
        SupportedBankCatalog.ALL
            .filter { bank ->
                if (normalizedQuery.isEmpty()) {
                    true
                } else {
                    TextNormalizer.normalize(bank.displayName).contains(normalizedQuery) ||
                        bank.packages.any { it.contains(normalizedQuery, ignoreCase = true) }
                }
            }
            .groupBy { it.category }
    }

    val activeBanksCount = remember(monitoredPackages) {
        SupportedBankCatalog.ALL.count { bank ->
            bank.packages.any { it in monitoredPackages }
        }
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
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.settings_monitored_apps_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MerakiTextPrimary
                )
                Text(
                    text = stringResource(
                        R.string.monitored_apps_summary,
                        activeBanksCount,
                        customPackages.size
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.monitored_apps_search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MerakiTextSecondary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.transactions_clear_search),
                                tint = MerakiTextSecondary
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MerakiSurfaceElevated,
                    unfocusedContainerColor = MerakiSurfaceElevated,
                    focusedBorderColor = MerakiAcidLime,
                    unfocusedBorderColor = MerakiBorder,
                    focusedTextColor = MerakiTextPrimary,
                    unfocusedTextColor = MerakiTextPrimary,
                    cursorColor = MerakiAcidLime
                )
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BankCategory.entries.forEach { category ->
                    val banksInGroup = filteredGroupedBanks[category].orEmpty()
                    if (banksInGroup.isNotEmpty()) {
                        item(key = "header_${category.name}") {
                            Text(
                                text = stringResource(category.labelRes()),
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiAcidLime,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        items(banksInGroup, key = { "bank_${it.id}" }) { bank ->
                            val enabled = bank.packages.any { it in monitoredPackages }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MerakiSurfaceElevated,
                                border = BorderStroke(1.dp, MerakiBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bank.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MerakiTextPrimary
                                        )
                                        Text(
                                            text = bank.packages.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MerakiTextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { checked ->
                                            onToggleBankPackages(bank.packages, checked)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MerakiOnAcidLime,
                                            checkedTrackColor = MerakiAcidLime,
                                            uncheckedThumbColor = MerakiTextSecondary,
                                            uncheckedTrackColor = MerakiSurface,
                                            uncheckedBorderColor = MerakiBorder
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                if (customPackages.isNotEmpty()) {
                    item(key = "header_custom") {
                        Text(
                            text = stringResource(R.string.monitored_apps_custom_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = MerakiAcidLime,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(customPackages.sorted(), key = { "custom_$it" }) { pkg ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MerakiSurfaceElevated,
                            border = BorderStroke(1.dp, MerakiBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pkg,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.monitored_apps_custom_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MerakiTextSecondary
                                    )
                                }
                                IconButton(onClick = { onRemoveCustomPackage(pkg) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.monitored_apps_remove_package_desc),
                                        tint = MerakiTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MerakiBorder)

            Text(
                text = stringResource(R.string.monitored_apps_add_custom_label),
                style = MaterialTheme.typography.labelMedium,
                color = MerakiTextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customPackageInput,
                    onValueChange = { customPackageInput = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.monitored_apps_custom_placeholder)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (SupportedBankCatalog.isValidPackageName(customPackageInput)) {
                                onAddCustomPackage(customPackageInput.trim())
                                customPackageInput = ""
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MerakiSurfaceElevated,
                        unfocusedContainerColor = MerakiSurfaceElevated,
                        focusedBorderColor = MerakiAcidLime,
                        unfocusedBorderColor = MerakiBorder,
                        focusedTextColor = MerakiTextPrimary,
                        unfocusedTextColor = MerakiTextPrimary,
                        cursorColor = MerakiAcidLime
                    )
                )
                Surface(
                    onClick = {
                        onAddCustomPackage(customPackageInput.trim())
                        if (SupportedBankCatalog.isValidPackageName(customPackageInput)) {
                            customPackageInput = ""
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    },
                    enabled = customPackageInput.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    color = MerakiAcidLime,
                    modifier = Modifier.height(52.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.monitored_apps_add_package_desc),
                            tint = MerakiOnAcidLime
                        )
                    }
                }
            }

            MerakiPillButton(
                text = stringResource(R.string.common_done),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
