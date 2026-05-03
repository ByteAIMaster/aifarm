package com.eflyuav.aifarm.mavlink

data class MavlinkEndpoint(
    val name: String,
    val host: String,
    val port: Int
) {
    val address: String
        get() = "$host:$port"

    companion object {
        val WIFI_DIRECT = MavlinkEndpoint(
            name = "WiFi 数传",
            host = "192.168.4.1",
            port = 14550
        )

        val RADIO_GATEWAY_433 = MavlinkEndpoint(
            name = "433 网关",
            host = "192.168.1.100",
            port = 1455
        )

        val DEFAULT = WIFI_DIRECT
    }
}
