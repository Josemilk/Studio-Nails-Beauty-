package com.studionails.beauty.ui

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.studionails.beauty.data.BookStore
import com.studionails.beauty.model.Appointment
import com.studionails.beauty.model.BookInput
import com.studionails.beauty.model.BookState
import com.studionails.beauty.model.HeldRedeem
import com.studionails.beauty.model.Role
import com.studionails.beauty.model.WalletTicket
import com.studionails.beauty.model.applyClientOp
import com.studionails.beauty.model.applySharedSnapshot
import com.studionails.beauty.model.book
import com.studionails.beauty.model.cancel
import com.studionails.beauty.model.clientBookOpJson
import com.studionails.beauty.model.clientCancelOpJson
import com.studionails.beauty.model.helloJson
import com.studionails.beauty.model.isHost
import com.studionails.beauty.model.makeId
import com.studionails.beauty.model.newDeviceId
import com.studionails.beauty.model.newStudioId
import com.studionails.beauty.model.phoneKey
import com.studionails.beauty.model.rejectOpJson
import com.studionails.beauty.model.sharedSnapshotJson
import com.studionails.beauty.network.DeskClient
import com.studionails.beauty.network.DeskReceipt
import com.studionails.beauty.network.StudioMesh
import com.studionails.beauty.model.walletResultJson
import com.studionails.beauty.model.clientWalletOpJson
import com.studionails.beauty.network.NetMonitor
import com.studionails.beauty.notify.Reminders
import com.studionails.beauty.qr.TicketClaim
import com.studionails.beauty.server.DeskServer
import com.studionails.beauty.wallet.DeskLedger
import com.studionails.beauty.wallet.DeskQuote
import org.json.JSONObject
import kotlin.concurrent.thread

sealed interface Screen {
    data object Gate : Screen
    data object Home : Screen
    data class Citas(val serviceId: String? = null) : Screen
    data object Wallet : Screen
    data object Prices : Screen
    data object History : Screen
    data object Services : Screen
    data class Detail(val id: String, val back: String) : Screen
    data object Settings : Screen
    data object Hours : Screen
    data class Amount(val kind: String, val clientId: String? = null) : Screen
    data class Qr(val ticketId: String) : Screen
    data class Scan(val kind: String) : Screen
    data class Client(val id: String) : Screen
    data object AddClient : Screen
    data object PairStudio : Screen
    data object ShareLink : Screen
    data object Clients : Screen
    data object Inbox : Screen
    data object Desktop : Screen
    data object AddService : Screen
}

class StudioViewModel(app: Application) : AndroidViewModel(app) {
    private val store = BookStore(app)
    private val ledger = DeskLedger(app)
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var deskOpen = false
    private val server = DeskServer(ledger, { next -> main.post { persist(next, publish = true) } }, { deskOpen })
    private val mesh = StudioMesh(
        onMessage = { topic, body -> main.post { handleMesh(topic, body) } },
        onStatus = { online, detail -> main.post { onMeshStatus(online, detail) } },
    )
    private val netMonitor = NetMonitor(app) { online -> main.post { onNetStatus(online) } }

    var book by mutableStateOf(ledger.attach(ensureIds(store.load())))
        private set
    var screen by mutableStateOf<Screen>(
        if (book.mode == null) Screen.Gate else Screen.Home,
    )
        private set
    var meshOnline by mutableStateOf(false)
        private set
    var meshDetail by mutableStateOf("Sin conexión")
        private set
    var netOnline by mutableStateOf(false)
        private set
    var flash by mutableStateOf("")
        private set
    private val backStack = mutableListOf<Screen>()
    var celebrate by mutableStateOf(false)
        private set

    init {
        deskOpen = book.mode == Role.manicurist
        Reminders.sync(app, book)
        netMonitor.start()
        netOnline = netMonitor.isOnline()
        thread(name = "desk-start", isDaemon = true) { server.start() }
        retryHeld()
        if (book.studioId.isNotBlank() && book.deviceId.isNotBlank()) {
            mesh.connect(book.studioId, book.deviceId)
            if (isHost(book)) publishSnapshot(book)
        }
    }

