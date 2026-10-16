@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.readmode

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import coil3.compose.AsyncImage
import com.debugly.paperfox.R
import com.debugly.paperfox.ui.components.ExpressiveButton
import com.debugly.paperfox.ui.components.ExpressiveTextButton
import com.debugly.paperfox.ui.components.IconBadge

/** Read mode state for the page open in the reader. */
sealed interface ReadModeState {
    data object Off : ReadModeState
    data object Loading : ReadModeState
    data class Shown(val result: ReadModeResult) : ReadModeState
}

/**
 * Distraction-free view: just the title, the main image and the content, in the app's own
 * typography. [textZoom] is the reader's text-size setting; [showImages] is off under Data saver.
 */
@Composable
fun ReadModeView(
    state: ReadModeState,
    textZoom: Int,
    showImages: Boolean,
    onRetry: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        when (state) {
            ReadModeState.Off -> Unit
            ReadModeState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
            is ReadModeState.Shown -> when (val result = state.result) {
                is ReadModeResult.Ready -> Article(result.article, textZoom, showImages)
                ReadModeResult.Paywalled -> Message(Icons.Rounded.Lock, R.string.article_paywalled_title, R.string.article_paywalled_body, onExit)
                ReadModeResult.Empty -> Message(Icons.Rounded.Web, R.string.article_unreadable_title, R.string.article_unreadable_body, onExit)
                ReadModeResult.Failed -> Message(
                    Icons.Rounded.ErrorOutline, R.string.article_failed_title, R.string.article_failed_body, onExit, onRetry,
                )
            }
        }
    }
}

@Composable
private fun Article(article: CleanArticle, textZoom: Int, showImages: Boolean) {
    val zoom = textZoom / 100f
    val body = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp * zoom, lineHeight = 1.7.em)
    val heading = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp * zoom, lineHeight = 1.4.em, fontWeight = FontWeight.SemiBold)
    val direction = if (article.dir.equals("rtl", ignoreCase = true)) LayoutDirection.Rtl else LocalLayoutDirection.current

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp),
        ) {
            item(key = "title") {
                Text(
                    article.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp * zoom, lineHeight = 1.3.em),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            article.leadImage?.takeIf { showImages }?.let { image ->
                item(key = "image") {
                    AsyncImage(
                        model = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .padding(top = 20.dp)
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                }
            }
            item(key = "gap") { Spacer(Modifier.height(20.dp)) }
            itemsIndexed(article.blocks, key = { index, _ -> index }) { _, block ->
                if (showImages || block.t != "img") Block(block, body, heading)
            }
        }
    }
}

@Composable
private fun Block(block: ArticleBlock, body: TextStyle, heading: TextStyle) {
    when (block.t) {
        "h" -> Text(block.x.orEmpty(), style = heading, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
        "q" -> Row(Modifier.padding(vertical = 8.dp).height(IntrinsicSize.Min)) {
            Box(
                Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width(16.dp))
            Text(block.x.orEmpty(), style = body.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        "li" -> Row(Modifier.padding(bottom = 8.dp)) {
            Text("•", style = body, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(block.x.orEmpty(), style = body)
        }
        "img" -> Column(Modifier.padding(vertical = 12.dp)) {
            AsyncImage(
                model = block.src,
                contentDescription = block.cap,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            block.cap?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        else -> Text(block.x.orEmpty(), style = body, modifier = Modifier.padding(bottom = 16.dp))
    }
}

@Composable
private fun Message(icon: ImageVector, title: Int, body: Int, onExit: () -> Unit, onRetry: (() -> Unit)? = null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconBadge(icon, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, size = 96.dp)
            Spacer(Modifier.height(24.dp))
            Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            if (onRetry != null) {
                ExpressiveButton(onClick = onRetry, text = stringResource(R.string.action_retry), icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                ExpressiveTextButton(onClick = onExit, text = stringResource(R.string.read_mode_back_to_page))
            } else {
                ExpressiveButton(onClick = onExit, text = stringResource(R.string.read_mode_back_to_page), icon = Icons.Rounded.Web, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
