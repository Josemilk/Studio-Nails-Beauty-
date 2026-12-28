package com.studionails.beauty.model

import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

enum class Role { manicurist, client }

data class Settings(
    val code: String = "MESA",
    val ownerName: String = "",
    val ownerPhone: String = "",
    val studioName: String = "Studio Nails & Beauty",
    val workDays: List<Int> = listOf(2, 3, 4, 5, 6),
    val startMin: Int = 10 * 60,
    val endMin: Int = 20 * 60,
    val slotMin: Int = 60,
)

data class Service(
    val id: String,
    val name: String,
    val minutesLabel: String,
    val minutes: Int,
    val price: Int,
    val photo: String,
)

val Services = listOf(
    Service("acrilicas", "Acrílicas", "2 h", 120, 0, "acrilicas.jpg"),
    Service("poligel", "Poligel", "2 h", 120, 0, "poligel.jpg"),
    Service("gel", "Uñas de gel", "1 h 30", 90, 0, "gel.jpg"),
    Service("softgel", "Softgel", "1 h 30", 90, 0, "softgel.jpg"),
    Service("rubber", "Base rubber", "1 h", 60, 0, "rubber.jpg"),
)

fun serviceById(id: String?, custom: List<CustomService> = emptyList()): Service? {
    Services.find { it.id == id }?.let { return it }
    val c = custom.find { it.id == id } ?: return null
    return Service(c.id, c.name, "${c.minutes} min", c.minutes, 0, c.photo)
}

fun servicesOf(state: BookState): List<Service> =
    Services + state.customServices.map { Service(it.id, it.name, "${it.minutes} min", it.minutes, 0, it.photo) }

fun addCustomService(state: BookState, name: String, photo: String, minutes: Int = 60): Result<BookState> {
    val clean = name.trim()
    if (clean.length < 2) return Result.failure(IllegalArgumentException("Escribe el nombre del servicio."))
    if (photo.isBlank()) return Result.failure(IllegalArgumentException("Adjunta una imagen del servicio."))
    val id = "c" + makeId().take(10)
    return Result.success(state.copy(customServices = state.customServices + CustomService(id, clean, photo, minutes)))
}

fun removeTicket(state: BookState, id: String) = state.copy(tickets = state.tickets.filterNot { it.id == id })

fun removeMove(state: BookState, id: String) = state.copy(moves = state.moves.filterNot { it.id == id })


data class Appointment(
    val id: String,
    val date: String,
    val time: String,
    val name: String,
    val phone: String,
    val serviceId: String? = null,
    val paid: Boolean = false,
    val status: String = "booked",
    val createdAt: Long = 0,
    val createdBy: Role? = null,
    val cancelledAt: Long? = null,
    val cancelledBy: Role? = null,
)

data class StudioClient(val id: String, val name: String, val phone: String)

data class PriceService(
    val id: String,
    val name: String,
    val cents: Int,
    val photo: String = "",
)

data class CustomService(
    val id: String,
    val name: String,
    val photo: String,
    val minutes: Int = 60,
)

data class WalletTicket(
    val id: String,
    val kind: String,
    val cents: Int,
    val phone: String = "",
    val name: String = "",
    val createdAt: Long = 0,
    val usedAt: Long? = null,
    val usedBy: String? = null,
    val usedName: String? = null,
    val expiresAt: Long = 0,
    val nonce: String = "",
)

data class WalletMove(
    val id: String,
    val phone: String,
    val name: String,
    val kind: String,
    val cents: Int,
    val at: Long,
    val ticketId: String,
    val requestId: String = "",
)

data class AppNotice(
    val id: String,
    val title: String,
    val body: String,
    val at: Long,
    val read: Boolean = false,
)

data class HeldRedeem(
    val requestId: String,
    val id: String,
    val kind: String,
    val cents: Int,
    val expiresAt: Long,
    val nonce: String,
    val host: String,
    val phone: String,
    val name: String,
)

data class Notice(
    val id: String,
    val role: Role,
    val at: Long,
    val title: String,
    val body: String,
    val appointmentId: String? = null,
)

data class BookState(
    val mode: Role? = null,
    val settings: Settings = Settings(),
    val appointments: List<Appointment> = emptyList(),
    val readIds: List<String> = emptyList(),
    val inbox: List<AppNotice> = emptyList(),
    val blocked: List<String> = emptyList(),
    val closedSlots: List<String> = emptyList(),
    val clientName: String = "",
    val clientPhone: String = "",
    val clients: List<StudioClient> = emptyList(),
    val customServices: List<CustomService> = emptyList(),
    val tickets: List<WalletTicket> = emptyList(),
    val moves: List<WalletMove> = emptyList(),
    val confirmedBalance: Int = 0,
    val deskHost: String = "",
    val heldRedeem: HeldRedeem? = null,
    /** Identificador único del estudio (teléfono de la manicura). */
    val studioId: String = "",
    /** Identificador de este aparato. */
    val deviceId: String = "",
    /** Revisión monotónica de la libreta del host. */
    val revision: Int = 0,
    /** Operaciones de clienta pendientes de confirmación del host. */
    val pendingOps: List<String> = emptyList(),
    /** Cola de mensajes MQTT (JSON completo) pendientes de enviar al reconectar. */
    val outboundQueue: List<String> = emptyList(),
    /** Fondo de app: vacío = color papel; pack:wp01; file:nombre.jpg */
    val wallpaper: String = "",
    val textColor: String = "",
    val textStyle: String = "default",
    val priceServices: List<PriceService> = emptyList(),
)

private val Months = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
)
private val Weekdays = listOf("domingo", "lunes", "martes", "miércoles", "jueves", "viernes", "sábado")
private val Hour = 60 * 60 * 1000L
private val Minute = 60 * 1000L
private val random = SecureRandom()

fun digits(phone: String) = phone.filter { it.isDigit() }

fun phoneKey(phone: String): String {
    var raw = digits(phone)
    // Cuba: +53 + 8 dígitos. Normalizamos a 53XXXXXXXX.
    if (raw.length == 8) raw = "53$raw"
    if (raw.length == 10 && raw.startsWith("53")) return raw
    if (raw.length == 11 && raw.startsWith("1")) raw = raw.drop(1)
    return raw
}

