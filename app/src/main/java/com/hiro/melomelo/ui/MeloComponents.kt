package com.hiro.melomelo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------- Headings

/** The one title treatment shared by every tab. */
@Composable
internal fun ScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            color = LocalMeloPalette.current.foreground,
            style = MeloType.ScreenTitle,
        )
        trailing()
    }
}

@Composable
internal fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            color = LocalMeloPalette.current.foreground,
            style = MeloType.Section,
        )
        if (actionLabel != null) MeloTextButton(actionLabel, onAction)
    }
}

// ---------------------------------------------------------------- Surfaces

/** Flat card: one per group of related controls. */
@Composable
internal fun MeloCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(MeloRadius.lg))
            .background(LocalMeloPalette.current.surface)
            .padding(MeloSpacing.lg),
        content = content,
    )
}

@Composable
internal fun MeloDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(LocalMeloPalette.current.rule))
}

/** Bottom sheet used for every secondary surface (queue, pickers, forms). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MeloSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalMeloPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = MeloRadius.xl, topEnd = MeloRadius.xl),
        containerColor = palette.background,
        contentColor = palette.foreground,
        dragHandle = {
            Box(
                Modifier.padding(vertical = 10.dp).size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape).background(palette.rule),
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = MeloSpacing.screen, end = MeloSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f).semantics { heading() },
                color = palette.foreground,
                style = MeloType.Display,
            )
            ActionIcon(IconType.Close, "Close", onDismiss, iconColor = palette.foreground)
        }
        if (subtitle != null) {
            Text(
                subtitle,
                modifier = Modifier.padding(horizontal = MeloSpacing.screen),
                color = palette.muted,
                style = MeloType.Body,
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(
                start = MeloSpacing.screen,
                end = MeloSpacing.screen,
                top = MeloSpacing.lg,
                bottom = MeloSpacing.lg,
            ),
            content = content,
        )
    }
}

// ---------------------------------------------------------------- Buttons

@Composable
internal fun MeloPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalMeloPalette.current
    ButtonBox(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        fill = if (enabled) Lime else palette.surfaceVariant,
        textColor = if (enabled) Ink else palette.muted,
    )
}

/** Secondary button. */
@Composable
internal fun MeloGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalMeloPalette.current
    ButtonBox(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        fill = palette.surfaceVariant,
        textColor = if (enabled) palette.foreground else palette.muted,
    )
}

/** Low-emphasis inline action. */
@Composable
internal fun MeloTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.heightIn(min = 48.dp)
            .clip(RoundedCornerShape(MeloRadius.pill))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MeloSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = LocalMeloPalette.current.muted, style = MeloType.Button)
    }
}

@Composable
private fun ButtonBox(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    fill: Color,
    textColor: Color,
) {
    val press = rememberPressInteractionSource()
    Box(
        modifier = modifier.heightIn(min = 48.dp)
            .pressScale(press)
            .clip(RoundedCornerShape(MeloRadius.pill))
            .background(fill)
            .clickable(
                interactionSource = press,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = MeloSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = textColor, style = MeloType.Button, maxLines = 1)
    }
}

/** Round icon button; [size] is also its touch target. */
@Composable
internal fun ActionIcon(
    type: IconType,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Color.Transparent,
    iconColor: Color = LocalMeloPalette.current.foreground,
    size: Dp = 48.dp,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val press = rememberPressInteractionSource()
    Box(
        modifier = modifier
            .size(size)
            .pressScale(press)
            .clip(CircleShape)
            .background(fill)
            .clickable(
                interactionSource = press,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val isPlayPause = type == IconType.Play || type == IconType.Pause
        val iconModifier = Modifier.size(if (isPlayPause || size > 48.dp) size * 0.5f else 22.dp)
        if (isPlayPause) {
            val reduceMotion = LocalReduceMotion.current
            AnimatedContent(
                targetState = type,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(160, easing = MotionStandardEasing)) togetherWith
                            fadeOut(tween(120, easing = MotionStandardEasing))
                    }
                },
                label = "play pause icon",
            ) { icon -> MeloIcon(icon, iconModifier, iconColor, filled) }
        } else {
            MeloIcon(type, iconModifier, iconColor, filled)
        }
    }
}

// ---------------------------------------------------------------- Selection

@Composable
internal fun MeloChip(text: String, selected: Boolean, role: Role = Role.RadioButton, onClick: () -> Unit) {
    val palette = LocalMeloPalette.current
    val press = rememberPressInteractionSource()
    val fill by animateColorAsState(
        if (selected) palette.foreground else palette.surfaceVariant,
        motionStandardTween(180),
        label = "chip fill",
    )
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                interactionSource = press,
                indication = null,
                role = role,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            modifier = Modifier
                .pressScale(press)
                .clip(RoundedCornerShape(MeloRadius.pill))
                .background(fill)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            color = if (selected) palette.background else palette.foreground,
            style = MeloType.Caption,
            maxLines = 1,
        )
    }
}

/** Equal-width single choice, for two to four short options. */
@Composable
internal fun <T> MeloSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMeloPalette.current
    Row(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceVariant)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) palette.foreground else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (isSelected) palette.background else palette.muted,
                    style = MeloType.Button,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Full-width option in a picker sheet. */
@Composable
internal fun OptionRow(title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalMeloPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .clip(RoundedCornerShape(MeloRadius.lg))
            .background(if (selected) palette.surfaceVariant else palette.surface)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = MeloSpacing.lg, vertical = MeloSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleAndSubtitle(title, subtitle, Modifier.weight(1f))
        if (selected) MeloIcon(IconType.Check, Modifier.size(22.dp), palette.accentText)
    }
}