    fun isDesk() = book.mode == Role.manicurist && ledger.isDesk()

    fun deskUrl() = server.url()


    private fun onMeshStatus(online: Boolean, detail: String) {
        meshOnline = online
        meshDetail = detail
        if (online) {
            flushOutbound()
            retryHeld()
        }
    }

    private fun onNetStatus(online: Boolean) {
        netOnline = online
        if (online) {
            // Reintenta mesh y cola cuando vuelve internet (datos o Wi‑Fi)
            if (book.studioId.isNotBlank() && book.deviceId.isNotBlank()) {
                mesh.connect(book.studioId, book.deviceId)
            }
            main.postDelayed({
                flushOutbound()
                retryHeld()
            }, 800)
        }
    }

    /** Reenvía operaciones pendientes (citas, cancelaciones, billetera) por MQTT. */
    private fun flushOutbound() {
        val studio = book.studioId
        if (studio.isBlank()) return
        if (!meshOnline && !netOnline) return
        val queue = book.outboundQueue
        if (queue.isEmpty()) return
        queue.forEach { payload -> mesh.publishOps(studio, payload) }
        // Mantener cola hasta confirmación (snap / wallet result); no vaciar aquí
        if (isHost(book)) publishSnapshot(book)
    }

    private fun enqueueOutbound(payload: String, opId: String): BookState {
        val ops = (book.pendingOps + opId).distinct()
        val queue = (book.outboundQueue + payload).distinct()
        return book.copy(pendingOps = ops, outboundQueue = queue)
    }

    private fun dropOutbound(opId: String, payloadContains: String? = null): BookState {
        val ops = book.pendingOps.filterNot { it == opId }
        val queue = if (payloadContains == null) {
            book.outboundQueue.filterNot { it.contains("\"id\":\"$opId\"") || it.contains("\"requestId\":\"$opId\"") }
        } else {
            book.outboundQueue.filterNot { it.contains(payloadContains) }
        }
        return book.copy(pendingOps = ops, outboundQueue = queue)
    }

    fun open(next: Screen) {
        if (next != screen && screen !is Screen.Gate) {
            backStack.add(screen)
            if (backStack.size > 40) backStack.removeAt(0)
        }
        screen = next
    }

    fun goBack(): Boolean {
        if (backStack.isNotEmpty()) {
            screen = backStack.removeAt(backStack.lastIndex)
            return true
        }
        if (book.mode != null && screen !is Screen.Home && screen !is Screen.Gate) {
            screen = Screen.Home
            return true
        }
        return false
    }

    fun clearFlash() {
        flash = ""
    }

    fun voidTicket(id: String) {
        persist(ledger.voidTicket(book, id), publish = true)
    }

    fun voidMove(id: String) {
        persist(ledger.voidMove(book, id), publish = true)
    }

    fun clearCelebrate() {
        celebrate = false
    }

    fun upsertPriceService(id: String?, name: String, cents: Int, photo: String) {
        val clean = name.trim()
        if (clean.length < 2) {
            flash = "Escribe el nombre del servicio"
            return
        }
        if (cents < 0) {
            flash = "Precio inválido"
            return
        }
        val list = book.priceServices.toMutableList()
        val sid = id?.ifBlank { null } ?: ("ps" + System.currentTimeMillis().toString(36))
        val idx = list.indexOfFirst { it.id == sid }
        val item = com.studionails.beauty.model.PriceService(sid, clean, cents, photo)
        if (idx >= 0) list[idx] = item else list += item
        persist(book.copy(priceServices = list, revision = book.revision + 1), publish = true)
        flash = "Precio guardado"
    }

    fun removePriceService(id: String) {
        persist(
            book.copy(priceServices = book.priceServices.filterNot { it.id == id }, revision = book.revision + 1),
            publish = true,
        )
    }

    fun refreshNow() {
        // Sincroniza cola, notificaciones y snapshot del estudio
        flushOutbound()
        if (isHost(book) && book.studioId.isNotBlank()) {
            publishSnapshot(book)
        }
        Reminders.sync(getApplication(), book)
        flash = "Actualizado exitosamente"
        notice("Actualizado", "Datos y notificaciones sincronizados.")
    }

