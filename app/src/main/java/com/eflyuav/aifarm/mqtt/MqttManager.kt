package com.eflyuav.aifarm.mqtt

import android.content.Context
import android.util.Log
import com.eflyuav.aifarm.protocol.FourWisCommandEnvelope
import com.eflyuav.aifarm.protocol.FourWisTopics
import com.google.gson.Gson
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

class MqttManager(context: Context) {
    private var client: MqttClient? = null
    private val TAG = "MqttManager"
    private val gson = Gson()

    fun connect(serverUrl: String, clientId: String) {
        try {
            client = MqttClient(serverUrl, clientId, MemoryPersistence())
            val options = MqttConnectOptions().apply {
                isCleanSession = true
                connectionTimeout = 10
                keepAliveInterval = 20
            }
            client?.connect(options)
            Log.d(TAG, "Connected to $serverUrl")
        } catch (e: MqttException) {
            Log.e(TAG, "Connection failed: ${e.message}")
        }
    }

    fun publish(topic: String, message: String) {
        try {
            val mqttMessage = MqttMessage(message.toByteArray())
            mqttMessage.qos = 1
            mqttMessage.isRetained = false
            client?.publish(topic, mqttMessage)
        } catch (e: MqttException) {
            Log.e(TAG, "Publish failed: ${e.message}")
        }
    }

    fun publishCommand(command: FourWisCommandEnvelope) {
        publish(FourWisTopics.commandDown(command.machineId), gson.toJson(command))
    }

    fun subscribeStatus(machineId: String, callback: (String) -> Unit) {
        subscribe(FourWisTopics.statusUp(machineId), callback)
    }

    fun subscribeTelemetry(machineId: String, callback: (String) -> Unit) {
        subscribe(FourWisTopics.telemetryUp(machineId), callback)
    }

    fun subscribeAck(machineId: String, callback: (String) -> Unit) {
        subscribe(FourWisTopics.ackUp(machineId), callback)
    }

    fun subscribe(topic: String, callback: (String) -> Unit) {
        try {
            client?.subscribe(topic) { _, message ->
                callback(String(message.payload))
            }
        } catch (e: MqttException) {
            Log.e(TAG, "Subscribe failed: ${e.message}")
        }
    }

    fun disconnect() {
        client?.disconnect()
    }
}
