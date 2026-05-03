package com.eflyuav.aifarm.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.ui.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(navController: NavHostController) {
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedMapSource by remember { mutableStateOf("高德地图") }

    val searchResults = remember(searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else listOf("地块: 试验田A", "农机: 雷沃001", "任务: 播种作业").filter {
            it.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            if (isSearchActive) {
                SearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onSearch = {},
                    active = isSearchActive,
                    onActiveChange = { isSearchActive = it },
                    placeholder = { Text("搜索农机、地块、任务...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = {
                            if (searchQuery.isNotEmpty()) searchQuery = "" else isSearchActive = false
                        }) {
                            Icon(Icons.Default.History, contentDescription = null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        searchResults.forEach { result ->
                            Text(text = result, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            } else {
                TopAppBar(
                    title = { Text("宜飞农机") },
                    actions = {
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(Icons.Default.Search, contentDescription = "搜索")
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 2.dp,
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("地图功能已切换为高德地图模式")
                    Text("当前地图源：$selectedMapSource", style = MaterialTheme.typography.bodyMedium)
                    Text("说明：已保留高德地图，移除其他地图依赖。", style = MaterialTheme.typography.bodySmall)
                }
            }

            Button(onClick = { navController.navigate(Screen.RemoteControl.createRoute("machine_001")) }) {
                Icon(Icons.Default.SettingsRemote, contentDescription = null)
                Spacer(modifier = Modifier.height(0.dp))
                Text("进入遥控")
            }

            Button(onClick = { selectedMapSource = "高德地图" }) {
                Icon(Icons.Default.Language, contentDescription = null)
                Text("高德地图")
            }

            Button(onClick = {}) {
                Icon(Icons.Default.AddLocation, contentDescription = null)
                Text("绘制地块（占位）")
            }

            Button(onClick = {}) {
                Icon(Icons.Default.Timeline, contentDescription = null)
                Text("采集基准线（占位）")
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "后续可继续完善高德地图的完整交互逻辑。",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
