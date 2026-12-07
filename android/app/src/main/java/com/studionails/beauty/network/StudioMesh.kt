package com.studionails.beauty.network

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocketFactory

/**
 * Canal de mensajes por internet (MQTT TLS).
 * Solo transporta operaciones y copias de la libreta.
 * La autoridad sigue en el teléfono de la manicura.
 *
 * broker.hivemq.com es un relay público gratuito: no guarda la agenda,
 * solo reenvía mensajes entre teléfonos que comparten el mismo studioId.
 */
class StudioMesh(
    private val onMessage: (topic: String, body: String) -> Unit,
    private val onStatus: (online: Boolean, detail: String) -> Unit,
) {
    private var client: MqttClient? = null
    private val running = AtomicBoolean(false)
    private var studioId: String = ""
    private var deviceId: String = ""

    fun topicOps(studio: String) = "snb/v1/$studio/ops"
    fun topicSnap(studio: String) = "snb/v1/$studio/snap"
    fun topicReject(studio: String) = "snb/v1/$studio/reject"
    fun topicHello(studio: String) = "snb/v1/$studio/hello"

    @Synchronized
    fun connect(studio: String, device: String) {
        if (studio.isBlank() || device.isBlank()) {
            return
        }
        if (studioId == studio && client?.isConnected == true) {
            running.set(true)
            return
        }
        if (studioId == studio && running.get() && client != null) return
        disconnectQuiet()
        studioId = studio
        deviceId = device
        running.set(true)
        Thread({
            try {
                val id = "snb-" + device.take(23)
                val mqtt = MqttClient(Broker, id, MemoryPersistence())
                mqtt.setCallback(object : MqttCallbackExtended {
                    override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                        try {
                            mqtt.subscribe(topicOps(studio), 1)
                            mqtt.subscribe(topicSnap(studio), 1)
                            mqtt.subscribe(topicReject(studio), 1)
                            mqtt.subscribe(topicHello(studio), 1)
                            if (running.get() && studioId == studio) onStatus(true, "En línea")
                        } catch (error: Exception) {
                            if (running.get()) onStatus(false, error.message ?: "No se pudo suscribir")
                        }
                    }
                    override fun connectionLost(cause: Throwable?) {
                        if (running.get()) onStatus(false, "Reconectando…")
                    }
                    override fun messageArrived(topic: String?, message: MqttMessage?) {
                        if (topic == null || message == null) return
                        onMessage(topic, String(message.payload, Charsets.UTF_8))
                    }
                    override fun deliveryComplete(token: IMqttDeliveryToken?) {}
                })
                val options = MqttConnectOptions().apply {
                    isAutomaticReconnect = true
                    isCleanSession = false
                    connectionTimeout = 20
                    keepAliveInterval = 30
                    socketFactory = SSLSocketFactory.getDefault()
                    maxInflight = 20
                }
                mqtt.connect(options)
                client = mqtt
            } catch (error: Exception) {
                running.set(false)
                onStatus(false, error.message ?: "No se pudo conectar")
            }
        }, "studio-mesh").start()
    }

    @Synchronized
    fun disconnect() {
        disconnectQuiet()
        onStatus(false, "Desconectado")
    }

    @Synchronized
    private fun disconnectQuiet() {
        running.set(false)
        try {
            client?.disconnect()
            client?.close()
        } catch (_: Exception) {
        }
        client = null
    }

    fun publish(topic: String, body: String) {
        val mqtt = client
        if (mqtt == null || !mqtt.isConnected) return
        Thread({
            try {
                val message = MqttMessage(body.toByteArray(Charsets.UTF_8)).apply {
                    qos = 1
                    isRetained = topic.contains("/snap")
                }
                mqtt.publish(topic, message)
            } catch (_: Exception) {
            }
        }, "studio-mesh-pub").start()
    }

    fun publishOps(studio: String, body: String) = publish(topicOps(studio), body)
    fun publishSnap(studio: String, body: String) = publish(topicSnap(studio), body)
    fun publishReject(studio: String, body: String) = publish(topicReject(studio), body)
    fun publishHello(studio: String, body: String) = publish(topicHello(studio), body)

    companion object {
        // Relay público TLS: no almacena la libreta; solo reenvía.
        const val Broker = "ssl://broker.hivemq.com:8883"
    }
}
