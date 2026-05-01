package com.eflyuav.aifarm.ui.resources

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.model.Field

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldsScreen(navController: NavHostController) {
    // Mock data for persistent fields (3.1.4)
    val fields = listOf(
        Field("F001", "北区玉米地", 50.5),
        Field("F002", "南区小麦地", 32.0),
        Field("F003", "试验田A", 5.2)
    )

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("地块管理") })
        }
    ) { paddingValues ->
        if (fields.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                Text("暂无地块信息，请在首页绘制")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(fields) { field ->
                    FieldItem(field)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun FieldItem(field: Field) {
    ListItem(
        headlineContent = { Text(field.name) },
        supportingContent = { Text("面积: ${field.area} 亩") },
        leadingContent = {
            Icon(Icons.Default.Layers, contentDescription = null)
        },
        trailingContent = {
            TextButton(onClick = { /* TODO: 查看详情或编辑 */ }) {
                Text("详情")
            }
        }
    )
}
