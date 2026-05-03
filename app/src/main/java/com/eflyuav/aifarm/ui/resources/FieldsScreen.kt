package com.eflyuav.aifarm.ui.resources

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.data.FieldEntity
import com.eflyuav.aifarm.model.LatLng
import com.eflyuav.aifarm.ui.map.AmapPicker
import com.eflyuav.aifarm.viewmodel.FieldViewModel
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldsScreen(navController: NavHostController) {
    val viewModel: FieldViewModel = viewModel()
    val fields by viewModel.fields.collectAsState()
    var editingField by remember { mutableStateOf<FieldEntity?>(null) }
    var viewingField by remember { mutableStateOf<FieldEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("地块管理") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editingField = null
                showEditor = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "添加地块")
            }
        }
    ) { paddingValues ->
        if (fields.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text("暂无地块，点击右下角添加")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(fields) { field ->
                    FieldItem(
                        field = field,
                        onView = { viewingField = field },
                        onEdit = {
                            editingField = field
                            showEditor = true
                        },
                        onDelete = { viewModel.deleteField(field) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showEditor) {
        FieldEditorDialog(
            field = editingField,
            onDismiss = { showEditor = false },
            onSave = { name, area, points ->
                val existing = editingField
                if (existing == null) {
                    viewModel.saveField(name, area, points)
                } else {
                    viewModel.updateField(existing, name, area, points)
                }
                showEditor = false
            }
        )
    }

    viewingField?.let { field ->
        FieldDetailDialog(field = field, onDismiss = { viewingField = null })
    }
}

@Composable
private fun FieldItem(
    field: FieldEntity,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val points = decodePoints(field.boundaryPointsJson)
    ListItem(
        headlineContent = { Text(field.name) },
        supportingContent = {
            Text("面积: ${field.area} 亩 | 边界点: ${points.size} | 位置: ${points.firstOrNull()?.let { "${it.latitude.format(6)}, ${it.longitude.format(6)}" } ?: "--"}")
        },
        leadingContent = { Icon(Icons.Default.Layers, contentDescription = null) },
        trailingContent = {
            Row {
                TextButton(onClick = onView) { Text("查看") }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "编辑") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "删除") }
            }
        }
    )
}

@Composable
private fun FieldEditorDialog(
    field: FieldEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Double, List<LatLng>) -> Unit
) {
    var name by remember(field) { mutableStateOf(field?.name ?: "") }
    var area by remember(field) { mutableStateOf(field?.area?.toString() ?: "") }
    var pointsText by remember(field) {
        mutableStateOf(
            decodePoints(field?.boundaryPointsJson.orEmpty()).ifEmpty {
                listOf(
                    LatLng(31.230000, 121.470000),
                    LatLng(31.230000, 121.470120),
                    LatLng(31.230090, 121.470120),
                    LatLng(31.230090, 121.470000)
                )
            }.joinToString("\n") { "${it.latitude},${it.longitude}" }
        )
    }
    val previewPoints = parsePoints(pointsText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (field == null) "添加地块" else "编辑地块") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("地块名称") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("面积(亩)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pointsText,
                    onValueChange = { pointsText = it },
                    label = { Text("边界坐标: lat,lon 每行一个点") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                AmapPicker(
                    points = previewPoints,
                    selectable = true,
                    onPointAdded = { point ->
                        pointsText = (pointsText.lineSequence()
                            .filter { it.isNotBlank() }
                            .plus("${point.latitude},${point.longitude}"))
                            .joinToString("\n")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                )
                Row {
                    TextButton(onClick = {
                        pointsText = pointsText.lines().dropLast(1).joinToString("\n")
                    }) { Text("撤销点") }
                    TextButton(onClick = { pointsText = "" }) { Text("清空") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(name.ifBlank { "未命名地块" }, area.toDoubleOrNull() ?: 0.0, parsePoints(pointsText))
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun FieldDetailDialog(field: FieldEntity, onDismiss: () -> Unit) {
    val points = decodePoints(field.boundaryPointsJson)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(field.name) },
        text = {
            Column {
                Text("面积: ${field.area} 亩")
                Spacer(Modifier.height(8.dp))
                AmapPicker(
                    points = points,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text("位置/边界:")
                points.forEachIndexed { index, point ->
                    Text("${index + 1}. ${point.latitude.format(7)}, ${point.longitude.format(7)}")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

private fun decodePoints(json: String): List<LatLng> {
    if (json.isBlank()) return emptyList()
    return runCatching {
        val type = object : TypeToken<List<LatLng>>() {}.type
        Gson().fromJson<List<LatLng>>(json, type)
    }.getOrDefault(emptyList())
}

private fun parsePoints(text: String): List<LatLng> =
    text.lines().mapNotNull { line ->
        val parts = line.split(',', '，').map { it.trim() }
        if (parts.size < 2) null else {
            val lat = parts[0].toDoubleOrNull()
            val lon = parts[1].toDoubleOrNull()
            if (lat == null || lon == null) null else LatLng(lat, lon)
        }
    }

private fun Double.format(digits: Int): String = "%.${digits}f".format(this)
