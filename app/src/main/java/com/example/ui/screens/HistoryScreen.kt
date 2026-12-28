package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LedgerFormatters
import com.example.model.SavingsCategory
import com.example.model.SavingsTransaction
import com.example.model.TransactionType
import com.example.ui.HistoryFilterState
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MoneySmallStyle

@Composable
fun HistoryScreen(
    transactions: List<SavingsTransaction>,
    filterState: HistoryFilterState,
    onCategoryFilterChange: (SavingsCategory?) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onEditTransaction: (SavingsTransaction) -> Unit,
    onDeleteTransaction: (SavingsTransaction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ledger = LocalLedgerColors.current
    val totalIn = transactions.filter { it.typeEnum == TransactionType.IN }.sumOf { it.amount }
    val totalOut = transactions.filter { it.typeEnum == TransactionType.OUT }.sumOf { it.amount }
    val groupedByDay = transactions.groupBy { LedgerFormatters.formatDayHeader(it.effectiveSortMillis) }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.nav_history),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item {
                OutlinedTextField(
                    value = filterState.query,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.search_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (filterState.query.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input"),
                )
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    FilterChip(
                        selected = filterState.category == null,
                        onClick = { onCategoryFilterChange(null) },
                        label = { Text(stringResource(R.string.filter_all)) },
                        modifier = Modifier.testTag("filter_chip_all"),
                    )
                    SavingsCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = filterState.category == cat,
                            onClick = {
                                onCategoryFilterChange(
                                    if (filterState.category == cat) null else cat
                                )
                            },
                            label = {
                                Text(
                                    if (cat.separateBalance) "${cat.shortName} (Pisah)"
                                    else cat.shortName
                                )
                            },
                            modifier = Modifier.testTag("filter_chip_${cat.name.lowercase()}"),
                        )
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilterChip(
                        selected = filterState.type == null,
                        onClick = { onTypeFilterChange(null) },
                        label = { Text("Semua Mutasi") },
                    )
                    FilterChip(
                        selected = filterState.type == TransactionType.IN,
                        onClick = {
                            onTypeFilterChange(
                                if (filterState.type == TransactionType.IN) null else TransactionType.IN
                            )
                        },
                        label = { Text(stringResource(R.string.filter_in)) },
                    )
                    FilterChip(
                        selected = filterState.type == TransactionType.OUT,
                        onClick = {
                            onTypeFilterChange(
                                if (filterState.type == TransactionType.OUT) null else TransactionType.OUT
                            )
                        },
                        label = { Text(stringResource(R.string.filter_out)) },
                    )
                }
            }

            // Summary strip for filtered results
            if (transactions.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ledger.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Column {
                                Text(
                                    text = "Masuk (${transactions.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = LedgerFormatters.formatRupiah(totalIn, showPlusSign = true),
                                    style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
                                    color = ledger.income,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Keluar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = LedgerFormatters.formatRupiah(-totalOut),
                                    style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
                                    color = ledger.expense,
                                )
                            }
                        }
                    }
                }
            }

            if (transactions.isEmpty()) {
                item {
                    EmptyLedgerState(
                        title = stringResource(R.string.empty_filtered_title),
                        description = stringResource(R.string.empty_filtered_desc),
                    )
                }
            } else {
                groupedByDay.forEach { (dayLabel, dayItems) ->
                    item(key = "header_$dayLabel") {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    items(dayItems, key = { it.id }) { tx ->
                        TransactionRowCard(
                            transaction = tx,
                            onEdit = { onEditTransaction(tx) },
                            onDelete = { onDeleteTransaction(tx) },
                            showActionButtons = true,
                        )
                    }
                }
            }
        }
    }
}
