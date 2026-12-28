package com.studionails.beauty.ui

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind

import androidx.activity.compose.BackHandler

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.studionails.beauty.qr.PortraitCaptureActivity
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.layout.ContentScale
import android.graphics.BitmapFactory
import androidx.compose.material.icons.outlined.Check
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.outlined.Attachment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studionails.beauty.model.parseMoney
import com.studionails.beauty.model.formatMoney
import com.studionails.beauty.model.Role
import com.studionails.beauty.model.Services
import com.studionails.beauty.model.appointmentMinutes
import com.studionails.beauty.model.clockLabel
import com.studionails.beauty.model.deleteHistoryItem
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Attachment
import com.studionails.beauty.model.servicesOf
import com.studionails.beauty.model.localDigits
import com.studionails.beauty.model.addCustomService
import com.studionails.beauty.model.unreadInbox
import com.studionails.beauty.model.phoneKey
import com.studionails.beauty.model.linkQrPayload
import com.studionails.beauty.model.parseLinkQr
import com.studionails.beauty.model.firedNotices
import com.studionails.beauty.model.longDate
import com.studionails.beauty.model.minutesToTime
import com.studionails.beauty.model.nextAppointment
import com.studionails.beauty.model.prettyPhone
import com.studionails.beauty.model.relativeDay
import com.studionails.beauty.model.saveProfile
import com.studionails.beauty.model.serviceById
import com.studionails.beauty.model.slotTimes
import com.studionails.beauty.model.stamp
import com.studionails.beauty.model.unreadCount
import java.time.LocalDate

@Composable
fun StudioRoot(vm: StudioViewModel) {
    StudioThemePrefs(vm.book.textColor, vm.book.textStyle.ifBlank { "default" }) {
    StudioRootBody(vm)
    }
}

@Composable
private fun StudioRootBody(vm: StudioViewModel) {
    val screen = vm.screen
    val activity = LocalContext.current as? android.app.Activity
    BackHandler {
        if (!vm.goBack()) activity?.finish()
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(vm.book.mode) {
        if (vm.book.mode != null && Build.VERSION.SDK_INT >= 33) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val role = vm.book.mode
    val showNav = screen is Screen.Home || screen is Screen.Citas || screen is Screen.Prices || screen is Screen.Wallet || screen is Screen.History || screen is Screen.Clients
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        AppWallpaper(vm.book.wallpaper)

        if (vm.celebrate) {
            ConfettiOverlay { vm.clearCelebrate() }
        }
        if (vm.flash.isNotBlank()) {
            // floating toast already shown on home; keep global soft banner
        }
        Column(Modifier.widthIn(max = 520.dp).fillMaxHeight().statusBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    Screen.Gate -> GateScreen(vm)
                    Screen.Home -> HomeScreen(vm)
                    is Screen.Citas -> CitasScreen(vm, screen.serviceId)
                    Screen.Prices -> PricesScreen(vm)
                    Screen.Wallet -> WalletHome(vm)
                    Screen.History -> HistoryScreen(vm)
                    Screen.Services -> ServicesScreen(vm)
                    is Screen.Detail -> DetailScreen(vm, screen.id, screen.back)
                    Screen.Settings -> SettingsScreen(vm)
                    Screen.Hours -> HoursScreen(vm)
                    is Screen.Amount -> AmountScreen(vm, screen.kind, screen.clientId)
                    is Screen.Qr -> QrScreen(vm, screen.ticketId)
                    is Screen.Scan -> ScanScreen(vm, screen.kind)
                    is Screen.Client -> ClientScreen(vm, screen.id)
                    Screen.AddClient -> AddClientScreen(vm)
                    Screen.PairStudio -> PairStudioScreen(vm)
                    Screen.ShareLink -> ShareLinkScreen(vm)
                    Screen.Clients -> ClientsScreen(vm)
                    Screen.Inbox -> InboxScreen(vm)
                    Screen.Desktop -> DesktopScreen(vm)
                    Screen.AddService -> AddServiceScreen(vm)
                }
            }
            if (showNav) {
                BottomNav(
                    role = role,
                    tab = when (screen) {
                        is Screen.Citas -> "citas"
                        Screen.Prices -> "prices"
                        Screen.Wallet -> "wallet"
                        Screen.History -> "history"
                        Screen.Clients -> "clients"
                        else -> "home"
                    },
                    badge = unreadCount(vm.book, System.currentTimeMillis()),
                    onTab = { tab ->
                        vm.open(
                            when (tab) {
                                "citas" -> Screen.Citas()
                                "prices" -> Screen.Prices
                                "wallet" -> Screen.Wallet
                                "history" -> Screen.History
                                "clients" -> Screen.Clients
                                else -> Screen.Home
                            },
                        )
                    },
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun GateScreen(vm: StudioViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StudioPhoto("mesa.jpg", Modifier.fillMaxWidth().height(280.dp), "Manicura natural sobre lino")
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Studio Nails & Beauty", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
            Text("La agenda del estudio. Sin cuentas.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Soy la manicura") { vm.choose(Role.manicurist) }
            GhostButton("Soy clienta") { vm.choose(Role.client) }
        }
    }
}


@Composable
private fun OutlinedSearch(value: String, onValue: (String) -> Unit) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Buscar servicio o clienta", fontFamily = LocalAppFont.current, color = LocalAppSoft.current) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = LocalAppSoft.current) },
        shape = RoundedCornerShape(16.dp),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent,
            unfocusedBorderColor = Line,
            focusedContainerColor = Card,
            unfocusedContainerColor = Card,
            cursorColor = Accent,
        ),
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = LocalAppFont.current, fontSize = 16.sp, color = LocalAppInk.current),
    )
}


