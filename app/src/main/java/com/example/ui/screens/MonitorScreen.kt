package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.MonitorSettings
import com.example.model.MarketPair
import com.example.model.Timeframe
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.WaitAmber
import com.example.worker.NotificationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val CRON_SCRIPT_TEMPLATE = """# 1. Simpan sebagai bbma-cron.mjs (Node.js 18+)
# Jalankan otomatis 24/7 via crontab: */15 * * * * node /opt/bbma/bbma-cron.mjs

const SYMBOLS = ["GC=F", "EURUSD=X", "GBPUSD=X", "USDJPY=X"];
const BOT_TOKEN = process.env.TELEGRAM_BOT_TOKEN;
const CHAT_ID = process.env.TELEGRAM_CHAT_ID;

for (const sym of SYMBOLS) {
  const url = `https://query1.finance.yahoo.com/v8/finance/chart/${'$'}{sym}?interval=1h&range=1mo`;
  const res = await fetch(url, { headers: { "User-Agent": "Mozilla/5.0" } });
  const json = await res.json();
  const q = json.chart.result[0].indicators.quote[0];
  const closes = q.close.filter(Boolean);
  const last = closes.at(-1);
  const sma20 = closes.slice(-20).reduce((a, b) => a + b, 0) / 20;
  // Tambahkan logika CSAK/CSM/Reentry di sini lalu kirim ke Telegram:
  if (last > sma20 && BOT_TOKEN && CHAT_ID) {
    await fetch(`https://api.telegram.org/bot${'$'}{BOT_TOKEN}/sendMessage`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ chat_id: CHAT_ID, text: `BBMA Alert ${'$'}{sym}: ${'$'}{last}` })
    });
  }
}"""

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonitorScreen(
    settings: MonitorSettings,
    onToggleMonitor: (Boolean) -> Unit,
    onSelectInterval: (Int) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onTogglePair: (MarketPair) -> Unit,
    onToggleNotifyWait: (Boolean) -> Unit,
    onTriggerInstantScan: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var hasNotifPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasNotifPermission = granted
            if (granted) {
                onShowMessage("Izin notifikasi sinyal 24/7 diaktifkan.")
            } else {
                onShowMessage("Izin notifikasi ditolak. Aktifkan di Setelan Android untuk menerima alert.")
            }
        }
    )

    val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault())

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Notification permission banner on Android 13+
        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = WaitAmber.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, WaitAmber.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = WaitAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Izin Notifikasi Diperlukan",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Agar ponsel bisa memberi tahu Anda saat sinyal CSAK/CSM/Reentry muncul 24/7.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            modifier = Modifier.testTag("grant_notif_button")
                        ) {
                            Text("Izinkan")
                        }
                    }
                }
            }
        }

        // 2. Android WorkManager 24/7 Background Control Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (settings.isEnabled) BullishEmerald.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ScheduleSend,
                                contentDescription = null,
                                tint = if (settings.isEnabled) BullishEmerald else MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Pemantau Latar Belakang 24/7",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (settings.isEnabled) {
                                        "Aktif • Berjalan otomatis di latar belakang (WorkManager)"
                                    } else {
                                        "Nonaktif • Aktifkan untuk memindai tanpa membuka aplikasi"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (settings.isEnabled) BullishEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.isEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onToggleMonitor(enabled)
                            },
                            modifier = Modifier.testTag("toggle_background_monitor")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Interval Pemindaian Otomatis",
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15 to "15 Menit", 30 to "30 Menit", 60 to "1 Jam", 240 to "4 Jam").forEach { (mins, label) ->
                                FilterChip(
                                    selected = settings.intervalMinutes == mins,
                                    onClick = { onSelectInterval(mins) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Timeframe Pemantauan",
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Timeframe.entries.forEach { tf ->
                                FilterChip(
                                    selected = settings.timeframeCode == tf.code,
                                    onClick = { onSelectTimeframe(tf) },
                                    label = { Text(tf.code) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Pair yang Dipantau 24/7",
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MarketPair.entries.forEach { pair ->
                                FilterChip(
                                    selected = settings.monitoredPairCodes.contains(pair.code),
                                    onClick = { onTogglePair(pair) },
                                    label = { Text(pair.code) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kirim Notifikasi Status WAIT",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Jika nonaktif, notifikasi hanya muncul saat ada CSAK, CSM, atau Reentry.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.notifyOnWait,
                            onCheckedChange = onToggleNotifyWait
                        )
                    }

                    Button(
                        onClick = {
                            onTriggerInstantScan()
                            onShowMessage("Pemindaian latar belakang dimulai. Hasil akan masuk ke Histori.")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("instant_background_scan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Uji Pindai Latar Belakang Sekarang")
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Status Eksekusi Terakhir",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = settings.lastScanSummary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (settings.lastScanMillis > 0L) {
                                Text(
                                    text = "Waktu: ${dateFormat.format(Date(settings.lastScanMillis))}",
                                    style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Battery Optimization Note for Android 24/7 Reliability
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.BatterySaver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Agar WorkManager Tetap Lancar di Ponsel",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Android membatasi interval minimal latar belakang ke 15 menit demi baterai. Pada perangkat Xiaomi/OPPO/Samsung, buka Info Aplikasi > Baterai > pilih 'Tidak Dibatasi' agar jadwal 24/7 tidak ditunda saat layar mati.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 4. External Cron Server 24/7 Guide (No Browser Needed + Cost Breakdown)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudQueue,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Panduan Cron Server 24/7 (Tanpa Browser)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Cara menjalankan pemindai penuh 24/7 di cloud server & estimasi biayanya",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "Berbeda dengan halaman web yang berhenti saat tab browser ditutup, Cron Server berjalan independen di cloud 24/7. Berikut 3 opsi aktivasi paling praktis:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ServerOptionItem(
                        title = "1. GitHub Actions Scheduled Cron",
                        costBadge = "GRATIS ($0 / bulan)",
                        costColor = BullishEmerald,
                        steps = "Buat file .github/workflows/bbma-cron.yml dengan jadwal cron: '*/15 * * * *'. Gratis penuh untuk repositori publik atau hingga 2.000 menit/bulan pada repositori privat. Tidak perlu kartu kredit."
                    )

                    ServerOptionItem(
                        title = "2. Cloudflare Workers Cron Triggers",
                        costBadge = "GRATIS ($0 / bulan)",
                        costColor = BullishEmerald,
                        steps = "Deploy worker ringan dengan konfigurasi [triggers] crons = [\"*/5 * * * *\"]. Paket gratis mencakup 100.000 eksekusi per hari — jauh di atas kebutuhan scan per 5 menit (~288 eksekusi/hari)."
                    )

                    ServerOptionItem(
                        title = "3. VPS Linux (Ubuntu + Crontab)",
                        costBadge = "BERBAYAR (~$4–$6 / bulan)",
                        costColor = WaitAmber,
                        steps = "Cocok untuk eksekusi real-time tiap 1 menit atau menyimpan database sinyal multi-pengguna. Pasang Node.js di VPS, isi environment TELEGRAM_BOT_TOKEN, lalu aktifkan crontab -e."
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Template Skrip Cron Server",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(CRON_SCRIPT_TEMPLATE))
                                onShowMessage("Skrip Cron 24/7 disalin ke clipboard.")
                            },
                            modifier = Modifier.testTag("copy_cron_script_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Salin Skrip")
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = CRON_SCRIPT_TEMPLATE,
                            style = MonoPriceStyle.copy(
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                fontWeight = FontWeight.Normal
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerOptionItem(
    title: String,
    costBadge: String,
    costColor: androidx.compose.ui.graphics.Color,
    steps: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = costColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = costBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = costColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = steps,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
