@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.liquidtodo.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class AppTheme(val name: String, val bg: List<Color>, val blobs: List<Color>)

val APP_THEMES = listOf(
    AppTheme("Aurora", listOf(Color(0xFF0B1B4D), Color(0xFF3A1C71), Color(0xFF0F3D6E)), listOf(Color(0xFF38BDF8), Color(0xFFC084FC), Color(0xFF22D3EE))),
    AppTheme("Tramonto", listOf(Color(0xFF3B0F2E), Color(0xFF8A2F3C), Color(0xFF4A1D5C)), listOf(Color(0xFFFB923C), Color(0xFFF472B6), Color(0xFFFACC15))),
    AppTheme("Oceano", listOf(Color(0xFF021B2B), Color(0xFF0B4F6C), Color(0xFF053B50)), listOf(Color(0xFF2DD4BF), Color(0xFF38BDF8), Color(0xFF34D399))),
    AppTheme("Foresta", listOf(Color(0xFF06231A), Color(0xFF14532D), Color(0xFF0B3B34)), listOf(Color(0xFF4ADE80), Color(0xFFA3E635), Color(0xFF2DD4BF))),
    AppTheme("Rosa", listOf(Color(0xFF2A0A24), Color(0xFF6B1B55), Color(0xFF3A1257)), listOf(Color(0xFFF472B6), Color(0xFFA78BFA), Color(0xFFFB7185))),
    AppTheme("Grafite", listOf(Color(0xFF0B0D12), Color(0xFF1C2230), Color(0xFF12151D)), listOf(Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFF6366F1)))
)

@Composable
fun LiquidBackground(theme: AppTheme, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(theme.bg))) {
        val t = rememberInfiniteTransition(label = "bg")
        val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "a")
        val b by t.animateFloat(1f, 0f, infiniteRepeatable(tween(19000, easing = LinearEasing), RepeatMode.Reverse), label = "b")
        Box(Modifier.fillMaxSize().blur(70.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(theme.blobs[0].copy(alpha = .75f), size.minDimension * .42f, Offset(w * (.1f + .6f * a), h * (.10f + .25f * b)))
                drawCircle(theme.blobs[1].copy(alpha = .70f), size.minDimension * .50f, Offset(w * (.9f - .6f * a), h * (.55f + .2f * a)))
                drawCircle(theme.blobs[2].copy(alpha = .60f), size.minDimension * .38f, Offset(w * (.2f + .5f * b), h * (.95f - .25f * b)))
            }
        }
        content()
    }
}

@Composable
fun Glass(
    modifier: Modifier = Modifier,
    radius: Dp = 26.dp,
    tint: Color = Color.White,
    strength: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = .26f * strength), tint.copy(alpha = .09f * strength))))
            .border(
                1.2.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = .75f), Color.White.copy(alpha = .08f), Color.White.copy(alpha = .35f))),
                shape
            ),
        content = content
    )
}

fun Modifier.bouncyClick(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(
        if (pressed) .92f else 1f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press"
    )
    this.graphicsLayer { scaleX = sc; scaleY = sc }.clickable(interactionSource = src, indication = null, onClick = onClick)
}

@Composable
fun IconChip(icon: String, color: Color, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(color.copy(alpha = .60f), color.copy(alpha = .18f))))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .85f), color.copy(alpha = .2f))), CircleShape),
        contentAlignment = Alignment.Center
    ) { Text(icon, fontSize = (size.value * .48f).sp) }
}

@Composable
fun CheckCircle(done: Boolean, color: Color, onClick: () -> Unit) {
    val fill by animateDpAsState(
        if (done) 30.dp else 0.dp,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "fill"
    )
    Box(Modifier.size(38.dp).bouncyClick(onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = .12f))
                .border(1.5.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .9f), color.copy(alpha = .4f))), CircleShape)
        )
        Box(Modifier.size(fill.coerceAtLeast(0.dp)).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            if (fill > 14.dp) Text("✓", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun GChip(text: String, selected: Boolean, accent: Color = Color.White, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val bg by animateColorAsState(if (selected) accent.copy(alpha = .38f) else Color.White.copy(alpha = .08f), label = "chip")
    Box(
        Modifier.bouncyClick(onClick).clip(shape).background(bg)
            .border(1.dp, Color.White.copy(alpha = if (selected) .7f else .22f), shape)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
fun GButton(text: String, modifier: Modifier = Modifier, primary: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val brush = if (primary) Brush.linearGradient(listOf(Color(0xCC60A5FA), Color(0xCCA78BFA)))
    else Brush.linearGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .06f)))
    Box(
        modifier.bouncyClick(onClick).clip(shape).background(brush)
            .border(1.dp, Color.White.copy(alpha = .5f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}

@Composable
fun GField(value: String, onChange: (String) -> Unit, label: String) {
    TextField(
        value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.White.copy(alpha = .12f), unfocusedContainerColor = Color.White.copy(alpha = .08f),
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
            focusedLabelColor = Color.White.copy(alpha = .8f), unfocusedLabelColor = Color.White.copy(alpha = .6f)
        )
    )
}

@Composable
fun Lbl(t: String) = Text(t, color = Color.White.copy(alpha = .65f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

@Composable
fun DialogCard(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(30.dp)
        Column(
            Modifier.padding(14.dp).fillMaxWidth().heightIn(max = 660.dp).clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xF2222B4A), Color(0xF2141A33))))
                .border(1.2.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .7f), Color.White.copy(alpha = .06f), Color.White.copy(alpha = .3f))), shape)
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun Ring(frac: Float, box: Dp, label: String) {
    val a = remember { Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(frac) { a.animateTo(frac, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    Box(Modifier.size(box), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = size.minDimension * .14f
            val tl = Offset(sw / 2, sw / 2)
            val sz = Size(size.width - sw, size.height - sw)
            drawArc(Color.White.copy(alpha = .16f), 0f, 360f, false, tl, sz, style = Stroke(sw))
            drawArc(
                Brush.linearGradient(listOf(Color(0xFF60A5FA), Color(0xFFA78BFA), Color(0xFFF472B6))),
                -90f, 360f * a.value.coerceIn(0f, 1.02f), false, tl, sz,
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (box.value * .24f).sp)
    }
}
