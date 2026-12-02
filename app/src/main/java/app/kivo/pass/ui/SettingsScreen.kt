package app.kivo.pass.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kivo.pass.AppViewModel
import app.kivo.pass.Screen
import app.kivo.pass.crypto.AccessManager.Mode
import app.kivo.pass.data.Audit
import app.kivo.pass.data.PasswordItem
import app.kivo.pass.data.tr

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(KC.Surface)
            .border(1.dp, KC.Line, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title.uppercase(), color = KC.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp)
            if (subtitle.isNotEmpty()) Text(subtitle, color = KC.Mist, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = KC.Blue))
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = KC.Cyan, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp)
            if (subtitle.isNotEmpty()) Text(subtitle, color = KC.Mist, fontSize = 13.sp)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = KC.Mist)
    }
}

@Composable
private fun PasswordPrompt(title: String, text: String, minLen: Int, onOk: (String) -> Unit, onDismiss: () -> Unit) {
    var pw by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KC.SurfaceHi,
        title = { Text(title, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text, color = KC.Mist, fontSize = 14.sp)
                KivoField(tr("Contraseña de la copia", "Backup password"), pw, { pw = it }, secret = true)
            }
        },
        confirmButton = { TextButton(onClick = { onOk(pw) }, enabled = pw.length >= minLen) { Text(tr("Continuar", "Continue"), color = KC.Cyan) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel"), color = KC.Mist) } },
    )
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s = vm.settings
    val modeLabel = when (vm.access.mode()) {
        Mode.QUICK -> tr("Acceso rápido", "Quick access")
        Mode.PATTERN -> tr("Patrón", "Pattern")
        Mode.PASSWORD -> tr("Contraseña", "Password")
        Mode.BIOMETRIC -> tr("Biometría", "Biometrics")
        null -> "—"
    }
    val autoVals = listOf(0, 30, 60, 300)
    val clipVals = listOf(15, 30, 60, 0)

    var askExport by remember { mutableStateOf(false) }
    var exportPw by remember { mutableStateOf<String?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pw = exportPw
        exportPw = null
        if (uri != null && pw != null) vm.exportBackup(uri, pw)
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri = uri
    }

    Page(title = tr("Ajustes", "Settings"), onBack = { vm.pop() }) {
        Section(tr("Idioma", "Language")) {
            Segmented(listOf("Español", "English"), if (s.lang == "en") 1 else 0, { s.changeLang(if (it == 1) "en" else "es") })
        }
        Section(tr("Seguridad de acceso", "Access security")) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Método actual", "Current method"), color = KC.Mist, fontSize = 13.sp)
                    Text(modeLabel, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = { vm.push(Screen.AccessSelect(true)) }) { Text(tr("Cambiar", "Change"), color = KC.Cyan) }
            }
            Text(tr("Bloqueo automático al salir", "Auto-lock when leaving"), color = Color.White, fontSize = 16.sp)
            Segmented(
                listOf(tr("Ya", "Now"), "30 s", "1 min", "5 min"),
                autoVals.indexOf(s.autoLockSec).coerceAtLeast(0), { s.setAutoLock(autoVals[it]) },
            )
            SwitchRow(
                tr("Bloquear capturas de pantalla", "Block screenshots"),
                tr("También oculta Kivo en la vista de apps recientes.", "Also hides Kivo in the recent apps view."),
                s.secureScreen, { s.changeSecureScreen(it) },
            )
        }
        Section(tr("Portapapeles", "Clipboard")) {
            Text(tr("Borrar lo copiado tras", "Clear copied data after"), color = Color.White, fontSize = 16.sp)
            Segmented(
                listOf("15 s", "30 s", "60 s", tr("Nunca", "Never")),
                clipVals.indexOf(s.clipClearSec).coerceAtLeast(0), { s.setClipClear(clipVals[it]) },
            )
        }
        Section(tr("Iconos de sitios", "Site icons")) {
            SwitchRow(
                tr("Mostrar icono de cada sitio", "Show each site's icon"),
                tr(
                    "Usa la URL guardada para descargar el favicon directamente del propio sitio (sin servicios de terceros). Desactivado = nada sale del teléfono.",
                    "Uses the saved URL to download the favicon straight from the site itself (no third-party services). Off = nothing leaves your phone."
                ),
                s.siteIcons, { s.changeSiteIcons(it) },
            )
        }
        Section(tr("Copia de seguridad cifrada", "Encrypted backup")) {
            ActionRow(Icons.Outlined.Upload, tr("Exportar copia", "Export backup"), tr("Archivo cifrado con una contraseña que elijas", "File encrypted with a password you choose")) { askExport = true }
            ActionRow(Icons.Outlined.Download, tr("Importar copia", "Import backup"), tr("Se combina con lo que ya tienes", "Merged with what you already have")) {
                vm.suppressLock = true
                openLauncher.launch(arrayOf("*/*"))
            }
        }
        Section(tr("Seguridad de tus datos", "Your data's security")) {
            ActionRow(Icons.Outlined.VerifiedUser, tr("Auditoría de contraseñas", "Password audit"), tr("Repetidas, débiles, antiguas y sin 2FA", "Reused, weak, old and without 2FA")) {
                vm.push(Screen.Audit)
            }
        }
        Section(tr("Acerca de", "About")) {
            Text("Kivo Pass 0.1.0 beta", color = Color.White, fontSize = 16.sp)
            Text(
                tr(
                    "Cifrado AES-256-GCM, claves con Argon2id y Android Keystore. Todo se guarda solo en este teléfono.",
                    "AES-256-GCM encryption, Argon2id keys and Android Keystore. Everything is stored only on this phone."
                ),
                color = KC.Mist, fontSize = 13.sp,
            )
        }
        Section(tr("Zona de peligro", "Danger zone")) {
            TextButton(onClick = { confirmWipe = true }) { Text(tr("Borrar todos los datos", "Erase all data"), color = KC.Danger) }
        }
    }

    if (askExport) {
        PasswordPrompt(
            tr("Contraseña de la copia", "Backup password"),
            tr("Mínimo 8 caracteres. Sin ella no se podrá restaurar la copia.", "At least 8 characters. Without it the backup can't be restored."),
            8, { pw -> askExport = false; exportPw = pw; vm.suppressLock = true; createLauncher.launch("kivo-backup.kvb") },
            { askExport = false },
        )
    }
    val iu = importUri
    if (iu != null) {
        PasswordPrompt(
            tr("Contraseña de la copia", "Backup password"), tr("Introduce la contraseña con la que se cifró.", "Enter the password it was encrypted with."),
            1, { pw -> importUri = null; vm.importBackup(iu, pw) }, { importUri = null },
        )
    }
    if (confirmWipe) {
        ConfirmDialog(
            tr("¿Borrar todo?", "Erase everything?"),
            tr("Se eliminarán la bóveda y las claves de este teléfono. No se puede deshacer.", "The vault and keys on this phone will be deleted. This can't be undone."),
            tr("Borrar", "Erase"), { confirmWipe = false; vm.wipeAll() }, { confirmWipe = false },
        )
    }
}

