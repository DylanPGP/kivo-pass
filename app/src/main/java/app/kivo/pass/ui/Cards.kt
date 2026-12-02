package app.kivo.pass.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import app.kivo.pass.AppViewModel
import app.kivo.pass.Screen
import app.kivo.pass.data.CardItem
import app.kivo.pass.data.CardTools
import app.kivo.pass.data.tr

private val cardThemes = listOf(
    listOf(Color(0xFF1F6BFF), Color(0xFF00B8E6)),
    listOf(Color(0xFF0A1628), Color(0xFF1B3A6B)),
    listOf(Color(0xFF5B3DF5), Color(0xFFB44CFF)),
    listOf(Color(0xFF2A2F3A), Color(0xFF0F1218)),
    listOf(Color(0xFF0B8F6A), Color(0xFF2FD38B)),
)

/** Tarjeta con número y vencimiento censurados hasta que el usuario decide verlos. */
@Composable
fun CardVisual(c: CardItem, revealed: Boolean, modifier: Modifier = Modifier) {
    val colors = cardThemes[c.theme.coerceIn(0, cardThemes.lastIndex)]
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.07f), size.width * 0.38f, Offset(size.width * 0.92f, size.height * 0.05f))
            drawCircle(Color.White.copy(alpha = 0.05f), size.width * 0.3f, Offset(size.width * 0.75f, size.height * 0.2f))
        }
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    c.alias.ifBlank { tr("Tarjeta", "Card") }, color = Color.White, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f),
                )
                Text(CardTools.brand(c.number), color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(width = 46.dp, height = 34.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFD27A).copy(alpha = 0.85f)))
            Text(
                if (revealed) CardTools.group(c.number).ifEmpty { "•••• •••• •••• ••••" } else CardTools.masked(c.number),
                color = Color.White, fontSize = 21.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                maxLines = 1, softWrap = false,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(tr("TITULAR", "HOLDER"), color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                    Text(c.holder.uppercase().ifEmpty { "—" }, color = Color.White, fontSize = 14.sp, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(tr("VENCE", "EXPIRES"), color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                    Text(if (revealed) c.expiry.ifEmpty { "—" } else "••/••", color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CardsTab(vm: AppViewModel) {
    val q = vm.query.trim().lowercase()
    val items = vm.data.cards.filter {
        (!vm.favOnly || it.favorite) && (q.isEmpty() || it.alias.lowercase().contains(q) ||
            it.holder.lowercase().contains(q) || it.number.takeLast(4).contains(q))
    }
    if (items.isEmpty()) {
        EmptyState(
            Icons.Outlined.CreditCard,
            if (vm.data.cards.isEmpty()) tr("Aún no hay tarjetas", "No cards yet") else tr("Sin resultados", "No results"),
            if (vm.data.cards.isEmpty()) tr("Toca + para guardar una. Se mostrarán censuradas.", "Tap + to save one. They are shown masked.") else "",
        )
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(items, key = { it.id }) { c ->
            var menu by remember { mutableStateOf(false) }
            var confirm by remember { mutableStateOf(false) }
            Box {
                CardVisual(c, false, Modifier.combinedClickable(onClick = { vm.push(Screen.CardDetail(c.id)) }, onLongClick = { menu = true }))
                ItemMenu(menu, { menu = false }, c.favorite, { vm.toggleCardFav(c.id) }, { vm.push(Screen.CardForm(c.id)) }, { confirm = true })
            }
            if (confirm) {
                ConfirmDialog(
                    tr("¿Eliminar tarjeta?", "Delete card?"), tr("Se borrará de forma permanente.", "It will be permanently deleted."),
                    tr("Eliminar", "Delete"), { confirm = false; vm.deleteCard(c.id) }, { confirm = false },
                )
            }
        }
    }
}

@Composable
fun CardDetailScreen(vm: AppViewModel, id: String) {
    val c = vm.data.cards.firstOrNull { it.id == id }
    if (c == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val copy = rememberCopier(vm)
    var revealed by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Page(
        title = c.alias.ifBlank { tr("Tarjeta", "Card") },
        onBack = { vm.pop() },
        actions = {
            IconButton(onClick = { vm.toggleCardFav(c.id) }) {
                Icon(if (c.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder, tr("Favorito", "Favorite"), tint = if (c.favorite) KC.Amber else KC.Mist)
            }
            IconButton(onClick = { vm.push(Screen.CardForm(c.id)) }) { Icon(Icons.Outlined.Edit, tr("Editar", "Edit"), tint = Color.White) }
            IconButton(onClick = { confirm = true }) { Icon(Icons.Outlined.Delete, tr("Eliminar", "Delete"), tint = KC.Danger) }
        },
    ) {
        CardVisual(c, revealed)
        OutlineGradientButton(
            if (revealed) tr("Ocultar datos", "Hide details") else tr("Ver datos", "Show details"),
            if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            { revealed = !revealed },
        )
        DetailField(tr("Titular", "Holder"), c.holder, { copy(tr("Titular", "Holder"), c.holder) })
        DetailField(
            tr("Número", "Number"),
            if (revealed) CardTools.group(c.number) else CardTools.masked(c.number),
            { copy(tr("Número", "Number"), CardTools.digits(c.number)) }, mono = true,
        )
        DetailField(tr("Vencimiento", "Expiry"), if (revealed) c.expiry else "••/••", { copy(tr("Vencimiento", "Expiry"), c.expiry) })
        if (c.cvv.isNotEmpty()) DetailField("CVV", if (revealed) c.cvv else "•••", { copy("CVV", c.cvv) }, mono = true)
        if (c.pin.isNotEmpty()) DetailField("PIN", if (revealed) c.pin else "••••", { copy("PIN", c.pin) }, mono = true)
        if (c.notes.isNotBlank()) DetailField(tr("Notas", "Notes"), c.notes, { copy(tr("Notas", "Notes"), c.notes) })
    }
    if (confirm) {
        ConfirmDialog(
            tr("¿Eliminar tarjeta?", "Delete card?"), tr("Se borrará de forma permanente.", "It will be permanently deleted."),
            tr("Eliminar", "Delete"), { confirm = false; vm.deleteCard(c.id); vm.pop() }, { confirm = false },
        )
    }
}

@Composable
fun CardFormScreen(vm: AppViewModel, id: String?) {
    val existing = remember(id) { vm.data.cards.firstOrNull { it.id == id } }
    var alias by remember { mutableStateOf(existing?.alias ?: "") }
    var holder by remember { mutableStateOf(existing?.holder ?: "") }
    var number by remember { mutableStateOf(existing?.number ?: "") }
    var expiry by remember { mutableStateOf(existing?.expiry ?: "") }
    var cvv by remember { mutableStateOf(existing?.cvv ?: "") }
    var pin by remember { mutableStateOf(existing?.pin ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var theme by remember { mutableStateOf(existing?.theme ?: 0) }

    val draft = (existing ?: CardItem()).copy(alias = alias, holder = holder, number = number, expiry = expiry, theme = theme)
    val digits = CardTools.digits(number)
    val canSave = digits.length >= 8 || alias.isNotBlank()

    Page(title = if (existing == null) tr("Nueva tarjeta", "New card") else tr("Editar tarjeta", "Edit card"), onBack = { vm.pop() }) {
        CardVisual(draft, true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            cardThemes.forEachIndexed { i, cols ->
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Brush.linearGradient(cols))
                        .border(if (i == theme) 3.dp else 1.dp, if (i == theme) Color.White else KC.Line, CircleShape)
                        .clickable { theme = i },
                )
            }
        }
        KivoField(tr("Nombre de la tarjeta", "Card name"), alias, { alias = it })
        KivoField(tr("Titular", "Holder"), holder, { holder = it })
        KivoField(
            tr("Número", "Number"), number, { number = it.filter { ch -> ch.isDigit() || ch == ' ' }.take(23) }, keyboard = KeyboardType.Number,
            supporting = if (digits.length >= 12 && !CardTools.luhn(digits)) tr("El número no pasa la validación (Luhn)", "The number fails the Luhn check") else null,
        )
        KivoField(
            tr("Vencimiento (MM/AA)", "Expiry (MM/YY)"), expiry,
            { v ->
                val d = v.filter { it.isDigit() }.take(4)
                expiry = if (d.length > 2) d.substring(0, 2) + "/" + d.substring(2) else d
            },
            keyboard = KeyboardType.Number,
        )
        KivoField("CVV", cvv, { cvv = it.filter(Char::isDigit).take(4) }, secret = true, keyboard = KeyboardType.NumberPassword)
        KivoField("PIN", pin, { pin = it.filter(Char::isDigit).take(8) }, secret = true, keyboard = KeyboardType.NumberPassword)
        KivoField(tr("Notas", "Notes"), notes, { notes = it }, singleLine = false, minLines = 2)
        Spacer(Modifier.height(4.dp))
        GradientButton(tr("Guardar", "Save"), Icons.Outlined.Lock, {
            vm.saveCard(draft.copy(number = digits, cvv = cvv, pin = pin, notes = notes))
            vm.pop()
        }, enabled = canSave)
        Spacer(Modifier.height(16.dp))
    }
}