    fun setTextAppearance(colorHex: String, style: String) {
        persist(book.copy(textColor = colorHex, textStyle = style), publish = false)
        flash = "Texto actualizado"
    }

    fun setWallpaper(value: String) {
        persist(book.copy(wallpaper = value), publish = false)
        flash = if (value.isBlank()) "Fondo por defecto" else "Escritorio actualizado"
    }

    fun clearInbox() {
        persist(com.studionails.beauty.model.clearInbox(book), publish = false)
    }

    fun markFiredNoticeRead(id: String) {
        if (id.isBlank() || id in book.readIds) return
        persist(book.copy(readIds = book.readIds + id), publish = false)
    }

    fun markInboxRead(id: String) {
        persist(com.studionails.beauty.model.markNoticeRead(book, id), publish = false)
    }

    fun removeInboxItem(id: String) {
        persist(com.studionails.beauty.model.removeNotice(book, id), publish = false)
    }

    private fun notice(title: String, body: String) {
        persist(com.studionails.beauty.model.pushNotice(book, title, body), publish = false)
    }

    fun commit(next: BookState, publish: Boolean = true) {
        persist(ledger.note(next), publish = publish)
    }

    fun choose(role: Role) {
        val withIds = ensureIds(book)
        val next = if (role == Role.manicurist) {
            withIds.copy(
                mode = role,
                studioId = withIds.studioId.ifBlank { newStudioId() },
            )
        } else {
            withIds.copy(mode = role)
        }
        persist(next, publish = role == Role.manicurist)
        if (next.studioId.isNotBlank()) mesh.connect(next.studioId, next.deviceId)
        screen = Screen.Home
        if (role == Role.manicurist && next.studioId.isNotBlank()) {
            mesh.publishHello(next.studioId, helloJson(next.deviceId, next.settings.ownerName, next.settings.ownerPhone, "manicurist"))
            publishSnapshot(next)
        }
    }

    fun linkStudio(studioId: String, studioName: String) {
        val id = studioId.trim()
        if (id.length < 4) {
            flash = "Ese código de estudio no es válido."
            return
        }
        val next = ensureIds(book).copy(
            mode = book.mode ?: Role.client,
            studioId = id,
            settings = book.settings.copy(studioName = studioName.ifBlank { book.settings.studioName }),
        )
        persist(next, publish = false)
        mesh.connect(next.studioId, next.deviceId)
        mesh.publishHello(next.studioId, helloJson(next.deviceId, next.clientName, next.clientPhone, "client"))
        screen = Screen.Home
        flash = "Vinculación exitosa"
        notice("Vinculación exitosa", "Quedaste vinculada a ${next.settings.studioName.ifBlank { "el estudio" }}.")
    }

    /** Agenda una cita: host la aplica ya; clienta la envía por internet. */
    fun requestBook(input: BookInput, onDone: (String) -> Unit) {
        if (book.mode == Role.manicurist) {
            book(book, input).onSuccess {
                persist(it.copy(revision = book.revision + 1), publish = true)
                notice("Nueva cita", "${input.name} · ${input.date} ${input.time}")
                onDone("")
            }.onFailure { onDone(it.message ?: "No se pudo agendar.") }
            return
        }
        if (book.studioId.isBlank()) {
            onDone("Primero vincula el estudio de la manicura.")
            return
        }
        val appointment = Appointment(
            id = input.id,
            date = input.date,
            time = input.time,
            name = input.name.trim(),
            phone = com.studionails.beauty.model.phoneKey(input.phone),
            serviceId = input.serviceId,
            paid = false,
            status = "booked",
            createdAt = input.now,
            createdBy = Role.client,
        )
        // Validación local optimista contra la última copia recibida
        val check = book(book, input)
        if (check.isFailure) {
            onDone(check.exceptionOrNull()?.message ?: "No se pudo agendar.")
            return
        }
        val opId = appointment.id
        val payload = clientBookOpJson(opId, appointment)
        // Optimista local + cola durable para no perder la reserva offline
        val optimistic = book(book, input).getOrElse { book }
        val queued = optimistic.copy(
            pendingOps = (book.pendingOps + opId).distinct(),
            outboundQueue = (book.outboundQueue + payload).distinct(),
            revision = book.revision,
        )
        persist(queued, publish = false)
        mesh.publishOps(book.studioId, payload)
        celebrate = true
        flash = if (netOnline || meshOnline) "Cita agendada" else "Sin conexión. Se registrará al reconectar."
        notice(
            "Cita agendada",
            if (netOnline || meshOnline) "Tu cita del ${input.date} a las ${input.time} quedó registrada."
            else "Reserva guardada sin conexión. Se enviará automáticamente al restablecer internet.",
        )
        onDone("")
        if (!meshOnline && book.studioId.isNotBlank()) {
            mesh.connect(book.studioId, book.deviceId)
            main.postDelayed({ flushOutbound() }, 2000)
        }
    }

