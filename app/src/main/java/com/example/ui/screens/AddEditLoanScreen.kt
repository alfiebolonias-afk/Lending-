package com.example.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LoanCategory
import com.example.data.LoanDirection
import com.example.data.LoanEntity
import com.example.data.PaymentFrequency
import com.example.domain.LoanCalculator
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditLoanScreen(
    editingLoanId: Long?,
    loadLoan: suspend (Long) -> LoanEntity?,
    onBack: () -> Unit,
    onSave: (
        editingId: Long?,
        title: String,
        counterparty: String,
        direction: LoanDirection,
        category: LoanCategory,
        principalAmount: Double,
        remainingBalance: Double?,
        annualInterestRate: Double,
        termMonths: Int,
        paymentFrequency: PaymentFrequency,
        startDateMillis: Long,
        nextDueDateMillis: Long,
        notes: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEditing = editingLoanId != null && editingLoanId > 0L

    var direction by remember { mutableStateOf(LoanDirection.BORROWED) }
    var title by remember { mutableStateOf("") }
    var counterparty by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(LoanCategory.PERSONAL) }
    var principalText by remember { mutableStateOf("") }
    var remainingText by remember { mutableStateOf("") }
    var aprText by remember { mutableStateOf("0.0") }
    var termMonthsText by remember { mutableStateOf("12") }
    var frequency by remember { mutableStateOf(PaymentFrequency.MONTHLY) }
    var startDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nextDueDateMillis by remember {
        mutableLongStateOf(LoanCalculator.advanceDueDate(System.currentTimeMillis(), PaymentFrequency.MONTHLY))
    }
    var notes by remember { mutableStateOf("") }

    var activeDateTarget by remember { mutableStateOf<Int?>(null) } // 0 = start, 1 = nextDue
    var loaded by remember { mutableStateOf(!isEditing) }

    LaunchedEffect(editingLoanId) {
        if (isEditing && editingLoanId != null) {
            val existing = loadLoan(editingLoanId)
            if (existing != null) {
                direction = existing.direction
                title = existing.title
                counterparty = existing.counterparty
                category = existing.category
                principalText = String.format("%.2f", existing.principalAmount)
                remainingText = String.format("%.2f", existing.remainingBalance)
                aprText = String.format("%.2f", existing.annualInterestRate)
                termMonthsText = existing.termMonths.toString()
                frequency = existing.paymentFrequency
                startDateMillis = existing.startDateMillis
                nextDueDateMillis = existing.nextDueDateMillis
                notes = existing.notes
            }
            loaded = true
        }
    }

    if (activeDateTarget != null) {
        val initial = if (activeDateTarget == 0) startDateMillis else nextDueDateMillis
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { activeDateTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { chosen ->
                            if (activeDateTarget == 0) {
                                startDateMillis = chosen
                            } else {
                                nextDueDateMillis = chosen
                            }
                        }
                        activeDateTarget = null
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { activeDateTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    val principalVal = principalText.toDoubleOrNull() ?: 0.0
    val remainingVal = if (isEditing) remainingText.toDoubleOrNull() else principalVal
    val aprVal = aprText.toDoubleOrNull() ?: 0.0
    val termVal = termMonthsText.toIntOrNull() ?: 12

    val estimatedInstallment = remember(principalVal, aprVal, termVal, frequency) {
        LoanCalculator.calculateInstallment(
            principal = principalVal,
            annualRatePercent = aprVal,
            termMonths = termVal,
            frequency = frequency
        )
    }

    val canSave = loaded &&
        title.trim().isNotEmpty() &&
        counterparty.trim().isNotEmpty() &&
        principalVal > 0.0 &&
        termVal >= 1 &&
        (!isEditing || (remainingVal != null && remainingVal >= 0.0 && remainingVal <= principalVal + 0.01))

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditing) stringResource(R.string.edit_loan_title)
                        else stringResource(R.string.new_loan_title)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("add_edit_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_content_desc)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.loan_direction_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        LoanDirection.entries.forEachIndexed { index, dir ->
                            SegmentedButton(
                                selected = direction == dir,
                                onClick = { direction = dir },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = LoanDirection.entries.size
                                ),
                                modifier = Modifier.testTag("direction_${dir.name.lowercase()}")
                            ) {
                                Text(dir.label)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.loan_title_label)) },
                        placeholder = { Text(stringResource(R.string.loan_title_placeholder)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loan_title_input"),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = counterparty,
                        onValueChange = { counterparty = it },
                        label = {
                            Text(
                                if (direction == LoanDirection.BORROWED) {
                                    stringResource(R.string.counterparty_borrowed_label)
                                } else {
                                    stringResource(R.string.counterparty_lent_label)
                                }
                            )
                        },
                        placeholder = { Text(stringResource(R.string.counterparty_placeholder)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loan_counterparty_input"),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Column {
                        Text(
                            text = stringResource(R.string.category_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LoanCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = principalText,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    principalText = input
                                }
                            },
                            label = { Text(stringResource(R.string.principal_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loan_principal_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        if (isEditing) {
                            OutlinedTextField(
                                value = remainingText,
                                onValueChange = { input ->
                                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                        remainingText = input
                                    }
                                },
                                label = { Text("Remaining ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("loan_remaining_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = aprText,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    aprText = input
                                }
                            },
                            label = { Text(stringResource(R.string.apr_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loan_apr_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        OutlinedTextField(
                            value = termMonthsText,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.matches(Regex("^\\d{0,3}$"))) {
                                    termMonthsText = input
                                }
                            },
                            label = { Text(stringResource(R.string.term_months_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loan_term_input"),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Column {
                        Text(
                            text = stringResource(R.string.frequency_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentFrequency.entries.forEach { freq ->
                                FilterChip(
                                    selected = frequency == freq,
                                    onClick = { frequency = freq },
                                    label = { Text(freq.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${stringResource(R.string.estimated_installment_label)} (${frequency.label})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = FormatUtils.formatCurrency(estimatedInstallment),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = LedgerMonoFont,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { activeDateTarget = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.CalendarToday, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start: ${FormatUtils.formatShortDate(startDateMillis)}")
                        }

                        OutlinedButton(
                            onClick = { activeDateTarget = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.CalendarToday, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Due: ${FormatUtils.formatShortDate(nextDueDateMillis)}")
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(stringResource(R.string.notes_label)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loan_notes_input"),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = {
                            if (canSave) {
                                onSave(
                                    editingLoanId,
                                    title,
                                    counterparty,
                                    direction,
                                    category,
                                    principalVal,
                                    remainingVal,
                                    aprVal,
                                    termVal,
                                    frequency,
                                    startDateMillis,
                                    nextDueDateMillis,
                                    notes
                                )
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_loan_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (isEditing) stringResource(R.string.update_loan_button)
                            else stringResource(R.string.save_loan_button),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}
