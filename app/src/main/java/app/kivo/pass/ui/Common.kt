package app.kivo.pass.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kivo.pass.AppViewModel
import app.kivo.pass.R
import app.kivo.pass.data.Clip
import app.kivo.pass.data.Favicons
import app.kivo.pass.data.Hosts
import app.kivo.pass.data.tr

@Composable
fun KivoLogo(width: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_kivo_logo),
        contentDescription = "Kivo",
        modifier = modifier.width(width).aspectRatio(410f / 344f),
    )
}

/** "Kivo" con la i sin punto y el punto cian dibujado encima, como en el logotipo. */
@Composable
fun KivoWordmark(size: TextUnit, modifier: Modifier = Modifier) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val px = with(LocalDensity.current) { size.toPx() }
    Text(
        "Kıvo",
        color = Color.White,
        fontSize = size,
        fontWeight = FontWeight.Bold,
        onTextLayout = { layout = it },
        modifier = modifier.drawWithContent {
            drawContent()
            layout?.let { l ->
                val b = l.getBoundingBox(1)
                val baseline = l.getLineBaseline(0)
                drawCircle(KC.Cyan, radius = px * 0.075f, center = Offset(b.center.x, baseline - px * 0.69f))
            }
        },
    )
}

@Composable
fun GradientButton(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(60.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(50))
            .background(KivoGradient)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
            Text(text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun OutlineGradientButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(50))
            .border(BorderStroke(1.5.dp, KivoGradient), RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
            Text(text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun IconCircle(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Color.White) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(KC.Surface)
            .border(1.dp, KC.Line, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(24.dp)) }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(KC.Surface)
            .border(1.dp, KC.Line, RoundedCornerShape(18.dp))
            .padding(5.dp),
    ) {
        options.forEachIndexed { i, label ->
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (i == selected) KC.Segment else Color.Transparent)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (i == selected) Color.White else KC.Mist, fontSize = 17.sp)
            }
        }
    }
}

@Composable
fun SearchBar(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 18.sp),
        cursorBrush = SolidColor(KC.Cyan),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(KC.Surface)
                    .border(1.dp, KC.Line, RoundedCornerShape(28.dp))
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = KC.Mist)
                Box(Modifier.weight(1f).padding(start = 12.dp)) {
                    if (value.isEmpty()) Text(tr("Buscar", "Search"), color = KC.Mist.copy(alpha = 0.6f), fontSize = 18.sp)
                    inner()
                }
                if (value.isNotEmpty()) {
                    Icon(Icons.Outlined.Close, tr("Borrar", "Clear"), tint = KC.Mist, modifier = Modifier.clickable { onChange("") })
                }
            }
        },
    )
}

@Composable
fun KivoField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    secret: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    trailing: (@Composable () -> Unit)? = null,
    supporting: String? = null,
) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines,
        visualTransformation = if (secret && !show) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret && !show) KeyboardType.Password else keyboard),
        trailingIcon = when {
            secret -> ({
                IconButton(onClick = { show = !show }) {
                    Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, tr("Mostrar", "Show"), tint = KC.Mist)
                }
            })
            trailing != null -> trailing
            else -> null
        },
        supportingText = supporting?.let { s -> { Text(s) } },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = KC.Cyan,
            unfocusedBorderColor = KC.Line,
            focusedContainerColor = KC.Surface,
            unfocusedContainerColor = KC.Surface,
            cursorColor = KC.Cyan,
            focusedLabelColor = KC.Cyan,
            unfocusedLabelColor = KC.Mist,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedSupportingTextColor = KC.Mist,
            unfocusedSupportingTextColor = KC.Mist,
        ),
    )
}

/** Pantalla secundaria: barra con volver + título y contenido desplazable. */
@Composable
fun Page(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconCircle(Icons.AutoMirrored.Filled.ArrowBack, tr("Volver", "Back"), onBack)
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
            actions()
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
fun rememberCopier(vm: AppViewModel): (String, String) -> Unit {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    return remember(vm) {
        val f: (String, String) -> Unit = { label, text ->
            Clip.copy(ctx, label, text, vm.settings.clipClearSec)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            vm.toast = tr("$label copiado", "$label copied")
        }
        f
    }
}

@Composable
fun DetailField(
    label: String,
    value: String,
    onCopy: (() -> Unit)?,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    mono: Boolean = false,
    extra: (@Composable () -> Unit)? = null,
) {
    var shown by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(KC.Surface)
            .border(1.dp, KC.Line, RoundedCornerShape(18.dp))
            .padding(start = 18.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = KC.Mist, fontSize = 13.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (secret && !shown) "•".repeat(minOf(maxOf(value.length, 8), 18)) else value.ifEmpty { "—" },
                color = Color.White,
                fontSize = 17.sp,
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            )
        }
        extra?.invoke()
        if (secret) IconButton(onClick = { shown = !shown }) {
            Icon(if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, tr("Ver", "Reveal"), tint = KC.Mist)
        }
        if (onCopy != null && value.isNotEmpty()) IconButton(onClick = onCopy) {
            Icon(Icons.Outlined.ContentCopy, tr("Copiar", "Copy"), tint = KC.Cyan)
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KC.SurfaceHi,
        title = { Text(title, color = Color.White) },
        text = { Text(text, color = KC.Mist) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = KC.Danger) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel"), color = KC.Mist) } },
    )
}

@Composable
fun StrengthBar(score: Int, modifier: Modifier = Modifier) {
    val color = when (score) { 0, 1 -> KC.Danger; 2 -> KC.Amber; else -> KC.Ok }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..4) {
            Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i <= score) color else KC.Line))
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(top = 72.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = KC.Line.copy(alpha = 1f).let { KC.Mist.copy(alpha = 0.5f) }, modifier = Modifier.size(52.dp))
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Text(text, color = KC.Mist, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

/** Icono del sitio (si está activado en ajustes y hay URL) o inicial con degradado. */
@Composable
fun SiteIcon(url: String, name: String, enabled: Boolean, size: Dp = 46.dp, modifier: Modifier = Modifier) {
    val host = if (enabled) Hosts.host(url) else null
    val bmp: Bitmap? by produceState<Bitmap?>(initialValue = null, host) {
        value = if (host != null) Favicons.load(host) else null
    }
    val shape = RoundedCornerShape(14.dp)
    val b = bmp
    if (b != null) {
        Box(modifier.size(size).clip(shape).background(Color.White), contentAlignment = Alignment.Center) {
            Image(b.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.size(size - 12.dp))
        }
    } else {
        Box(
            modifier.size(size).clip(shape).background(KC.SurfaceHi).border(1.dp, KC.Line, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                (name.trim().firstOrNull() ?: '•').uppercaseChar().toString(),
                color = KC.Cyan, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}
