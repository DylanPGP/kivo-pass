package app.kivo.pass.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kivo.pass.AppViewModel
import app.kivo.pass.BiometricHelper
import app.kivo.pass.Screen
import app.kivo.pass.crypto.AccessManager.Mode
import app.kivo.pass.data.PasswordTools
import app.kivo.pass.data.tr

// ---------------------------------------------------------------- Bienvenida

@Composable
fun WelcomeScreen(vm: AppViewModel) {
    val activity = rememberActivity()
    Column(
        Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        KivoLogo(190.dp)
        Spacer(Modifier.height(10.dp))
        KivoWordmark(66.sp)
        Spacer(Modifier.height(30.dp))
        Text(
            buildAnnotatedString {
                append(tr("Bienvenido a ", "Welcome to "))
                withStyle(SpanStyle(color = KC.Cyan, fontWeight = FontWeight.Bold)) { append("Kivo") }
            },
            color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(10.dp))
        Text(tr("Seguro. Simple. Rápido.", "Secure. Simple. Fast."), color = KC.Mist, fontSize = 22.sp)
        Spacer(Modifier.weight(1.3f))
        GradientButton(tr("Ingresar", "Enter"), Icons.Outlined.Lock, { vm.startLogin(false, activity) })
        Spacer(Modifier.height(18.dp))
        OutlineGradientButton(tr("Auditar", "Audit"), Icons.Outlined.VerifiedUser, { vm.startLogin(true, activity) })
        Spacer(Modifier.height(32.dp))
    }
}

// ---------------------------------------------------------------- Seguridad de acceso