// ---------------------------------------------------------------- Setting rows

@Composable
internal fun TitleAndSubtitle(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    subtitleMaxLines: Int = Int.MAX_VALUE,
) {
    val palette = LocalMeloPalette.current
    Column(modifier) {
        Text(
            title,
            color = palette.foreground,
            style = MeloType.RowTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                subtitle,
                modifier = Modifier.padding(top = 2.dp),
                color = palette.muted,
                style = MeloType.Body,
                maxLines = subtitleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitleMaxLines: Int = Int.MAX_VALUE,
) {
    val palette = LocalMeloPalette.current
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleAndSubtitle(title, subtitle, Modifier.weight(1f).padding(end = MeloSpacing.lg), subtitleMaxLines)
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Lime,
                checkedBorderColor = if (palette.isDark) Lime else Ink,
                uncheckedThumbColor = palette.muted,
                uncheckedTrackColor = palette.surfaceVariant,
                uncheckedBorderColor = palette.muted,
            ),
        )
    }
}

/** Row that opens something: current value under the title, chevron at the end. */
@Composable
internal fun NavigationRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleAndSubtitle(title, subtitle, Modifier.weight(1f).padding(end = MeloSpacing.md))
        MeloIcon(IconType.ChevronRight, Modifier.size(20.dp), LocalMeloPalette.current.muted)
    }
}

// ---------------------------------------------------------------- Input

@Composable
internal fun MeloSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSubmit: () -> Unit = {},
) {
    val palette = LocalMeloPalette.current
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clip(RoundedCornerShape(MeloRadius.lg))
            .background(palette.surfaceVariant)
            .padding(start = MeloSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MeloIcon(IconType.Search, Modifier.size(20.dp), palette.muted)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MeloType.RowTitle.copy(color = palette.foreground),
            cursorBrush = SolidColor(palette.foreground),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            modifier = Modifier.weight(1f).padding(horizontal = MeloSpacing.md)
                .semantics { contentDescription = placeholder },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, color = palette.muted, style = MeloType.RowTitle, maxLines = 1)
                    }
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            ActionIcon(IconType.Close, "Clear text", { onValueChange("") }, iconColor = palette.muted)
        }
    }
}

// ---------------------------------------------------------------- Track rows

/** The one song row used by Home, Search and Library. */
@Composable
internal fun TrackRow(
    title: String,
    subtitle: String,
    durationMs: Long,
    artwork: Any?,
    artSeed: Int,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMeloPalette.current
    val press = rememberPressInteractionSource()
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp)
            .pressScale(press)
            .clickable(interactionSource = press, indication = null, role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GeometricCover(
            index = artSeed,
            modifier = Modifier.size(50.dp),
            shape = RoundedCornerShape(MeloRadius.sm),
            artwork = artwork,
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                title,
                color = if (isCurrent) palette.accentText else palette.foreground,
                style = MeloType.RowTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                color = palette.muted,
                style = MeloType.Body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            isCurrent -> EqualizerBars(palette.accentText, isPlaying)
            durationMs > 0 -> Text(formatTime(durationMs), color = palette.muted, style = MeloType.Caption)
        }
    }
}

/** Static on purpose: a frame loop per row costs more than the motion is worth. */
@Composable
internal fun EqualizerBars(color: Color, isPlaying: Boolean, modifier: Modifier = Modifier) {
    val label = if (isPlaying) "Playing" else "Paused"
    Canvas(modifier.size(width = 18.dp, height = 16.dp).semantics { contentDescription = label }) {
        val barWidth = size.width / 5f
        val fractions = if (isPlaying) floatArrayOf(0.8f, 0.5f, 1f) else floatArrayOf(0.35f, 0.35f, 0.35f)
        fractions.forEachIndexed { index, fraction ->
            val barHeight = size.height * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(index * barWidth * 1.66f, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

// ---------------------------------------------------------------- Empty and loading

@Composable
internal fun MeloEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: IconType = IconType.Note,
    actions: @Composable () -> Unit = {},
) {
    val palette = LocalMeloPalette.current
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = MeloSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MeloIcon(icon, Modifier.size(32.dp), palette.muted)
        Text(
            title,
            modifier = Modifier.padding(top = MeloSpacing.md),
            color = palette.foreground,
            style = MeloType.Section,
            textAlign = TextAlign.Center,
        )
        Text(
            body,
            modifier = Modifier.padding(top = MeloSpacing.xs, bottom = MeloSpacing.lg),
            color = palette.muted,
            style = MeloType.Body,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm)) { actions() }
    }
}

/** Placeholder rows with the same geometry as [TrackRow]. One shared alpha pulse, draw phase only. */
@Composable
internal fun SkeletonRows(count: Int, modifier: Modifier = Modifier) {
    val fill = LocalMeloPalette.current.surfaceVariant
    val pulse = rememberInfiniteTransition(label = "skeleton pulse").animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeleton alpha",
    )
    Column(modifier.fillMaxWidth().graphicsLayer { alpha = pulse.value }) {
        repeat(count) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(MeloRadius.sm)).background(fill))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(0.65f).height(13.dp).clip(CircleShape).background(fill))
                    Spacer(Modifier.height(MeloSpacing.sm))
                    Box(Modifier.fillMaxWidth(0.4f).height(11.dp).clip(CircleShape).background(fill))
                }
            }
        }
    }
}
