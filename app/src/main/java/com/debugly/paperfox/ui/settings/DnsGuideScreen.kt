@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.ui.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.debugly.paperfox.R
import com.debugly.paperfox.ui.SettingsViewModel
import com.debugly.paperfox.ui.components.AppSnackbarHost
import com.debugly.paperfox.ui.components.ExpressiveButton
import com.debugly.paperfox.ui.components.ExpressiveIconButton
import com.debugly.paperfox.ui.components.ExpressiveLargeTopAppBar
import com.debugly.paperfox.ui.components.ExpressiveTextButton
import com.debugly.paperfox.ui.components.ExpressiveTonalButton
import com.debugly.paperfox.ui.components.IconBadge
import com.debugly.paperfox.ui.components.InfoCard
import com.debugly.paperfox.ui.components.MonogramBadge
import com.debugly.paperfox.ui.components.RotatingCookie
import com.debugly.paperfox.ui.components.SectionHeader
import com.debugly.paperfox.ui.components.SegmentedGroup
import com.debugly.paperfox.ui.navigation.ListEndPadding
import com.debugly.paperfox.ui.theme.BadgeColors
import kotlinx.coroutines.launch

/**
 * Verified Private DNS (DoT) presets (PRD §2, checked 16 Oct 2026). Hostnames only; Android's
 * Private DNS field must not contain a scheme. Mullvad is excluded (service closing 2 Nov 2026).
 */
enum class DnsPreset(
    val id: String,
    @param:StringRes val title: Int,
    @param:StringRes val description: Int,
    @param:StringRes val pros: Int,
    @param:StringRes val cons: Int,
    val hostname: String?,
    val docsUrl: String,
    val icon: ImageVector,
    val badge: Pair<Color, Color>,
    val recommended: Boolean = false,
) {
    AdGuardDefault(
        "adguard_default", R.string.dns_adguard_title, R.string.dns_adguard_desc, R.string.dns_adguard_pros, R.string.dns_adguard_cons,
        "dns.adguard-dns.com", "https://adguard-dns.io/en/public-dns.html", Icons.Rounded.Shield, BadgeColors.Mint, recommended = true,
    ),
    AdGuardFamily(
        "adguard_family", R.string.dns_adguard_family_title, R.string.dns_adguard_family_desc, R.string.dns_adguard_family_pros, R.string.dns_adguard_family_cons,
        "family.adguard-dns.com", "https://adguard-dns.io/en/public-dns.html", Icons.Rounded.FamilyRestroom, BadgeColors.Apricot,
    ),
    ControlD(
        "controld_p2", R.string.dns_controld_title, R.string.dns_controld_desc, R.string.dns_controld_pros, R.string.dns_controld_cons,
        "p2.freedns.controld.com", "https://docs.controld.com/docs/free-dns", Icons.Rounded.Dns, BadgeColors.Sky,
    ),
    NextDns(
        "nextdns", R.string.dns_nextdns_title, R.string.dns_nextdns_desc, R.string.dns_nextdns_pros, R.string.dns_nextdns_cons,
        null, "https://help.nextdns.io/t/q6h5zaw/nextdns-on-android-phone", Icons.Rounded.Tune, BadgeColors.Lavender,
    );

    companion object {
        /** NextDNS configuration IDs are 6 lowercase hex characters. */
        private val nextDnsId = Regex("^[0-9a-f]{6}$")

        fun nextDnsHostname(configId: String): String? =
            configId.trim().lowercase().takeIf { nextDnsId.matches(it) }?.let { "$it.dns.nextdns.io" }
    }
}

