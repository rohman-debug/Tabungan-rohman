package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SavingsRepository
import com.example.model.LedgerFormatters
import com.example.model.SavingsCategory
import com.example.model.TransactionType
import com.example.ui.SheetMode
import com.example.ui.TransactionSheetState
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLedgerColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionModalSheet(
    state: TransactionSheetState,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveSingle: (
        category: SavingsCategory,
        type: TransactionType,
        amount: Long,
        note: String,
        dateMillis: Long,
    ) -> Unit,
    onSaveTransfer: (
        fromCategory: SavingsCategory,
        toCategory: SavingsCategory,
        amount: Long,
        note: String,
        dateMillis: Long,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val editing = state.editingTransaction
    val isEditMode = editing != null

    var mode by remember(state) { mutableStateOf(state.initialMode) }
    var selectedCategory by remember(state) { mutableStateOf(state.initialCategory) }
    var toCategory by remember(state) { mutableStateOf(state.initialToCategory) }
    var amountDigits by remember(state) {
        mutableStateOf(editing?.amount?.toString() ?: "")
    }
    var note by remember(state) { mutableStateOf(editing?.note ?: "") }
    var dateMillis by remember(state) {
        mutableLongStateOf(editing?.effectiveSortMillis ?: System.currentTimeMillis())
    }
    var errorText by remember(state) { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val quickAmounts = listOf(
        10_000L to "10rb",
        20_000L to "20rb",
        50_000L to "50rb",
        100_000L to "100rb",
        200_000L to "200rb",
        500_000L to "500rb",
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { dateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(
                        if (isEditMode) R.string.sheet_title_edit else R.string.sheet_title_add
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss, enabled = !isSaving) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.btn_close),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode selector (Masuk / Keluar / Pindah Saldo)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModePill(
                    label = "Masuk",
                    icon = Icons.Rounded.ArrowDownward,
                    selected = mode == SheetMode.IN,
                    onClick = {
                        mode = SheetMode.IN
                        errorText = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_in_button"),
                )
                ModePill(
                    label = "Keluar",
                    icon = Icons.Rounded.ArrowUpward,
                    selected = mode == SheetMode.OUT,
                    onClick = {
                        mode = SheetMode.OUT
                        errorText = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_out_button"),
                )
                if (!isEditMode) {
                    ModePill(
                        label = "Pindah",
                        icon = Icons.Rounded.SwapHoriz,
                        selected = mode == SheetMode.TRANSFER,
                        onClick = {
                            mode = SheetMode.TRANSFER
                            if (toCategory == selectedCategory) {
                                toCategory = SavingsCategory.entries.first { it != selectedCategory }
                            }
                            errorText = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_transfer_button"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(
                    if (mode == SheetMode.TRANSFER) R.string.label_from_category
                    else R.string.label_category
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            CategoryPickerGrid(
                selected = selectedCategory,
                onSelect = { chosen ->
                    selectedCategory = chosen
                    if (mode == SheetMode.TRANSFER && toCategory == chosen) {
                        toCategory = SavingsCategory.entries.first { it != chosen }
                    }
                    errorText = null
                },
            )

            if (mode == SheetMode.TRANSFER) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.label_to_category),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                CategoryPickerGrid(
                    selected = toCategory,
                    disabledCategory = selectedCategory,
                    onSelect = { chosen ->
                        if (chosen != selectedCategory) {
                            toCategory = chosen
                            errorText = null
                        }
                    },
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            OutlinedTextField(
                value = if (amountDigits.isEmpty()) "" else LedgerFormatters.formatNumberDots(amountDigits),
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() }.take(12)
                    amountDigits = cleaned
                    errorText = null
                },
                label = { Text(stringResource(R.string.label_amount)) },
                prefix = {
                    Text(
                        text = "Rp ",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                    )
                },
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amount_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                quickAmounts.forEach { (value, label) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder),
                        modifier = Modifier
                            .clickable {
                                amountDigits = value.toString()
                                errorText = null
                            }
                            .height(48.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = note,
                onValueChange = {
                    if (it.length <= SavingsRepository.MAX_NOTE_LENGTH) {
                        note = it
                        errorText = null
                    }
                },
                label = { Text(stringResource(R.string.label_note)) },
                supportingText = {
                    Text("${note.length}/${SavingsRepository.MAX_NOTE_LENGTH}")
                },
                shape = RoundedCornerShape(14.dp),
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDatePicker = true }
                    .testTag("date_picker_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = stringResource(R.string.cd_pick_date),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.label_date),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = LedgerFormatters.formatDayHeader(dateMillis),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "Ubah",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (errorText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorText ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = {
                    val amount = LedgerFormatters.parseAmountDigits(amountDigits)
                    when {
                        amount == null || amount <= 0L -> {
                            errorText = "Masukkan nominal lebih dari Rp 0."
                        }
                        amount > SavingsRepository.MAX_AMOUNT -> {
                            errorText = "Nominal terlalu besar."
                        }
                        mode == SheetMode.TRANSFER && selectedCategory == toCategory -> {
                            errorText = "Pilih kategori tujuan yang berbeda."
                        }
                        mode == SheetMode.TRANSFER -> {
                            onSaveTransfer(
                                selectedCategory,
                                toCategory,
                                amount,
                                note.trim(),
                                dateMillis,
                            )
                        }
                        else -> {
                            val type = if (mode == SheetMode.IN) TransactionType.IN else TransactionType.OUT
                            onSaveSingle(
                                selectedCategory,
                                type,
                                amount,
                                note.trim(),
                                dateMillis,
                            )
                        }
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_transaction_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp,
                    )
                } else {
                    Text(
                        text = when {
                            isEditMode -> stringResource(R.string.btn_save_changes)
                            mode == SheetMode.TRANSFER -> stringResource(R.string.btn_transfer_save)
                            else -> stringResource(R.string.btn_save)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryPickerGrid(
    selected: SavingsCategory,
    onSelect: (SavingsCategory) -> Unit,
    disabledCategory: SavingsCategory? = null,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 2,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SavingsCategory.entries.forEach { cat ->
            val colors = categoryColors(cat)
            val isSelected = selected == cat
            val isDisabled = disabledCategory == cat
            val borderColor = when {
                isSelected -> colors.content
                cat.separateBalance -> LocalLedgerColors.current.luarAtmBorder.copy(alpha = 0.7f)
                else -> LocalLedgerColors.current.cardBorder
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    isDisabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    isSelected -> colors.container
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp)
                    .clickable(enabled = !isDisabled) { onSelect(cat) }
                    .testTag("pick_category_${cat.name.lowercase()}"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.Check else categoryIcon(cat),
                        contentDescription = null,
                        tint = if (isDisabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else colors.content,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cat.shortName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isDisabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (cat.separateBalance) {
                            Text(
                                text = "Saldo terpisah",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.content,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
