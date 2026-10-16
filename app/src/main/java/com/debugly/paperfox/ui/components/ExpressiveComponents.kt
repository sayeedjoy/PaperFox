@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.debugly.paperfox.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.debugly.paperfox.R
import com.debugly.paperfox.data.favicon.SourceIcon
import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.ui.theme.BadgeColors
import com.debugly.paperfox.ui.theme.ThemeMode

// ---------------------------------------------------------------------------------------------
// Motion tokens
// ---------------------------------------------------------------------------------------------

/** The bouncy spring used for every shape/color/size change on controls. */
fun <T> expressiveSpring() = spring<T>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMediumLow
)

/** Corner percent for a pill that squishes when pressed: 50% idle, 25% hovered, 15% pressed. */
@Composable
fun rememberMorphingCornerPercent(interactionSource: MutableInteractionSource): Int {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val percent by animateIntAsState(
        targetValue = when {
            pressed -> 15
            hovered -> 25
            else -> 50
        },
        animationSpec = expressiveSpring(),
        label = "morphingCorner"
    )
    return percent
}

// ---------------------------------------------------------------------------------------------
// Buttons
// ---------------------------------------------------------------------------------------------

/** Tonal circular icon button (top bar actions, back button). */
@Composable
fun ExpressiveIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 48.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val corner = rememberMorphingCornerPercent(interactionSource)
    val animatedContainer by animateColorAsState(containerColor, expressiveSpring(), label = "iconBtnContainer")
    val animatedContent by animateColorAsState(contentColor, expressiveSpring(), label = "iconBtnContent")
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(size).pointerHoverIcon(PointerIcon.Hand),
        shape = RoundedCornerShape(corner),
        color = animatedContainer,
        contentColor = if (enabled) animatedContent else animatedContent.copy(alpha = 0.38f),
        interactionSource = interactionSource
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription)
        }
    }
}

/** Filled 50dp primary action. */
@Composable
fun ExpressiveButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val corner = rememberMorphingCornerPercent(interactionSource)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp).pointerHoverIcon(PointerIcon.Hand),
        shape = RoundedCornerShape(corner),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        interactionSource = interactionSource
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tonal 50dp action (secondary emphasis). */
@Composable
fun ExpressiveTonalButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val corner = rememberMorphingCornerPercent(interactionSource)
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp).pointerHoverIcon(PointerIcon.Hand),
        shape = RoundedCornerShape(corner),
        interactionSource = interactionSource
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Outlined 50dp secondary action (Cancel next to Save). */
@Composable
fun ExpressiveOutlinedButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val corner = rememberMorphingCornerPercent(interactionSource)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp).pointerHoverIcon(PointerIcon.Hand),
        shape = RoundedCornerShape(corner),
        interactionSource = interactionSource
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Text button for dialogs. */
@Composable
fun ExpressiveTextButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val corner = rememberMorphingCornerPercent(interactionSource)
    TextButton(
        onClick = onClick,
        modifier = modifier.pointerHoverIcon(PointerIcon.Hand),
        shape = RoundedCornerShape(corner),
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
        interactionSource = interactionSource
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Row of two equal 50dp actions: outlined dismiss + filled confirm. Used at the bottom of sheets. */
@Composable
fun DualActionRow(
    dismissText: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressiveOutlinedButton(onClick = onDismiss, text = dismissText, modifier = Modifier.weight(1f))
        ExpressiveButton(onClick = onConfirm, text = confirmText, modifier = Modifier.weight(1f))
    }
}

/** Tall narrow overflow pill (32x44dp) that opens a dropdown on surfaceContainerHigh. */
@Composable
fun OverflowMenuPill(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val corner by animateIntAsState(if (pressed) 25 else 50, expressiveSpring(), label = "overflowCorner")
        Surface(
            onClick = { expanded = true },
            modifier = Modifier.width(32.dp).height(44.dp).pointerHoverIcon(PointerIcon.Hand),
            shape = RoundedCornerShape(corner),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            interactionSource = source
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more_options))
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.animateContentSize(expressiveSpring())
        ) {
            content { expanded = false }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Top bars
// ---------------------------------------------------------------------------------------------

/**
 * Pixel-settings style large top app bar: Normal-weight display title, background-colored at
 * rest and when scrolled, optional tonal circular back button.
 */
@Composable
fun ExpressiveLargeTopAppBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val barTypography = MaterialTheme.typography.copy(
        headlineMedium = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Normal),
        titleLarge = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
    )
    MaterialTheme(typography = barTypography) {
        LargeTopAppBar(
            title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                if (onBack != null) {
                    Box(Modifier.padding(horizontal = 12.dp)) {
                        ExpressiveIconButton(
                            onClick = onBack,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            },
            actions = {
                Row(
                    modifier = Modifier.padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            },
            scrollBehavior = scrollBehavior,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground
            )
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Lists & settings
// ---------------------------------------------------------------------------------------------

/** Colored circle with a centered icon — the leading element of almost every row. */
@Composable
fun IconBadge(
    icon: ImageVector,
    containerColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(size / 2))
    }
}

/** Colored circle with a publisher monogram (we don't ship publisher logos without a license). */
@Composable
fun MonogramBadge(
    text: String,
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    contentColor: Color = BadgeColors.ContentTint,
) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = if (size >= 56.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1
        )
    }
}