@Composable
private fun OptionCard(
    selected: Boolean,
    enabled: Boolean,
    title: String,
    l1: String,
    l2: String,
    modifier: Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .height(172.dp)
            .clip(shape)
            .background(KC.Surface)
            .then(
                if (selected) Modifier.border(2.dp, KivoGradient, shape) else Modifier.border(1.dp, KC.Line, shape)
            )
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.height(48.dp), contentAlignment = Alignment.CenterStart) { icon() }
            Spacer(Modifier.height(6.dp))
            Text(title, color = if (enabled) Color.White else KC.Mist, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Text(l1, color = KC.Mist, fontSize = 14.sp, lineHeight = 18.sp)
            Text(l2, color = KC.Mist.copy(alpha = 0.8f), fontSize = 14.sp, lineHeight = 18.sp)
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(14.dp).size(28.dp).clip(CircleShape)
                .then(if (selected) Modifier.background(KC.Blue) else Modifier.border(2.dp, KC.Line, CircleShape)),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun PatternGlyph() {
    Canvas(Modifier.size(46.dp)) {
        val cell = size.width / 3f
        fun c(i: Int) = Offset((i % 3 + 0.5f) * cell, (i / 3 + 0.5f) * cell)
        val path = listOf(6, 4, 2)
        for (k in 0 until path.size - 1) drawLine(KC.Cyan, c(path[k]), c(path[k + 1]), 3.dp.toPx(), StrokeCap.Round)
        for (i in 0..8) {
            val on = i in path
            drawCircle(if (on) KC.Cyan else KC.Mist, if (on) 4.5.dp.toPx() else 3.5.dp.toPx(), c(i))
        }
    }
}

@Composable
fun AccessSelectScreen(vm: AppViewModel, changing: Boolean) {
    val activity = rememberActivity()
    var selected by remember { mutableStateOf(Mode.QUICK.name) }
    val mode = Mode.valueOf(selected)
    val bioOk = remember { BiometricHelper.available(activity) }

    fun select(m: Mode) {
        if (m == Mode.BIOMETRIC && !bioOk) {
            vm.toast = tr("Configura una huella o un rostro en tu teléfono primero", "Set up a fingerprint or face on your phone first")
            return
        }
        selected = m.name
    }

    fun proceed() {
        when (mode) {
            Mode.QUICK -> if (changing) vm.changeAccess(Mode.QUICK, null, null) else vm.createVault(Mode.QUICK, null)
            Mode.PATTERN, Mode.PASSWORD -> vm.push(Screen.SetSecret(mode, changing))
            Mode.BIOMETRIC -> {
                val cipher = try {
                    vm.access.biometricEncryptCipher()
                } catch (e: Exception) {
                    vm.toast = tr("No se pudo preparar la biometría", "Could not prepare biometrics"); return
                }
                BiometricHelper.authenticate(
                    activity, tr("Activar biometría", "Enable biometrics"),
                    tr("Confirma tu huella o rostro", "Confirm your fingerprint or face"), cipher,
                    onSuccess = { c -> if (changing) vm.changeAccess(Mode.BIOMETRIC, null, c) else vm.createVaultBiometric(c) },
                    onError = { vm.toast = it },
                )
            }
        }
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack, tr("Volver", "Back"), tint = Color.White,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable { vm.pop() }.padding(10.dp),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            KivoLogo(54.dp)
            Spacer(Modifier.size(8.dp))
            KivoWordmark(46.sp)
        }
        Spacer(Modifier.height(26.dp))
        Text(
            tr("Seguridad de acceso", "Access security"),
            color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            tr("Elegí cómo querés proteger tu cuenta.", "Choose how to protect your account."),
            color = KC.Mist, fontSize = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Text(
            tr("Podrás cambiarlo más adelante desde configuración.", "You can change it later in settings."),
            color = KC.Mist.copy(alpha = 0.7f), fontSize = 16.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OptionCard(
                mode == Mode.QUICK, true, tr("Acceso rápido", "Quick access"),
                tr("Sin contraseña", "No password"), tr("Inicio inmediato y seguro.", "Instant and secure start."),
                Modifier.weight(1f), { select(Mode.QUICK) },
            ) { Icon(Icons.Outlined.Lock, null, tint = Color(0xFFCBD7FF), modifier = Modifier.size(42.dp)) }
            OptionCard(
                mode == Mode.PATTERN, true, tr("Patrón", "Pattern"),
                tr("Dibujo personalizado", "Custom drawing"), tr("Nivel medio de seguridad.", "Medium security level."),
                Modifier.weight(1f), { select(Mode.PATTERN) },
            ) { PatternGlyph() }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OptionCard(
                mode == Mode.PASSWORD, true, tr("Contraseña", "Password"),
                tr("Letras, números y símbolos", "Letters, numbers and symbols"), tr("Mayor control de acceso.", "Stronger access control."),
                Modifier.weight(1f), { select(Mode.PASSWORD) },
            ) {
                Box(
                    Modifier.size(width = 64.dp, height = 34.dp).border(2.dp, KC.Mist, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text("✱ ✱ ✱", color = KC.Blue, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }
            OptionCard(
                mode == Mode.BIOMETRIC, bioOk, tr("Biometría", "Biometrics"),
                tr("Huella o reconocimiento facial", "Fingerprint or face recognition"),
                tr("Máxima seguridad y comodidad.", "Top security and comfort."),
                Modifier.weight(1f), { select(Mode.BIOMETRIC) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Fingerprint, null, tint = KC.Cyan, modifier = Modifier.size(42.dp))
                    Icon(Icons.Outlined.Face, null, tint = Color.White, modifier = Modifier.size(38.dp))
                }
            }
        }
        val note = when (mode) {
            Mode.QUICK -> tr(
                "Cualquiera que use tu teléfono desbloqueado podrá abrir Kivo.",
                "Anyone using your unlocked phone will be able to open Kivo."
            )
            Mode.BIOMETRIC -> tr(
                "Si cambias tus huellas o rostro, la clave se invalida. Haz una copia de seguridad cifrada.",
                "If your fingerprints or face change, the key is invalidated. Make an encrypted backup."
            )
            else -> ""
        }
        Text(note, color = KC.Amber, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, start = 4.dp, end = 4.dp))
        Spacer(Modifier.weight(1f))
        GradientButton(tr("Continuar", "Continue"), Icons.Outlined.Lock, { proceed() }, enabled = !vm.busy)
        Spacer(Modifier.height(20.dp))
    }
}

// ---------------------------------------------------------------- Patrón

@Composable
fun PatternPad(
    onComplete: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    error: Boolean = false,
    resetKey: Any = 0,
) {
    val nodes = remember(resetKey) { mutableStateListOf<Int>() }
    var pointer by remember(resetKey) { mutableStateOf<Offset?>(null) }

    fun hit(o: Offset, w: Float): Int? {
        val cell = w / 3f
        for (i in 0..8) {
            val c = Offset((i % 3 + 0.5f) * cell, (i / 3 + 0.5f) * cell)
            if ((o - c).getDistance() < cell * 0.3f) return i
        }
        return null
    }

    val lineColor = if (error) KC.Danger else KC.Cyan
    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(28.dp))
            .background(KC.Surface)
            .border(1.dp, KC.Line, RoundedCornerShape(28.dp))
            .pointerInput(resetKey) {
                detectDragGestures(
                    onDragStart = { o ->
                        nodes.clear(); pointer = o
                        hit(o, size.width.toFloat())?.let { nodes.add(it) }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        pointer = change.position
                        hit(change.position, size.width.toFloat())?.let { if (it !in nodes) nodes.add(it) }
                    },
                    onDragEnd = { pointer = null; if (nodes.isNotEmpty()) onComplete(nodes.toList()) },
                    onDragCancel = { pointer = null; nodes.clear() },
                )
            },
    ) {
        val cell = size.width / 3f
        fun c(i: Int) = Offset((i % 3 + 0.5f) * cell, (i / 3 + 0.5f) * cell)
        for (k in 0 until nodes.size - 1) drawLine(lineColor, c(nodes[k]), c(nodes[k + 1]), 6.dp.toPx(), StrokeCap.Round)
        val p = pointer
        if (p != null && nodes.isNotEmpty()) drawLine(lineColor.copy(alpha = 0.6f), c(nodes.last()), p, 6.dp.toPx(), StrokeCap.Round)
        for (i in 0..8) {
            val on = i in nodes
            if (on) drawCircle(lineColor.copy(alpha = 0.22f), 26.dp.toPx(), c(i))
            drawCircle(if (on) lineColor else KC.Mist, if (on) 10.dp.toPx() else 8.dp.toPx(), c(i))
        }
    }
}

