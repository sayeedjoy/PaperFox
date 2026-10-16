@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.ui.onboarding

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.debugly.paperfox.R
import com.debugly.paperfox.ui.components.ConnectedChoiceGroup
import com.debugly.paperfox.ui.components.ExpressiveButton
import com.debugly.paperfox.ui.components.ExpressiveOutlinedButton
import com.debugly.paperfox.ui.components.ExpressiveTextButton
import com.debugly.paperfox.ui.components.IconBadge
import com.debugly.paperfox.ui.components.RotatingCookie
import com.debugly.paperfox.ui.components.SegmentedGroup
import com.debugly.paperfox.ui.components.SettingsItem
import com.debugly.paperfox.ui.components.expressiveSpring
import com.debugly.paperfox.ui.theme.BadgeColors
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 3

/** Optional three-page intro (S1): no account, no permissions, skippable. */
@Composable
fun OnboardingScreen(onFinish: (defaultCountry: String) -> Unit) {
    val pagerState = rememberPagerState { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    var country by rememberSaveable { mutableStateOf("BD") }
    val isFirst = pagerState.currentPage == 0
    val isLast = pagerState.currentPage == PAGE_COUNT - 1

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
            ExpressiveTextButton(onClick = { onFinish(country) }, text = stringResource(R.string.onboarding_skip))
        }
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier.weight(1f),
        ) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    Modifier
                        .widthIn(max = 600.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (page) {
                        0 -> WelcomePage()
                        1 -> LanguagePage(country = country, onCountryChange = { country = it })
                        else -> PrivacyPage()
                    }
                }
            }
        }

        // Back shrinks away on the first page so Next fills the row.
        val backWeight by animateFloatAsState(if (isFirst) 0.001f else 1f, expressiveSpring(), label = "backWeight")
        Row(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isFirst) 0.dp else 8.dp),
        ) {
            ExpressiveOutlinedButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                text = stringResource(R.string.onboarding_back),
                enabled = !isFirst,
                modifier = Modifier.weight(backWeight).alpha(backWeight.coerceIn(0f, 1f)),
            )
            ExpressiveButton(
                onClick = {
                    if (isLast) onFinish(country)
                    else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                text = stringResource(if (isLast) R.string.onboarding_start else R.string.onboarding_next),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun WelcomePage() {
    RotatingCookie(icon = Icons.Rounded.Newspaper, size = 200.dp)
    Spacer(Modifier.height(40.dp))
    Text(
        stringResource(R.string.app_name),
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        stringResource(R.string.onboarding_tagline),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun LanguagePage(country: String, onCountryChange: (String) -> Unit) {
    val languageTags = listOf("en", "bn")
    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-').substringBefore(',')
    val systemDefault = java.util.Locale.getDefault().language
    val selectedLanguage = languageTags.indexOf(current.ifEmpty { systemDefault }).coerceAtLeast(0)
    val countries = listOf("BD", "")

    IconBadge(Icons.Rounded.Language, BadgeColors.Lavender.first, BadgeColors.Lavender.second, size = 96.dp)
    Spacer(Modifier.height(24.dp))
    Text(
        stringResource(R.string.onboarding_language_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(32.dp))
    Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(8.dp))
    ConnectedChoiceGroup(
        options = listOf(stringResource(R.string.language_english), stringResource(R.string.language_bangla)),
        selectedIndex = selectedLanguage,
        onSelected = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageTags[it])) },
    )
    Spacer(Modifier.height(24.dp))
    Text(stringResource(R.string.onboarding_region), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(8.dp))
    ConnectedChoiceGroup(
        options = listOf(stringResource(R.string.country_bangladesh), stringResource(R.string.filter_all_countries)),
        icons = listOf(Icons.Rounded.Newspaper, Icons.Rounded.Public),
        selectedIndex = countries.indexOf(country).coerceAtLeast(0),
        onSelected = { onCountryChange(countries[it]) },
    )
}

@Composable
private fun PrivacyPage() {
    IconBadge(Icons.Rounded.Shield, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, size = 96.dp)
    Spacer(Modifier.height(24.dp))
    Text(
        stringResource(R.string.onboarding_privacy_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(24.dp))
    SegmentedGroup(Modifier.fillMaxWidth()) {
        SettingsItem(
            icon = Icons.Rounded.Shield, title = stringResource(R.string.onboarding_point_filter_title),
            subtitle = stringResource(R.string.onboarding_point_filter_body),
            index = 0, count = 3, badge = BadgeColors.Mint, onClick = {},
        )
        SettingsItem(
            icon = Icons.Rounded.RemoveModerator, title = stringResource(R.string.onboarding_point_exception_title),
            subtitle = stringResource(R.string.onboarding_point_exception_body),
            index = 1, count = 3, badge = BadgeColors.Coral, onClick = {},
        )
        SettingsItem(
            icon = Icons.Rounded.Lock, title = stringResource(R.string.onboarding_point_local_title),
            subtitle = stringResource(R.string.onboarding_point_local_body),
            index = 2, count = 3, badge = BadgeColors.Periwinkle, onClick = {},
        )
    }
}
