package com.looin.finance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.savedstate.read
import androidx.navigation.NavType
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.looin.finance.ui.components.LocalWide
import com.looin.finance.ui.components.WIDE_MIN_WIDTH
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NamedNavArgument
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionStatus
import com.looin.finance.core.model.TransactionType
import com.looin.finance.ui.analysis.AnalysisScreen
import com.looin.finance.ui.assets.AccountDetailScreen
import com.looin.finance.ui.assets.AccountEditScreen
import com.looin.finance.ui.assets.AssetsScreen
import com.looin.finance.ui.calendar.CalendarScreen
import com.looin.finance.ui.components.GUTTER
import com.looin.finance.ui.home.HomeScreen
import com.looin.finance.ui.plan.PlanScreen
import com.looin.finance.ui.plan.RecurringEditScreen
import com.looin.finance.ui.settings.SettingsScreen
import com.looin.finance.ui.settings.CategoryScreen
import com.looin.finance.ui.search.SearchScreen
import com.looin.finance.ui.security.AppLock
import com.looin.finance.ui.security.LockScreen
import com.looin.finance.ui.security.PinFlow
import com.looin.finance.ui.security.PinSetupScreen
import com.looin.finance.ui.theme.Looin
import com.looin.finance.ui.theme.LooinType
import com.looin.finance.ui.tx.TransactionActionSheet
import com.looin.finance.ui.tx.TransactionEditScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.LocalDate

/** 리뉴얼 탭: 홈(흐름) · 내역 · 계획 · 계좌. */
private enum class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("home", "홈", Icons.Outlined.Home, Icons.Filled.Home),
    HISTORY("history", "내역", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    PLAN("plan", "계획", Icons.Outlined.Savings, Icons.Filled.Savings),
    ACCOUNTS("assets", "계좌", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet),
}

/** 거래 편집 경로. 날짜는 epoch day 로 전달. */
private fun txRoute(
    id: Long? = null, date: LocalDate? = null, type: TransactionType? = null,
    status: TransactionStatus? = null, account: Long? = null, copy: Long? = null, scan: Boolean = false,
) = "tx?id=${id ?: -1}&date=${date?.toEpochDays() ?: Int.MIN_VALUE}&type=${type?.name ?: ""}&status=${status?.name ?: ""}" +
    "&account=${account ?: -1}&copy=${copy ?: -1}&scan=$scan"

/**
 * 앱 전체 화면(하단 탭 + 화면 이동 + 거래 메뉴 시트). Android·PC 가 같은 코드를 쓴다.
 * 테마([com.looin.finance.ui.theme.LooinTheme])와 플랫폼 구현([com.looin.finance.ui.platform])은 각 진입점이 감싸서 넣는다.
 */
/** 화면 밖에서 오는 명령: PC 키보드 단축키, Android 앱 바로가기·위젯. */
enum class AppCommand { NEW_TRANSACTION, NEW_EXPENSE, NEW_INCOME, SCAN_RECEIPT, SEARCH, SETTINGS, BACK, TAB_HOME, TAB_CALENDAR, TAB_PLAN, TAB_ASSETS, TAB_ANALYSIS }

