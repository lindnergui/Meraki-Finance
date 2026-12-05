package com.meraki.financas.ui.settings

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.meraki.financas.R
import com.meraki.financas.ui.util.AppLanguageManager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.util.GreetingFormatter
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.UserAvatarBadge
import com.meraki.financas.ui.components.horizontalFadingEdge
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

private data class AvatarBadgeOption(
    val key: String,
    val label: String
)

private val AVATAR_BADGE_OPTIONS = listOf(
    AvatarBadgeOption(BudgetPreferences.AVATAR_BADGE_INITIALS, "Iniciais"),
    AvatarBadgeOption(BudgetPreferences.AVATAR_BADGE_MONOGRAM, "Monograma"),
    AvatarBadgeOption(BudgetPreferences.AVATAR_BADGE_LEAF, "Folha"),
    AvatarBadgeOption(BudgetPreferences.AVATAR_BADGE_BOLT, "Raio"),
    AvatarBadgeOption(BudgetPreferences.AVATAR_BADGE_STAR, "Estrela")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileSheet(
    initialUserName: String,
    initialAvatarBadge: String,
    onSave: (userName: String, avatarBadge: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var userName by remember(initialUserName) {
        mutableStateOf(initialUserName.take(BudgetPreferences.MAX_USER_NAME_LENGTH))
    }
    var selectedBadge by remember(initialAvatarBadge) {
        mutableStateOf(initialAvatarBadge)
    }
    val badgeListState = rememberLazyListState()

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.edit_profile_title),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val activeLocale = AppLanguageManager.resolveActiveLocale(LocalContext.current)
                UserAvatarBadge(
                    userName = userName,
                    badgeKey = selectedBadge,
                    size = 64.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = GreetingFormatter.formatGreeting(19, userName, locale = activeLocale),
                    style = MaterialTheme.typography.titleSmall,
                    color = MerakiTextPrimary
                )
                Text(
                    text = stringResource(R.string.edit_profile_device_only),
                    style = MaterialTheme.typography.labelSmall,
                    color = MerakiTextSecondary
                )
            }

            OutlinedTextField(
                value = userName,
                onValueChange = { value ->
                    userName = value.take(BudgetPreferences.MAX_USER_NAME_LENGTH)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.onboarding_name_label)) },
                placeholder = { Text(stringResource(R.string.onboarding_name_placeholder)) },
                supportingText = { Text(stringResource(R.string.edit_profile_name_supporting)) },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done,
                    capitalization = KeyboardCapitalization.Words
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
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
                    focusedLabelColor = MerakiAcidLime,
                    unfocusedLabelColor = MerakiTextSecondary,
                    focusedSupportingTextColor = MerakiTextSecondary,
                    unfocusedSupportingTextColor = MerakiTextSecondary,
                    cursorColor = MerakiAcidLime
                )
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.edit_profile_avatar_style),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
                LazyRow(
                    state = badgeListState,
                    modifier = Modifier.horizontalFadingEdge(badgeListState),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AVATAR_BADGE_OPTIONS, key = { it.key }) { option ->
                        val isSelected = selectedBadge == option.key
                        Surface(
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                selectedBadge = option.key
                            },
                            shape = CircleShape,
                            color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                            border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when (option.key) {
                                    BudgetPreferences.AVATAR_BADGE_LEAF -> Icon(
                                        imageVector = Icons.Rounded.Eco,
                                        contentDescription = null,
                                        tint = if (isSelected) MerakiOnAcidLime else MerakiAcidLime,
                                        modifier = Modifier.size(16.dp)
                                    )

                                    BudgetPreferences.AVATAR_BADGE_BOLT -> Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = if (isSelected) MerakiOnAcidLime else MerakiAcidLime,
                                        modifier = Modifier.size(16.dp)
                                    )

                                    BudgetPreferences.AVATAR_BADGE_STAR -> Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (isSelected) MerakiOnAcidLime else MerakiAcidLime,
                                        modifier = Modifier.size(16.dp)
                                    )

                                    else -> {}
                                }
                                val badgeLabelRes = when (option.key) {
                                    BudgetPreferences.AVATAR_BADGE_MONOGRAM -> R.string.avatar_badge_monogram
                                    BudgetPreferences.AVATAR_BADGE_LEAF -> R.string.avatar_badge_leaf
                                    BudgetPreferences.AVATAR_BADGE_BOLT -> R.string.avatar_badge_bolt
                                    BudgetPreferences.AVATAR_BADGE_STAR -> R.string.avatar_badge_star
                                    else -> R.string.avatar_badge_initials
                                }
                                Text(
                                    text = stringResource(badgeLabelRes),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            MerakiPillButton(
                text = stringResource(R.string.edit_profile_save_cta),
                onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    onSave(userName, selectedBadge)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
