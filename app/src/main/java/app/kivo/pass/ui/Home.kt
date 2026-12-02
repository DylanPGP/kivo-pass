package app.kivo.pass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import app.kivo.pass.data.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel) {
    var showSheet by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    val pickGallery = rememberGalleryPicker(vm) { text ->
        if (text == null) vm.toast = tr("No se encontró ningún código QR en la imagen", "No QR code found in the image")
        else vm.handleScan(text)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    KivoLogo(62.dp)
                    Text("Kivo Pass", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                    IconCircle(Icons.Outlined.Lock, tr("Bloquear", "Lock"), { vm.lock() })
                    IconCircle(Icons.Outlined.Tune, tr("Ajustes", "Settings"), { vm.push(Screen.Settings) })
                }
            }
            SearchBar(vm.query, { vm.query = it }, Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            Segmented(
                listOf(tr("Todos", "All"), tr("Favoritos", "Favorites")),
                if (vm.favOnly) 1 else 0, { vm.favOnly = it == 1 },
                Modifier.padding(horizontal = 16.dp),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (vm.tab) {
                    0 -> PasswordsTab(vm)
                    1 -> AuthTab(vm)
                    2 -> CardsTab(vm)
                    else -> SeedsTab(vm)
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 20.dp)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(KivoGradient)
                        .clickable {
                            when (vm.tab) {
                                0 -> vm.push(Screen.PasswordForm(null))
                                1 -> showSheet = true
                                2 -> vm.push(Screen.CardForm(null))
                                else -> vm.push(Screen.SeedForm(null))
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Add, tr("Añadir", "Add"), tint = Color.White, modifier = Modifier.size(32.dp)) }
            }
            KivoBottomBar(vm.tab) { vm.tab = it; vm.query = "" }
        }

        if (showScanner) {
            ScannerOverlay(
                vm,
                onResult = { t -> val ok = vm.handleScan(t); if (ok) showScanner = false; ok },
                onClose = { showScanner = false },
            )
        }
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }, containerColor = KC.SurfaceHi) {
            Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
                SheetRow(Icons.Outlined.QrCodeScanner, tr("Escanear con la cámara", "Scan with camera")) {
                    showSheet = false; showScanner = true
                }
                SheetRow(Icons.Outlined.PhotoLibrary, tr("Importar desde la galería", "Import from gallery")) {
                    showSheet = false; pickGallery()
                }
                SheetRow(Icons.Outlined.Edit, tr("Introducir manualmente", "Enter manually")) {
                    showSheet = false; vm.push(Screen.TotpForm(null, null))
                }
            }
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, null, tint = KC.Cyan, modifier = Modifier.size(28.dp))
        Text(text, color = Color.White, fontSize = 18.sp)
    }
}