@Composable
fun LooinAppRoot(
    vm: MainViewModel,
    commands: Flow<AppCommand>? = null,
    /** 사이드바에 키보드 단축키를 적어 둘지(PC 만). */
    showShortcutHints: Boolean = false,
) {
    val c = Looin.colors
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    // 새 메시지가 오면 이전 메시지를 바로 닫아 오래된 안내가 쌓이지 않게 한다.
    LaunchedEffect(Unit) { vm.messages.collectLatest { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(it) } }
    // 외화 계좌가 있으면 최신 환율을 받아 둔다(30분마다, 설정에서 끌 수 있음)
    val foreignCurrencies = state.data.accounts.filter { !it.archived && it.currency != com.looin.finance.core.model.KRW }.map { it.currency }.toSet()
    val fxOn by com.looin.finance.ui.platform.ExchangeRates.enabled.collectAsState()
    LaunchedEffect(foreignCurrencies, fxOn) {
        if (foreignCurrencies.isNotEmpty() && fxOn) while (true) {
            com.looin.finance.ui.platform.ExchangeRates.refresh(foreignCurrencies, nowMs())
            kotlinx.coroutines.delay(com.looin.finance.ui.platform.ExchangeRates.REFRESH_MS)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshToday() }
    // 앱 잠금: 백그라운드에 오래 있다 돌아오면 잠근다
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { AppLock.onBackground(kotlin.time.Clock.System.now().toEpochMilliseconds()) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { AppLock.onForeground(kotlin.time.Clock.System.now().toEpochMilliseconds()) }

    val backStack by nav.currentBackStackEntryAsState()
    val tab = Tab.entries.firstOrNull { it.route == backStack?.destination?.route }
    var sheetTx by remember { mutableStateOf<Transaction?>(null) }
    // 캘린더에서 고른 날짜. + 버튼이 이 날짜로 새 거래를 연다(없으면 오늘).
    var calendarDay by rememberSaveable { mutableStateOf<Long?>(null) }

    // 탭 이동. 홈은 저장해 둔 화면 묶음을 되살리지 않고 항상 맨 아래 홈으로 돌아간다
    // (예전에는 홈의 섹션 버튼으로 돈 관리에 간 뒤 "홈"을 누르면 돈 관리가 되살아나는 문제가 있었다).
    val goTab: (Tab) -> Unit = { t ->
        if (t == Tab.HOME) {
            if (!nav.popBackStack(Tab.HOME.route, inclusive = false)) nav.navigate(Tab.HOME.route) { launchSingleTop = true }
        } else {
            nav.navigate(t.route) { popUpTo(Tab.HOME.route) { saveState = true }; launchSingleTop = true; restoreState = true }
        }
    }
    val addTx: () -> Unit = {
        // 내역(달력)에서는 고른 날(아직 고르지 않았으면 오늘)로 추가
        val day = if (tab == Tab.HISTORY) LocalDate.fromEpochDays(calendarDay ?: state.today.toEpochDays()) else null
        nav.navigate(txRoute(date = day))
    }
    // 단축키(PC): Ctrl/⌘+N 새 거래, Ctrl/⌘+F 검색, Ctrl/⌘+, 설정, Esc 뒤로, Ctrl/⌘+1~5 탭
    if (commands != null) LaunchedEffect(commands) {
        nav.currentBackStackEntryFlow.first() // 화면 이동 준비(첫 화면)가 끝난 뒤에 명령을 받는다
        commands.collect { cmd ->
            // 잠겨 있으면 풀릴 때까지 기다렸다가 실행(바로가기로 열었을 때 잠금 화면 뒤로 가지 않게)
            if (AppLock.locked) snapshotFlow { AppLock.locked }.first { !it }
            when (cmd) {
                AppCommand.NEW_TRANSACTION -> addTx()
                AppCommand.NEW_EXPENSE -> nav.navigate(txRoute(type = TransactionType.EXPENSE))
                AppCommand.NEW_INCOME -> nav.navigate(txRoute(type = TransactionType.INCOME))
                AppCommand.SCAN_RECEIPT -> nav.navigate(txRoute(type = TransactionType.EXPENSE, scan = true))
                AppCommand.SEARCH -> nav.navigate("search") { launchSingleTop = true }
                AppCommand.SETTINGS -> nav.navigate("settings") { launchSingleTop = true }
                AppCommand.BACK -> if (sheetTx != null) sheetTx = null else if (tab == null) nav.popBackStack()
                AppCommand.TAB_HOME -> goTab(Tab.HOME)
                AppCommand.TAB_CALENDAR -> goTab(Tab.HISTORY)
                AppCommand.TAB_PLAN -> goTab(Tab.PLAN)
                AppCommand.TAB_ASSETS -> goTab(Tab.ACCOUNTS)
                AppCommand.TAB_ANALYSIS -> goTab(Tab.HISTORY)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    val wide = maxWidth >= WIDE_MIN_WIDTH
    CompositionLocalProvider(LocalWide provides wide) {
    Scaffold(
        containerColor = c.bg,
        snackbarHost = {
            // 편집 화면에서는 하단 저장 버튼을 가리지 않도록 스낵바를 위로 올린다.
            SnackbarHost(snackbar, Modifier.padding(bottom = if (tab == null) 84.dp else 0.dp).widthIn(max = 560.dp)) { data ->
                // 옆으로 밀면 밀리면서 사라진다(양방향).
                val dismissState = rememberSwipeToDismissBoxState()
                LaunchedEffect(dismissState.currentValue) {
                    if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss()
                }
                SwipeToDismissBox(dismissState, backgroundContent = {}, modifier = Modifier.semantics { contentDescription = "알림, 옆으로 밀어 닫기" }) {
                    Snackbar(data, containerColor = c.toastBg, contentColor = c.onToast, shape = RoundedCornerShape(14.dp))
                }
            }
        },
        topBar = {
            if (tab != null && !wide) Row(
                Modifier.fillMaxWidth().background(c.bg).statusBarsPadding().height(56.dp).padding(start = GUTTER, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (tab == Tab.HOME) APP_NAME else tab.label, style = LooinType.monthTitle, color = c.text, modifier = Modifier.weight(1f))
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { nav.navigate("search") }.semantics { contentDescription = "거래 검색" },
                    contentAlignment = Alignment.Center) { Icon(Icons.Filled.Search, null, tint = c.text) }
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { nav.navigate("settings") }.semantics { contentDescription = "설정" },
                    contentAlignment = Alignment.Center) { Icon(Icons.Filled.Menu, null, tint = c.text) }
            }
        },
        bottomBar = { if (tab != null && !wide) BottomNav(tab, goTab) },
        floatingActionButton = {
            if (!wide && tab == Tab.HISTORY) Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(c.primary).clickable { addTx() }
                    .semantics { contentDescription = "거래 추가" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, null, tint = c.onPrimary, modifier = Modifier.size(28.dp)) }
        },
    ) { padding ->
        val host: @Composable (PaddingValues) -> Unit = { p ->
            AppNavHost(nav, state, vm, p, calendarDay ?: state.today.toEpochDays(), { calendarDay = it }, goTab) { sheetTx = it }
        }
        if (!wide) host(padding)
        else Row(Modifier.fillMaxSize().padding(padding)) {
            // PC·태블릿: 왼쪽 사이드바 + 오른쪽 내용(탭 화면은 위에 제목 줄)
            Sidebar(tab, backStack?.destination?.route, showShortcutHints, goTab, addTx,
                onSearch = { nav.navigate("search") { launchSingleTop = true } },
                onSettings = { nav.navigate("settings") { launchSingleTop = true } })
            Column(Modifier.weight(1f).fillMaxHeight()) {
                if (tab != null) Text(if (tab == Tab.HOME) "홈" else tab.label, style = LooinType.monthTitle.copy(fontSize = 22.sp), color = c.text,
                    modifier = Modifier.statusBarsPadding().padding(start = 24.dp, top = 20.dp, bottom = 12.dp))
                Box(Modifier.weight(1f)) { host(PaddingValues(0.dp)) }
            }
        }
    }
    }
    }

    if (AppLock.locked) LockScreen()

    sheetTx?.let { tx ->
        // 데이터가 바뀌면(완료·취소 후) 최신 거래로 보여 준다.
        val live = state.data.transactions.firstOrNull { it.id == tx.id }
        if (live == null) sheetTx = null
        else TransactionActionSheet(live, state.data, state.today, vm, onDismiss = { sheetTx = null },
            onEdit = { nav.navigate(txRoute(id = it.id)) }, onCopy = { nav.navigate(txRoute(copy = it.id)) },
            onOpenRule = { nav.navigate("rule?id=$it") })
    }
}

/**
 * 사이드바(넓은 화면): 앱 이름, "+ 거래 추가", 탭 5개, 아래에 검색·설정.
 * 단축키를 받는 앱(PC)이면 단축키를 함께 적어 둔다. 태블릿에서는 숨긴다.
 */
@Composable
private fun Sidebar(
    current: Tab?, route: String?, showShortcuts: Boolean, onSelect: (Tab) -> Unit, onAdd: () -> Unit, onSearch: () -> Unit, onSettings: () -> Unit,
) {
    val c = Looin.colors
    Row(Modifier.fillMaxHeight()) {
        Column(Modifier.width(232.dp).fillMaxHeight().background(c.card).statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 18.dp)) {
            Text(APP_NAME, style = LooinType.monthTitle, color = c.text, modifier = Modifier.padding(start = 8.dp, bottom = 18.dp))
            Row(
                Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(c.primary).clickable(onClick = onAdd)
                    .semantics(mergeDescendants = true) { contentDescription = "거래 추가" }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, null, tint = c.onPrimary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("거래 추가", style = LooinType.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = c.onPrimary,
                    modifier = Modifier.weight(1f))
                if (showShortcuts) Text(SHORTCUT_MOD + "N", style = LooinType.tiny, color = c.onPrimary.copy(alpha = 0.7f))
            }
            Spacer(Modifier.height(16.dp))
            Tab.entries.forEachIndexed { i, t ->
                SideItem(if (t == current) t.selectedIcon else t.icon, t.label, t == current, if (showShortcuts) SHORTCUT_MOD + "${i + 1}" else "") { onSelect(t) }
            }
            Spacer(Modifier.weight(1f))
            SideItem(Icons.Filled.Search, "검색", route == "search", if (showShortcuts) SHORTCUT_MOD + "F" else "", onSearch)
            SideItem(Icons.Filled.Menu, "설정", route == "settings", if (showShortcuts) SHORTCUT_MOD + "," else "", onSettings)
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.cardBorder))
    }
}