fun samePhone(a: String, b: String): Boolean {
    val left = phoneKey(a)
    val right = phoneKey(b)
    return left.length >= 8 && left == right
}

fun newStudioId(): String {
    val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
    val bytes = ByteArray(12)
    random.nextBytes(bytes)
    return "s" + bytes.joinToString("") { alphabet[(it.toInt() and 0xff) % alphabet.length].toString() }
}

fun newDeviceId(): String {
    val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
    val bytes = ByteArray(12)
    random.nextBytes(bytes)
    return "d" + bytes.joinToString("") { alphabet[(it.toInt() and 0xff) % alphabet.length].toString() }
}

fun linkQrPayload(studioId: String, studioName: String): String =
    listOf("SNBLINK", studioId, java.net.URLEncoder.encode(studioName, "UTF-8")).joinToString("|")

fun parseLinkQr(raw: String): Pair<String, String>? {
    val text = raw.trim().removePrefix("\uFEFF").replace("\r", "").replace("\n", "").trim()
    val idx = text.indexOf("SNBLINK|")
    val cleaned = if (idx >= 0) text.substring(idx) else text
    val parts = cleaned.split("|")
    if (parts.size < 2 || parts[0] != "SNBLINK") return null
    val id = parts[1].trim()
    if (id.length < 4) return null
    val name = if (parts.size >= 3) {
        try {
            java.net.URLDecoder.decode(parts.subList(2, parts.size).joinToString("|"), "UTF-8")
        } catch (_: Exception) {
            parts.subList(2, parts.size).joinToString("|")
        }
    } else ""
    return id to name
}

fun isHost(state: BookState) = state.mode == Role.manicurist && state.studioId.isNotBlank()


fun prettyPhone(phone: String): String {
    val key = phoneKey(phone)
    val local = when {
        key.length == 10 && key.startsWith("53") -> key.drop(2)
        key.length == 8 -> key
        else -> digits(phone)
    }
    if (local.length != 8) return phone.trim().ifBlank { "" }
    return "+53 $local"
}

fun dialNumber(phone: String): String {
    val key = phoneKey(phone)
    return when {
        key.length == 10 && key.startsWith("53") -> key
        key.length == 8 -> "53$key"
        else -> digits(phone)
    }
}

fun isValidCubaPhone(phone: String): Boolean {
    val key = phoneKey(phone)
    return key.length == 10 && key.startsWith("53")
}

/** Solo los 8 dígitos locales (sin +53) para campos de entrada. */
fun localDigits(phone: String): String {
    val key = phoneKey(phone)
    return when {
        key.length == 10 && key.startsWith("53") -> key.drop(2)
        key.length == 8 -> key
        else -> digits(phone).takeLast(8)
    }
}

fun pad(n: Int) = n.toString().padStart(2, '0')

fun dateKey(date: LocalDate) = "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)

fun parseDate(key: String): LocalDate = LocalDate.parse(key)

fun jsDay(date: LocalDate) = date.dayOfWeek.value % 7

