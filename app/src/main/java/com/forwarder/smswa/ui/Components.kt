package com.forwarder.smswa.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

/** Ease used for all UI transitions: fast start, gentle settle. */
val RelayEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * A counter that changes whenever any of the given SharedPreferences files change, or the
 * screen resumes (so permission changes made in system settings show up on return).
 */
@Composable
fun rememberDataVersion(vararg prefsNames: String): Int {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(*prefsNames) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version++ }
        val prefs = prefsNames.map { context.getSharedPreferences(it, Context.MODE_PRIVATE) }
        prefs.forEach { it.registerOnSharedPreferenceChangeListener(listener) }
        onDispose { prefs.forEach { it.unregisterOnSharedPreferenceChangeListener(listener) } }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) version++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return version
}

/** Scales to 0.96 while pressed. */
@Composable
private fun pressScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f, tween(140, easing = RelayEase), label = "press"
    )
    return scale
}

private val ButtonShape = RoundedCornerShape(16.dp)

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressScale(source)
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        shape = ButtonShape,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color? = null,
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressScale(source)
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        shape = ButtonShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = container ?: MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color? = null) {
    val source = remember { MutableInteractionSource() }
    val scale = pressScale(source)
    TextButton(
        onClick = onClick,
        interactionSource = source,
        modifier = modifier
            .heightIn(min = 44.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = color ?: MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Fades and lifts its content in when [visible] becomes true, after [index] × 70 ms, so a
 * screen's parts arrive in reading order. Shown at rest when motion is reduced.
 */
@Composable
fun Reveal(visible: Boolean, index: Int, content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(visible) {
        if (reduce) return@LaunchedEffect
        if (visible) {
            delay(index * 70L)
            progress.animateTo(1f, tween(460, easing = RelayEase))
        } else {
            progress.snapTo(0f)
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 20.dp.toPx()
        }
    ) { content() }
}

/** Round status mark; the tick pops in (scale 0.25 → 1, fade) when [done] turns true. */
@Composable
fun StatusMark(done: Boolean, pendingColor: Color, modifier: Modifier = Modifier) {
    val r = Relay.colors
    AnimatedContent(
        targetState = done,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 1f, stiffness = 500f), initialScale = 0.25f))
                .togetherWith(fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.25f))
        },
        contentAlignment = Alignment.Center,
        label = "mark",
        modifier = modifier.size(28.dp),
    ) { isDone ->
        if (isDone) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(r.wa),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            }
        } else {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(pendingColor))
            }
        }
    }
}

/** One row of the setup checklist. */
@Composable
fun SetupRow(
    title: String,
    detail: String,
    done: Boolean,
    action: String?,
    onAction: () -> Unit,
    optional: Boolean = false,
    help: Pair<String, () -> Unit>? = null,
    helpDetail: String? = null,
    buttonContainer: Color? = null,
) {
    val r = Relay.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        StatusMark(done, pendingColor = if (optional) r.line else r.sms, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.padding(top = 2.dp))
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = r.muted)
            if (!done && action != null) {
                Spacer(Modifier.padding(top = 8.dp))
                SecondaryButton(action, onAction, container = buttonContainer)
                if (help != null && helpDetail != null) {
                    Spacer(Modifier.padding(top = 10.dp))
                    Text(helpDetail, style = MaterialTheme.typography.bodyMedium, color = r.muted)
                    // Pull left by the text button's inner padding so the label lines up with the text.
                    QuietButton(help.first, help.second, modifier = Modifier.offset(x = (-12).dp))
                }
            }
        }
    }
}

/** Dots showing progress through a sequence; the current one stretches into a pill. */
@Composable
fun StepDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val r = Relay.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateFloatAsState(if (i == current) 24f else 8f, tween(320, easing = RelayEase), label = "dot")
            Box(
                Modifier
                    .size(width = width.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(if (i <= current) r.wa else r.line)
            )
        }
    }
}

/** Lays out [content] left to right even in Urdu or Arabic, for phone numbers. */
@Composable
fun LeftToRight(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
        content = content,
    )
}

/** Text whose direction follows its own content: Urdu labels stay right-to-left inside [LeftToRight]. */
@Composable
fun AutoDirText(text: String) {
    Text(
        text,
        style = androidx.compose.material3.LocalTextStyle.current.merge(
            androidx.compose.ui.text.TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Content)
        ),
    )
}