    fun requestCancel(appointmentId: String, onDone: (String) -> Unit) {
        val now = System.currentTimeMillis()
        if (book.mode == Role.manicurist) {
            persist(cancel(book, appointmentId, Role.manicurist, now).copy(revision = book.revision + 1), publish = true)
            notice("Cita cancelada", "Cancelaste un turno de la agenda.")
            onDone("")
            return
        }
        if (book.studioId.isBlank()) {
            onDone("Primero vincula el estudio.")
            return
        }
        val existing = book.appointments.find { it.id == appointmentId }
        if (existing == null || existing.status != "booked") {
            onDone("Esa cita ya no está activa.")
            return
        }
        val opId = "cancel:$appointmentId"
        val payload = clientCancelOpJson(opId, appointmentId, Role.client, now)
        // Optimista local: pasa a historial como cancelada; cola hasta ACK del host
        val local = cancel(book, appointmentId, Role.client, now)
        persist(
            local.copy(
                pendingOps = (book.pendingOps + opId).distinct(),
                outboundQueue = (book.outboundQueue + payload).distinct(),
            ),
            publish = false,
        )
        mesh.publishOps(book.studioId, payload)
        if (netOnline || meshOnline) {
            flash = "En espera"
            notice("En espera", "Cancelación en curso. Se confirma al llegar al estudio.")
        } else {
            flash = "En espera"
            notice("En espera", "Sin conexión. La cancelación se enviará al reconectar.")
        }
        onDone("")
        main.postDelayed({ flushOutbound() }, 1200)
        main.postDelayed({ flushOutbound() }, 4000)
    }

    fun issueTicket(kind: String, cents: Int, phone: String, name: String): Result<WalletTicket> {
        val now = System.currentTimeMillis()
        val result = ledger.issue(book, kind, cents, phone, name, now)
        result.onSuccess { (next, _) -> persist(next, publish = true) }
        return result.map { it.second }
    }

    fun redeem(claim: TicketClaim, phone: String, name: String, requestId: String): Result<Int> {
        if (isDesk()) {
            val redeemed = ledger.redeem(claim, phone, name, requestId, System.currentTimeMillis())
            return redeemed.fold(
                onSuccess = { result ->
                    persist(remembered(result.state, phone, name, result.balance, claim.host), publish = true)
                    notice(
                        if (claim.kind == "topup") "Recarga lista" else "Cobro listo",
                        "${name.ifBlank { "Clienta" }} · operación confirmada.",
                    )
                    Result.success(result.balance)
                },
                onFailure = { Result.failure(it) },
            )
        }
        // Clienta: siempre por internet (datos móviles o Wi‑Fi) vía mesh MQTT
        if (book.studioId.isBlank()) {
            return Result.failure(IllegalArgumentException("Vincula el estudio de la manicura para recargar o pagar."))
        }
        val payload = clientWalletOpJson(
            requestId = requestId,
            ticketId = claim.id,
            kind = claim.kind,
            cents = claim.cents,
            expiresAt = claim.expiresAt,
            nonce = claim.nonce,
            phone = phone,
            name = name,
        )
        val held = HeldRedeem(
            requestId = requestId,
            id = claim.id,
            kind = claim.kind,
            cents = claim.cents,
            expiresAt = claim.expiresAt,
            nonce = claim.nonce,
            host = claim.host.ifBlank { book.deskHost },
            phone = phone,
            name = name,
        )
        persist(
            book.copy(
                heldRedeem = held,
                pendingOps = (book.pendingOps + requestId).distinct(),
                outboundQueue = (book.outboundQueue + payload).distinct(),
            ),
            publish = false,
        )
        mesh.publishOps(book.studioId, payload)
        if (!meshOnline) {
            mesh.connect(book.studioId, book.deviceId)
            main.postDelayed({ flushOutbound() }, 1500)
        }
        return Result.failure(
            IllegalArgumentException(
                if (netOnline || meshOnline) "Confirmando con la manicura…"
                else "Sin conexión. La recarga o cobro se completará al restablecer internet.",
            ),
        )
    }