fun timeToMinutes(time: String): Int {
    val parts = time.split(":")
    return (parts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (parts.getOrNull(1)?.toIntOrNull() ?: 0)
}

fun minutesToTime(mins: Int) = "${pad(mins / 60)}:${pad(mins % 60)}"

fun stamp(date: String, time: String): Long {
    val day = parseDate(date)
    val mins = timeToMinutes(time)
    return day.atTime(mins / 60, mins % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

fun clockLabel(time: String): String {
    val mins = timeToMinutes(time)
    val h = mins / 60
    val m = mins % 60
    val suffix = if (h >= 12) "PM" else "AM"
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "$h12:${pad(m)} $suffix"
}

fun monthName(month: Int) = Months[month - 1].replaceFirstChar { it.uppercase() }

fun weekdayName(date: String) = Weekdays[jsDay(parseDate(date))].replaceFirstChar { it.uppercase() }

fun longDate(date: String): String {
    val d = parseDate(date)
    return "${Weekdays[jsDay(d)]} ${d.dayOfMonth} de ${Months[d.monthValue - 1]}"
}

fun headingDate(date: String): String {
    val d = parseDate(date)
    val name = Weekdays[jsDay(d)]
    return name.replaceFirstChar { it.uppercase() } + " ${d.dayOfMonth}"
}

fun relativeDay(date: String, today: LocalDate): String {
    val key = dateKey(today)
    val tomorrow = dateKey(today.plusDays(1))
    return when (date) {
        key -> "Hoy"
        tomorrow -> "Mañana"
        else -> headingDate(date)
    }
}

fun formatMoney(cents: Int): String {
    val dollars = cents / 100
    val rem = kotlin.math.abs(cents % 100)
    return if (rem == 0) "USD $%d".format(dollars) else "USD $%d.%02d".format(dollars, rem)
}

fun parseMoney(raw: String): Int? {
    val clean = raw.trim().replace("$", "").replace(" ", "").replace(",", ".")
    if (!Regex("""^\d+(\.\d{1,2})?$""").matches(clean)) return null
    val parts = clean.split(".")
    val cents = parts[0].toInt() * 100 + (parts.getOrNull(1) ?: "").padEnd(2, '0').toInt()
    if (cents <= 0 || cents > 500_000) return null
    return cents
}

fun makeId(): String = "c" + System.currentTimeMillis().toString(36) + random.nextInt(36 * 36).toString(36)

fun slotTimes(settings: Settings): List<String> {
    val out = mutableListOf<String>()
    var t = settings.startMin
    while (t + settings.slotMin <= settings.endMin) {
        out += minutesToTime(t)
        t += settings.slotMin
    }
    return out
}

fun isWorkDay(date: String, settings: Settings) = settings.workDays.contains(jsDay(parseDate(date)))

fun isBlocked(state: BookState, date: String) = state.blocked.contains(date)

fun slotKey(date: String, time: String) = "$date|$time"

fun isSlotClosed(state: BookState, date: String, time: String) = state.closedSlots.contains(slotKey(date, time))

fun appointmentMinutes(state: BookState, appointment: Appointment) =
    serviceById(appointment.serviceId, state.customServices)?.minutes ?: state.settings.slotMin

private fun rangesOverlap(aStart: Int, aLen: Int, bStart: Int, bLen: Int) =
    aStart < bStart + bLen && bStart < aStart + aLen

fun bookedOn(state: BookState, date: String) =
    state.appointments.filter { it.date == date && it.status == "booked" }

fun slotTaken(state: BookState, date: String, time: String, minutes: Int = state.settings.slotMin): Boolean {
    val start = timeToMinutes(time)
    return bookedOn(state, date).any { appointment ->
        rangesOverlap(start, minutes, timeToMinutes(appointment.time), appointmentMinutes(state, appointment))
    }
}

fun isPastSlot(date: String, time: String, now: Long) = stamp(date, time) <= now

fun freeSlots(state: BookState, date: String, now: Long, minutes: Int = state.settings.slotMin): List<String> {
    if (!isWorkDay(date, state.settings) || isBlocked(state, date)) return emptyList()
    return slotTimes(state.settings).filter { time ->
        !isSlotClosed(state, date, time) && !slotTaken(state, date, time, minutes) && !isPastSlot(date, time, now)
    }
}

fun turnosLabel(count: Int) = if (count == 1) "1 turno disponible" else "$count turnos disponibles"

fun monthDates(monthStart: LocalDate): List<String> {
    val last = monthStart.lengthOfMonth()
    return (1..last).map { dateKey(monthStart.withDayOfMonth(it)) }
}

fun weekOf(date: String): List<String> {
    val day = parseDate(date)
    val start = day.minusDays((jsDay(day)).toLong())
    return (0..6).map { dateKey(start.plusDays(it.toLong())) }
}

fun monthWeeks(year: Int, month: Int): List<List<String>> {
    val first = LocalDate.of(year, month, 1)
    var cursor = first.minusDays(jsDay(first).toLong())
    val last = first.withDayOfMonth(first.lengthOfMonth())
    val weeks = mutableListOf<List<String>>()
    while (!cursor.isAfter(last)) {
        weeks += (0..6).map { dateKey(cursor.plusDays(it.toLong())) }
        cursor = cursor.plusDays(7)
    }
    return weeks
}

fun fromToday(dates: List<String>, today: String) = dates.filter { it >= today }

fun blockDates(state: BookState, dates: List<String>, blocked: Boolean): BookState {
    val next = state.blocked.toMutableSet()
    dates.forEach { if (blocked) next += it else next -= it }
    return state.copy(blocked = next.sorted())
}

fun setClosed(state: BookState, date: String, time: String, closed: Boolean): BookState {
    if (closed && slotTaken(state, date, time)) return state
    val key = slotKey(date, time)
    val has = state.closedSlots.contains(key)
    if (closed == has) return state
    val slots = if (closed) state.closedSlots + key else state.closedSlots.filter { it != key }
    return state.copy(closedSlots = slots)
}

data class BookInput(
    val date: String,
    val time: String,
    val name: String,
    val phone: String,
    val serviceId: String,
    val id: String,
    val now: Long,
    val createdBy: Role,
)

fun book(state: BookState, input: BookInput): Result<BookState> {
    val name = input.name.trim()
    val phone = phoneKey(input.phone)
    val service = serviceById(input.serviceId, state.customServices) ?: return Result.failure(IllegalArgumentException("Elige un servicio."))
    if (input.time.isBlank()) return Result.failure(IllegalArgumentException("Elige una hora."))
    if (name.length < 2) return Result.failure(IllegalArgumentException("Escribe el nombre."))
    if (!isValidCubaPhone(phone)) return Result.failure(IllegalArgumentException("Escribe los 8 dígitos después de +53."))
    if (!isWorkDay(input.date, state.settings)) return Result.failure(IllegalArgumentException("Ese día la mesa está cerrada."))
    if (isBlocked(state, input.date)) return Result.failure(IllegalArgumentException("Ese día está bloqueado."))
    if (isSlotClosed(state, input.date, input.time)) return Result.failure(IllegalArgumentException("Esa hora está cerrada."))
    if (isPastSlot(input.date, input.time, input.now)) return Result.failure(IllegalArgumentException("Esa hora ya pasó."))
    if (slotTaken(state, input.date, input.time, service.minutes)) return Result.failure(IllegalArgumentException("Esa hora ya está ocupada."))
    val appointment = Appointment(
        id = input.id,
        date = input.date,
        time = input.time,
        name = name,
        phone = phone,
        serviceId = service.id,
        paid = false,
        status = "booked",
        createdAt = input.now,
        createdBy = input.createdBy,
    )
    return Result.success(state.copy(appointments = state.appointments + appointment))
}

fun cancel(state: BookState, id: String, by: Role, now: Long) = state.copy(
    appointments = state.appointments.map { appointment ->
        if (appointment.id == id && appointment.status == "booked") {
            appointment.copy(status = "cancelled", cancelledAt = now, cancelledBy = by)
        } else appointment
    },
)

fun saveProfile(state: BookState, role: Role, name: String, phone: String): Result<BookState> {
    val cleanName = name.trim()
    val cleanPhone = digits(phone)
    if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Escribe el nombre."))
    if (!isValidCubaPhone(phone)) return Result.failure(IllegalArgumentException("Usa el formato +53 seguido de 8 dígitos."))
    val normalized = phoneKey(phone)
    if (role == Role.client) {
        val prev = phoneKey(state.clientPhone)
        return Result.success(
            state.copy(
                clientName = cleanName,
                clientPhone = normalized,
                appointments = state.appointments.map { appointment ->
                    if (prev.isNotEmpty() && phoneKey(appointment.phone) == prev && appointment.status == "booked") {
                        appointment.copy(name = cleanName, phone = normalized)
                    } else appointment
                },
            ),
        )
    }
    return Result.success(state.copy(settings = state.settings.copy(ownerName = cleanName, ownerPhone = normalized)))
}

fun clientAppointments(state: BookState): List<Appointment> {
    val phone = digits(state.clientPhone)
    if (phone.isEmpty()) return emptyList()
    return state.appointments
        .filter { it.status == "booked" && digits(it.phone) == phone }
        .sortedBy { stamp(it.date, it.time) }
}

fun nextAppointment(state: BookState, now: Long, role: Role): Appointment? {
    val source = if (role == Role.client) clientAppointments(state) else state.appointments.filter { it.status == "booked" }
    return source
        .filter { stamp(it.date, it.time) + appointmentMinutes(state, it) * Minute >= now }
        .minByOrNull { stamp(it.date, it.time) }
}

fun reminderText(appointment: Appointment) =
    "Hola ${appointment.name}, te recuerdo tu cita el ${longDate(appointment.date)} a las ${appointment.time}."

private fun eveStamp(date: String): Long {
    val eve = parseDate(date).minusDays(1).atTime(19, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return eve
}

fun noticesFor(state: BookState): List<Notice> {
    val notices = mutableListOf<Notice>()
    val booked = state.appointments.filter { it.status == "booked" }
    for (appointment in state.appointments) {
        if (appointment.status == "booked" && appointment.createdBy == Role.client) {
            notices += Notice(
                id = "booked-${appointment.id}",
                role = Role.manicurist,
                at = appointment.createdAt,
                title = "Turno agendado",
                body = "${appointment.name} agendó el ${longDate(appointment.date)} a las ${clockLabel(appointment.time)}.",
                appointmentId = appointment.id,
            )
        }
        if (appointment.status == "cancelled" && appointment.cancelledAt != null && appointment.cancelledBy != null) {
            val role = if (appointment.cancelledBy == Role.client) Role.manicurist else Role.client
            val whenLabel = longDate(appointment.date)
            notices += Notice(
                id = "cancel-${appointment.id}",
                role = role,
                at = appointment.cancelledAt,
                title = if (role == Role.manicurist) "Cita cancelada" else "Tu cita se canceló",
                body = if (role == Role.manicurist) {
                    "${appointment.name} canceló su cita del $whenLabel a las ${clockLabel(appointment.time)}."
                } else {
                    "La cita del $whenLabel a las ${clockLabel(appointment.time)} fue cancelada."
                },
                appointmentId = appointment.id,
            )
        }
    }
    val offsets = listOf(
        Triple("12h", 12 * Hour, "En 12 horas"),
        Triple("5h", 5 * Hour, "En 5 horas"),
        Triple("2h", 2 * Hour, "En 2 horas"),
        Triple("30m", 30 * Minute, "En 30 minutos"),
    )
    for (appointment in booked) {
        val start = stamp(appointment.date, appointment.time)
        val eve = eveStamp(appointment.date)
        if (eve > appointment.createdAt && eve < start) {
            notices += Notice("eve-${appointment.id}", Role.client, eve, "Mañana tienes cita", "A las ${clockLabel(appointment.time)}.", appointment.id)
        }
        for ((key, offset, title) in offsets) {
            val at = start - offset
            if (at > appointment.createdAt && at < start) {
                notices += Notice("c-$key-${appointment.id}", Role.client, at, title, "Tu cita es a las ${clockLabel(appointment.time)}.", appointment.id)
            }
        }
        val hourBefore = start - Hour
        if (hourBefore > appointment.createdAt && hourBefore < start) {
            notices += Notice("h1-${appointment.id}", Role.manicurist, hourBefore, "En 1 hora", "${appointment.name} a las ${clockLabel(appointment.time)}.", appointment.id)
        }
    }
    booked.groupBy { it.date }.forEach { (date, list) ->
        val eve = eveStamp(date)
        val included = list.filter { it.createdAt < eve && stamp(it.date, it.time) > eve }.sortedBy { timeToMinutes(it.time) }
        if (included.isEmpty()) return@forEach
        notices += Notice(
            id = "digest-$date",
            role = Role.manicurist,
            at = eve,
            title = if (included.size == 1) "Mañana, una cita" else "Mañana, ${included.size} citas",
            body = included.joinToString(" · ") { "${clockLabel(it.time)} ${it.name}" },
        )
    }
    return notices
}

fun firedNotices(state: BookState, role: Role, now: Long): List<Notice> {
    val windowStart = now - 36 * Hour
    return noticesFor(state)
        .filter { it.role == role && it.at <= now && (it.at >= windowStart || it.id.startsWith("cancel") || it.id.startsWith("booked")) }
        .sortedByDescending { it.at }
}

fun unreadCount(state: BookState, now: Long): Int {
    val role = state.mode ?: return 0
    return firedNotices(state, role, now).count { it.id !in state.readIds }
}

fun balanceOf(state: BookState, phone: String): Int {
    val key = phoneKey(phone)
    if (key.isEmpty()) return 0
    return state.moves.fold(0) { sum, move ->
        if (phoneKey(move.phone) != key) sum else sum + if (move.kind == "topup") move.cents else -move.cents
    }
}

fun movesFor(state: BookState, phone: String? = null) = state.moves
    .filter { phone == null || phoneKey(it.phone) == phoneKey(phone) }
    .sortedByDescending { it.at }

fun qrPayload(id: String) = "SNB:$id"

fun readTicketCode(raw: String): String {
    val text = raw.trim().uppercase().replace(" ", "")
    val tagged = Regex("""SNB:([A-Z2-9]{6})""").find(text)?.groupValues?.getOrNull(1)
    if (tagged != null) return tagged
    return if (Regex("""^[A-Z2-9]{6}$""").matches(text)) text else ""
}

fun addClient(state: BookState, name: String, phone: String): Result<BookState> {
    val cleanName = name.trim()
    val cleanPhone = phoneKey(phone)
    if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Escribe el nombre."))
    if (!isValidCubaPhone(phone)) return Result.failure(IllegalArgumentException("Usa el formato +53 seguido de 8 dígitos."))
    if (state.clients.any { phoneKey(it.phone) == cleanPhone }) return Result.failure(IllegalArgumentException("Esa clienta ya está en la lista."))
    return Result.success(state.copy(clients = state.clients + StudioClient(makeId(), cleanName, phoneKey(phone))))
}

fun removeClient(state: BookState, id: String) = state.copy(clients = state.clients.filter { it.id != id })

fun pushNotice(state: BookState, title: String, body: String, now: Long = System.currentTimeMillis()): BookState {
    val item = AppNotice("n$now-${state.inbox.size}", title, body, now, read = false)
    return state.copy(inbox = listOf(item) + state.inbox.take(49))
}

fun markNoticeRead(state: BookState, id: String): BookState =
    state.copy(inbox = state.inbox.map { if (it.id == id) it.copy(read = true) else it })

fun clearInbox(state: BookState): BookState = state.copy(inbox = emptyList())

fun removeNotice(state: BookState, id: String): BookState =
    state.copy(inbox = state.inbox.filterNot { it.id == id })

fun unreadInbox(state: BookState) = state.inbox.count { !it.read }



fun deleteHistoryItem(state: BookState, id: String) = state.copy(appointments = state.appointments.filter { it.id != id })

fun upsertLinkedClient(state: BookState, name: String, phone: String): BookState {
    val cleanName = name.trim().ifBlank { "Clienta" }
    val cleanPhone = phoneKey(phone)
    if (cleanPhone.length < 10) return state
    val existing = state.clients.find { phoneKey(it.phone) == cleanPhone }
    return if (existing != null) {
        state.copy(clients = state.clients.map { if (it.id == existing.id) it.copy(name = cleanName) else it })
    } else {
        state.copy(clients = state.clients + StudioClient(makeId(), cleanName, cleanPhone))
    }
}

fun createTicket(state: BookState, kind: String, cents: Int, phone: String, name: String, now: Long): Result<Pair<BookState, WalletTicket>> {
    return Result.failure(IllegalArgumentException("El código solo se crea en el teléfono de la manicura."))
}

fun redeemTicket(state: BookState, raw: String, expected: String, phone: String, name: String, now: Long): Result<Pair<BookState, Int>> {
    return Result.failure(IllegalArgumentException("El saldo solo lo confirma el teléfono de la manicura."))
}

fun whenLabel(at: Long, today: LocalDate): String {
    val dateTime = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(at), ZoneId.systemDefault())
    val hm = clockLabel(pad(dateTime.hour) + ":" + pad(dateTime.minute))
    val key = dateKey(dateTime.toLocalDate())
    return when (key) {
        dateKey(today) -> "Hoy $hm"
        dateKey(today.plusDays(1)) -> "Mañana $hm"
        else -> "${dateTime.dayOfMonth} ${Months[dateTime.monthValue - 1]} $hm"
    }
}

fun seed(now: LocalDateTime = LocalDateTime.now()): BookState {
    return BookState(
        settings = Settings(),
        appointments = emptyList(),
        clients = emptyList(),
        clientName = "",
        clientPhone = "",
    )
}

fun BookState.toJson(): String {
    fun role(value: Role?) = value?.name ?: ""
    val root = JSONObject()
    root.put("mode", role(mode))
    root.put("clientName", clientName)
    root.put("clientPhone", clientPhone)
    root.put("studioId", studioId)
    root.put("deviceId", deviceId)
    root.put("revision", revision)
    root.put("pendingOps", JSONArray(pendingOps))
    root.put("outboundQueue", JSONArray(outboundQueue))
    root.put("wallpaper", wallpaper)
    root.put("textColor", textColor)
    root.put("textStyle", textStyle)
    root.put("priceServices", JSONArray().apply {
        priceServices.forEach { s ->
            put(JSONObject().put("id", s.id).put("name", s.name).put("cents", s.cents).put("photo", s.photo))
        }
    })
    root.put("settings", JSONObject().apply {
        put("code", settings.code)
        put("ownerName", settings.ownerName)
        put("ownerPhone", settings.ownerPhone)
        put("studioName", settings.studioName)
        put("workDays", JSONArray(settings.workDays))
        put("startMin", settings.startMin)
        put("endMin", settings.endMin)
        put("slotMin", settings.slotMin)
    })
    root.put("appointments", JSONArray().apply {
        appointments.forEach { item ->
            put(JSONObject().apply {
                put("id", item.id)
                put("date", item.date)
                put("time", item.time)
                put("name", item.name)
                put("phone", item.phone)
                put("serviceId", item.serviceId ?: "")
                put("paid", item.paid)
                put("status", item.status)
                put("createdAt", item.createdAt)
                put("createdBy", role(item.createdBy))
                put("cancelledAt", item.cancelledAt ?: 0)
                put("cancelledBy", role(item.cancelledBy))
            })
        }
    })
    root.put("readIds", JSONArray(readIds))
    root.put("inbox", JSONArray().apply {
        inbox.forEach { note ->
            put(JSONObject().apply {
                put("id", note.id)
                put("title", note.title)
                put("body", note.body)
                put("at", note.at)
                put("read", note.read)
            })
        }
    })
    root.put("blocked", JSONArray(blocked))
    root.put("closedSlots", JSONArray(closedSlots))
    root.put("clients", JSONArray().apply {
        clients.forEach { put(JSONObject().apply { put("id", it.id); put("name", it.name); put("phone", it.phone) }) }
    })
    root.put("customServices", JSONArray().apply {
        customServices.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id); put("name", s.name); put("photo", s.photo); put("minutes", s.minutes)
            })
        }
    })
    root.put("tickets", JSONArray().apply {
        tickets.forEach { ticket ->
            put(JSONObject().apply {
                put("id", ticket.id)
                put("kind", ticket.kind)
                put("cents", ticket.cents)
                put("phone", ticket.phone)
                put("name", ticket.name)
                put("createdAt", ticket.createdAt)
                put("usedAt", ticket.usedAt ?: 0)
                put("usedBy", ticket.usedBy ?: "")
                put("usedName", ticket.usedName ?: "")
                put("expiresAt", ticket.expiresAt)
                put("nonce", ticket.nonce)
            })
        }
    })
    root.put("moves", JSONArray().apply {
        moves.forEach { move ->
            put(JSONObject().apply {
                put("id", move.id)
                put("phone", move.phone)
                put("name", move.name)
                put("kind", move.kind)
                put("cents", move.cents)
                put("at", move.at)
                put("ticketId", move.ticketId)
                put("requestId", move.requestId)
            })
        }
    })
    root.put("confirmedBalance", confirmedBalance)
    root.put("deskHost", deskHost)
    heldRedeem?.let { held ->
        root.put("heldRedeem", JSONObject().apply {
            put("requestId", held.requestId)
            put("id", held.id)
            put("kind", held.kind)
            put("cents", held.cents)
            put("expiresAt", held.expiresAt)
            put("nonce", held.nonce)
            put("host", held.host)
            put("phone", held.phone)
            put("name", held.name)
        })
    }
    return root.toString()
}

