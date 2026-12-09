package com.safarparmar.app.ui.ekagra.focusshield

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.TvOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safarparmar.app.R
import com.safarparmar.app.feature.youtubestudyv2.YoutubeStudyV2AccessibilityService
import com.safarparmar.app.feature.youtubestudyv2.YoutubeStudyV2HealthMonitor

@Composable
internal fun KavachContentSettings(viewModel: FocusShieldViewModel) {
    val rules by viewModel.contentRules.collectAsStateWithLifecycle()
    val connected by YoutubeStudyV2AccessibilityService.connection.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var disclosure by rememberSaveable { mutableStateOf<KavachContentFeature?>(null) }
    var editDomains by rememberSaveable { mutableStateOf(false) }

    fun setRule(feature: KavachContentFeature, enabled: Boolean) {
        if (enabled && !rules.consented(feature)) {
            disclosure = feature
        } else {
            viewModel.setContentRule(feature, enabled)
            if (enabled && !YoutubeStudyV2HealthMonitor.isAccessibilityEnabled(context)) {
                FocusShieldPermissionHelper.openAccessibilitySettings(context)
            }
        }
    }

    FocusProtectionSwitchCard(
        title = stringResource(R.string.kavach_block_reels),
        checked = rules.reelsEnabled,
        icon = Icons.Default.TvOff,
        onToggle = { setRule(KavachContentFeature.INSTAGRAM_REELS, it) },
    )
    Column {
        FocusProtectionSwitchCard(
            title = stringResource(R.string.kavach_block_websites),
            checked = rules.websitesEnabled,
            icon = Icons.Default.Language,
            onToggle = { setRule(KavachContentFeature.WEBSITES, it) },
        )
        TextButton(onClick = { editDomains = true }) {
            Text(stringResource(R.string.kavach_manage_domains))
        }
        if (rules.reelsEnabled || rules.websitesEnabled) {
            if (!connected) {
                TextButton(onClick = { FocusShieldPermissionHelper.openAccessibilitySettings(context) }) {
                    Text(stringResource(R.string.kavach_content_needs_accessibility))
                }
            } else if (rules.websitesEnabled && rules.domains.isEmpty()) {
                Text(stringResource(R.string.kavach_no_domains), style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    disclosure?.let { feature ->
        AlertDialog(
            onDismissRequest = { disclosure = null },
            title = { Text(stringResource(R.string.kavach_content_needs_accessibility)) },
            text = {
                Text(stringResource(if (feature == KavachContentFeature.INSTAGRAM_REELS)
                    R.string.kavach_reels_disclosure else R.string.kavach_websites_disclosure))
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setContentRule(feature, enabled = true, acceptDisclosure = true)
                    disclosure = null
                    if (!YoutubeStudyV2HealthMonitor.isAccessibilityEnabled(context)) {
                        FocusShieldPermissionHelper.openAccessibilitySettings(context)
                    }
                }) { Text(stringResource(R.string.kavach_content_agree)) }
            },
            dismissButton = {
                TextButton(onClick = { disclosure = null }) { Text(stringResource(R.string.kavach_content_cancel)) }
            },
        )
    }

    if (editDomains) {
        KavachDomainEditor(rules.domains, viewModel::addAllowedDomain, viewModel::removeAllowedDomain) {
            editDomains = false
        }
    }
}

@Composable
private fun KavachDomainEditor(
    domains: Set<String>,
    add: (String) -> Unit,
    remove: (String) -> Unit,
    dismiss: () -> Unit,
) {
    var domain by rememberSaveable { mutableStateOf("") }
    val canonical = KavachWebsiteHost.parse(domain)
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.kavach_manage_domains)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text(stringResource(R.string.kavach_domain_label)) },
                    singleLine = true,
                    isError = domain.isNotBlank() && canonical == null,
                )
                TextButton(enabled = canonical != null && canonical !in domains, onClick = {
                    canonical?.let(add)
                    domain = ""
                }) { Text(stringResource(R.string.kavach_add_domain)) }
                Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                    domains.sorted().forEach { host ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(host, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { remove(host) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.kavach_remove_domain, host))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = dismiss) { Text(stringResource(R.string.kavach_content_done)) }
        },
    )
}
