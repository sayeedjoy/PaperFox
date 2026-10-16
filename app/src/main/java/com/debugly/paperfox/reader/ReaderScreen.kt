@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.reader

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.debugly.paperfox.R
import com.debugly.paperfox.ui.components.AppSnackbarHost
import com.debugly.paperfox.ui.components.ConfirmDialog
import com.debugly.paperfox.ui.components.ExpressiveButton
import com.debugly.paperfox.ui.components.ExpressiveIconButton
import com.debugly.paperfox.ui.components.ExpressiveTextButton
import com.debugly.paperfox.ui.components.ExpressiveTonalButton
import com.debugly.paperfox.ui.components.IconBadge
import com.debugly.paperfox.ui.components.InfoCard
import com.debugly.paperfox.ui.components.MasterSwitchCard
import com.debugly.paperfox.ui.components.OptionDialog
import com.debugly.paperfox.ui.components.OverflowMenuPill
import com.debugly.paperfox.readmode.ReadModeState
import com.debugly.paperfox.readmode.ReadModeView
import androidx.compose.material.icons.rounded.FormatSize
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onClose: () -> Unit,
    onOpenDnsGuide: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val readMode by viewModel.readMode.collectAsStateWithLifecycle()
    val readModeOn = readMode != ReadModeState.Off
    var showTextSize by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showProtection by rememberSaveable { mutableStateOf(false) }
    var confirmClearSite by rememberSaveable { mutableStateOf(false) }
    val browserMissing = stringResource(R.string.reader_no_app)
    val openInBrowserLabel = stringResource(R.string.reader_open_in_browser)
    val downloadMessage = stringResource(R.string.reader_download_prompt)

    // The WebView lives exactly as long as this screen (and its generation, after renderer crashes).
    val webView = remember(state.page.webViewGeneration) {
        WebView(context).apply {
            applyReaderDefaults(state.textZoom)
            webViewClient = ReaderWebViewClient(viewModel.contentFilter, viewModel)
            webChromeClient = ReaderChromeClient(viewModel)
            setDownloadListener { url, _, _, _, _ ->
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = downloadMessage,
                        actionLabel = openInBrowserLabel,
                        withDismissAction = true,
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        if (!openExternally(context, url)) snackbarHostState.showSnackbar(browserMissing)
                    }
                }
            }
            viewModel.startUrl?.let { if (state.page.error == null) loadUrl(it) }
        }
    }
    DisposableEffect(webView) {
        viewModel.externalLinkHandler = { url ->
            if (!openExternally(context, url)) viewModel.sendMessage(R.string.reader_no_app)
        }
        onDispose {
            viewModel.externalLinkHandler = null
            webView.stopLoading()
            webView.webChromeClient = null
            webView.destroy()
        }
    }

    // Settings that follow state.
    LaunchedEffect(webView, state.textZoom) { webView.settings.textZoom = state.textZoom }
    // Turning this off makes WebView fetch the current page's images, so no reload is needed.
    LaunchedEffect(webView, state.blockImages) { webView.settings.blockNetworkImage = state.blockImages }
    LaunchedEffect(webView, state.filteringForSite) {
        // With protection on, third-party cookies are refused too; an exception restores them.
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !state.filteringForSite)
    }
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                ReaderEvent.Reload -> webView.reload()
                is ReaderEvent.Message -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(context.getString(event.text))
                }
            }
        }
    }

    BackHandler(enabled = state.page.canGoBack && state.page.error == null) { webView.goBack() }
    // Declared later, so it wins: Back leaves Read mode before navigating the page.
    BackHandler(enabled = readModeOn) { viewModel.exitReadMode() }

    val actions = ReaderActions(
        onClose = onClose,
        onBack = { webView.goBack() },
        onForward = { webView.goForward() },
        onReloadOrStop = { if (state.page.isLoading) webView.stopLoading() else webView.reload() },
        onBookmark = viewModel::toggleBookmark,
        onShare = { share(context, state.page.url, state.page.title) },
        onOpenInBrowser = {
            if (!openExternally(context, state.page.url)) viewModel.sendMessage(R.string.reader_no_app)
        },
        onCopyLink = {
            copyToClipboard(context, state.page.url)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) viewModel.sendMessage(R.string.reader_link_copied)
        },
        onClearSiteData = { confirmClearSite = true },
        onShowProtection = { showProtection = true },
        onReadMode = {
            if (readModeOn) {
                viewModel.exitReadMode()
            } else {
                // Runs on the page already loaded here, so it works on any site and any page.
                viewModel.enterReadMode { script, onResult -> webView.evaluateJavascript(script, onResult) }
            }
        },
        onToggleSiteFiltering = { viewModel.setFilteringForSite(!state.filteringForSite) },
        onTextSize = { showTextSize = true },
        onToggleImages = viewModel::toggleImages,
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { ReaderTopBar(state, readModeOn, actions) },
        bottomBar = { ReaderToolbar(state, actions) },
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
            // The page stays loaded underneath, so leaving Read mode is instant.
            AnimatedVisibility(visible = readModeOn, enter = fadeIn(), exit = fadeOut()) {
                ReadModeView(
                    state = readMode,
                    textZoom = state.textZoom,
                    showImages = !state.blockImages,
                    onRetry = { viewModel.enterReadMode { script, onResult -> webView.evaluateJavascript(script, onResult) } },
                    onExit = viewModel::exitReadMode,
                )
            }
            Crossfade(targetState = state.page.error, label = "readerError") { error ->
                if (error != null) {
                    ReaderErrorPane(
                        error = error,
                        canTryWithoutFiltering = state.filteringForSite && error != ReaderError.InvalidLink,
                        onRetry = viewModel::retry,
                        onTryWithoutFiltering = viewModel::tryWithoutFiltering,
                        onOpenInBrowser = actions.onOpenInBrowser,
                        onClose = onClose,
                    )
                }
            }
        }
    }

    if (showProtection) {
        ProtectionSheet(
            state = state,
            onToggle = viewModel::setFilteringForSite,
            onOpenDnsGuide = { showProtection = false; onOpenDnsGuide() },
            onDismiss = { showProtection = false },
        )
    }
    if (showTextSize) {
        val options = listOf(85, 100, 115, 130, 150, 175, 200)
        OptionDialog(
            icon = Icons.Rounded.FormatSize,
            title = stringResource(R.string.settings_text_size),
            options = options.map { stringResource(R.string.settings_text_size_value, it) },
            selectedIndex = options.indexOf(state.textZoom).coerceAtLeast(0),
            onSelected = { viewModel.setTextZoom(options[it]); showTextSize = false },
            onDismiss = { showTextSize = false },
        )
    }
    if (confirmClearSite) {
        ConfirmDialog(
            icon = Icons.Rounded.CleaningServices,
            title = stringResource(R.string.reader_clear_site_title),
            text = stringResource(R.string.reader_clear_site_body, state.site),
            confirmText = stringResource(R.string.action_clear),
            onConfirm = { confirmClearSite = false; viewModel.clearSiteData() },
            onDismiss = { confirmClearSite = false },
        )
    }
}

