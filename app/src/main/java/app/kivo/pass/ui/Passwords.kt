package app.kivo.pass.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kivo.pass.AppViewModel
import app.kivo.pass.Screen
import app.kivo.pass.data.Hosts
import app.kivo.pass.data.PasswordItem
import app.kivo.pass.data.PasswordTools
import app.kivo.pass.data.formatDateTime
import app.kivo.pass.data.tr
import app.kivo.pass.totp.Base32
import app.kivo.pass.totp.OtpAuth

// ------------------------------------------------------------------ Lista

@Composable
fun PasswordsTab(vm: AppViewModel) {
    val copy = rememberCopier(vm)
    val q = vm.query.trim().lowercase()
    val items = vm.data.passwords
        .filter { p ->
            (!vm.favOnly || p.favorite) && (q.isEmpty() ||
                p.title.lowercase().contains(q) || p.url.lowercase().contains(q) || p.username.lowercase().contains(q))
        }
        .sortedBy { it.title.lowercase() }

    if (items.isEmpty()) {
        EmptyState(
            Icons.Outlined.Lock,
            if (vm.data.passwords.isEmpty()) tr("Aún no hay contraseñas", "No passwords yet") else tr("Sin resultados", "No results"),
            if (vm.data.passwords.isEmpty()) tr("Toca + para guardar la primera.", "Tap + to save your first one.") else "",
        )
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!vm.settings.hintSeen) {
            item(key = "hint") {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(KC.SurfaceHi)
                        .border(1.dp, KC.Line, RoundedCornerShape(16.dp)).padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        tr(
                            "Desliza a la derecha para copiar el usuario, a la izquierda para copiar la contraseña, o toca para ver el detalle.",
                            "Swipe right to copy the username, left to copy the password, or tap to see details."
                        ),
                        color = KC.Mist, fontSize = 14.sp, modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { vm.settings.setHintSeen() }) { Icon(Icons.Outlined.Close, tr("Cerrar", "Close"), tint = KC.Mist) }
                }
            }
        }
        items(items, key = { it.id }) { p -> PasswordRow(vm, p, copy) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun PasswordRow(vm: AppViewModel, p: PasswordItem, copy: (String, String) -> Unit) {
    val cur by rememberUpdatedState(p)
    val user = tr("Usuario", "Username")
    val pass = tr("Contraseña", "Password")
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            when (v) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (cur.username.isNotEmpty()) copy(user, cur.username) else vm.toast = tr("Sin usuario guardado", "No username saved")
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (cur.password.isNotEmpty()) copy(pass, cur.password) else vm.toast = tr("Sin contraseña guardada", "No password saved")
                }
                else -> {}
            }
            false // la fila vuelve a su sitio
        },
    )
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Box {
        SwipeToDismissBox(
            state = state,
            modifier = Modifier.clip(RoundedCornerShape(20.dp)),
            backgroundContent = {
                SwipeBackground(state.dismissDirection, tr("Copiar usuario", "Copy username"), tr("Copiar contraseña", "Copy password"))
            },
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(KC.Surface)
                    .combinedClickable(onClick = { vm.push(Screen.PasswordDetail(p.id)) }, onLongClick = { menu = true })
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SiteIcon(p.url, p.title, vm.settings.siteIcons)
                Column(Modifier.weight(1f)) {
                    Text(p.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.username.ifEmpty { "—" }, color = KC.Mist, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (p.totp != null) Icon(Icons.Outlined.Timer, null, tint = KC.Cyan, modifier = Modifier.size(20.dp))
                if (p.favorite) Icon(Icons.Outlined.Star, null, tint = KC.Amber, modifier = Modifier.size(20.dp))
            }
        }
        ItemMenu(
            menu, { menu = false }, p.favorite,
            onFav = { vm.togglePasswordFav(p.id) },
            onEdit = { vm.push(Screen.PasswordForm(p.id)) },
            onDelete = { confirm = true },
        )
    }
    if (confirm) {
        ConfirmDialog(
            tr("¿Eliminar?", "Delete?"), tr("Se borrará \"${p.title}\" de forma permanente.", "\"${p.title}\" will be permanently deleted."),
            tr("Eliminar", "Delete"), { confirm = false; vm.deletePassword(p.id) }, { confirm = false },
        )
    }
}

// ------------------------------------------------------------------ Detalle

