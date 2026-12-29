package com.wuwa.companion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wuwa.companion.data.PointEntity
import com.wuwa.companion.data.RegionEntity
import com.wuwa.companion.domain.RoutePlanResult
import kotlin.math.hypot

@Composable
fun CompanionScreen(
    regions: List<RegionEntity>,
    points: List<PointEntity>,
    routePlan: RoutePlanResult,
    targetAstrites: Int,
    starterMode: Boolean,
    overlayPermissionGranted: Boolean,
    statusMessage: String,
    onTargetChange: (Int) -> Unit,
    onStarterModeChange: (Boolean) -> Unit,
    onToggleCollected: (PointEntity) -> Unit,
    onImportPackClick: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onStartOverlay: () -> Unit,
    onToggleClickThrough: () -> Unit,
    onStopOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) }
    var selectedRegionId by remember { mutableStateOf<String?>(null) }
    var targetInput by remember(targetAstrites) { mutableStateOf(targetAstrites.toString()) }

    val filteredPoints = remember(points, selectedRegionId, starterMode, regions) {
        val starterIds = regions.filter { it.isStarterFriendly }.map { it.id }.toSet()
        points.filter { point ->
            val regionOk = selectedRegionId == null || point.regionId == selectedRegionId
            val starterOk = !starterMode || (!point.requiresStory && point.regionId in starterIds)
            regionOk && starterOk
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E1117)),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "WuWa Компаньон",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            if (statusMessage.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = statusMessage,
                    color = Color(0xFF8CC8FF),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Карта") }
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Маршрут (${routePlan.totalAstrites}/${routePlan.targetAstrites})") }
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { Text("Паки и оверлей") }
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF171C26)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Режим новичка", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Скрывать сюжетные ограничения и поздние регионы",
                            color = Color(0xFF9AA7BD),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = starterMode, onCheckedChange = onStarterModeChange)
                }
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedRegionId == null,
                            onClick = { selectedRegionId = null },
                            label = { Text("Все") }
                        )
                        regions.forEach { region ->
                            FilterChip(
                                selected = selectedRegionId == region.id,
                                onClick = { selectedRegionId = region.id },
                                label = { Text(region.name) }
                            )
                        }
                    }
                }

                item {
                    InteractiveMapCanvas(
                        points = filteredPoints,
                        routeIds = routePlan.points.map { it.id }.toSet(),
                        onPointTap = onToggleCollected
                    )
                }

                itemsIndexed(filteredPoints, key = { _, p -> p.id }) { _, point ->
                    PointCard(point = point, onClick = { onToggleCollected(point) })
                }
            }

            1 -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF171C26)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = targetInput,
                                onValueChange = { raw ->
                                    targetInput = raw.filter { it.isDigit() }
                                    targetInput.toIntOrNull()?.let { onTargetChange(it.coerceAtLeast(0)) }
                                },
                                label = { Text("Цель астритов") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = if (routePlan.isTargetReached) {
                                    "Цель достигнута: ${routePlan.totalAstrites} / ${routePlan.targetAstrites} астритов"
                                } else {
                                    "Набрано: ${routePlan.totalAstrites} / ${routePlan.targetAstrites} астритов (добавьте больше точек в пак)"
                                },
                                color = if (routePlan.isTargetReached) Color(0xFF6EE7B7) else Color(0xFFFCD34D),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                itemsIndexed(routePlan.points, key = { _, p -> p.id }) { index, point ->
                    PointCard(
                        point = point,
                        prefix = "${index + 1}. ",
                        onClick = { onToggleCollected(point) }
                    )
                }
            }

            else -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF171C26)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Офлайн-обновление паков", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(
                                "Поддерживаются архивы .zip с JSON-паком и отдельные .json файлы. Прогресс собранных точек сохраняется.",
                                color = Color(0xFF9AA7BD),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(onClick = onImportPackClick, modifier = Modifier.fillMaxWidth()) {
                                Text("Выбрать ZIP или JSON пак")
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF171C26)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Системный оверлей", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(
                                if (overlayPermissionGranted) "Разрешение на показ поверх окон выдано"
                                else "Требуется разрешение «Наложение поверх других окон»",
                                color = if (overlayPermissionGranted) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (!overlayPermissionGranted) {
                                OutlinedButton(
                                    onClick = onRequestOverlayPermission,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Открыть настройки разрешения")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onStartOverlay, modifier = Modifier.weight(1f)) {
                                    Text("Запустить")
                                }
                                OutlinedButton(onClick = onToggleClickThrough, modifier = Modifier.weight(1f)) {
                                    Text("Click-through")
                                }
                                OutlinedButton(onClick = onStopOverlay, modifier = Modifier.weight(1f)) {
                                    Text("Стоп")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveMapCanvas(
    points: List<PointEntity>,
    routeIds: Set<String>,
    onPointTap: (PointEntity) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF121926))
            .border(1.dp, Color(0xFF28354D), RoundedCornerShape(14.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val hit = points.minByOrNull { p ->
                            hypot(p.x * w - offset.x, p.y * h - offset.y)
                        } ?: return@detectTapGestures
                        val dist = hypot(hit.x * w - offset.x, hit.y * h - offset.y)
                        if (dist <= 48f) {
                            onPointTap(hit)
                        }
                    }
                }
        ) {
            val step = 64f
            var gx = step
            while (gx < size.width) {
                drawLine(
                    color = Color(0x223B527A),
                    start = Offset(gx, 0f),
                    end = Offset(gx, size.height),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
                gx += step
            }
            var gy = step
            while (gy < size.height) {
                drawLine(
                    color = Color(0x223B527A),
                    start = Offset(0f, gy),
                    end = Offset(size.width, gy),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
                gy += step
            }

            points.forEach { point ->
                val center = Offset(point.x * size.width, point.y * size.height)
                val color = when {
                    point.isCollected -> Color(0xFF4ADE80)
                    point.id in routeIds -> Color(0xFF38BDF8)
                    else -> Color(0xFFFBBF24)
                }
                drawCircle(color = color.copy(alpha = 0.25f), radius = 22f, center = center)
                drawCircle(color = color, radius = 11f, center = center)
            }
        }

        Text(
            text = "Нажмите на точку на карте, чтобы отметить сбор",
            color = Color(0xFFB8C7E0),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        )
    }
}

@Composable
private fun PointCard(
    point: PointEntity,
    prefix: String = "",
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (point.isCollected) Color(0xFF15261E) else Color(0xFF171C26)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "$prefix${point.title}",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${point.category} • ${point.notes}",
                    color = Color(0xFF9AA7BD),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (point.isCollected) "Собрано" else "+${point.astriteReward}",
                color = if (point.isCollected) Color(0xFF6EE7B7) else Color(0xFF7CC4FF),
                fontWeight = FontWeight.Bold
            )
        }
    }
}
