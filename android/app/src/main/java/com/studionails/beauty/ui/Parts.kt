package com.studionails.beauty.ui

import android.util.Base64
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StudioPhoto(name: String, modifier: Modifier = Modifier, description: String? = null) {
    val context = LocalContext.current
    val bitmap = remember(name) {
        try {
            when {
                name.startsWith("data:image") -> {
                    val b64 = name.substringAfter("base64,", name)
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
                name.startsWith("file:") -> {
                    val rel = name.removePrefix("file:")
                    val file = if (rel.contains("/")) java.io.File(context.filesDir, rel)
                    else java.io.File(context.filesDir, "services/$rel")
                    android.graphics.BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                }
                else -> context.assets.open("studio/$name").use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }
    if (bitmap != null) {
        Image(bitmap, description, modifier.clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.clip(RoundedCornerShape(16.dp)).background(Peach), contentAlignment = Alignment.Center) {
            Text(description ?: "Foto", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 14.sp)
        }
    }
}

/** Campo de teléfono Cuba: el +53 es fijo; el usuario escribe solo 8 dígitos. */
@Composable
fun CubaPhoneField(value: String, onLocalDigits: (String) -> Unit, label: String = "Teléfono") {
    val local = value.filter { it.isDigit() }.take(8)
    OutlinedTextField(
        value = local,
        onValueChange = { raw ->
            onLocalDigits(raw.filter { it.isDigit() }.take(8))
        },
        label = { Text(label) },
        prefix = {
            Text("+53  ", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 18.sp)
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = LocalAppFont.current, fontSize = 18.sp, color = LocalAppInk.current),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        colors = fieldColors(),
        placeholder = { Text("xxxxxxxx", color = Faint, fontFamily = LocalAppFont.current) },
    )
}

@Composable
fun PaperField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = LocalAppFont.current, fontSize = 18.sp, color = LocalAppInk.current),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        colors = fieldColors(),
    )
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent,
    unfocusedBorderColor = Line,
    focusedContainerColor = Card,
    unfocusedContainerColor = Card,
    focusedTextColor = LocalAppInk.current,
    unfocusedTextColor = LocalAppInk.current,
    cursorColor = Accent,
    focusedLabelColor = LocalAppSoft.current,
    unfocusedLabelColor = LocalAppSoft.current,
)

private val MaterialBody = androidx.compose.ui.text.TextStyle(fontFamily = LocalAppFont.current, fontSize = 18.sp, color = LocalAppInk.current)

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateDpAsState(if (pressed && enabled) 2.dp else 12.dp, label = "depth")
    val y by animateDpAsState(if (pressed && enabled) 4.dp else 0.dp, label = "pressY")
    val scale by animateFloatAsState(if (pressed && enabled) 0.96f else 1f, label = "scale")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .offset(y = y)
            .shadow(
                depth,
                RoundedCornerShape(28.dp),
                ambientColor = NeonBlue.copy(alpha = 0.45f),
                spotColor = NeonCyan.copy(alpha = 0.55f),
            )
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        if (enabled) Color(0xFF2A3A8A).copy(alpha = 0.85f) else Line.copy(alpha = 0.4f),
                        if (enabled) Color(0xFF5B3A9A).copy(alpha = 0.75f) else Line.copy(alpha = 0.35f),
                        if (enabled) Color(0xFF1E6AA8).copy(alpha = 0.85f) else Line.copy(alpha = 0.4f),
                    )
                )
            )
            .border(
                BorderStroke(
                    1.5.dp,
                    Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.9f), NeonBlue, NeonPink.copy(alpha = 0.7f), NeonCyan.copy(alpha = 0.9f))),
                ),
                RoundedCornerShape(28.dp),
            )
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.06f), Color.Transparent)
                    )
                )
        )
        Text(
            text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = LocalAppFont.current,
            color = if (enabled) OnAccent else Soft,
        )
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateDpAsState(if (pressed) 2.dp else 8.dp, label = "gdepth")
    val y by animateDpAsState(if (pressed) 3.dp else 0.dp, label = "gy")
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "gs")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .offset(y = y)
            .shadow(depth, RoundedCornerShape(28.dp), ambientColor = NeonBlue.copy(alpha = 0.3f), spotColor = NeonCyan.copy(alpha = 0.35f))
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.14f), Color(0xFF1A2148).copy(alpha = 0.55f))
                )
            )
            .border(
                BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.7f), NeonBlue.copy(alpha = 0.8f), NeonPink.copy(alpha = 0.5f)))),
                RoundedCornerShape(28.dp),
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current, color = LocalAppInk.current)
    }
}

@Composable
fun ScreenTitle(title: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(onClick = onBack)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver", tint = LocalAppSoft.current)
            Text(" Volver", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 16.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
    }
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(100))
            .background(if (selected) Ink else Card)
            .border(1.dp, if (selected) Ink else Line, RoundedCornerShape(100))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        color = if (selected) Paper else LocalAppInk.current,
        fontFamily = LocalAppFont.current,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    )
}

@Composable
fun IconAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(100)).background(Card).border(1.dp, Line, RoundedCornerShape(100))) {
        Icon(icon, contentDescription = label, tint = Ink)
    }
}

@Composable
fun SectionGap() {
    Spacer(Modifier.height(8.dp))
}

@Composable
fun Stack(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}