    fun quote(claim: TicketClaim): Result<DeskQuote> {
        if (isDesk()) return ledger.quote(claim, System.currentTimeMillis())
        // Por datos móviles usamos el valor firmado en el QR; la manicura valida al canjear.
        if (claim.cents > 0) {
            return Result.success(DeskQuote(claim.cents, claim.kind, claim.expiresAt, ""))
        }
        val host = claim.host.ifBlank { book.deskHost }
        if (host.startsWith("http")) return DeskClient.quote(host, claim)
        return Result.failure(IllegalArgumentException("Código sin importe. Pide un QR nuevo a la manicura."))
    }

    fun retryHeld() {
        val held = book.heldRedeem ?: return
        if (book.studioId.isBlank()) return
        val payload = clientWalletOpJson(
            requestId = held.requestId,
            ticketId = held.id,
            kind = held.kind,
            cents = held.cents,
            expiresAt = held.expiresAt,
            nonce = held.nonce,
            phone = held.phone,
            name = held.name,
        )
        val withQueue = book.copy(
            outboundQueue = (book.outboundQueue + payload).distinct(),
            pendingOps = (book.pendingOps + held.requestId).distinct(),
        )
        if (withQueue.outboundQueue != book.outboundQueue) persist(withQueue, publish = false)
        mesh.publishOps(book.studioId, payload)
        // Fallback LAN si aún hay deskHost HTTP
        val host = held.host
        if (host.startsWith("http")) {
            thread(name = "held-retry-lan", isDaemon = true) {
                val claim = TicketClaim(held.id, held.kind, held.cents, held.expiresAt, held.nonce, held.host)
                val result = DeskClient.redeem(host, claim, held.phone, held.name, held.requestId)
                main.post {
                    if (book.heldRedeem?.requestId != held.requestId) return@post
                    result.onSuccess { receipt ->
                        applyWalletReceipt(held.phone, held.name, host, receipt)
                    }
                }
            }
        }
    }

    private fun applyWalletReceipt(phone: String, name: String, host: String, receipt: com.studionails.beauty.network.DeskReceipt) {
        val key = phoneKey(phone)
        val others = book.moves.filter { phoneKey(it.phone) != key }
        val rid = book.heldRedeem?.requestId
        val cleared = book.copy(
            moves = receipt.moves + others,
            heldRedeem = null,
            confirmedBalance = receipt.balance,
            pendingOps = book.pendingOps.filterNot { it == rid },
            outboundQueue = book.outboundQueue.filterNot {
                rid != null && (it.contains(rid))
            },
        )
        commit(remembered(cleared, phone, name, receipt.balance, host), publish = false)
        flash = "Billetera actualizada"
        notice("Billetera", "Operación confirmada. Saldo ${receipt.balance / 100.0}")
    }

