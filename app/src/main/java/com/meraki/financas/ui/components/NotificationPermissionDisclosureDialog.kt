package com.meraki.financas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

@Composable
fun NotificationPermissionDisclosureDialog(
    onConfirmContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MerakiSurface,
        titleContentColor = MerakiTextPrimary,
        textContentColor = MerakiTextSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MerakiAcidLime,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.disclosure_notification_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.disclosure_notification_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextPrimary
                )

                DisclosureBulletItem(
                    icon = Icons.Rounded.Lock,
                    title = stringResource(R.string.disclosure_bullet_offline_title),
                    body = stringResource(R.string.disclosure_bullet_offline_body)
                )
                DisclosureBulletItem(
                    icon = Icons.Rounded.FilterAlt,
                    title = stringResource(R.string.disclosure_bullet_whitelist_title),
                    body = stringResource(R.string.disclosure_bullet_whitelist_body)
                )
                DisclosureBulletItem(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.disclosure_bullet_control_title),
                    body = stringResource(R.string.disclosure_bullet_control_body)
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, MerakiBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MerakiAcidLime,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.disclosure_sideload_tip_title),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MerakiTextPrimary
                            )
                            Text(
                                text = stringResource(R.string.disclosure_sideload_tip_body),
                                style = MaterialTheme.typography.labelSmall,
                                color = MerakiTextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            MerakiPillButton(
                text = stringResource(R.string.disclosure_notification_cta),
                onClick = onConfirmContinue,
                modifier = Modifier.fillMaxWidth()
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.disclosure_notification_later),
                    color = MerakiTextSecondary
                )
            }
        }
    )
}

@Composable
private fun DisclosureBulletItem(
    icon: ImageVector,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MerakiAcidLime,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MerakiTextPrimary
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.labelSmall,
                color = MerakiTextSecondary
            )
        }
    }
}
