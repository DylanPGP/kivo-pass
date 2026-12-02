package app.kivo.pass.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.kivo.pass.AppViewModel
import app.kivo.pass.Screen
import app.kivo.pass.data.QrDecoder
import app.kivo.pass.data.TotpAccount
import app.kivo.pass.data.newId
import app.kivo.pass.data.tr
import app.kivo.pass.totp.Base32
import app.kivo.pass.totp.OtpAlgo
import app.kivo.pass.totp.OtpAuth
import app.kivo.pass.totp.Totp
import app.kivo.pass.totp.TotpParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

// ------------------------------------------------------------------ Reloj y anillo

@Composable
fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(200)
    }
}

@Composable
fun TotpRing(progress: Float, seconds: Int, color: Color, diameter: Dp = 46.dp) {
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            val inset = 2.dp.toPx()
            val arc = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            drawArc(KC.Line, 0f, 360f, false, topLeft = Offset(inset, inset), size = arc, style = stroke)
            drawArc(color, -90f, 360f * progress, false, topLeft = Offset(inset, inset), size = arc, style = stroke)
        }
        Text("$seconds", color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** Código en vivo con contador. Toca para copiar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TotpCodeBlock(params: TotpParams, onCopy: (String) -> Unit) {
    val now by rememberNow()
    val counter = now / 1000L / params.period
    val code = remember(params, counter) { Totp.code(params, now) ?: "" }
    val left = Totp.secondsLeft(params.period, now)
    val color by animateColorAsState(if (left <= 5) KC.Danger else KC.Cyan, label = "totp")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(KC.Surface)
            .border(1.dp, KC.Line, RoundedCornerShape(18.dp))
            .combinedClickable(onClick = { if (code.isNotEmpty()) onCopy(code) })
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(tr("Código de verificación (toca para copiar)", "Verification code (tap to copy)"), color = KC.Mist, fontSize = 13.sp)
            Text(Totp.group(code), color = color, fontSize = 32.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
        TotpRing(Totp.progressLeft(params.period, now), left, color)
    }
}

// ------------------------------------------------------------------ Lista

@Composable
fun AuthTab(vm: AppViewModel) {
    val copy = rememberCopier(vm)
    val now by rememberNow()
    val q = vm.query.trim().lowercase()
    val items = vm.data.totps.filter {
        (!vm.favOnly || it.favorite) && (q.isEmpty() || it.title.lowercase().contains(q) || it.account.lowercase().contains(q))
    }
    if (items.isEmpty()) {
        EmptyState(
            Icons.Outlined.Timer,
            if (vm.data.totps.isEmpty()) tr("Aún no hay cuentas 2FA", "No 2FA accounts yet") else tr("Sin resultados", "No results"),
            if (vm.data.totps.isEmpty()) tr("Toca + para escanear un QR, importarlo de la galería o añadirlo a mano.", "Tap + to scan a QR, import it from the gallery or add it manually.") else "",
        )
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.id }) { t -> TotpRow(vm, t, now, copy) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TotpRow(vm: AppViewModel, t: TotpAccount, now: Long, copy: (String, String) -> Unit) {
    val counter = now / 1000L / t.params.period
    val code = remember(t.params, counter) { Totp.code(t.params, now) ?: "" }
    val left = Totp.secondsLeft(t.params.period, now)
    val color = if (left <= 5) KC.Danger else KC.Cyan
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(KC.Surface)
                .border(1.dp, KC.Line, RoundedCornerShape(20.dp))
                .combinedClickable(
                    onClick = { if (code.isNotEmpty()) copy(tr("Código", "Code"), code) },
                    onLongClick = { menu = true },
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SiteIcon("", t.title, false)
            Column(Modifier.weight(1f)) {
                Text(t.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (t.account.isNotEmpty() && t.issuer.isNotEmpty()) Text(t.account, color = KC.Mist, fontSize = 13.sp, maxLines = 1)
                Text(Totp.group(code), color = color, fontSize = 28.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
            TotpRing(Totp.progressLeft(t.params.period, now), left, color)
        }
        ItemMenu(
            menu, { menu = false }, t.favorite,
            onFav = { vm.toggleTotpFav(t.id) },
            onEdit = { vm.push(Screen.TotpForm(t.id, null)) },
            onDelete = { confirm = true },
            extra = {
                MenuItem(tr("Subir", "Move up"), Icons.Outlined.KeyboardArrowUp) { menu = false; vm.moveTotp(t.id, -1) }
                MenuItem(tr("Bajar", "Move down"), Icons.Outlined.KeyboardArrowDown) { menu = false; vm.moveTotp(t.id, 1) }
            },
        )
    }
    if (confirm) {
        ConfirmDialog(
            tr("¿Eliminar cuenta 2FA?", "Delete 2FA account?"),
            tr("Si no tienes otra copia del secreto podrías perder el acceso a esa cuenta.", "Without another copy of the secret you could lose access to that account."),
            tr("Eliminar", "Delete"), { confirm = false; vm.deleteTotp(t.id) }, { confirm = false },
        )
    }
}

// ------------------------------------------------------------------ Formulario

@Composable
fun TotpFormScreen(vm: AppViewModel, id: String?, draft: TotpAccount?) {
    val existing = remember(id) { vm.data.totps.firstOrNull { it.id == id } }
    val base = existing ?: draft
    var issuer by remember { mutableStateOf(base?.issuer ?: "") }
    var account by remember { mutableStateOf(base?.account ?: "") }
    var secret by remember { mutableStateOf(base?.params?.secret ?: "") }
    var algo by remember { mutableStateOf(base?.params?.algo ?: OtpAlgo.SHA1) }
    var digits by remember { mutableStateOf(base?.params?.digits ?: 6) }
    var period by remember { mutableStateOf((base?.params?.period ?: 30).toString()) }
    var scanning by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    val algos = OtpAlgo.values().toList()
    val params: TotpParams? = run {
        val t = secret.trim()
        if (t.isEmpty()) null
        else if (t.startsWith("otpauth://", true)) OtpAuth.parseInput(t)
        else period.toIntOrNull()?.takeIf { it in 1..300 }
            ?.let { TotpParams(Base32.normalize(t), algo, digits, it) }
            ?.takeIf { Totp.isValid(it) }
    }
    val bad = secret.isNotBlank() && params == null

    Box(Modifier.fillMaxSize()) {
        Page(
            title = if (existing == null) tr("Nueva cuenta 2FA", "New 2FA account") else tr("Editar cuenta 2FA", "Edit 2FA account"),
            onBack = { vm.pop() },
            actions = {
                if (existing != null) IconButton(onClick = { confirm = true }) {
                    Icon(Icons.Outlined.Delete, tr("Eliminar", "Delete"), tint = KC.Danger)
                }
            },
        ) {
            KivoField(tr("Servicio (ej. GitHub)", "Service (e.g. GitHub)"), issuer, { issuer = it })
            KivoField(tr("Cuenta o correo", "Account or email"), account, { account = it }, keyboard = KeyboardType.Email)
            KivoField(
                tr("Clave secreta (Base32)", "Secret key (Base32)"), secret, { secret = it },
                supporting = if (bad) tr("Clave no válida", "Invalid key") else null,
                trailing = {
                    IconButton(onClick = { scanning = true }) { Icon(Icons.Outlined.QrCodeScanner, tr("Escanear", "Scan"), tint = KC.Cyan) }
                },
            )
            Text(tr("Algoritmo", "Algorithm"), color = KC.Mist, fontSize = 13.sp)
            Segmented(algos.map { it.name }, algos.indexOf(algo), { algo = algos[it] })
            Text(tr("Dígitos", "Digits"), color = KC.Mist, fontSize = 13.sp)
            Segmented(listOf("6", "8"), if (digits == 8) 1 else 0, { digits = if (it == 1) 8 else 6 })
            KivoField(tr("Periodo (segundos)", "Period (seconds)"), period, { period = it.filter(Char::isDigit).take(3) }, keyboard = KeyboardType.Number)
            if (params != null) TotpCodeBlock(params) { code -> vm.toast = tr("Vista previa: $code", "Preview: $code") }
            Spacer(Modifier.height(4.dp))
            GradientButton(tr("Guardar", "Save"), Icons.Outlined.Lock, {
                val p = params ?: return@GradientButton
                vm.saveTotp(
                    TotpAccount(
                        id = existing?.id ?: base?.id ?: newId(), issuer = issuer.trim(), account = account.trim(), params = p,
                        favorite = existing?.favorite ?: false, created = existing?.created ?: System.currentTimeMillis(),
                    )
                )
                vm.pop()
            }, enabled = params != null)
            Spacer(Modifier.height(16.dp))
        }
        if (scanning) {
            ScannerOverlay(
                vm,
                onResult = { t ->
                    val a = OtpAuth.parse(t).firstOrNull()
                    if (a != null) {
                        if (issuer.isBlank()) issuer = a.issuer
                        if (account.isBlank()) account = a.account
                        secret = a.params.secret; algo = a.params.algo; digits = a.params.digits; period = a.params.period.toString()
                        scanning = false; true
                    } else {
                        vm.toast = tr("Este código QR no es un TOTP válido", "This QR code is not a valid TOTP"); false
                    }
                },
                onClose = { scanning = false },
            )
        }
    }
    if (confirm && existing != null) {
        ConfirmDialog(
            tr("¿Eliminar cuenta 2FA?", "Delete 2FA account?"),
            tr("Si no tienes otra copia del secreto podrías perder el acceso a esa cuenta.", "Without another copy of the secret you could lose access to that account."),
            tr("Eliminar", "Delete"), { confirm = false; vm.deleteTotp(existing.id); vm.pop() }, { confirm = false },
        )
    }
}

// ------------------------------------------------------------------ Galería

/** Selector de fotos del sistema (no requiere permisos) que decodifica el QR en el dispositivo. */
@Composable
fun rememberGalleryPicker(vm: AppViewModel, onText: (String?) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onText)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.Default) { runCatching { QrDecoder.decodeUri(ctx, uri) }.getOrNull() }
                latest(text)
            }
        }
    }
    return {
        vm.suppressLock = true
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

// ------------------------------------------------------------------ Escáner con cámara

@Composable
fun ScannerOverlay(vm: AppViewModel, onResult: (String) -> Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val activity = rememberActivity()
    BackHandler(onBack = onClose)

    fun hasCamera() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(hasCamera()) }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; asked = true }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasCamera() }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    var torch by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var lastBad by remember { mutableLongStateOf(0L) }
    val handle: (String) -> Unit = { t ->
        if (!finished && System.currentTimeMillis() - lastBad > 2000L) {
            if (onResult(t)) finished = true else lastBad = System.currentTimeMillis()
        }
    }
    val gallery = rememberGalleryPicker(vm) { t ->
        if (t == null) vm.toast = tr("No se encontró ningún código QR en la imagen", "No QR code found in the image") else handle(t)
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } },
    ) {
        if (granted) {
            CameraPreview(torch, handle)
            Viewfinder(Modifier.align(Alignment.Center))
        } else {
            val permanentlyDenied = asked && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(Icons.Outlined.QrCodeScanner, null, tint = KC.Cyan, modifier = Modifier.size(56.dp))
                Text(
                    tr(
                        "Kivo usa la cámara solo para leer el código QR. La imagen se procesa en tu teléfono y no se guarda ni se envía.",
                        "Kivo uses the camera only to read the QR code. The image is processed on your phone and is never stored or sent."
                    ),
                    color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center,
                )
                GradientButton(
                    if (permanentlyDenied) tr("Abrir ajustes", "Open settings") else tr("Permitir cámara", "Allow camera"),
                    null,
                    {
                        if (permanentlyDenied) {
                            vm.suppressLock = true
                            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
                        } else launcher.launch(Manifest.permission.CAMERA)
                    },
                )
                Text(
                    tr("También puedes importar el QR desde la galería (botón de arriba).", "You can also import the QR from the gallery (button above)."),
                    color = KC.Mist, fontSize = 14.sp, textAlign = TextAlign.Center,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconCircle(Icons.Outlined.Close, tr("Cerrar", "Close"), onClose)
            Spacer(Modifier.weight(1f))
            if (granted) IconCircle(
                if (torch) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff, tr("Linterna", "Torch"), { torch = !torch },
                tint = if (torch) KC.Amber else Color.White,
            )
            IconCircle(Icons.Outlined.PhotoLibrary, tr("Galería", "Gallery"), gallery)
        }
        Text(
            tr("Apunta al código QR de la cuenta", "Point at the account's QR code"),
            color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 36.dp),
        )
    }
}

