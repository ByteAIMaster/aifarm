package com.eflyuav.aifarm.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavHostController) {
    var areaUnit by remember { mutableStateOf("亩") }
    var mapSource by remember { mutableStateOf("高德地图") }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("系统设置") })
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsCategory(title = "单位设置 (3.7.1)")
            SettingsItem("面积单位", areaUnit) {
                areaUnit = if (areaUnit == "亩") "公顷" else "亩"
            }
            SettingsItem("距离单位", "米") {}
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SettingsCategory(title = "地图设置 (3.7.1)")
            SettingsItem("地图源", mapSource)
            SettingsToggleItem("显示农机位置", true)
            SettingsToggleItem("显示地块边界", true)
            SettingsToggleItem("显示基准线", true)
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SettingsCategory(title = "设备调试 (3.7.2)")
            SettingsItem("传感器校准", "进入指引") {
                // TODO: 导航到校准页面
            }
            SettingsItem("作业参数模板", "管理") {
                // TODO: 模板管理
            }
            SettingsItem("参数恢复出厂设置", "") {
                // TODO: 重置逻辑
            }
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            
            SettingsCategory(title = "关于")
            SettingsItem("软件版本", "v1.0.0")
        }
    }
}

@Composable
fun SettingsCategory(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(16.dp, 8.dp, 16.dp, 4.dp)
    )
}

@Composable
fun SettingsItem(title: String, value: String, onClick: () -> Unit = {}) {
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(value, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                Icon(Icons.Default.ChevronRight, contentDescription = null)
            }
        },
        modifier = Modifier.clickable { onClick() }
    )
}

@Composable
fun SettingsToggleItem(title: String, initialValue: Boolean) {
    var checked by remember { mutableStateOf(initialValue) }
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = { checked = it })
        }
    )
}