@Composable
fun DnsGuideScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val supportsPrivateDns = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
    var nextDnsId by rememberSaveable { mutableStateOf("") }
    val acknowledged = DnsPreset.entries.firstOrNull { it.id == state.prefs.dnsAcknowledgedPreset }
    val copiedMessage = stringResource(R.string.dns_copied)

    fun copy(hostname: String) {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("DNS hostname", hostname))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ExpressiveLargeTopAppBar(stringResource(R.string.dns_guide_title), scrollBehavior, onBack = onBack) },
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 700.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = ListEndPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item {
                    RotatingCookie(icon = Icons.Rounded.Dns, size = 140.dp, modifier = Modifier.padding(vertical = 24.dp))
                }
                item {
                    InfoCard(
                        icon = Icons.Rounded.WarningAmber,
                        title = stringResource(R.string.dns_scope_title),
                        body = stringResource(R.string.dns_scope_body),
                        iconBadge = BadgeColors.Coral,
                    )
                }
                if (!supportsPrivateDns) {
                    item {
                        InfoCard(
                            icon = Icons.Rounded.PhonelinkSetup,
                            title = stringResource(R.string.dns_unsupported_title),
                            body = stringResource(R.string.dns_unsupported_body),
                            iconBadge = BadgeColors.Silver,
                        )
                    }
                }
                if (acknowledged != null) {
                    item {
                        InfoCard(
                            icon = Icons.Rounded.CheckCircle,
                            title = stringResource(R.string.dns_ack_status_title, stringResource(acknowledged.title)),
                            body = stringResource(R.string.dns_ack_status_body),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconBadge = MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary,
                        ) {
                            ExpressiveTextButton(onClick = { viewModel.setDnsAcknowledged("") }, text = stringResource(R.string.dns_ack_clear))
                        }
                    }
                }
                item {
                    SectionHeader(
                        stringResource(R.string.dns_choose_provider),
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    )
                }
                items(DnsPreset.entries, key = { it.id }) { preset ->
                    val hostname = preset.hostname ?: DnsPreset.nextDnsHostname(nextDnsId)
                    DnsPresetCard(
                        preset = preset,
                        hostname = hostname,
                        enabled = supportsPrivateDns,
                        nextDnsId = nextDnsId,
                        onNextDnsIdChange = { nextDnsId = it.take(6) },
                        onCopy = { hostname?.let(::copy) },
                        onOpenDocs = { openUrl(context, preset.docsUrl) },
                        onAcknowledge = { viewModel.setDnsAcknowledged(preset.id) },
                        isAcknowledged = acknowledged == preset,
                    )
                }
                item {
                    SectionHeader(
                        stringResource(R.string.dns_steps_title),
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    )
                    SegmentedGroup {
                        val steps = listOf(R.string.dns_step_1, R.string.dns_step_2, R.string.dns_step_3, R.string.dns_step_4)
                        steps.forEachIndexed { index, step ->
                            StepRow(number = index + 1, text = stringResource(step), index = index, count = steps.size)
                        }
                    }
                }
                if (supportsPrivateDns) {
                    item {
                        ExpressiveButton(
                            onClick = { openNetworkSettings(context) },
                            text = stringResource(R.string.dns_open_settings),
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DnsPresetCard(
    preset: DnsPreset,
    hostname: String?,
    enabled: Boolean,
    nextDnsId: String,
    onNextDnsIdChange: (String) -> Unit,
    onCopy: () -> Unit,
    onOpenDocs: () -> Unit,
    onAcknowledge: () -> Unit,
    isAcknowledged: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(preset.icon, preset.badge.first, preset.badge.second)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(preset.title), style = MaterialTheme.typography.titleMedium)
                    if (preset.recommended) {
                        Text(
                            stringResource(R.string.dns_recommended),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(preset.description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text("+ " + stringResource(preset.pros), style = MaterialTheme.typography.bodyMedium)
            Text("− " + stringResource(preset.cons), style = MaterialTheme.typography.bodyMedium)

            if (preset == DnsPreset.NextDns) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = nextDnsId,
                    onValueChange = onNextDnsIdChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.dns_nextdns_id_label)) },
                    supportingText = { Text(stringResource(R.string.dns_nextdns_id_help)) },
                    isError = nextDnsId.isNotEmpty() && hostname == null,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp))
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    hostname ?: stringResource(R.string.dns_nextdns_placeholder),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = if (hostname != null) FontWeight.Bold else FontWeight.Normal,
                    color = if (hostname != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                ExpressiveIconButton(
                    onClick = onCopy,
                    icon = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.dns_copy_hostname),
                    enabled = hostname != null,
                    containerColor = Color.Transparent,
                    size = 44.dp,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ExpressiveTextButton(onClick = onOpenDocs, text = stringResource(R.string.dns_provider_docs))
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(visible = enabled && hostname != null && !isAcknowledged) {
                    ExpressiveTonalButton(onClick = onAcknowledge, text = stringResource(R.string.dns_ack_button))
                }
            }
        }
    }
}

@Composable
private fun StepRow(number: Int, text: String, index: Int, count: Int) {
    val top = if (index == 0) 20.dp else 4.dp
    val bottom = if (index == count - 1) 20.dp else 4.dp
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonogramBadge(
            text = number.toString(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            size = 40.dp,
        )
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

/** There's no public intent for the Private DNS page; open Network & internet (or Settings). */
private fun openNetworkSettings(context: Context) {
    val candidates = listOf(Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS)
    for (action in candidates) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
}

internal fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: ActivityNotFoundException) {
    }
}