fun parseBook(raw: String): BookState {
    val root = JSONObject(raw)
    val settingsJson = root.optJSONObject("settings") ?: JSONObject()
    val settings = Settings(
        code = settingsJson.optString("code", "MESA"),
        ownerName = settingsJson.optString("ownerName", ""),
        ownerPhone = settingsJson.optString("ownerPhone", ""),
        studioName = settingsJson.optString("studioName", "Studio Nails & Beauty"),
        workDays = settingsJson.optJSONArray("workDays")?.toIntList() ?: listOf(2, 3, 4, 5, 6),
        startMin = settingsJson.optInt("startMin", 10 * 60),
        endMin = settingsJson.optInt("endMin", 20 * 60),
        slotMin = settingsJson.optInt("slotMin", 60),
    )
    return BookState(
        mode = root.optString("mode").toRole(),
        settings = settings,
        appointments = root.optJSONArray("appointments").toList { item ->
            Appointment(
                id = item.getString("id"),
                date = item.getString("date"),
                time = item.getString("time"),
                name = item.optString("name"),
                phone = item.optString("phone"),
                serviceId = item.optString("serviceId").ifBlank { null },
                paid = item.optBoolean("paid"),
                status = item.optString("status", "booked"),
                createdAt = item.optLong("createdAt"),
                createdBy = item.optString("createdBy").toRole(),
                cancelledAt = item.optLong("cancelledAt").takeIf { it > 0 },
                cancelledBy = item.optString("cancelledBy").toRole(),
            )
        },
        readIds = root.optJSONArray("readIds").toStringList(),
        inbox = root.optJSONArray("inbox").toNoticeList(),
        blocked = root.optJSONArray("blocked").toStringList(),
        closedSlots = root.optJSONArray("closedSlots").toStringList(),
        clientName = root.optString("clientName", ""),
        clientPhone = root.optString("clientPhone", ""),
        clients = root.optJSONArray("clients").toList { item ->
            StudioClient(item.getString("id"), item.optString("name"), digits(item.optString("phone")))
        }.filter { it.name.isNotBlank() && it.phone.isNotBlank() },
        customServices = root.optJSONArray("customServices").toList { item ->
            CustomService(item.getString("id"), item.optString("name"), item.optString("photo"), item.optInt("minutes", 60))
        }.filter { it.name.isNotBlank() && it.photo.isNotBlank() },
        tickets = root.optJSONArray("tickets").toList { item ->
            WalletTicket(
                id = item.getString("id"),
                kind = item.optString("kind"),
                cents = item.optInt("cents"),
                phone = item.optString("phone"),
                name = item.optString("name"),
                createdAt = item.optLong("createdAt"),
                usedAt = item.optLong("usedAt").takeIf { it > 0 },
                usedBy = item.optString("usedBy").ifBlank { null },
                usedName = item.optString("usedName").ifBlank { null },
                expiresAt = item.optLong("expiresAt"),
                nonce = item.optString("nonce"),
            )
        },
        moves = root.optJSONArray("moves").toList { item ->
            WalletMove(
                id = item.getString("id"),
                phone = item.optString("phone"),
                name = item.optString("name"),
                kind = item.optString("kind"),
                cents = item.optInt("cents"),
                at = item.optLong("at"),
                ticketId = item.optString("ticketId"),
                requestId = item.optString("requestId"),
            )
        },
        confirmedBalance = root.optInt("confirmedBalance"),
        deskHost = root.optString("deskHost"),
        heldRedeem = root.optJSONObject("heldRedeem")?.toHeld(),
        studioId = root.optString("studioId"),
        deviceId = root.optString("deviceId"),
        revision = root.optInt("revision"),
        pendingOps = root.optJSONArray("pendingOps").toStringList(),
        outboundQueue = root.optJSONArray("outboundQueue").toStringList(),
        wallpaper = root.optString("wallpaper"),
        textColor = root.optString("textColor"),
        textStyle = root.optString("textStyle", "default"),
        priceServices = root.optJSONArray("priceServices").toPriceServiceList(),
    )
}

