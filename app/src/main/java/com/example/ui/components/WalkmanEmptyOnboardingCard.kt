package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.WalkmanIcons
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

/**
 * First-run / empty library onboarding card inside Audio Vault giving users one-tap access
 * to storage permission, full folder scanning, or importing individual lossless files.
 */
@Composable
fun WalkmanEmptyOnboardingCard(
    hasStoragePermission: Boolean,
    onRequestPermissionOrRescan: () -> Unit,
    onScanFolder: () -> Unit,
    onImportFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    CyberPanel(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .testTag("vault_onboarding_card"),
        borderColor = NeonCyan.copy(alpha = 0.72f),
        backgroundColor = PanelElevated,
        cutSize = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = WalkmanIcons.LibraryMusic,
                contentDescription = null,
                tint = CyberYellow,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(
                    if (hasStoragePermission) R.string.vault_empty_title else R.string.vault_onboarding_perm_title
                ),
                style = MaterialTheme.typography.titleMedium,
                color = CyberYellow,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    if (hasStoragePermission) R.string.vault_empty_hint else R.string.vault_onboarding_perm_body
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MutedSteel,
                textAlign = TextAlign.Center
            )
            CyberTacticalButton(
                onClick = onRequestPermissionOrRescan,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                containerColor = CyberYellow,
                borderColor = BoneWhite,
                testTag = "vault_onboarding_primary_button"
            ) {
                Text(
                    text = stringResource(
                        if (hasStoragePermission) R.string.vault_action_rescan else R.string.vault_action_grant
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = VoidBlack
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CyberTacticalButton(
                    onClick = onScanFolder,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    containerColor = PanelElevated,
                    borderColor = NeonCyan.copy(alpha = 0.7f),
                    testTag = "vault_onboarding_folder_button"
                ) {
                    Text(
                        text = stringResource(R.string.vault_action_scan_folder),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
                CyberTacticalButton(
                    onClick = onImportFiles,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    containerColor = PanelElevated,
                    borderColor = SteelBorder,
                    testTag = "vault_onboarding_import_button"
                ) {
                    Text(
                        text = stringResource(R.string.vault_action_import_files),
                        style = MaterialTheme.typography.labelSmall,
                        color = BoneWhite
                    )
                }
            }
        }
    }
}