// ------------------------------------------------------------------ Auditoría

@Composable
private fun AuditGroup(vm: AppViewModel, title: String, hint: String, items: List<PasswordItem>, color: Color) {
    if (items.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(KC.Surface)
            .border(1.dp, KC.Line, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("$title (${items.size})", color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (hint.isNotEmpty()) Text(hint, color = KC.Mist, fontSize = 13.sp)
        items.forEach { p ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.push(Screen.PasswordDetail(p.id)) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SiteIcon(p.url, p.title, vm.settings.siteIcons, size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text(p.title, color = Color.White, fontSize = 15.sp, maxLines = 1)
                    Text(p.username.ifEmpty { "—" }, color = KC.Mist, fontSize = 12.sp, maxLines = 1)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = KC.Mist)
            }
        }
    }
}

@Composable
fun AuditScreen(vm: AppViewModel) {
    val r = remember(vm.data.passwords) { Audit.run(vm.data.passwords) }
    val total = vm.data.passwords.size
    Page(title = tr("Auditoría", "Audit"), onBack = { vm.pop() }) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(KC.Surface)
                .border(1.dp, KC.Line, RoundedCornerShape(20.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val ok = total > 0 && r.issues() == 0
            Text(
                when {
                    total == 0 -> tr("Aún no hay contraseñas para auditar", "No passwords to audit yet")
                    ok -> tr("Todo en orden", "All good")
                    else -> tr("${r.issues()} puntos por revisar", "${r.issues()} items to review")
                },
                color = if (ok) KC.Ok else Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            )
            Text(
                tr(
                    "$total contraseñas · ${vm.data.totps.size} cuentas 2FA. El análisis se hace en tu teléfono.",
                    "$total passwords · ${vm.data.totps.size} 2FA accounts. The analysis runs on your phone."
                ),
                color = KC.Mist, fontSize = 14.sp,
            )
        }
        r.reused.forEach { g ->
            AuditGroup(vm, tr("Contraseña repetida", "Reused password"), tr("Usa una distinta en cada sitio.", "Use a different one for each site."), g, KC.Danger)
        }
        AuditGroup(vm, tr("Contraseñas débiles", "Weak passwords"), tr("Cortas o con poca variedad.", "Short or low variety."), r.weak, KC.Danger)
        AuditGroup(vm, tr("Sin verificación en dos pasos", "No two-step verification"), tr("Tienen sitio web pero no un código TOTP.", "They have a website but no TOTP code."), r.noTotp, KC.Amber)
        AuditGroup(vm, tr("Más de un año sin cambiar", "Unchanged for over a year"), "", r.old, KC.Amber)
    }
}
