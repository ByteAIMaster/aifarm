package com.eflyuav.aifarm.mqtt

import android.content.Context
import android.util.Log
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

class MqttManager(context: Context) {
    private var client: MqttClient? = null
    private val TAG = "MqttManager"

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
            client?.publish(topic, mqttMessage)
        } catch (e: MqttException) {
            Log.e(TAG, "Publish failed: ${e.message}")
        }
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