private fun JSONObject.toHeld(): HeldRedeem? {
    val requestId = optString("requestId")
    val id = optString("id")
    if (requestId.isBlank() || id.isBlank()) return null
    return HeldRedeem(
        requestId = requestId,
        id = id,
        kind = optString("kind"),
        cents = optInt("cents"),
        expiresAt = optLong("expiresAt"),
        nonce = optString("nonce"),
        host = optString("host"),
        phone = optString("phone"),
        name = optString("name"),
    )
}

private fun String.toRole() = when (this) {
    "manicurist" -> Role.manicurist
    "client" -> Role.client
    else -> null
}

private fun JSONArray?.toPriceServiceList(): List<PriceService> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { i ->
        val o = optJSONObject(i) ?: return@mapNotNull null
        val id = o.optString("id")
        if (id.isBlank()) return@mapNotNull null
        PriceService(id, o.optString("name"), o.optInt("cents"), o.optString("photo"))
    }
}

private fun JSONArray?.toNoticeList(): List<AppNotice> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { i ->
        val o = optJSONObject(i) ?: return@mapNotNull null
        AppNotice(o.optString("id"), o.optString("title"), o.optString("body"), o.optLong("at"), o.optBoolean("read", false))
    }
}

fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return (0 until length()).map { getString(it) }
}

