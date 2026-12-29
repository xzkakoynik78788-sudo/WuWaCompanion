package com.wuwa.companion

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wuwa.companion.data.CompanionDatabase
import com.wuwa.companion.data.PackImporter
import com.wuwa.companion.data.PointEntity
import com.wuwa.companion.data.RegionEntity
import com.wuwa.companion.domain.RoutePlanner
import com.wuwa.companion.overlay.OverlayService
import com.wuwa.companion.ui.CompanionScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = CompanionDatabase.getInstance(this)

        setContent {
            val scope = rememberCoroutineScope()
            val lifecycleOwner = LocalLifecycleOwner.current

            var regions by remember { mutableStateOf<List<RegionEntity>>(emptyList()) }
            var points by remember { mutableStateOf<List<PointEntity>>(emptyList()) }
            var targetAstrites by remember { mutableIntStateOf(0) }
            var starterMode by remember { mutableStateOf(false) }
            var statusMessage by remember { mutableStateOf("") }
            var overlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(this)) }

            suspend fun reloadData() {
                regions = db.dao().getRegions()
                points = db.dao().getAllPoints()
            }

            LaunchedEffect(Unit) {
                val importedCount = PackImporter.importBasePackIfEmpty(this@MainActivity, db)
                reloadData()
                statusMessage = "Загружено точек: $importedCount"
            }

            val lifecycleOwnerState = lifecycleOwner.lifecycle
            LaunchedEffect(lifecycleOwnerState) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        overlayPermission = Settings.canDrawOverlays(this@MainActivity)
                    }
                }
                lifecycleOwnerState.addObserver(observer)
            }

            val packPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    val result = PackImporter.importFromUri(this@MainActivity, uri, db)
                    result.onSuccess { count ->
                        reloadData()
                        statusMessage = "Пак импортирован, точек: $count"
                    }.onFailure { err ->
                        statusMessage = "Ошибка импорта: ${err.message}"
                    }
                }
            }

            val routePlan = remember(targetAstrites, starterMode, regions, points) {
                RoutePlanner.buildRoute(
                    targetAstrites = targetAstrites,
                    starterMode = starterMode,
                    regions = regions,
                    points = points
                )
            }

            CompanionScreen(
                regions = regions,
                points = points,
                routePlan = routePlan,
                targetAstrites = targetAstrites,
                starterMode = starterMode,
                overlayPermissionGranted = overlayPermission,
                statusMessage = statusMessage,
                onTargetChange = { targetAstrites = it },
                onStarterModeChange = { starterMode = it },
                onToggleCollected = { point: PointEntity ->
                    scope.launch {
                        db.dao().setCollected(point.id, !point.isCollected)
                        reloadData()
                    }
                },
                onImportPackClick = {
                    packPicker.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*"))
                },
                onRequestOverlayPermission = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                },
                onStartOverlay = {
                    val summary = if (targetAstrites > 0) {
                        "WuWa • Маршрут: ${routePlan.totalAstrites}/$targetAstrites"
                    } else {
                        "WuWa • Точек в маршруте: ${routePlan.points.size}"
                    }
                    OverlayService.startOrUpdate(this@MainActivity, summary)
                },
                onToggleClickThrough = {
                    OverlayService.toggleClickThrough(this@MainActivity)
                },
                onStopOverlay = {
                    OverlayService.stop(this@MainActivity)
                }
            )
        }
    }
}