/**
 * Publisher avatar: the site's own favicon (cached on device) in a circle, or the monogram
 * while it's missing. Opaque square icons fill the circle; transparent ones sit padded on white
 * so dark logos stay readable in dark mode. The icon crossfades in when it arrives.
 */
@Composable
fun SourceAvatar(
    source: NewspaperSource,
    icon: SourceIcon?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) = FaviconAvatar(icon, modifier, size) {
    MonogramBadge(source.monogram, BadgeColors.forKey(source.id), size = size)
}

/** Favicon in a circle, or [fallback] while there is none. */
@Composable
fun FaviconAvatar(
    icon: SourceIcon?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    fallback: @Composable () -> Unit,
) {
    Crossfade(targetState = icon, label = "faviconAvatar", modifier = modifier) { current ->
        if (current == null) {
            fallback()
        } else {
            val image = remember(current.bitmap) { current.bitmap.asImageBitmap() }
            Box(
                Modifier.size(size).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = if (current.fullBleed) ContentScale.Crop else ContentScale.Fit,
                    filterQuality = FilterQuality.High,
                    modifier = if (current.fullBleed) Modifier.fillMaxSize() else Modifier.size(size * 0.62f),
                )
            }
        }
    }
}

/** Primary-colored section label above a group. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, bottom = 8.dp)
    )
}

/** Vertical container that spaces segmented items by the standard 2dp gap. */
@Composable
fun SegmentedGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        content = content
    )
}

/** One row of a settings group. [index]/[count] give it the right outer/inner corners. */
@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    index: Int,
    count: Int,
    badge: Pair<Color, Color>,
    onClick: () -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    SegmentedListItem(
        selected = false,
        onClick = onClick,
        enabled = enabled,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
        content = {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBadge(icon, badge.first, badge.second)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (!subtitle.isNullOrEmpty()) {
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (trailingContent != null) {
                        Spacer(Modifier.width(16.dp))
                        trailingContent()
                    }
                }
                if (bottomContent != null) {
                    Spacer(Modifier.height(16.dp))
                    bottomContent()
                }
            }
        }
    )
}

/**
 * Grouped shape for cards in a LazyColumn with custom content: 20dp outside the group, 4dp
 * between items, and every corner eases to 20dp while pressed.
 */
@Composable
fun animatedGroupShape(isFirst: Boolean, isLast: Boolean, pressed: Boolean): Shape {
    val top by animateDpAsState(if (isFirst || pressed) 20.dp else 4.dp, expressiveSpring(), label = "top")
    val bottom by animateDpAsState(if (isLast || pressed) 20.dp else 4.dp, expressiveSpring(), label = "bottom")
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/**
 * A card that is one segment of a grouped list (or a standalone 24dp card when [standalone]).
 * Click and long-click; zero elevation on surfaceContainerHigh.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GroupedCard(
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    standalone: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable ColumnScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = if (standalone) RoundedCornerShape(24.dp) else animatedGroupShape(isFirst, isLast, pressed)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .pointerHoverIcon(PointerIcon.Hand)
            .combinedClickable(
                interactionSource = source,
                indication = LocalIndication.current,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(0.dp),
        content = content
    )
}

/** Switch with check / close icons in the thumb, plus haptics. */
@Composable
fun ExpressiveSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val haptic = LocalHapticFeedback.current
    Switch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = {
            haptic.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onCheckedChange(it)
        },
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        }
    )
}

/** Big pill card that turns a whole feature on/off (top of a sub-settings screen). */
@Composable
fun MasterSwitchCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    val shape = RoundedCornerShape(64.dp)
    val haptic = LocalHapticFeedback.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Switch) {
                haptic.performHapticFeedback(if (!checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onCheckedChange(!checked)
            },
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            ExpressiveSwitch(checked, onCheckedChange)
        }
    }
}