    fun refreshBalance() {
        val host = book.deskHost
        val phone = book.clientPhone
        if (isDesk() || !host.startsWith("http") || phoneKey(phone).length < 10) return
        val current = book
        thread(name = "desk-balance", isDaemon = true) {
            val result = DeskClient.balance(host, phone)
            main.post {
                result.onSuccess { (balance, moves) ->
                    val key = phoneKey(phone)
                    val others = book.moves.filter { phoneKey(it.phone) != key }
                    if (book.deskHost == current.deskHost) commit(book.copy(moves = moves + others, confirmedBalance = balance), publish = false)
                }
            }
        }
    }

    private fun handleMesh(topic: String, body: String) {
        val studio = book.studioId
        if (studio.isBlank()) return
        when {
            topic.endsWith("/ops") && isHost(book) -> onHostOp(body)
            topic.endsWith("/snap") && book.mode == Role.client -> onClientSnap(body)
            topic.endsWith("/reject") && book.mode == Role.client -> onClientReject(body)
            topic.endsWith("/hello") && isHost(book) -> onHostHello(body)
        }
    }

    private fun onHostHello(body: String) {
        val json = runCatching { org.json.JSONObject(body) }.getOrNull() ?: return
        if (json.optString("role") != "client") {
            publishSnapshot(book)
            return
        }
        val name = json.optString("name")
        val phone = json.optString("phone")
        val next = com.studionails.beauty.model.upsertLinkedClient(book, name, phone)
        if (next.clients != book.clients) {
            persist(next.copy(revision = book.revision + 1), publish = true)
            flash = "Clienta vinculada"
            notice("Clienta vinculada", "${name.ifBlank { "Nueva clienta" }} se unió al estudio.")
        } else {
            publishSnapshot(book)
        }
    }

    private fun onHostOp(body: String) {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return
        val opId = root.optString("id")
        if (root.optString("kind") == "wallet_redeem") {
            handleHostWallet(root)
            return
        }
        val (next, error) = applyClientOp(book, body, System.currentTimeMillis())
        if (error != null) {
            if (opId.isNotBlank()) mesh.publishReject(book.studioId, rejectOpJson(opId, error))
            return
        }
        if (next.revision != book.revision) {
            persist(next, publish = true)
            val kind = runCatching { org.json.JSONObject(body).optString("kind") }.getOrDefault("")
            if (kind == "cancel") {
                flash = "Cita cancelada por clienta"
                notice("Cita cancelada", "Una clienta canceló su turno.")
            } else {
                flash = "Agenda actualizada"
                notice("Nueva cita", "Una clienta agendó un turno.")
            }
        }
    }

    private fun handleHostWallet(root: JSONObject) {
        val requestId = root.optString("requestId").ifBlank { root.optString("id") }
        val claim = TicketClaim(
            id = root.optString("ticketId"),
            kind = root.optString("ticketKind"),
            cents = root.optInt("cents"),
            expiresAt = root.optLong("expiresAt"),
            nonce = root.optString("nonce"),
            host = "",
        )
        val phone = root.optString("phone")
        val name = root.optString("name")
        val redeemed = ledger.redeem(claim, phone, name, requestId, System.currentTimeMillis())
        redeemed.onSuccess { result ->
            persist(result.state, publish = true)
            mesh.publishReject(
                book.studioId,
                walletResultJson(requestId, true, result.balance, move = result.move, moves = result.state.moves.filter { phoneKey(it.phone) == phoneKey(phone) }),
            )
            flash = "Billetera: operación de clienta"
            notice("Billetera", "${name.ifBlank { "Clienta" }} · ${if (claim.kind == "topup") "recarga" else "pago"} confirmado.")
        }.onFailure { err ->
            mesh.publishReject(
                book.studioId,
                walletResultJson(requestId, false, error = err.message ?: "No se pudo completar."),
            )
        }
    }

