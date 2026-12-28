package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CategorySummary
import com.example.model.LedgerFormatters
import com.example.model.SavingsCategory
import com.example.model.SavingsSummary
import com.example.model.SavingsTransaction
import com.example.ui.SheetMode
import com.example.ui.UiState
import com.example.ui.components.CategoryOverviewCard
import com.example.ui.components.CategoryProportionBar
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.SeparatedBalanceDivider
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.categoryColors
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MoneyLargeStyle
import com.example.ui.theme.MoneySmallStyle

@Composable
fun CategoriesScreen(
    transactionsState: UiState<List<SavingsTransaction>>,
    summary: SavingsSummary,
    selectedCategory: SavingsCategory?,
    onSelectCategory: (SavingsCategory?) -> Unit,
    onOpenAddForCategory: (SheetMode, SavingsCategory) -> Unit,
    onEditTransaction: (SavingsTransaction) -> Unit,
    onDeleteTransaction: (SavingsTransaction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allTransactions = (transactionsState as? UiState.Success)?.data ?: emptyList()

    if (selectedCategory != null) {
        BackHandler { onSelectCategory(null) }
        CategoryDetailView(
            category = selectedCategory,
            catSummary = summary.categorySummaries[selectedCategory]
                ?: CategorySummary(selectedCategory, 0L, 0L, 0L, 0),
            transactions = allTransactions.filter { it.categoryEnum == selectedCategory },
            onBack = { onSelectCategory(null) },
            onAddIn = { onOpenAddForCategory(SheetMode.IN, selectedCategory) },
            onAddOut = { onOpenAddForCategory(SheetMode.OUT, selectedCategory) },
            onEditTransaction = onEditTransaction,
            onDeleteTransaction = onDeleteTransaction,
            modifier = modifier,
        )
        return
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.nav_categories),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Pilih kategori untuk melihat detail saldo dan catatan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Section 1: 3 Grouped Categories + proportion bar
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.section_grouped_categories),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = LedgerFormatters.formatRupiah(summary.groupedTotal),
                                style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        CategoryProportionBar(summary = summary)
                    }
                }
            }

            items(SavingsCategory.groupedCategories, key = { it.name }) { cat ->
                val catSummary = summary.categorySummaries[cat]
                    ?: CategorySummary(cat, 0L, 0L, 0L, 0)
                CategoryOverviewCard(
                    catSummary = catSummary,
                    onClick = { onSelectCategory(cat) },
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                SeparatedBalanceDivider()
            }

            // Section 2: Strictly Separated Category (UANG DI LUAR ATM)
            item {
                Column {
                    Text(
                        text = stringResource(R.string.section_separate_category),
                        style = MaterialTheme.typography.labelLarge,
                        color = LocalLedgerColors.current.luarAtm.content,
                    )
                    Text(
                        text = "Saldo ini berdiri sendiri dan tidak pernah digabung ke total 3 kategori di atas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(SavingsCategory.separateCategories, key = { it.name }) { cat ->
                val catSummary = summary.categorySummaries[cat]
                    ?: CategorySummary(cat, 0L, 0L, 0L, 0)
                CategoryOverviewCard(
                    catSummary = catSummary,
                    onClick = { onSelectCategory(cat) },
                )
            }
        }
    }
}

@Composable
private fun CategoryDetailView(
    category: SavingsCategory,
    catSummary: CategorySummary,
    transactions: List<SavingsTransaction>,
    onBack: () -> Unit,
    onAddIn: () -> Unit,
    onAddOut: () -> Unit,
    onEditTransaction: (SavingsTransaction) -> Unit,
    onDeleteTransaction: (SavingsTransaction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ledger = LocalLedgerColors.current
    val colors = categoryColors(category)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("category_detail_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = category.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.container,
                    border = BorderStroke(
                        if (category.separateBalance) 1.5.dp else 1.dp,
                        if (category.separateBalance) ledger.luarAtmBorder else colors.content.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(colors.content.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                            ) {
                                Icon(
                                    imageVector = categoryIcon(category),
                                    contentDescription = null,
                                    tint = colors.content,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (category.separateBalance) {
                                        "SALDO TERPISAH SENDIRI"
                                    } else {
                                        "SALDO KATEGORI"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.content,
                                )
                                Text(
                                    text = category.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = LedgerFormatters.formatRupiah(catSummary.balance),
                            style = MoneyLargeStyle.copy(fontSize = 26.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Text(
                                    text = "Total Masuk",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = LedgerFormatters.formatRupiah(catSummary.totalIn),
                                    style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
                                    color = ledger.income,
                                )
                            }
                            Column {
                                Text(
                                    text = "Total Keluar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = LedgerFormatters.formatRupiah(catSummary.totalOut),
                                    style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
                                    color = ledger.expense,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = onAddIn,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.content),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Masuk")
                            }
                            OutlinedButton(
                                onClick = onAddOut,
                                border = BorderStroke(1.dp, colors.content),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.content),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Keluar")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Riwayat ${category.shortName} (${transactions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            if (transactions.isEmpty()) {
                item {
                    EmptyLedgerState(
                        title = "Belum ada catatan di ${category.shortName}",
                        description = "Gunakan tombol Masuk atau Keluar di atas untuk mulai mencatat.",
                    )
                }
            } else {
                items(transactions, key = { it.id }) { tx ->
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
