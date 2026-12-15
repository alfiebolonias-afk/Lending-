package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LoanEntity
import com.example.data.PaymentFrequency
import com.example.domain.LoanCalculator
import com.example.domain.LoanCalculator.roundCents
import com.example.ui.DashboardUiState
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.util.FormatUtils
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun SimulatorScreen(
    uiState: DashboardUiState,
    modifier: Modifier = Modifier
) {
    val activeLoans = uiState.allLoans.map { it.loan }.filter { !it.isPaidOff && it.remainingBalance > 0.0 }
    var selectedLoanId by remember { mutableLongStateOf(activeLoans.firstOrNull()?.id ?: 0L) }
    var extraMonthly by remember { mutableFloatStateOf(100f) }

    LaunchedEffect(activeLoans) {
        if (activeLoans.none { it.id == selectedLoanId }) {
            selectedLoanId = activeLoans.firstOrNull()?.id ?: 0L
        }
    }

    val selectedLoan: LoanEntity? = activeLoans.firstOrNull { it.id == selectedLoanId } ?: activeLoans.firstOrNull()
    val ledgerColors = LocalLedgerColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.simulator_screen_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.simulator_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (selectedLoan == null) {
            item {
                Surface(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoGraph,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.simulator_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.simulator_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            item {
                Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.select_loan_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activeLoans, key = { it.id }) { loan ->
                            FilterChip(
                                selected = loan.id == selectedLoan.id,
                                onClick = { selectedLoanId = loan.id },
                                label = { Text("${loan.title} (${FormatUtils.formatCompactCurrency(loan.remainingBalance)})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }

            item {
                val maxSlider = max(250f, (selectedLoan.remainingBalance * 0.5).toFloat().coerceAtMost(2000f))
                val clampedExtra = extraMonthly.coerceIn(0f, maxSlider)
                val sim = remember(selectedLoan, clampedExtra) {
                    LoanCalculator.simulatePayoff(selectedLoan, clampedExtra.toDouble())
                }
                val baselineSchedule = remember(selectedLoan) {
                    LoanCalculator.generateAmortizationSchedule(selectedLoan, 0.0)
                }
                val extraPerPeriod = when (selectedLoan.paymentFrequency) {
                    PaymentFrequency.MONTHLY -> clampedExtra.toDouble()
                    PaymentFrequency.BIWEEKLY -> (clampedExtra.toDouble() * 12.0 / 26.0).roundCents()
                    PaymentFrequency.WEEKLY -> (clampedExtra.toDouble() * 12.0 / 52.0).roundCents()
                    PaymentFrequency.ONE_TIME -> clampedExtra.toDouble()
                }
                val acceleratedSchedule = remember(selectedLoan, extraPerPeriod) {
                    LoanCalculator.generateAmortizationSchedule(selectedLoan, extraPerPeriod)
                }

                Column(
                    modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.extra_payment_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "+${FormatUtils.formatCurrency(((clampedExtra / 10f).roundToInt() * 10).toDouble())}/mo",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = LedgerMonoFont,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Slider(
                                value = clampedExtra,
                                onValueChange = { extraMonthly = ((it / 10f).roundToInt() * 10).toFloat() },
                                valueRange = 0f..maxSlider,
                                modifier = Modifier.testTag("extra_payment_slider")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            color = ledgerColors.lentContainer
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = stringResource(R.string.interest_saved_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ledgerColors.lent
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = FormatUtils.formatCurrency(sim.interestSaved),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = LedgerMonoFont,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = ledgerColors.lent
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = stringResource(R.string.months_saved_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${sim.monthsSaved} mos",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = LedgerMonoFont,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.new_payoff_date_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = FormatUtils.formatMonthYear(sim.projectedPayoffDateMillis),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Baseline Payoff",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = FormatUtils.formatMonthYear(sim.baselinePayoffDateMillis),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            PayoffTrajectoryChart(
                                startBalance = selectedLoan.remainingBalance,
                                baselineBalances = baselineSchedule.map { it.endingBalance },
                                acceleratedBalances = acceleratedSchedule.map { it.endingBalance },
                                baselineColor = MaterialTheme.colorScheme.outline,
                                acceleratedColor = MaterialTheme.colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "— Accelerated (${sim.acceleratedPeriods} payments)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "-- Current Pace (${sim.baselinePeriods} payments)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PayoffTrajectoryChart(
    startBalance: Double,
    baselineBalances: List<Double>,
    acceleratedBalances: List<Double>,
    baselineColor: Color,
    acceleratedColor: Color
) {
    val maxSteps = max(baselineBalances.size, 1)
    val maxBal = max(startBalance, 1.0)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
    ) {
        val w = size.width
        val h = size.height
        val padBottom = 8.dp.toPx()
        val usableH = h - padBottom

        // Baseline dashed curve
        val basePath = Path().apply {
            moveTo(0f, 0f)
            baselineBalances.forEachIndexed { idx, bal ->
                val x = ((idx + 1).toFloat() / maxSteps.toFloat()) * w
                val y = ((1.0 - (bal / maxBal)).toFloat() * usableH).coerceIn(0f, usableH)
                lineTo(x, y)
            }
        }
        drawPath(
            path = basePath,
            color = baselineColor,
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )
        )

        // Accelerated solid curve
        val accelPath = Path().apply {
            moveTo(0f, 0f)
            acceleratedBalances.forEachIndexed { idx, bal ->
                val x = ((idx + 1).toFloat() / maxSteps.toFloat()) * w
                val y = ((1.0 - (bal / maxBal)).toFloat() * usableH).coerceIn(0f, usableH)
                lineTo(x, y)
            }
        }
        drawPath(
            path = accelPath,
            color = acceleratedColor,
            style = Stroke(
                width = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        )

        // Baseline axis line
        drawLine(
            color = baselineColor.copy(alpha = 0.35f),
            start = Offset(0f, usableH),
            end = Offset(w, usableH),
            strokeWidth = 1.dp.toPx()
        )
    }
}
