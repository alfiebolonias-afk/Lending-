package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LoanWithPayments
import com.example.ui.DashboardUiState
import com.example.ui.LoanFilter
import com.example.ui.PortfolioSummary
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.LoanCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.util.FormatUtils
import kotlin.math.roundToInt

@Composable
fun OverviewScreen(
    uiState: DashboardUiState,
    onSelectFilter: (LoanFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenLoanDetail: (Long) -> Unit,
    onLogPayment: (LoanWithPayments) -> Unit,
    onAddLoan: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 104.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.dashboard_title),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.dashboard_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                    PortfolioHeroCard(summary = uiState.summary)
                }
            }

            if (uiState.allLoans.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text(stringResource(R.string.search_loans_hint)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_loans_input")
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(LoanFilter.entries) { filter ->
                                val selected = uiState.selectedFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectFilter(filter) },
                                    label = { Text(filter.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            if (!uiState.isLoading && uiState.allLoans.isEmpty()) {
                item {
                    Box(modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                        EmptyLedgerState(onAddLoan = onAddLoan)
                    }
                }
            } else if (!uiState.isLoading && uiState.filteredLoans.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.empty_filtered_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.empty_filtered_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (isWide) {
                val rows = uiState.filteredLoans.chunked(2)
                items(rows, key = { row -> row.first().loan.id }) { pair ->
                    Row(
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { loanItem ->
                            Box(modifier = Modifier.weight(1f)) {
                                LoanCard(
                                    item = loanItem,
                                    onClick = { onOpenLoanDetail(loanItem.loan.id) },
                                    onLogPayment = { onLogPayment(loanItem) }
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(uiState.filteredLoans, key = { it.loan.id }) { loanItem ->
                    Box(modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                        LoanCard(
                            item = loanItem,
                            onClick = { onOpenLoanDetail(loanItem.loan.id) },
                            onLogPayment = { onLogPayment(loanItem) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortfolioHeroCard(summary: PortfolioSummary) {
    val ledgerColors = LocalLedgerColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF0A3D33),
            Color(0xFF0F5647),
            Color(0xFF174A46)
        )
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.net_position_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFCDEEE3)
                    )
                    if (summary.overdueCount > 0) {
                        StatusBadge(
                            text = "${summary.overdueCount} Overdue",
                            containerColor = ledgerColors.overdueContainer,
                            contentColor = ledgerColors.overdue
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = FormatUtils.formatSignedCurrency(summary.netPosition),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = LedgerMonoFont,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(0xFFFFFFFF)
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0x1FFFFFFF)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = Color(0xFFF6B98E),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.total_borrowed_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFE5ECE9)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = FormatUtils.formatCurrency(summary.totalBorrowedRemaining),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = LedgerMonoFont,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                            Text(
                                text = "${summary.activeBorrowedCount} active",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB7D3CB)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0x1FFFFFFF)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = Color(0xFF8DEFD4),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.total_lent_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFE5ECE9)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = FormatUtils.formatCurrency(summary.totalLentRemaining),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = LedgerMonoFont,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                            Text(
                                text = "${summary.activeLentCount} active",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB7D3CB)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.repayment_progress_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCDEEE3)
                    )
                    Text(
                        text = "${(summary.overallRepaidProgress * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = LedgerMonoFont),
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { summary.overallRepaidProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Color(0xFF7CE8CA),
                    trackColor = Color(0x33FFFFFF)
                )
            }
        }
    }
}