@Composable
fun PasswordDetailScreen(vm: AppViewModel, id: String) {
    val p = vm.data.passwords.firstOrNull { it.id == id }
    if (p == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val copy = rememberCopier(vm)
    var confirm by remember { mutableStateOf(false) }
    Page(
        title = p.title,
        onBack = { vm.pop() },
        actions = {
            IconButton(onClick = { vm.togglePasswordFav(p.id) }) {
                Icon(if (p.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder, tr("Favorito", "Favorite"), tint = if (p.favorite) KC.Amber else KC.Mist)
            }
            IconButton(onClick = { vm.push(Screen.PasswordForm(p.id)) }) { Icon(Icons.Outlined.Edit, tr("Editar", "Edit"), tint = Color.White) }
            IconButton(onClick = { confirm = true }) { Icon(Icons.Outlined.Delete, tr("Eliminar", "Delete"), tint = KC.Danger) }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SiteIcon(p.url, p.title, vm.settings.siteIcons, size = 56.dp)
            Column {
                Text(p.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Hosts.host(p.url)?.let { Text(it, color = KC.Mist, fontSize = 14.sp) }
            }
        }
        if (p.url.isNotBlank()) {
            DetailField(
                tr("Sitio web", "Website"), p.url, { copy(tr("Sitio", "Website"), p.url) },
                extra = {
                    IconButton(onClick = {
                        Hosts.webUrl(p.url)?.let { u ->
                            vm.suppressLock = true
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                        }
                    }) { Icon(Icons.Outlined.OpenInNew, tr("Abrir", "Open"), tint = KC.Mist) }
                },
            )
        }
        DetailField(tr("Usuario o correo", "Username or email"), p.username, { copy(tr("Usuario", "Username"), p.username) })
        DetailField(tr("Contraseña", "Password"), p.password, { copy(tr("Contraseña", "Password"), p.password) }, secret = true, mono = true)
        if (p.password.isNotEmpty()) StrengthBar(PasswordTools.strength(p.password))
        p.totp?.let { TotpCodeBlock(it) { code -> copy(tr("Código", "Code"), code) } }
        if (p.notes.isNotBlank()) DetailField(tr("Notas", "Notes"), p.notes, { copy(tr("Notas", "Notes"), p.notes) })
        Text(
            tr("Actualizado: ", "Updated: ") + formatDateTime(p.updated),
            color = KC.Mist.copy(alpha = 0.7f), fontSize = 13.sp,
        )
    }
    if (confirm) {
        ConfirmDialog(
            tr("¿Eliminar?", "Delete?"), tr("Se borrará \"${p.title}\" de forma permanente.", "\"${p.title}\" will be permanently deleted."),
            tr("Eliminar", "Delete"), { confirm = false; vm.deletePassword(p.id); vm.pop() }, { confirm = false },
        )
    }
}

// ------------------------------------------------------------------ Formulario

@Composable
fun PasswordFormScreen(vm: AppViewModel, id: String?) {
    val existing = remember(id) { vm.data.passwords.firstOrNull { it.id == id } }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var url by remember { mutableStateOf(existing?.url ?: "") }
    var user by remember { mutableStateOf(existing?.username ?: "") }
    var pass by remember { mutableStateOf(existing?.password ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var totp by remember { mutableStateOf(existing?.totp?.secret ?: "") }
    var genLen by remember { mutableStateOf(1) }
    var genSymbols by remember { mutableStateOf(true) }
    var scanning by remember { mutableStateOf(false) }
    val lengths = listOf(12, 16, 24, 32)

    val totpParams = when {
        totp.isBlank() -> null
        existing?.totp != null && existing.totp.secret == Base32.normalize(totp) -> existing.totp
        else -> OtpAuth.parseInput(totp)
    }
    val totpBad = totp.isNotBlank() && totpParams == null
    val canSave = (name.isNotBlank() || url.isNotBlank() || user.isNotBlank() || pass.isNotBlank()) && !totpBad

    Box(Modifier.fillMaxSize()) {
        Page(
            title = if (existing == null) tr("Nueva contraseña", "New password") else tr("Editar", "Edit"),
            onBack = { vm.pop() },
        ) {
            KivoField(tr("Nombre (opcional)", "Name (optional)"), name, { name = it })
            KivoField(tr("Sitio web (opcional)", "Website (optional)"), url, { url = it }, keyboard = KeyboardType.Uri)
            KivoField(tr("Usuario o correo", "Username or email"), user, { user = it }, keyboard = KeyboardType.Email)
            KivoField(tr("Contraseña", "Password"), pass, { pass = it }, secret = true)
            if (pass.isNotEmpty()) StrengthBar(PasswordTools.strength(pass))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(KC.Surface)
                    .border(1.dp, KC.Line, RoundedCornerShape(18.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(tr("Generador", "Generator"), color = KC.Mist, fontSize = 13.sp)
                Segmented(lengths.map { "$it" }, genLen, { genLen = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Incluir símbolos", "Include symbols"), color = Color.White, modifier = Modifier.weight(1f))
                    Switch(
                        checked = genSymbols, onCheckedChange = { genSymbols = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = KC.Blue),
                    )
                }
                OutlineGradientButton(tr("Generar contraseña", "Generate password"), Icons.Outlined.Casino, {
                    pass = PasswordTools.generate(lengths[genLen], genSymbols)
                })
            }
            KivoField(
                tr("Secreto TOTP (opcional)", "TOTP secret (optional)"), totp, { totp = it },
                supporting = if (totpBad) tr("Secreto no válido (Base32 u otpauth://)", "Invalid secret (Base32 or otpauth://)")
                else tr("Pega la clave o escanea el QR", "Paste the key or scan the QR"),
                trailing = {
                    IconButton(onClick = { scanning = true }) {
                        Icon(Icons.Outlined.QrCodeScanner, tr("Escanear", "Scan"), tint = KC.Cyan)
                    }
                },
            )
            KivoField(tr("Notas", "Notes"), notes, { notes = it }, singleLine = false, minLines = 3)
            Spacer(Modifier.height(4.dp))
            GradientButton(tr("Guardar", "Save"), Icons.Outlined.Lock, {
                val base = existing ?: PasswordItem()
                vm.savePassword(base.copy(name = name.trim(), url = url.trim(), username = user.trim(), password = pass, notes = notes, totp = totpParams))
                vm.pop()
            }, enabled = canSave)
            Spacer(Modifier.height(16.dp))
        }
        if (scanning) {
            ScannerOverlay(
                vm,
                onResult = { t ->
                    if (OtpAuth.parseInput(t) != null) { totp = t.trim(); scanning = false; true }
                    else { vm.toast = tr("Este código QR no es un TOTP válido", "This QR code is not a valid TOTP"); false }
                },
                onClose = { scanning = false },
            )
        }
    }
}
