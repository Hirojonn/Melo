package com.hiro.melomelo

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Bordered surface card used across screens (one box per control group). */
@Composable
internal fun MeloCardBox(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalMeloPalette.current
    val shape = RoundedCornerShape(MeloRadius.lg)
    val pressSource = remember { MutableInteractionSource() }
    val surfaceBrush = remember(palette.surface, palette.background) {
        Brush.verticalGradient(
            listOf(
                palette.surface,
                palette.surface.mixedWith(palette.background, 0.32f),
            ),
        )
    }
    Column(
        modifier = modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.pressScale(pressSource) else Modifier)
            .clip(shape)
            .background(surfaceBrush)
            .border(1.dp, palette.rule.copy(alpha = 0.9f), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = pressSource, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(MeloSpacing.lg),
        content = content,
    )
}

/** Primary filled button (48dp touch target). */
@Composable
internal fun MeloPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalMeloPalette.current
    val pressSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(MeloRadius.pill)
    val fillBrush = remember {
        Brush.verticalGradient(listOf(Lime, LimeDeep))
    }
    Box(
        modifier = modifier.heightIn(min = 48.dp)
            .pressScale(pressSource)
            .shadow(if (enabled) 8.dp else 0.dp, shape, ambientColor = LimeDeep, spotColor = LimeDeep)
            .clip(shape)
            .background(
                if (enabled) fillBrush else Brush.verticalGradient(listOf(palette.rule, palette.rule)),
            )
            .border(1.dp, if (enabled) Color.White.copy(alpha = 0.35f) else Color.Transparent, shape)
            .clickable(interactionSource = pressSource, indication = null, enabled = enabled, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = text
            }
            .padding(horizontal = MeloSpacing.xl, vertical = MeloSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) Ink else palette.muted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = DmSans,
        )
    }
}

/** Bordered ghost button (48dp touch target). */
@Composable
internal fun MeloGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalMeloPalette.current
    val pressSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(MeloRadius.pill)
    val surfaceBrush = remember(palette.surface, palette.background) {
        Brush.verticalGradient(
            listOf(
                palette.surface,
                palette.surface.mixedWith(palette.background, 0.30f),
            ),
        )
    }
    Box(
        modifier = modifier.heightIn(min = 48.dp)
            .pressScale(pressSource)
            .clip(shape)
            .background(surfaceBrush)
            .border(1.dp, palette.rule.copy(alpha = 0.9f), shape)
            .clickable(interactionSource = pressSource, indication = null, enabled = enabled, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = text
            }
            .padding(horizontal = MeloSpacing.xl, vertical = MeloSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) palette.foreground else palette.muted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = DmSans,
        )
    }
}

/** Selectable chip used for sort/filter/preset rows. */
@Composable
internal fun MeloChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalMeloPalette.current
    val pressSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(MeloRadius.pill)
    val chipSpec = motionStandardTween<Color>(180)
    val bgTop by animateColorAsState(
        if (selected) palette.foreground else palette.surface,
        chipSpec,
        label = "chip bg top",
    )
    val bgBottom by animateColorAsState(
        if (selected) palette.foreground.copy(alpha = 0.88f) else palette.surface.mixedWith(palette.background, 0.28f),
        chipSpec,
        label = "chip bg bottom",
    )
    val borderColor by animateColorAsState(
        if (selected) palette.foreground.copy(alpha = 0.9f) else palette.rule.copy(alpha = 0.9f),
        chipSpec,
        label = "chip border",
    )
    val textColor by animateColorAsState(
        if (selected) palette.background else palette.foreground,
        chipSpec,
        label = "chip text",
    )
    val chipBrush = remember(bgTop, bgBottom) { Brush.verticalGradient(listOf(bgTop, bgBottom)) }
    Text(
        text,
        modifier = Modifier
            .pressScale(pressSource)
            .clip(shape)
            .background(chipBrush)
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = pressSource, indication = null, onClick = onClick)
            .padding(horizontal = MeloSpacing.lg, vertical = MeloSpacing.sm),
        color = textColor,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = DmSans,
    )
}

/** Section header consistent with the existing Settings/Search titles. */
@Composable
internal fun MeloSectionHeader(title: String, modifier: Modifier = Modifier) {
    val palette = LocalMeloPalette.current
    Text(
        title,
        modifier = modifier,
        color = palette.foreground,
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold,
        fontFamily = DmSans,
    )
}

/** Empty / error placeholder with a consistent message treatment. */
@Composable
internal fun MeloEmptyState(title: String, body: String? = null, modifier: Modifier = Modifier) {
    val palette = LocalMeloPalette.current
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = MeloSpacing.xl, horizontal = MeloSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            color = palette.foreground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = DmSans,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                body,
                modifier = Modifier.padding(top = MeloSpacing.sm),
                color = palette.muted,
                fontSize = 13.sp,
                fontFamily = DmSans,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Lightweight skeleton rows (single alpha animation, no gradients or
 * blur — cheap on Mali-G57). Static geometry, gentle opacity pulse.
 */
@Composable
internal fun SkeletonRows(count: Int = 3, modifier: Modifier = Modifier) {
    val palette = LocalMeloPalette.current
    val transition = rememberInfiniteTransition(label = "skeleton pulse")
    val pulsingAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeleton alpha",
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MeloSpacing.md)) {
        repeat(count) {
            Row(
                modifier = Modifier.fillMaxWidth().alpha(pulsingAlpha),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(MeloRadius.md))
                        .background(palette.surface),
                )
                Spacer(Modifier.size(MeloSpacing.lg))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier.fillMaxWidth(0.7f).height(14.dp)
                            .clip(RoundedCornerShape(MeloRadius.sm))
                            .background(palette.surface),
                    )
                    Spacer(Modifier.height(MeloSpacing.sm))
                    Box(
                        Modifier.fillMaxWidth(0.45f).height(11.dp)
                            .clip(RoundedCornerShape(MeloRadius.sm))
                            .background(palette.surface),
                    )
                }
            }
        }
    }
}
