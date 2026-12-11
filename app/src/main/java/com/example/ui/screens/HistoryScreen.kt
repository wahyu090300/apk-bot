package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.SignalEntity
import com.example.model.BbmaSetupType
import com.example.model.MarketPair
import com.example.model.PerformanceStats
import com.example.model.SignalDirection
import com.example.model.SignalOutcome
import com.example.model.Timeframe
import com.example.ui.components.SetupTooltipBadge
import com.example.ui.theme.BearishCoral
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.WaitAmber
import com.example.ui.viewmodel.HistoryUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    signals: List<SignalEntity>,
    stats: PerformanceStats,
    uiState: HistoryUiState,
    selectedPair: MarketPair,
    selectedTimeframe: Timeframe,
    onOutcomeFilterChange: (SignalOutcome?) -> Unit,
    onPairFilterChange: (MarketPair?) -> Unit,
    onEvaluatePending: () -> Unit,
    onRunBacktest: (MarketPair, Timeframe) -> Unit,
    onUpdateOutcome: (Long, SignalOutcome) -> Unit,
    onDeleteSignal: (Long) -> Unit,
    onClearAll: () -> Unit,
    onTooltipClick: (BbmaSetupType) -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearDialog by remember { mutableStateOf(false) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Hapus Semua Histori?") },
            text = { Text("Seluruh catatan sinyal dan statistik Win Rate pada perangkat ini akan dihapus permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAll()
                        showClearDialog = false
                    }
                ) {
                    Text("Hapus", color = BearishCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PerformanceSummaryCard(
                stats = stats,
                uiState = uiState,
                targetPair = uiState.pairFilter ?: selectedPair,
                targetTimeframe = selectedTimeframe,
                onEvaluatePending = onEvaluatePending,
                onRunBacktest = onRunBacktest
            )
        }

        item {
            AnimatedVisibility(visible = uiState.statusBanner != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = uiState.statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Hasil & Pair",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (stats.totalSignals > 0) {
                        TextButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = BearishCoral
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Bersihkan", color = BearishCoral)
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = uiState.outcomeFilter == null,
                            onClick = { onOutcomeFilterChange(null) },
                            label = { Text("Semua (${stats.totalSignals})") }
                        )
                    }
                    items(SignalOutcome.entries) { outcome ->
                        val chipLabel = when (outcome) {
                            SignalOutcome.TP -> "TP (${stats.tpCount})"
                            SignalOutcome.SL -> "SL (${stats.slCount})"
                            SignalOutcome.WAIT -> "Open (${stats.openCount})"
                        }
                        FilterChip(
                            selected = uiState.outcomeFilter == outcome,
                            onClick = {
                                onOutcomeFilterChange(
                                    if (uiState.outcomeFilter == outcome) null else outcome
                                )
                            },
                            label = { Text(chipLabel) },
                            modifier = Modifier.testTag("filter_outcome_${outcome.code.lowercase()}")
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = uiState.pairFilter == null,
                            onClick = { onPairFilterChange(null) },
                            label = { Text("Semua Pair") }
                        )
                    }
                    items(MarketPair.entries) { pair ->
                        FilterChip(
                            selected = uiState.pairFilter == pair,
                            onClick = {
                                onPairFilterChange(if (uiState.pairFilter == pair) null else pair)
                            },
                            label = { Text(pair.code) }
                        )
                    }
                }
            }
        }

        if (signals.isEmpty()) {
            item {
                EmptyHistoryCard(
                    targetPair = uiState.pairFilter ?: selectedPair,
                    targetTimeframe = selectedTimeframe,
                    isLoading = uiState.isRunningBacktest,
                    onRunBacktest = { onRunBacktest(uiState.pairFilter ?: selectedPair, selectedTimeframe) }
                )
            }
        } else {
            items(signals, key = { it.id }) { signal ->
                SignalHistoryItemCard(
                    signal = signal,
                    onUpdateOutcome = { outcome -> onUpdateOutcome(signal.id, outcome) },
                    onDelete = { onDeleteSignal(signal.id) },
                    onTooltipClick = onTooltipClick
                )
            }
        }
    }
}

