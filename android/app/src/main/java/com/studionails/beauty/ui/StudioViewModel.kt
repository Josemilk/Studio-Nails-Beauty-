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
import com.studionails.beauty.network.StudioMesh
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
        onStatus = { online, detail -> main.post { meshOnline = online; meshDetail = detail } },
    )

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
    var flash by mutableStateOf("")
        private set
    private val backStack = mutableListOf<Screen>()
    var celebrate by mutableStateOf(false)
        private set

    init {
        deskOpen = book.mode == Role.manicurist
        Reminders.sync(app, book)
        thread(name = "desk-start", isDaemon = true) { server.start() }
        retryHeld()
        if (book.studioId.isNotBlank() && book.deviceId.isNotBlank()) {
            mesh.connect(book.studioId, book.deviceId)
            if (isHost(book)) publishSnapshot(book)
        }
    }

    fun isDesk() = book.mode == Role.manicurist && ledger.isDesk()

    fun deskUrl() = server.url()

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

    fun clearInbox() {
        persist(com.studionails.beauty.model.clearInbox(book), publish = false)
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
        val next = book.copy(pendingOps = (book.pendingOps + opId).distinct())
        persist(next, publish = false)
        mesh.publishOps(book.studioId, payload)
        celebrate = true
        flash = "Cita agendada"
        notice("Cita agendada", "Tu cita del ${input.date} a las ${input.time} quedó registrada.")
        onDone("")
        // Reintento breve si aún no conectó
        if (!meshOnline) {
            mesh.connect(book.studioId, book.deviceId)
            main.postDelayed({ mesh.publishOps(book.studioId, payload) }, 2500)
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
        val opId = "cancel:$appointmentId"
        val payload = clientCancelOpJson(opId, appointmentId, Role.client, now)
        persist(book.copy(pendingOps = (book.pendingOps + opId).distinct()), publish = false)
        mesh.publishOps(book.studioId, payload)
        flash = if (meshOnline) "Cancelación enviada…" else "Sin red. Se enviará al reconectar."
        notice("Cancelación enviada", "Pediste cancelar tu cita. La manicura recibirá el aviso.")
        onDone("")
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
                    Result.success(result.balance)
                },
                onFailure = { Result.failure(it) },
            )
        }
        val host = claim.host.ifBlank { book.deskHost }
        if (!host.startsWith("http")) {
            return Result.failure(IllegalArgumentException("No hay conexión con el teléfono de la manicura. Si están lejos, la recarga por QR requiere la misma Wi-Fi o un cobro en persona."))
        }
        val result = DeskClient.redeem(host, claim, phone, name, requestId)
        return result.fold(
            onSuccess = { receipt ->
                val key = phoneKey(phone)
                val others = book.moves.filter { phoneKey(it.phone) != key }
                main.post {
                    commit(remembered(book.copy(moves = receipt.moves + others, heldRedeem = null), phone, name, receipt.balance, host))
                }
                Result.success(receipt.balance)
            },
            onFailure = { Result.failure(it) },
        )
    }

    fun quote(claim: TicketClaim): Result<DeskQuote> {
        if (isDesk()) return ledger.quote(claim, System.currentTimeMillis())
        val host = claim.host.ifBlank { book.deskHost }
        if (!host.startsWith("http")) {
            return Result.failure(IllegalArgumentException("No se alcanzó la caja. En la misma Wi-Fi, abre la app de la manicura."))
        }
        return DeskClient.quote(host, claim)
    }

    fun retryHeld() {
        val held = book.heldRedeem ?: return
        val current = book
        thread(name = "held-retry", isDaemon = true) {
            val claim = TicketClaim(held.id, held.kind, held.cents, held.expiresAt, held.nonce, held.host)
            val result = DeskClient.redeem(held.host, claim, held.phone, held.name, held.requestId)
            main.post {
                if (book.heldRedeem?.requestId != held.requestId) return@post
                result.onSuccess { receipt ->
                    val key = phoneKey(held.phone)
                    val others = book.moves.filter { phoneKey(it.phone) != key }
                    commit(remembered(book.copy(moves = receipt.moves + others, heldRedeem = null), held.phone, held.name, receipt.balance, held.host))
                }.onFailure { error ->
                    if (!isOffline(error) && book.heldRedeem?.requestId == current.heldRedeem?.requestId) {
                        commit(book.copy(heldRedeem = null))
                    }
                }
            }
        }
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
        val opId = runCatching { JSONObject(body).optString("id") }.getOrDefault("")
        val (next, error) = applyClientOp(book, body, System.currentTimeMillis())
        if (error != null) {
            if (opId.isNotBlank()) mesh.publishReject(book.studioId, rejectOpJson(opId, error))
            return
        }
        if (next.revision != book.revision) {
            persist(next, publish = true)
            flash = "Agenda actualizada desde una clienta."
            notice("Nueva cita", "Una clienta agendó o canceló un turno.")
        }
    }

    private fun onClientSnap(body: String) {
        val merged = applySharedSnapshot(book, body) ?: return
        if (merged.revision != book.revision || merged.appointments != book.appointments) {
            persist(merged, publish = false)
            if (flash.contains("Esperando") || flash.contains("enviada") || flash.contains("Cancelación")) {
                flash = "Agenda sincronizada."
            }
        }
    }

    private fun onClientReject(body: String) {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return
        val id = json.optString("id")
        val error = json.optString("error", "No se pudo completar.")
        persist(book.copy(pendingOps = book.pendingOps.filterNot { it == id }), publish = false)
        flash = error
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

    private fun persist(next: BookState, publish: Boolean) {
        deskOpen = next.mode == Role.manicurist
        val absorbed = absorbReminders(next)
        val previous = book
        book = absorbed
        store.save(absorbed)
        val context = getApplication<Application>()
        Reminders.sync(context, absorbed)
        Reminders.flashNew(context, previous, absorbed)
        val next = absorbed
        if (publish && isHost(next)) publishSnapshot(next)
        if (next.studioId.isNotBlank() && next.deviceId.isNotBlank() &&
            (previous.studioId != next.studioId || previous.deviceId != next.deviceId)
        ) {
            mesh.connect(next.studioId, next.deviceId)
        }
    }
}