    private fun onClientSnap(body: String) {
        val merged = applySharedSnapshot(book, body) ?: return
        val confirmedIds = merged.appointments.map { it.id }.toSet()
        val stillPending = merged.pendingOps.filter { id ->
            if (id.startsWith("cancel:")) {
                val ap = id.removePrefix("cancel:")
                merged.appointments.any { it.id == ap && it.status == "booked" }
            } else {
                id !in confirmedIds && !id.startsWith("m") // keep wallet request ids until wallet result
            }
        }
        // Quitar de la cola los book ya reflejados en el snapshot
        val stillQueue = merged.outboundQueue.filter { payload ->
            val isBook = payload.contains("\"kind\":\"book\"")
            if (!isBook) return@filter true
            confirmedIds.none { payload.contains(it) }
        }
        val next = merged.copy(pendingOps = stillPending, outboundQueue = stillQueue)
        val hadCancel = book.pendingOps.any { it.startsWith("cancel:") }
        val stillCancel = stillPending.any { it.startsWith("cancel:") }
        if (next.revision != book.revision || next.appointments != book.appointments || next.outboundQueue != book.outboundQueue || next.pendingOps != book.pendingOps) {
            persist(next, publish = false)
            when {
                hadCancel && !stillCancel -> {
                    flash = "Cita cancelada"
                    // Un solo aviso: el Notice estable cancel-{id} + readIds evita repetición
                }
                flash.contains("Esperando") || flash.contains("enviada") || flash.contains("Cancelación") || flash.contains("reconectar") || flash == "En espera" -> {
                    if (!stillCancel) flash = "Agenda sincronizada"
                }
            }
        }
    }

    private fun onClientReject(body: String) {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return
        if (json.optString("t") == "wallet" || json.has("balance") && json.has("requestId")) {
            handleClientWalletResult(json)
            return
        }
        val id = json.optString("id")
        val error = json.optString("error", "No se pudo completar.")
        persist(
            book.copy(
                pendingOps = book.pendingOps.filterNot { it == id },
                outboundQueue = book.outboundQueue.filterNot { it.contains(id) },
            ),
            publish = false,
        )
        flash = error
        notice("No se pudo completar", error)
    }

    private fun handleClientWalletResult(json: JSONObject) {
        val requestId = json.optString("requestId").ifBlank { json.optString("id") }
        if (!json.optBoolean("ok")) {
            persist(
                book.copy(
                    heldRedeem = if (book.heldRedeem?.requestId == requestId) null else book.heldRedeem,
                    pendingOps = book.pendingOps.filterNot { it == requestId },
                    outboundQueue = book.outboundQueue.filterNot { it.contains(requestId) },
                ),
                publish = false,
            )
            flash = json.optString("error", "No se pudo completar la operación.")
            notice("Billetera", flash)
            return
        }
        val balance = json.optInt("balance")
        val moves = json.optJSONArray("moves")
        val parsedMoves = mutableListOf<com.studionails.beauty.model.WalletMove>()
        if (moves != null) {
            for (i in 0 until moves.length()) {
                val m = moves.getJSONObject(i)
                parsedMoves += com.studionails.beauty.model.WalletMove(
                    id = m.optString("id"),
                    phone = m.optString("phone"),
                    name = m.optString("name"),
                    kind = m.optString("kind"),
                    cents = m.optInt("cents"),
                    at = m.optLong("at"),
                    ticketId = m.optString("ticketId"),
                    requestId = m.optString("requestId"),
                )
            }
        }
        val held = book.heldRedeem
        val phone = held?.phone ?: book.clientPhone
        val name = held?.name ?: book.clientName
        val key = phoneKey(phone)
        val others = book.moves.filter { phoneKey(it.phone) != key }
        val useMoves = if (parsedMoves.isNotEmpty()) parsedMoves + others else book.moves
        persist(
            remembered(
                book.copy(
                    moves = useMoves,
                    heldRedeem = null,
                    confirmedBalance = balance,
                    pendingOps = book.pendingOps.filterNot { it == requestId },
                    outboundQueue = book.outboundQueue.filterNot { it.contains(requestId) },
                ),
                phone,
                name,
                balance,
                held?.host ?: book.deskHost,
            ),
            publish = false,
        )
        val wasTopup = held?.kind == "topup" || parsedMoves.any { it.kind == "topup" && it.requestId == requestId }
        flash = if (wasTopup) "Recarga exitosa" else "Pago exitoso"
        notice(flash, "Saldo actualizado.")
    }