/** 24dp tonal card used for notes and explanations. */
@Composable
fun InfoCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    iconBadge: Pair<Color, Color> = MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon, iconBadge.first, iconBadge.second)
                Spacer(Modifier.width(16.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (content != null) {
                Spacer(Modifier.height(16.dp))
                content()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Choices
// ---------------------------------------------------------------------------------------------

/** Connected single-select button group (2–4 options). Checked item morphs to a full pill. */
/**
 * Filled pill chip with no outline: tonal at rest, primary when selected (secondaryContainer is
 * too close to surfaceContainerHigh in neutral wallpaper palettes to read as "on").
 * [leadingContent] replaces [leadingIcon] when the chip needs something richer, like a favicon.
 */
@Composable
fun TonalFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    FilterChip(
        selected = selected,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        label = { Text(label, maxLines = 1) },
        leadingIcon = leadingContent ?: leadingIcon?.let { { Icon(it, null, Modifier.size(FilterChipDefaults.IconSize)) } },
        trailingIcon = trailingIcon?.let { { Icon(it, null, Modifier.size(FilterChipDefaults.IconSize)) } },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = null,
        modifier = modifier.height(40.dp).pointerHoverIcon(PointerIcon.Hand),
    )
}

@Composable
fun ConnectedChoiceGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector>? = null,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, label ->
            val checked = index == selectedIndex
            ToggleButton(
                checked = checked,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelected(index)
                },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                border = if (checked) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f).height(44.dp).pointerHoverIcon(PointerIcon.Hand)
            ) {
                icons?.getOrNull(index)?.let {
                    Icon(it, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}

private val themeModeOptions = listOf(
    Triple(ThemeMode.System, Icons.Rounded.Smartphone, R.string.theme_system),
    Triple(ThemeMode.Dark, Icons.Rounded.DarkMode, R.string.theme_dark),
    Triple(ThemeMode.Light, Icons.Rounded.LightMode, R.string.theme_light),
)

/**
 * Theme dropdown: a tonal pill showing the current mode that opens a menu of all modes.
 * [expanded] is hoisted so the whole settings row can open it too.
 */
@Composable
fun ThemeModeDropdown(
    selected: ThemeMode,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelected: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val (_, currentIcon, currentLabel) = themeModeOptions.first { it.first == selected }
    Box(modifier) {
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val corner by animateIntAsState(if (pressed) 25 else 50, expressiveSpring(), label = "themeCorner")
        val arrowRotation by animateFloatAsState(if (expanded) 180f else 0f, expressiveSpring(), label = "themeArrow")
        Surface(
            onClick = { onExpandedChange(true) },
            modifier = Modifier
                .height(40.dp)
                .pointerHoverIcon(PointerIcon.Hand)
                .semantics { role = Role.DropdownList },
            shape = RoundedCornerShape(corner),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            interactionSource = source
        ) {
            Row(Modifier.padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(currentIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(currentLabel), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.Rounded.ArrowDropDown, contentDescription = null,
                    modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = arrowRotation }
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.animateContentSize(expressiveSpring())
        ) {
            themeModeOptions.forEach { (mode, icon, label) ->
                val isSelected = mode == selected
                val accent = MaterialTheme.colorScheme.primary
                DropdownMenuItem(
                    text = { Text(stringResource(label), fontWeight = if (isSelected) FontWeight.SemiBold else null) },
                    leadingIcon = { Icon(icon, contentDescription = null) },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else null,
                    colors = if (isSelected) {
                        MenuDefaults.itemColors(textColor = accent, leadingIconColor = accent, trailingIconColor = accent)
                    } else MenuDefaults.itemColors(),
                    modifier = Modifier.semantics { this.selected = isSelected },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelected(mode)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

/** Single-choice dialog with animated, softly-filled radio rows. Selecting closes it. */
@Composable
fun OptionDialog(
    icon: ImageVector,
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary) },
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().animateContentSize(expressiveSpring()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEachIndexed { index, option ->
                    val selected = index == selectedIndex
                    val container by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        expressiveSpring(), label = "optionContainer"
                    )
                    val content by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        expressiveSpring(), label = "optionContent"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(container)
                            .clickable(role = Role.RadioButton) { onSelected(index) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Spacer(Modifier.width(16.dp))
                        Text(
                            option,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = content
                        )
                    }
                }
            }
        },
        confirmButton = { ExpressiveTextButton(onClick = onDismiss, text = stringResource(R.string.cancel)) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(32.dp),
        tonalElevation = 0.dp
    )
}

/** Confirmation for destructive actions; the confirm button uses the error color. */
@Composable
fun ConfirmDialog(
    icon: ImageVector,
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                icon, null, Modifier.size(32.dp),
                tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            ExpressiveTextButton(
                onClick = onConfirm,
                text = confirmText,
                contentColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        dismissButton = { ExpressiveTextButton(onClick = onDismiss, text = stringResource(R.string.cancel)) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(32.dp),
        tonalElevation = 0.dp
    )
}

// ---------------------------------------------------------------------------------------------
// Feedback, states & motifs
// ---------------------------------------------------------------------------------------------

@Composable
fun AppSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            actionColor = MaterialTheme.colorScheme.inversePrimary,
            actionContentColor = MaterialTheme.colorScheme.inversePrimary,
            dismissActionContentColor = MaterialTheme.colorScheme.inverseOnSurface
        )
    }
}

/** Centered quiet empty state. */
@Composable
fun EmptyState(icon: ImageVector, message: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.surfaceVariant)
            Spacer(Modifier.height(16.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** A Material cookie slowly turning behind an icon — the one shape accent per screen. */
@Composable
fun RotatingCookie(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    iconColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val transition = rememberInfiniteTransition(label = "cookie")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(20_000, easing = LinearEasing), RepeatMode.Restart),
        label = "cookieRotation"
    )
    val cookie = MaterialShapes.Cookie9Sided.toShape()
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rotation }
                .background(containerColor, cookie)
        )
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(size * 0.4f))
    }
}