private class ReaderActions(
    val onClose: () -> Unit,
    val onBack: () -> Unit,
    val onForward: () -> Unit,
    val onReloadOrStop: () -> Unit,
    val onBookmark: () -> Unit,
    val onShare: () -> Unit,
    val onOpenInBrowser: () -> Unit,
    val onCopyLink: () -> Unit,
    val onClearSiteData: () -> Unit,
    val onShowProtection: () -> Unit,
    val onReadMode: () -> Unit,
    val onToggleSiteFiltering: () -> Unit,
    val onTextSize: () -> Unit,
    val onToggleImages: () -> Unit,
)

@Composable
private fun ReaderTopBar(state: ReaderUiState, readModeOn: Boolean, actions: ReaderActions) {
    Column(Modifier.background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveIconButton(
                onClick = actions.onClose,
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.reader_close),
                size = 44.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = state.page.sourceName ?: state.page.title.ifBlank { state.host },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.isSecure) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.reader_secure),
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = state.host,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            ExpressiveIconButton(
                onClick = actions.onReadMode,
                icon = Icons.Rounded.AutoStories,
                contentDescription = stringResource(if (readModeOn) R.string.read_mode_exit else R.string.reader_read_mode),
                enabled = state.page.error == null && (!state.page.isLoading || readModeOn),
                containerColor = if (readModeOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (readModeOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                size = 44.dp,
            )
            Spacer(Modifier.width(8.dp))
            val protectedNow = state.filteringForSite
            ExpressiveIconButton(
                onClick = actions.onShowProtection,
                icon = if (protectedNow) Icons.Rounded.Shield else Icons.Rounded.RemoveModerator,
                contentDescription = stringResource(
                    if (protectedNow) R.string.reader_protection_on else R.string.reader_protection_off
                ),
                containerColor = if (protectedNow) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (protectedNow) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                size = 44.dp,
            )
            Spacer(Modifier.width(8.dp))
            OverflowMenuPill { dismiss ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.reader_block_on_site)) },
                    leadingIcon = { Icon(Icons.Rounded.Shield, null) },
                    trailingIcon = { Checkbox(checked = state.filteringForSite, onCheckedChange = null, enabled = state.filteringGlobal) },
                    enabled = state.filteringGlobal && state.site.isNotEmpty(),
                    onClick = { dismiss(); actions.onToggleSiteFiltering() },
                )
                if (state.dataSaver) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.reader_load_images)) },
                        leadingIcon = { Icon(Icons.Rounded.Image, null) },
                        trailingIcon = { Checkbox(checked = !state.blockImages, onCheckedChange = null) },
                        onClick = { dismiss(); actions.onToggleImages() },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.reader_open_in_browser)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    onClick = { dismiss(); actions.onOpenInBrowser() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.reader_copy_link)) },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                    onClick = { dismiss(); actions.onCopyLink() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.settings_text_size)) },
                    leadingIcon = { Icon(Icons.Rounded.FormatSize, null) },
                    onClick = { dismiss(); actions.onTextSize() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.reader_clear_site_data)) },
                    leadingIcon = { Icon(Icons.Rounded.CleaningServices, null) },
                    onClick = { dismiss(); actions.onClearSiteData() },
                )
            }
        }
        AnimatedVisibility(
            visible = state.page.isLoading && state.page.error == null && !readModeOn,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            LinearWavyProgressIndicator(
                progress = { state.page.progress.coerceIn(5, 100) / 100f },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ReaderToolbar(state: ReaderUiState, actions: ReaderActions) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            expandedShadowElevation = 0.dp,
        ) {
            IconButton(onClick = actions.onBack, enabled = state.page.canGoBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.reader_back))
            }
            IconButton(onClick = actions.onForward, enabled = state.page.canGoForward) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.reader_forward))
            }
            FilledIconButton(
                onClick = actions.onReloadOrStop,
                modifier = Modifier.width(64.dp),
                enabled = state.page.error != ReaderError.InvalidLink,
            ) {
                Crossfade(state.page.isLoading, label = "reloadStop") { loading ->
                    Icon(
                        if (loading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        stringResource(if (loading) R.string.reader_stop else R.string.reader_reload),
                    )
                }
            }
            IconButton(onClick = actions.onBookmark, enabled = state.page.error != ReaderError.InvalidLink) {
                Crossfade(state.isBookmarked, label = "bookmark") { saved ->
                    Icon(
                        if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        stringResource(if (saved) R.string.reader_remove_bookmark else R.string.reader_add_bookmark),
                    )
                }
            }
            IconButton(onClick = actions.onShare, enabled = state.page.error != ReaderError.InvalidLink) {
                Icon(Icons.Rounded.Share, stringResource(R.string.reader_share))
            }
        }
    }
}

