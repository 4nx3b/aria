package com.aria.music.ui.screens.devspace

import android.os.Build
import android.os.Debug
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aria.music.BuildConfig
import com.aria.music.diagnostics.AriaCrashHandler
import com.aria.music.nativecore.RustCore
import com.music.innertube.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Developer Space & Performance Monitor inspired by Sora (`ui/screens/settings/devspace`).
 * Displays live JVM heap, native heap, CPU cores, Rust DSP status, crash logs,
 * and one-tap InnerTube reachability probe.
 */
@Composable
fun DevSpaceScreen(
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var javaUsedMb by remember { mutableStateOf(0.0) }
    var javaMaxMb by remember { mutableStateOf(0.0) }
    var nativeAllocMb by remember { mutableStateOf(0.0) }
    var probeStatus by remember { mutableStateOf("Tap to test InnerTube connectivity") }
    var crashText by remember { mutableStateOf(AriaCrashHandler.readLatestCrash(context)) }

    LaunchedEffect(Unit) {
        val rt = Runtime.getRuntime()
        while (true) {
            javaUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024.0 * 1024.0)
            javaMaxMb = rt.maxMemory() / (1024.0 * 1024.0)
            nativeAllocMb = Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0)
            delay(1_000L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "dev_hdr") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                }
                Column {
                    Text("Developer Space", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Aria ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "mem_card") {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Live Runtime & Memory", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    DevRow("JVM Heap", String.format("%.1f / %.0f MB", javaUsedMb, javaMaxMb))
                    DevRow("Native Heap", String.format("%.1f MB", nativeAllocMb))
                    DevRow("CPU Cores", "${Runtime.getRuntime().availableProcessors()}")
                    DevRow("Rust DSP Core", if (RustCore.isAvailable) "Loaded (16 KB aligned)" else "Fallback")
                    DevRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    DevRow("ABIs", Build.SUPPORTED_ABIS.joinToString())
                }
            }
        }
        item(key = "net_card") {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("InnerTube Connectivity Probe", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(probeStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = {
                            probeStatus = "Testing…"
                            scope.launch {
                                val t0 = System.currentTimeMillis()
                                val res = withContext(Dispatchers.IO) { YouTube.home() }
                                val ms = System.currentTimeMillis() - t0
                                probeStatus = res.fold(
                                    onSuccess = { "OK (${ms}ms) · ${it.sections.size} home shelves" },
                                    onFailure = { "Error (${ms}ms): ${it.message}" },
                                )
                            }
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Rounded.NetworkCheck, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run probe")
                    }
                }
            }
        }
        item(key = "crash_card") {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Latest Captured Crash", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row {
                            IconButton(onClick = { crashText = AriaCrashHandler.readLatestCrash(context) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Refresh, "Refresh", modifier = Modifier.size(18.dp))
                            }
                            if (crashText != null) {
                                IconButton(onClick = { AriaCrashHandler.clearLatestCrash(context); crashText = null }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Rounded.DeleteSweep, "Clear crash log", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    AriaCrashHandler.getLastSavedLocation(context)?.let {
                        Text("Last saved: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        crashText?.take(2200) ?: "No crashes recorded.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DevRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
    }
}