    private fun publishSnapshot(state: BookState) {
        if (!isHost(state) || state.studioId.isBlank()) return
        mesh.publishSnap(state.studioId, sharedSnapshotJson(state))
    }

    private fun ensureIds(state: BookState): BookState {
        var next = state
        if (next.deviceId.isBlank()) next = next.copy(deviceId = newDeviceId())
        return next
    }

    override fun onCleared() {
        server.stop()
        mesh.disconnect()
        netMonitor.stop()
    }

    private fun remembered(state: BookState, phone: String, name: String, balance: Int, host: String): BookState {
        val key = phoneKey(phone)
        val asClient = state.mode == Role.client
        return state.copy(
            confirmedBalance = balance,
            deskHost = host.ifBlank { state.deskHost },
            clientPhone = if (asClient && key.length >= 10) key else state.clientPhone,
            clientName = if (asClient && name.isNotBlank()) name.trim() else state.clientName,
        )
    }

    private fun isOffline(error: Throwable) = error.message?.startsWith("No llego") == true

    private fun absorbReminders(state: BookState): BookState {
        val role = state.mode ?: return state
        val now = System.currentTimeMillis()
        val fired = com.studionails.beauty.model.firedNotices(state, role, now)
        var next = state
        fired.forEach { n ->
            if (n.id in next.readIds) return@forEach
            if (next.inbox.any { it.id == n.id }) return@forEach
            next = com.studionails.beauty.model.pushNotice(next, n.title, n.body, n.at).let { withNote ->
                // force notice id to match reminder id for dedupe
                withNote.copy(
                    inbox = withNote.inbox.mapIndexed { i, item ->
                        if (i == 0) item.copy(id = n.id) else item
                    },
                    readIds = withNote.readIds + n.id,
                )
            }
        }
        return next
    }

    /** Convierte file: local a data: base64 para que la clienta vea la imagen. */
    private fun embedPricePhotos(state: BookState): BookState {
        val ctx = getApplication<Application>()
        val next = state.priceServices.map { s ->
            val photo = s.photo
            if (photo.startsWith("data:image") || photo.isBlank()) return@map s
            if (!photo.startsWith("file:")) return@map s
            try {
                val rel = photo.removePrefix("file:")
                val file = if (rel.contains("/")) java.io.File(ctx.filesDir, rel)
                else java.io.File(ctx.filesDir, "prices/$rel")
                if (!file.exists()) {
                    val alt = java.io.File(ctx.filesDir, "services/$rel")
                    if (!alt.exists()) return@map s
                    return@map s.copy(photo = fileToDataUri(alt))
                }
                s.copy(photo = fileToDataUri(file))
            } catch (_: Exception) {
                s
            }
        }
        return state.copy(priceServices = next)
    }

    private fun fileToDataUri(file: java.io.File): String {
        val raw = file.readBytes()
        val bmp = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return ""
        val max = 640
        val scale = minOf(1f, max.toFloat() / maxOf(bmp.width, bmp.height).toFloat())
        val w = (bmp.width * scale).toInt().coerceAtLeast(1)
        val h = (bmp.height * scale).toInt().coerceAtLeast(1)
        val scaled = android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true)
        val baos = java.io.ByteArrayOutputStream()
        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 72, baos)
        val b64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }

    private fun persist(next: BookState, publish: Boolean) {
        deskOpen = next.mode == Role.manicurist
        val absorbed = absorbReminders(next)
        val previous = book
        book = absorbed
        store.save(absorbed)
        val context = getApplication<Application>()
        Reminders.sync(context, absorbed)
        val shown = Reminders.flashNew(context, previous, absorbed)
        var next = absorbed
        if (shown.isNotEmpty()) {
            next = next.copy(readIds = (next.readIds + shown).distinct())
            book = next
            store.save(next)
        }
        if (publish && isHost(next)) publishSnapshot(next)
        if (next.studioId.isNotBlank() && next.deviceId.isNotBlank() &&
            (previous.studioId != next.studioId || previous.deviceId != next.deviceId)
        ) {
            mesh.connect(next.studioId, next.deviceId)
        }
    }
}