fun patternSecret(nodes: List<Int>): ByteArray = ("pattern:" + nodes.joinToString("-")).toByteArray(Charsets.UTF_8)

@Composable
private fun FixedPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconCircle(Icons.AutoMirrored.Filled.ArrowBack, tr("Volver", "Back"), onBack)
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            content()
        }
    }
}

// ---------------------------------------------------------------- Crear contraseña / patrón

@Composable
fun SetSecretScreen(vm: AppViewModel, mode: Mode, changing: Boolean) {
    if (mode == Mode.PASSWORD) {
        var pw by remember { mutableStateOf("") }
        var pw2 by remember { mutableStateOf("") }
        val valid = pw.length >= 8 && pw == pw2
        fun submit() {
            if (!valid || vm.busy) return
            val bytes = pw.toByteArray(Charsets.UTF_8)
            if (changing) vm.changeAccess(Mode.PASSWORD, bytes, null) else vm.createVault(Mode.PASSWORD, bytes)
        }
        FixedPage(tr("Crea tu contraseña", "Create your password"), { vm.pop() }) {
            Text(
                tr(
                    "Mínimo 8 caracteres. No se puede recuperar si la olvidas: nadie más la conoce.",
                    "At least 8 characters. It can't be recovered if you forget it: nobody else has it."
                ),
                color = KC.Mist, fontSize = 15.sp,
            )
            KivoField(tr("Contraseña", "Password"), pw, { pw = it }, secret = true)
            StrengthBar(PasswordTools.strength(pw))
            KivoField(
                tr("Repetir contraseña", "Repeat password"), pw2, { pw2 = it }, secret = true,
                supporting = if (pw2.isNotEmpty() && pw != pw2) tr("No coinciden", "They don't match") else null,
            )
            Spacer(Modifier.weight(1f))
            GradientButton(
                if (vm.busy) tr("Protegiendo…", "Securing…") else tr("Guardar", "Save"),
                Icons.Outlined.Lock, { submit() }, enabled = valid && !vm.busy,
            )
            Spacer(Modifier.height(8.dp))
        }
    } else {
        var first by remember { mutableStateOf<List<Int>?>(null) }
        var error by remember { mutableStateOf<String?>(null) }
        var reset by remember { mutableStateOf(0) }
        FixedPage(tr("Dibuja tu patrón", "Draw your pattern"), { vm.pop() }) {
            Text(
                if (first == null) tr("Une al menos 4 puntos.", "Connect at least 4 dots.")
                else tr("Dibújalo otra vez para confirmar.", "Draw it again to confirm."),
                color = KC.Mist, fontSize = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            PatternPad(
                onComplete = { nodes ->
                    val f = first
                    if (nodes.size < 4) { error = tr("Usa al menos 4 puntos", "Use at least 4 dots"); reset++ }
                    else if (f == null) { first = nodes; error = null; reset++ }
                    else if (f == nodes) {
                        val bytes = patternSecret(nodes)
                        if (changing) vm.changeAccess(Mode.PATTERN, bytes, null) else vm.createVault(Mode.PATTERN, bytes)
                    } else { first = null; error = tr("No coincide, empieza de nuevo", "It doesn't match, start over"); reset++ }
                },
                error = error != null, resetKey = reset,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
            Text(error ?: "", color = KC.Danger, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (vm.busy) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = KC.Cyan) }
        }
    }
}

// ---------------------------------------------------------------- Desbloquear

@Composable
fun UnlockScreen(vm: AppViewModel) {
    val mode = remember { vm.access.mode() }
    if (mode == Mode.PATTERN) {
        var reset by remember { mutableStateOf(0) }
        FixedPage(tr("Desbloquear", "Unlock"), { vm.pop() }) {
            Text(tr("Dibuja tu patrón", "Draw your pattern"), color = KC.Mist, fontSize = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            PatternPad(
                onComplete = { nodes ->
                    if (nodes.size >= 4) vm.unlockSecret(patternSecret(nodes)) else vm.unlockError = tr("Usa al menos 4 puntos", "Use at least 4 dots")
                    reset++
                },
                error = vm.unlockError != null, resetKey = reset,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
            Text(vm.unlockError ?: "", color = KC.Danger, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (vm.busy) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = KC.Cyan) }
        }
    } else {
        var pw by remember { mutableStateOf("") }
        fun submit() { if (pw.isNotEmpty() && !vm.busy) { vm.unlockSecret(pw.toByteArray(Charsets.UTF_8)); pw = "" } }
        FixedPage(tr("Desbloquear", "Unlock"), { vm.pop() }) {
            KivoField(
                tr("Contraseña", "Password"), pw, { pw = it }, secret = true,
                supporting = vm.unlockError,
            )
            Spacer(Modifier.weight(1f))
            GradientButton(
                if (vm.busy) tr("Verificando…", "Verifying…") else tr("Desbloquear", "Unlock"),
                Icons.Outlined.Lock, { submit() }, enabled = pw.isNotEmpty() && !vm.busy,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