@Composable
private fun SideItem(icon: ImageVector, label: String, selected: Boolean, shortcut: String, onClick: () -> Unit) {
    val c = Looin.colors
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) c.primarySoft else Color.Transparent)
            .clickable(onClick = onClick).semantics(mergeDescendants = true) { contentDescription = label }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) c.primary else c.textMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = LooinType.body.copy(fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium),
            color = if (selected) c.primary else c.text, modifier = Modifier.weight(1f))
        Text(shortcut, style = LooinType.tiny, color = c.textMuted)
    }
}

/** 단축키 표시용 접두(Ctrl). macOS 는 PC 앱 진입점이 ⌘ 로 바꾼다. */
var SHORTCUT_MOD = "Ctrl+"

/** 하단 탭: 카드 바탕 + 위 구분선. 선택한 탭은 아이콘 뒤에 주 색을 옅게 깐 알약으로 표시. */
@Composable
private fun BottomNav(current: Tab, onSelect: (Tab) -> Unit) {
    val c = Looin.colors
    Column(Modifier.fillMaxWidth().background(c.card)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.cardBorder))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(66.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { t ->
                val sel = t == current
                Column(
                    Modifier.weight(1f).height(66.dp).clickable { onSelect(t) }.semantics { contentDescription = t.label },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Box(Modifier.size(52.dp, 30.dp).clip(RoundedCornerShape(15.dp)).background(if (sel) c.primarySoft else Color.Transparent),
                        contentAlignment = Alignment.Center) {
                        Icon(if (sel) t.selectedIcon else t.icon, null, tint = if (sel) c.primary else c.iconInactive, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(t.label, style = LooinType.tiny, color = if (sel) c.primary else c.iconInactive)
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(
    nav: NavHostController, state: UiState, vm: MainViewModel, padding: PaddingValues,
    calendarDay: Long, onCalendarDay: (Long) -> Unit, goTab: (Tab) -> Unit, openSheet: (Transaction) -> Unit,
) {
    // 화면 전환은 애니메이션 없이 즉시 바꾼다(사용자 요청: 페이드 없이). 탭 이동·화면 열기·뒤로 가기 모두.
    NavHost(
        nav, startDestination = Tab.HOME.route,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        page(Tab.HOME.route) {
            HomeScreen(state, vm, padding, openSheet,
                onAddTx = { t, planned -> nav.navigate(txRoute(type = t, status = if (planned) TransactionStatus.PLANNED else null)) },
                onAddAccount = { nav.navigate("accountEdit") },
                onOpenRule = { nav.navigate("rule?id=${it ?: -1}") },
                onFreshStart = { nav.navigate("fresh") { launchSingleTop = true } },
                onImport = { nav.navigate("importStatement") { launchSingleTop = true } })
        }
        page(Tab.HISTORY.route, wideMax = null) {
            com.looin.finance.ui.history.HistoryScreen(state, vm, padding, openSheet, selectedDays = calendarDay, onSelectDays = onCalendarDay,
                onAddTx = { nav.navigate(txRoute(date = it)) })
        }
        page(Tab.PLAN.route) {
            PlanScreen(state, vm, padding, openSheet,
                onAddPlanned = { nav.navigate(txRoute(date = it, type = TransactionType.EXPENSE, status = TransactionStatus.PLANNED)) },
                onOpenRule = { nav.navigate("rule?id=${it ?: -1}") })
        }
        page(Tab.ACCOUNTS.route) {
            AssetsScreen(state, padding, onOpenAccount = { nav.navigate("account/$it") }, onAddAccount = { nav.navigate("accountEdit") },
                onSyncBalances = { nav.navigate("syncBalances") { launchSingleTop = true } })
        }
        // 예전 화면(탭에서는 뺐지만 바로가기 호환용으로 남김)
        page("calendar", wideMax = null) {
            CalendarScreen(state, vm, padding, openSheet, onAddTx = { nav.navigate(txRoute(date = it)) }, selectedDays = calendarDay, onSelectDays = onCalendarDay)
        }
        page("analysis") { AnalysisScreen(state, padding) }
        page("importStatement") { com.looin.finance.ui.importer.StatementImportScreen(state, vm, onBack = { nav.popBackStack() }) }
        page("syncBalances") { com.looin.finance.ui.importer.BalanceSyncScreen(state, vm, onBack = { nav.popBackStack() }) }
        page("changeCode") { com.looin.finance.ui.settings.ChangeCodeScreen(state, vm, onBack = { nav.popBackStack() }) }
        page("fresh") { com.looin.finance.ui.home.FreshStartScreen(state, vm, onDone = { nav.popBackStack() }) }
        page("rule?id={id}", arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L })) { entry ->
            RecurringEditScreen(state, vm, entry.argLong("id").takeIf { it > 0 }, onClose = { nav.popBackStack() })
        }
        page("settings") {
            SettingsScreen(state, vm, onBack = { nav.popBackStack() }, onOpenCategories = { nav.navigate("categories") },
                onOpenFresh = { nav.navigate("fresh") { launchSingleTop = true } },
                onOpenChangeCode = { nav.navigate("changeCode") { launchSingleTop = true } },
                onOpenCsvImport = { nav.navigate("csvImport") { launchSingleTop = true } },
                onOpenPin = { nav.navigate("pin/${it.name}") { launchSingleTop = true } })
        }
        page("pin/{flow}", arguments = listOf(navArgument("flow") { type = NavType.StringType })) { entry ->
            val flow = PinFlow.valueOf(entry.argString("flow") ?: PinFlow.SET.name)
            PinSetupScreen(flow, onDone = { msg -> vm.say(msg); nav.popBackStack() }, onBack = { nav.popBackStack() })
        }
        page("csvImport") { com.looin.finance.ui.settings.CsvImportScreen(state, vm, onClose = { nav.popBackStack() }) }
        page("categories") { CategoryScreen(state, vm, onBack = { nav.popBackStack() }) }
        page("search") { SearchScreen(state, onBack = { nav.popBackStack() }, onOpenTx = openSheet) }
        page(
            "tx?id={id}&date={date}&type={type}&status={status}&account={account}&copy={copy}&scan={scan}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                navArgument("date") { type = NavType.IntType; defaultValue = Int.MIN_VALUE },
                navArgument("type") { type = NavType.StringType; defaultValue = "" },
                navArgument("status") { type = NavType.StringType; defaultValue = "" },
                navArgument("account") { type = NavType.LongType; defaultValue = -1L },
                navArgument("copy") { type = NavType.LongType; defaultValue = -1L },
                navArgument("scan") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val a = entry
            TransactionEditScreen(
                state, vm,
                txId = a.argLong("id").takeIf { it > 0 },
                initialDate = a.argInt("date").takeIf { it != Int.MIN_VALUE }?.let { LocalDate.fromEpochDays(it) },
                initialType = a.argString("type")?.takeIf { it.isNotEmpty() }?.let { TransactionType.valueOf(it) },
                initialStatus = a.argString("status")?.takeIf { it.isNotEmpty() }?.let { TransactionStatus.valueOf(it) },
                initialAccountId = a.argLong("account").takeIf { it > 0 },
                onClose = { nav.popBackStack() },
                copyFromId = a.argLong("copy").takeIf { it > 0 },
                autoScan = a.arguments?.read { contains("scan") && getBoolean("scan") } == true,
            )
        }
        page("account/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.argLong("id")
            AccountDetailScreen(state, vm, id, onBack = { nav.popBackStack() }, onEdit = { nav.navigate("accountEdit?id=$id") },
                onOpenTx = openSheet, onAddTx = { nav.navigate(txRoute(type = it, account = id)) },
                onRates = { convert -> nav.navigate("accountRates/$id?convert=$convert") })
        }
        page("accountEdit?id={id}", arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L })) { entry ->
            AccountEditScreen(state, vm, entry.argLong("id").takeIf { it > 0 }, onDone = { nav.popBackStack() },
                onConvert = { id -> nav.popBackStack(); nav.navigate("accountRates/$id?convert=true") })
        }
        page("accountRates/{id}?convert={convert}", arguments = listOf(
            navArgument("id") { type = NavType.LongType },
            navArgument("convert") { type = NavType.BoolType; defaultValue = false },
        )) { entry ->
            com.looin.finance.ui.assets.AccountRatesScreen(state, vm, entry.argLong("id"),
                convert = entry.arguments?.read { contains("convert") && getBoolean("convert") } == true, onDone = { nav.popBackStack() })
        }
    }
}

/**
 * 화면 하나. 배경을 불투명하게 칠해, 전환 순간 이전 화면이 한 프레임이라도 비쳐 보이는 잔상을 막는다.
 * (전환 애니메이션은 모두 없음)
 */
private fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    /** 넓은 화면에서 가운데에 둘 최대 폭(null = 두 칸 화면처럼 전체 폭 사용). */
    wideMax: Dp? = 760.dp,
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(
    route, arguments,
    enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
    popEnterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None },
) { entry ->
    val wide = LocalWide.current
    Box(Modifier.fillMaxSize().background(Looin.colors.bg), contentAlignment = Alignment.TopCenter) {
        Box(if (wide && wideMax != null) Modifier.widthIn(max = wideMax).fillMaxHeight() else Modifier.fillMaxSize()) { content(entry) }
    }
}

// 화면 이동 인자 읽기 (Android·PC 공용 SavedState API). 없으면 기본값.
private fun NavBackStackEntry.argLong(key: String): Long = arguments?.read { if (contains(key)) getLong(key) else -1L } ?: -1L
private fun NavBackStackEntry.argInt(key: String): Int = arguments?.read { if (contains(key)) getInt(key) else Int.MIN_VALUE } ?: Int.MIN_VALUE
private fun NavBackStackEntry.argString(key: String): String? = arguments?.read { if (contains(key)) getString(key) else null }

@OptIn(kotlin.time.ExperimentalTime::class)
internal fun nowMs(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