private fun JSONArray.toIntList() = (0 until length()).map { getInt(it) }

private fun <T> JSONArray?.toList(map: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return (0 until length()).map { map(getJSONObject(it)) }
}


/** Copia de la libreta que el host publica a las clientas (sin tickets abiertos ni nonces). */
fun sharedSnapshotJson(state: BookState): String {
    fun role(value: Role?) = value?.name ?: ""
    val root = JSONObject()
    root.put("t", "snapshot")
    root.put("revision", state.revision)
    root.put("studioId", state.studioId)
    root.put("settings", JSONObject().apply {
        put("code", state.settings.code)
        put("ownerName", state.settings.ownerName)
        put("ownerPhone", state.settings.ownerPhone)
        put("studioName", state.settings.studioName)
        put("workDays", JSONArray(state.settings.workDays))
        put("startMin", state.settings.startMin)
        put("endMin", state.settings.endMin)
        put("slotMin", state.settings.slotMin)
    })
    root.put("appointments", JSONArray().apply {
        state.appointments.forEach { item ->
            put(JSONObject().apply {
                put("id", item.id)
                put("date", item.date)
                put("time", item.time)
                put("name", item.name)
                put("phone", item.phone)
                put("serviceId", item.serviceId ?: "")
                put("paid", item.paid)
                put("status", item.status)
                put("createdAt", item.createdAt)
                put("createdBy", role(item.createdBy))
                put("cancelledAt", item.cancelledAt ?: 0)
                put("cancelledBy", role(item.cancelledBy))
            })
        }
    })
    root.put("blocked", JSONArray(state.blocked))
    root.put("closedSlots", JSONArray(state.closedSlots))
    root.put("clients", JSONArray().apply {
        state.clients.forEach { put(JSONObject().apply { put("id", it.id); put("name", it.name); put("phone", it.phone) }) }
    })
    // Solo tickets ya usados, sin nonce.
    root.put("tickets", JSONArray().apply {
        state.tickets.filter { it.usedAt != null }.forEach { ticket ->
            put(JSONObject().apply {
                put("id", ticket.id)
                put("kind", ticket.kind)
                put("cents", ticket.cents)
                put("phone", ticket.phone)
                put("name", ticket.name)
                put("createdAt", ticket.createdAt)
                put("usedAt", ticket.usedAt ?: 0)
                put("usedBy", ticket.usedBy ?: "")
                put("usedName", ticket.usedName ?: "")
                put("expiresAt", ticket.expiresAt)
                put("nonce", "")
            })
        }
    })
    root.put("priceServices", JSONArray().apply {
        state.priceServices.forEach { s ->
            put(JSONObject().put("id", s.id).put("name", s.name).put("cents", s.cents).put("photo", s.photo))
        }
    })
    root.put("moves", JSONArray().apply {
        state.moves.forEach { move ->
            put(JSONObject().apply {
                put("id", move.id)
                put("phone", move.phone)
                put("name", move.name)
                put("kind", move.kind)
                put("cents", move.cents)
                put("at", move.at)
                put("ticketId", move.ticketId)
                put("requestId", move.requestId)
            })
        }
    })
    return root.toString()
}

