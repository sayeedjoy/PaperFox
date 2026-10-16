package com.debugly.paperfox.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation 3 destinations; serializable so the back stack survives process death. */
@Serializable
data object HomeRoute : NavKey

@Serializable
data class ReaderRoute(val url: String, val sourceId: String? = null) : NavKey

@Serializable
data object DnsGuideRoute : NavKey

@Serializable
data object SiteExceptionsRoute : NavKey

@Serializable
data object PrivacyNoticeRoute : NavKey

@Serializable
data object LicensesRoute : NavKey
