package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.SavingsRepository
import com.example.model.SavingsCategory
import com.example.ui.SavingsViewModel
import com.example.ui.SheetMode
import com.example.ui.components.AccountInfoDialog
import com.example.ui.components.DeleteTransactionDialog
import com.example.ui.components.PermanentRunningBanner
import com.example.ui.components.TransactionModalSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabunganRohmanTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    SUMMARY(R.string.nav_summary, Icons.Rounded.Home, Icons.Outlined.Home, "nav_summary"),
    CATEGORIES(R.string.nav_categories, Icons.Rounded.Category, Icons.Outlined.Category, "nav_categories"),
    HISTORY(R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(EmeraldDeep.toArgb()),
        )
        setContent {
            TabunganRohmanTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        key(user.uid) {
            AuthenticatedTabunganApp(user = user)
        }
    }
}

@Composable
private fun AuthenticatedTabunganApp(user: FirebaseUser) {
    val uid = user.uid
    val savingsViewModel: SavingsViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SavingsViewModel(
                    repository = SavingsRepository(db),
                    currentUserId = uid,
                )
            }
        },
    )

    val transactionsState by savingsViewModel.transactionsState.collectAsStateWithLifecycle()
    val summary by savingsViewModel.summaryState.collectAsStateWithLifecycle()
    val filterState by savingsViewModel.filterState.collectAsStateWithLifecycle()
    val filteredTransactions by savingsViewModel.filteredTransactions.collectAsStateWithLifecycle()
    val sheetState by savingsViewModel.sheetState.collectAsStateWithLifecycle()
    val deleteCandidate by savingsViewModel.deleteCandidate.collectAsStateWithLifecycle()
    val isSaving by savingsViewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarMessage by savingsViewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var activeTab by remember { mutableStateOf(AppTab.SUMMARY) }
    var selectedCategoryDetail by remember { mutableStateOf<SavingsCategory?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            savingsViewModel.clearSnackbar()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LocalLedgerColors.current.bannerBackground),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars),
                    )
                    PermanentRunningBanner()
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    activeTab = tab
                                    if (tab != AppTab.CATEGORIES) {
                                        selectedCategoryDetail = null
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(text = stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        val defaultCat = selectedCategoryDetail ?: SavingsCategory.ROHMAN
                        savingsViewModel.openAddSheet(SheetMode.IN, defaultCat)
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(text = stringResource(R.string.action_add_record)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_add_transaction"),
                )
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    activeTab = tab
                                    if (tab != AppTab.CATEGORIES) {
                                        selectedCategoryDetail = null
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(text = stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (activeTab) {
                        AppTab.SUMMARY -> DashboardScreen(
                            user = user,
                            transactionsState = transactionsState,
                            summary = summary,
                            onOpenAdd = { mode, cat -> savingsViewModel.openAddSheet(mode, cat) },
                            onEditTransaction = { tx -> savingsViewModel.openEditSheet(tx) },
                            onDeleteTransaction = { tx -> savingsViewModel.requestDelete(tx) },
                            onOpenCategory = { cat ->
                                selectedCategoryDetail = cat
                                activeTab = AppTab.CATEGORIES
                            },
                            onSeeAllHistory = { activeTab = AppTab.HISTORY },
                            onOpenAccount = { showAccountDialog = true },
                            onRetry = { savingsViewModel.retryObserve() },
                        )

                        AppTab.CATEGORIES -> CategoriesScreen(
                            transactionsState = transactionsState,
                            summary = summary,
                            selectedCategory = selectedCategoryDetail,
                            onSelectCategory = { selectedCategoryDetail = it },
                            onOpenAddForCategory = { mode, cat -> savingsViewModel.openAddSheet(mode, cat) },
                            onEditTransaction = { tx -> savingsViewModel.openEditSheet(tx) },
                            onDeleteTransaction = { tx -> savingsViewModel.requestDelete(tx) },
                        )

                        AppTab.HISTORY -> HistoryScreen(
                            transactions = filteredTransactions,
                            filterState = filterState,
                            onCategoryFilterChange = { savingsViewModel.setCategoryFilter(it) },
                            onTypeFilterChange = { savingsViewModel.setTypeFilter(it) },
                            onSearchQueryChange = { savingsViewModel.setSearchQuery(it) },
                            onEditTransaction = { tx -> savingsViewModel.openEditSheet(tx) },
                            onDeleteTransaction = { tx -> savingsViewModel.requestDelete(tx) },
                        )
                    }
                }
            }
        }
    }

    if (sheetState.visible) {
        TransactionModalSheet(
            state = sheetState,
            isSaving = isSaving,
            onDismiss = { savingsViewModel.closeSheet() },
            onSaveSingle = { category, type, amount, note, dateMillis ->
                savingsViewModel.saveTransaction(category, type, amount, note, dateMillis)
            },
            onSaveTransfer = { fromCat, toCat, amount, note, dateMillis ->
                savingsViewModel.saveTransfer(fromCat, toCat, amount, note, dateMillis)
            },
        )
    }

    deleteCandidate?.let { tx ->
        DeleteTransactionDialog(
            transaction = tx,
            isBusy = isSaving,
            onDismiss = { savingsViewModel.dismissDelete() },
            onConfirm = { savingsViewModel.confirmDelete() },
        )
    }

    if (showAccountDialog) {
        AccountInfoDialog(
            user = user,
            onDismiss = { showAccountDialog = false },
            onSignOut = {
                showAccountDialog = false
                signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                )
            },
        )
    }
}