fun applySharedSnapshot(state: BookState, raw: String): BookState? {
    return try {
        val root = JSONObject(raw)
        if (root.optString("t") != "snapshot") return null
        val revision = root.optInt("revision")
        if (revision < state.revision && state.revision > 0) return null
        val settingsObj = root.optJSONObject("settings") ?: JSONObject()
        val settings = Settings(
            code = settingsObj.optString("code", state.settings.code),
            ownerName = settingsObj.optString("ownerName", state.settings.ownerName),
            ownerPhone = settingsObj.optString("ownerPhone", state.settings.ownerPhone),
            studioName = settingsObj.optString("studioName", state.settings.studioName),
            workDays = settingsObj.optJSONArray("workDays")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optInt(i).takeIf { n -> n in 0..6 } }
            } ?: state.settings.workDays,
            startMin = settingsObj.optInt("startMin", state.settings.startMin),
            endMin = settingsObj.optInt("endMin", state.settings.endMin),
            slotMin = settingsObj.optInt("slotMin", state.settings.slotMin),
        )
        val appointments = root.optJSONArray("appointments").toList { item ->
            Appointment(
                id = item.getString("id"),
                date = item.getString("date"),
                time = item.getString("time"),
                name = item.optString("name"),
                phone = digits(item.optString("phone")),
                serviceId = item.optString("serviceId").ifBlank { null },
                paid = item.optBoolean("paid"),
                status = item.optString("status", "booked"),
                createdAt = item.optLong("createdAt"),
                createdBy = runCatching { Role.valueOf(item.optString("createdBy")) }.getOrNull(),
                cancelledAt = item.optLong("cancelledAt").takeIf { it > 0 },
                cancelledBy = runCatching { Role.valueOf(item.optString("cancelledBy")) }.getOrNull(),
            )
        }
        val clients = root.optJSONArray("clients").toList { item ->
            StudioClient(item.getString("id"), item.optString("name"), digits(item.optString("phone")))
        }.filter { it.name.isNotBlank() && it.phone.isNotBlank() }
        val tickets = root.optJSONArray("tickets").toList { item ->
            WalletTicket(
                id = item.getString("id"),
                kind = item.optString("kind"),
                cents = item.optInt("cents"),
                phone = item.optString("phone"),
                name = item.optString("name"),
                createdAt = item.optLong("createdAt"),
                usedAt = item.optLong("usedAt").takeIf { it > 0 },
                usedBy = item.optString("usedBy").ifBlank { null },
                usedName = item.optString("usedName").ifBlank { null },
                expiresAt = item.optLong("expiresAt"),
                nonce = item.optString("nonce"),
            )
        }
        val moves = root.optJSONArray("moves").toList { item ->
            WalletMove(
                id = item.getString("id"),
                phone = item.optString("phone"),
                name = item.optString("name"),
                kind = item.optString("kind"),
                cents = item.optInt("cents"),
                at = item.optLong("at"),
                ticketId = item.optString("ticketId"),
                requestId = item.optString("requestId"),
            )
        }
        val pendingCancelIds = state.pendingOps
            .filter { it.startsWith("cancel:") }
            .map { it.removePrefix("cancel:") }
            .toSet()
        // Conserva cancelaciones optimistas locales hasta ACK (status cancelled en el host)
        val mergedAppointments = appointments.map { ap ->
            if (ap.id in pendingCancelIds && ap.status == "booked") {
                state.appointments.find { it.id == ap.id && it.status == "cancelled" }
                    ?: ap.copy(status = "cancelled", cancelledBy = Role.client)
            } else ap
        }
        val bookedIds = mergedAppointments.filter { it.status == "booked" }.map { it.id }.toSet()
        val allIds = mergedAppointments.map { it.id }.toSet()
        val moveReq = moves.map { it.requestId }.filter { it.isNotBlank() }.toSet()
        val pending = state.pendingOps.filter { id ->
            when {
                id.startsWith("cancel:") -> {
                    val ap = id.removePrefix("cancel:")
                    val found = mergedAppointments.find { it.id == ap }
                    // ACK: solo se borra cuando el host ya la tiene cancelada o desapareció
                    found != null && found.status == "booked"
                }
                else -> id !in allIds && id !in moveReq
            }
        }
        state.copy(
            revision = revision,
            settings = settings,
            appointments = mergedAppointments,
            blocked = root.optJSONArray("blocked").toStringList(),
            closedSlots = root.optJSONArray("closedSlots").toStringList(),
            clients = clients,
            tickets = tickets,
            moves = moves,
            studioId = root.optString("studioId", state.studioId),
            pendingOps = pending.filter { it.isNotBlank() },
            outboundQueue = state.outboundQueue.filter { payload ->
                pending.any { id -> payload.contains(id) }
            },
            heldRedeem = state.heldRedeem,
            wallpaper = state.wallpaper,
            priceServices = root.optJSONArray("priceServices")?.toPriceServiceList() ?: state.priceServices,
            confirmedBalance = if (state.mode == Role.client) {
                val key = phoneKey(state.clientPhone)
                moves.filter { phoneKey(it.phone) == key }.fold(0) { acc, m ->
                    if (m.kind == "topup") acc + m.cents else if (m.kind == "charge") acc - m.cents else acc
                }
            } else state.confirmedBalance,
        )
    } catch (_: Exception) {
        null
    }
}

