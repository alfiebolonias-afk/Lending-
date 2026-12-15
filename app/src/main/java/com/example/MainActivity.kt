package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CalendarMonth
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.LoanDatabase
import com.example.data.LoanEntity
import com.example.data.LoanRepository
import com.example.ui.LoanViewModel
import com.example.ui.components.LogPaymentSheet
import com.example.ui.screens.AddEditLoanScreen
import com.example.ui.screens.LoanDetailScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SimulatorScreen
import com.example.ui.theme.LoanLedgerTheme
import kotlinx.coroutines.launch

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_SCHEDULE = "schedule"
const val ROUTE_SIMULATOR = "simulator"
const val ROUTE_DETAIL = "detail/{loanId}"
const val ROUTE_ADD_EDIT = "add_edit?loanId={loanId}"

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = ROUTE_OVERVIEW,
        labelRes = R.string.nav_overview,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet
    ),
    TopLevelDestination(
        route = ROUTE_SCHEDULE,
        labelRes = R.string.nav_upcoming,
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth
    ),
    TopLevelDestination(
        route = ROUTE_SIMULATOR,
        labelRes = R.string.nav_simulator,
        selectedIcon = Icons.Filled.AutoGraph,
        unselectedIcon = Icons.Outlined.AutoGraph
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LoanLedgerTheme {
                LoanLedgerApp()
            }
        }
    }
}

@Composable
fun LoanLedgerApp() {
    val context = LocalContext.current.applicationContext
    val repository = remember(context) {
        LoanRepository(LoanDatabase.getInstance(context))
    }
    val viewModel: LoanViewModel = viewModel(
        factory = LoanViewModel.provideFactory(repository)
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showTopLevelChrome = currentRoute in setOf(ROUTE_OVERVIEW, ROUTE_SCHEDULE, ROUTE_SIMULATOR)
    var paymentTargetLoan by remember { mutableStateOf<LoanEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (paymentTargetLoan != null) {
        val activeLoan = paymentTargetLoan!!
        LogPaymentSheet(
            loan = activeLoan,
            onDismiss = { paymentTargetLoan = null },
            onConfirmPayment = { amount, dateMillis, note ->
                viewModel.recordPayment(activeLoan.id, amount, dateMillis, note) {
                    paymentTargetLoan = null
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Payment recorded")
                    }
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentRoute == ROUTE_OVERVIEW || currentRoute == ROUTE_SCHEDULE) {
                    ExtendedFloatingActionButton(
                        onClick = { navController.navigate("add_edit?loanId=-1") },
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.add_loan_fab)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_loan_fab")
                    )
                }
            },
            bottomBar = {
                if (showTopLevelChrome && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelChrome && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_OVERVIEW
                    ) {
                        composable(ROUTE_OVERVIEW) {
                            OverviewScreen(
                                uiState = dashboardState,
                                onSelectFilter = viewModel::setFilter,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onOpenLoanDetail = { id -> navController.navigate("detail/$id") },
                                onLogPayment = { item -> paymentTargetLoan = item.loan },
                                onAddLoan = { navController.navigate("add_edit?loanId=-1") }
                            )
                        }

                        composable(ROUTE_SCHEDULE) {
                            ScheduleScreen(
                                uiState = dashboardState,
                                onOpenLoanDetail = { id -> navController.navigate("detail/$id") },
                                onLogPayment = { item -> paymentTargetLoan = item.loan }
                            )
                        }

                        composable(ROUTE_SIMULATOR) {
                            SimulatorScreen(uiState = dashboardState)
                        }

                        composable(
                            route = ROUTE_DETAIL,
                            arguments = listOf(navArgument("loanId") { type = NavType.LongType })
                        ) { entry ->
                            val loanId = entry.arguments?.getLong("loanId") ?: 0L
                            val loanFlow = remember(loanId) { viewModel.observeLoan(loanId) }
                            val loanWithPayments by loanFlow.collectAsStateWithLifecycle(initialValue = null)

                            LoanDetailScreen(
                                loanWithPayments = loanWithPayments,
                                onBack = { navController.popBackStack() },
                                onEdit = { id -> navController.navigate("add_edit?loanId=$id") },
                                onDeleteLoan = { id ->
                                    viewModel.deleteLoan(id) {
                                        navController.popBackStack()
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Loan deleted")
                                        }
                                    }
                                },
                                onTogglePaidOff = {
                                    loanWithPayments?.loan?.let { viewModel.togglePaidOff(it) }
                                },
                                onOpenLogPayment = {
                                    paymentTargetLoan = loanWithPayments?.loan
                                },
                                onDeletePayment = { payment ->
                                    viewModel.deletePayment(payment)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Payment removed & balance restored")
                                    }
                                }
                            )
                        }

                        composable(
                            route = ROUTE_ADD_EDIT,
                            arguments = listOf(
                                navArgument("loanId") {
                                    type = NavType.LongType
                                    defaultValue = -1L
                                }
                            )
                        ) { entry ->
                            val rawId = entry.arguments?.getLong("loanId") ?: -1L
                            val editingId = if (rawId > 0L) rawId else null

                            AddEditLoanScreen(
                                editingLoanId = editingId,
                                loadLoan = viewModel::getLoanForEdit,
                                onBack = { navController.popBackStack() },
                                onSave = { id, title, counterparty, direction, category, principal, remaining, apr, term, freq, start, due, notes ->
                                    viewModel.saveLoan(
                                        editingId = id,
                                        title = title,
                                        counterparty = counterparty,
                                        direction = direction,
                                        category = category,
                                        principalAmount = principal,
                                        remainingBalance = remaining,
                                        annualInterestRate = apr,
                                        termMonths = term,
                                        paymentFrequency = freq,
                                        startDateMillis = start,
                                        nextDueDateMillis = due,
                                        notes = notes
                                    ) {
                                        navController.popBackStack()
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (id != null) "Loan updated" else "Loan added to ledger"
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
