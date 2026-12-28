package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LedgerFormatters
import com.example.model.SavingsCategory
import com.example.model.SavingsSummary
import com.example.model.SavingsTransaction
import com.example.ui.SheetMode
import com.example.ui.UiState
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.GroupedBalanceHeroCard
import com.example.ui.components.SeparatedBalanceDivider
import com.example.ui.components.SeparatedOutsideAtmCard
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.UserAvatarButton
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MoneySmallStyle
import com.google.firebase.auth.FirebaseUser

@Composable
fun DashboardScreen(
    user: FirebaseUser?,
    transactionsState: UiState<List<SavingsTransaction>>,
    summary: SavingsSummary,
    onOpenAdd: (SheetMode, SavingsCategory) -> Unit,
    onEditTransaction: (SavingsTransaction) -> Unit,
    onDeleteTransaction: (SavingsTransaction) -> Unit,
    onOpenCategory: (SavingsCategory) -> Unit,
    onSeeAllHistory: () -> Unit,
    onOpenAccount: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ledger = LocalLedgerColors.current
    val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val recentItems = transactions.take(5)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dashboard_greeting),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = user?.displayName ?: "Tabungan Rohman",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    UserAvatarButton(user = user, onClick = onOpenAccount)
                }
            }

            if (transactionsState is UiState.Loading) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (transactionsState is UiState.Error) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Gagal memuat data tabungan",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = transactionsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(onClick = onRetry) {
                                Text(stringResource(R.string.btn_retry))
                            }
                        }
                    }
                }
            } else {
                // 1. Main Grouped Balance (Mbah Kasmini + Rohman + Dalam ATM ONLY)
                item {
                    GroupedBalanceHeroCard(
                        summary = summary,
                        onCategoryClick = onOpenCategory,
                    )
                }

                // Visual separation indicator
                item {
                    SeparatedBalanceDivider()
                }

                // 2. Strictly Separated Standalone Balance: UANG DI LUAR ATM
                item {
                    SeparatedOutsideAtmCard(
                        summary = summary,
                        onOpenDetail = { onOpenCategory(SavingsCategory.LUAR_ATM) },
                        onQuickAddCash = { onOpenAdd(SheetMode.IN, SavingsCategory.LUAR_ATM) },
                    )
                }

                // Transparent reference note (still clearly NOT merged in main balance)
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.combined_info_prefix),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = LedgerFormatters.formatRupiah(summary.combinedReferenceTotal),
                                style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // Quick action row
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        QuickActionButton(
                            label = stringResource(R.string.action_deposit),
                            icon = Icons.Rounded.ArrowDownward,
                            tint = ledger.income,
                            onClick = { onOpenAdd(SheetMode.IN, SavingsCategory.ROHMAN) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_deposit_button"),
                        )
                        QuickActionButton(
                            label = stringResource(R.string.action_withdraw),
                            icon = Icons.Rounded.ArrowUpward,
                            tint = ledger.expense,
                            onClick = { onOpenAdd(SheetMode.OUT, SavingsCategory.ROHMAN) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_withdraw_button"),
                        )
                        QuickActionButton(
                            label = stringResource(R.string.action_transfer),
                            icon = Icons.Rounded.SwapHoriz,
                            tint = MaterialTheme.colorScheme.tertiary,
                            onClick = { onOpenAdd(SheetMode.TRANSFER, SavingsCategory.DALAM_ATM) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_transfer_button"),
                        )
                    }
                }

                // Recent transactions header
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.section_recent_transactions),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (transactions.isNotEmpty()) {
                            TextButton(
                                onClick = onSeeAllHistory,
                                modifier = Modifier.testTag("see_all_history_button"),
                            ) {
                                Text(text = stringResource(R.string.action_see_all))
                            }
                        }
                    }
                }

                if (recentItems.isEmpty()) {
                    item {
                        EmptyLedgerState(
                            title = stringResource(R.string.empty_transactions_title),
                            description = stringResource(R.string.empty_transactions_desc),
                        )
                    }
                } else {
                    items(recentItems, key = { it.id }) { tx ->
                        TransactionRowCard(
                            transaction = tx,
                            onEdit = { onEditTransaction(tx) },
                            onDelete = { onDeleteTransaction(tx) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder),
        modifier = modifier
            .height(54.dp)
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
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
