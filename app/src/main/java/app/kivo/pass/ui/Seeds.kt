package app.kivo.pass.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kivo.pass.AppViewModel
import app.kivo.pass.Screen
import app.kivo.pass.data.SeedItem
import app.kivo.pass.data.tr

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SeedsTab(vm: AppViewModel) {
    val q = vm.query.trim().lowercase()
    val items = vm.data.seeds.filter { (!vm.favOnly || it.favorite) && (q.isEmpty() || it.label.lowercase().contains(q)) }
    if (items.isEmpty()) {
        EmptyState(
            Icons.Outlined.Eco,
            if (vm.data.seeds.isEmpty()) tr("Aún no hay frases semilla", "No seed phrases yet") else tr("Sin resultados", "No results"),
            if (vm.data.seeds.isEmpty()) tr("Toca + para guardar una. Las palabras se mantienen ocultas.", "Tap + to save one. Words stay hidden.") else "",
        )
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.id }) { s ->
            var menu by remember { mutableStateOf(false) }
            var confirm by remember { mutableStateOf(false) }
            Box {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(KC.Surface)
                        .border(1.dp, KC.Line, RoundedCornerShape(20.dp))
                        .combinedClickable(onClick = { vm.push(Screen.SeedDetail(s.id)) }, onLongClick = { menu = true })
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(Icons.Outlined.Eco, null, tint = KC.Cyan, modifier = Modifier.size(30.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.label.ifBlank { tr("Frase semilla", "Seed phrase") }, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(tr("${s.words.size} palabras · ••••••••", "${s.words.size} words · ••••••••"), color = KC.Mist, fontSize = 14.sp)
                    }
                    if (s.favorite) Icon(Icons.Outlined.Star, null, tint = KC.Amber, modifier = Modifier.size(20.dp))
                }
                ItemMenu(menu, { menu = false }, s.favorite, { vm.toggleSeedFav(s.id) }, { vm.push(Screen.SeedForm(s.id)) }, { confirm = true })
            }
            if (confirm) {
                ConfirmDialog(
                    tr("¿Eliminar frase semilla?", "Delete seed phrase?"),
                    tr("Si no tienes otra copia, perderás el acceso a esos fondos.", "Without another copy you will lose access to those funds."),
                    tr("Eliminar", "Delete"), { confirm = false; vm.deleteSeed(s.id) }, { confirm = false },
                )
            }
        }
    }
}

@Composable
private fun WordChip(index: Int, word: String, revealed: Boolean, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(KC.Surface).border(1.dp, KC.Line, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("$index", color = KC.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(if (revealed) word else "•••••", color = Color.White, fontSize = 15.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
    }
}

@Composable
fun SeedDetailScreen(vm: AppViewModel, id: String) {
    val s = vm.data.seeds.firstOrNull { it.id == id }
    if (s == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val copy = rememberCopier(vm)
    var revealed by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Page(
        title = s.label.ifBlank { tr("Frase semilla", "Seed phrase") },
        onBack = { vm.pop() },
        actions = {
            IconButton(onClick = { vm.toggleSeedFav(s.id) }) {
                Icon(if (s.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder, tr("Favorito", "Favorite"), tint = if (s.favorite) KC.Amber else KC.Mist)
            }
            IconButton(onClick = { vm.push(Screen.SeedForm(s.id)) }) { Icon(Icons.Outlined.Edit, tr("Editar", "Edit"), tint = Color.White) }
            IconButton(onClick = { confirm = true }) { Icon(Icons.Outlined.Delete, tr("Eliminar", "Delete"), tint = KC.Danger) }
        },
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(KC.Amber.copy(alpha = 0.12f)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Outlined.Warning, null, tint = KC.Amber)
            Text(
                tr("Nunca compartas estas palabras. Quien las tenga controla tus fondos.", "Never share these words. Whoever has them controls your funds."),
                color = KC.Amber, fontSize = 14.sp,
            )
        }
        s.words.chunked(3).forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { c, w -> WordChip(r * 3 + c + 1, w, revealed, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        OutlineGradientButton(
            if (revealed) tr("Ocultar palabras", "Hide words") else tr("Ver palabras", "Show words"),
            if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            { revealed = !revealed },
        )
        OutlineGradientButton(tr("Copiar frase", "Copy phrase"), Icons.Outlined.ContentCopy, { copy(tr("Frase", "Phrase"), s.words.joinToString(" ")) })
        if (s.passphrase.isNotEmpty()) DetailField(tr("Passphrase", "Passphrase"), s.passphrase, { copy("Passphrase", s.passphrase) }, secret = true)
        if (s.notes.isNotBlank()) DetailField(tr("Notas", "Notes"), s.notes, { copy(tr("Notas", "Notes"), s.notes) })
    }
    if (confirm) {
        ConfirmDialog(
            tr("¿Eliminar frase semilla?", "Delete seed phrase?"),
            tr("Si no tienes otra copia, perderás el acceso a esos fondos.", "Without another copy you will lose access to those funds."),
            tr("Eliminar", "Delete"), { confirm = false; vm.deleteSeed(s.id); vm.pop() }, { confirm = false },
        )
    }
}

@Composable
fun SeedFormScreen(vm: AppViewModel, id: String?) {
    val existing = remember(id) { vm.data.seeds.firstOrNull { it.id == id } }
    var label by remember { mutableStateOf(existing?.label ?: "") }
    var phrase by remember { mutableStateOf(existing?.phrase ?: "") }
    var pass by remember { mutableStateOf(existing?.passphrase ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    val count = phrase.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    val usual = count in listOf(12, 15, 18, 21, 24)

    Page(title = if (existing == null) tr("Nueva frase semilla", "New seed phrase") else tr("Editar frase semilla", "Edit seed phrase"), onBack = { vm.pop() }) {
        KivoField(tr("Nombre (ej. Billetera principal)", "Name (e.g. Main wallet)"), label, { label = it })
        KivoField(
            tr("Frase (palabras separadas por espacios)", "Phrase (words separated by spaces)"), phrase, { phrase = it.lowercase() },
            singleLine = false, minLines = 3,
            supporting = if (count == 0) null else if (usual) tr("$count palabras", "$count words")
            else tr("$count palabras (lo habitual es 12 o 24)", "$count words (12 or 24 is usual)"),
        )
        KivoField("Passphrase (opcional)", pass, { pass = it }, secret = true)
        KivoField(tr("Notas", "Notes"), notes, { notes = it }, singleLine = false, minLines = 2)
        Spacer(Modifier.height(4.dp))
        GradientButton(tr("Guardar", "Save"), Icons.Outlined.Lock, {
            val base = existing ?: SeedItem()
            vm.saveSeed(base.copy(label = label.trim(), phrase = phrase.trim().split(Regex("\\s+")).joinToString(" "), passphrase = pass, notes = notes))
            vm.pop()
        }, enabled = count > 0)
        Spacer(Modifier.height(16.dp))
    }
}
