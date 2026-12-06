package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ElectricMeter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.HomeExpenseEntity
import com.example.data.RentPaymentEntity
import com.example.ui.HisobViewModel
import com.example.ui.components.AddEditExpenseSheet
import com.example.ui.components.AddRentPaymentSheet
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.QuickAddChooserSheet
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryBackupScreen
import com.example.ui.screens.HomeExpenseScreen
import com.example.ui.screens.RentMeterScreen
import com.example.ui.theme.GharHisobTheme
import com.example.util.AppStrings
import com.example.util.LocalStrings
import com.example.util.ShareHelper
import com.example.util.stringsFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        setContent {
            GharHisobTheme {
                GharHisobApp()
            }
        }
    }
}

private enum class AppTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    RENT("rent_meter", Icons.Rounded.ElectricMeter, Icons.Outlined.ElectricMeter),
    EXPENSE("home_expense", Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag),
    HISTORY("history_backup", Icons.Rounded.History, Icons.Outlined.History);

    fun label(s: AppStrings): String = when (this) {
        DASHBOARD -> s.tabDashboard
        RENT -> s.tabRent
        EXPENSE -> s.tabExpense
        HISTORY -> s.tabHistory
    }
}

@Composable
private fun GharHisobApp(viewModel: HisobViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val appStrings = remember(uiState.activeLanguage) { stringsFor(uiState.activeLanguage) }

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var showQuickAddChooser by remember { mutableStateOf(false) }
    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<HomeExpenseEntity?>(null) }
    var showPaymentSheet by remember { mutableStateOf(false) }
    var previewReceiptPayment by remember { mutableStateOf<RentPaymentEntity?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.exportPdfToUri(uri)
    }

    CompositionLocalProvider(LocalStrings provides appStrings) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 840.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            val label = tab.label(appStrings)
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    floatingActionButton = {
                        if (selectedTab != AppTab.HISTORY) {
                            FloatingActionButton(
                                onClick = {
                                    when (selectedTab) {
                                        AppTab.DASHBOARD -> showQuickAddChooser = true
                                        AppTab.RENT -> showPaymentSheet = true
                                        AppTab.EXPENSE -> {
                                            editingExpense = null
                                            showExpenseSheet = true
                                        }
                                        AppTab.HISTORY -> Unit
                                    }
                                },
                                containerColor = if (selectedTab == AppTab.RENT) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = Color.White,
                                shape = RoundedCornerShape(18.dp),
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                                modifier = Modifier.testTag("quick_add_fab")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.cd_quick_add)
                                )
                            }
                        }
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 3.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val isSelected = selectedTab == tab
                                    val label = tab.label(appStrings)
                                    NavigationBarItem(
                                        selected = isSelected,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)

                        Crossfade(
                            targetState = selectedTab,
                            label = "tab_crossfade",
                            modifier = contentModifier
                        ) { tab ->
                            when (tab) {
                                AppTab.DASHBOARD -> DashboardScreen(
                                    uiState = uiState,
                                    onPreviousMonth = { viewModel.shiftMonth(-1) },
                                    onNextMonth = { viewModel.shiftMonth(1) },
                                    onSelectMonth = { viewModel.selectMonth(it) },
                                    onOpenLanguagePicker = { showLanguageDialog = true },
                                    onOpenRentTab = { selectedTab = AppTab.RENT },
                                    onOpenExpenseTab = { selectedTab = AppTab.EXPENSE },
                                    onOpenHistoryTab = { selectedTab = AppTab.HISTORY }
                                )

                                AppTab.RENT -> RentMeterScreen(
                                    uiState = uiState,
                                    onNavigateBackHome = { selectedTab = AppTab.DASHBOARD },
                                    onPreviousMonth = { viewModel.shiftMonth(-1) },
                                    onNextMonth = { viewModel.shiftMonth(1) },
                                    onSelectMonth = { viewModel.selectMonth(it) },
                                    onSaveFixedRates = { rent, rate, landlord ->
                                        viewModel.saveFixedRates(rent, rate, landlord)
                                    },
                                    onSaveMeter = { prev, curr, pending, rentSnap, rateSnap ->
                                        viewModel.saveMonthlyMeter(prev, curr, pending, rentSnap, rateSnap)
                                    },
                                    onOpenAddPayment = { showPaymentSheet = true },
                                    onDeletePayment = { viewModel.deleteRentPayment(it) },
                                    onViewReceipt = { previewReceiptPayment = it },
                                    onShareWhatsApp = {
                                        val receiptText = viewModel.buildWhatsAppReceipt()
                                        ShareHelper.shareOnWhatsApp(context, receiptText)
                                    }
                                )

                                AppTab.EXPENSE -> HomeExpenseScreen(
                                    uiState = uiState,
                                    onNavigateBackHome = { selectedTab = AppTab.DASHBOARD },
                                    onPreviousMonth = { viewModel.shiftMonth(-1) },
                                    onNextMonth = { viewModel.shiftMonth(1) },
                                    onSelectMonth = { viewModel.selectMonth(it) },
                                    onOpenAddExpense = {
                                        editingExpense = null
                                        showExpenseSheet = true
                                    },
                                    onEditExpense = { exp ->
                                        editingExpense = exp
                                        showExpenseSheet = true
                                    },
                                    onDeleteExpense = { viewModel.deleteExpense(it) }
                                )

                                AppTab.HISTORY -> HistoryBackupScreen(
                                    uiState = uiState,
                                    onNavigateBackHome = { selectedTab = AppTab.DASHBOARD },
                                    onPreviousMonth = { viewModel.shiftMonth(-1) },
                                    onNextMonth = { viewModel.shiftMonth(1) },
                                    onSelectMonth = { viewModel.selectMonth(it) },
                                    onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
                                    onDownloadPdf = {
                                        savePdfLauncher.launch("GharHisob_${uiState.selectedMonthKey}.pdf")
                                    },
                                    onSharePrintPdf = {
                                        viewModel.shareMonthlyPdf { file, title ->
                                            ShareHelper.sharePdfFile(context, file, title)
                                        }
                                    },
                                    onExportBackupJson = {
                                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                        exportJsonLauncher.launch("GharHisob_Backup_$stamp.json")
                                    },
                                    onImportBackupJson = {
                                        importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                                    },
                                    onJumpToMonthDashboard = { monthKey ->
                                        viewModel.selectMonth(monthKey)
                                        selectedTab = AppTab.DASHBOARD
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showLanguageDialog) {
            LanguagePickerDialog(
                currentLanguage = uiState.activeLanguage,
                onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
                onDismiss = { showLanguageDialog = false }
            )
        }

        if (showQuickAddChooser) {
            QuickAddChooserSheet(
                onDismiss = { showQuickAddChooser = false },
                onAddExpense = {
                    editingExpense = null
                    showExpenseSheet = true
                },
                onAddRentPayment = {
                    showPaymentSheet = true
                }
            )
        }

        if (showExpenseSheet) {
            AddEditExpenseSheet(
                editingExpense = editingExpense,
                onDismiss = {
                    showExpenseSheet = false
                    editingExpense = null
                },
                onSave = { id, dateMillis, category, amount, note ->
                    viewModel.saveExpense(id, dateMillis, category, amount, note)
                }
            )
        }

        if (showPaymentSheet) {
            AddRentPaymentSheet(
                monthKey = uiState.selectedMonthKey,
                suggestedBalance = uiState.currentSummary.remainingBalance,
                onDismiss = { showPaymentSheet = false },
                onSave = { dateMillis, amountPaid, mode, note, receiptFile ->
                    viewModel.addRentPayment(dateMillis, amountPaid, mode, note, receiptFile)
                }
            )
        }

        if (previewReceiptPayment != null) {
            ReceiptPreviewDialog(
                payment = previewReceiptPayment!!,
                onDismiss = { previewReceiptPayment = null },
                onDownloadToGallery = { fileName ->
                    viewModel.saveReceiptToGallery(fileName)
                }
            )
        }
    }
}
