package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BbmaSetupType
import com.example.ui.theme.BbBandCyan
import com.example.ui.theme.BbMidGold
import com.example.ui.theme.BearishCoral
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.Ma5HighMagenta
import com.example.ui.theme.WaitAmber

@Composable
fun EducationScreen(
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Editorial Hero Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_bbma_edu_banner_1796979948424),
                        contentDescription = stringResource(id = R.string.banner_education_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x3307111A),
                                        Color(0xE607111A)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = BullishEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "MODUL EDUKASI SINGKAT",
                                style = MaterialTheme.typography.labelSmall,
                                color = BullishEmerald
                            )
                        }
                        Text(
                            text = "Cara Membaca Sinyal BBMA",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Pahami struktur CSAK, CSM, Reentry, alasan status WAIT, serta filter berita & likuiditas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E1EC)
                        )
                    }
                }
            }
        }

        // 2. CSAK, CSM, Reentry Visual Cards
        item {
            Text(
                text = "1. Tiga Sinyal Utama BBMA Oma Ally",
                style = MaterialTheme.typography.titleMedium
            )
        }

        item {
            SetupDiagramCard(
                setupType = BbmaSetupType.CSAK,
                accent = BbBandCyan,
                diagramMode = DiagramMode.CSAK
            )
        }

        item {
            SetupDiagramCard(
                setupType = BbmaSetupType.CSM,
                accent = BullishEmerald,
                diagramMode = DiagramMode.CSM
            )
        }

        item {
            SetupDiagramCard(
                setupType = BbmaSetupType.REENTRY,
                accent = BbMidGold,
                diagramMode = DiagramMode.REENTRY
            )
        }

        // 3. Why Status WAIT Appears
        item {
            Text(
                text = "2. Mengapa Status WAIT Muncul?",
                style = MaterialTheme.typography.titleMedium
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, WaitAmber.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = WaitAmber.copy(alpha = 0.16f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.HourglassTop,
                                    contentDescription = null,
                                    tint = WaitAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "Status WAIT = Pelindung Modal Anda",
                            style = MaterialTheme.typography.titleSmall,
                            color = WaitAmber
                        )
                    }

                    val waitReasons = listOf(
                        "Bollinger Band Mendatar (Sideways Ketat)" to "Lebar antara Top BB dan Low BB terlalu sempit sehingga rawan fakeout bolak-balik.",
                        "Harga di Zona Netral" to "Candle belum close menembus Mid BB + MA5/10 (CSAK) maupun Outer BB (CSM), dan belum menyentuh zona Reentry.",
                        "Rasio Risk:Reward Tidak Sehat (< 1:1.5)" to "Jarak ke Stop Loss struktural terlalu lebar dibanding potensi Take Profit.",
                        "Konflik Arah Indikator" to "Misalnya candle naik sementara EMA 50 dan MA10 masih menekan turun."
                    )

                    waitReasons.forEachIndexed { idx, (title, desc) ->
                        if (idx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "• $title",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 4. When to Ignore Signals
        item {
            Text(
                text = "3. Kapan Sebaiknya Mengabaikan Sinyal?",
                style = MaterialTheme.typography.titleMedium
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, BearishCoral.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IgnoreRuleRow(
                        icon = Icons.Default.Newspaper,
                        title = "30 Menit Sebelum & Sesudah Berita Besar (High Impact)",
                        detail = "Rilis NFP AS, CPI Inflasi, atau suku bunga FOMC/ECB/BOE memicu lonjakan spread dan ekor candle panjang yang menembus SL teknis."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    IgnoreRuleRow(
                        icon = Icons.Default.Block,
                        title = "Jam Likuiditas Rendah & Rollover (04:00–05:30 WIB)",
                        detail = "Spread melebar drastis dan pergerakan sering terhenti di tengah band. Abaikan sinyal pada timeframe kecil (M15)."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    IgnoreRuleRow(
                        icon = Icons.Default.Block,
                        title = "Jumat Malam Menjelang Pasar Tutup & Melawan Tren H4/D1",
                        detail = "Hindari membuka posisi baru beberapa jam sebelum pasar libur akhir pekan, atau saat sinyal M15 melawan tren kuat EMA 50 di H4."
                    )
                }
            }
        }
    }
}

private enum class DiagramMode { CSAK, CSM, REENTRY }

@Composable
private fun SetupDiagramCard(
    setupType: BbmaSetupType,
    accent: Color,
    diagramMode: DiagramMode
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = setupType.fullTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = setupType.code,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Mini visual schematic Canvas
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .padding(10.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    // Top BB, Mid BB, Low BB schematic curves
                    drawLine(
                        color = BbBandCyan.copy(alpha = 0.6f),
                        start = Offset(0f, h * 0.18f),
                        end = Offset(w, h * 0.14f),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawLine(
                        color = BbMidGold,
                        start = Offset(0f, h * 0.55f),
                        end = Offset(w, h * 0.48f),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawLine(
                        color = BbBandCyan.copy(alpha = 0.6f),
                        start = Offset(0f, h * 0.88f),
                        end = Offset(w, h * 0.84f),
                        strokeWidth = 2.dp.toPx()
                    )

                    when (diagramMode) {
                        DiagramMode.CSAK -> {
                            // MA5 High line below breakout close
                            drawLine(
                                color = Ma5HighMagenta,
                                start = Offset(0f, h * 0.46f),
                                end = Offset(w, h * 0.36f),
                                strokeWidth = 1.6.dp.toPx()
                            )
                            // Breakout candle crossing Mid BB & MA5 High
                            drawCandleMini(w * 0.30f, h * 0.72f, h * 0.58f, h * 0.78f, h * 0.54f, BearishCoral)
                            drawCandleMini(w * 0.55f, h * 0.62f, h * 0.25f, h * 0.66f, h * 0.22f, BullishEmerald)
                            drawCandleMini(w * 0.76f, h * 0.28f, h * 0.20f, h * 0.34f, h * 0.18f, BullishEmerald)
                        }
                        DiagramMode.CSM -> {
                            // Momentum candle closing clearly above Top BB
                            drawCandleMini(w * 0.28f, h * 0.46f, h * 0.30f, h * 0.50f, h * 0.28f, BullishEmerald)
                            drawCandleMini(w * 0.52f, h * 0.32f, h * 0.08f, h * 0.36f, h * 0.04f, BullishEmerald)
                            drawCandleMini(w * 0.76f, h * 0.14f, h * 0.20f, h * 0.24f, h * 0.10f, WaitAmber)
                        }
                        DiagramMode.REENTRY -> {
                            // MA5/10 pullback zone curve
                            val maPath = Path().apply {
                                moveTo(0f, h * 0.48f)
                                cubicTo(w * 0.35f, h * 0.36f, w * 0.65f, h * 0.42f, w, h * 0.32f)
                            }
                            drawPath(maPath, Ma5HighMagenta, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                            drawCandleMini(w * 0.25f, h * 0.42f, h * 0.20f, h * 0.46f, h * 0.16f, BullishEmerald)
                            drawCandleMini(w * 0.48f, h * 0.24f, h * 0.39f, h * 0.42f, h * 0.22f, BearishCoral)
                            drawCandleMini(w * 0.72f, h * 0.38f, h * 0.16f, h * 0.42f, h * 0.12f, BullishEmerald)
                        }
                    }
                }
            }

            Text(
                text = setupType.definition,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            setupType.validationChecklist.forEach { item ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(15.dp)
                    )
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCandleMini(
    x: Float,
    openY: Float,
    closeY: Float,
    lowY: Float,
    highY: Float,
    color: Color
) {
    drawLine(
        color = color,
        start = Offset(x, highY),
        end = Offset(x, lowY),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
    val top = kotlin.math.min(openY, closeY)
    val height = kotlin.math.max(kotlin.math.abs(closeY - openY), 4.dp.toPx())
    val w = 14.dp.toPx()
    drawRect(
        color = color,
        topLeft = Offset(x - w / 2f, top),
        size = Size(w, height)
    )
}

@Composable
private fun IgnoreRuleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = BearishCoral.copy(alpha = 0.14f),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = BearishCoral,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