@Composable
private fun ReaderErrorPane(
    error: ReaderError,
    canTryWithoutFiltering: Boolean,
    onRetry: () -> Unit,
    onTryWithoutFiltering: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onClose: () -> Unit,
) {
    val (icon: ImageVector, title: Int, body: Int) = when (error) {
        ReaderError.Offline -> Triple(Icons.Rounded.CloudOff, R.string.error_offline_title, R.string.error_offline_body)
        ReaderError.Secure -> Triple(Icons.Rounded.GppMaybe, R.string.error_secure_title, R.string.error_secure_body)
        ReaderError.Unsafe -> Triple(Icons.Rounded.GppBad, R.string.error_unsafe_title, R.string.error_unsafe_body)
        ReaderError.InvalidLink -> Triple(Icons.Rounded.LinkOff, R.string.error_invalid_title, R.string.error_invalid_body)
        ReaderError.Crashed -> Triple(Icons.Rounded.ErrorOutline, R.string.error_crashed_title, R.string.error_crashed_body)
        ReaderError.Generic -> Triple(Icons.Rounded.ErrorOutline, R.string.error_generic_title, R.string.error_generic_body)
    }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconBadge(
                icon = icon,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                iconColor = MaterialTheme.colorScheme.onErrorContainer,
                size = 96.dp,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            if (error == ReaderError.InvalidLink) {
                ExpressiveButton(onClick = onClose, text = stringResource(R.string.reader_close), modifier = Modifier.fillMaxWidth())
            } else {
                if (error != ReaderError.Unsafe) {
                    ExpressiveButton(
                        onClick = onRetry,
                        text = stringResource(R.string.action_retry),
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (canTryWithoutFiltering && error != ReaderError.Unsafe && error != ReaderError.Secure) {
                    Spacer(Modifier.height(8.dp))
                    ExpressiveTonalButton(
                        onClick = onTryWithoutFiltering,
                        text = stringResource(R.string.reader_try_without_filtering),
                        icon = Icons.Rounded.RemoveModerator,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                ExpressiveTextButton(onClick = onOpenInBrowser, text = stringResource(R.string.reader_open_in_browser))
            }
        }
    }
}

@Composable
private fun ProtectionSheet(
    state: ReaderUiState,
    onToggle: (Boolean) -> Unit,
    onOpenDnsGuide: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconBadge(
                icon = if (state.filteringForSite) Icons.Rounded.Shield else Icons.Rounded.RemoveModerator,
                containerColor = if (state.filteringForSite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                iconColor = if (state.filteringForSite) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                size = 72.dp,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.protection_title, state.site.ifEmpty { state.host }),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            if (state.filteringGlobal) {
                MasterSwitchCard(
                    title = stringResource(R.string.reader_block_on_site),
                    subtitle = stringResource(
                        if (state.filteringForSite) R.string.protection_on_subtitle else R.string.protection_off_subtitle
                    ),
                    checked = state.filteringForSite,
                    onCheckedChange = onToggle,
                )
            } else {
                InfoCard(
                    icon = Icons.Rounded.RemoveModerator,
                    title = stringResource(R.string.protection_global_off_title),
                    body = stringResource(R.string.protection_global_off_body),
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        "${state.page.blockedCount}",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(stringResource(R.string.protection_blocked_label), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.protection_blocked_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            ExpressiveTonalButton(
                onClick = onOpenDnsGuide,
                text = stringResource(R.string.dns_guide_title),
                icon = Icons.Rounded.Dns,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ----- Intents ------------------------------------------------------------------------------

/** Explicit ACTION_VIEW for http(s)/mailto/tel only; returns false if nothing can handle it. */
private fun openExternally(context: Context, url: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/** Shares the page URL exactly as loaded: no tracking parameters are added. */
private fun share(context: Context, url: String, title: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
        if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun copyToClipboard(context: Context, url: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("URL", url))
}