@Composable
private fun Viewfinder(modifier: Modifier = Modifier) {
    Canvas(modifier.size(250.dp)) {
        val len = 44.dp.toPx()
        val sw = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
        val w = size.width
        val h = size.height
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(KC.Cyan, Offset(x, y), Offset(x + dx * len, y), sw.width, StrokeCap.Round)
            drawLine(KC.Cyan, Offset(x, y), Offset(x, y + dy * len), sw.width, StrokeCap.Round)
        }
        corner(0f, 0f, 1f, 1f)
        corner(w, 0f, -1f, 1f)
        corner(0f, h, 1f, -1f)
        corner(w, h, -1f, -1f)
    }
}

@Composable
private fun CameraPreview(torch: Boolean, onText: (String) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(onText)
    val executor = remember { Executors.newSingleThreadExecutor() }
    val main = remember { Handler(Looper.getMainLooper()) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            provider?.unbindAll()
            executor.shutdown()
        }
    }
    LaunchedEffect(torch, camera) { camera?.cameraControl?.enableTorch(torch) }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { c ->
            val view = PreviewView(c).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
            val future = ProcessCameraProvider.getInstance(c)
            future.addListener({
                val p = future.get()
                provider = p
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { img ->
                    try {
                        val plane = img.planes[0]
                        val buf = plane.buffer
                        val bytes = ByteArray(buf.remaining())
                        buf.get(bytes)
                        val text = QrDecoder.decodeLuma(bytes, plane.rowStride, img.width, img.height)
                        if (text != null) main.post { latest(text) }
                    } catch (_: Exception) {
                    } finally {
                        img.close()
                    }
                }
                try {
                    p.unbindAll()
                    camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) {
                }
            }, ContextCompat.getMainExecutor(c))
            view
        },
    )
}