@Composable
private fun ConnectionStatusRow(online: Boolean) {
    val transition = rememberInfiniteTransition(label = "net")
    val alpha = transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse",
    )
    val color = if (online) Color(0xFF2F9E5C) else Color(0xFFC62828)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(100))
                .background(color.copy(alpha = if (online) alpha.value else 1f)),
        )
        Text(
            if (online) "  En Línea" else "  Sin Conexión",
            color = LocalAppSoft.current,
            fontFamily = LocalAppFont.current,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun HomeScreen(vm: StudioViewModel) {
    var refreshing by remember { mutableStateOf(false) }
    val pullState = rememberPullToRefreshState()
    LaunchedEffect(refreshing) {
        if (!refreshing) return@LaunchedEffect
        vm.refreshNow()
        kotlinx.coroutines.delay(900)
        refreshing = false
    }

    val book = vm.book
    val role = book.mode ?: Role.client
    var query by remember { mutableStateOf("") }
    val today = LocalDate.now()
    val now = System.currentTimeMillis()
    val name = if (role == Role.client) book.clientName.trim().substringBefore(" ").ifBlank { "Ana" } else book.settings.ownerName
    val q = query.trim().lowercase()
    val services = servicesOf(book).filter { q.isEmpty() || it.name.lowercase().contains(q) }
    val matches = if (q.isNotEmpty()) {
        book.appointments.filter {
            it.status == "booked" && (
                it.name.lowercase().contains(q) ||
                it.phone.contains(q) ||
                prettyPhone(it.phone).lowercase().contains(q)
            )
        }
    } else emptyList()
    val cards = if (q.isEmpty()) services.take(2) else services
    val people = if (role == Role.manicurist && q.isNotEmpty()) {
        book.appointments.filter { it.status == "booked" && it.name.lowercase().contains(q) }
    } else emptyList()
    val next = nextAppointment(book, now, role)
    val notice = firedNotices(book, role, now).firstOrNull { it.id !in book.readIds }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refreshing = true },
        state = pullState,
        modifier = Modifier.fillMaxSize(),
    ) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
        ConnectionStatusRow(online = vm.netOnline)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            Text(
                "Hola, ${name.ifBlank { "estudio" }}",
                style = androidx.compose.material3.MaterialTheme.typography.displayLarge,
                modifier = Modifier.weight(1f),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconAction(Icons.Outlined.Settings, "Ajustes") { vm.open(Screen.Settings) }
                Spacer(Modifier.height(8.dp))
                Box {
                    IconAction(Icons.Outlined.Notifications, "Notificaciones") { vm.open(Screen.Inbox) }
                    if (unreadInbox(book) > 0) {
                        Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(RoundedCornerShape(100)).background(Accent))
                    }
                }
            }
        }
        Text("¿Qué servicio necesitas hoy?", color = LocalAppSoft.current, fontSize = 20.sp, fontFamily = LocalAppFont.current, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(16.dp))
        OutlinedSearch(query) { query = it }
        if (notice != null) {
            Column(
                Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Peach).clickable {
                    vm.markFiredNoticeRead(notice.id)
                    vm.open(Screen.Citas())
                }.padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = LocalAppInk.current, modifier = Modifier.size(18.dp))
                    Text("  ${notice.title}", fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current)
                }
                Text(notice.body, fontFamily = LocalAppFont.current, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Row(
            Modifier.padding(top = 28.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Servicios", fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            if (role == Role.manicurist) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = "Agregar servicio",
                    tint = Accent,
                    modifier = Modifier.size(28.dp).clickable { vm.open(Screen.AddService) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        // resultados de clientas/citas si hay texto
        if (q.isNotEmpty() && matches.isNotEmpty()) {
            Text("Citas", fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
            matches.take(8).forEach { ap ->
                Column(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Card)
                        .border(1.dp, Line, RoundedCornerShape(16.dp))
                        .clickable { vm.open(Screen.Detail(ap.id, "home")) }
                        .padding(14.dp),
                ) {
                    Text(ap.name, fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold)
                    Text("${ap.date} · ${ap.time}", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            services.forEach { service ->
                Box(
                    Modifier.width(168.dp).height(200.dp).clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(24.dp)).clickable {
                        vm.open(Screen.Citas(service.id))
                    },
                ) {
                    StudioPhoto(service.photo, Modifier.fillMaxSize(), service.name)
                    Text(
                        service.name,
                        color = OnAccent,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Ink.copy(alpha = 0.78f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        people.forEach { item ->
            Column(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(20.dp)).clickable { vm.open(Screen.Detail(item.id, "home")) }.padding(16.dp),
            ) {
                Text(item.name, fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current)
                Text("${longDate(item.date)} · ${clockLabel(item.time)}", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 14.sp)
            }
        }
        if (next != null) {
            Text("Próxima cita", fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 28.dp))
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(24.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val service = serviceById(next.serviceId, book.customServices)
                Column(Modifier.weight(1f)) {
                    Text(service?.name ?: "Cita", fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current, fontSize = 16.sp)
                    Text(
                        "${relativeDay(next.date, today)} · ${clockLabel(next.time)} · ${if (role == Role.client) book.settings.studioName else next.name}",
                        color = LocalAppSoft.current,
                        fontFamily = LocalAppFont.current,
                        fontSize = 13.sp,
                    )
                }
                Text(
                    "Ver detalles",
                    modifier = Modifier.clip(RoundedCornerShape(100)).background(Accent).clickable { vm.open(Screen.Detail(next.id, "home")) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    color = OnAccent,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Reservar ahora") { vm.open(Screen.Citas()) }
        if (vm.flash.isNotBlank()) {
            Text(
                vm.flash,
                color = NeonCyan,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(12.dp))
    }
    }
}

@Composable
private fun SettingsScreen(vm: StudioViewModel) {
    val book = vm.book
    val role = book.mode ?: Role.client
    var name by remember { mutableStateOf(if (role == Role.client) book.clientName else book.settings.ownerName) }
    var phone by remember { mutableStateOf(localDigits(if (role == Role.client) book.clientPhone else book.settings.ownerPhone)) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Ajustes") { vm.open(Screen.Home) }
        Text("Este nombre es el que saluda en el inicio.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(20.dp))
        PaperField("Nombre", name, { name = it })
        Spacer(Modifier.height(12.dp))
        CubaPhoneField(phone, { phone = it })
        if (error.isNotEmpty()) Text(error, fontFamily = LocalAppFont.current, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Guardar") {
            val result = saveProfile(book, role, name, phone)
            result.onSuccess {
                vm.commit(it)
                vm.open(Screen.Home)
            }.onFailure { error = it.message ?: "No se pudo guardar." }
        }
        if (role == Role.manicurist) {
            Spacer(Modifier.height(12.dp))
            GhostButton("Horario de la mesa") { vm.open(Screen.Hours) }
            Spacer(Modifier.height(12.dp))
            GhostButton("Código para clientas") { vm.open(Screen.ShareLink) }
        } else {
            Spacer(Modifier.height(12.dp))
            GhostButton("Vincular estudio") { vm.open(Screen.PairStudio) }
        }
        Spacer(Modifier.height(12.dp))
        GhostButton("Personalizar Escritorio") { vm.open(Screen.Desktop) }
        Spacer(Modifier.height(20.dp))
        Text("Color de las letras", fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text("Se aplica a todos los textos de la aplicación.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        val colorOptions = listOf(
            "" to "Auto",
            "#F4F6FF" to "Blanco",
            "#E8ECFF" to "Hielo",
            "#5EE7FF" to "Cian",
            "#7AB8FF" to "Azul",
            "#9B8CFF" to "Violeta",
            "#C9A0FF" to "Lila",
            "#FFB4E0" to "Rosa",
            "#FF8FB8" to "Fucsia",
            "#FFE08A" to "Dorado",
            "#FFC46B" to "Ámbar",
            "#7CFFB2" to "Menta",
            "#A8FF60" to "Lima",
            "#FF8A65" to "Coral",
            "#2B1812" to "Espresso",
            "#1A1A1A" to "Negro",
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            colorOptions.forEach { (hex, label) ->
                val selected = book.textColor == hex
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(100))
                            .background(if (hex.isBlank()) LocalAppInk.current else Color(android.graphics.Color.parseColor(hex)))
                            .border(2.dp, if (selected) Accent else Line, RoundedCornerShape(100))
                            .clickable { vm.setTextAppearance(hex, book.textStyle.ifBlank { "default" }) },
                    )
                    Text(label, fontSize = 11.sp, color = LocalAppSoft.current, fontFamily = LocalAppFont.current, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Estilos de letras", fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text("Elige una tipografía del catálogo.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        FontCatalog.forEach { opt ->
            val selected = book.textStyle == opt.id || (opt.id == "default" && book.textStyle.isBlank())
            val previewFamily = fontFamilyFor(opt.id)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) Peach else Card)
                    .border(1.dp, if (selected) Accent else Line, RoundedCornerShape(14.dp))
                    .clickable { vm.setTextAppearance(book.textColor, opt.id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Agente", fontFamily = previewFamily, fontSize = 28.sp, color = LocalAppInk.current)
                    Text(opt.label, fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = LocalAppInk.current)
                    Text(opt.subtitle, fontFamily = LocalAppFont.current, fontSize = 12.sp, color = LocalAppSoft.current)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HoursScreen(vm: StudioViewModel) {
    var draft by remember { mutableStateOf(vm.book.settings) }
    val starts = listOf(8, 9, 10, 11, 12, 13).map { it * 60 }
    val ends = listOf(14, 15, 16, 17, 18, 19, 20, 21, 22).map { it * 60 }
    val lengths = listOf(60, 90, 120, 150, 180, 210, 240)
    val letters = listOf("D", "L", "M", "X", "J", "V", "S")
    val valid = draft.endMin > draft.startMin && draft.workDays.isNotEmpty() && slotTimes(draft).isNotEmpty()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Horario") { vm.open(Screen.Settings) }
        Text("La clienta solo ve estas horas.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            letters.forEachIndexed { index, letter ->
                val on = draft.workDays.contains(index)
                Text(
                    letter,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(100)).background(if (on) Ink else Card).border(1.dp, if (on) Ink else Line, RoundedCornerShape(100)).clickable {
                        val days = if (on) draft.workDays.filter { it != index } else (draft.workDays + index).sorted()
                        draft = draft.copy(workDays = days)
                    }.padding(top = 10.dp),
                    color = if (on) Paper else Soft,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Stepper("Abre", clockLabel(minutesToTime(draft.startMin)), starts, draft.startMin) { draft = draft.copy(startMin = it) }
        Stepper("Cierra", clockLabel(minutesToTime(draft.endMin)), ends, draft.endMin) { draft = draft.copy(endMin = it) }
        Stepper("Cada turno", slotLengthLabel(draft.slotMin), lengths, draft.slotMin) { draft = draft.copy(slotMin = it) }
        Spacer(Modifier.height(28.dp))
        PrimaryButton("Guardar horario", enabled = valid) {
            vm.commit(vm.book.copy(settings = draft))
            vm.open(Screen.Settings)
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, options: List<Int>, current: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = LocalAppFont.current, fontSize = 18.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundStep("−") { step(options, current, -1, onPick) }
            Text(value, modifier = Modifier.padding(horizontal = 12.dp), fontFamily = LocalAppFont.current, fontSize = 18.sp)
            RoundStep("+") { step(options, current, 1, onPick) }
        }
    }
}

private fun step(options: List<Int>, current: Int, dir: Int, onPick: (Int) -> Unit) {
    val next = options.getOrNull(options.indexOf(current) + dir) ?: return
    onPick(next)
}

@Composable
private fun RoundStep(label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(100)).background(Card).border(1.dp, Line, RoundedCornerShape(100)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, fontSize = 20.sp, fontFamily = LocalAppFont.current)
    }
}

@Composable
private fun BottomNav(role: Role?, tab: String, badge: Int, onTab: (String) -> Unit, modifier: Modifier = Modifier) {
    val items = buildList {
        add(Triple("home", "Inicio", Icons.Outlined.Home))
        add(Triple("citas", "Citas", Icons.Outlined.CalendarMonth))
        if (role == Role.manicurist) add(Triple("clients", "Clientes", Icons.Outlined.People))
        add(Triple("prices", "Precios", Icons.Filled.AttachMoney))
        add(Triple("history", "Historial", Icons.Outlined.History))
    }
    val transition = rememberInfiniteTransition(label = "borde")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "angle",
    )
    val intensity by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900), RepeatMode.Reverse),
        label = "intensity",
    )
    Box(
        modifier
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .fillMaxWidth()
            .drawBehind {
                val rad = Math.toRadians(angle.toDouble())
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.width
                val start = Offset(c.x + (kotlin.math.cos(rad) * r).toFloat(), c.y + (kotlin.math.sin(rad) * r).toFloat())
                val end = Offset(c.x - (kotlin.math.cos(rad) * r).toFloat(), c.y - (kotlin.math.sin(rad) * r).toFloat())
                val brush = Brush.linearGradient(
                    listOf(
                        Terracota.copy(alpha = intensity),
                        RosaVino,
                        Borgoña.copy(alpha = intensity),
                        Dorado,
                        Color(0xFFFF8A65),
                        Terracota.copy(alpha = intensity),
                    ),
                    start,
                    end,
                )
                drawRoundRect(brush, cornerRadius = CornerRadius(32.dp.toPx()), style = Stroke(9.dp.toPx()), alpha = 0.20f * intensity)
                drawRoundRect(brush, cornerRadius = CornerRadius(32.dp.toPx()), style = Stroke(2.5.dp.toPx()))
            }
            .clip(RoundedCornerShape(32.dp))
            .background(Color.White.copy(alpha = 0.96f))
            .padding(vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            items.forEach { (id, label, icon) ->
                val active = tab == id
                val color = when (id) {
                    "home" -> Terracota
                    "citas" -> RosaVino
                    "clients" -> Borgoña
                    "prices" -> Dorado
                    "wallet" -> Dorado
                    else -> Color(0xFF7A4A3A)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onTab(id) }.padding(vertical = 4.dp, horizontal = 4.dp),
                ) {
                    Box {
                        Icon(icon as ImageVector, contentDescription = label, tint = if (active) color else Color(0xFFB09A92))
                        if (id == "citas" && badge > 0) {
                            Box(Modifier.align(Alignment.TopEnd).size(8.dp).clip(RoundedCornerShape(100)).background(Terracota))
                        }
                    }
                    Text(
                        label,
                        color = if (active) color else Color(0xFFB09A92),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun PairStudioScreen(vm: StudioViewModel) {
    var error by remember { mutableStateOf("") }
    val scanner = androidx.activity.compose.rememberLauncherForActivityResult(
        com.journeyapps.barcodescanner.ScanContract(),
    ) { result ->
        val raw = result.contents ?: return@rememberLauncherForActivityResult
        val parsed = parseLinkQr(raw)
        if (parsed == null) {
            error = "Ese QR no es de un estudio Studio Nails."
            return@rememberLauncherForActivityResult
        }
        vm.linkStudio(parsed.first, parsed.second)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Vincular estudio") { vm.open(Screen.Settings) }
        Text(
            "Escanea el código QR que genera la manicura en Ajustes.",
            color = LocalAppSoft.current,
            fontFamily = LocalAppFont.current,
            fontSize = 17.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
        )
        if (error.isNotEmpty()) Text(error, fontFamily = LocalAppFont.current, modifier = Modifier.padding(top = 8.dp))
        if (vm.flash.isNotBlank()) Text(vm.flash, fontFamily = LocalAppFont.current, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Escanear código de la manicura") {
            scanner.launch(
                com.journeyapps.barcodescanner.ScanOptions().apply {
                    setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.QR_CODE)
                    setPrompt("Código del estudio")
                    setBeepEnabled(false)
                    setOrientationLocked(true)
                    setCaptureActivity(PortraitCaptureActivity::class.java)
                },
            )
        }
    }
}

@Composable
private fun ShareLinkScreen(vm: StudioViewModel) {
    val book = vm.book
    val payload = linkQrPayload(book.studioId, book.settings.studioName)
    val qr = remember(payload) { encodeLinkQr(payload) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Código para clientas") { vm.open(Screen.Settings) }
        Text(
            "La clienta escanea este código desde Ajustes → Vincular estudio. Después puede agendar por internet.",
            color = LocalAppSoft.current,
            fontFamily = LocalAppFont.current,
            fontSize = 17.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
        )
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(24.dp)).padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(qr.asImageBitmap(), contentDescription = "Código QR del estudio", modifier = Modifier.size(240.dp))
        }
        Spacer(Modifier.height(24.dp))
        PrimaryButton("Listo") { vm.open(Screen.Settings) }
    }
}


@Composable
private fun HistoryScreen(vm: StudioViewModel) {
    val book = vm.book
    val role = book.mode ?: Role.client
    val now = System.currentTimeMillis()
    val source = if (role == Role.client) {
        book.appointments.filter { phoneKey(it.phone) == phoneKey(book.clientPhone) }
    } else {
        book.appointments
    }
    val rows = source
        .filter { it.status == "cancelled" || stamp(it.date, it.time) + appointmentMinutes(book, it) * 60_000L < now }
        .sortedByDescending { stamp(it.date, it.time) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Historial", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
        if (rows.isEmpty()) {
            Text("Todavía no hay citas pasadas.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 18.sp, modifier = Modifier.padding(top = 16.dp))
        }
        rows.forEach { item ->
            Column(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(24.dp)).padding(16.dp),
            ) {
                Text(serviceById(item.serviceId, book.customServices)?.name ?: "Cita", fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current, fontSize = 18.sp)
                Text("${item.name} · ${longDate(item.date)} · ${clockLabel(item.time)}", color = LocalAppSoft.current, fontFamily = LocalAppFont.current)
                Text(
                    when {
                        item.status == "cancelled" -> "Cancelada"
                        item.paid -> "Pagada"
                        else -> "Completada"
                    },
                    color = LocalAppSoft.current,
                    fontFamily = LocalAppFont.current,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    "Eliminar",
                    color = LocalAppSoft.current,
                    fontFamily = LocalAppFont.current,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 12.dp).clickable {
                        vm.commit(deleteHistoryItem(book, item.id))
                    },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}



@Composable
private fun AddServiceScreen(vm: StudioViewModel) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var photoFile by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val id = "img" + System.currentTimeMillis().toString(36)
            val dir = java.io.File(context.filesDir, "services").apply { mkdirs() }
            val out = java.io.File(dir, "$id.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            photoFile = "file:$id.jpg"
            error = ""
        } catch (_: Exception) {
            error = "No se pudo guardar la imagen."
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Nuevo servicio") { vm.open(Screen.Home) }
        Text("Nombre e imagen de referencia para la pantalla principal.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
        PaperField("Nombre del servicio", name, { name = it })
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(16.dp)).clickable {
                picker.launch("image/*")
            }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Attachment, contentDescription = null, tint = Accent)
            Text(
                if (photoFile == null) "  Adjuntar imagen" else "  Imagen lista",
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (photoFile != null) {
            Spacer(Modifier.height(12.dp))
            StudioPhoto(photoFile!!, Modifier.fillMaxWidth().height(180.dp), name)
        }
        if (error.isNotEmpty()) Text(error, fontFamily = LocalAppFont.current, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Guardar servicio") {
            val result = addCustomService(vm.book, name, photoFile ?: "")
            result.onSuccess {
                vm.commit(it)
                vm.open(Screen.Home)
            }.onFailure { error = it.message ?: "No se pudo guardar." }
        }
    }
}

@Composable
private fun InboxScreen(vm: StudioViewModel) {
    val book = vm.book
    var expanded by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Notificaciones") { vm.open(Screen.Home) }
        Text(
            "Avisos del estudio, citas y vinculaciones. Válido para manicura y clienta.",
            color = LocalAppSoft.current,
            fontFamily = LocalAppFont.current,
            fontSize = 15.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        if (book.inbox.isNotEmpty()) {
            Text(
                "Vaciar todas",
                color = Accent,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 8.dp).clickable { vm.clearInbox(); expanded = null },
            )
        }
        if (book.inbox.isEmpty()) {
            Text("No hay notificaciones.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 18.sp, modifier = Modifier.padding(top = 16.dp))
        }
        book.inbox.forEach { item ->
            val open = expanded == item.id
            Column(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(if (item.read) Card else Peach)
                    .border(1.dp, if (open) Accent else Line, RoundedCornerShape(20.dp))
                    .clickable {
                        vm.markInboxRead(item.id)
                        expanded = if (open) null else item.id
                    }
                    .padding(16.dp),
            ) {
                Text(item.title, fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current, fontSize = 18.sp)
                Text(item.body, color = LocalAppSoft.current, fontFamily = LocalAppFont.current, modifier = Modifier.padding(top = 4.dp))
                if (open) {
                    Text(
                        "Eliminar",
                        color = Accent,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 14.dp).clickable {
                            vm.removeInboxItem(item.id)
                            expanded = null
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ClientsScreen(vm: StudioViewModel) {
    val book = vm.book
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Clientes", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
        Text(
            "Aparecen aquí cuando una clienta escanea tu código de vinculación.",
            color = LocalAppSoft.current,
            fontFamily = LocalAppFont.current,
            fontSize = 16.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        if (book.clients.isEmpty()) {
            Text("Todavía no hay clientas vinculadas.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 18.sp)
        }
        book.clients.forEach { client ->
            Column(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(24.dp)).clickable { vm.open(Screen.Client(client.id)) }.padding(16.dp),
            ) {
                Text(client.name, fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current, fontSize = 18.sp)
                Text(prettyPhone(client.phone), color = LocalAppSoft.current, fontFamily = LocalAppFont.current)
            }
        }
        Spacer(Modifier.height(20.dp))
        GhostButton("Agregar ficha manual") { vm.open(Screen.AddClient) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ServicesScreen(vm: StudioViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Servicios") { vm.open(Screen.Home) }
        Spacer(Modifier.height(8.dp))
        servicesOf(vm.book).forEach { service ->
            Column(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(24.dp)).clickable { vm.open(Screen.Citas(service.id)) },
            ) {
                StudioPhoto(service.photo, Modifier.fillMaxWidth().height(180.dp), service.name)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun encodeLinkQr(value: String): Bitmap {
    val matrix = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, 640, 640, mapOf(EncodeHintType.MARGIN to 1))
    val bitmap = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
    for (x in 0 until 640) {
        for (y in 0 until 640) {
            bitmap.setPixel(x, y, if (matrix.get(x, y)) AndroidColor.parseColor("#2B1812") else AndroidColor.parseColor("#FFFCF9"))
        }
    }
    return bitmap
}

private fun slotLengthLabel(mins: Int): String {
    val h = mins / 60
    val m = mins % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> if (h == 1) "1 hora" else "$h horas"
        else -> if (h == 1) "1 h $m min" else "$h h $m min"
    }
}



@Composable
private fun ConfettiOverlay(onDone: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        try {
            val vibrator = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                vibrator?.vibrate(android.os.VibrationEffect.createOneShot(45, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(45)
            }
        } catch (_: Exception) {
        }
        kotlinx.coroutines.delay(1800)
        onDone()
    }
    val colors = listOf(Accent, Champagne, Peach, Sage, Ink)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("¡Listo!", fontFamily = Display, fontSize = 40.sp, color = Accent)
            Text("Cita agendada", color = LocalAppSoft.current, fontFamily = LocalAppFont.current)
        }
        // confeti simple como puntos
        colors.forEachIndexed { i, c ->
            Box(
                Modifier
                    .padding(start = ((i * 37) % 160).dp, top = ((i * 53) % 220).dp)
                    .size((10 + i * 2).dp)
                    .clip(RoundedCornerShape(100))
                    .background(c.copy(alpha = 0.85f)),
            )
        }
    }
}

private val PackWallpapers = listOf(
    "wp01", "wp02", "wp03", "wp04", "wp05", "wp06", "wp07", "wp08", "wp09",
    "wp10", "wp11", "wp12", "wp13", "wp14", "wp15", "wp16", "wp17", "wp18",
)

@Composable
private fun AppWallpaper(wallpaper: String) {
    val context = LocalContext.current
    val bitmap = remember(wallpaper) {
        loadWallpaperBitmap(context, wallpaper)
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.08f)))
    } else {
        Box(Modifier.fillMaxSize().background(Paper))
    }
}

private fun loadWallpaperBitmap(context: android.content.Context, wallpaper: String): android.graphics.Bitmap? {
    if (wallpaper.isBlank()) return null
    return try {
        when {
            wallpaper.startsWith("pack:") -> {
                val id = wallpaper.removePrefix("pack:")
                context.assets.open("wallpapers/$id.jpg").use { BitmapFactory.decodeStream(it) }
            }
            wallpaper.startsWith("file:") -> {
                val name = wallpaper.removePrefix("file:")
                val file = File(context.filesDir, "wallpapers/$name")
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun DesktopScreen(vm: StudioViewModel) {
    val context = LocalContext.current
    val current = vm.book.wallpaper
    var selected by remember(current) { mutableStateOf(current) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
            val out = File(dir, "custom.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            selected = "file:custom.jpg"
        } catch (_: Exception) {
            // ignore
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Personalizar Escritorio") { vm.open(Screen.Settings) }
        Text(
            "Elige el color por defecto o una imagen del pack. Se aplica a todas las pantallas.",
            color = LocalAppSoft.current,
            fontFamily = LocalAppFont.current,
            fontSize = 16.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        )
        // Default color swatch
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Card)
                .border(2.dp, if (selected.isBlank()) Accent else Line, RoundedCornerShape(18.dp))
                .clickable { selected = "" }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Paper)
                    .border(1.dp, Line, RoundedCornerShape(12.dp)),
            )
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text("Color por defecto", fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text("Papel cálido del estudio", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 14.sp)
            }
            if (selected.isBlank()) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = Accent)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Pack de imágenes", fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        // Grid of pack + add
        val columns = 3
        val cells = PackWallpapers + listOf("__add__")
        cells.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { id ->
                    Box(Modifier.weight(1f).aspectRatio(0.72f)) {
                        if (id == "__add__") {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Card)
                                    .border(1.dp, Line, RoundedCornerShape(16.dp))
                                    .clickable { gallery.launch("image/*") },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Galería", tint = Accent, modifier = Modifier.size(32.dp))
                                Text("Galería", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        } else {
                            val key = "pack:$id"
                            val bmp = remember(id) {
                                try {
                                    context.assets.open("wallpapers/$id.jpg").use { BitmapFactory.decodeStream(it) }
                                } catch (_: Exception) {
                                    null
                                }
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(2.dp, if (selected == key) Accent else Line, RoundedCornerShape(16.dp))
                                    .clickable { selected = key },
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Box(Modifier.fillMaxSize().background(Peach))
                                }
                                if (selected == key) {
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(100))
                                            .background(Accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, tint = Paper, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                // fill empty cells in last row
                repeat(columns - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        // Custom preview if selected
        if (selected.startsWith("file:")) {
            Text("Imagen de tu galería seleccionada.", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
        }
        PrimaryButton("Aplicar") {
            vm.setWallpaper(selected)
            vm.open(Screen.Home)
        }
        Spacer(Modifier.height(12.dp))
        GhostButton("Cancelar") { vm.open(Screen.Settings) }
        Spacer(Modifier.height(24.dp))
    }
}


@Composable
private fun PricesScreen(vm: StudioViewModel) {
    val book = vm.book
    val role = book.mode ?: Role.client
    val isHost = role == Role.manicurist
    var expanded by remember { mutableStateOf<String?>(null) }
    var draftName by remember { mutableStateOf("") }
    var draftPrice by remember { mutableStateOf("") }
    var draftPhoto by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: return@rememberLauncherForActivityResult
            val raw = stream.use { it.readBytes() }
            // Comprimir para enviar por MQTT a la clienta
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@rememberLauncherForActivityResult
            val max = 640
            val scale = minOf(1f, max.toFloat() / maxOf(bitmap.width, bitmap.height))
            val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
            val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
            val scaled = android.graphics.Bitmap.createScaledBitmap(bitmap, w, h, true)
            val baos = java.io.ByteArrayOutputStream()
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 72, baos)
            val b64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
            draftPhoto = "data:image/jpeg;base64,$b64"
        } catch (_: Exception) {
        }
    }

    fun openEdit(id: String?, name: String, cents: Int, photo: String) {
        editingId = id
        draftName = name
        draftPrice = if (cents > 0) (cents / 100.0).let { if (it == it.toLong().toDouble()) it.toLong().toString() else "%.2f".format(it) } else ""
        draftPhoto = photo
        expanded = id ?: "__new__"
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Precios", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
            Text(
                if (isHost) "Tarjetas de servicios y precios. Toca una para editar." else "Lista de servicios y precios del estudio.",
                color = LocalAppSoft.current,
                fontFamily = LocalAppFont.current,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
            if (book.priceServices.isEmpty()) {
                Text(
                    if (isHost) "Todavía no hay precios. Usa + para agregar." else "La manicura aún no publicó precios.",
                    color = LocalAppSoft.current,
                    fontFamily = LocalAppFont.current,
                    fontSize = 17.sp,
                )
            }
            book.priceServices.forEach { item ->
                val open = expanded == item.id
                Column(
                    Modifier
                        .padding(bottom = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Card)
                        .border(1.dp, if (open) Accent else Line, RoundedCornerShape(18.dp))
                        .clickable {
                            if (!isHost) return@clickable
                            if (open) expanded = null
                            else openEdit(item.id, item.name, item.cents, item.photo)
                        }
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Peach)) {
                            if (item.photo.isNotBlank()) {
                                StudioPhoto(item.photo, Modifier.fillMaxSize(), item.name)
                            }
                        }
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Text(item.name, fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            Text(formatMoney(item.cents), color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 15.sp)
                        }
                    }
                    if (isHost && open) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Peach)
                                    .clickable { picker.launch("image/*") },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (draftPhoto.isNotBlank()) StudioPhoto(draftPhoto, Modifier.fillMaxSize(), draftName)
                                else Icon(Icons.Outlined.Attachment, contentDescription = "Imagen", tint = Accent)
                            }
                            Text("  Imagen (presilla)", color = LocalAppSoft.current, fontFamily = LocalAppFont.current, fontSize = 14.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        PaperField("Nombre", draftName, { draftName = it })
                        Spacer(Modifier.height(8.dp))
                        PaperField("Precio (USD)", draftPrice, { draftPrice = it }, keyboard = androidx.compose.ui.text.input.KeyboardType.Decimal)
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton("Guardar") {
                            val cents = parseMoney(draftPrice) ?: 0
                            vm.upsertPriceService(editingId, draftName, cents, draftPhoto)
                            expanded = null
                        }
                        if (editingId != null) {
                            Spacer(Modifier.height(8.dp))
                            GhostButton("Eliminar") {
                                vm.removePriceService(editingId!!)
                                expanded = null
                            }
                        }
                    }
                }
            }
            // form nuevo
            if (isHost && expanded == "__new__") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Card)
                        .border(1.dp, Accent, RoundedCornerShape(18.dp))
                        .padding(12.dp),
                ) {
                    Text("Nuevo servicio", fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).background(Peach).clickable { picker.launch("image/*") },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (draftPhoto.isNotBlank()) StudioPhoto(draftPhoto, Modifier.fillMaxSize(), "nuevo")
                            else Icon(Icons.Outlined.Attachment, contentDescription = null, tint = Accent)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PaperField("Nombre", draftName, { draftName = it })
                    Spacer(Modifier.height(8.dp))
                    PaperField("Precio (USD)", draftPrice, { draftPrice = it }, keyboard = androidx.compose.ui.text.input.KeyboardType.Decimal)
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Guardar") {
                        val cents = parseMoney(draftPrice) ?: 0
                        vm.upsertPriceService(null, draftName, cents, draftPhoto)
                        expanded = null
                    }
                    Spacer(Modifier.height(8.dp))
                    GhostButton("Cancelar") { expanded = null }
                }
            }
            Spacer(Modifier.height(80.dp))
        }
        if (isHost) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .size(56.dp)
                    .clip(RoundedCornerShape(100))
                    .background(Accent)
                    .clickable { openEdit(null, "", 0, "") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Agregar", tint = OnAccent)
            }
        }
    }
}