fun clientBookOpJson(
    opId: String,
    appointment: Appointment,
): String = JSONObject()
    .put("t", "op")
    .put("kind", "book")
    .put("id", opId)
    .put("appointment", JSONObject().apply {
        put("id", appointment.id)
        put("date", appointment.date)
        put("time", appointment.time)
        put("name", appointment.name)
        put("phone", appointment.phone)
        put("serviceId", appointment.serviceId ?: "")
        put("createdAt", appointment.createdAt)
        put("createdBy", appointment.createdBy?.name ?: "client")
    })
    .toString()

fun clientCancelOpJson(opId: String, appointmentId: String, by: Role, at: Long): String = JSONObject()
    .put("t", "op")
    .put("kind", "cancel")
    .put("id", opId)
    .put("appointmentId", appointmentId)
    .put("by", by.name)
    .put("at", at)
    .toString()

fun applyClientOp(state: BookState, raw: String, now: Long): Pair<BookState, String?> {
    return try {
        val root = JSONObject(raw)
        if (root.optString("t") != "op") return state to "Mensaje desconocido."
        when (root.optString("kind")) {
            "book" -> {
                val ap = root.getJSONObject("appointment")
                val input = BookInput(
                    date = ap.getString("date"),
                    time = ap.getString("time"),
                    name = ap.optString("name"),
                    phone = ap.optString("phone"),
                    serviceId = ap.optString("serviceId"),
                    id = ap.optString("id").ifBlank { makeId() },
                    now = ap.optLong("createdAt", now),
                    createdBy = Role.client,
                )
                if (state.appointments.any { it.id == input.id }) return state to null // idempotent
                val result = book(state, input)
                if (result.isFailure) return state to (result.exceptionOrNull()?.message ?: "No se pudo agendar.")
                val next = result.getOrThrow().copy(revision = state.revision + 1)
                next to null
            }
            "cancel" -> {
                val appointmentId = root.optString("appointmentId")
                val by = runCatching { Role.valueOf(root.optString("by", "client")) }.getOrDefault(Role.client)
                val at = root.optLong("at", now)
                if (appointmentId.isBlank()) return state to "Cita desconocida."
                val existing = state.appointments.find { it.id == appointmentId }
                if (existing == null) return state to null
                if (existing.status != "booked") return state to null
                cancel(state, appointmentId, by, at).copy(revision = state.revision + 1) to null
            }
            else -> state to "Operación no soportada."
        }
    } catch (error: Exception) {
        state to (error.message ?: "Operación inválida.")
    }
}


fun clientWalletOpJson(
    requestId: String,
    ticketId: String,
    kind: String,
    cents: Int,
    expiresAt: Long,
    nonce: String,
    phone: String,
    name: String,
): String = JSONObject()
    .put("t", "op")
    .put("kind", "wallet_redeem")
    .put("id", requestId)
    .put("requestId", requestId)
    .put("ticketId", ticketId)
    .put("ticketKind", kind)
    .put("cents", cents)
    .put("expiresAt", expiresAt)
    .put("nonce", nonce)
    .put("phone", phone)
    .put("name", name)
    .toString()

fun walletResultJson(
    requestId: String,
    ok: Boolean,
    balance: Int = 0,
    error: String = "",
    move: WalletMove? = null,
    moves: List<WalletMove> = emptyList(),
): String {
    val root = JSONObject()
        .put("t", "wallet")
        .put("id", requestId)
        .put("requestId", requestId)
        .put("ok", ok)
        .put("balance", balance)
        .put("error", error)
    if (move != null) {
        root.put("move", JSONObject()
            .put("id", move.id)
            .put("phone", move.phone)
            .put("name", move.name)
            .put("kind", move.kind)
            .put("cents", move.cents)
            .put("at", move.at)
            .put("ticketId", move.ticketId)
            .put("requestId", move.requestId))
    }
    if (moves.isNotEmpty()) {
        root.put("moves", org.json.JSONArray().apply {
            moves.forEach { m ->
                put(JSONObject()
                    .put("id", m.id)
                    .put("phone", m.phone)
                    .put("name", m.name)
                    .put("kind", m.kind)
                    .put("cents", m.cents)
                    .put("at", m.at)
                    .put("ticketId", m.ticketId)
                    .put("requestId", m.requestId))
            }
        })
    }
    return root.toString()
}

fun rejectOpJson(opId: String, error: String): String = JSONObject()
    .put("t", "reject")
    .put("id", opId)
    .put("error", error)
    .toString()

fun helloJson(deviceId: String, name: String, phone: String, role: String): String = JSONObject()
    .put("t", "hello")
    .put("deviceId", deviceId)
    .put("name", name)
    .put("phone", phone)
    .put("role", role)
    .toString()
