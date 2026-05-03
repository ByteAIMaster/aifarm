package com.eflyuav.aifarm.data

import com.eflyuav.aifarm.model.EquipmentType
import com.eflyuav.aifarm.model.Machine
import com.eflyuav.aifarm.model.MachineStatus
import com.eflyuav.aifarm.mavlink.MavlinkEndpoint

object MachineRepository {
    val machines: List<Machine> = listOf(
        Machine("001", "雷沃欧豹", "M1204-X", EquipmentType.MACHINE, MachineStatus.ONLINE, 0.8f, 4, MavlinkEndpoint.DEFAULT.host),
        Machine("002", "作业机器人A1", "Robot-V1", EquipmentType.ROBOT, MachineStatus.ONLINE, 0.9f, 5, MavlinkEndpoint.DEFAULT.host),
        Machine("003", "东方红", "LF2204", EquipmentType.MACHINE, MachineStatus.OFFLINE, 0.4f, 2)
    )

    fun findMachine(id: String): Machine? = machines.firstOrNull { it.id == id }
}
