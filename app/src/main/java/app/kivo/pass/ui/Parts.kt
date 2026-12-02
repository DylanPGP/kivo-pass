package app.kivo.pass.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import app.kivo.pass.AppViewModel
import app.kivo.pass.data.tr
import kotlinx.coroutines.delay

@Composable
fun rememberActivity(): FragmentActivity {
    val c = LocalContext.current
    return remember(c) {
        var x: Context = c
        while (x is ContextWrapper && x !is FragmentActivity) x = x.baseContext
        x as FragmentActivity
    }
}

@Composable
fun MenuItem(text: String, icon: ImageVector, danger: Boolean = false, onClick: () -> Unit) {
    val color = if (danger) KC.Danger else Color.White
    DropdownMenuItem(
        text = { Text(text, color = color) },
        leadingIcon = { Icon(icon, null, tint = if (danger) KC.Danger else KC.Cyan) },
        onClick = onClick,
    )
}

@Composable
fun ItemMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    favorite: Boolean,
    onFav: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.background(KC.SurfaceHi)) {
        MenuItem(
            if (favorite) tr("Quitar de favoritos", "Remove from favorites") else tr("Marcar favorito", "Add to favorites"),
            Icons.Outlined.Star,
        ) { onDismiss(); onFav() }
        extra()
        MenuItem(tr("Editar", "Edit"), Icons.Outlined.Edit) { onDismiss(); onEdit() }
        MenuItem(tr("Eliminar", "Delete"), Icons.Outlined.Delete, danger = true) { onDismiss(); onDelete() }
    }
}

@Composable
fun KivoBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Pair(Icons.Outlined.Lock, tr("Contraseñas", "Passwords")),
        Pair(Icons.Outlined.Timer, tr("Autenticador", "Authenticator")),
        Pair(Icons.Outlined.CreditCard, tr("Tarjetas", "Cards")),
        Pair(Icons.Outlined.Spa, tr("Frase Semilla", "Seed phrase")),
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(KC.Bar)
            .navigationBarsPadding()
            .height(74.dp)
            .drawBehind { drawLine(KC.Line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) },
    ) {
        items.forEachIndexed { i, (icon, label) ->
            val on = i == selected
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, tint = if (on) Color.White else KC.Mist, modifier = Modifier.size(28.dp))
                Text(label, color = if (on) Color.White else KC.Mist, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun ToastHost(vm: AppViewModel, modifier: Modifier = Modifier) {
    val t = vm.toast
    var shown by remember { mutableStateOf("") }
    LaunchedEffect(t) {
        if (t != null) {
            shown = t
            delay(2200)
            if (vm.toast == t) vm.toast = null
        }
    }
    Box(modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = t != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.padding(bottom = 96.dp, start = 24.dp, end = 24.dp),
        ) {
            Box(
                Modifier
                    .background(KC.SurfaceHi, RoundedCornerShape(24.dp))
                    .border(1.dp, KC.Line, RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) { Text(shown, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeBackground(dir: SwipeToDismissBoxValue, startLabel: String, endLabel: String) {
    val right = dir == SwipeToDismissBoxValue.StartToEnd
    val left = dir == SwipeToDismissBoxValue.EndToStart
    Box(
        Modifier
            .fillMaxSize()
            .background(if (left) KC.Cyan else if (right) KC.Blue else KC.Surface)
            .padding(horizontal = 22.dp),
        contentAlignment = if (left) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        if (right) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Person, null, tint = Color.White)
            Text(startLabel, color = Color.White, fontWeight = FontWeight.Medium)
        }
        if (left) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(endLabel, color = Color.White, fontWeight = FontWeight.Medium)
            Icon(Icons.Outlined.Key, null, tint = Color.White)
        }
    }
}