@Composable
private fun PerformanceSummaryCard(
    stats: PerformanceStats,
    uiState: HistoryUiState,
    targetPair: MarketPair,
    targetTimeframe: Timeframe,
    onEvaluatePending: () -> Unit,
    onRunBacktest: (MarketPair, Timeframe) -> Unit
) {
    val winRateFraction = (stats.winRatePercent / 100.0).toFloat().coerceIn(0f, 1f)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Analytics,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Statistik Performa BBMA",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Hanya menghitung sinyal valid (CSAK, CSM, Re-entry)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatHighlightTile(
                    label = "Win Rate",
                    value = if (stats.tpCount + stats.slCount > 0) {
                        "${"%.1f".format(stats.winRatePercent)}%"
                    } else "—",
                    accent = BullishEmerald,
                    modifier = Modifier.weight(1f)
                )
                StatHighlightTile(
                    label = "Average R:R",
                    value = if (stats.averageRiskReward > 0.0) {
                        "1:${"%.2f".format(stats.averageRiskReward)}"
                    } else "—",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatHighlightTile(
                    label = "Sinyal Valid",
                    value = "${stats.totalSignals}",
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(0.9f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { winRateFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = BullishEmerald,
                    trackColor = if (stats.slCount > 0) BearishCoral.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutcomeCountChip("TP: ${stats.tpCount}", BullishEmerald)
                    OutcomeCountChip("SL: ${stats.slCount}", BearishCoral)
                    OutcomeCountChip("Open: ${stats.openCount}", WaitAmber)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEvaluatePending,
                    enabled = !uiState.isEvaluatingPending && !uiState.isRunningBacktest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("evaluate_pending_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    if (uiState.isEvaluatingPending) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.FactCheck,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Cek TP/SL Live", style = MaterialTheme.typography.labelMedium)
                }

                Button(
                    onClick = { onRunBacktest(targetPair, targetTimeframe) },
                    enabled = !uiState.isRunningBacktest && !uiState.isEvaluatingPending,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("run_backtest_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    if (uiState.isRunningBacktest) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.QueryStats,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Uji ${targetPair.code} ${targetTimeframe.code}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun StatHighlightTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MonoPriceStyle.copy(
                    fontSize = MaterialTheme.typography.titleLarge.fontSize,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
        }
    }
}

@Composable
private fun OutcomeCountChip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SignalHistoryItemCard(
    signal: SignalEntity,
    onUpdateOutcome: (SignalOutcome) -> Unit,
    onDelete: () -> Unit,
    onTooltipClick: (BbmaSetupType) -> Unit
) {
    val pair = MarketPair.fromCode(signal.pairCode)
    val setup = BbmaSetupType.fromCode(signal.setupTypeCode)
    val direction = SignalDirection.fromCode(signal.directionCode)
    val outcome = SignalOutcome.fromCode(signal.outcomeCode)

    val outcomeColor = when (outcome) {
        SignalOutcome.TP -> BullishEmerald
        SignalOutcome.SL -> BearishCoral
        SignalOutcome.WAIT -> WaitAmber
    }
    val outcomeBadgeText = if (outcome == SignalOutcome.WAIT) "OPEN" else outcome.code
    val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${pair.code} • ${signal.timeframeCode}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            color = outcomeColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = outcomeBadgeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = outcomeColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = dateFormat.format(Date(signal.createdAtMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_signal_${signal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus sinyal dari histori",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SetupTooltipBadge(
                    setupType = setup,
                    direction = direction,
                    onTooltipClick = onTooltipClick
                )
                if (signal.riskReward > 0.0) {
                    Text(
                        text = "R:R 1:${"%.1f".format(signal.riskReward)}",
                        style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Entry ${pair.formatPrice(signal.entryPrice)}",
                    style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "SL ${pair.formatPrice(signal.stopLoss)}",
                    style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                    color = BearishCoral
                )
                Text(
                    text = "TP ${pair.formatPrice(signal.takeProfit)}",
                    style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                    color = BullishEmerald
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hasil:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SignalOutcome.entries.forEach { target ->
                    val active = outcome == target
                    val btnColor = when (target) {
                        SignalOutcome.TP -> BullishEmerald
                        SignalOutcome.SL -> BearishCoral
                        SignalOutcome.WAIT -> WaitAmber
                    }
                    OutlinedButton(
                        onClick = { onUpdateOutcome(target) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mark_${target.code.lowercase()}_${signal.id}"),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (active) btnColor.copy(alpha = 0.16f) else Color.Transparent,
                            contentColor = if (active) btnColor else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (active) btnColor else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Text(
                            text = if (target == SignalOutcome.WAIT) "OPEN" else target.code,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(
    targetPair: MarketPair,
    targetTimeframe: Timeframe,
    isLoading: Boolean,
    onRunBacktest: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Belum Ada Sinyal Valid Tercatat",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Status WAIT tidak lagi dicatat sebagai posisi agar Win Rate akurat. Tekan tombol di bawah untuk menguji sinyal BBMA pada data candle historis ${targetPair.code} (${targetTimeframe.code}).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onRunBacktest,
                enabled = !isLoading
            ) {
                Icon(
                    imageVector = Icons.Default.QueryStats,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Validasi Historis ${targetPair.code} Sekarang")
            }
        }
    }
}
